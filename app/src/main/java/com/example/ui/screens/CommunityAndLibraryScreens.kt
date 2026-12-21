package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AgeGroup
import com.example.domain.model.PublicStory
import com.example.domain.model.Story
import com.example.domain.model.StoryGenre
import com.example.domain.model.StoryReaction
import java.io.File
import java.util.Locale

private enum class CommunitySort(val label: String) {
    POPULAR("Populares"),
    RECENT("Recentes"),
    TOP_RATED("Melhor Avaliadas")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityScreen(
    publicStories: List<PublicStory>,
    browsingAllowed: Boolean,
    activePublicStory: PublicStory?,
    activeReaction: StoryReaction?,
    isNarrating: Boolean = false,
    onSelectPublicStory: (String) -> Unit,
    onDismissDetail: () -> Unit,
    onToggleLike: (PublicStory, Boolean) -> Unit,
    onToggleFavorite: (PublicStory, Boolean) -> Unit,
    onRateStory: (PublicStory, Int) -> Unit,
    onReportStory: (PublicStory, String, String) -> Unit,
    onSharePublicStory: (PublicStory) -> Unit = {},
    onListenPublicStory: (PublicStory) -> Unit = {},
    onStopNarration: () -> Unit = {},
    onUsePromptAsInspiration: (PublicStory) -> Unit
) {
    if (!browsingAllowed) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(48.dp))
                Text("Comunidade bloqueada pelo Controle Parental", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Um responsável pode habilitar a visualização de histórias públicas no Painel Parental.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedSort by remember { mutableStateOf(CommunitySort.POPULAR) }
    var selectedAge by remember { mutableStateOf<AgeGroup?>(null) }
    var selectedGenre by remember { mutableStateOf<StoryGenre?>(null) }

    val filtered = remember(publicStories, searchQuery, selectedSort, selectedAge, selectedGenre) {
        publicStories
            .filter { story ->
                (selectedAge == null || story.ageGroupEnum == selectedAge) &&
                    (selectedGenre == null || story.genre.equals(selectedGenre!!.labelPt, ignoreCase = true)) &&
                    (searchQuery.isBlank() ||
                        story.title.contains(searchQuery, ignoreCase = true) ||
                        story.genre.contains(searchQuery, ignoreCase = true) ||
                        story.authorLabel.contains(searchQuery, ignoreCase = true) ||
                        story.summary.contains(searchQuery, ignoreCase = true))
            }
            .let { list ->
                when (selectedSort) {
                    CommunitySort.POPULAR -> list.sortedByDescending { it.likesCount + it.favoritesCount }
                    CommunitySort.RECENT -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                    CommunitySort.TOP_RATED -> list.sortedByDescending { it.averageRating }
                }
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Biblioteca da Comunidade", style = MaterialTheme.typography.displaySmall)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Buscar por título, tema ou gênero...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("community_search_input")
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedAge == null,
                    onClick = { selectedAge = null },
                    label = { Text("Todas idades") }
                )
                AgeGroup.entries.forEach { age ->
                    FilterChip(
                        selected = selectedAge == age,
                        onClick = { selectedAge = age },
                        label = { Text(age.labelPt) }
                    )
                }
            }
            LazyRow(
                modifier = Modifier.testTag("community_genre_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedGenre == null,
                        onClick = { selectedGenre = null },
                        label = { Text("Todas categorias") }
                    )
                }
                items(StoryGenre.entries, key = { it.name }) { genre ->
                    FilterChip(
                        selected = selectedGenre == genre,
                        onClick = { selectedGenre = if (selectedGenre == genre) null else genre },
                        label = { Text(genre.labelPt) },
                        modifier = Modifier.testTag("community_genre_${genre.name}")
                    )
                }
            }
            TabRow(selectedTabIndex = selectedSort.ordinal) {
                CommunitySort.entries.forEach { sort ->
                    Tab(
                        selected = selectedSort == sort,
                        onClick = { selectedSort = sort },
                        text = {
                            Text(
                                text = sort.label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Nenhuma história pública encontrada para este filtro. Seja a primeira família a compartilhar!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { pub ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPublicStory(pub.id) }
                            .testTag("community_story_card_${pub.id}"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    pub.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                AssistChip(onClick = {}, label = { Text(pub.ageGroupEnum.labelPt) })
                            }
                            Text(
                                "Por ${pub.authorLabel} • ${pub.genre} • ${pub.visualStyle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                pub.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("${pub.likesCount}", style = MaterialTheme.typography.labelMedium)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        String.format(Locale.forLanguageTag("pt-BR"), "%.1f (%d)", pub.averageRating, pub.ratingCount),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (activePublicStory != null) {
        PublicStoryDetailDialog(
            story = activePublicStory,
            reaction = activeReaction,
            isNarrating = isNarrating,
            onDismiss = {
                if (isNarrating) onStopNarration()
                onDismissDetail()
            },
            onToggleLike = { onToggleLike(activePublicStory, activeReaction?.liked == true) },
            onToggleFavorite = { onToggleFavorite(activePublicStory, activeReaction?.favorited == true) },
            onRate = { stars -> onRateStory(activePublicStory, stars) },
            onReport = { reason, details -> onReportStory(activePublicStory, reason, details) },
            onShare = { onSharePublicStory(activePublicStory) },
            onListen = {
                if (isNarrating) onStopNarration() else onListenPublicStory(activePublicStory)
            },
            onUsePrompt = {
                onUsePromptAsInspiration(activePublicStory)
                onDismissDetail()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublicStoryDetailDialog(
    story: PublicStory,
    reaction: StoryReaction?,
    isNarrating: Boolean,
    onDismiss: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRate: (Int) -> Unit,
    onReport: (String, String) -> Unit,
    onShare: () -> Unit,
    onListen: () -> Unit,
    onUsePrompt: () -> Unit
) {
    var showReportForm by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    var reportDetails by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(story.title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Autor: ${story.authorLabel} • ${story.genre} • ${story.ageGroupEnum.labelPt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Prompt original usado:", style = MaterialTheme.typography.labelLarge)
                        Text(story.prompt, style = MaterialTheme.typography.bodySmall)
                    }
                }
                story.chapters.forEachIndexed { idx, chapter ->
                    Text("Capítulo ${idx + 1}", style = MaterialTheme.typography.titleSmall)
                    Text(chapter, style = MaterialTheme.typography.bodyMedium)
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = onToggleLike) {
                            Icon(
                                if (reaction?.liked == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Curtir",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                if (reaction?.favorited == true) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Favoritar"
                            )
                        }
                        IconButton(onClick = onListen) {
                            Icon(
                                if (isNarrating) Icons.Default.Stop else Icons.Default.RecordVoiceOver,
                                contentDescription = if (isNarrating) "Parar narração" else "Ouvir história",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onShare) {
                            Icon(Icons.Default.Share, contentDescription = "Compartilhar história")
                        }
                        IconButton(onClick = { showReportForm = !showReportForm }) {
                            Icon(Icons.Default.Flag, contentDescription = "Denunciar conteúdo")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        (1..5).forEach { star ->
                            IconButton(onClick = { onRate(star) }) {
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = "Avaliar $star estrelas",
                                    tint = if ((reaction?.rating ?: 0L) >= star) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }

                if (showReportForm) {
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it },
                        label = { Text("Motivo da denúncia") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reportDetails,
                        onValueChange = { reportDetails = it },
                        label = { Text("Detalhes (opcional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onReport(reportReason.ifBlank { "Conteúdo inadequado" }, reportDetails)
                            showReportForm = false
                        }
                    ) {
                        Text("Enviar Denúncia")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUsePrompt,
                modifier = Modifier.testTag("use_public_prompt_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Usar como Inspiração")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@Composable
fun LibraryScreen(
    stories: List<Story>,
    activeChildId: String?,
    onOpenStory: (String) -> Unit,
    onToggleFavorite: (Story) -> Unit,
    onDeleteStory: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var filterByActiveChild by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var storyToDelete by remember { mutableStateOf<Story?>(null) }

    val displayed = remember(stories, selectedTab, filterByActiveChild, activeChildId, searchQuery) {
        stories
            .filter { selectedTab == 0 || it.favorite }
            .filter { !filterByActiveChild || activeChildId.isNullOrBlank() || it.childId == activeChildId }
            .filter {
                searchQuery.isBlank() ||
                    it.title.contains(searchQuery, ignoreCase = true) ||
                    it.genre.contains(searchQuery, ignoreCase = true) ||
                    it.characterNames.contains(searchQuery, ignoreCase = true) ||
                    it.summary.contains(searchQuery, ignoreCase = true)
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Minha Biblioteca",
                    style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = filterByActiveChild,
                    onClick = { filterByActiveChild = !filterByActiveChild },
                    label = { Text("Perfil ativo", maxLines = 1, softWrap = false) }
                )
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Buscar nas minhas histórias...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = "Todas (${stories.size})",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "Favoritas (${stories.count { it.favorite }})",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        if (displayed.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_empty_library),
                        contentDescription = "Biblioteca vazia",
                        modifier = Modifier
                            .size(180.dp)
                            .clip(RoundedCornerShape(24.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Text(
                        if (selectedTab == 1) "Nenhuma história favoritada ainda." else "Nenhuma história encontrada na estante.",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(displayed, key = { it.id }) { story ->
                    val cover = story.effectiveCoverPath
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenStory(story.id) }
                            .testTag("library_story_card_${story.id}"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (cover != null && File(cover).exists()) {
                                AsyncImage(
                                    model = File(cover),
                                    contentDescription = story.title,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(story.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${story.genre} • ${story.chapters.size} cap. • ${story.ageGroupEnum.labelPt}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    story.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(story) }) {
                                Icon(
                                    if (story.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favoritar",
                                    tint = if (story.favorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { storyToDelete = story },
                                modifier = Modifier.testTag("library_delete_${story.id}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Excluir história")
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingDelete = storyToDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { storyToDelete = null },
            title = { Text("Excluir '${pendingDelete.title}'?") },
            text = { Text("Esta história será removida permanentemente da sua biblioteca pessoal.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStory(pendingDelete.id)
                        storyToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_story_button")
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { storyToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}
