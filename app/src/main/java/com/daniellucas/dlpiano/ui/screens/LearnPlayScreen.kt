package com.daniellucas.dlpiano.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.daniellucas.dlpiano.AppScreen
import com.daniellucas.dlpiano.PianoViewModel
import com.daniellucas.dlpiano.audio.Instruments
import com.daniellucas.dlpiano.data.LearnSong
import com.daniellucas.dlpiano.data.MidiParser
import com.daniellucas.dlpiano.data.MusicTheory
import com.daniellucas.dlpiano.data.SongCategory
import com.daniellucas.dlpiano.data.SongDifficulty
import com.daniellucas.dlpiano.data.SongLibrary
import com.daniellucas.dlpiano.ui.components.PianoKeyboardView
import com.daniellucas.dlpiano.ui.theme.*

@Composable
fun LearnPlayScreen(vm: PianoViewModel) {
    var selectedSong by remember { mutableStateOf<LearnSong?>(null) }

    if (selectedSong == null) {
        SongSelectionView(
            vm = vm,
            onBack = { vm.currentScreen = AppScreen.HOME },
            onSelect = { song ->
                vm.primaryInstrument = Instruments.byId(song.recommendedInstrumentId)
                selectedSong = song
            }
        )
    } else {
        FallingNotesStage(
            vm = vm,
            song = selectedSong!!,
            onBackToList = {
                vm.engine.panic()
                selectedSong = null
            }
        )
    }
}

@Composable
private fun SongSelectionView(
    vm: PianoViewModel,
    onBack: () -> Unit,
    onSelect: (LearnSong) -> Unit
) {
    val context = LocalContext.current
    var activeCategory by remember { mutableStateOf<SongCategory?>(null) }

    val midiPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            var displayName = "Música MIDI"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    displayName = cursor.getString(idx) ?: displayName
                }
            }
            val parsed = context.contentResolver.openInputStream(uri)?.use { stream ->
                MidiParser.parse(stream, displayName)
            }
            if (parsed != null) {
                vm.showStatus("MIDI carregado: ${parsed.title} (${parsed.notes.size} notas)")
                onSelect(parsed)
            } else {
                vm.showStatus("Não foi possível ler este arquivo MIDI (.mid)")
            }
        }
    }

    val allSongs = vm.allLearnSongs
    val filteredSongs = remember(activeCategory, allSongs.size) {
        if (activeCategory == null) allSongs else allSongs.filter { it.category == activeCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = GoldPrimary)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        "APRENDER MÚSICA (${allSongs.size})",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = CyanAccent
                    )
                    Text("Toque com notas caindo ou importe qualquer música .mid do seu celular", fontSize = 11.sp, color = TextSecondary)
                }
            }

            Button(
                onClick = { midiPickerLauncher.launch(arrayOf("audio/midi", "audio/x-midi", "application/octet-stream", "*/*")) },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
            ) {
                Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = Color.Black, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Importar MIDI", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = activeCategory == null,
                onClick = { activeCategory = null },
                label = { Text("Todas (${allSongs.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            )
            SongCategory.entries.forEach { cat ->
                val cnt = allSongs.count { it.category == cat }
                if (cnt > 0) {
                    FilterChip(
                        selected = activeCategory == cat,
                        onClick = { activeCategory = cat },
                        label = { Text("${cat.label} ($cnt)", fontSize = 11.sp) }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filteredSongs.chunked(2)) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { song ->
                        val diffColor = when (song.difficulty) {
                            SongDifficulty.EASY -> EmeraldAccent
                            SongDifficulty.MEDIUM -> GoldPrimary
                            SongDifficulty.HARD -> CrimsonRec
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceStudio)
                                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                                .clickable { onSelect(song) }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = song.difficulty.label,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = diffColor,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(diffColor.copy(alpha = 0.16f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("${song.bpm} BPM • ${song.notes.size} notas", fontSize = 11.sp, color = TextSecondary)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(song.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                Text(song.composer, fontSize = 12.sp, color = TextSecondary)
                            }
                            Icon(Icons.Rounded.PlayCircleFilled, contentDescription = "Tocar", tint = CyanAccent, modifier = Modifier.size(38.dp))
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FallingNotesStage(
    vm: PianoViewModel,
    song: LearnSong,
    onBackToList: () -> Unit
) {
    var selectedTrackIndex by remember(song) { mutableIntStateOf(0) }
    var showTrackDialog by remember { mutableStateOf(false) }

    val activeTrack = remember(song, selectedTrackIndex) {
        if (song.tracks.isNotEmpty()) song.tracks[selectedTrackIndex.coerceIn(0, song.tracks.lastIndex)] else null
    }
    val activeNotes = remember(song, activeTrack) {
        activeTrack?.notes ?: song.notes
    }
    val totalBeats = remember(activeNotes) {
        (activeNotes.maxOfOrNull { it.startBeat + it.durationBeats } ?: 16f) + 2f
    }

    var isPlaying by remember { mutableStateOf(true) }
    var waitMode by remember { mutableStateOf(true) }
    var speedFactor by remember { mutableFloatStateOf(0.85f) }
    var currentBeat by remember(song, selectedTrackIndex) { mutableFloatStateOf(-2.5f) }
    var score by remember(song, selectedTrackIndex) { mutableIntStateOf(0) }
    var combo by remember(song, selectedTrackIndex) { mutableIntStateOf(0) }
    var hitCount by remember(song, selectedTrackIndex) { mutableIntStateOf(0) }
    val hitNoteIndices = remember(song, selectedTrackIndex) { mutableStateListOf<Int>() }
    var finished by remember(song, selectedTrackIndex) { mutableStateOf(false) }

    // A-B Loop for drilling rock solos!
    var loopStartBeat by remember(song, selectedTrackIndex) { mutableStateOf<Float?>(null) }
    var loopEndBeat by remember(song, selectedTrackIndex) { mutableStateOf<Float?>(null) }

    // Center keyboard cleanly on the active track's median octave (and allow manual shift!)
    val visibleWhitesCount = 12
    val maxStartWhite = (MusicTheory.allWhiteKeys.size - visibleWhitesCount).coerceAtLeast(0)
    var startWhiteIndex by remember(song, selectedTrackIndex) {
        val defaultStart = if (activeNotes.isNotEmpty()) {
            val sortedP = activeNotes.map { it.midi }.sorted()
            val med = sortedP[sortedP.size / 2]
            (MusicTheory.whiteKeyIndexOf(med) - 5).coerceIn(0, maxStartWhite)
        } else {
            song.startWhiteKeyIndex.coerceIn(0, maxStartWhite)
        }
        mutableIntStateOf(defaultStart)
    }

    fun seekToBeat(targetBeat: Float) {
        val clamped = targetBeat.coerceIn(-2.5f, totalBeats)
        currentBeat = clamped
        finished = false
        // Mark notes strictly before the seek point as already passed so Wait Mode doesn't freeze!
        hitNoteIndices.clear()
        for (i in activeNotes.indices) {
            if (activeNotes[i].startBeat < clamped - 0.1f) {
                hitNoteIndices.add(i)
            }
        }
    }

    // Notes currently at the hit line waiting to be played
    val dueNoteIndices = remember(currentBeat, hitNoteIndices.size, activeNotes) {
        activeNotes.indices.filter { idx ->
            idx !in hitNoteIndices &&
                activeNotes[idx].startBeat <= currentBeat + 0.18f &&
                activeNotes[idx].startBeat >= currentBeat - 0.85f
        }
    }
    val highlightMidis = remember(dueNoteIndices, activeNotes) {
        dueNoteIndices.map { activeNotes[it].midi }.toSet()
    }

    // 60 FPS Falling Notes Animation Loop (with A-B solo loop support!)
    LaunchedEffect(song, selectedTrackIndex, isPlaying, waitMode, speedFactor, loopStartBeat, loopEndBeat) {
        var lastNanos = withFrameNanos { it }
        while (isPlaying && !finished) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastNanos) / 1_000_000_000.0).toFloat().coerceAtMost(0.05f)
            lastNanos = now

            val blocking = waitMode && activeNotes.indices.any { idx ->
                idx !in hitNoteIndices && activeNotes[idx].startBeat <= currentBeat
            }

            if (!blocking) {
                val beatsPerSec = (song.bpm / 60f) * speedFactor
                currentBeat += dtSec * beatsPerSec

                val lA = loopStartBeat
                val lB = loopEndBeat
                if (lA != null && lB != null && lB > lA + 1f && currentBeat >= lB) {
                    seekToBeat(lA)
                } else if (currentBeat >= totalBeats) {
                    finished = true
                    isPlaying = false
                }
            }
        }
    }

    fun restart() {
        loopStartBeat = null
        loopEndBeat = null
        currentBeat = -2.5f
        score = 0
        combo = 0
        hitCount = 0
        hitNoteIndices.clear()
        finished = false
        isPlaying = true
    }

    fun formatBeatTime(beat: Float): String {
        val sec = ((beat.coerceAtLeast(0f) * 60f) / song.bpm.coerceAtLeast(40)).toInt()
        return String.format("%02d:%02d", sec / 60, sec % 60)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
    ) {
        // Top HUD Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceStudio)
                .border(0.5.dp, BorderSubtle)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onBackToList, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Músicas", tint = GoldPrimary)
            }
            Column(modifier = Modifier.widthIn(max = 210.dp)) {
                Text(song.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                Text("${song.bpm} BPM • ${activeNotes.size} notas", color = TextSecondary, fontSize = 10.sp)
            }

            // Track Picker chip for multi-track MIDIs (isolate Guitar Solo, Piano, etc.!)
            if (song.tracks.size > 1) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(GoldPrimary.copy(alpha = 0.18f))
                        .border(1.dp, GoldPrimary, RoundedCornerShape(10.dp))
                        .clickable { showTrackDialog = true }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = GoldLight, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = activeTrack?.name?.take(18) ?: "Faixa",
                        color = GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Text("$score pts", color = GoldLight, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            Text("${combo}x", color = CyanAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)

            // A-B Solo Loop Button
            val loopLabel = when {
                loopStartBeat == null -> "Loop A-B"
                loopEndBeat == null -> "Fim B?"
                else -> "Loop ON"
            }
            FilterChip(
                selected = loopStartBeat != null,
                onClick = {
                    when {
                        loopStartBeat == null -> {
                            loopStartBeat = currentBeat.coerceAtLeast(0f)
                            vm.showStatus("Ponto A do solo marcado! Toque novamente no fim do solo (Ponto B)")
                        }
                        loopEndBeat == null -> {
                            val a = loopStartBeat!!
                            if (currentBeat > a + 1.5f) {
                                loopEndBeat = currentBeat
                                seekToBeat(a)
                                vm.showStatus("Loop do solo ativo! Repetindo trecho A–B")
                            } else {
                                vm.showStatus("Avance um pouco mais para marcar o Ponto B")
                            }
                        }
                        else -> {
                            loopStartBeat = null
                            loopEndBeat = null
                            vm.showStatus("Loop A–B desativado")
                        }
                    }
                },
                label = { Text(loopLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            )

            // Wait Mode Toggle
            FilterChip(
                selected = waitMode,
                onClick = { waitMode = !waitMode },
                label = { Text(if (waitMode) "Espera" else "Livre", fontSize = 10.sp) }
            )

            // Speed Cycle
            FilterChip(
                selected = speedFactor != 1.0f,
                onClick = {
                    speedFactor = when (speedFactor) {
                        0.50f -> 0.70f
                        0.70f -> 0.85f
                        0.85f -> 1.0f
                        1.0f -> 1.2f
                        else -> 0.50f
                    }
                },
                label = { Text("${(speedFactor * 100).toInt()}%", fontSize = 10.sp) }
            )

            IconButton(onClick = { isPlaying = !isPlaying }, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Pausar",
                    tint = TextPrimary
                )
            }
            IconButton(onClick = ::restart, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Replay, contentDescription = "Reiniciar", tint = TextPrimary)
            }
        }

        // Timeline Seek Bar (skip straight to guitar solos!) + Octave shift buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .background(Color(0xFF0E1019))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = { startWhiteIndex = (startWhiteIndex - 4).coerceAtLeast(0) },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Oitava -", tint = GoldPrimary, modifier = Modifier.size(18.dp))
            }

            Text(formatBeatTime(currentBeat), color = CyanAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)

            Slider(
                value = currentBeat.coerceIn(0f, totalBeats),
                onValueChange = { seekToBeat(it) },
                valueRange = 0f..totalBeats.coerceAtLeast(1f),
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = if (loopEndBeat != null) EmeraldAccent else GoldPrimary,
                    activeTrackColor = if (loopEndBeat != null) EmeraldAccent else CyanAccent,
                    inactiveTrackColor = BorderSubtle
                )
            )

            Text(formatBeatTime(totalBeats), color = TextSecondary, fontSize = 11.sp)

            IconButton(
                onClick = { startWhiteIndex = (startWhiteIndex + 4).coerceAtMost(maxStartWhite) },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Oitava +", tint = GoldPrimary, modifier = Modifier.size(18.dp))
            }
        }

        // Falling Notes Waterfall Canvas
        val visibleWhites = remember(startWhiteIndex) {
            MusicTheory.allWhiteKeys.subList(
                startWhiteIndex,
                (startWhiteIndex + visibleWhitesCount).coerceAtMost(MusicTheory.allWhiteKeys.size)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.05f)
                .background(Brush.verticalGradient(listOf(Color(0xFF0A0C18), Color(0xFF14182B))))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val keyW = w / visibleWhites.size.toFloat()
                val blackW = keyW * 0.62f
                val beatsVisible = 5.0f
                val pxPerBeat = h / beatsVisible

                for (i in visibleWhites.indices) {
                    val x = i * keyW
                    drawLine(
                        color = Color(0x18FFFFFF),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1f
                    )
                }

                activeNotes.forEachIndexed { idx, note ->
                    val beatsAhead = note.startBeat - currentBeat
                    val bottomY = h - (beatsAhead * pxPerBeat)
                    val noteH = (note.durationBeats * pxPerBeat).coerceAtLeast(18f)
                    val topY = bottomY - noteH

                    if (bottomY < -20f || topY > h + 20f) return@forEachIndexed

                    val isBlack = MusicTheory.isBlackKey(note.midi)
                    val xPos: Float
                    val barW: Float

                    if (!isBlack) {
                        val wi = visibleWhites.indexOf(note.midi)
                        if (wi < 0) return@forEachIndexed
                        xPos = wi * keyW + 4f
                        barW = keyW - 8f
                    } else {
                        val prevWhite = visibleWhites.indexOf(note.midi - 1)
                        if (prevWhite < 0) return@forEachIndexed
                        xPos = (prevWhite + 1) * keyW - blackW / 2f + 2f
                        barW = blackW - 4f
                    }

                    val wasHit = idx in hitNoteIndices
                    val barColor = when {
                        wasHit -> EmeraldAccent.copy(alpha = 0.55f)
                        note.hand == 1 -> VioletAccent
                        isBlack -> GoldPrimary
                        else -> CyanAccent
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(xPos, topY),
                        size = Size(barW, noteH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }

                drawRect(
                    color = GoldPrimary.copy(alpha = 0.8f),
                    topLeft = Offset(0f, h - 3.dp.toPx()),
                    size = Size(w, 3.dp.toPx())
                )
            }

            if (finished) {
                val pct = ((hitCount.toFloat() / activeNotes.size.coerceAtLeast(1)) * 100).toInt()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xCC0A0B12)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(SurfaceStudio)
                            .border(1.5.dp, GoldPrimary, RoundedCornerShape(20.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("MÚSICA CONCLUÍDA!", fontSize = 20.sp, fontWeight = FontWeight.Black, color = GoldLight)
                        Spacer(Modifier.height(8.dp))
                        Text("Pontuação: $score  •  Precisão: $pct%", color = TextPrimary, fontSize = 15.sp)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = ::restart) { Text("Tocar Novamente", fontWeight = FontWeight.Bold) }
                            OutlinedButton(onClick = onBackToList) { Text("Outras Músicas", color = TextPrimary) }
                        }
                    }
                }
            }
        }

        // Interactive Piano Keyboard synced below
        PianoKeyboardView(
            startWhiteIndex = startWhiteIndex,
            visibleWhiteCount = visibleWhitesCount,
            pressedNotes = vm.pressedPrimaryNotes,
            accentColor = CyanAccent,
            labelMode = vm.labelMode,
            highlightNotes = highlightMidis,
            onNoteOn = { midi, vel ->
                vm.noteOnPrimary(midi, vel)
                val matchIdx = activeNotes.indices.firstOrNull { idx ->
                    idx !in hitNoteIndices &&
                        activeNotes[idx].midi == midi &&
                        kotlin.math.abs(activeNotes[idx].startBeat - currentBeat) <= 0.95f
                }
                if (matchIdx != null) {
                    hitNoteIndices.add(matchIdx)
                    hitCount++
                    combo++
                    score += 100 + (combo * 10)
                } else {
                    combo = 0
                }
            },
            onNoteOff = { midi -> vm.noteOffPrimary(midi) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }

    // Track Picker Modal for multi-track MIDI files (e.g. isolate Lead Guitar Solo or Piano!)
    if (showTrackDialog) {
        Dialog(onDismissRequest = { showTrackDialog = false }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f)
                    .border(1.5.dp, GoldPrimary.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Escolher Faixa do MIDI", fontSize = 17.sp, fontWeight = FontWeight.Black, color = GoldLight)
                            Text("Isole a Guitarra Solo, Piano, Violão ou Melodia", fontSize = 11.sp, color = TextSecondary)
                        }
                        IconButton(onClick = { showTrackDialog = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = TextSecondary)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(song.tracks.indices.toList()) { idx ->
                            val tr = song.tracks[idx]
                            val inst = Instruments.byId(tr.instrumentId)
                            val isSel = idx == selectedTrackIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSel) GoldPrimary.copy(alpha = 0.22f) else SurfaceElevated)
                                    .border(1.dp, if (isSel) GoldPrimary else BorderSubtle, RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedTrackIndex = idx
                                        vm.primaryInstrument = inst
                                        showTrackDialog = false
                                        vm.showStatus("Faixa: ${tr.name} (${inst.name})")
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tr.name, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text("${inst.name} • ${tr.notes.size} notas", color = TextSecondary, fontSize = 11.sp)
                                }
                                if (isSel) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = GoldPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
