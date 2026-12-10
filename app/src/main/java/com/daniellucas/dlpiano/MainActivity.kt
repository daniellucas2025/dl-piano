package com.daniellucas.dlpiano

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.daniellucas.dlpiano.ui.screens.DrumPadsScreen
import com.daniellucas.dlpiano.ui.screens.HomeScreen
import com.daniellucas.dlpiano.ui.screens.LearnPlayScreen
import com.daniellucas.dlpiano.ui.screens.PianoPlayScreen
import com.daniellucas.dlpiano.ui.screens.RecordingsScreen
import com.daniellucas.dlpiano.ui.theme.DLPianoTheme
import com.daniellucas.dlpiano.ui.theme.GoldLight
import com.daniellucas.dlpiano.ui.theme.GoldPrimary
import com.daniellucas.dlpiano.ui.theme.SurfaceElevated

class MainActivity : ComponentActivity() {

    private val viewModel: PianoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Immersive full-screen landscape studio mode
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        setContent {
            DLPianoTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (viewModel.currentScreen) {
                        AppScreen.HOME -> HomeScreen(viewModel)
                        AppScreen.PIANO -> PianoPlayScreen(viewModel)
                        AppScreen.LEARN -> LearnPlayScreen(viewModel)
                        AppScreen.DRUMS -> DrumPadsScreen(viewModel)
                        AppScreen.RECORDINGS -> RecordingsScreen(viewModel)
                    }

                    // Auto-Update Dialog
                    viewModel.availableUpdate?.let { info ->
                        val progress = viewModel.updateDownloadProgress
                        AlertDialog(
                            onDismissRequest = {
                                if (progress == null) viewModel.availableUpdate = null
                            },
                            containerColor = com.daniellucas.dlpiano.ui.theme.SurfaceStudio,
                            title = {
                                Text(
                                    "Nova versão disponível: v${info.versionName}",
                                    color = GoldLight,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        info.notes,
                                        color = com.daniellucas.dlpiano.ui.theme.TextPrimary,
                                        fontSize = 13.sp
                                    )
                                    if (progress != null) {
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier.fillMaxWidth(),
                                            color = GoldPrimary
                                        )
                                        Text(
                                            "Baixando: ${(progress * 100).toInt()}%",
                                            color = com.daniellucas.dlpiano.ui.theme.TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = { viewModel.startUpdateDownload() },
                                    enabled = progress == null
                                ) {
                                    Text(if (progress == null) "Atualizar Agora" else "Baixando...", fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                if (progress == null) {
                                    TextButton(onClick = { viewModel.availableUpdate = null }) {
                                        Text("Depois", color = com.daniellucas.dlpiano.ui.theme.TextSecondary)
                                    }
                                }
                            }
                        )
                    }

                    // Subtle studio status toast overlay
                    AnimatedVisibility(
                        visible = viewModel.statusMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp)
                    ) {
                        viewModel.statusMessage?.let { msg ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(SurfaceElevated.copy(alpha = 0.95f))
                                    .border(1.dp, GoldPrimary, RoundedCornerShape(50))
                                    .padding(horizontal = 18.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = msg,
                                    color = GoldLight,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
