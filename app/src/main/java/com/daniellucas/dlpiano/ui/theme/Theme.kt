package com.daniellucas.dlpiano.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgObsidian = Color(0xFF0C0D14)
val SurfaceStudio = Color(0xFF151726)
val SurfaceElevated = Color(0xFF1E2136)
val BorderSubtle = Color(0xFF2D314D)

val GoldPrimary = Color(0xFFE5B84B)
val GoldLight = Color(0xFFFFD875)
val VioletAccent = Color(0xFF8B5CF6)
val CyanAccent = Color(0xFF22D3EE)
val EmeraldAccent = Color(0xFF10B981)
val CrimsonRec = Color(0xFFEF4444)

val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)

private val DLPianoColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = Color(0xFF1A1404),
    secondary = VioletAccent,
    onSecondary = Color.White,
    tertiary = CyanAccent,
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = SurfaceStudio,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = CrimsonRec
)

@Composable
fun DLPianoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DLPianoColorScheme,
        content = content
    )
}
