package com.daniellucas.dlpiano.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniellucas.dlpiano.AppScreen
import com.daniellucas.dlpiano.PianoViewModel
import com.daniellucas.dlpiano.audio.DrumPad
import com.daniellucas.dlpiano.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private data class GroovePattern(
    val name: String,
    val bpm: Int,
    val steps: List<List<DrumPad>>
)

private val GROOVES = listOf(
    GroovePattern(
        name = "Rock",
        bpm = 112,
        steps = listOf(
            listOf(DrumPad.KICK, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.SNARE, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.KICK, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.KICK, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.SNARE, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.HIHAT_OPEN)
        )
    ),
    GroovePattern(
        name = "Pop",
        bpm = 104,
        steps = listOf(
            listOf(DrumPad.KICK, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.SNARE, DrumPad.CLAP, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.KICK, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.KICK, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.SNARE, DrumPad.CLAP, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.HIHAT_CLOSED)
        )
    ),
    GroovePattern(
        name = "Bossa",
        bpm = 122,
        steps = listOf(
            listOf(DrumPad.KICK, DrumPad.RIM, DrumPad.RIDE),
            listOf(DrumPad.RIDE),
            listOf(DrumPad.RIDE),
            listOf(DrumPad.KICK, DrumPad.RIM, DrumPad.RIDE),
            listOf(DrumPad.KICK, DrumPad.RIDE),
            listOf(DrumPad.RIDE),
            listOf(DrumPad.RIM, DrumPad.RIDE),
            listOf(DrumPad.KICK, DrumPad.RIDE)
        )
    ),
    GroovePattern(
        name = "Funk",
        bpm = 100,
        steps = listOf(
            listOf(DrumPad.KICK, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.SNARE, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.KICK, DrumPad.HIHAT_OPEN),
            listOf(DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.KICK, DrumPad.RIM),
            listOf(DrumPad.SNARE, DrumPad.HIHAT_CLOSED),
            listOf(DrumPad.COWBELL, DrumPad.HIHAT_CLOSED)
        )
    )
)

private enum class PieceKind { CYMBAL, DRUM, KICK, COWBELL, PERCUSSION }

private data class DrumPieceLayout(
    val pad: DrumPad,
    val kind: PieceKind,
    val nx: Float,      // normalized center X (0..1)
    val ny: Float,      // normalized center Y (0..1)
    val nRadius: Float, // normalized radius relative to min(w, h)
    val shellColor: Color,
    val label: String
)

// Authentic Drummer's POV Acoustic Kit Layout (no awkward overlaps, true studio ergonomics)
private val DRUM_KIT_LAYOUT = listOf(
    // 1. Rear / Center Bass Drum (Kick) — anchored at bottom-center with realistic kick pedal
    DrumPieceLayout(DrumPad.KICK, PieceKind.KICK, 0.50f, 0.72f, 0.215f, Color(0xFF7F1D1D), "BUMBO"),

    // 2. Rack Toms mounted symmetrically right above the Kick Drum
    DrumPieceLayout(DrumPad.TOM_HIGH, PieceKind.DRUM, 0.39f, 0.33f, 0.155f, Color(0xFF991B1B), "TOM 1"),
    DrumPieceLayout(DrumPad.TOM_MID, PieceKind.DRUM, 0.61f, 0.33f, 0.165f, Color(0xFF991B1B), "TOM 2"),

    // 3. Snare Drum (bottom-left) & Floor Tom (bottom-right) flanking the Kick
    DrumPieceLayout(DrumPad.SNARE, PieceKind.DRUM, 0.27f, 0.71f, 0.195f, Color(0xFF2563EB), "CAIXA"),
    DrumPieceLayout(DrumPad.TOM_FLOOR, PieceKind.DRUM, 0.75f, 0.69f, 0.205f, Color(0xFF991B1B), "SURDO"),

    // 4. Overhead Cymbals (Crash top-left, Ride top-right) + Hi-Hat pair on drummer's left
    DrumPieceLayout(DrumPad.CRASH, PieceKind.CYMBAL, 0.19f, 0.21f, 0.190f, Color(0xFFD4AF37), "CRASH"),
    DrumPieceLayout(DrumPad.RIDE, PieceKind.CYMBAL, 0.83f, 0.24f, 0.215f, Color(0xFFE0B84C), "RIDE"),
    DrumPieceLayout(DrumPad.HIHAT_CLOSED, PieceKind.CYMBAL, 0.095f, 0.54f, 0.155f, Color(0xFFC9A227), "CHIMBAL"),
    DrumPieceLayout(DrumPad.HIHAT_OPEN, PieceKind.CYMBAL, 0.095f, 0.83f, 0.120f, Color(0xFFB89223), "ABERTO"),

    // 5. Studio Auxiliary Percussion (neatly positioned on hardware arms, zero overlap)
    DrumPieceLayout(DrumPad.RIM, PieceKind.PERCUSSION, 0.22f, 0.46f, 0.068f, Color(0xFFF97316), "ARO"),
    DrumPieceLayout(DrumPad.COWBELL, PieceKind.COWBELL, 0.74f, 0.45f, 0.072f, Color(0xFF64748B), "BELL"),
    DrumPieceLayout(DrumPad.CLAP, PieceKind.PERCUSSION, 0.92f, 0.74f, 0.082f, Color(0xFFEC4899), "PALMAS")
)

@Composable
fun DrumPadsScreen(vm: PianoViewModel) {
    var activeGroove by remember { mutableStateOf<GroovePattern?>(null) }
    var bpm by remember { mutableIntStateOf(110) }

    // Track last hit timestamp (nanos) for every drum piece for crisp 60fps impact animations
    val hitTimes = remember { mutableStateMapOf<DrumPad, Long>() }
    var animNowNanos by remember { mutableLongStateOf(0L) }

    // Animation ticker while any drum was hit recently
    LaunchedEffect(Unit) {
        while (isActive) {
            animNowNanos = withFrameNanos { it }
        }
    }

    fun strike(pad: DrumPad, velocity: Float = 0.94f) {
        vm.triggerDrum(pad, velocity)
        hitTimes[pad] = System.nanoTime()
    }

    // Groove Loop Sequencer
    LaunchedEffect(activeGroove, bpm) {
        val g = activeGroove ?: return@LaunchedEffect
        var step = 0
        while (isActive) {
            val pads = g.steps[step % g.steps.size]
            pads.forEach { strike(it, 0.82f) }
            val stepMs = (60_000L / bpm.coerceIn(60, 180)) / 2L
            delay(stepMs.coerceAtLeast(60L))
            step++
        }
    }

    val labelPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
    }
    val logoPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
    ) {
        // Top Studio Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceStudio)
                .border(0.5.dp, BorderSubtle)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = {
                    activeGroove = null
                    vm.currentScreen = AppScreen.HOME
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Rounded.Home, contentDescription = "Início", tint = GoldPrimary)
            }

            Text("BATERIA ACÚSTICA", fontWeight = FontWeight.Black, fontSize = 14.sp, color = GoldLight, letterSpacing = 1.sp)

            Spacer(Modifier.width(4.dp))

            GROOVES.forEach { g ->
                val isRunning = activeGroove == g
                FilterChip(
                    selected = isRunning,
                    onClick = {
                        if (isRunning) {
                            activeGroove = null
                        } else {
                            bpm = g.bpm
                            activeGroove = g
                        }
                    },
                    label = { Text(if (isRunning) "■ ${g.name}" else "▶ ${g.name}", fontSize = 11.sp) }
                )
            }

            Spacer(Modifier.weight(1f))

            Text("$bpm BPM", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = bpm.toFloat(),
                onValueChange = { bpm = it.toInt() },
                valueRange = 65f..170f,
                modifier = Modifier.width(120.dp),
                colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
            )
        }

        // Realistic Top-Down Acoustic Drum Kit Stage
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF23192D), Color(0xFF100E18), Color(0xFF07070C)),
                        radius = 1100f
                    )
                )
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Press) {
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    val base = min(w, h)
                                    for (change in event.changes) {
                                        if (change.pressed && !change.previousPressed) {
                                            val pos = change.position
                                            // Check smaller/upper auxiliary pieces first, then main drums/cymbals
                                            var bestPiece: DrumPieceLayout? = null
                                            var bestDistRatio = Float.MAX_VALUE
                                            for (piece in DRUM_KIT_LAYOUT) {
                                                val cx = piece.nx * w
                                                val cy = piece.ny * h
                                                val r = piece.nRadius * base
                                                val dist = hypot(pos.x - cx, pos.y - cy)
                                                if (dist <= r * 1.12f) {
                                                    val ratio = dist / r
                                                    if (ratio < bestDistRatio) {
                                                        bestDistRatio = ratio
                                                        bestPiece = piece
                                                    }
                                                }
                                            }
                                            bestPiece?.let { piece ->
                                                val vel = (1.0f - (bestDistRatio * 0.25f)).coerceIn(0.65f, 1.0f)
                                                strike(piece.pad, vel)
                                            }
                                            change.consume()
                                        }
                                    }
                                }
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val base = min(w, h)
                val now = System.nanoTime()
                // Reference animNowNanos so Compose redraws smoothly on every frame
                @Suppress("UNUSED_VARIABLE")
                val frameSync = animNowNanos

                // 1. Subtle drum rug & chrome hardware stand bars connecting the kit
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x3828203A), Color(0x00000000)),
                        center = Offset(w * 0.50f, h * 0.56f),
                        radius = w * 0.48f
                    ),
                    topLeft = Offset(w * 0.04f, h * 0.12f),
                    size = androidx.compose.ui.geometry.Size(w * 0.92f, h * 0.84f)
                )

                // Realistic curved chrome drum rack & boom cymbal arms
                val rackColor = Color(0xFF475569)
                val rackHighlight = Color(0xFF94A3B8)
                // Tom mount T-bar rising from Bass Drum
                drawLine(rackColor, Offset(w * 0.50f, h * 0.55f), Offset(w * 0.50f, h * 0.33f), strokeWidth = 6.dp.toPx())
                drawLine(rackColor, Offset(w * 0.39f, h * 0.33f), Offset(w * 0.61f, h * 0.33f), strokeWidth = 5.dp.toPx())
                // Left Crash & Hi-Hat boom stands
                drawLine(rackColor, Offset(w * 0.04f, h * 0.10f), Offset(w * 0.19f, h * 0.21f), strokeWidth = 4.dp.toPx())
                drawLine(rackColor, Offset(w * 0.095f, h * 0.54f), Offset(w * 0.095f, h * 0.83f), strokeWidth = 4.dp.toPx())
                // Right Ride boom stand
                drawLine(rackColor, Offset(w * 0.96f, h * 0.12f), Offset(w * 0.83f, h * 0.24f), strokeWidth = 4.dp.toPx())
                // Subtle metallic highlight on tom bar
                drawLine(rackHighlight.copy(alpha = 0.45f), Offset(w * 0.39f, h * 0.326f), Offset(w * 0.61f, h * 0.326f), strokeWidth = 1.5.dp.toPx())

                // 2. Render every Drum Kit piece with realistic textures & impact animations
                for (piece in DRUM_KIT_LAYOUT) {
                    val cx = piece.nx * w
                    val cy = piece.ny * h
                    val baseR = piece.nRadius * base
                    val lastHit = hitTimes[piece.pad] ?: 0L
                    val elapsedSec = ((now - lastHit) / 1_000_000_000.0).toFloat()
                    val hitAmt = if (lastHit > 0L && elapsedSec in 0f..0.28f) {
                        1f - (elapsedSec / 0.28f)
                    } else 0f

                    val scale = 1f + hitAmt * (if (piece.kind == PieceKind.CYMBAL) 0.05f else 0.07f)
                    val r = baseR * scale

                    // Ground shadow
                    drawCircle(
                        color = Color(0x66000000),
                        radius = r * 1.06f,
                        center = Offset(cx + 4.dp.toPx(), cy + 7.dp.toPx())
                    )

                    when (piece.kind) {
                        PieceKind.CYMBAL -> drawCymbal(cx, cy, r, piece, hitAmt)
                        PieceKind.DRUM -> drawAcousticDrum(cx, cy, r, piece, hitAmt)
                        PieceKind.KICK -> drawKickDrum(cx, cy, r, piece, hitAmt, logoPaint)
                        PieceKind.COWBELL -> drawCowbell(cx, cy, r, hitAmt)
                        PieceKind.PERCUSSION -> drawPercussionAccent(cx, cy, r, piece, hitAmt)
                    }

                    // Shockwave ring on impact
                    if (hitAmt > 0.01f) {
                        val waveR = r * (1.0f + (1f - hitAmt) * 0.35f)
                        drawCircle(
                            color = (if (piece.kind == PieceKind.CYMBAL) GoldLight else piece.pad.color)
                                .copy(alpha = hitAmt * 0.65f),
                            radius = waveR,
                            center = Offset(cx, cy),
                            style = Stroke(width = (3.dp.toPx() * hitAmt).coerceAtLeast(1f))
                        )
                    }

                    // Crisp label
                    if (piece.kind != PieceKind.KICK) {
                        labelPaint.textSize = (baseR * 0.23f).coerceIn(18f, 30f)
                        labelPaint.color = when {
                            hitAmt > 0.2f -> android.graphics.Color.WHITE
                            piece.kind == PieceKind.DRUM -> android.graphics.Color.rgb(35, 38, 52)
                            piece.kind == PieceKind.CYMBAL -> android.graphics.Color.rgb(42, 30, 5)
                            else -> android.graphics.Color.WHITE
                        }
                        val labelY = if (piece.kind == PieceKind.CYMBAL) cy + r * 0.56f else cy + r * 0.09f
                        drawContext.canvas.nativeCanvas.drawText(piece.label, cx, labelY, labelPaint)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCymbal(
    cx: Float,
    cy: Float,
    r: Float,
    piece: DrumPieceLayout,
    hitAmt: Float
) {
    // Hammered bronze radial gradient
    val cymbalBrush = Brush.radialGradient(
        colors = listOf(
            Color(0xFFFFF3B0),
            piece.shellColor,
            Color(0xFF9A7317),
            Color(0xFFE5C158),
            Color(0xFF7A5910)
        ),
        center = Offset(cx - r * 0.2f, cy - r * 0.2f),
        radius = r * 1.15f
    )
    drawCircle(brush = cymbalBrush, radius = r, center = Offset(cx, cy))

    // Concentric tonal lathe grooves
    for (ring in listOf(0.88f, 0.74f, 0.60f, 0.45f)) {
        drawCircle(
            color = Color(0x354A3505),
            radius = r * ring,
            center = Offset(cx, cy),
            style = Stroke(width = 1.2.dp.toPx())
        )
    }

    // Specular metallic glint on hit
    if (hitAmt > 0.01f) {
        drawCircle(
            color = Color(0xFFFFFBEB).copy(alpha = hitAmt * 0.45f),
            radius = r,
            center = Offset(cx, cy)
        )
    }

    // Outer bronze edge highlight
    drawCircle(
        color = Color(0xFFFFE58F).copy(alpha = 0.7f),
        radius = r,
        center = Offset(cx, cy),
        style = Stroke(width = 1.8.dp.toPx())
    )

    // Raised bronze bell dome + chrome wingnut center
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF8DC), Color(0xFFB48811)),
            center = Offset(cx - r * 0.06f, cy - r * 0.06f),
            radius = r * 0.26f
        ),
        radius = r * 0.22f,
        center = Offset(cx, cy)
    )
    drawCircle(color = Color(0xFF1E293B), radius = r * 0.075f, center = Offset(cx, cy))
    drawCircle(color = Color(0xFFCBD5E1), radius = r * 0.04f, center = Offset(cx, cy))
}

private fun DrawScope.drawAcousticDrum(
    cx: Float,
    cy: Float,
    r: Float,
    piece: DrumPieceLayout,
    hitAmt: Float
) {
    // Lacquered wooden outer shell rim
    drawCircle(
        color = piece.shellColor,
        radius = r * 1.04f,
        center = Offset(cx, cy)
    )

    // Chrome steel hoop
    drawCircle(
        brush = Brush.linearGradient(
            listOf(Color(0xFFF8FAFC), Color(0xFF64748B), Color(0xFFE2E8F0)),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r)
        ),
        radius = r,
        center = Offset(cx, cy)
    )

    // 8 Chrome tension lugs around the perimeter
    for (i in 0 until 8) {
        val angle = (i * 45.0) * PI / 180.0
        val lx = cx + cos(angle).toFloat() * (r * 0.99f)
        val ly = cy + sin(angle).toFloat() * (r * 0.99f)
        drawCircle(color = Color(0xFFCBD5E1), radius = 3.5.dp.toPx(), center = Offset(lx, ly))
        drawCircle(color = Color(0xFF475569), radius = 1.5.dp.toPx(), center = Offset(lx, ly))
    }

    // Coated white Mylar drumhead
    val headR = r * 0.87f
    val headBrush = Brush.radialGradient(
        colors = listOf(
            if (hitAmt > 0.05f) Color(0xFFFFFBEB) else Color(0xFFF8FAFC),
            Color(0xFFE2E8F0),
            Color(0xFFCBD5E1)
        ),
        center = Offset(cx - headR * 0.15f, cy - headR * 0.15f),
        radius = headR * 1.2f
    )
    drawCircle(brush = headBrush, radius = headR, center = Offset(cx, cy))

    // Subtle acoustic center dot / pinstripe ring
    drawCircle(
        color = Color(0x220F172A),
        radius = headR * 0.86f,
        center = Offset(cx, cy),
        style = Stroke(width = 1.5.dp.toPx())
    )

    // Impact glow flash on drumhead
    if (hitAmt > 0.01f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(piece.pad.color.copy(alpha = hitAmt * 0.55f), Color.Transparent),
                center = Offset(cx, cy),
                radius = headR
            ),
            radius = headR,
            center = Offset(cx, cy)
        )
    }
}

private fun DrawScope.drawKickDrum(
    cx: Float,
    cy: Float,
    r: Float,
    piece: DrumPieceLayout,
    hitAmt: Float,
    logoPaint: android.graphics.Paint
) {
    // Deep mahogany wood hoop + chrome rim
    drawCircle(color = Color(0xFF450A0A), radius = r * 1.05f, center = Offset(cx, cy))
    drawCircle(
        brush = Brush.linearGradient(
            listOf(GoldLight, Color(0xFF78560F), GoldPrimary),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r)
        ),
        radius = r * 0.99f,
        center = Offset(cx, cy)
    )

    // Ebony resonant bass drum head
    val headR = r * 0.88f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF23263A), Color(0xFF0E1019), Color(0xFF06070B)),
            center = Offset(cx, cy - headR * 0.15f),
            radius = headR * 1.1f
        ),
        radius = headR,
        center = Offset(cx, cy)
    )

    // Gold decorative ring + port hole
    drawCircle(
        color = GoldPrimary.copy(alpha = 0.65f),
        radius = headR * 0.82f,
        center = Offset(cx, cy),
        style = Stroke(width = 2.dp.toPx())
    )
    drawCircle(
        color = Color(0xFF030408),
        radius = headR * 0.17f,
        center = Offset(cx + headR * 0.36f, cy + headR * 0.34f)
    )
    drawCircle(
        color = GoldPrimary.copy(alpha = 0.5f),
        radius = headR * 0.17f,
        center = Offset(cx + headR * 0.36f, cy + headR * 0.34f),
        style = Stroke(width = 1.5.dp.toPx())
    )

    // Punch flash
    if (hitAmt > 0.01f) {
        drawCircle(
            color = GoldPrimary.copy(alpha = hitAmt * 0.35f),
            radius = headR,
            center = Offset(cx, cy)
        )
    }

    // Iconic "DL" + "BUMBO" center emblem
    logoPaint.textSize = (r * 0.34f).coerceIn(22f, 44f)
    logoPaint.color = android.graphics.Color.rgb(255, 216, 117)
    drawContext.canvas.nativeCanvas.drawText("DL", cx, cy - r * 0.06f, logoPaint)

    logoPaint.textSize = (r * 0.15f).coerceIn(13f, 20f)
    logoPaint.color = android.graphics.Color.rgb(180, 190, 210)
    drawContext.canvas.nativeCanvas.drawText("BUMBO", cx, cy + r * 0.16f, logoPaint)

    // Realistic Metallic Bass Drum Pedal & Felt Beater at bottom of Kick
    val pedalW = r * 0.34f
    val pedalH = r * 0.42f
    val pedalTop = cy + r * 0.62f - hitAmt * 5.dp.toPx()
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF94A3B8), Color(0xFF334155), Color(0xFF1E293B)),
            startY = pedalTop,
            endY = pedalTop + pedalH
        ),
        topLeft = Offset(cx - pedalW / 2f, pedalTop),
        size = androidx.compose.ui.geometry.Size(pedalW, pedalH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx())
    )
    drawRoundRect(
        color = if (hitAmt > 0.1f) GoldLight else Color(0xFFCBD5E1),
        topLeft = Offset(cx - pedalW / 2f, pedalTop),
        size = androidx.compose.ui.geometry.Size(pedalW, pedalH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        style = Stroke(width = 1.5.dp.toPx())
    )
    // Felt beater head striking the drum
    drawCircle(
        color = Color(0xFFF8FAFC),
        radius = r * 0.08f,
        center = Offset(cx, pedalTop - r * 0.08f)
    )
}

private fun DrawScope.drawCowbell(cx: Float, cy: Float, r: Float, hitAmt: Float) {
    val path = Path().apply {
        moveTo(cx - r * 0.55f, cy - r * 0.80f)
        lineTo(cx + r * 0.55f, cy - r * 0.80f)
        lineTo(cx + r * 0.90f, cy + r * 0.78f)
        lineTo(cx - r * 0.90f, cy + r * 0.78f)
        close()
    }
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            listOf(
                if (hitAmt > 0.1f) GoldLight else Color(0xFF94A3B8),
                Color(0xFF334155),
                Color(0xFF0F172A)
            ),
            startY = cy - r,
            endY = cy + r
        )
    )
    drawPath(
        path = path,
        color = if (hitAmt > 0.1f) Color.White else Color(0xFFCBD5E1),
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun DrawScope.drawPercussionAccent(
    cx: Float,
    cy: Float,
    r: Float,
    piece: DrumPieceLayout,
    hitAmt: Float
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                if (hitAmt > 0.1f) Color.White else piece.shellColor,
                piece.shellColor.copy(alpha = 0.45f),
                Color(0xFF141624)
            ),
            center = Offset(cx, cy),
            radius = r
        ),
        radius = r,
        center = Offset(cx, cy)
    )
    drawCircle(
        color = if (hitAmt > 0.1f) Color.White else piece.shellColor,
        radius = r,
        center = Offset(cx, cy),
        style = Stroke(width = 2.2.dp.toPx())
    )
}
