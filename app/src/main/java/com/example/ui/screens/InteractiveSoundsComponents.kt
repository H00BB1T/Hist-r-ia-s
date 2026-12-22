package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.media.AndroidStoryNarrator
import com.example.domain.model.InteractiveSoundType
import com.example.domain.model.PlanTier
import com.example.domain.model.Story
import com.example.domain.model.StorySoundCue
import com.example.ui.viewmodel.InteractiveSoundsUiState
import com.example.ui.viewmodel.PendingSoundAdAction
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChapterInlineSoundStrip(
    chapterCues: List<StorySoundCue>,
    playingCueId: String?,
    onPlayCue: (StorySoundCue) -> Unit,
    onStopCue: () -> Unit
) {
    if (chapterCues.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chapter_inline_sound_strip"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Sons deste capítulo (toque para ouvir):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            chapterCues.forEach { cue ->
                val isPlaying = playingCueId == cue.id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isPlaying) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    border = if (isPlaying) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
                    } else null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable {
                            if (isPlaying) onStopCue() else onPlayCue(cue)
                        }
                        .testTag("inline_sound_chip_${cue.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = cue.soundType.emoji, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = cue.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isPlaying) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Parar som" else "Tocar som",
                            modifier = Modifier.size(18.dp),
                            tint = if (isPlaying) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveSoundsCard(
    story: Story,
    currentChapterIndex: Int,
    cues: List<StorySoundCue>,
    playingCueId: String?,
    planTier: PlanTier,
    maxSoundsAllowed: Int,
    soundsUiState: InteractiveSoundsUiState,
    onOpenAddDialog: () -> Unit,
    onSuggestWithAi: () -> Unit,
    onPlayCue: (StorySoundCue) -> Unit,
    onStopCue: () -> Unit,
    onDeleteCue: (StorySoundCue) -> Unit
) {
    val isFree = planTier == PlanTier.FREE
    val isAtLimit = cues.size >= maxSoundsAllowed
    val busy = soundsUiState.isSuggesting || soundsUiState.isShowingAd

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("interactive_sounds_card"),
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
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Sons Interativos",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tocam ao apertar e durante a narração",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isAtLimit) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Text(
                        text = "${cues.size}/$maxSoundsAllowed",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isAtLimit) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("interactive_sounds_quota_badge")
                    )
                }
            }

            Text(
                text = when {
                    isAtLimit && planTier == PlanTier.FREE ->
                        "Você usou os $maxSoundsAllowed sons gratuitos desta história. No Premium são até 6 e no Premium Plus até 12 sem anúncios!"
                    isAtLimit && planTier == PlanTier.PREMIUM ->
                        "Você atingiu os $maxSoundsAllowed sons do plano Premium. No Premium Plus são até 12 sons por história!"
                    isFree ->
                        "No plano Gratuito, assista a 1 anúncio de recompensa para liberar cada som (até $maxSoundsAllowed por história)."
                    else ->
                        "Plano ${planTier.displayName}: adicione até $maxSoundsAllowed sons interativos sem anúncios!"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenAddDialog,
                    enabled = !busy && !isAtLimit,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_sound_cue_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = if (isFree) Icons.Default.PlayCircle else Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isFree) "Adicionar Som (Anúncio)" else "Adicionar Som",
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = onSuggestWithAi,
                    enabled = !busy && !isAtLimit,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("suggest_sounds_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (soundsUiState.isSuggesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (soundsUiState.isSuggesting) "Escolhendo..." else "Sugerir com IA",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (cues.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = "Nenhum som adicionado ainda. Crie efeitos mágicos como chuva, passarinhos, sino alegre ou deixa a IA escolher os melhores momentos!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cues.forEach { cue ->
                        val isPlaying = playingCueId == cue.id
                        val isCurrentChapter = cue.chapterIndex == currentChapterIndex
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (isPlaying) onStopCue() else onPlayCue(cue) }
                                .testTag("sound_cue_row_${cue.id}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isPlaying) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else if (isCurrentChapter) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = cue.soundType.emoji,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cue.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${cue.soundType.labelPt} • Cap. ${cue.chapterIndex + 1}, Frase ${cue.sentenceIndex + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { if (isPlaying) onStopCue() else onPlayCue(cue) },
                                    modifier = Modifier.testTag("play_sound_cue_${cue.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Parar som" else "Ouvir som",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteCue(cue) },
                                    modifier = Modifier.testTag("delete_sound_cue_${cue.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Remover som",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddSoundCueDialog(
    story: Story,
    initialChapterIndex: Int,
    planTier: PlanTier,
    playingCueId: String?,
    onPreviewSound: (InteractiveSoundType) -> Unit,
    onStopSound: () -> Unit,
    onConfirm: (StorySoundCue) -> Unit,
    onDismiss: () -> Unit
) {
    val safeInitialChapter = initialChapterIndex.coerceIn(0, (story.chapters.size - 1).coerceAtLeast(0))
    var selectedChapter by remember { mutableIntStateOf(safeInitialChapter) }
    val sentences = remember(story.chapters, selectedChapter) {
        AndroidStoryNarrator.splitSentences(story.chapters.getOrNull(selectedChapter).orEmpty())
    }
    var selectedSentence by remember(selectedChapter) { mutableIntStateOf(0) }
    var selectedSound by remember { mutableStateOf(InteractiveSoundType.MAGIC_SPARKLE) }
    var customLabel by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todos") }

    val categories = remember { listOf("Todos", "Magia", "Natureza", "Animais", "Ação", "Aventura") }
    val filteredSounds = remember(selectedCategory) {
        if (selectedCategory == "Todos") InteractiveSoundType.entries
        else InteractiveSoundType.entries.filter { it.categoryPt == selectedCategory }
    }
    val previewToken = "preview_${selectedSound.name}"
    val isPreviewPlaying = playingCueId == previewToken

    AlertDialog(
        onDismissRequest = {
            onStopSound()
            onDismiss()
        },
        title = { Text("Adicionar Som Interativo") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (story.chapters.size > 1) {
                    Text("Capítulo:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        story.chapters.indices.forEach { idx ->
                            FilterChip(
                                selected = selectedChapter == idx,
                                onClick = { selectedChapter = idx },
                                label = { Text("Cap. ${idx + 1}") }
                            )
                        }
                    }
                }

                Text("Momento da história (toca durante a narração):", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sentences.take(8).forEachIndexed { sIdx, sentenceText ->
                        val isSelected = selectedSentence == sIdx
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedSentence = sIdx },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = if (isSelected) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            } else null
                        ) {
                            Text(
                                text = "${sIdx + 1}. ${sentenceText.take(90)}${if (sentenceText.length > 90) "..." else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(10.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Text("Escolha o efeito sonoro:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filteredSounds.forEach { sound ->
                        FilterChip(
                            selected = selectedSound == sound,
                            onClick = {
                                selectedSound = sound
                                onPreviewSound(sound)
                            },
                            label = { Text("${sound.emoji} ${sound.labelPt}") }
                        )
                    }
                }

                AssistChip(
                    onClick = {
                        if (isPreviewPlaying) onStopSound() else onPreviewSound(selectedSound)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isPreviewPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = {
                        Text(if (isPreviewPlaying) "Parar prévia" else "Ouvir prévia: ${selectedSound.labelPt}")
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )

                OutlinedTextField(
                    value = customLabel,
                    onValueChange = { if (it.length <= 40) customLabel = it },
                    label = { Text("Nome do momento (opcional)") },
                    placeholder = { Text("Ex: Chuva na floresta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeSentence = selectedSentence.coerceIn(0, (sentences.size - 1).coerceAtLeast(0))
                    val phrase = sentences.getOrNull(safeSentence).orEmpty().take(80)
                    val cue = StorySoundCue(
                        id = UUID.randomUUID().toString(),
                        storyId = story.id,
                        chapterIndex = selectedChapter,
                        sentenceIndex = safeSentence,
                        soundType = selectedSound,
                        label = customLabel.trim().ifBlank { selectedSound.labelPt },
                        triggerPhrase = phrase
                    )
                    onConfirm(cue)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_add_sound_button")
            ) {
                Text(if (planTier == PlanTier.FREE) "Liberar com Anúncio" else "Adicionar Som")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onStopSound()
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun SoundRewardedAdDialog(
    pendingAction: PendingSoundAdAction,
    isShowingAd: Boolean,
    onConfirmWatchAd: () -> Unit,
    onDismiss: () -> Unit
) {
    val description = when (pendingAction) {
        is PendingSoundAdAction.AddCue ->
            "No plano Gratuito, assista a 1 anúncio curto adequado para famílias para liberar o som '${pendingAction.cue.label}' nesta história (limite de ${pendingAction.limit} sons por história)."
        is PendingSoundAdAction.SuggestWithAi ->
            "No plano Gratuito, assista a 1 anúncio curto adequado para famílias para que a IA escolha e libere 1 som interativo nesta história (limite de ${pendingAction.limit} sons por história)."
    }

    AlertDialog(
        onDismissRequest = { if (!isShowingAd) onDismiss() },
        icon = { Icon(Icons.Default.MusicNote, contentDescription = null) },
        title = { Text("Liberar Som Interativo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(description)
                Text(
                    text = "Nos planos Premium (até 6 sons) e Premium Plus (até 12 sons) você adiciona sons direto, sem anúncios.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmWatchAd,
                enabled = !isShowingAd,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_sound_ad_button")
            ) {
                if (isShowingAd) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (isShowingAd) "Exibindo..." else "Assistir Anúncio")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isShowingAd,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Agora não")
            }
        }
    )
}
