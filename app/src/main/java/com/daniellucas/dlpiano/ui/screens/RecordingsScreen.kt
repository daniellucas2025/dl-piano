package com.daniellucas.dlpiano.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniellucas.dlpiano.AppScreen
import com.daniellucas.dlpiano.PianoViewModel
import com.daniellucas.dlpiano.data.Recording
import com.daniellucas.dlpiano.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecordingsScreen(vm: PianoViewModel) {
    var renamingTarget by remember { mutableStateOf<Recording?>(null) }
    var renameText by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    vm.stopPlayback()
                    vm.currentScreen = AppScreen.HOME
                }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = GoldPrimary)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("MINHAS GRAVAÇÕES", fontSize = 22.sp, fontWeight = FontWeight.Black, color = EmeraldAccent)
                    Text("Ouça suas músicas gravadas ou exporte em áudio WAV de alta qualidade", fontSize = 12.sp, color = TextSecondary)
                }
            }

            Button(
                onClick = { vm.currentScreen = AppScreen.PIANO },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
            ) {
                Icon(Icons.Rounded.Piano, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Gravar Nova", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(14.dp))

        if (vm.recordings.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Nenhuma gravação ainda", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text("Abra o Teclado e toque no botão Gravar para salvar suas músicas", fontSize = 12.sp, color = TextSecondary)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(vm.recordings, key = { it.id }) { rec ->
                    val isPlaying = vm.playingRecordingId == rec.id
                    val sec = rec.durationMs / 1000
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceStudio)
                            .border(
                                1.dp,
                                if (isPlaying) EmeraldAccent else BorderSubtle,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { vm.playRecording(rec) }) {
                            Icon(
                                if (isPlaying) Icons.Rounded.StopCircle else Icons.Rounded.PlayCircleFilled,
                                contentDescription = "Tocar",
                                tint = if (isPlaying) CrimsonRec else EmeraldAccent,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text(
                                "${rec.instrumentName} • ${String.format("%02d:%02d", sec / 60, sec % 60)} • ${rec.events.count { it.isNoteOn }} notas • ${dateFmt.format(Date(rec.createdAtMs))}",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }

                        // Export WAV
                        OutlinedButton(
                            onClick = { vm.exportRecordingWav(rec) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WAV", color = GoldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Spacer(Modifier.width(4.dp))

                        IconButton(onClick = {
                            renamingTarget = rec
                            renameText = rec.title
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Renomear", tint = TextSecondary)
                        }

                        IconButton(onClick = { vm.deleteRecording(rec) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Excluir", tint = CrimsonRec)
                        }
                    }
                }
            }
        }
    }

    renamingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingTarget = null },
            containerColor = SurfaceStudio,
            title = { Text("Renomear Gravação", color = GoldLight) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Nome da música") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.renameRecording(target, renameText)
                    renamingTarget = null
                }) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { renamingTarget = null }) { Text("Cancelar") }
            }
        )
    }
}
