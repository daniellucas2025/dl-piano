package com.daniellucas.dlpiano.audio

import android.content.Context
import android.content.res.AssetManager
import java.io.EOFException
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.pow

/**
 * Base class for any polyphonic voice handled by the audio engine
 * (synthesized fallback voices and real-recording SoundFont sample voices).
 */
internal abstract class NoteVoice(val midi: Int, val channelTag: Int) {
    var released = false
        protected set
    var sustained = false

    abstract fun release()
    abstract fun quickRelease()
    abstract fun render(
        mixL: FloatArray,
        mixR: FloatArray,
        revL: FloatArray,
        revR: FloatArray,
        frames: Int
    ): Boolean
}

/** One playable sample zone (key/velocity range) resolved from a SoundFont preset. */
class SfRegion(
    val keyLo: Int,
    val keyHi: Int,
    val velLo: Int,
    val velHi: Int,
    val start: Int,
    val end: Int,
    val loopStart: Int,
    val loopEnd: Int,
    val sampleRate: Int,
    val rootKey: Int,
    val tuneCents: Double,
    val scaleTuning: Int,
    val amp: Float,
    val pan: Float,        // 0 (left) .. 1 (right)
    val attack: Float,
    val hold: Float,
    val decay: Float,
    val sustain: Float,    // linear amplitude 0..1
    val release: Float,
    val loopMode: Int,     // 0 none, 1 loop, 3 loop until release
    val filterHz: Float
)

/**
 * Minimal pure-Kotlin SoundFont 2 (.sf2) reader: loads real instrument recordings
 * (piano, guitar, violin, drums...) and resolves General MIDI presets into sample regions.
 */
class SoundFontBank private constructor(
    val data: ShortArray,
    private val presetNum: IntArray,
    private val presetBank: IntArray,
    private val presetBag: IntArray,
    private val pbagGen: IntArray,
    private val pgenOper: IntArray,
    private val pgenAmt: IntArray,
    private val instBag: IntArray,
    private val ibagGen: IntArray,
    private val igenOper: IntArray,
    private val igenAmt: IntArray,
    private val shStart: IntArray,
    private val shEnd: IntArray,
    private val shLoopStart: IntArray,
    private val shLoopEnd: IntArray,
    private val shRate: IntArray,
    private val shRoot: IntArray,
    private val shCorr: IntArray,
    private val shType: IntArray
) {

    private val cache = ConcurrentHashMap<Int, List<SfRegion>>()

    /** Resolves (and caches) all regions of a preset; call from a background thread. */
    fun preload(bank: Int, program: Int) {
        cache.getOrPut(bank * 128 + program) { resolvePreset(bank, program) }
    }

    /** Real-time safe lookup (only reads the cache populated by [preload]). */
    fun regionsFor(bank: Int, program: Int, key: Int, vel: Int): List<SfRegion> {
        val all = cache[bank * 128 + program] ?: return emptyList()
        val out = ArrayList<SfRegion>(4)
        for (r in all) {
            if (key in r.keyLo..r.keyHi && vel in r.velLo..r.velHi) out.add(r)
        }
        return out
    }

    private fun s16(v: Int): Int = v.toShort().toInt()

    private fun zonesOf(bagStart: Int, bagEnd: Int, bagGen: IntArray, oper: IntArray, amt: IntArray): List<HashMap<Int, Int>> {
        val out = ArrayList<HashMap<Int, Int>>()
        for (b in bagStart until bagEnd) {
            val g0 = bagGen[b]
            val g1 = bagGen[b + 1]
            val m = HashMap<Int, Int>()
            for (g in g0 until g1) m[oper[g]] = amt[g]
            out.add(m)
        }
        return out
    }

    private fun resolvePreset(bank: Int, program: Int): List<SfRegion> {
        var pi = -1
        for (i in 0 until presetNum.size - 1) {
            if (presetBank[i] == bank && presetNum[i] == program) {
                pi = i
                break
            }
        }
        if (pi < 0) return emptyList()

        val regions = ArrayList<SfRegion>()
        val pZones = zonesOf(presetBag[pi], presetBag[pi + 1], pbagGen, pgenOper, pgenAmt)
        var pGlobal: HashMap<Int, Int>? = null

        for ((zi, pz) in pZones.withIndex()) {
            val instIdx = pz[41]
            if (instIdx == null) {
                if (zi == 0) pGlobal = pz
                continue
            }
            if (instIdx < 0 || instIdx >= instBag.size - 1) continue
            val iZones = zonesOf(instBag[instIdx], instBag[instIdx + 1], ibagGen, igenOper, igenAmt)
            var iGlobal: HashMap<Int, Int>? = null

            for ((ii, iz) in iZones.withIndex()) {
                val sid = iz[53]
                if (sid == null) {
                    if (ii == 0) iGlobal = iz
                    continue
                }
                if (sid < 0 || sid >= shStart.size) continue
                if ((shType[sid] and 0x8000) != 0) continue // ROM sample

                fun ig(op: Int): Int? = iz[op] ?: iGlobal?.get(op)
                fun pg(op: Int): Int? = pz[op] ?: pGlobal?.get(op)
                fun add(op: Int, def: Int = 0): Int = s16(ig(op) ?: def) + s16(pg(op) ?: 0)

                val ik = ig(43)
                val pk = pg(43)
                val iv = ig(44)
                val pv = pg(44)
                val keyLo = max(ik?.and(0xFF) ?: 0, pk?.and(0xFF) ?: 0)
                val keyHi = minOf(ik?.let { (it shr 8) and 0xFF } ?: 127, pk?.let { (it shr 8) and 0xFF } ?: 127)
                val velLo = max(iv?.and(0xFF) ?: 0, pv?.and(0xFF) ?: 0)
                val velHi = minOf(iv?.let { (it shr 8) and 0xFF } ?: 127, pv?.let { (it shr 8) and 0xFF } ?: 127)
                if (keyLo > keyHi || velLo > velHi) continue

                val start = shStart[sid] + s16(ig(0) ?: 0) + 32768 * s16(ig(4) ?: 0)
                val end = shEnd[sid] + s16(ig(1) ?: 0) + 32768 * s16(ig(12) ?: 0)
                val loopS = shLoopStart[sid] + s16(ig(2) ?: 0) + 32768 * s16(ig(45) ?: 0)
                val loopE = shLoopEnd[sid] + s16(ig(3) ?: 0) + 32768 * s16(ig(50) ?: 0)
                if (start < 0 || end > data.size || end - start < 8) continue

                val overRoot = ig(58)?.let { s16(it) } ?: -1
                val root = if (overRoot in 0..127) overRoot else if (shRoot[sid] in 0..127) shRoot[sid] else 60
                val tune = add(51) * 100.0 + add(52) + shCorr[sid]
                val scale = ig(56)?.let { s16(it) } ?: 100

                val attenCb = add(48).coerceIn(0, 1440)
                val amp = 10.0.pow(-attenCb / 200.0).toFloat()
                val panRaw = add(17).coerceIn(-500, 500)
                val panPos = (panRaw + 500) / 1000f

                fun sec(tc: Int): Float = 2.0.pow(tc.coerceIn(-12000, 8000) / 1200.0).toFloat()
                val attack = sec(add(34, -12000))
                val hold = sec(add(35, -12000))
                val decay = sec(add(36, -12000))
                val release = sec(add(38, -12000))
                val sustainCb = add(37).coerceIn(0, 1440)
                val sustain = 10.0.pow(-sustainCb / 200.0).toFloat()

                val fcCents = add(8, 13500).coerceIn(1500, 13500)
                val fcHz = (8.176 * 2.0.pow(fcCents / 1200.0)).toFloat()

                val mode = (ig(54) ?: 0) and 3
                val useLoop = (mode == 1 || mode == 3) && loopE - loopS > 16 && loopE <= end

                regions.add(
                    SfRegion(
                        keyLo, keyHi, velLo, velHi,
                        start, end, loopS, loopE,
                        shRate[sid].coerceAtLeast(8000), root, tune, scale,
                        amp, panPos, attack, hold, decay, sustain, release,
                        if (useLoop) mode else 0, fcHz
                    )
                )
            }
        }
        return regions
    }

    companion object {
        fun load(context: Context, assetPath: String): SoundFontBank? {
            return try {
                context.assets.open(assetPath, AssetManager.ACCESS_STREAMING).buffered(1 shl 16).use { parse(it) }
            } catch (_: Throwable) {
                null
            }
        }

        private class Rd(val s: InputStream) {
            fun fully(b: ByteArray, off: Int = 0, len: Int = b.size) {
                var r = 0
                while (r < len) {
                    val n = s.read(b, off + r, len - r)
                    if (n < 0) throw EOFException()
                    r += n
                }
            }

            fun tag(): String? {
                val b = ByteArray(4)
                val first = s.read()
                if (first < 0) return null
                b[0] = first.toByte()
                fully(b, 1, 3)
                return String(b, Charsets.ISO_8859_1)
            }

            fun int32(): Int {
                val b = ByteArray(4)
                fully(b)
                return (b[0].toInt() and 0xFF) or ((b[1].toInt() and 0xFF) shl 8) or
                    ((b[2].toInt() and 0xFF) shl 16) or ((b[3].toInt() and 0xFF) shl 24)
            }

            fun skip(n: Int) {
                var left = n
                val tmp = ByteArray(8192)
                while (left > 0) {
                    val k = s.read(tmp, 0, minOf(left, tmp.size))
                    if (k < 0) throw EOFException()
                    left -= k
                }
            }

            fun shorts(count: Int): ShortArray {
                val out = ShortArray(count)
                val buf = ByteArray(65536)
                var done = 0
                while (done < count) {
                    val n = minOf(count - done, buf.size / 2)
                    fully(buf, 0, n * 2)
                    var p = 0
                    for (i in 0 until n) {
                        out[done + i] = ((buf[p].toInt() and 0xFF) or (buf[p + 1].toInt() shl 8)).toShort()
                        p += 2
                    }
                    done += n
                }
                return out
            }
        }

        private fun ByteArray.u16(p: Int): Int = (this[p].toInt() and 0xFF) or ((this[p + 1].toInt() and 0xFF) shl 8)
        private fun ByteArray.u32(p: Int): Int = u16(p) or (u16(p + 2) shl 16)

        private fun parse(input: InputStream): SoundFontBank? {
            val rd = Rd(input)
            if (rd.tag() != "RIFF") return null
            rd.int32()
            if (rd.tag() != "sfbk") return null

            var smpl: ShortArray? = null
            val pd = HashMap<String, ByteArray>()

            while (true) {
                val id = rd.tag() ?: break
                val size = rd.int32()
                if (id == "LIST") {
                    val type = rd.tag() ?: break
                    var remaining = size - 4
                    if (type == "sdta" || type == "pdta") {
                        while (remaining >= 8) {
                            val sid = rd.tag() ?: break
                            val ssz = rd.int32()
                            remaining -= 8
                            val padded = ssz + (ssz and 1)
                            if (type == "sdta" && sid == "smpl") {
                                val count = ssz / 2
                                smpl = rd.shorts(count)
                                rd.skip(padded - count * 2)
                            } else if (type == "pdta") {
                                val b = ByteArray(ssz)
                                rd.fully(b)
                                rd.skip(padded - ssz)
                                pd[sid] = b
                            } else {
                                rd.skip(padded)
                            }
                            remaining -= padded
                        }
                        if (remaining > 0) rd.skip(remaining)
                    } else {
                        rd.skip(remaining + (size and 1))
                    }
                } else {
                    rd.skip(size + (size and 1))
                }
            }

            val data = smpl ?: return null
            val phdr = pd["phdr"] ?: return null
            val pbag = pd["pbag"] ?: return null
            val pgen = pd["pgen"] ?: return null
            val inst = pd["inst"] ?: return null
            val ibag = pd["ibag"] ?: return null
            val igen = pd["igen"] ?: return null
            val shdr = pd["shdr"] ?: return null

            val np = phdr.size / 38
            val presetNum = IntArray(np) { phdr.u16(it * 38 + 20) }
            val presetBank = IntArray(np) { phdr.u16(it * 38 + 22) }
            val presetBag = IntArray(np) { phdr.u16(it * 38 + 24) }

            val nb = pbag.size / 4
            val pbagGen = IntArray(nb) { pbag.u16(it * 4) }
            val ng = pgen.size / 4
            val pgenOper = IntArray(ng) { pgen.u16(it * 4) }
            val pgenAmt = IntArray(ng) { pgen.u16(it * 4 + 2) }

            val ni = inst.size / 22
            val instBag = IntArray(ni) { inst.u16(it * 22 + 20) }
            val nib = ibag.size / 4
            val ibagGen = IntArray(nib) { ibag.u16(it * 4) }
            val nig = igen.size / 4
            val igenOper = IntArray(nig) { igen.u16(it * 4) }
            val igenAmt = IntArray(nig) { igen.u16(it * 4 + 2) }

            val ns = shdr.size / 46
            val shStart = IntArray(ns) { shdr.u32(it * 46 + 20) }
            val shEnd = IntArray(ns) { shdr.u32(it * 46 + 24) }
            val shLoopStart = IntArray(ns) { shdr.u32(it * 46 + 28) }
            val shLoopEnd = IntArray(ns) { shdr.u32(it * 46 + 32) }
            val shRate = IntArray(ns) { shdr.u32(it * 46 + 36) }
            val shRoot = IntArray(ns) { shdr[it * 46 + 40].toInt() and 0xFF }
            val shCorr = IntArray(ns) { shdr[it * 46 + 41].toInt() }
            val shType = IntArray(ns) { shdr.u16(it * 46 + 44) }

            return SoundFontBank(
                data, presetNum, presetBank, presetBag, pbagGen, pgenOper, pgenAmt,
                instBag, ibagGen, igenOper, igenAmt,
                shStart, shEnd, shLoopStart, shLoopEnd, shRate, shRoot, shCorr, shType
            )
        }
    }
}

/** Maps DL PIANO instruments to General MIDI program numbers (real recorded presets). */
object SoundFontMapping {
    fun programFor(instrumentId: String): Int = when (instrumentId) {
        "grand_piano" -> 0
        "bright_piano" -> 1
        "electric_piano" -> 4
        "harpsichord" -> 6
        "pipe_organ" -> 19
        "jazz_organ" -> 16
        "acoustic_guitar" -> 24
        "electric_guitar" -> 29
        "electric_bass" -> 33
        "harp" -> 46
        "violin" -> 40
        "cello" -> 42
        "flute" -> 73
        "saxophone" -> 65
        "trumpet" -> 56
        "marimba" -> 12
        "music_box" -> 10
        "synth_lead" -> 81
        "choir_pad" -> 52
        else -> -1
    }

    val allPrograms: List<Int> = listOf(0, 1, 4, 6, 19, 16, 24, 29, 33, 46, 40, 42, 73, 65, 56, 12, 10, 81, 52)

    /** General MIDI percussion key for each DL PIANO drum pad. */
    fun drumKeyFor(pad: DrumPad): Int = when (pad) {
        DrumPad.KICK -> 36
        DrumPad.SNARE -> 38
        DrumPad.CLAP -> 39
        DrumPad.RIM -> 37
        DrumPad.HIHAT_CLOSED -> 42
        DrumPad.HIHAT_OPEN -> 46
        DrumPad.CRASH -> 49
        DrumPad.RIDE -> 51
        DrumPad.TOM_HIGH -> 50
        DrumPad.TOM_MID -> 47
        DrumPad.TOM_FLOOR -> 41
        DrumPad.COWBELL -> 56
    }
}

/**
 * Plays real recorded samples (with loop points, DAHDSR envelope, tuning and pan taken from the SoundFont).
 */
internal class SampleVoice(
    midi: Int,
    channelTag: Int,
    velocity: Float,
    regions: List<SfRegion>,
    private val data: ShortArray,
    gain: Float,
    private val reverbSend: Float,
    private val oneShot: Boolean = false
) : NoteVoice(midi, channelTag) {

    private val sr = 44100.0
    private val master = gain * 0.55f * (0.25f + 0.75f * velocity * velocity)
    private val players = Array(regions.size) { Player(regions[it]) }

    private inner class Player(val r: SfRegion) {
        var pos = r.start.toDouble()
        val inc = r.sampleRate / sr * 2.0.pow(((this@SampleVoice.midi - r.rootKey) * r.scaleTuning + r.tuneCents) / 1200.0)
        var env = 0f
        var stage = 0 // 0 attack, 1 hold, 2 decay, 3 sustain, 4 release
        var holdLeft = (r.hold * sr).toInt()
        val attackStep = 1f / max(r.attack * sr.toFloat(), 6f)
        val decayFactor = 10.0.pow(-5.0 / (max(r.decay, 0.01f) * sr)).toFloat()
        var releaseFactor = 10.0.pow(-5.0 / (r.release.coerceIn(0.04f, 4f) * sr)).toFloat()
        val panL = kotlin.math.cos(r.pan * Math.PI / 2.0).toFloat()
        val panR = kotlin.math.sin(r.pan * Math.PI / 2.0).toFloat()
        val lpA = if (r.filterHz < 17000f) (1.0 - kotlin.math.exp(-2.0 * Math.PI * r.filterHz / sr)).toFloat() else 1f
        var lp = 0f
        var done = false

        fun startRelease(fast: Boolean) {
            if (stage != 4) {
                stage = 4
                if (fast) releaseFactor = 10.0.pow(-5.0 / (0.03 * sr)).toFloat()
            }
        }

        fun render(mixL: FloatArray, mixR: FloatArray, revL: FloatArray, revR: FloatArray, frames: Int): Boolean {
            if (done) return false
            val endIdx = r.end - 1
            for (i in 0 until frames) {
                when (stage) {
                    0 -> {
                        env += attackStep
                        if (env >= 1f) {
                            env = 1f
                            stage = 1
                        }
                    }
                    1 -> {
                        if (holdLeft-- <= 0) stage = if (r.sustain >= 0.999f) 3 else 2
                    }
                    2 -> {
                        env *= decayFactor
                        if (env <= r.sustain) {
                            env = r.sustain
                            stage = 3
                        }
                    }
                    4 -> {
                        env *= releaseFactor
                        if (env < 0.0004f) {
                            done = true
                            return false
                        }
                    }
                }

                val loopActive = r.loopMode == 1 || (r.loopMode == 3 && stage != 4)
                if (loopActive && pos >= r.loopEnd) {
                    pos -= (r.loopEnd - r.loopStart).toDouble()
                }
                if (pos >= endIdx) {
                    done = true
                    return false
                }
                val i0 = pos.toInt()
                val frac = (pos - i0).toFloat()
                val s0 = data[i0].toInt()
                val s1 = data[i0 + 1].toInt()
                var sample = (s0 + (s1 - s0) * frac) / 32768f
                pos += inc

                if (lpA < 1f) {
                    lp += lpA * (sample - lp)
                    sample = lp
                }

                val out = sample * env * r.amp * master
                val l = out * panL * 1.414f
                val rr = out * panR * 1.414f
                mixL[i] += l
                mixR[i] += rr
                revL[i] += l * reverbSend
                revR[i] += rr * reverbSend
            }
            return true
        }
    }

    override fun release() {
        if (oneShot || released) return
        released = true
        for (p in players) p.startRelease(false)
    }

    override fun quickRelease() {
        released = true
        for (p in players) p.startRelease(true)
    }

    override fun render(
        mixL: FloatArray,
        mixR: FloatArray,
        revL: FloatArray,
        revR: FloatArray,
        frames: Int
    ): Boolean {
        var alive = false
        for (p in players) {
            if (p.render(mixL, mixR, revL, revR, frames)) alive = true
        }
        return alive
    }
}
