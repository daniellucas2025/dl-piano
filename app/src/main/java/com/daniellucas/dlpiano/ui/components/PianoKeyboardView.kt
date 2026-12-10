package com.daniellucas.dlpiano.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.daniellucas.dlpiano.data.KeyLabelMode
import com.daniellucas.dlpiano.data.MusicTheory
import com.daniellucas.dlpiano.ui.theme.GoldPrimary
import kotlin.math.roundToInt

/**
 * Full 88-key (A0..C8) panoramic overview & scrollbar bar, inspired by Perfect Piano.
 */
@Composable
fun MiniMapKeyboardBar(
    startWhiteIndex: Int,
    visibleWhiteCount: Int,
    pressedNotes: Set<Int>,
    accentColor: Color,
    onStartWhiteIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalWhites = MusicTheory.allWhiteKeys.size
    val maxStart = (totalWhites - visibleWhiteCount).coerceAtLeast(0)
    val latestStart by rememberUpdatedState(startWhiteIndex)
    val latestMaxStart by rememberUpdatedState(maxStart)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0A0B10))
            .border(1.dp, Color(0xFF2D314D), RoundedCornerShape(8.dp))
            .pointerInput(visibleWhiteCount) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                    val target = (ratio * totalWhites - visibleWhiteCount / 2f).roundToInt()
                    onStartWhiteIndexChange(target.coerceIn(0, latestMaxStart))
                }
            }
            .pointerInput(visibleWhiteCount) {
                var accumPx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { accumPx = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        accumPx += dragAmount
                        val whitePx = size.width.toFloat() / totalWhites
                        val deltaKeys = (accumPx / whitePx).toInt()
                        if (deltaKeys != 0) {
                            accumPx -= deltaKeys * whitePx
                            onStartWhiteIndexChange((latestStart + deltaKeys).coerceIn(0, latestMaxStart))
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val wKeyW = size.width / totalWhites.toFloat()
            val h = size.height

            for (i in 0 until totalWhites) {
                val midi = MusicTheory.allWhiteKeys[i]
                val x = i * wKeyW
                val isPressed = midi in pressedNotes
                drawRect(
                    color = if (isPressed) accentColor else Color(0xFFE6E8EF),
                    topLeft = Offset(x + 0.5f, 2f),
                    size = Size((wKeyW - 1f).coerceAtLeast(1f), h - 4f)
                )
            }

            for (i in 0 until totalWhites - 1) {
                val midi = MusicTheory.allWhiteKeys[i]
                val nextMidi = MusicTheory.allWhiteKeys[i + 1]
                if (nextMidi - midi == 2) {
                    val blackMidi = midi + 1
                    val isPressed = blackMidi in pressedNotes
                    val bx = (i + 1) * wKeyW - wKeyW * 0.34f
                    drawRect(
                        color = if (isPressed) accentColor else Color(0xFF131520),
                        topLeft = Offset(bx, 2f),
                        size = Size(wKeyW * 0.68f, h * 0.58f)
                    )
                }
            }

            val winX = startWhiteIndex * wKeyW
            val winW = visibleWhiteCount * wKeyW
            drawRect(
                color = Color(0xAA06070C),
                topLeft = Offset.Zero,
                size = Size(winX.coerceAtLeast(0f), h)
            )
            drawRect(
                color = Color(0xAA06070C),
                topLeft = Offset(winX + winW, 0f),
                size = Size((size.width - (winX + winW)).coerceAtLeast(0f), h)
            )
            drawRoundRect(
                color = GoldPrimary,
                topLeft = Offset(winX + 1f, 1.5f),
                size = Size((winW - 2f).coerceAtLeast(4f), h - 3f),
                cornerRadius = CornerRadius(5f, 5f),
                style = Stroke(width = 2.5f)
            )
        }
    }
}

/**
 * Photorealistic 3D Concert Grand Piano Keyboard with multi-touch chords, glissando,
 * velocity sensitivity, sculpted ivory & ebony keys, mahogany/velvet top rail, and LED glow.
 */
@Composable
fun PianoKeyboardView(
    startWhiteIndex: Int,
    visibleWhiteCount: Int,
    pressedNotes: Set<Int>,
    accentColor: Color,
    labelMode: KeyLabelMode,
    highlightNotes: Set<Int> = emptySet(),
    onNoteOn: (midi: Int, velocity: Float) -> Unit,
    onNoteOff: (midi: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val allWhites = MusicTheory.allWhiteKeys
    val safeStart = startWhiteIndex.coerceIn(0, (allWhites.size - visibleWhiteCount).coerceAtLeast(0))
    val visibleWhites = remember(safeStart, visibleWhiteCount) {
        allWhites.subList(safeStart, (safeStart + visibleWhiteCount).coerceAtMost(allWhites.size))
    }

    val pointerToMidi = remember { mutableMapOf<PointerId, Int>() }
    val latestVisibleWhites by rememberUpdatedState(visibleWhites)
    val latestOnNoteOn by rememberUpdatedState(onNoteOn)
    val latestOnNoteOff by rememberUpdatedState(onNoteOff)

    DisposableEffect(Unit) {
        onDispose {
            pointerToMidi.values.distinct().forEach { latestOnNoteOff(it) }
            pointerToMidi.clear()
        }
    }

    fun hitTestMidi(x: Float, y: Float, width: Float, height: Float, whites: List<Int>): Int? {
        if (whites.isEmpty() || width <= 0f || height <= 0f) return null
        val keyW = width / whites.size.toFloat()
        val blackH = height * 0.61f
        val blackW = keyW * 0.62f

        if (y <= blackH) {
            // Only hit-test black keys that are visibly rendered between white keys
            for (i in 0 until whites.size) {
                val midi = whites[i]
                val nextBlack = midi + 1
                if (nextBlack <= MusicTheory.MAX_MIDI && MusicTheory.isBlackKey(nextBlack)) {
                    val bx = (i + 1) * keyW - blackW / 2f
                    if (x in bx..(bx + blackW)) {
                        return nextBlack
                    }
                }
            }
        }

        val wIdx = (x / keyW).toInt().coerceIn(0, whites.lastIndex)
        return whites[wIdx]
    }

    val labelPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF08090E))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val whites = latestVisibleWhites

                        for (change in event.changes) {
                            val id = change.id
                            if (change.pressed) {
                                val pos = change.position
                                val hitMidi = hitTestMidi(pos.x, pos.y, w, h, whites)
                                val prevMidi = pointerToMidi[id]

                                if (hitMidi != prevMidi) {
                                    if (prevMidi != null) {
                                        pointerToMidi.remove(id)
                                        if (prevMidi !in pointerToMidi.values) {
                                            latestOnNoteOff(prevMidi)
                                        }
                                    }
                                    if (hitMidi != null) {
                                        val vel = (0.45f + 0.55f * (pos.y / h).coerceIn(0f, 1f))
                                        pointerToMidi[id] = hitMidi
                                        latestOnNoteOn(hitMidi, vel)
                                    }
                                }
                                change.consume()
                            } else if (event.type == PointerEventType.Release || !change.pressed) {
                                val prevMidi = pointerToMidi.remove(id)
                                if (prevMidi != null && prevMidi !in pointerToMidi.values) {
                                    latestOnNoteOff(prevMidi)
                                }
                                change.consume()
                            }
                        }
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val count = visibleWhites.size
        if (count == 0) return@Canvas
        val keyW = w / count.toFloat()
        val blackW = keyW * 0.62f
        val blackH = h * 0.60f

        val woodRailH = 7.dp.toPx()
        val feltH = 4.dp.toPx()
        val topOffset = woodRailH + feltH

        // Glossy ebony wood rail + gold hairline + crimson velvet felt
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF2B1B17), Color(0xFF140C0B))),
            topLeft = Offset.Zero,
            size = Size(w, woodRailH)
        )
        drawLine(
            color = GoldPrimary.copy(alpha = 0.55f),
            start = Offset(0f, woodRailH - 0.8f),
            end = Offset(w, woodRailH - 0.8f),
            strokeWidth = 1.2f
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF991B1B), Color(0xFF450A0A))),
            topLeft = Offset(0f, woodRailH),
            size = Size(w, feltH)
        )

        val gap = 1.2.dp.toPx()
        val lipHeight = 7.dp.toPx()
        val cornerR = CornerRadius(7.dp.toPx(), 7.dp.toPx())

        // 1. Draw Sculpted Ivory White Keys
        for (i in 0 until count) {
            val midi = visibleWhites[i]
            val x = i * keyW
            val isPressed = midi in pressedNotes
            val isHint = midi in highlightNotes
            val kw = (keyW - gap * 2f).coerceAtLeast(2f)
            val keyTop = topOffset
            val pressShift = if (isPressed) 3.dp.toPx() else 0f
            val totalKeyH = h - keyTop - 2.dp.toPx()
            val faceH = totalKeyH - (if (isPressed) 2.dp.toPx() else lipHeight)

            // Bottom 3D ivory front lip (thinner when pressed down)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFA0A8BA), Color(0xFF6B7285)),
                    startY = keyTop + faceH - 6f,
                    endY = h
                ),
                topLeft = Offset(x + gap, keyTop + pressShift),
                size = Size(kw, (totalKeyH - pressShift).coerceAtLeast(4f)),
                cornerRadius = cornerR
            )

            // Main ivory key surface
            val keyBrush = when {
                isPressed -> Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.55f),
                        accentColor.copy(alpha = 0.28f),
                        Color(0xFFE2E6F0),
                        Color(0xFFCFD6E6)
                    ),
                    startY = keyTop,
                    endY = keyTop + faceH
                )
                isHint -> Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFBEB), Color(0xFFFDE68A), Color(0xFFF59E0B)),
                    startY = keyTop,
                    endY = keyTop + faceH
                )
                else -> Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFE7EAF2), // subtle shadow right under red felt
                        Color(0xFFFDFDFF), // crisp ivory mid
                        Color(0xFFF7F8FC),
                        Color(0xFFE9EDF5)  // gentle lower curve
                    ),
                    startY = keyTop,
                    endY = keyTop + faceH
                )
            }

            drawRoundRect(
                brush = keyBrush,
                topLeft = Offset(x + gap, keyTop + pressShift),
                size = Size(kw, (faceH - pressShift * 0.5f).coerceAtLeast(4f)),
                cornerRadius = cornerR
            )

            // Left/Right subtle bevel edges for crisp separation
            drawLine(
                color = Color.White.copy(alpha = if (isPressed) 0.25f else 0.75f),
                start = Offset(x + gap + 1f, keyTop + pressShift + 2f),
                end = Offset(x + gap + 1f, keyTop + faceH - 6f),
                strokeWidth = 1.2f
            )
            drawLine(
                color = Color(0x28000000),
                start = Offset(x + gap + kw - 1f, keyTop + pressShift + 2f),
                end = Offset(x + gap + kw - 1f, keyTop + faceH - 6f),
                strokeWidth = 1.2f
            )

            // Top shadow cast by the red felt rail
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x45000000), Color.Transparent),
                    startY = keyTop + pressShift,
                    endY = keyTop + pressShift + 14.dp.toPx()
                ),
                topLeft = Offset(x + gap, keyTop + pressShift),
                size = Size(kw, 14.dp.toPx())
            )

            // Glowing LED strip at top of pressed/hinted key
            if (isPressed || isHint) {
                val glowColor = if (isPressed) accentColor else GoldPrimary
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(glowColor, glowColor.copy(alpha = 0f)),
                        startY = keyTop,
                        endY = keyTop + 22.dp.toPx()
                    ),
                    topLeft = Offset(x + gap, keyTop),
                    size = Size(kw, 22.dp.toPx())
                )
                drawRect(
                    color = glowColor,
                    topLeft = Offset(x + gap, keyTop),
                    size = Size(kw, 4.dp.toPx())
                )
            }

            // Note Label + Middle C gold indicator dot
            if (labelMode != KeyLabelMode.OFF) {
                val label = MusicTheory.noteLabel(midi, labelMode)
                val isMiddleC = (midi == 60)
                if (isMiddleC) {
                    drawCircle(
                        color = GoldPrimary,
                        radius = 3.5.dp.toPx(),
                        center = Offset(x + keyW / 2f, keyTop + faceH - 32.dp.toPx())
                    )
                }
                labelPaint.textSize = (keyW * 0.25f).coerceIn(16f, 32f)
                labelPaint.color = when {
                    isPressed -> android.graphics.Color.rgb(25, 28, 42)
                    isMiddleC -> android.graphics.Color.rgb(175, 118, 12)
                    else -> android.graphics.Color.rgb(92, 100, 118)
                }
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    x + keyW / 2f,
                    keyTop + faceH - 12.dp.toPx(),
                    labelPaint
                )
            }
        }

        // 2. Draw Sculpted 3D Ebony Black Keys
        for (i in 0 until count) {
            val midi = visibleWhites[i]
            val blackMidi = midi + 1
            if (blackMidi <= MusicTheory.MAX_MIDI && MusicTheory.isBlackKey(blackMidi)) {
                val bx = (i + 1) * keyW - blackW / 2f
                val isPressed = blackMidi in pressedNotes
                val isHint = blackMidi in highlightNotes
                val bHeight = if (isPressed) blackH - 3.dp.toPx() else blackH
                val bCorner = CornerRadius(5.5.dp.toPx(), 5.5.dp.toPx())

                // Realistic cast drop shadow onto adjacent white keys
                drawRoundRect(
                    color = Color(0x5A000000),
                    topLeft = Offset(bx + 3.dp.toPx(), topOffset + 4.dp.toPx()),
                    size = Size(blackW + 1.dp.toPx(), bHeight + 3.dp.toPx()),
                    cornerRadius = bCorner
                )

                // Outer ebony body (angled sides + front slope)
                val outerBrush = when {
                    isPressed -> Brush.verticalGradient(
                        listOf(accentColor.copy(alpha = 0.9f), Color(0xFF1A1C28), Color(0xFF0A0B10)),
                        startY = topOffset,
                        endY = topOffset + bHeight
                    )
                    isHint -> Brush.verticalGradient(
                        listOf(Color(0xFFFFE082), Color(0xFFD97706), Color(0xFF78350F)),
                        startY = topOffset,
                        endY = topOffset + bHeight
                    )
                    else -> Brush.verticalGradient(
                        listOf(Color(0xFF2E3244), Color(0xFF12141E), Color(0xFF06070B)),
                        startY = topOffset,
                        endY = topOffset + bHeight
                    )
                }

                drawRoundRect(
                    brush = outerBrush,
                    topLeft = Offset(bx, topOffset),
                    size = Size(blackW, bHeight),
                    cornerRadius = bCorner
                )

                // Sculpted raised top bevel face
                val sideInset = blackW * 0.13f
                val frontSlope = if (isPressed) 6.dp.toPx() else 12.dp.toPx()
                val topFaceH = (bHeight - frontSlope).coerceAtLeast(10f)

                val topFaceBrush = when {
                    isPressed -> Brush.verticalGradient(
                        listOf(accentColor, accentColor.copy(alpha = 0.65f)),
                        startY = topOffset,
                        endY = topOffset + topFaceH
                    )
                    isHint -> Brush.verticalGradient(
                        listOf(Color(0xFFFFF3C4), Color(0xFFF59E0B)),
                        startY = topOffset,
                        endY = topOffset + topFaceH
                    )
                    else -> Brush.verticalGradient(
                        listOf(Color(0xFF34384B), Color(0xFF1D202D), Color(0xFF151722)),
                        startY = topOffset,
                        endY = topOffset + topFaceH
                    )
                }

                drawRoundRect(
                    brush = topFaceBrush,
                    topLeft = Offset(bx + sideInset, topOffset + 1.5.dp.toPx()),
                    size = Size(blackW - sideInset * 2f, topFaceH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )

                // Specular highlight along bottom ridge of the top face
                drawLine(
                    color = Color.White.copy(alpha = if (isPressed) 0.45f else 0.18f),
                    start = Offset(bx + sideInset + 2f, topOffset + topFaceH),
                    end = Offset(bx + blackW - sideInset - 2f, topOffset + topFaceH),
                    strokeWidth = 1.5f
                )

                // Subtle glowing tip when pressed
                if (isPressed) {
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.85f),
                        topLeft = Offset(bx + sideInset, topOffset),
                        size = Size(blackW - sideInset * 2f, 4.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }

                // Subtle sharp note label on black keys when labels are enabled
                if (labelMode != KeyLabelMode.OFF && blackW >= 24.dp.toPx()) {
                    val bLabel = MusicTheory.noteLabel(blackMidi, labelMode)
                    labelPaint.textSize = (blackW * 0.28f).coerceIn(12f, 20f)
                    labelPaint.color = if (isPressed) android.graphics.Color.WHITE else android.graphics.Color.argb(175, 205, 213, 228)
                    drawContext.canvas.nativeCanvas.drawText(
                        bLabel,
                        bx + blackW / 2f,
                        topOffset + topFaceH - 6.dp.toPx(),
                        labelPaint
                    )
                }
            }
        }
    }
}
