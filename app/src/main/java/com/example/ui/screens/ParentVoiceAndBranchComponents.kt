package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.model.ParentVoiceRecording
import com.example.domain.model.PlanTier
import com.example.domain.model.Story
import com.example.domain.model.StoryBranchChoice
import com.example.domain.service.ParentVoicePlaybackState
import com.example.ui.viewmodel.StoryBranchUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentVoiceCard(
    story: Story,
    chapterIndex: Int,
    planTier: PlanTier,
    maxRecordings: Int,
    totalRecordingsSaved: Int,
    recording: ParentVoiceRecording?,
    voiceState: ParentVoicePlaybackState,
    onStartRecording: () -> Unit,
    onStopAndSave: (String) -> Unit,
    onCancelRecording: () -> Unit,
    onPlay: (ParentVoiceRecording) -> Unit,
    onStopPlayback: () -> Unit,
    onDelete: (ParentVoiceRecording) -> Unit,
    onOpenPlans: () -> Unit
) {
    val context = LocalContext.current
    val isPaid = maxRecordings != 0
    val storageKey = "${story.id}_ch$chapterIndex"
    val isRecordingThis = voiceState.isRecording && voiceState.recordingTargetKey == storageKey
    val isPlayingThis = voiceState.isPlaying && voiceState.playingKey == storageKey
    var selectedLabel by remember { mutableStateOf(recording?.recordedByLabel ?: "Mamãe") }
    var permissionDeniedHint by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedHint = false
            onStartRecording()
        } else {
            permissionDeniedHint = true
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_voice_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isPaid) Icons.Default.Mic else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (isPaid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    )
                    Column {
                        Text("Voz dos Pais", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (isPaid) {
                                "Grave sua voz lendo o Capítulo ${chapterIndex + 1}"
                            } else {
                                "Exclusivo dos planos Premium e Premium Plus"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isPaid) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = when {
                            !isPaid -> "Pago"
                            maxRecordings < 0 -> "Ilimitado"
                            else -> "$totalRecordingsSaved/$maxRecordings"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isPaid) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (!isPaid) {
                Text(
                    text = "No Premium você salva até 5 gravações afetivas (Mamãe, Papai, Vovó, Vovô) e no Premium Plus grava sem limite — para seu pequeno ouvir sua voz mesmo quando você estiver fora!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onOpenPlans,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("parent_voice_upgrade_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ver Planos Pagos")
                }
            } else {
                Text("Quem está lendo:", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Mamãe", "Papai", "Vovó", "Vovô").forEach { who ->
                        FilterChip(
                            selected = selectedLabel == who,
                            onClick = { selectedLabel = who },
                            label = { Text(who) }
                        )
                    }
                }

                if (isRecordingThis) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Gravando... ${formatSec(voiceState.recordingSeconds)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onCancelRecording,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Cancelar")
                                }
                                Button(
                                    onClick = { onStopAndSave(selectedLabel) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stop_save_parent_voice_button")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Salvar")
                                }
                            }
                        }
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    permissionDeniedHint = false
                                    onStartRecording()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            enabled = !voiceState.isRecording,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("record_parent_voice_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (recording == null) "Gravar Voz" else "Regravar")
                        }

                        if (recording != null) {
                            OutlinedButton(
                                onClick = { if (isPlayingThis) onStopPlayback() else onPlay(recording) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("play_parent_voice_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlayingThis) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (isPlayingThis) {
                                        "Parar (${formatSec(voiceState.playbackPositionSec)})"
                                    } else {
                                        "Ouvir ${recording.recordedByLabel} (${formatSec(recording.durationSec)})"
                                    }
                                )
                            }
                            IconButton(
                                onClick = { onDelete(recording) },
                                modifier = Modifier.testTag("delete_parent_voice_button")
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Remover gravação",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                if (permissionDeniedHint) {
                    Text(
                        text = "Permita o uso do microfone nas configurações do aparelho para gravar sua voz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (!voiceState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = voiceState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun StoryBranchCard(
    story: Story,
    currentChapterIndex: Int,
    planTier: PlanTier,
    maxBranchesPerStory: Int,
    branchState: StoryBranchUiState,
    onRequestChoices: () -> Unit,
    onSelectChoice: (StoryBranchChoice) -> Unit,
    onOpenPlans: () -> Unit
) {
    val isPaid = maxBranchesPerStory > 0
    val usedCount = branchState.branchesAddedByStory[story.id] ?: 0
    val isAtLimit = isPaid && usedCount >= maxBranchesPerStory
    val isForThisStory = branchState.storyId == story.id
    val choices = if (isForThisStory) branchState.choices else emptyList()
    val busy = branchState.isLoadingChoices || branchState.isGeneratingChapter

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("story_branch_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isPaid) Icons.AutoMirrored.Filled.AltRoute else Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Column {
                        Text(
                            text = "Escolha o Caminho",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = if (isPaid) {
                                "A criança decide o próximo capítulo!"
                            } else {
                                "Exclusivo dos planos Premium e Premium Plus"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = if (isPaid) "$usedCount/$maxBranchesPerStory" else "Pago",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (!isPaid) {
                Text(
                    text = "Transforme a história em uma aventura interativa! Nos planos Premium (até 3 escolhas por história) e Premium Plus (até 6), a criança escolhe o rumo e a IA escreve o próximo capítulo na hora.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                )
                OutlinedButton(
                    onClick = onOpenPlans,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("story_branch_upgrade_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Desbloquear nos Planos")
                }
            } else if (branchState.isGeneratingChapter) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text(
                        "A IA está escrevendo o novo capítulo da sua escolha...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            } else if (choices.isNotEmpty()) {
                Text(
                    "Qual caminho vamos seguir agora?",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                choices.forEach { choice ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectChoice(choice) }
                            .testTag("story_branch_option_${choice.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = choice.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (choice.toneHint.isNotBlank()) {
                                    Text(
                                        text = choice.toneHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Text(
                                text = choice.shortPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Button(
                    onClick = onRequestChoices,
                    enabled = !busy && !isAtLimit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("generate_branch_choices_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (branchState.isLoadingChoices) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when {
                            isAtLimit -> "Limite de escolhas atingido"
                            branchState.isLoadingChoices -> "Criando caminhos..."
                            else -> "Descobrir 2 Caminhos (Cap. ${currentChapterIndex + 1})"
                        }
                    )
                }
            }

            if (isForThisStory && !branchState.errorMessage.isNullOrBlank()) {
                Text(
                    text = branchState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun formatSec(totalSec: Int): String {
    val safe = totalSec.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%d:%02d".format(mins, secs)
}
