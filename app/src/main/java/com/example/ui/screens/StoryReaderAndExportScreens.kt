package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.media.AndroidStoryNarrator
import com.example.domain.model.AgeGroup
import com.example.domain.model.ExportPageFormat
import com.example.domain.model.InteractiveSoundType
import com.example.domain.model.NarrationVoicePreset
import com.example.domain.model.ParentVoiceRecording
import com.example.domain.model.PlanTier
import com.example.domain.model.Story
import com.example.domain.model.StoryAnimationRecord
import com.example.domain.model.StoryBranchChoice
import com.example.domain.model.StorySoundCue
import com.example.domain.model.WeeklyAnimationUsage
import com.example.domain.service.NarrationPlaybackState
import com.example.domain.service.ParentVoicePlaybackState
import com.example.ui.viewmodel.StoryAnimationUiState
import com.example.ui.viewmodel.InteractiveSoundsUiState
import com.example.ui.viewmodel.MagicDictionaryUiState
import com.example.ui.viewmodel.StoryBranchUiState
import com.example.ui.viewmodel.StoryDraftUiState
import com.example.ui.viewmodel.StoryQuizUiState
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoryReaderScreen(
    story: Story?,
    draft: StoryDraftUiState,
    narrationState: NarrationPlaybackState,
    fontScale: Float,
    onBack: () -> Unit,
    onToggleFavorite: (Story) -> Unit,
    onUpdateStory: (Story, String, List<String>) -> Unit,
    onRegenerateStory: (Story, String) -> Unit = { _, _ -> },
    onRegenerateChapter: (Story, Int, String) -> Unit = { _, _, _ -> },
    onGenerateCover: (Story, Boolean, String) -> Unit = { _, _, _ -> },
    onGenerateIllustration: (Story, Int, Boolean, String) -> Unit,
    onConfirmSingleRewardedAd: ((Story) -> Unit)? = null,
    onDismissAdDialog: () -> Unit,
    onStartNarration: (Story, Int) -> Unit,
    onPauseNarration: () -> Unit,
    onResumeNarration: () -> Unit,
    onStopNarration: () -> Unit,
    onSelectVoice: (NarrationVoicePreset) -> Unit,
    onChangeSpeed: (Float) -> Unit,
    onPublishToCommunity: (Story) -> Unit,
    onExportPdf: (Story, ExportPageFormat, Boolean, Boolean) -> Unit,
    onExportPng: (Story, Int) -> Unit,
    onExportCoverPng: (Story) -> Unit = {},
    quizState: StoryQuizUiState = StoryQuizUiState(),
    dictionaryState: MagicDictionaryUiState = MagicDictionaryUiState(),
    onSetSleepTimer: (Int?) -> Unit = {},
    onCreateContinuation: (Story) -> Unit = {},
    onStartBatchIllustrate: (Story, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onCancelBatchIllustrate: () -> Unit = {},
    onGenerateQuiz: (Story, Boolean) -> Unit = { _, _ -> },
    onAnswerQuiz: (Story, Int, Int) -> Unit = { _, _, _ -> },
    onLookupWord: (String, String, AgeGroup) -> Unit = { _, _, _ -> },
    onDismissDictionary: () -> Unit = {},
    onStoryReachedEnd: (Story) -> Unit = {},
    soundCues: List<StorySoundCue> = emptyList(),
    playingSoundCueId: String? = null,
    planTier: PlanTier = PlanTier.FREE,
    maxInteractiveSounds: Int = 2,
    soundsUiState: InteractiveSoundsUiState = InteractiveSoundsUiState(),
    onAddSoundCue: (Story, StorySoundCue) -> Unit = { _, _ -> },
    onSuggestSoundCues: (Story) -> Unit = {},
    onPlaySoundCue: (StorySoundCue) -> Unit = {},
    onPreviewSound: (InteractiveSoundType) -> Unit = {},
    onStopSoundCue: () -> Unit = {},
    onDeleteSoundCue: (Story, StorySoundCue) -> Unit = { _, _ -> },
    onConfirmSoundAd: () -> Unit = {},
    onDismissSoundAd: () -> Unit = {},
    parentRecordings: Map<String, ParentVoiceRecording> = emptyMap(),
    parentVoiceState: ParentVoicePlaybackState = ParentVoicePlaybackState(),
    maxParentRecordings: Int = 0,
    onStartParentRecording: (Story, Int) -> Unit = { _, _ -> },
    onStopParentRecording: (Story, Int, String) -> Unit = { _, _, _ -> },
    onCancelParentRecording: () -> Unit = {},
    onPlayParentRecording: (ParentVoiceRecording) -> Unit = {},
    onStopParentPlayback: () -> Unit = {},
    onDeleteParentRecording: (ParentVoiceRecording) -> Unit = {},
    branchState: StoryBranchUiState = StoryBranchUiState(),
    maxBranchesPerStory: Int = 0,
    onRequestBranchChoices: (Story, Int) -> Unit = { _, _ -> },
    onSelectStoryBranch: (Story, StoryBranchChoice, (Int) -> Unit) -> Unit = { _, _, _ -> },
    savedAnimations: Map<String, StoryAnimationRecord> = emptyMap(),
    animationUsage: WeeklyAnimationUsage = WeeklyAnimationUsage(),
    animationUiState: StoryAnimationUiState = StoryAnimationUiState(),
    chapterAnimationLimit: Int = 2,
    fullStoryAnimationLimit: Int = 0,
    onAnimateChapter: (Story, Int, Boolean) -> Unit = { _, _, _ -> },
    onAnimateFullStory: (Story, Boolean) -> Unit = { _, _ -> },
    onPlayAnimation: (StoryAnimationRecord) -> Unit = {},
    onConfirmAnimationAd: () -> Unit = {},
    onDismissAnimationAd: () -> Unit = {},
    onDismissAnimationPlayer: () -> Unit = {},
    onPlayAnimationSound: (InteractiveSoundType) -> Unit = {},
    onOpenPlans: () -> Unit = {}
) {
    if (story == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Nenhuma história selecionada.", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(onClick = onBack) { Text("Voltar") }
            }
        }
        return
    }

    var currentChapter by remember(story.id) { mutableIntStateOf(0) }
    val safeChapter = currentChapter.coerceIn(0, (story.chapters.size - 1).coerceAtLeast(0))
    var showEditDialog by remember { mutableStateOf(false) }
    var showRegenerateDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showVoicePanel by remember { mutableStateOf(false) }
    var showCoverCustomizeDialog by remember { mutableStateOf(false) }
    var showIllustrationCustomizeDialog by remember { mutableStateOf(false) }
    var showBatchIllustrateDialog by remember { mutableStateOf(false) }
    var showAddSoundDialog by remember { mutableStateOf(false) }
    var dictionaryMode by remember { mutableStateOf(false) }

    LaunchedEffect(story.id, safeChapter, story.chapters.size) {
        if (story.chapters.isNotEmpty() && safeChapter == story.chapters.lastIndex) {
            onStoryReachedEnd(story)
        }
    }

    val chapterText = story.chapters.getOrNull(safeChapter).orEmpty()
    val illustrationPath = story.imagePaths.getOrNull(safeChapter).orEmpty()
    val coverPath = story.coverImagePath
    val isGeneratingThisImage = draft.generatingImageChapter == safeChapter
    val isGeneratingCover = draft.isGeneratingCover
    val isRegenerating = draft.isRegeneratingStory || draft.regeneratingChapter == safeChapter
    val anyImageBusy = draft.generatingImageChapter != null || draft.isGeneratingCover ||
        draft.isShowingAd || draft.isBatchIllustrating

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("reader_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onToggleFavorite(story) },
                        modifier = Modifier.testTag("reader_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (story.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favoritar história",
                            tint = if (story.favorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("reader_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar história")
                    }
                    IconButton(
                        onClick = { showRegenerateDialog = true },
                        enabled = !isRegenerating,
                        modifier = Modifier.testTag("reader_regenerate_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Regenerar texto com IA")
                    }
                    IconButton(
                        onClick = { onPublishToCommunity(story) },
                        modifier = Modifier.testTag("reader_publish_button")
                    ) {
                        Icon(
                            Icons.Default.Public,
                            contentDescription = if (story.published) "Atualizar na comunidade" else "Publicar na comunidade",
                            tint = if (story.published) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.testTag("reader_export_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Exportar livro")
                    }
                }
            }
        }

        // Title & Metadata
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${story.genre} • ${story.ageGroupEnum.labelPt} • ${story.visualStyle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (story.moralTheme.isNotBlank()) {
                        AssistChip(
                            onClick = {},
                            label = { Text("Tema: ${story.moralTheme}") }
                        )
                    }
                    if (story.published) {
                        AssistChip(
                            onClick = { onPublishToCommunity(story) },
                            label = { Text("Publicado na comunidade") }
                        )
                    }
                }
                if (story.chapters.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(story.chapters.size) { idx ->
                            FilterChip(
                                selected = idx == safeChapter,
                                onClick = { currentChapter = idx },
                                label = { Text("Cap. ${idx + 1}") }
                            )
                        }
                    }
                }
                if (isRegenerating) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                if (draft.isRegeneratingStory) "Reescrevendo história com IA..."
                                else "Reescrevendo capítulo ${safeChapter + 1}...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Custom Book Cover Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isGeneratingCover) {
                            Box(
                                modifier = Modifier
                                    .width(92.dp)
                                    .height(122.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        } else if (coverPath.isNotBlank() && File(coverPath).exists()) {
                            AsyncImage(
                                model = File(coverPath),
                                contentDescription = "Capa personalizada de ${story.title}",
                                modifier = Modifier
                                    .width(92.dp)
                                    .height(122.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(92.dp)
                                    .height(122.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Capa Personalizada do Livro",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = when {
                                    isGeneratingCover -> "Desenhando capa vetorial gratuita com Gemini..."
                                    coverPath.isNotBlank() && File(coverPath).exists() ->
                                        "Capa exclusiva no estilo ${story.visualStyle}, pronta para biblioteca e PDF."
                                    else -> "Gere gratuitamente uma capa vertical exclusiva no estilo ${story.visualStyle}."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onGenerateCover(story, false, "") },
                            enabled = !anyImageBusy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("generate_cover_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                if (coverPath.isBlank()) Icons.Default.AutoAwesome else Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (coverPath.isBlank()) "Gerar Capa" else "Nova Capa")
                        }

                        OutlinedButton(
                            onClick = { showCoverCustomizeDialog = true },
                            enabled = !anyImageBusy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("customize_cover_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Personalizar")
                        }

                        if (coverPath.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onExportCoverPng(story) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("export_cover_png_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Salvar Capa PNG")
                            }
                        }

                        OutlinedButton(
                            onClick = { showBatchIllustrateDialog = true },
                            enabled = !anyImageBusy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("batch_illustrate_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ilustrar Livro Inteiro")
                        }
                    }
                }
            }
        }

        if (draft.isBatchIllustrating) {
            item {
                BatchIllustrateProgressCard(
                    current = draft.batchIllustrateCurrent,
                    total = draft.batchIllustrateTotal,
                    label = draft.batchIllustrateLabel,
                    failedCount = draft.batchIllustrateFailedCount,
                    onCancel = onCancelBatchIllustrate
                )
            }
        }

        // Chapter Illustration Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isGeneratingThisImage) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    "Desenhando ilustração vetorial gratuita...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else if (illustrationPath.isNotBlank() && File(illustrationPath).exists()) {
                        AsyncImage(
                            model = File(illustrationPath),
                            contentDescription = "Ilustração do capítulo ${safeChapter + 1}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(230.dp)
                                .clip(RoundedCornerShape(18.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Default.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Capítulo ${safeChapter + 1} sem ilustração",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onGenerateIllustration(story, safeChapter, false, "") },
                            enabled = !anyImageBusy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("generate_illustration_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                if (illustrationPath.isBlank()) Icons.Default.AutoAwesome else Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (illustrationPath.isBlank()) "Ilustrar Capítulo" else "Regenerar Arte")
                        }

                        OutlinedButton(
                            onClick = { showIllustrationCustomizeDialog = true },
                            enabled = !anyImageBusy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("customize_illustration_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Personalizar")
                        }

                        if (illustrationPath.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onExportPng(story, safeChapter) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Salvar PNG")
                            }
                        }
                    }
                }
            }
        }

        // Voice Narration Bar
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    "Narração por Voz",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    narrationState.activeVoice.labelPt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    when {
                                        narrationState.isPlaying -> onPauseNarration()
                                        narrationState.isPaused -> onResumeNarration()
                                        else -> onStartNarration(story, safeChapter)
                                    }
                                },
                                modifier = Modifier.testTag("narration_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (narrationState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (narrationState.isPlaying) "Pausar narração" else "Ouvir história",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (narrationState.isPlaying || narrationState.isPaused) {
                                IconButton(
                                    onClick = onStopNarration,
                                    modifier = Modifier.testTag("narration_stop_button")
                                ) {
                                    Icon(
                                        Icons.Default.Stop,
                                        contentDescription = "Parar narração",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            TextButton(onClick = { showVoicePanel = !showVoicePanel }) {
                                Text(if (showVoicePanel) "Ocultar" else "Vozes")
                            }
                        }
                    }

                    if (showVoicePanel) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NarrationVoicePreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = narrationState.activeVoice == preset,
                                    onClick = { onSelectVoice(preset) },
                                    label = { Text(preset.labelPt) }
                                )
                            }
                        }
                        Text(
                            "Velocidade: ${String.format(Locale.forLanguageTag("pt-BR"), "%.2fx", narrationState.speed)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Slider(
                            value = narrationState.speed,
                            onValueChange = onChangeSpeed,
                            valueRange = 0.70f..1.40f
                        )
                    }

                    // Sleep Timer Row (always accessible in narration card)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Bedtime,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (narrationState.sleepTimerMinutes != null) {
                                val timeLabel = AndroidStoryNarrator.formatRemainingTime(narrationState.sleepTimerRemainingSeconds)
                                if (narrationState.sleepFadeOutActive) "Dormir em $timeLabel (suavizando...)"
                                else "Dormir em $timeLabel"
                            } else {
                                "Temporizador de dormir:"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = narrationState.sleepTimerMinutes == null,
                            onClick = { onSetSleepTimer(null) },
                            label = { Text("Desligado") },
                            modifier = Modifier.testTag("sleep_timer_off")
                        )
                        listOf(5, 10, 15).forEach { mins ->
                            FilterChip(
                                selected = narrationState.sleepTimerMinutes == mins,
                                onClick = { onSetSleepTimer(mins) },
                                label = { Text("$mins min") },
                                modifier = Modifier.testTag("sleep_timer_$mins")
                            )
                        }
                    }

                    if (!narrationState.statusMessage.isNullOrBlank()) {
                        Text(
                            text = narrationState.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (narrationState.statusMessage.contains("Bons sonhos", ignoreCase = true)) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }
            }
        }

        // Parent Voice (Affective Recording) Card
        item {
            val recordingKey = "${story.id}_ch$safeChapter"
            ParentVoiceCard(
                story = story,
                chapterIndex = safeChapter,
                planTier = planTier,
                maxRecordings = maxParentRecordings,
                totalRecordingsSaved = parentRecordings.size,
                recording = parentRecordings[recordingKey],
                voiceState = parentVoiceState,
                onStartRecording = { onStartParentRecording(story, safeChapter) },
                onStopAndSave = { label -> onStopParentRecording(story, safeChapter, label) },
                onCancelRecording = onCancelParentRecording,
                onPlay = onPlayParentRecording,
                onStopPlayback = onStopParentPlayback,
                onDelete = onDeleteParentRecording,
                onOpenPlans = onOpenPlans
            )
        }

        // AI-Directed Mini Animation Card (per-chapter & paid full-story mini movie)
        item {
            StoryAnimationCard(
                story = story,
                chapterIndex = safeChapter,
                planTier = planTier,
                chapterAnimation = savedAnimations["${story.id}_ch$safeChapter"],
                fullStoryAnimation = savedAnimations["${story.id}_full"],
                weeklyUsage = animationUsage,
                chapterLimit = chapterAnimationLimit,
                fullStoryLimit = fullStoryAnimationLimit,
                isGeneratingChapter = animationUiState.isGeneratingChapter == safeChapter,
                isGeneratingFullStory = animationUiState.isGeneratingFullStory,
                onAnimateChapter = { regenerate -> onAnimateChapter(story, safeChapter, regenerate) },
                onAnimateFullStory = { regenerate -> onAnimateFullStory(story, regenerate) },
                onPlayAnimation = onPlayAnimation,
                onOpenPlans = onOpenPlans
            )
        }

        // Chapter Text with Live Sentence Highlighting & Magic Dictionary
        item {
            val sentences = remember(chapterText) { AndroidStoryNarrator.splitSentences(chapterText) }
            val isNarratingThisChapter =
                (narrationState.isPlaying || narrationState.isPaused) &&
                    narrationState.currentChapterIndex == safeChapter

            val highlightBg = MaterialTheme.colorScheme.secondaryContainer
            val highlightFg = MaterialTheme.colorScheme.onSecondaryContainer
            val linkColor = MaterialTheme.colorScheme.primary

            val styledChapter = remember(
                sentences,
                isNarratingThisChapter,
                narrationState.currentSentenceIndex,
                dictionaryMode,
                highlightBg,
                highlightFg,
                linkColor,
                story.ageGroup
            ) {
                buildInteractiveChapterAnnotatedString(
                    sentences = sentences,
                    highlightSentenceIndex = if (isNarratingThisChapter) narrationState.currentSentenceIndex else -1,
                    highlightBg = highlightBg,
                    highlightFg = highlightFg,
                    dictionaryMode = dictionaryMode,
                    linkColor = linkColor,
                    onWordTap = { word, sentence ->
                        onLookupWord(word, sentence, story.ageGroupEnum)
                    }
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Capítulo ${safeChapter + 1} de ${story.chapters.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        FilterChip(
                            selected = dictionaryMode,
                            onClick = { dictionaryMode = !dictionaryMode },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.School,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Dicionário") },
                            modifier = Modifier.testTag("toggle_magic_dictionary_button")
                        )
                    }
                    if (dictionaryMode) {
                        Text(
                            text = "Toque em qualquer palavra sublinhada para descobrir seu significado!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = styledChapter,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = (17f * fontScale).sp,
                            lineHeight = (28f * fontScale).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val chapterCues = remember(soundCues, safeChapter) {
                        soundCues.filter { it.chapterIndex == safeChapter }
                    }
                    ChapterInlineSoundStrip(
                        chapterCues = chapterCues,
                        playingCueId = playingSoundCueId,
                        onPlayCue = onPlaySoundCue,
                        onStopCue = onStopSoundCue
                    )
                }
            }
        }

        // Chapter Pager
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (safeChapter > 0) currentChapter = safeChapter - 1 },
                    enabled = safeChapter > 0,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Anterior")
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    "${safeChapter + 1} / ${story.chapters.size}",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = { if (safeChapter < story.chapters.lastIndex) currentChapter = safeChapter + 1 },
                    enabled = safeChapter < story.chapters.lastIndex,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Próximo")
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
        }

        // Choose-Your-Path Interactive Branching Card (shown on latest chapter)
        if (story.chapters.isNotEmpty() && safeChapter == story.chapters.lastIndex) {
            item {
                StoryBranchCard(
                    story = story,
                    currentChapterIndex = safeChapter,
                    planTier = planTier,
                    maxBranchesPerStory = maxBranchesPerStory,
                    branchState = branchState,
                    onRequestChoices = { onRequestBranchChoices(story, safeChapter) },
                    onSelectChoice = { choice ->
                        onSelectStoryBranch(story, choice) { newChapterIdx ->
                            currentChapter = newChapterIdx
                        }
                    },
                    onOpenPlans = onOpenPlans
                )
            }
        }

        // Interactive Story Sounds Card
        item {
            InteractiveSoundsCard(
                story = story,
                currentChapterIndex = safeChapter,
                cues = soundCues,
                playingCueId = playingSoundCueId,
                planTier = planTier,
                maxSoundsAllowed = maxInteractiveSounds,
                soundsUiState = soundsUiState,
                onOpenAddDialog = { showAddSoundDialog = true },
                onSuggestWithAi = { onSuggestSoundCues(story) },
                onPlayCue = onPlaySoundCue,
                onStopCue = onStopSoundCue,
                onDeleteCue = { cue -> onDeleteSoundCue(story, cue) }
            )
        }

        // Quiz & Family Conversation Card
        item {
            StoryQuizAndConversationCard(
                story = story,
                quizState = quizState,
                onGenerateQuiz = { force -> onGenerateQuiz(story, force) },
                onSelectAnswer = { qIdx, optIdx -> onAnswerQuiz(story, qIdx, optIdx) }
            )
        }

        // Create Continuation (Sequel) Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Gostou dessa aventura?",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Crie o Episódio 2 reutilizando os mesmos personagens, estilo visual e moral!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                    Button(
                        onClick = { onCreateContinuation(story) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("create_continuation_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Criar Continuação")
                    }
                }
            }
        }
    }

    // Mini Animation Rewarded Ad Dialog (Free plan or paid over-limit extra)
    val pendingAnimationAd = animationUiState.pendingAdAction
    if (pendingAnimationAd != null && pendingAnimationAd.story.id == story.id) {
        StoryAnimationAdDialog(
            pending = pendingAnimationAd,
            isShowingAd = animationUiState.isShowingAd,
            onWatchAd = onConfirmAnimationAd,
            onOpenPlans = {
                onDismissAnimationAd()
                onOpenPlans()
            },
            onDismiss = onDismissAnimationAd
        )
    }

    // Fullscreen Animated Storybook Player
    val activeAnimationRecord = animationUiState.activeRecord
    if (activeAnimationRecord != null && activeAnimationRecord.storyId == story.id) {
        StoryAnimationPlayerDialog(
            story = story,
            record = activeAnimationRecord,
            onPlaySceneSound = onPlayAnimationSound,
            onStopSound = onStopSoundCue,
            onDismiss = onDismissAnimationPlayer
        )
    }

    // Family-Safe Rewarded Ad Confirmation Dialog (within Free plan weekly quota)
    if ((draft.pendingAdRewardChapter != null || draft.pendingAdRewardCover) && draft.pendingAdStoryId == story.id) {
        val isCoverReward = draft.pendingAdRewardCover
        val targetChapter = draft.pendingAdRewardChapter ?: 0
        val directive = draft.pendingAdCustomDirective
        AlertDialog(
            onDismissRequest = { if (!draft.isShowingAd) onDismissAdDialog() },
            title = {
                Text(if (isCoverReward) "Desbloquear Capa Personalizada" else "Desbloquear Ilustração (Plano Gratuito)")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isCoverReward) {
                            "No plano Gratuito, cada capa personalizada é liberada após assistir a 1 anúncio familiar compatível com a política infantil. " +
                                "Deseja assistir ao anúncio para criar a capa de '${story.title}'?"
                        } else {
                            "No plano Gratuito, cada ilustração é liberada após assistir a 1 anúncio familiar compatível com a política infantil (sem anúncios invasivos durante a leitura). " +
                                "Deseja assistir ao anúncio para ilustrar o Capítulo ${targetChapter + 1}?"
                        }
                    )
                    if (draft.isShowingAd) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Carregando anúncio premiado...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onConfirmSingleRewardedAd != null) {
                            onConfirmSingleRewardedAd(story)
                        } else if (isCoverReward) {
                            onGenerateCover(story, true, directive)
                        } else {
                            onGenerateIllustration(story, targetChapter, true, directive)
                        }
                    },
                    enabled = !draft.isShowingAd,
                    modifier = Modifier.testTag("confirm_ad_reward_button")
                ) {
                    Text(if (draft.isShowingAd) "Aguarde..." else "Assistir e Gerar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissAdDialog,
                    enabled = !draft.isShowingAd
                ) {
                    Text("Agora não")
                }
            }
        )
    }

    if (showAddSoundDialog) {
        AddSoundCueDialog(
            story = story,
            initialChapterIndex = safeChapter,
            planTier = planTier,
            playingCueId = playingSoundCueId,
            onPreviewSound = onPreviewSound,
            onStopSound = onStopSoundCue,
            onConfirm = { cue ->
                showAddSoundDialog = false
                onAddSoundCue(story, cue)
            },
            onDismiss = { showAddSoundDialog = false }
        )
    }

    val pendingSoundAd = soundsUiState.pendingAdAction
    if (pendingSoundAd != null) {
        SoundRewardedAdDialog(
            pendingAction = pendingSoundAd,
            isShowingAd = soundsUiState.isShowingAd,
            onConfirmWatchAd = onConfirmSoundAd,
            onDismiss = onDismissSoundAd
        )
    }

    if (showCoverCustomizeDialog) {
        ArtCustomizationDialog(
            title = "Personalizar Capa com IA",
            subtitle = if (coverPath.isBlank()) {
                "Descreva cores, cenário ou detalhes do personagem para compor a capa."
            } else {
                "A IA usará sua capa atual como referência e aplicará os ajustes desejados."
            },
            placeholder = "Ex: Céu noturno estrelado, lua sorridente e destaque no protagonista",
            onDismiss = { showCoverCustomizeDialog = false },
            onConfirm = { directive ->
                showCoverCustomizeDialog = false
                onGenerateCover(story, false, directive)
            }
        )
    }

    if (showIllustrationCustomizeDialog) {
        ArtCustomizationDialog(
            title = "Personalizar Ilustração do Capítulo ${safeChapter + 1}",
            subtitle = if (illustrationPath.isBlank()) {
                "Informe detalhes extras para a cena deste capítulo."
            } else {
                "A IA ajustará a ilustração atual seguindo suas instruções."
            },
            placeholder = "Ex: Mais luz dourada, adicionar borboletas coloridas na cena",
            onDismiss = { showIllustrationCustomizeDialog = false },
            onConfirm = { directive ->
                showIllustrationCustomizeDialog = false
                onGenerateIllustration(story, safeChapter, false, directive)
            }
        )
    }

    // Edit Story Dialog
    if (showEditDialog) {
        var editedTitle by remember(story.id) { mutableStateOf(story.title) }
        var editedChapter by remember(story.id, safeChapter) { mutableStateOf(chapterText) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Editar Capítulo ${safeChapter + 1}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        label = { Text("Título do livro") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editedChapter,
                        onValueChange = { editedChapter = it },
                        label = { Text("Texto do capítulo") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updatedList = story.chapters.toMutableList()
                    if (safeChapter in updatedList.indices) {
                        updatedList[safeChapter] = editedChapter.trim()
                    }
                    onUpdateStory(story, editedTitle.trim(), updatedList)
                    showEditDialog = false
                }) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancelar") }
            }
        )
    }

    // Regenerate Story / Chapter Dialog
    if (showRegenerateDialog) {
        var adjustment by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRegenerateDialog = false },
            title = { Text("Regenerar com Inteligência Artificial") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Escolha reescrever apenas o Capítulo ${safeChapter + 1} ou criar uma nova versão completa da história.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = adjustment,
                        onValueChange = { adjustment = it },
                        label = { Text("Ajuste opcional (ex: mais engraçado, final calmo)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onRegenerateChapter(story, safeChapter, adjustment)
                            showRegenerateDialog = false
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("regenerate_chapter_confirm")
                    ) {
                        Text("Só Capítulo ${safeChapter + 1}")
                    }
                    Button(
                        onClick = {
                            onRegenerateStory(story, adjustment)
                            showRegenerateDialog = false
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("regenerate_full_confirm")
                    ) {
                        Text("História Inteira")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateDialog = false }) { Text("Cancelar") }
            }
        )
    }

    // Export Dialog
    if (showExportDialog) {
        ExportDialog(
            story = story,
            currentChapter = safeChapter,
            onDismiss = { showExportDialog = false },
            onExportPdf = { fmt, printOpt, share ->
                onExportPdf(story, fmt, printOpt, share)
                showExportDialog = false
            },
            onExportPng = {
                onExportPng(story, safeChapter)
                showExportDialog = false
            }
        )
    }

    // Batch Illustrate Dialog
    if (showBatchIllustrateDialog) {
        BatchIllustrateDialog(
            story = story,
            onDismiss = { showBatchIllustrateDialog = false },
            onConfirm = { includeCover, regenerateExisting ->
                showBatchIllustrateDialog = false
                onStartBatchIllustrate(story, includeCover, regenerateExisting)
            }
        )
    }

    // Magic Dictionary Dialog
    if (dictionaryState.isVisible) {
        MagicDictionaryDialog(
            state = dictionaryState,
            onSearchWord = { word -> onLookupWord(word, chapterText.take(220), story.ageGroupEnum) },
            onDismiss = onDismissDictionary
        )
    }
}

@Composable
private fun ArtCustomizationDialog(
    title: String,
    subtitle: String,
    placeholder: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var directive by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = directive,
                    onValueChange = { directive = it },
                    label = { Text("Instruções visuais") },
                    placeholder = { Text(placeholder) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("art_directive_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(directive.trim()) },
                modifier = Modifier.testTag("confirm_art_directive_button")
            ) {
                Text("Gerar Arte")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun ExportDialog(
    story: Story,
    currentChapter: Int,
    onDismiss: () -> Unit,
    onExportPdf: (ExportPageFormat, Boolean, Boolean) -> Unit,
    onExportPng: () -> Unit
) {
    var selectedFormat by remember { mutableStateOf(ExportPageFormat.KIDS_BOOK) }
    var printOptimized by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exportar Livro Digital") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Formato da página", style = MaterialTheme.typography.titleSmall)
                ExportPageFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = selectedFormat == fmt,
                        onClick = { selectedFormat = fmt },
                        label = { Text(fmt.labelPt) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = printOptimized,
                        onCheckedChange = { printOptimized = it }
                    )
                    Text("PDF otimizado para impressão (fundo branco)", style = MaterialTheme.typography.bodySmall)
                }
                if (story.imagePaths.getOrNull(currentChapter)?.isNotBlank() == true) {
                    OutlinedButton(
                        onClick = onExportPng,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Exportar Ilustração Atual (PNG)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onExportPdf(selectedFormat, printOptimized, true) },
                modifier = Modifier.testTag("confirm_export_pdf_button")
            ) {
                Text("Gerar e Compartilhar PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}
