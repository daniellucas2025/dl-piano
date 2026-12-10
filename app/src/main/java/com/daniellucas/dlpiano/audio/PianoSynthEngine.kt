package com.daniellucas.dlpiano.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.*

/**
 * High-realism 44.1 kHz Stereo Polyphonic DSP Synthesizer Engine.
 * Features:
 * - Physical stiff-string Grand & Bright Piano modeling (pitch-scaled decay, 3-string unison beating,
 *   stiff-string inharmonicity, individual partial decay rates, felt hammer strike impulse, soundboard warmth).
 * - Fractional-delay Karplus-Strong plucked strings with pick-position comb filtering (Guitar, Harp, Bass, Overdrive Guitar).
 * - Authentic FM Rhodes Electric Piano, Harpsichord quill pluck + jack release, 9-drawbar Pipe & Hammond Organs.
 * - Formant-filtered Bowed Strings (Violin, Cello), Breathy Flute, Reed Saxophone, FM-bloom Trumpet, Rosewood Marimba, Music Box.
 * - 12-piece Acoustic Drum Synthesizer + Stereo Diffused Hall Reverb + Soft Limiter.
 */
class PianoSynthEngine {

    companion object {
        const val SAMPLE_RATE = 44100
        private const val TWO_PI = (2.0 * PI)
        private const val MAX_VOICES = 48
        private const val FRAMES_PER_BUFFER = 256
    }

    private sealed class AudioEvent {
        data class NoteOn(val midi: Int, val velocity: Float, val instrument: Instrument, val channelTag: Int) : AudioEvent()
        data class NoteOff(val midi: Int, val channelTag: Int) : AudioEvent()
        data class Sustain(val enabled: Boolean) : AudioEvent()
        data class DrumTrigger(val pad: DrumPad, val velocity: Float) : AudioEvent()
        data class MetronomeTick(val accent: Boolean) : AudioEvent()
        data object Panic : AudioEvent()
    }

    private val eventQueue = ConcurrentLinkedQueue<AudioEvent>()

    @Volatile
    var masterVolume: Float = 0.88f

    @Volatile
    var reverbAmount: Float = 0.34f

    /** Real instrument recordings (SoundFont). When null/disabled the built-in synthesizer is used. */
    @Volatile
    var soundBank: SoundFontBank? = null

    @Volatile
    var useSampledSounds: Boolean = true

    private fun createVoice(midi: Int, velocity: Float, inst: Instrument, tag: Int): NoteVoice {
        val bank = soundBank
        if (bank != null && useSampledSounds) {
            val prog = SoundFontMapping.programFor(inst.id)
            if (prog >= 0) {
                val regs = bank.regionsFor(0, prog, midi, (velocity * 127f).toInt().coerceIn(1, 127))
                if (regs.isNotEmpty()) {
                    return SampleVoice(midi, tag, velocity, regs, bank.data, 1.0f, inst.reverbSend)
                }
            }
        }
        return SynthVoice(midi, velocity, inst, tag)
    }

    @Volatile
    private var running = false

    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun start() {
        if (running) return
        running = true
        audioThread = Thread(::audioLoop, "DLPiano-AudioDSP").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        running = false
        audioThread?.join(500)
        audioThread = null
        audioTrack?.run {
            try {
                stop()
                release()
            } catch (_: Exception) {
            }
        }
        audioTrack = null
    }

    fun noteOn(midi: Int, velocity: Float = 0.85f, instrument: Instrument = Instruments.all.first(), channelTag: Int = 0) {
        eventQueue.add(AudioEvent.NoteOn(midi, velocity.coerceIn(0.15f, 1f), instrument, channelTag))
    }

    fun noteOff(midi: Int, channelTag: Int = 0) {
        eventQueue.add(AudioEvent.NoteOff(midi, channelTag))
    }

    fun setSustain(enabled: Boolean) {
        eventQueue.add(AudioEvent.Sustain(enabled))
    }

    fun triggerDrum(pad: DrumPad, velocity: Float = 0.92f) {
        eventQueue.add(AudioEvent.DrumTrigger(pad, velocity.coerceIn(0.2f, 1f)))
    }

    fun triggerMetronome(accent: Boolean) {
        eventQueue.add(AudioEvent.MetronomeTick(accent))
    }

    fun panic() {
        eventQueue.add(AudioEvent.Panic)
    }

    private fun audioLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)

        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FRAMES_PER_BUFFER * 4)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setBufferSizeInBytes(minBufBytes)
            .build()

        audioTrack = track
        track.play()

        val voices = ArrayList<NoteVoice>(MAX_VOICES)
        val drums = ArrayList<DrumVoice>(16)
        val reverb = StereoHallReverb()
        val mixL = FloatArray(FRAMES_PER_BUFFER)
        val mixR = FloatArray(FRAMES_PER_BUFFER)
        val revInL = FloatArray(FRAMES_PER_BUFFER)
        val revInR = FloatArray(FRAMES_PER_BUFFER)
        val pcm = ShortArray(FRAMES_PER_BUFFER * 2)
        var sustainPedal = false

        while (running) {
            while (true) {
                val ev = eventQueue.poll() ?: break
                when (ev) {
                    is AudioEvent.NoteOn -> {
                        for (i in voices.indices) {
                            val v = voices[i]
                            if (v.midi == ev.midi && v.channelTag == ev.channelTag && !v.released) {
                                v.quickRelease()
                            }
                        }
                        if (voices.size >= MAX_VOICES) {
                            val stealIdx = voices.indexOfFirst { it.released }.let { if (it >= 0) it else 0 }
                            voices.removeAt(stealIdx)
                        }
                        voices.add(createVoice(ev.midi, ev.velocity, ev.instrument, ev.channelTag))
                    }

                    is AudioEvent.NoteOff -> {
                        for (i in voices.indices) {
                            val v = voices[i]
                            if (v.midi == ev.midi && v.channelTag == ev.channelTag && !v.released) {
                                if (sustainPedal) {
                                    v.sustained = true
                                } else {
                                    v.release()
                                }
                            }
                        }
                    }

                    is AudioEvent.Sustain -> {
                        sustainPedal = ev.enabled
                        if (!sustainPedal) {
                            for (i in voices.indices) {
                                val v = voices[i]
                                if (v.sustained) {
                                    v.sustained = false
                                    v.release()
                                }
                            }
                        }
                    }

                    is AudioEvent.DrumTrigger -> {
                        val bank = soundBank
                        val key = SoundFontMapping.drumKeyFor(ev.pad)
                        val regs = if (bank != null && useSampledSounds) {
                            bank.regionsFor(128, 0, key, (ev.velocity * 127f).toInt().coerceIn(1, 127))
                        } else emptyList()
                        if (bank != null && regs.isNotEmpty()) {
                            // Hi-hat choke group: closed/open/pedal cut each other
                            if (key == 42 || key == 44 || key == 46) {
                                for (v in voices) {
                                    if (v.channelTag == 99 && (v.midi == 42 || v.midi == 44 || v.midi == 46)) v.quickRelease()
                                }
                            }
                            if (voices.size >= MAX_VOICES) {
                                val stealIdx = voices.indexOfFirst { it.released }.let { if (it >= 0) it else 0 }
                                voices.removeAt(stealIdx)
                            }
                            voices.add(SampleVoice(key, 99, ev.velocity, regs, bank.data, 1.0f, 0.18f, oneShot = true))
                        } else {
                            if (drums.size >= 16) drums.removeAt(0)
                            drums.add(DrumVoice(ev.pad, ev.velocity))
                        }
                    }

                    is AudioEvent.MetronomeTick -> {
                        drums.add(DrumVoice.metronome(ev.accent))
                    }

                    is AudioEvent.Panic -> {
                        voices.clear()
                        drums.clear()
                        sustainPedal = false
                    }
                }
            }

            mixL.fill(0f)
            mixR.fill(0f)
            revInL.fill(0f)
            revInR.fill(0f)

            var vi = voices.size - 1
            while (vi >= 0) {
                if (!voices[vi].render(mixL, mixR, revInL, revInR, FRAMES_PER_BUFFER)) {
                    voices.removeAt(vi)
                }
                vi--
            }

            var di = drums.size - 1
            while (di >= 0) {
                if (!drums[di].render(mixL, mixR, revInL, revInR, FRAMES_PER_BUFFER)) {
                    drums.removeAt(di)
                }
                di--
            }

            val vol = masterVolume
            val wet = reverbAmount
            for (i in 0 until FRAMES_PER_BUFFER) {
                val (rL, rR) = reverb.process(revInL[i], revInR[i])
                val outL = softClip((mixL[i] + rL * wet) * vol)
                val outR = softClip((mixR[i] + rR * wet) * vol)
                pcm[i * 2] = (outL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                pcm[i * 2 + 1] = (outR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            }

            track.write(pcm, 0, pcm.size)
        }
    }

    fun exportToWav(
        events: List<com.daniellucas.dlpiano.data.RecordedNoteEvent>,
        outputFile: File
    ): Boolean {
        if (events.isEmpty()) return false
        val sorted = events.sortedBy { it.timeMs }
        val durationSec = (sorted.last().timeMs / 1000.0) + 2.8
        val totalFrames = (durationSec * SAMPLE_RATE).toInt().coerceAtMost(SAMPLE_RATE * 600)

        val voices = ArrayList<NoteVoice>(MAX_VOICES)
        val reverb = StereoHallReverb()
        val mixL = FloatArray(FRAMES_PER_BUFFER)
        val mixR = FloatArray(FRAMES_PER_BUFFER)
        val revInL = FloatArray(FRAMES_PER_BUFFER)
        val revInR = FloatArray(FRAMES_PER_BUFFER)

        val pcmDataSize = totalFrames * 4
        FileOutputStream(outputFile).use { fos ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray())
            header.putInt(36 + pcmDataSize)
            header.put("WAVE".toByteArray())
            header.put("fmt ".toByteArray())
            header.putInt(16)
            header.putShort(1)
            header.putShort(2)
            header.putInt(SAMPLE_RATE)
            header.putInt(SAMPLE_RATE * 4)
            header.putShort(4)
            header.putShort(16)
            header.put("data".toByteArray())
            header.putInt(pcmDataSize)
            fos.write(header.array())

            val byteBuf = ByteArray(FRAMES_PER_BUFFER * 4)
            var eventIndex = 0
            var frame = 0

            while (frame < totalFrames) {
                val chunk = min(FRAMES_PER_BUFFER, totalFrames - frame)
                val currentMs = (frame * 1000L) / SAMPLE_RATE

                while (eventIndex < sorted.size && sorted[eventIndex].timeMs <= currentMs) {
                    val ev = sorted[eventIndex++]
                    if (ev.isNoteOn) {
                        val inst = Instruments.byId(ev.instrumentId)
                        if (voices.size >= MAX_VOICES) voices.removeAt(0)
                        voices.add(createVoice(ev.midi, ev.velocity, inst, 0))
                    } else {
                        voices.forEach { if (it.midi == ev.midi && !it.released) it.release() }
                    }
                }

                mixL.fill(0f, 0, chunk)
                mixR.fill(0f, 0, chunk)
                revInL.fill(0f, 0, chunk)
                revInR.fill(0f, 0, chunk)

                var vi = voices.size - 1
                while (vi >= 0) {
                    if (!voices[vi].render(mixL, mixR, revInL, revInR, chunk)) {
                        voices.removeAt(vi)
                    }
                    vi--
                }

                for (i in 0 until chunk) {
                    val (rL, rR) = reverb.process(revInL[i], revInR[i])
                    val sL = (softClip((mixL[i] + rL * 0.34f) * 0.9f) * 32767f).toInt().coerceIn(-32768, 32767)
                    val sR = (softClip((mixR[i] + rR * 0.34f) * 0.9f) * 32767f).toInt().coerceIn(-32768, 32767)
                    val idx = i * 4
                    byteBuf[idx] = (sL and 0xFF).toByte()
                    byteBuf[idx + 1] = ((sL shr 8) and 0xFF).toByte()
                    byteBuf[idx + 2] = (sR and 0xFF).toByte()
                    byteBuf[idx + 3] = ((sR shr 8) and 0xFF).toByte()
                }
                fos.write(byteBuf, 0, chunk * 4)
                frame += chunk
            }
        }
        return true
    }

    private fun softClip(x: Float): Float = tanh(x * 0.95f)

    /**
     * Simple 2-pole resonant bandpass/lowpass biquad helper for realistic acoustic body & formant filters.
     */
    private class Biquad {
        private var b0 = 1f; private var b1 = 0f; private var b2 = 0f
        private var a1 = 0f; private var a2 = 0f
        private var z1 = 0f; private var z2 = 0f

        fun setLowpass(freqHz: Float, q: Float = 0.707f) {
            val f = freqHz.coerceIn(40f, SAMPLE_RATE * 0.45f)
            val w0 = (TWO_PI * f / SAMPLE_RATE).toFloat()
            val cosW = cos(w0)
            val alpha = sin(w0) / (2f * q.coerceAtLeast(0.2f))
            val a0 = 1f + alpha
            b0 = ((1f - cosW) * 0.5f) / a0
            b1 = (1f - cosW) / a0
            b2 = b0
            a1 = (-2f * cosW) / a0
            a2 = (1f - alpha) / a0
        }

        fun setBandpass(freqHz: Float, q: Float = 2.0f) {
            val f = freqHz.coerceIn(50f, SAMPLE_RATE * 0.45f)
            val w0 = (TWO_PI * f / SAMPLE_RATE).toFloat()
            val cosW = cos(w0)
            val alpha = sin(w0) / (2f * q.coerceAtLeast(0.3f))
            val a0 = 1f + alpha
            b0 = alpha / a0
            b1 = 0f
            b2 = -alpha / a0
            a1 = (-2f * cosW) / a0
            a2 = (1f - alpha) / a0
        }

        fun process(x: Float): Float {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }
    }

    /**
     * Individual Polyphonic Voice with instrument-accurate acoustic synthesis.
     */
    private class SynthVoice(
        midi: Int,
        val velocity: Float,
        val inst: Instrument,
        channelTag: Int
    ) : NoteVoice(midi, channelTag) {
        private val baseFreq = 440.0 * 2.0.pow((midi - 69) / 12.0)
        private val dt = 1.0 / SAMPLE_RATE

        // Stereo panning across the keyboard (A0 left -> C8 right)
        private val pan = ((midi - 21) / 87.0f).coerceIn(0.08f, 0.92f)
        private val panL = cos(pan * PI * 0.5).toFloat()
        private val panR = sin(pan * PI * 0.5).toFloat()

        // Pitch-scaled decay factor: low notes ring much longer than high treble notes!
        private val pitchDecayScale = 2.0.pow((60 - midi) / 28.0).toFloat().coerceIn(0.22f, 2.8f)

        // ADSR envelope state
        private var envStage = 0 // 0=A, 1=D, 2=S, 3=R
        private var envLevel = 0.0f
        private val attackStep = 1.0f / (inst.attackSec * SAMPLE_RATE).coerceAtLeast(12f)
        private val effDecaySec = (inst.decaySec * pitchDecayScale).coerceIn(0.15f, 8.0f)
        private val decayCoeff = exp(-4.6 / (effDecaySec * SAMPLE_RATE).coerceAtLeast(120f)).toFloat()
        private var releaseCoeff = exp(-5.2 / ((inst.releaseSec * sqrt(pitchDecayScale)) * SAMPLE_RATE).coerceAtLeast(100f)).toFloat()

        // Piano multi-partial phases & independent per-partial decay envelopes (8 partials + 2 unison strings)
        private val partialPhases = DoubleArray(8)
        private val partialFreqs = DoubleArray(8)
        private val partialAmps = FloatArray(8)
        private val partialEnvs = FloatArray(8) { 1f }
        private val partialDecays = FloatArray(8)
        private var unisonPhaseA = 0.0
        private var unisonPhaseB = 0.0

        // General oscillator phases
        private var phase1 = 0.0
        private var phase2 = 0.0
        private var phase3 = 0.0
        private var lfoPhase = 0.0
        private var ageSamples = 0

        // Acoustic filters
        private val mainLp = Biquad()
        private val formant1 = Biquad()
        private val formant2 = Biquad()
        private val hammerBp = Biquad()

        // Fractional-delay Karplus-Strong plucked string state
        private val ksBuffer: FloatArray?
        private var ksWriteIdx = 0
        private val ksDelayInt: Int
        private val ksDelayFrac: Float
        private var ksLpState = 0f
        private val ksLpAlpha: Float

        private var rngState = (midi * 73856093) xor (System.nanoTime().toInt())

        init {
            when (inst.synthType) {
                SynthType.GRAND_PIANO, SynthType.BRIGHT_PIANO -> {
                    val isBright = (inst.synthType == SynthType.BRIGHT_PIANO)
                    // Subtle steel-string inharmonicity (keeps high notes pure and in tune)
                    val stiffnessB = 0.00006 * 2.0.pow((midi - 48) / 18.0).coerceIn(0.2, 6.0)
                    val velBright = 0.50f + 0.50f * velocity
                    val baseWeights = if (isBright) {
                        floatArrayOf(1.00f, 0.58f, 0.34f, 0.19f, 0.11f, 0.065f, 0.038f, 0.020f)
                    } else {
                        floatArrayOf(1.00f, 0.48f, 0.25f, 0.12f, 0.062f, 0.032f, 0.016f, 0.008f)
                    }
                    for (k in 0 until 8) {
                        val n = k + 1
                        val f = baseFreq * n * sqrt(1.0 + stiffnessB * n * n)
                        partialFreqs[k] = if (f < SAMPLE_RATE * 0.44) f else 0.0
                        val velScale = velBright.pow(k * 0.50f)
                        val bassBoost = if (midi < 48 && k in 1..2) 1.25f else 1.0f
                        partialAmps[k] = baseWeights[k] * velScale * bassBoost
                        val partialTauSec = (effDecaySec / (1.0 + k * (if (isBright) 0.65 else 0.90))).coerceAtLeast(0.06)
                        partialDecays[k] = exp(-1.0 / (partialTauSec * SAMPLE_RATE)).toFloat()
                    }
                    hammerBp.setBandpass((baseFreq.toFloat() * 2.4f).coerceIn(280f, 2800f), 1.3f)
                    mainLp.setLowpass((1800f + 6800f * velocity * inst.brightness).coerceIn(1000f, 10500f), 0.707f)
                }

                SynthType.HARPSICHORD -> {
                    for (k in 0 until 8) {
                        val n = k + 1
                        val f = baseFreq * n
                        partialFreqs[k] = if (f < SAMPLE_RATE * 0.44) f else 0.0
                        partialAmps[k] = (1.0f / n.toFloat().pow(0.75f)) * (if (n % 2 == 1) 1.0f else 0.72f)
                        val tau = (effDecaySec / (1.0 + k * 0.45)).coerceAtLeast(0.05)
                        partialDecays[k] = exp(-1.0 / (tau * SAMPLE_RATE)).toFloat()
                    }
                    hammerBp.setBandpass(4200f, 1.8f)
                    mainLp.setLowpass(9000f, 0.8f)
                }

                SynthType.VIOLIN -> {
                    // Violin body wooden formant resonances
                    formant1.setBandpass(480f, 2.2f)
                    formant2.setBandpass(2450f, 2.8f)
                    mainLp.setLowpass(5200f, 0.75f)
                }

                SynthType.CELLO -> {
                    formant1.setBandpass(210f, 2.0f)
                    formant2.setBandpass(980f, 2.4f)
                    mainLp.setLowpass(2800f, 0.75f)
                }

                SynthType.FLUTE -> {
                    hammerBp.setBandpass((baseFreq.toFloat() * 2.2f).coerceIn(600f, 4500f), 2.5f)
                    mainLp.setLowpass(4800f, 0.7f)
                }

                SynthType.SAXOPHONE -> {
                    formant1.setBandpass(620f, 2.1f)
                    formant2.setBandpass(1850f, 2.4f)
                    mainLp.setLowpass(3600f, 0.85f)
                }

                SynthType.TRUMPET -> {
                    formant1.setBandpass(1250f, 2.2f)
                    mainLp.setLowpass(5800f, 0.9f)
                }

                SynthType.CHOIR_PAD -> {
                    // Vowel "Aah / Ooh" vocal formants
                    formant1.setBandpass(650f, 3.2f)
                    formant2.setBandpass(1180f, 3.8f)
                    mainLp.setLowpass(2900f, 0.7f)
                }

                else -> {
                    mainLp.setLowpass(6500f, 0.72f)
                }
            }

            // Initialize fractional-delay Karplus-Strong for plucked strings
            val isKs = inst.synthType == SynthType.ACOUSTIC_GUITAR ||
                inst.synthType == SynthType.OVERDRIVE_GUITAR ||
                inst.synthType == SynthType.ELECTRIC_BASS ||
                inst.synthType == SynthType.HARP
            if (isKs) {
                ksLpAlpha = (0.35f + 0.55f * inst.brightness).coerceIn(0.30f, 0.90f)
                // Compensate accurately for 1-pole loop filter group delay so every note is concert-in-tune!
                val lpPhaseDelay = (1.0 - ksLpAlpha) / ksLpAlpha
                val exactDelay = (SAMPLE_RATE / baseFreq) - lpPhaseDelay
                ksDelayInt = exactDelay.toInt().coerceIn(6, 4092)
                ksDelayFrac = (exactDelay - ksDelayInt).toFloat().coerceIn(0f, 0.999f)
                val bufSize = ksDelayInt + 4
                val buf = FloatArray(bufSize)

                // Pick-position comb excitation (1/5th of string for guitar, 1/2 for harp/bass)
                val pickRatio = when (inst.synthType) {
                    SynthType.ACOUSTIC_GUITAR -> 0.22f
                    SynthType.OVERDRIVE_GUITAR -> 0.16f
                    SynthType.ELECTRIC_BASS -> 0.35f
                    else -> 0.42f
                }
                val raw = FloatArray(bufSize)
                var smooth = 0f
                val smoothAlpha = when (inst.synthType) {
                    SynthType.ELECTRIC_BASS -> 0.25f
                    SynthType.ACOUSTIC_GUITAR -> 0.55f
                    SynthType.HARP -> 0.65f
                    else -> 0.80f
                }
                for (i in 0 until bufSize) {
                    val n = nextNoise()
                    smooth += smoothAlpha * (n - smooth)
                    raw[i] = smooth
                }
                // Apply pick-position comb notch + remove DC
                val pickDelay = (ksDelayInt * pickRatio).toInt().coerceAtLeast(1)
                var mean = 0f
                for (i in 0 until bufSize) {
                    val v = raw[i] - 0.65f * raw[(i - pickDelay + bufSize) % bufSize]
                    buf[i] = v
                    mean += v
                }
                mean /= bufSize
                for (i in 0 until bufSize) {
                    buf[i] = (buf[i] - mean) * velocity * 1.45f
                }
                ksBuffer = buf
                // Acoustic body warmth filter
                if (inst.synthType == SynthType.ACOUSTIC_GUITAR) {
                    formant1.setBandpass(220f, 1.8f)
                    mainLp.setLowpass(5600f, 0.72f)
                } else if (inst.synthType == SynthType.OVERDRIVE_GUITAR) {
                    mainLp.setLowpass(3300f, 0.95f) // Guitar speaker cabinet roll-off
                } else if (inst.synthType == SynthType.ELECTRIC_BASS) {
                    mainLp.setLowpass(1400f, 0.8f)
                }
            } else {
                ksBuffer = null
                ksDelayInt = 0
                ksDelayFrac = 0f
                ksLpAlpha = 0.7f
            }
        }

        private fun nextNoise(): Float {
            rngState = rngState * 1664525 + 1013904223
            return ((rngState ushr 8) and 0xFFFFFF) / 8388608f - 1f
        }

        override fun release() {
            if (!released) {
                released = true
                envStage = 3
            }
        }

        override fun quickRelease() {
            released = true
            envStage = 3
            releaseCoeff = exp(-5.2 / (0.035 * SAMPLE_RATE)).toFloat()
        }

        override fun render(
            mixL: FloatArray,
            mixR: FloatArray,
            revL: FloatArray,
            revR: FloatArray,
            frames: Int
        ): Boolean {
            val detuneRatio = 2.0.pow(inst.detuneCents / 1200.0)
            val detuneRatioDown = 1.0 / detuneRatio
            val ampBase = velocity * inst.gain * 0.25f
            val revSend = inst.reverbSend

            for (i in 0 until frames) {
                // Update master ADSR envelope
                when (envStage) {
                    0 -> {
                        envLevel += attackStep
                        if (envLevel >= 1.0f) {
                            envLevel = 1.0f
                            envStage = 1
                        }
                    }

                    1 -> {
                        envLevel = inst.sustainLevel + (envLevel - inst.sustainLevel) * decayCoeff
                        if (inst.sustainLevel > 0f && envLevel <= inst.sustainLevel + 0.001f) {
                            envLevel = inst.sustainLevel
                            envStage = 2
                        }
                    }

                    2 -> {
                        if (inst.synthType == SynthType.ELECTRIC_PIANO ||
                            inst.synthType == SynthType.ELECTRIC_BASS
                        ) {
                            envLevel *= 0.99992f
                        }
                    }

                    3 -> {
                        envLevel *= releaseCoeff
                    }
                }

                if ((envStage == 3 || envStage == 1) && envLevel < 0.00035f) {
                    return false
                }

                // Vibrato / Tremolo LFO
                var freq = baseFreq
                var tremMod = 1.0f
                if (inst.vibratoRate > 0f || inst.tremoloRate > 0f) {
                    val lfo = sin(lfoPhase).toFloat()
                    val rate = if (inst.vibratoRate > 0f) inst.vibratoRate else inst.tremoloRate
                    lfoPhase += TWO_PI * rate * dt
                    if (inst.vibratoRate > 0f) {
                        val vibFade = (ageSamples / (SAMPLE_RATE * 0.22f)).coerceIn(0f, 1f)
                        freq *= (1.0 + lfo * inst.vibratoDepth * vibFade)
                    }
                    if (inst.tremoloRate > 0f) {
                        tremMod = 1.0f - inst.tremoloDepth * (0.5f + 0.5f * lfo)
                    }
                }

                val pInc = TWO_PI * freq * dt
                val sample: Float = when (inst.synthType) {
                    SynthType.GRAND_PIANO, SynthType.BRIGHT_PIANO -> {
                        // 8 stiff-string partials with independent decay + 3-string unison chorus
                        var sum = 0f
                        for (k in 0 until 8) {
                            val pf = partialFreqs[k]
                            if (pf > 0.0) {
                                sum += sin(partialPhases[k]).toFloat() * partialAmps[k] * partialEnvs[k]
                                partialPhases[k] += TWO_PI * pf * dt
                                partialEnvs[k] *= partialDecays[k]
                            }
                        }
                        // Subtle 3-string unison beating on the fundamental (signature grand piano shimmer!)
                        unisonPhaseA += pInc * detuneRatio
                        unisonPhaseB += pInc * detuneRatioDown
                        val unison = (sin(unisonPhaseA) + sin(unisonPhaseB)).toFloat() * 0.26f * partialEnvs[0]

                        // Felt hammer strike transient (first ~14ms)
                        val hammer = if (ageSamples < 620) {
                            val hEnv = exp(-ageSamples / 110.0).toFloat()
                            hammerBp.process(nextNoise()) * hEnv * (0.28f + 0.55f * velocity)
                        } else 0f

                        mainLp.process((sum * 0.52f + unison + hammer))
                    }

                    SynthType.ELECTRIC_PIANO -> {
                        // Authentic Rhodes tine (FM bell at 7x ratio decaying fast) + warm fundamental body
                        val tineEnv = exp(-ageSamples / (SAMPLE_RATE * 0.14)).toFloat()
                        val barkEnv = exp(-ageSamples / (SAMPLE_RATE * 0.06)).toFloat()
                        val mod = sin(phase2) * (1.25f * velocity * tineEnv)
                        val carrier = sin(phase1 + mod) * 0.72 +
                            sin(phase1 * 2.0) * 0.14 * barkEnv * velocity +
                            sin(phase1 * 3.0) * 0.08 * tineEnv
                        phase1 += pInc
                        phase2 += pInc * 7.0
                        tanh(carrier.toFloat() * (1.0f + 0.35f * velocity)) * 0.92f
                    }

                    SynthType.HARPSICHORD -> {
                        var sum = 0f
                        for (k in 0 until 8) {
                            val pf = partialFreqs[k]
                            if (pf > 0.0) {
                                sum += sin(partialPhases[k]).toFloat() * partialAmps[k] * partialEnvs[k]
                                partialPhases[k] += TWO_PI * pf * dt
                                partialEnvs[k] *= partialDecays[k]
                            }
                        }
                        val quill = if (ageSamples < 240) {
                            hammerBp.process(nextNoise()) * exp(-ageSamples / 45.0).toFloat() * 0.45f
                        } else 0f
                        mainLp.process(sum * 0.42f + quill)
                    }

                    SynthType.PIPE_ORGAN -> {
                        // Cathedral registration with strong 8' fundamental so pitch is always crystal clear
                        val s = sin(phase1 * 0.5) * 0.15 +
                            sin(phase1) * 0.56 +
                            sin(phase2 * 2.0) * 0.24 +
                            sin(phase1 * 3.0) * 0.11 +
                            sin(phase2 * 4.0) * 0.09 +
                            sin(phase1 * 5.0) * 0.04
                        phase1 += pInc
                        phase2 += pInc * detuneRatio
                        s.toFloat() * 0.80f
                    }

                    SynthType.HAMMOND_ORGAN -> {
                        // Jazz drawbars with strong 8' fundamental + 3rd harmonic percussion key-click
                        val clickEnv = exp(-ageSamples / (SAMPLE_RATE * 0.042)).toFloat()
                        val s = sin(phase1 * 0.5) * 0.18 +
                            sin(phase1) * 0.58 +
                            sin(phase1 * 2.0) * 0.24 +
                            sin(phase1 * 3.0) * 0.34 * clickEnv
                        phase1 += pInc
                        tanh(s.toFloat() * 1.12f) * 0.85f
                    }

                    SynthType.ACOUSTIC_GUITAR, SynthType.HARP -> {
                        val ks = renderKarplusStrong(
                            damp = if (inst.synthType == SynthType.HARP) 0.9978f else 0.9958f,
                            brightness = inst.brightness
                        )
                        if (inst.synthType == SynthType.ACOUSTIC_GUITAR) {
                            val body = formant1.process(ks) * 0.38f
                            mainLp.process(ks + body)
                        } else {
                            ks * 1.1f
                        }
                    }

                    SynthType.OVERDRIVE_GUITAR -> {
                        val ks = renderKarplusStrong(damp = 0.9975f, brightness = 0.88f)
                        // Asymmetric tube-amp saturation + speaker cabinet filter
                        val driven = tanh((ks * 4.2f) + 0.12f) - 0.11f
                        mainLp.process(driven) * 0.85f
                    }

                    SynthType.ELECTRIC_BASS -> {
                        val ks = renderKarplusStrong(damp = 0.9955f, brightness = 0.42f)
                        // Reinforce clean sub fundamental for punchy studio bass
                        val sub = sin(phase1).toFloat() * 0.35f * envLevel
                        phase1 += pInc
                        mainLp.process(ks * 0.95f + sub) * 1.15f
                    }

                    SynthType.VIOLIN, SynthType.CELLO -> {
                        val raw = (saw(phase1) * 0.58f + saw(phase2) * 0.42f)
                        phase1 += pInc
                        phase2 += pInc * 1.0022
                        // Subtle bow rosin scratch during attack
                        val rosin = if (ageSamples < 2400) nextNoise() * 0.04f * (1f - ageSamples / 2400f) else 0f
                        val body = formant1.process(raw) * 0.75f + formant2.process(raw) * 0.55f + raw * 0.25f
                        mainLp.process(body + rosin)
                    }

                    SynthType.FLUTE -> {
                        // Breath chiff on attack + pure hollow flute tone
                        val chiffEnv = exp(-ageSamples / (SAMPLE_RATE * 0.055)).toFloat()
                        val breath = hammerBp.process(nextNoise()) * (0.08f + 0.35f * chiffEnv)
                        val tone = sin(phase1) * 0.82 + sin(phase1 * 2.0) * 0.14 + sin(phase1 * 3.0) * 0.03
                        phase1 += pInc
                        mainLp.process(tone.toFloat() + breath)
                    }

                    SynthType.SAXOPHONE -> {
                        // Warm reed waveform + resonant horn formants
                        val raw = saw(phase1) * 0.55f + sin(phase1).toFloat() * 0.35f + (if (sin(phase1) >= 0.0) 0.18f else -0.18f)
                        phase1 += pInc
                        val shaped = formant1.process(raw) * 0.65f + formant2.process(raw) * 0.45f + raw * 0.32f
                        mainLp.process(tanh(shaped * 1.1f))
                    }

                    SynthType.TRUMPET -> {
                        // Classic FM brass flare (modulation index swells rapidly on attack)
                        val flare = (1f - exp(-ageSamples / (SAMPLE_RATE * 0.045)).toFloat()) * velocity
                        val mod = sin(phase1) * (1.85f * flare)
                        val brass = sin(phase1 + mod).toFloat() * 0.72f + saw(phase1) * 0.28f * flare
                        phase1 += pInc
                        mainLp.process(brass + formant1.process(brass) * 0.45f)
                    }

                    SynthType.MARIMBA -> {
                        // Authentic rosewood bar partials: 1.0, 3.98 (2 octaves), 9.2
                        val h2Env = exp(-ageSamples / (SAMPLE_RATE * 0.055)).toFloat()
                        val h3Env = exp(-ageSamples / (SAMPLE_RATE * 0.018)).toFloat()
                        val bar = sin(phase1) * 0.88 +
                            sin(phase1 * 3.98) * 0.28 * h2Env +
                            sin(phase1 * 9.2) * 0.10 * h3Env
                        phase1 += pInc
                        bar.toFloat()
                    }

                    SynthType.MUSIC_BOX -> {
                        // Exact fundamental pitch + sparkling bell overtone
                        val chimeEnv = exp(-ageSamples / (SAMPLE_RATE * 0.15)).toFloat()
                        val mod = sin(phase2) * 1.5f * chimeEnv
                        val tine = sin(phase1 + mod) * 0.78 + sin(phase1 * 3.01) * 0.16 * chimeEnv
                        phase1 += pInc
                        phase2 += pInc * 3.5
                        tine.toFloat()
                    }

                    SynthType.SUPERSAW_SYNTH -> {
                        val s = (saw(phase1) + saw(phase2) + saw(phase3) + sin(phase1 * 0.5).toFloat() * 0.45f) * 0.34f
                        phase1 += pInc
                        phase2 += pInc * detuneRatio
                        phase3 += pInc * detuneRatioDown
                        mainLp.process(s)
                    }

                    SynthType.CHOIR_PAD -> {
                        val s = (saw(phase1) + saw(phase2) + saw(phase3)) * 0.32f
                        phase1 += pInc
                        phase2 += pInc * detuneRatio
                        phase3 += pInc * detuneRatioDown
                        val vocal = formant1.process(s) * 1.1f + formant2.process(s) * 0.85f + sin(phase1).toFloat() * 0.25f
                        mainLp.process(vocal)
                    }
                }

                val out = sample * envLevel * tremMod * ampBase
                val l = out * panL
                val r = out * panR
                mixL[i] += l
                mixR[i] += r
                revL[i] += l * revSend
                revR[i] += r * revSend

                ageSamples++
            }
            return true
        }

        private fun renderKarplusStrong(damp: Float, brightness: Float): Float {
            val buf = ksBuffer ?: return 0f
            val len = buf.size
            val readIdx0 = (ksWriteIdx - ksDelayInt + len) % len
            val readIdx1 = (readIdx0 - 1 + len) % len
            // Linear fractional delay interpolation for crystal-clear tuning across all octaves!
            val delayed = buf[readIdx0] * (1f - ksDelayFrac) + buf[readIdx1] * ksDelayFrac

            // 1-pole string damping filter using exact pre-compensated alpha
            ksLpState += ksLpAlpha * (delayed - ksLpState)
            val feedback = ksLpState * damp

            buf[ksWriteIdx] = feedback
            ksWriteIdx = (ksWriteIdx + 1) % len
            return delayed * 1.25f
        }

        private fun saw(phase: Double): Float {
            val wrapped = (phase % TWO_PI) / TWO_PI
            return (wrapped * 2.0 - 1.0).toFloat()
        }
    }

    /**
     * Synthesized 12-Piece Acoustic Drum Kit + Metronome Click.
     */
    private class DrumVoice(
        private val pad: DrumPad?,
        private val velocity: Float,
        private val isMetronome: Boolean = false,
        private val metroAccent: Boolean = false
    ) {
        companion object {
            fun metronome(accent: Boolean) = DrumVoice(null, 0.8f, isMetronome = true, metroAccent = accent)
        }

        private var age = 0
        private var phase = 0.0
        private var phase2 = 0.0
        private var hpPrev = 0f
        private var hpOut = 0f
        private var rng = System.nanoTime().toInt() xor 0x5A3C91

        private val maxSamples = when {
            isMetronome -> (SAMPLE_RATE * 0.05).toInt()
            pad == DrumPad.CRASH -> (SAMPLE_RATE * 1.5).toInt()
            pad == DrumPad.RIDE -> (SAMPLE_RATE * 0.95).toInt()
            pad == DrumPad.HIHAT_OPEN -> (SAMPLE_RATE * 0.44).toInt()
            pad == DrumPad.KICK || pad == DrumPad.TOM_FLOOR -> (SAMPLE_RATE * 0.52).toInt()
            pad == DrumPad.TOM_HIGH || pad == DrumPad.TOM_MID -> (SAMPLE_RATE * 0.38).toInt()
            else -> (SAMPLE_RATE * 0.25).toInt()
        }

        private fun noise(): Float {
            rng = rng * 1664525 + 1013904223
            return ((rng ushr 8) and 0xFFFFFF) / 8388608f - 1f
        }

        private fun highpass(x: Float, alpha: Float): Float {
            hpOut = alpha * (hpOut + x - hpPrev)
            hpPrev = x
            return hpOut
        }

        fun render(
            mixL: FloatArray,
            mixR: FloatArray,
            revL: FloatArray,
            revR: FloatArray,
            frames: Int
        ): Boolean {
            for (i in 0 until frames) {
                if (age >= maxSamples) return false
                val t = age.toFloat() / SAMPLE_RATE
                val s: Float = if (isMetronome) {
                    val f = if (metroAccent) 1560.0 else 1040.0
                    val env = exp(-t * 85.0).toFloat()
                    phase += TWO_PI * f / SAMPLE_RATE
                    sin(phase).toFloat() * env * 0.5f
                } else {
                    when (pad!!) {
                        DrumPad.KICK -> {
                            val freq = 46.0 + 135.0 * exp(-t * 30.0)
                            phase += TWO_PI * freq / SAMPLE_RATE
                            val env = exp(-t * 7.2).toFloat()
                            val beater = if (age < 150) noise() * (1f - age / 150f) * 0.35f else 0f
                            tanh((sin(phase).toFloat() * env * 1.7f + beater)) * 0.80f
                        }

                        DrumPad.SNARE -> {
                            val bodyEnv = exp(-t * 20.0).toFloat()
                            val nEnv = exp(-t * 13.5).toFloat()
                            phase += TWO_PI * (190.0 + 55.0 * exp(-t * 38.0)) / SAMPLE_RATE
                            val nz = highpass(noise(), 0.78f)
                            (sin(phase).toFloat() * bodyEnv * 0.56f + nz * nEnv * 0.68f) * 0.78f
                        }

                        DrumPad.CLAP -> {
                            val burst = if (t < 0.012f || (t in 0.018f..0.028f) || (t in 0.032f..0.042f)) 1f else 0.7f
                            val env = exp(-t * 18.0).toFloat() * burst
                            highpass(noise(), 0.85f) * env * 0.72f
                        }

                        DrumPad.RIM -> {
                            phase += TWO_PI * 1680.0 / SAMPLE_RATE
                            sin(phase).toFloat() * exp(-t * 72.0).toFloat() * 0.65f
                        }

                        DrumPad.HIHAT_CLOSED -> {
                            highpass(noise(), 0.94f) * exp(-t * 48.0).toFloat() * 0.52f
                        }

                        DrumPad.HIHAT_OPEN -> {
                            highpass(noise(), 0.94f) * exp(-t * 8.0).toFloat() * 0.46f
                        }

                        DrumPad.CRASH -> {
                            highpass(noise(), 0.90f) * exp(-t * 2.6).toFloat() * 0.50f
                        }

                        DrumPad.RIDE -> {
                            phase += TWO_PI * 520.0 / SAMPLE_RATE
                            phase2 += TWO_PI * 782.0 / SAMPLE_RATE
                            val metal = (sin(phase) * sin(phase2)).toFloat() * 0.32f + highpass(noise(), 0.93f) * 0.42f
                            metal * exp(-t * 3.6).toFloat() * 0.46f
                        }

                        DrumPad.TOM_HIGH -> {
                            phase += TWO_PI * (180.0 + 135.0 * exp(-t * 18.0)) / SAMPLE_RATE
                            sin(phase).toFloat() * exp(-t * 9.5).toFloat() * 0.74f
                        }

                        DrumPad.TOM_MID -> {
                            phase += TWO_PI * (132.0 + 98.0 * exp(-t * 16.0)) / SAMPLE_RATE
                            sin(phase).toFloat() * exp(-t * 8.2).toFloat() * 0.75f
                        }

                        DrumPad.TOM_FLOOR -> {
                            phase += TWO_PI * (80.0 + 62.0 * exp(-t * 14.0)) / SAMPLE_RATE
                            sin(phase).toFloat() * exp(-t * 6.2).toFloat() * 0.78f
                        }

                        DrumPad.COWBELL -> {
                            phase += TWO_PI * 560.0 / SAMPLE_RATE
                            phase2 += TWO_PI * 845.0 / SAMPLE_RATE
                            val sq1 = if (sin(phase) >= 0) 0.5f else -0.5f
                            val sq2 = if (sin(phase2) >= 0) 0.5f else -0.5f
                            (sq1 + sq2) * exp(-t * 14.0).toFloat() * 0.44f
                        }
                    }
                }

                val out = s * velocity
                mixL[i] += out
                mixR[i] += out
                if (!isMetronome) {
                    revL[i] += out * 0.18f
                    revR[i] += out * 0.18f
                }
                age++
            }
            return true
        }
    }

    /**
     * Smooth Stereo Hall Reverb (4 damped comb filters + 2 all-pass diffusers per channel).
     */
    private class StereoHallReverb {
        private val combDelaysL = intArrayOf(1116, 1188, 1277, 1356)
        private val combDelaysR = intArrayOf(1139, 1211, 1300, 1379)
        private val combBufL = Array(4) { FloatArray(combDelaysL[it]) }
        private val combBufR = Array(4) { FloatArray(combDelaysR[it]) }
        private val combIdxL = IntArray(4)
        private val combIdxR = IntArray(4)
        private val combDampL = FloatArray(4)
        private val combDampR = FloatArray(4)
        private val apBufL = FloatArray(556)
        private val apBufR = FloatArray(579)
        private var apIdxL = 0
        private var apIdxR = 0
        private val feedback = 0.76f
        private val damp = 0.35f

        fun process(inL: Float, inR: Float): Pair<Float, Float> {
            var outL = 0f
            var outR = 0f
            for (c in 0 until 4) {
                val bL = combBufL[c]
                val iL = combIdxL[c]
                val yL = bL[iL]
                combDampL[c] = yL * (1f - damp) + combDampL[c] * damp
                bL[iL] = inL + combDampL[c] * feedback
                combIdxL[c] = (iL + 1) % bL.size
                outL += yL

                val bR = combBufR[c]
                val iR = combIdxR[c]
                val yR = bR[iR]
                combDampR[c] = yR * (1f - damp) + combDampR[c] * damp
                bR[iR] = inR + combDampR[c] * feedback
                combIdxR[c] = (iR + 1) % bR.size
                outR += yR
            }
            outL *= 0.25f
            outR *= 0.25f

            // All-pass diffuser for silky concert hall tail
            val apOutL = apBufL[apIdxL] - outL * 0.5f
            apBufL[apIdxL] = outL + apOutL * 0.5f
            apIdxL = (apIdxL + 1) % apBufL.size

            val apOutR = apBufR[apIdxR] - outR * 0.5f
            apBufR[apIdxR] = outR + apOutR * 0.5f
            apIdxR = (apIdxR + 1) % apBufR.size

            return Pair(apOutL, apOutR)
        }
    }
}
