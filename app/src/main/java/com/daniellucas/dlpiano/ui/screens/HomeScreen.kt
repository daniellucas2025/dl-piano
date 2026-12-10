package com.daniellucas.dlpiano.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniellucas.dlpiano.AppScreen
import com.daniellucas.dlpiano.PianoViewModel
import com.daniellucas.dlpiano.R
import com.daniellucas.dlpiano.audio.Instruments
import com.daniellucas.dlpiano.data.SongLibrary
import com.daniellucas.dlpiano.ui.theme.*

@Composable
fun HomeScreen(vm: PianoViewModel) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1F1638), BgObsidian),
                    radius = 1200f
                )
            )
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Studio Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brand_logo),
                        contentDescription = "DL PIANO",
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.5.dp, GoldPrimary.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "DL PIANO",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp,
                            color = GoldLight
                        )
                        Text(
                            text = "Estúdio Musical Completo • 100% Sem Anúncios",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }

                // Quick Stats Chips
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoBadge(
                        icon = Icons.Rounded.Piano,
                        text = "${Instruments.all.size} Instrumentos",
                        tint = GoldPrimary
                    )
                    InfoBadge(
                        icon = Icons.Rounded.MusicNote,
                        text = "${vm.allLearnSongs.size} Músicas",
                        tint = CyanAccent
                    )
                    InfoBadge(
                        icon = Icons.Rounded.GraphicEq,
                        text = "${vm.recordings.size} Gravações",
                        tint = EmeraldAccent
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Main 2x2 Perfect-Piano-style Mode Hub
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left Hero Card: Full Keyboard
                ModeHeroCard(
                    title = "TECLADO 88 TECLAS",
                    subtitle = "1 Fileira • 2 Fileiras • 2 Jogadores • Modo Acordes\nMultitoque real com ${Instruments.all.size} instrumentos de estúdio",
                    badge = "PRINCIPAL",
                    icon = Icons.Rounded.Piano,
                    gradient = listOf(Color(0xFF3E296B), Color(0xFF1A1530)),
                    accent = GoldPrimary,
                    onClick = { vm.currentScreen = AppScreen.PIANO },
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                )

                // Right Column: Learn + Drums + Recordings
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ModeHeroCard(
                        title = "APRENDER MÚSICA",
                        subtitle = "Notas caindo no teclado • Modo Espera e Pontuação",
                        badge = "${vm.allLearnSongs.size} MÚSICAS",
                        icon = Icons.Rounded.School,
                        gradient = listOf(Color(0xFF143A52), Color(0xFF101D2E)),
                        accent = CyanAccent,
                        onClick = { vm.currentScreen = AppScreen.LEARN },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ModeHeroCard(
                            title = "BATERIA & PADS",
                            subtitle = "12 Pads + Ritmos",
                            badge = "GROOVE",
                            icon = Icons.Rounded.GridView,
                            gradient = listOf(Color(0xFF4A1D3D), Color(0xFF1F1223)),
                            accent = Color(0xFFF472B6),
                            onClick = { vm.currentScreen = AppScreen.DRUMS },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )

                        ModeHeroCard(
                            title = "GRAVAÇÕES",
                            subtitle = "Ouvir e exportar WAV",
                            badge = "${vm.recordings.size} SALVAS",
                            icon = Icons.Rounded.LibraryMusic,
                            gradient = listOf(Color(0xFF134234), Color(0xFF0E211D)),
                            accent = EmeraldAccent,
                            onClick = { vm.currentScreen = AppScreen.RECORDINGS },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoBadge(icon: ImageVector, text: String, tint: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(SurfaceElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ModeHeroCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    gradient: List<Color>,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(gradient))
            .border(1.5.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f))
                        .border(1.dp, accent.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                }

                Text(
                    text = badge,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Column {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    letterSpacing = 0.6.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = TextSecondary
                )
            }
        }
    }
}
