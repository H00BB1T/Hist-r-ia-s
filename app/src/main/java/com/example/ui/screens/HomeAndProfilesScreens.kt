package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AgeGroup
import com.example.domain.model.ChildProfile
import com.example.domain.model.PublicStory
import com.example.domain.model.ReadingAchievementsEngine
import com.example.domain.model.StickerId
import com.example.domain.model.Story
import com.example.domain.model.StoryGenre
import com.example.domain.service.QuotaAndPlanPolicy
import com.example.ui.theme.ForestMint
import com.example.ui.theme.LanternAmber
import com.example.ui.theme.StarGold
import com.example.ui.theme.TwilightIndigo
import com.example.ui.viewmodel.HistoriasMainUiState
import java.io.File
import java.util.Locale

@Composable
fun HomeScreen(
    state: HistoriasMainUiState,
    onCreateStoryClick: () -> Unit,
    onOpenChildSelector: () -> Unit,
    onOpenStory: (String) -> Unit,
    onOpenCommunityStory: (String) -> Unit,
    onOpenPlans: () -> Unit,
    onUnlockImagesWithAds: () -> Unit = {},
    onOpenStickers: () -> Unit = {},
    onOpenCharacterVault: () -> Unit = {},
    savedCharactersCount: Int = 0
) {
    val account = state.account
    val activeChild = state.activeChild
    val quota = account?.let { QuotaAndPlanPolicy.quotaForTier(it.tierEnum, state.planConfig) }
    val warnings = account?.let { QuotaAndPlanPolicy.nearLimitWarnings(it, state.planConfig) }.orEmpty()
    val childStories = remember(state.stories, activeChild) {
        if (activeChild == null) state.stories
        else state.stories.filter { it.childId == activeChild.id || it.childId.isBlank() }
    }
    val unlockedStickersCount = remember(childStories, state.activeChildAchievements) {
        ReadingAchievementsEngine.unlockedIds(childStories, state.activeChildAchievements).size
    }
    val currentRank = remember(unlockedStickersCount) {
        ReadingAchievementsEngine.currentRank(unlockedStickersCount)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Olá, ${activeChild?.name ?: "Pequeno Leitor"}!",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${activeChild?.ageGroupEnum?.labelPt ?: "6–8 anos"} • Plano ${account?.tierEnum?.displayName ?: "Gratuito"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AssistChip(
                    onClick = onOpenChildSelector,
                    label = { Text("Perfis") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.ChildCare,
                            contentDescription = "Trocar perfil infantil",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("switch_child_chip")
                )
            }
        }

        // Hero Create Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Estúdio Mágico de Histórias",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        }
                        Text(
                            text = "Qual aventura vamos imaginar hoje?",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = "Texto adaptado à idade, ilustrações exclusivas e narração em português.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onCreateStoryClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("home_create_story_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Criar Nova História", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Sticker Album / Reading Achievements Shortcut Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenStickers)
                    .testTag("home_stickers_button"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.EmojiEvents,
                            contentDescription = "Álbum de Figurinhas",
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Álbum de Figurinhas",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "${currentRank.titlePt} • $unlockedStickersCount/${StickerId.entries.size} conquistadas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                    ) {
                        Text(
                            text = "Ver",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Character Vault Shortcut Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenCharacterVault)
                    .testTag("home_character_vault_button"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Face,
                            contentDescription = "Baú de Personagens",
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Baú de Personagens",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = if (savedCharactersCount == 0) {
                                "Crie heróis fixos para suas séries"
                            } else {
                                "$savedCharactersCount herói(s) prontos para novas aventuras"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                    ) {
                        Text(
                            text = "Abrir",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Weekly Usage & Limit Warnings
        if (account != null && quota != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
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
                                text = "Uso Semanal do Plano",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onOpenPlans,
                                modifier = Modifier.testTag("home_plans_button")
                            ) {
                                Text("Planos & Créditos", maxLines = 1, softWrap = false)
                            }
                        }
                        UsageProgressRow(
                            label = "Histórias",
                            used = account.weeklyStoriesUsed.toInt(),
                            limit = quota.weeklyStoryLimit
                        )
                        UsageProgressRow(
                            label = "Ilustrações (+${account.extraImageCredits} extras)",
                            used = account.weeklyImagesUsed.toInt(),
                            limit = quota.weeklyImageLimit
                        )
                        UsageProgressRow(
                            label = "Narrações em voz",
                            used = account.weeklyNarrationsUsed.toInt(),
                            limit = quota.weeklyNarrationLimit
                        )
                        if (warnings.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = warnings.first(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        if (account.weeklyImagesUsed >= quota.weeklyImageLimit && account.extraImageCredits == 0L) {
                            OutlinedButton(
                                onClick = onUnlockImagesWithAds,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("home_unlock_images_ads_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Liberar Ilustrações Extras com Anúncios")
                            }
                        }
                    }
                }
            }
        }

        // Recent Personal Stories
        item {
            Text(
                text = "Continuar Lendo",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        if (childStories.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_library),
                            contentDescription = "Estante vazia",
                            modifier = Modifier
                                .size(86.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sua estante está pronta!", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Toque em Criar Nova História para gerar seu primeiro livro ilustrado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(childStories.take(8), key = { it.id }) { story ->
                        StoryMiniCard(story = story, onClick = { onOpenStory(story.id) })
                    }
                }
            }
        }

        // Community Highlights
        if (state.account?.allowChildPublicBrowsing != false && state.publicStories.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Destaques da Comunidade",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Icon(
                        Icons.Default.Explore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.publicStories.take(6), key = { it.id }) { pub ->
                        PublicMiniCard(story = pub, onClick = { onOpenCommunityStory(pub.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageProgressRow(label: String, used: Int, limit: Int) {
    val progress = if (limit > 0) (used.toFloat() / limit.toFloat()).coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Text("$used / $limit", style = MaterialTheme.typography.labelMedium)
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
        )
    }
}

@Composable
private fun StoryMiniCard(story: Story, onClick: () -> Unit) {
    val coverPath = story.effectiveCoverPath
    Card(
        modifier = Modifier
            .width(210.dp)
            .clickable(onClick = onClick)
            .testTag("home_story_card_${story.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column {
            if (coverPath != null && File(coverPath).exists()) {
                AsyncImage(
                    model = File(coverPath),
                    contentDescription = "Capa de ${story.title}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${story.genre} • ${story.ageGroupEnum.labelPt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PublicMiniCard(story: PublicStory, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(220.dp)
            .clickable(onClick = onClick)
            .testTag("home_public_card_${story.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = story.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                text = story.summary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(14.dp))
                Text("${story.likesCount}", style = MaterialTheme.typography.labelMedium)
                Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                Text(
                    String.format(Locale.forLanguageTag("pt-BR"), "%.1f", story.averageRating),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
fun ChildProfilesScreen(
    children: List<ChildProfile>,
    activeChildId: String?,
    onSelectChild: (String) -> Unit,
    onAddChild: (name: String, ageGroup: AgeGroup, avatarColor: String, favoriteGenre: String) -> Unit,
    onUpdateChild: (ChildProfile) -> Unit = {},
    onDeleteChild: (String) -> Unit = {},
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingChild by remember { mutableStateOf<ChildProfile?>(null) }
    var deletingChild by remember { mutableStateOf<ChildProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Perfis Infantis", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Cada criança tem sua faixa etária e biblioteca dedicada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Voltar", maxLines = 1, softWrap = false)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(children, key = { it.id }) { child ->
                val isSelected = child.id == activeChildId || (activeChildId.isNullOrBlank() && children.firstOrNull()?.id == child.id)
                val badgeColor = when (child.avatarColor) {
                    "amber" -> LanternAmber
                    "mint" -> ForestMint
                    else -> TwilightIndigo
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isSelected) 2.dp else 0.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable { onSelectChild(child.id) }
                        .testTag("child_profile_card_${child.id}"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(badgeColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = child.name.take(1).uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(child.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${child.ageGroupEnum.labelPt} • ${child.favoriteGenre}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Perfil ativo",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        androidx.compose.material3.IconButton(
                            onClick = { editingChild = child },
                            modifier = Modifier.testTag("edit_child_${child.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar perfil ${child.name}")
                        }
                        if (children.size > 1) {
                            androidx.compose.material3.IconButton(
                                onClick = { deletingChild = child },
                                modifier = Modifier.testTag("delete_child_${child.id}")
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Remover perfil ${child.name}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("add_child_profile_button"),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Adicionar Perfil Infantil")
        }
    }

    if (showAddDialog) {
        ChildProfileEditorDialog(
            title = "Novo Perfil Infantil",
            initialName = "",
            initialAge = AgeGroup.AGE_6_8,
            initialColor = "indigo",
            initialGenre = StoryGenre.FANTASIA,
            onDismiss = { showAddDialog = false },
            onSave = { name, age, color, genre ->
                onAddChild(name, age, color, genre.labelPt)
                showAddDialog = false
            }
        )
    }

    val toEdit = editingChild
    if (toEdit != null) {
        ChildProfileEditorDialog(
            title = "Editar Perfil Infantil",
            initialName = toEdit.name,
            initialAge = toEdit.ageGroupEnum,
            initialColor = toEdit.avatarColor,
            initialGenre = StoryGenre.entries.firstOrNull { it.labelPt == toEdit.favoriteGenre } ?: StoryGenre.FANTASIA,
            onDismiss = { editingChild = null },
            onSave = { name, age, color, genre ->
                onUpdateChild(
                    toEdit.copy(
                        name = name,
                        ageGroup = age.name,
                        avatarColor = color,
                        favoriteGenre = genre.labelPt
                    )
                )
                editingChild = null
            }
        )
    }

    val toDelete = deletingChild
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingChild = null },
            title = { Text("Remover perfil de ${toDelete.name}?") },
            text = { Text("O perfil será removido da conta do responsável.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteChild(toDelete.id)
                        deletingChild = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Remover")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingChild = null }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChildProfileEditorDialog(
    title: String,
    initialName: String,
    initialAge: AgeGroup,
    initialColor: String,
    initialGenre: StoryGenre,
    onDismiss: () -> Unit,
    onSave: (String, AgeGroup, String, StoryGenre) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var ageGroup by remember { mutableStateOf(initialAge) }
    var genre by remember { mutableStateOf(initialGenre) }
    var colorKey by remember { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome ou apelido") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Faixa etária", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AgeGroup.entries.forEach { age ->
                        FilterChip(
                            selected = ageGroup == age,
                            onClick = { ageGroup = age },
                            label = { Text(age.labelPt) }
                        )
                    }
                }
                Text("Cor do avatar", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("indigo" to "Índigo", "amber" to "Âmbar", "mint" to "Menta").forEach { (key, label) ->
                        FilterChip(
                            selected = colorKey == key,
                            onClick = { colorKey = key },
                            label = { Text(label) }
                        )
                    }
                }
                Text("Gênero favorito", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StoryGenre.entries) { g ->
                        FilterChip(
                            selected = genre == g,
                            onClick = { genre = g },
                            label = { Text(g.labelPt) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(name.trim(), ageGroup, colorKey, genre)
                    }
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
