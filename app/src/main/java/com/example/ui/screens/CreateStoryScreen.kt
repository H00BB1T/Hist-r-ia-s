package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.AgeGroup
import com.example.domain.model.PlanTier
import com.example.domain.model.SavedCharacter
import com.example.domain.model.StoryGenre
import com.example.domain.model.StoryLength
import com.example.domain.model.VisualStyle
import com.example.domain.service.SafetyModerationPolicy
import com.example.ui.viewmodel.StoryDraftUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateStoryScreen(
    draft: StoryDraftUiState,
    userPlanTier: PlanTier,
    onUpdateDraft: ((StoryDraftUiState) -> StoryDraftUiState) -> Unit,
    onGenerateRandomIdea: () -> Unit,
    onGenerateStory: () -> Unit,
    onClearContinuation: () -> Unit = {},
    savedCharacters: List<SavedCharacter> = emptyList(),
    onPickCharacter: (SavedCharacter) -> Unit = {},
    onOpenCharacterVault: () -> Unit = {}
) {
    val safetyCheck = remember(draft.prompt, draft.characterNames) {
        if (draft.prompt.isBlank() && draft.characterNames.isBlank()) null
        else SafetyModerationPolicy.validateUserPrompt(draft.prompt, draft.characterNames)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("create_story_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (draft.continuationFromStoryTitle != null) "Criar Continuação" else "Criar Nova História",
                    style = MaterialTheme.typography.displaySmall
                )
                Text(
                    "Personalize cada detalhe ou peça uma ideia mágica aleatória.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (draft.continuationFromStoryTitle != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("continuation_banner_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Continuação de: ${draft.continuationFromStoryTitle}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Personagens, estilo visual e tema foram preenchidos automaticamente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        OutlinedButton(
                            onClick = onClearContinuation,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clear_continuation_button")
                        ) {
                            Text("Limpar")
                        }
                    }
                }
            }
        }

        // Prompt + Random Idea
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ideia da História",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onGenerateRandomIdea,
                            enabled = !draft.isGeneratingIdea && !draft.isGeneratingStory,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("random_idea_button")
                        ) {
                            if (draft.isGeneratingIdea) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Aleatória")
                        }
                    }

                    OutlinedTextField(
                        value = draft.prompt,
                        onValueChange = { value -> onUpdateDraft { it.copy(prompt = value) } },
                        label = { Text("Descreva a aventura desejada...") },
                        placeholder = { Text("Ex: Uma corujinha medrosa que descobre o brilho das estrelas") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story_prompt_input")
                    )

                    if (safetyCheck != null && !safetyCheck.allowed) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = safetyCheck.reason.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // Character Vault Quick Pick
        item {
            CharacterVaultQuickPickStrip(
                characters = savedCharacters,
                onPickCharacter = onPickCharacter,
                onOpenVault = onOpenCharacterVault
            )
        }

        // Age Group & Story Length
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Faixa Etária", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AgeGroup.entries.forEach { age ->
                            FilterChip(
                                selected = draft.ageGroup == age,
                                onClick = { onUpdateDraft { it.copy(ageGroup = age) } },
                                label = { Text(age.labelPt) },
                                modifier = Modifier.testTag("age_chip_${age.name}")
                            )
                        }
                    }
                    Text(
                        text = draft.ageGroup.descriptionPt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text("Tamanho da História", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StoryLength.entries.forEach { len ->
                            FilterChip(
                                selected = draft.length == len,
                                onClick = { onUpdateDraft { it.copy(length = len) } },
                                label = { Text("${len.labelPt} (${len.chapterCount} cap.)") },
                                modifier = Modifier.testTag("length_chip_${len.name}")
                            )
                        }
                    }
                }
            }
        }

        // Genre
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Gênero Literário", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StoryGenre.entries.forEach { genre ->
                            FilterChip(
                                selected = draft.genre == genre,
                                onClick = { onUpdateDraft { it.copy(genre = genre) } },
                                label = { Text(genre.labelPt) }
                            )
                        }
                    }
                }
            }
        }

        // Characters, traits, setting, moral
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Personagens e Cenário (Opcional)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = draft.characterNames,
                        onValueChange = { v -> onUpdateDraft { it.copy(characterNames = v) } },
                        label = { Text("Nomes dos personagens") },
                        placeholder = { Text("Ex: Sofia, Téo o coelho") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.traits,
                        onValueChange = { v -> onUpdateDraft { it.copy(traits = v) } },
                        label = { Text("Características") },
                        placeholder = { Text("Ex: Curiosa, gentil, usa cachecol azul") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.setting,
                        onValueChange = { v -> onUpdateDraft { it.copy(setting = v) } },
                        label = { Text("Cenário e acontecimentos") },
                        placeholder = { Text("Ex: Floresta iluminada com pontes de nuvens") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.moralTheme,
                        onValueChange = { v -> onUpdateDraft { it.copy(moralTheme = v) } },
                        label = { Text("Valor ou ensinamento") },
                        placeholder = { Text("Ex: Coragem, respeito e trabalho em equipe") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Visual Style
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Estilo das Ilustrações", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VisualStyle.entries.forEach { style ->
                            val locked = userPlanTier.ordinal < style.minTier.ordinal
                            FilterChip(
                                selected = draft.visualStyle == style,
                                onClick = { onUpdateDraft { it.copy(visualStyle = style) } },
                                label = {
                                    Text(
                                        if (locked) "${style.labelPt} (${style.minTier.displayName})"
                                        else style.labelPt
                                    )
                                },
                                leadingIcon = if (locked) {
                                    { Icon(Icons.Default.Lock, contentDescription = null, Modifier.size(14.dp)) }
                                } else null
                            )
                        }
                    }
                }
            }
        }

        // Streaming Generation Progress & CTA
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (userPlanTier == PlanTier.FREE) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.tertiaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (userPlanTier == PlanTier.FREE) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = if (userPlanTier == PlanTier.FREE) {
                            "Plano Gratuito: exibe 1 anúncio familiar ao criar a história."
                        } else {
                            "Plano ${userPlanTier.displayName}: criação de histórias sem anúncios."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (userPlanTier == PlanTier.FREE) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.testTag("create_story_ad_notice")
                    )
                }
            }

            AnimatedVisibility(visible = draft.isGeneratingStory) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Escrevendo sua história mágica...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            "${draft.streamingChars} caracteres gerados em tempo real",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Button(
                onClick = onGenerateStory,
                enabled = !draft.isGeneratingStory && !draft.isShowingAd &&
                    draft.prompt.isNotBlank() && (safetyCheck?.allowed != false),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("generate_story_button"),
                shape = RoundedCornerShape(18.dp)
            ) {
                if (draft.isShowingAd) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Preparando anúncio...")
                } else if (draft.isGeneratingStory) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Gerando capítulos...")
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Gerar História com IA", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
