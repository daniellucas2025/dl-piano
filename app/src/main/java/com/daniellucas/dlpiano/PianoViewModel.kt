package com.daniellucas.dlpiano

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.daniellucas.dlpiano.audio.DrumPad
import com.daniellucas.dlpiano.audio.Instrument
import com.daniellucas.dlpiano.audio.Instruments
import com.daniellucas.dlpiano.audio.PianoSynthEngine
import com.daniellucas.dlpiano.audio.SoundFontBank
import com.daniellucas.dlpiano.audio.SoundFontMapping
import com.daniellucas.dlpiano.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppScreen {
    HOME,
    PIANO,
    LEARN,
    DRUMS,
    RECORDINGS
}

class PianoViewModel(app: Application) : AndroidViewModel(app) {

    val engine = PianoSynthEngine()
    private val recordingRepo = RecordingRepository(app)

    var currentScreen by mutableStateOf(AppScreen.HOME)

    // Primary Keyboard State
    var primaryInstrument by mutableStateOf(Instruments.all.first())
    var secondaryInstrument by mutableStateOf(Instruments.byId("electric_piano"))
    var layoutMode by mutableStateOf(KeyboardLayoutMode.SINGLE)
    var labelMode by mutableStateOf(KeyLabelMode.SOLFEGE)

    // White key start indices (C4 is index 23, C3 is index 16)
    var startWhiteIndex by mutableIntStateOf(23)
    var topStartWhiteIndex by mutableIntStateOf(16)
    var visibleWhiteKeys by mutableIntStateOf(10)
    var chordKeyRoot by mutableIntStateOf(48) // C3 = 48

    // Real instrument recordings (SoundFont)
    var soundBankReady by mutableStateOf(false)
        private set
    var useSampledSounds by mutableStateOf(true)
        private set

    // Audio Controls
    var sustainEnabled by mutableStateOf(false)
    var masterVolume by mutableFloatStateOf(0.85f)
    var reverbAmount by mutableFloatStateOf(0.35f)

    // Live pressed keys (separated by row for dual/duet mode)
    var pressedPrimaryNotes by mutableStateOf(setOf<Int>())
        private set
    var pressedSecondaryNotes by mutableStateOf(setOf<Int>())
        private set

    // Metronome
    var metronomeRunning by mutableStateOf(false)
        private set
    var metronomeBpm by mutableIntStateOf(100)
    var metronomeBeatIndex by mutableIntStateOf(0)
        private set
    private var metronomeJob: Job? = null

    // Recording
    var isRecording by mutableStateOf(false)
        private set
    var recordingElapsedMs by mutableStateOf(0L)
        private set
    private var recordStartTimeMs = 0L
    private val activeRecordingEvents = mutableListOf<RecordedNoteEvent>()
    private var recordTimerJob: Job? = null

    val recordings = mutableStateListOf<Recording>()
    val bundledMidiSongs = mutableStateListOf<LearnSong>()
    var playingRecordingId by mutableStateOf<String?>(null)
        private set
    private var playbackJob: Job? = null

    val allLearnSongs: List<LearnSong>
        get() = bundledMidiSongs + SongLibrary.songs

    // Auto-update state
    var availableUpdate by mutableStateOf<AppUpdateInfo?>(null)
    var updateDownloadProgress by mutableStateOf<Float?>(null)
        private set

    // Status toast banner
    var statusMessage by mutableStateOf<String?>(null)
        private set

    init {
        engine.start()
        recordings.addAll(recordingRepo.loadAll())
        viewModelScope.launch(Dispatchers.IO) {
            val bank = SoundFontBank.load(app, "soundfont/GeneralUser-GS.sf2")
            if (bank != null) {
                SoundFontMapping.allPrograms.forEach { bank.preload(0, it) }
                bank.preload(128, 0)
                engine.soundBank = bank
                withContext(Dispatchers.Main) {
                    soundBankReady = true
                    showStatus("Sons reais de instrumentos carregados")
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = MidiParser.loadBundledAssets(app)
            withContext(Dispatchers.Main) {
                bundledMidiSongs.clear()
                bundledMidiSongs.addAll(loaded)
            }
        }
        viewModelScope.launch {
            val info = UpdateManager.checkForUpdate()
            if (info != null) {
                availableUpdate = info
            }
        }
    }

    fun checkUpdatesManually() {
        viewModelScope.launch {
            showStatus("Verificando atualizações...")
            val info = UpdateManager.checkForUpdate()
            if (info != null) {
                availableUpdate = info
            } else {
                showStatus("DL PIANO já está na versão mais recente (v${BuildConfig.VERSION_NAME})")
            }
        }
    }

    fun startUpdateDownload() {
        val info = availableUpdate ?: return
        if (updateDownloadProgress != null) return
        updateDownloadProgress = 0f
        viewModelScope.launch {
            val ok = UpdateManager.downloadAndInstall(getApplication(), info.apkUrl) { p ->
                updateDownloadProgress = p
            }
            updateDownloadProgress = null
            if (ok) {
                availableUpdate = null
            } else {
                showStatus("Erro ao baixar atualização")
            }
        }
    }

    override fun onCleared() {
        stopMetronome()
        stopPlayback()
        engine.stop()
        super.onCleared()
    }

    fun showStatus(msg: String) {
        statusMessage = msg
        viewModelScope.launch {
            delay(2800)
            if (statusMessage == msg) statusMessage = null
        }
    }

    fun updateMasterVolume(v: Float) {
        masterVolume = v.coerceIn(0f, 1f)
        engine.masterVolume = masterVolume
    }

    fun updateReverb(v: Float) {
        reverbAmount = v.coerceIn(0f, 1f)
        engine.reverbAmount = reverbAmount
    }

    fun setSampledSounds(enabled: Boolean) {
        useSampledSounds = enabled
        engine.useSampledSounds = enabled
        engine.panic()
    }

    fun toggleSustain() {
        sustainEnabled = !sustainEnabled
        engine.setSustain(sustainEnabled)
    }

    fun noteOnPrimary(midi: Int, velocity: Float = 0.85f, customInstrument: Instrument = primaryInstrument) {
        engine.noteOn(midi, velocity, customInstrument, channelTag = 0)
        pressedPrimaryNotes = pressedPrimaryNotes + midi
        if (isRecording) {
            activeRecordingEvents.add(
                RecordedNoteEvent(
                    timeMs = System.currentTimeMillis() - recordStartTimeMs,
                    midi = midi,
                    isNoteOn = true,
                    velocity = velocity,
                    instrumentId = customInstrument.id
                )
            )
        }
    }

    fun noteOffPrimary(midi: Int) {
        engine.noteOff(midi, channelTag = 0)
        pressedPrimaryNotes = pressedPrimaryNotes - midi
        if (isRecording) {
            activeRecordingEvents.add(
                RecordedNoteEvent(
                    timeMs = System.currentTimeMillis() - recordStartTimeMs,
                    midi = midi,
                    isNoteOn = false,
                    velocity = 0f,
                    instrumentId = primaryInstrument.id
                )
            )
        }
    }

    fun noteOnSecondary(midi: Int, velocity: Float = 0.85f) {
        engine.noteOn(midi, velocity, secondaryInstrument, channelTag = 1)
        pressedSecondaryNotes = pressedSecondaryNotes + midi
        if (isRecording) {
            activeRecordingEvents.add(
                RecordedNoteEvent(
                    timeMs = System.currentTimeMillis() - recordStartTimeMs,
                    midi = midi,
                    isNoteOn = true,
                    velocity = velocity,
                    instrumentId = secondaryInstrument.id
                )
            )
        }
    }

    fun noteOffSecondary(midi: Int) {
        engine.noteOff(midi, channelTag = 1)
        pressedSecondaryNotes = pressedSecondaryNotes - midi
        if (isRecording) {
            activeRecordingEvents.add(
                RecordedNoteEvent(
                    timeMs = System.currentTimeMillis() - recordStartTimeMs,
                    midi = midi,
                    isNoteOn = false,
                    velocity = 0f,
                    instrumentId = secondaryInstrument.id
                )
            )
        }
    }

    fun triggerChord(notes: List<Int>, down: Boolean) {
        notes.forEach { midi ->
            if (down) noteOnPrimary(midi, 0.78f) else noteOffPrimary(midi)
        }
    }

    fun triggerDrum(pad: DrumPad, velocity: Float = 0.92f) {
        engine.triggerDrum(pad, velocity)
    }

    private var previewJob: Job? = null

    fun previewInstrument(inst: Instrument) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            val notes = if (inst.id == "electric_bass" || inst.id == "cello") {
                listOf(48, 52, 55, 60)
            } else {
                listOf(60, 64, 67, 72)
            }
            for (m in notes) {
                engine.noteOn(m, 0.85f, inst, channelTag = 3)
                delay(145)
            }
            delay(480)
            notes.forEach { engine.noteOff(it, channelTag = 3) }
        }
    }

    fun shiftOctave(delta: Int, topRow: Boolean = false) {
        val maxStart = (MusicTheory.allWhiteKeys.size - visibleWhiteKeys).coerceAtLeast(0)
        if (topRow) {
            topStartWhiteIndex = (topStartWhiteIndex + delta * 7).coerceIn(0, maxStart)
        } else {
            startWhiteIndex = (startWhiteIndex + delta * 7).coerceIn(0, maxStart)
        }
    }

    // ---- Metronome ----
    fun toggleMetronome() {
        if (metronomeRunning) stopMetronome() else startMetronome()
    }

    private fun startMetronome() {
        metronomeRunning = true
        metronomeBeatIndex = 0
        metronomeJob?.cancel()
        metronomeJob = viewModelScope.launch {
            while (isActive && metronomeRunning) {
                val accent = (metronomeBeatIndex % 4 == 0)
                engine.triggerMetronome(accent)
                val intervalMs = (60_000L / metronomeBpm.coerceIn(40, 220))
                delay(intervalMs)
                metronomeBeatIndex = (metronomeBeatIndex + 1) % 4
            }
        }
    }

    fun stopMetronome() {
        metronomeRunning = false
        metronomeJob?.cancel()
        metronomeJob = null
    }

    // ---- Recording & Playback ----
    fun toggleRecording() {
        if (isRecording) {
            isRecording = false
            recordTimerJob?.cancel()
            val duration = (System.currentTimeMillis() - recordStartTimeMs).coerceAtLeast(500L)
            if (activeRecordingEvents.isNotEmpty()) {
                val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                val rec = Recording(
                    title = "Gravação ${fmt.format(Date())}",
                    durationMs = duration,
                    instrumentName = primaryInstrument.name,
                    events = activeRecordingEvents.toList()
                )
                recordings.add(0, rec)
                recordingRepo.saveAll(recordings)
                showStatus("Gravação salva (${activeRecordingEvents.count { it.isNoteOn }} notas)")
            } else {
                showStatus("Nenhuma nota gravada")
            }
            activeRecordingEvents.clear()
            recordingElapsedMs = 0L
        } else {
            stopPlayback()
            activeRecordingEvents.clear()
            recordStartTimeMs = System.currentTimeMillis()
            recordingElapsedMs = 0L
            isRecording = true
            recordTimerJob = viewModelScope.launch {
                while (isActive && isRecording) {
                    recordingElapsedMs = System.currentTimeMillis() - recordStartTimeMs
                    delay(100)
                }
            }
        }
    }

    fun playRecording(rec: Recording) {
        if (playingRecordingId == rec.id) {
            stopPlayback()
            return
        }
        stopPlayback()
        playingRecordingId = rec.id
        playbackJob = viewModelScope.launch {
            val sorted = rec.events.sortedBy { it.timeMs }
            val startWall = System.currentTimeMillis()
            for (ev in sorted) {
                if (!isActive) break
                val target = startWall + ev.timeMs
                val wait = target - System.currentTimeMillis()
                if (wait > 0) delay(wait)
                if (!isActive) break
                if (ev.isNoteOn) {
                    engine.noteOn(ev.midi, ev.velocity, Instruments.byId(ev.instrumentId), 2)
                    pressedPrimaryNotes = pressedPrimaryNotes + ev.midi
                } else {
                    engine.noteOff(ev.midi, 2)
                    pressedPrimaryNotes = pressedPrimaryNotes - ev.midi
                }
            }
            delay(500)
            stopPlayback()
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        playingRecordingId = null
        pressedPrimaryNotes = emptySet()
        engine.panic()
    }

    fun deleteRecording(rec: Recording) {
        if (playingRecordingId == rec.id) stopPlayback()
        recordings.removeAll { it.id == rec.id }
        recordingRepo.saveAll(recordings)
    }

    fun renameRecording(rec: Recording, newTitle: String) {
        val idx = recordings.indexOfFirst { it.id == rec.id }
        if (idx >= 0 && newTitle.isNotBlank()) {
            recordings[idx] = rec.copy(title = newTitle.trim())
            recordingRepo.saveAll(recordings)
        }
    }

    fun exportRecordingWav(rec: Recording) {
        viewModelScope.launch {
            showStatus("Exportando WAV...")
            val safeName = rec.title.replace(Regex("[^a-zA-Z0-9_\\- ]"), "_")
                .replace(" ", "_")
                .take(36)
            val outFile = File(recordingRepo.exportDirectory(), "${safeName}_${System.currentTimeMillis() % 10000}.wav")
            val ok = withContext(Dispatchers.IO) {
                engine.exportToWav(rec.events, outFile)
            }
            if (ok) {
                showStatus("WAV salvo em: Music/DL_Piano/${outFile.name}")
            } else {
                showStatus("Falha ao exportar WAV")
            }
        }
    }
}
