package com.daniellucas.dlpiano.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.daniellucas.dlpiano.AppScreen
import com.daniellucas.dlpiano.PianoViewModel
import com.daniellucas.dlpiano.audio.Instrument
import com.daniellucas.dlpiano.audio.InstrumentCategory
import com.daniellucas.dlpiano.audio.Instruments
import com.daniellucas.dlpiano.data.KeyLabelMode
import com.daniellucas.dlpiano.data.KeyboardLayoutMode
import com.daniellucas.dlpiano.data.MusicTheory
import com.daniellucas.dlpiano.ui.components.MiniMapKeyboardBar
import com.daniellucas.dlpiano.ui.components.PianoKeyboardView
import com.daniellucas.dlpiano.ui.theme.*

private val CHORD_KEY_OPTIONS = listOf(
    48 to "Dó",
    50 to "Ré",
    52 to "Mi",
    53 to "Fá",
    55 to "Sol",
    57 to "Lá",
    59 to "Si"
)

@Composable
fun PianoPlayScreen(vm: PianoViewModel) {
    var showInstrumentPickerForTop by remember { mutableStateOf<Boolean?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showMetronomeDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
    ) {
        // ---- TOP STUDIO CONTROL BAR ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceStudio)
                .border(0.5.dp, BorderSubtle)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = {
                    vm.stopMetronome()
                    vm.currentScreen = AppScreen.HOME
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Rounded.Home, contentDescription = "Início", tint = GoldPrimary)
            }

            // Primary Instrument Selector Chip
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(vm.primaryInstrument.accentColor.copy(alpha = 0.18f))
                    .border(1.dp, vm.primaryInstrument.accentColor, RoundedCornerShape(10.dp))
                    .clickable { showInstrumentPickerForTop = false }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    categoryIcon(vm.primaryInstrument.category),
                    contentDescription = null,
                    tint = vm.primaryInstrument.accentColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = vm.primaryInstrument.name,
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
            }

            // Secondary instrument selector when in Dual/Duet mode
            if (vm.layoutMode == KeyboardLayoutMode.DUAL || vm.layoutMode == KeyboardLayoutMode.DUET) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(vm.secondaryInstrument.accentColor.copy(alpha = 0.16f))
                        .border(1.dp, vm.secondaryInstrument.accentColor, RoundedCornerShape(10.dp))
                        .clickable { showInstrumentPickerForTop = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "2º: ${vm.secondaryInstrument.name}",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Layout Mode Cycle Chip (1 Fileira / 2 Fileiras / 2 Jogadores / Acordes)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                    .clickable {
                        val modes = KeyboardLayoutMode.entries
                        vm.layoutMode = modes[(modes.indexOf(vm.layoutMode) + 1) % modes.size]
                    }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ViewStream, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(vm.layoutMode.label, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.weight(1f))

            // Sleek Visible Keys Stepper ( - 10 + )
            VisibleKeysStepper(
                count = vm.visibleWhiteKeys,
                onDecrease = {
                    vm.visibleWhiteKeys = (vm.visibleWhiteKeys - 1).coerceAtLeast(6)
                },
                onIncrease = {
                    val next = (vm.visibleWhiteKeys + 1).coerceAtMost(21)
                    vm.visibleWhiteKeys = next
                    val maxStart = (MusicTheory.allWhiteKeys.size - next).coerceAtLeast(0)
                    if (vm.startWhiteIndex > maxStart) vm.startWhiteIndex = maxStart
                    if (vm.topStartWhiteIndex > maxStart) vm.topStartWhiteIndex = maxStart
                }
            )

            // Sustain Pedal Toggle
            ToolbarToggleChip(
                label = "Sustain",
                active = vm.sustainEnabled,
                activeColor = GoldPrimary,
                onClick = { vm.toggleSustain() }
            )

            // Metronome Button
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (vm.metronomeRunning) VioletAccent.copy(alpha = 0.25f) else SurfaceElevated)
                    .border(1.dp, if (vm.metronomeRunning) VioletAccent else BorderSubtle, RoundedCornerShape(10.dp))
                    .clickable { showMetronomeDialog = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (!vm.metronomeRunning) TextSecondary
                            else if (vm.metronomeBeatIndex == 0) GoldLight else CyanAccent
                        )
                )
                Spacer(Modifier.width(5.dp))
                Text("${vm.metronomeBpm} BPM", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            // Record Button
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (vm.isRecording) CrimsonRec else SurfaceElevated)
                    .border(1.dp, if (vm.isRecording) CrimsonRec else BorderSubtle, RoundedCornerShape(10.dp))
                    .clickable { vm.toggleRecording() }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (vm.isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                    contentDescription = "Gravar",
                    tint = if (vm.isRecording) Color.White else CrimsonRec,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                val sec = vm.recordingElapsedMs / 1000
                Text(
                    text = if (vm.isRecording) String.format("%02d:%02d", sec / 60, sec % 60) else "Gravar",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Quick Play Last Recording button when recordings exist
            if (vm.recordings.isNotEmpty() && !vm.isRecording) {
                val latest = vm.recordings.first()
                val playing = vm.playingRecordingId == latest.id
                IconButton(
                    onClick = { vm.playRecording(latest) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        if (playing) Icons.Rounded.StopCircle else Icons.Rounded.PlayCircle,
                        contentDescription = "Ouvir última gravação",
                        tint = if (playing) CrimsonRec else EmeraldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Settings Button
            IconButton(
                onClick = { showSettingsDialog = true },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = "Ajustes", tint = TextPrimary)
            }
        }

        // ---- 88-KEY MINI-MAP, LIVE NOTE DISPLAY & OCTAVE SHIFT BAR ----
        val activeNotes = vm.pressedPrimaryNotes + vm.pressedSecondaryNotes
        val liveNoteText = remember(activeNotes) {
            if (activeNotes.isEmpty()) "—"
            else activeNotes.sorted().take(3).joinToString(" + ") { m ->
                "${MusicTheory.noteLabel(m, KeyLabelMode.SOLFEGE)} (${MusicTheory.noteLabel(m, KeyLabelMode.LETTER)})"
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E1019))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SmallOctaveButton(icon = Icons.Rounded.ChevronLeft, onClick = { vm.shiftOctave(-1) })
            MiniMapKeyboardBar(
                startWhiteIndex = vm.startWhiteIndex,
                visibleWhiteCount = vm.visibleWhiteKeys,
                pressedNotes = activeNotes,
                accentColor = vm.primaryInstrument.accentColor,
                onStartWhiteIndexChange = { vm.startWhiteIndex = it },
                modifier = Modifier.weight(1f)
            )
            SmallOctaveButton(icon = Icons.Rounded.ChevronRight, onClick = { vm.shiftOctave(1) })
            // Live musical note readout pill positioned directly below "Gravar"
            Box(
                modifier = Modifier
                    .widthIn(min = 104.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceElevated)
                    .border(
                        1.dp,
                        if (activeNotes.isNotEmpty()) GoldPrimary else BorderSubtle,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = liveNoteText,
                    color = if (activeNotes.isNotEmpty()) GoldLight else TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        // ---- MAIN KEYBOARD AREA (4 LAYOUT MODES) ----
        when (vm.layoutMode) {
            KeyboardLayoutMode.SINGLE -> {
                PianoKeyboardView(
                    startWhiteIndex = vm.startWhiteIndex,
                    visibleWhiteCount = vm.visibleWhiteKeys,
                    pressedNotes = vm.pressedPrimaryNotes,
                    accentColor = vm.primaryInstrument.accentColor,
                    labelMode = vm.labelMode,
                    onNoteOn = { midi, vel -> vm.noteOnPrimary(midi, vel) },
                    onNoteOff = { midi -> vm.noteOffPrimary(midi) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }

            KeyboardLayoutMode.DUAL -> {
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    PianoKeyboardView(
                        startWhiteIndex = vm.topStartWhiteIndex,
                        visibleWhiteCount = vm.visibleWhiteKeys,
                        pressedNotes = vm.pressedSecondaryNotes,
                        accentColor = vm.secondaryInstrument.accentColor,
                        labelMode = vm.labelMode,
                        onNoteOn = { midi, vel -> vm.noteOnSecondary(midi, vel) },
                        onNoteOff = { midi -> vm.noteOffSecondary(midi) },
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                    HorizontalDivider(color = GoldPrimary.copy(alpha = 0.5f), thickness = 2.dp)
                    PianoKeyboardView(
                        startWhiteIndex = vm.startWhiteIndex,
                        visibleWhiteCount = vm.visibleWhiteKeys,
                        pressedNotes = vm.pressedPrimaryNotes,
                        accentColor = vm.primaryInstrument.accentColor,
                        labelMode = vm.labelMode,
                        onNoteOn = { midi, vel -> vm.noteOnPrimary(midi, vel) },
                        onNoteOff = { midi -> vm.noteOffPrimary(midi) },
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            }

            KeyboardLayoutMode.DUET -> {
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .rotate(180f)
                    ) {
                        PianoKeyboardView(
                            startWhiteIndex = vm.topStartWhiteIndex,
                            visibleWhiteCount = vm.visibleWhiteKeys,
                            pressedNotes = vm.pressedSecondaryNotes,
                            accentColor = vm.secondaryInstrument.accentColor,
                            labelMode = vm.labelMode,
                            onNoteOn = { midi, vel -> vm.noteOnSecondary(midi, vel) },
                            onNoteOff = { midi -> vm.noteOffSecondary(midi) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    HorizontalDivider(color = CyanAccent, thickness = 2.dp)
                    PianoKeyboardView(
                        startWhiteIndex = vm.startWhiteIndex,
                        visibleWhiteCount = vm.visibleWhiteKeys,
                        pressedNotes = vm.pressedPrimaryNotes,
                        accentColor = vm.primaryInstrument.accentColor,
                        labelMode = vm.labelMode,
                        onNoteOn = { midi, vel -> vm.noteOnPrimary(midi, vel) },
                        onNoteOff = { midi -> vm.noteOffPrimary(midi) },
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            }

            KeyboardLayoutMode.CHORDS -> {
                val chords = remember(vm.chordKeyRoot) { MusicTheory.chordsForKey(vm.chordKeyRoot) }
                val currentKeyLabel = CHORD_KEY_OPTIONS.find { it.first == vm.chordKeyRoot }?.second ?: "Dó"
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(62.dp)
                            .background(Color(0xFF121422))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Tonality selector button
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(VioletAccent.copy(alpha = 0.22f))
                                .border(1.dp, VioletAccent, RoundedCornerShape(10.dp))
                                .clickable {
                                    val idx = CHORD_KEY_OPTIONS.indexOfFirst { it.first == vm.chordKeyRoot }
                                    vm.chordKeyRoot = CHORD_KEY_OPTIONS[(idx + 1) % CHORD_KEY_OPTIONS.size].first
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("TOM", color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(currentKeyLabel, color = GoldLight, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        chords.forEach { chord ->
                            var held by remember(vm.chordKeyRoot, chord.name) { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .width(82.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (held) GoldPrimary else SurfaceElevated)
                                    .border(1.dp, if (held) GoldLight else BorderSubtle, RoundedCornerShape(10.dp))
                                    .pointerInput(chord) {
                                        detectTapGestures(
                                            onPress = {
                                                held = true
                                                vm.triggerChord(chord.notes, true)
                                                tryAwaitRelease()
                                                held = false
                                                vm.triggerChord(chord.notes, false)
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = chord.name,
                                        color = if (held) Color.Black else TextPrimary,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = chord.subtitle,
                                        color = if (held) Color(0xFF332600) else TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

                    PianoKeyboardView(
                        startWhiteIndex = vm.startWhiteIndex,
                        visibleWhiteCount = vm.visibleWhiteKeys,
                        pressedNotes = vm.pressedPrimaryNotes,
                        accentColor = vm.primaryInstrument.accentColor,
                        labelMode = vm.labelMode,
                        onNoteOn = { midi, vel -> vm.noteOnPrimary(midi, vel) },
                        onNoteOff = { midi -> vm.noteOffPrimary(midi) },
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            }
        }
    }

    // ---- ORGANIZED INSTRUMENT PICKER MODAL ----
    showInstrumentPickerForTop?.let { isTop ->
        InstrumentPickerDialog(
            selected = if (isTop) vm.secondaryInstrument else vm.primaryInstrument,
            title = if (isTop) "Instrumento da Fileira Superior" else "Instrumentos de Estúdio (${Instruments.all.size})",
            onPreview = { inst -> vm.previewInstrument(inst) },
            onSelect = { inst ->
                if (isTop) vm.secondaryInstrument = inst else vm.primaryInstrument = inst
                showInstrumentPickerForTop = null
            },
            onDismiss = { showInstrumentPickerForTop = null }
        )
    }

    // ---- METRONOME DIALOG ----
    if (showMetronomeDialog) {
        Dialog(onDismissRequest = { showMetronomeDialog = false }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceStudio,
                modifier = Modifier.border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Metrônomo", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = GoldLight)
                    Spacer(Modifier.height(10.dp))
                    Text("${vm.metronomeBpm} BPM", fontSize = 28.sp, fontWeight = FontWeight.Black, color = TextPrimary)
                    Slider(
                        value = vm.metronomeBpm.toFloat(),
                        onValueChange = { vm.metronomeBpm = it.toInt() },
                        valueRange = 40f..220f,
                        colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { vm.toggleMetronome() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (vm.metronomeRunning) CrimsonRec else GoldPrimary
                            )
                        ) {
                            Text(
                                if (vm.metronomeRunning) "Parar" else "Iniciar",
                                color = if (vm.metronomeRunning) Color.White else Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(onClick = { showMetronomeDialog = false }) {
                            Text("Fechar", color = TextPrimary)
                        }
                    }
                }
            }
        }
    }

    // ---- SETTINGS DIALOG (Compact for landscape screens) ----
    if (showSettingsDialog) {
        Dialog(
            onDismissRequest = { showSettingsDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceStudio,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(0.75f)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Ajustes de Áudio & Teclado", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = GoldLight)

                    // Key Labels
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rótulo:", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            KeyLabelMode.entries.forEach { m ->
                                FilterChip(
                                    selected = vm.labelMode == m,
                                    onClick = { vm.labelMode = m },
                                    label = { Text(m.label, fontSize = 10.sp) },
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }
                    }

                    // Sound engine: real recordings vs built-in synthesizer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Som:", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilterChip(
                                selected = vm.useSampledSounds,
                                onClick = { vm.setSampledSounds(true) },
                                label = {
                                    Text(
                                        if (vm.soundBankReady) "Reais" else "Reais (carregando...)",
                                        fontSize = 10.sp
                                    )
                                },
                                modifier = Modifier.height(28.dp)
                            )
                            FilterChip(
                                selected = !vm.useSampledSounds,
                                onClick = { vm.setSampledSounds(false) },
                                label = { Text("Sintetizado", fontSize = 10.sp) },
                                modifier = Modifier.height(28.dp)
                            )
                        }
                    }

                    // Volume & Reverb
                    Text("Volume Geral: ${(vm.masterVolume * 100).toInt()}%", color = TextSecondary, fontSize = 11.sp)
                    Slider(
                        value = vm.masterVolume,
                        onValueChange = { vm.updateMasterVolume(it) },
                        modifier = Modifier.height(26.dp),
                        colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                    )
                    Text("Reverb (Sala de Concerto): ${(vm.reverbAmount * 100).toInt()}%", color = TextSecondary, fontSize = 11.sp)
                    Slider(
                        value = vm.reverbAmount,
                        onValueChange = { vm.updateReverb(it) },
                        modifier = Modifier.height(26.dp),
                        colors = SliderDefaults.colors(thumbColor = VioletAccent, activeTrackColor = VioletAccent)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = {
                            showSettingsDialog = false
                            vm.checkUpdatesManually()
                        }) {
                            Text("Verificar Atualizações", color = CyanAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { showSettingsDialog = false },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text("Concluir", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun categoryIcon(cat: InstrumentCategory): ImageVector = when (cat) {
    InstrumentCategory.PIANOS -> Icons.Rounded.Piano
    InstrumentCategory.ORGANS -> Icons.Rounded.Church
    InstrumentCategory.GUITARS -> Icons.Rounded.MusicNote
    InstrumentCategory.STRINGS -> Icons.Rounded.GraphicEq
    InstrumentCategory.WINDS -> Icons.Rounded.Air
    InstrumentCategory.PERCUSSIVE -> Icons.Rounded.NotificationsActive
    InstrumentCategory.SYNTH -> Icons.Rounded.Waves
}

@Composable
private fun VisibleKeysStepper(
    count: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    val canDec = count > 6
    val canInc = count < 21

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF1A1D2E))
            .border(1.dp, GoldPrimary.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (canDec) GoldPrimary.copy(alpha = 0.22f) else Color(0xFF141622))
                .border(1.dp, if (canDec) GoldPrimary.copy(alpha = 0.7f) else BorderSubtle, CircleShape)
                .clickable(enabled = canDec, onClick = onDecrease),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Remove,
                contentDescription = "Diminuir teclas",
                tint = if (canDec) GoldLight else TextSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(15.dp)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$count",
                color = GoldLight,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 13.sp
            )
            Text(
                text = "teclas",
                color = TextSecondary,
                fontSize = 8.sp,
                lineHeight = 9.sp
            )
        }

        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (canInc) GoldPrimary.copy(alpha = 0.22f) else Color(0xFF141622))
                .border(1.dp, if (canInc) GoldPrimary.copy(alpha = 0.7f) else BorderSubtle, CircleShape)
                .clickable(enabled = canInc, onClick = onIncrease),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = "Aumentar teclas",
                tint = if (canInc) GoldLight else TextSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun SmallOctaveButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ToolbarToggleChip(label: String, active: Boolean, activeColor: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) activeColor.copy(alpha = 0.25f) else SurfaceElevated)
            .border(1.dp, if (active) activeColor else BorderSubtle, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (active) activeColor else TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun InstrumentPickerDialog(
    selected: Instrument,
    title: String,
    onPreview: (Instrument) -> Unit,
    onSelect: (Instrument) -> Unit,
    onDismiss: () -> Unit
) {
    var activeCategory by remember { mutableStateOf<InstrumentCategory?>(null) }

    val groupedCategories = remember(activeCategory) {
        val cats = if (activeCategory == null) InstrumentCategory.entries else listOf(activeCategory!!)
        cats.map { cat -> cat to Instruments.all.filter { it.category == cat } }
            .filter { it.second.isNotEmpty() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = SurfaceStudio,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.90f)
                .border(1.5.dp, BorderSubtle, RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = GoldLight)
                        Text("Toque em ▶ para ouvir o timbre antes de selecionar", fontSize = 11.sp, color = TextSecondary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = TextSecondary)
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Category Filter Bar with counts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = activeCategory == null,
                        onClick = { activeCategory = null },
                        label = { Text("Todos (${Instruments.all.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    InstrumentCategory.entries.forEach { cat ->
                        val count = Instruments.all.count { it.category == cat }
                        FilterChip(
                            selected = activeCategory == cat,
                            onClick = { activeCategory = cat },
                            leadingIcon = {
                                Icon(
                                    categoryIcon(cat),
                                    contentDescription = null,
                                    tint = cat.color,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text("${cat.label} ($count)", fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Grouped Category Sections
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    groupedCategories.forEach { (cat, instList) ->
                        item(key = "hdr_${cat.name}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cat.color.copy(alpha = 0.12f))
                                    .border(1.dp, cat.color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        categoryIcon(cat),
                                        contentDescription = null,
                                        tint = cat.color,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = cat.label.uppercase(),
                                        color = cat.color,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "• ${cat.description}",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = "${instList.size}",
                                    color = cat.color,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(cat.color.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        items(instList.chunked(2), key = { row -> row.joinToString("_") { it.id } }) { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { inst ->
                                    val isSel = inst.id == selected.id
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isSel) inst.accentColor.copy(alpha = 0.22f) else SurfaceElevated)
                                            .border(
                                                width = if (isSel) 1.8.dp else 1.dp,
                                                color = if (isSel) inst.accentColor else BorderSubtle,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { onSelect(inst) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Distinct colored vertical accent pill
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(34.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(inst.accentColor)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = inst.name,
                                                    color = TextPrimary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = inst.shortTag,
                                                    color = inst.accentColor,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(inst.accentColor.copy(alpha = 0.16f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = inst.description,
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                        }
                                        // Audition / Preview sound button
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(inst.accentColor.copy(alpha = 0.18f))
                                                .border(1.dp, inst.accentColor.copy(alpha = 0.55f), CircleShape)
                                                .clickable { onPreview(inst) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = "Ouvir timbre",
                                                tint = inst.accentColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
