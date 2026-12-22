package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.PlanTier
import com.example.domain.model.SavedCharacter
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterVaultQuickPickStrip(
    characters: List<SavedCharacter>,
    onPickCharacter: (SavedCharacter) -> Unit,
    onOpenVault: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("character_vault_quick_pick"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Default.Face,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        "Baú de Personagens",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                TextButton(
                    onClick = onOpenVault,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_vault_from_create_button")
                ) {
                    Text(if (characters.isEmpty()) "Criar Herói" else "Gerenciar")
                }
            }
            if (characters.isEmpty()) {
                Text(
                    "Salve heróis recorrentes (nome, visual e bordão) para criar séries com os mesmos personagens!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    characters.forEach { ch ->
                        AssistChip(
                            onClick = { onPickCharacter(ch) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(ch.name) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CharacterVaultScreen(
    characters: List<SavedCharacter>,
    planTier: PlanTier,
    maxCharacters: Int,
    onSaveCharacter: (SavedCharacter) -> Boolean,
    onDeleteCharacter: (String) -> Unit,
    onUseInNewStory: (SavedCharacter) -> Unit,
    onOpenPlans: () -> Unit,
    onBack: () -> Unit
) {
    var editingCharacter by remember { mutableStateOf<SavedCharacter?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    val isAtLimit = characters.size >= maxCharacters

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("character_vault_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("vault_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Baú de Personagens", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Crie heróis fixos para aparecerem em várias histórias",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${characters.size}/$maxCharacters",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("character_vault_quota_badge")
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        editingCharacter = null
                        showDialog = true
                    },
                    enabled = !isAtLimit,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("add_character_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Novo Personagem")
                }
                if (isAtLimit && planTier != PlanTier.PREMIUM_PLUS) {
                    OutlinedButton(
                        onClick = onOpenPlans,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("vault_upgrade_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Mais Espaço")
                    }
                }
            }
            if (isAtLimit) {
                Text(
                    text = when (planTier) {
                        PlanTier.FREE -> "Você atingiu o limite de $maxCharacters heróis no Gratuito. No Premium são até 10 e no Premium Plus até 30!"
                        PlanTier.PREMIUM -> "Você atingiu $maxCharacters heróis no Premium. No Premium Plus cabem até 30!"
                        PlanTier.PREMIUM_PLUS -> "Limite máximo de $maxCharacters heróis atingido."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        if (characters.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.Face,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("Seu baú está vazio", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Adicione um bichinho, princesa, astronauta ou super-herói favorito com cores e bordão próprios!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(characters, key = { it.id }) { character ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_character_card_${character.id}"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(character.name, style = MaterialTheme.typography.titleMedium)
                                if (character.speciesOrRole.isNotBlank()) {
                                    Text(
                                        character.speciesOrRole,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        editingCharacter = character
                                        showDialog = true
                                    }
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar personagem")
                                }
                                IconButton(onClick = { onDeleteCharacter(character.id) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Remover personagem",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        if (character.appearance.isNotBlank()) {
                            Text("Visual: ${character.appearance}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (character.personality.isNotBlank()) {
                            Text("Jeito: ${character.personality}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (character.catchphrase.isNotBlank()) {
                            Text(
                                "Bordão: \"${character.catchphrase}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Button(
                            onClick = { onUseInNewStory(character) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("use_character_${character.id}"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Usar em Nova História")
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        CharacterEditorDialog(
            initial = editingCharacter,
            onSave = { saved ->
                if (onSaveCharacter(saved)) {
                    showDialog = false
                }
            },
            onDismiss = { showDialog = false }
        )
    }
}

@Composable
private fun CharacterEditorDialog(
    initial: SavedCharacter?,
    onSave: (SavedCharacter) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var role by remember { mutableStateOf(initial?.speciesOrRole.orEmpty()) }
    var appearance by remember { mutableStateOf(initial?.appearance.orEmpty()) }
    var personality by remember { mutableStateOf(initial?.personality.orEmpty()) }
    var catchphrase by remember { mutableStateOf(initial?.catchphrase.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Novo Herói" else "Editar Herói") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 32) name = it },
                    label = { Text("Nome *") },
                    placeholder = { Text("Ex: Pipoca") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_name_input")
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { if (it.length <= 40) role = it },
                    label = { Text("Espécie ou papel") },
                    placeholder = { Text("Ex: Coelhinho explorador") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = appearance,
                    onValueChange = { if (it.length <= 100) appearance = it },
                    label = { Text("Aparência (ajuda nas ilustrações)") },
                    placeholder = { Text("Ex: Pelinho amarelo, capa azul e mochila vermelha") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = personality,
                    onValueChange = { if (it.length <= 80) personality = it },
                    label = { Text("Personalidade") },
                    placeholder = { Text("Ex: Curioso, gentil e um pouquinho tímido") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = catchphrase,
                    onValueChange = { if (it.length <= 60) catchphrase = it },
                    label = { Text("Bordão (opcional)") },
                    placeholder = { Text("Ex: Orelhas atentas, lá vou eu!") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            SavedCharacter(
                                id = initial?.id ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                speciesOrRole = role.trim(),
                                appearance = appearance.trim(),
                                personality = personality.trim(),
                                catchphrase = catchphrase.trim(),
                                createdAtEpochMs = initial?.createdAtEpochMs ?: System.currentTimeMillis()
                            )
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_character_dialog_button")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancelar")
            }
        }
    )
}
