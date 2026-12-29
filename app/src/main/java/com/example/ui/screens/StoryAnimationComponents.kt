package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Castle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlutterDash
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Looks
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.model.AnimationCameraMotion
import com.example.domain.model.AnimationMood
import com.example.domain.model.AnimationParticleType
import com.example.domain.model.AnimationPropType
import com.example.domain.model.AnimationSceneSpec
import com.example.domain.model.AnimationTransitionType
import com.example.domain.model.InteractiveSoundType
import com.example.domain.model.PendingAnimationAdAction
import com.example.domain.model.PlanTier
import com.example.domain.model.Story
import com.example.domain.model.StoryAnimationRecord
import com.example.domain.model.WeeklyAnimationUsage
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoryAnimationCard(
    story: Story,
    chapterIndex: Int,
    planTier: PlanTier,
    chapterAnimation: StoryAnimationRecord?,
    fullStoryAnimation: StoryAnimationRecord?,
    weeklyUsage: WeeklyAnimationUsage,
    chapterLimit: Int,
    fullStoryLimit: Int,
    isGeneratingChapter: Boolean,
    isGeneratingFullStory: Boolean,
    onAnimateChapter: (regenerate: Boolean) -> Unit,
    onAnimateFullStory: (regenerate: Boolean) -> Unit,
    onPlayAnimation: (StoryAnimationRecord) -> Unit,
    onOpenPlans: () -> Unit
) {
    val isFree = planTier == PlanTier.FREE
    val chapterOverLimit = weeklyUsage.chapterAnimationsUsed >= chapterLimit
    val fullOverLimit = fullStoryLimit > 0 && weeklyUsage.fullStoryAnimationsUsed >= fullStoryLimit
    val isBusy = isGeneratingChapter || isGeneratingFullStory

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("story_animation_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Mini Animação Mágica",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        if (isFree) {
                            "Capítulos com anúncio (${weeklyUsage.chapterAnimationsUsed}/$chapterLimit sem.) • Filme completo nos planos pagos"
                        } else {
                            "Capítulos: ${weeklyUsage.chapterAnimationsUsed}/$chapterLimit • Filme: ${weeklyUsage.fullStoryAnimationsUsed}/$fullStoryLimit sem. (extras via anúncio)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                    )
                }
            }

            if (isBusy) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                    Text(
                        text = if (isGeneratingFullStory) {
                            "Dirigindo o mini filme da história inteira..."
                        } else {
                            "Preparando a mini animação do Capítulo ${chapterIndex + 1}..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Chapter mini animation primary button
                Button(
                    onClick = {
                        if (chapterAnimation != null) {
                            onPlayAnimation(chapterAnimation)
                        } else {
                            onAnimateChapter(false)
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("animate_chapter_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = when {
                            chapterAnimation != null -> Icons.Default.PlayCircle
                            isFree || chapterOverLimit -> Icons.Default.PlayArrow
                            else -> Icons.Default.AutoAwesome
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            chapterAnimation != null -> "Assistir Cap. ${chapterIndex + 1}"
                            isFree -> "Animar Cap. (anúncio)"
                            chapterOverLimit -> "Animar Extra (anúncio)"
                            else -> "Animar Capítulo"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (chapterAnimation != null) {
                    IconButton(
                        onClick = { onAnimateChapter(true) },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("regenerate_chapter_animation_button")
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Recriar animação do capítulo",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Full-story mini movie button (Paid plans only)
                if (isFree || fullStoryLimit == 0) {
                    OutlinedButton(
                        onClick = onOpenPlans,
                        enabled = !isBusy,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("full_story_animation_locked_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Filme da História (Pago)")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            if (fullStoryAnimation != null) {
                                onPlayAnimation(fullStoryAnimation)
                            } else {
                                onAnimateFullStory(false)
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("animate_full_story_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            if (fullStoryAnimation != null) Icons.Default.Movie else Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                fullStoryAnimation != null -> "Assistir Filme (${story.chapters.size} cenas)"
                                fullOverLimit -> "Filme Extra (anúncio)"
                                else -> "Filme da História"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (fullStoryAnimation != null) {
                        IconButton(
                            onClick = { onAnimateFullStory(true) },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("regenerate_full_animation_button")
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Recriar filme da história",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StoryAnimationAdDialog(
    pending: PendingAnimationAdAction,
    isShowingAd: Boolean,
    onWatchAd: () -> Unit,
    onOpenPlans: () -> Unit,
    onDismiss: () -> Unit
) {
    val label = if (pending.isFullStory) "filme completo da história" else "mini animação do Capítulo ${pending.chapterIndex + 1}"
    val body = if (pending.isOverLimit) {
        "Você atingiu o limite semanal do seu plano (${pending.weeklyUsed}/${pending.weeklyLimit}). " +
            "Assista a um anúncio premiado rápido para liberar este $label extra, ou faça upgrade para ampliar sua cota."
    } else {
        "No plano Gratuito, assista a um anúncio premiado rápido para gerar a $label. " +
            "Nos planos pagos, você tem animações semanais sem anúncios e também o Filme da História inteira!"
    }

    AlertDialog(
        onDismissRequest = { if (!isShowingAd) onDismiss() },
        icon = { Icon(Icons.Default.Movie, contentDescription = null) },
        title = {
            Text(
                if (pending.isOverLimit) "Liberar Animação Extra" else "Desbloquear Mini Animação"
            )
        },
        text = { Text(body) },
        confirmButton = {
            Button(
                onClick = onWatchAd,
                enabled = !isShowingAd,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_animation_ad_button")
            ) {
                if (isShowingAd) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Assistir Anúncio")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { if (!isShowingAd) onOpenPlans() }, enabled = !isShowingAd) {
                    Text("Ver Planos")
                }
                TextButton(onClick = onDismiss, enabled = !isShowingAd) {
                    Text("Cancelar")
                }
            }
        }
    )
}

@Composable
fun StoryAnimationPlayerDialog(
    story: Story,
    record: StoryAnimationRecord,
    onPlaySceneSound: (InteractiveSoundType) -> Unit,
    onStopSound: () -> Unit,
    onDismiss: () -> Unit
) {
    var sceneIdx by remember(record.storageKey) { mutableIntStateOf(0) }
    var isPlaying by remember(record.storageKey) { mutableStateOf(true) }
    var isMuted by remember(record.storageKey) { mutableStateOf(false) }
    var elapsedMs by remember(record.storageKey, sceneIdx) { mutableFloatStateOf(0f) }

    val safeSceneIdx = sceneIdx.coerceIn(0, (record.scenes.size - 1).coerceAtLeast(0))
    val activeScene = record.scenes[safeSceneIdx]
    val sceneDurationMs = (activeScene.durationSeconds * 1000L).coerceIn(7000L, 16000L)

    LaunchedEffect(safeSceneIdx, isMuted) {
        if (!isMuted) {
            val sound = InteractiveSoundType.fromNameOrNull(activeScene.suggestedSoundId)
            if (sound != null) onPlaySceneSound(sound)
        }
    }

    LaunchedEffect(safeSceneIdx, isPlaying, sceneDurationMs) {
        if (!isPlaying) return@LaunchedEffect
        val tickMs = 50L
        while (isPlaying) {
            delay(tickMs)
            elapsedMs += tickMs
            if (elapsedMs >= sceneDurationMs) {
                if (safeSceneIdx < record.scenes.lastIndex) {
                    elapsedMs = 0f
                    sceneIdx = safeSceneIdx + 1
                } else {
                    elapsedMs = sceneDurationMs.toFloat()
                    isPlaying = false
                }
            }
        }
    }

    val sceneProgress = (elapsedMs / sceneDurationMs.toFloat()).coerceIn(0f, 1f)
    val beats = activeScene.beats.ifEmpty { listOf(activeScene.title) }
    val beatIdx = ((sceneProgress * beats.size).toInt()).coerceIn(0, beats.lastIndex)

    val infiniteTransition = rememberInfiniteTransition(label = "storybook_anim")
    val ambientPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_phase"
    )
    val gentleFloat by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gentle_float"
    )

    Dialog(
        onDismissRequest = {
            onStopSound()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0C0A18))
                .testTag("story_animation_player")
        ) {
            AnimatedContent(
                targetState = activeScene,
                transitionSpec = {
                    when (targetState.transition) {
                        AnimationTransitionType.SLIDE_LEFT ->
                            (slideInHorizontally { it } + fadeIn(tween(450))) togetherWith
                                (slideOutHorizontally { -it / 2 } + fadeOut(tween(400)))
                        AnimationTransitionType.ZOOM_CROSS ->
                            (scaleIn(initialScale = 0.88f, animationSpec = tween(550)) + fadeIn(tween(450))) togetherWith
                                fadeOut(tween(400))
                        AnimationTransitionType.FADE ->
                            fadeIn(tween(550)) togetherWith fadeOut(tween(450))
                    }
                },
                label = "scene_transition"
            ) { scene ->
                val imagePath = story.imagePaths.getOrNull(scene.chapterIndex).orEmpty()
                val palette = moodColors(scene.mood)

                Box(modifier = Modifier.fillMaxSize()) {
                    // Base animated gradient sky
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(palette.first, palette.second, palette.third)
                                )
                            )
                    )

                    // Ken Burns chapter illustration or procedural storybook hills
                    if (imagePath.isNotBlank() && File(imagePath).exists()) {
                        val (scale, tx, ty) = cameraTransform(scene.cameraMotion, sceneProgress, gentleFloat)
                        AsyncImage(
                            model = File(imagePath),
                            contentDescription = scene.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = tx
                                    translationY = ty
                                }
                                .alpha(0.92f)
                        )
                        // Soft cinema vignette for subtitle contrast
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.45f),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.72f)
                                        )
                                    )
                                )
                        )
                    } else {
                        ProceduralStorybookBackdrop(
                            palette = palette,
                            mood = scene.mood,
                            phase = ambientPhase,
                            gentleFloat = gentleFloat
                        )
                    }

                    // Dynamic particle canvas
                    AnimationParticleLayer(
                        particleType = scene.particleType,
                        phase = ambientPhase,
                        accentColor = palette.accent
                    )

                    // Floating storybook prop
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 74.dp, end = 28.dp)
                            .graphicsLayer {
                                translationY = gentleFloat * 14f
                                translationX = sin(ambientPhase * 2f * PI.toFloat()) * 10f
                                rotationZ = gentleFloat * 6f
                            }
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = propIcon(scene.propType),
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Top cinema header & scene progress bars
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    record.scenes.forEachIndexed { idx, _ ->
                        val prog = when {
                            idx < safeSceneIdx -> 1f
                            idx == safeSceneIdx -> sceneProgress
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { prog },
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.28f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (record.isFullStory) {
                                "Cena ${safeSceneIdx + 1}/${record.scenes.size} • ${activeScene.title}"
                            } else {
                                "Capítulo ${activeScene.chapterIndex + 1} • ${activeScene.title}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${story.title} • ${activeScene.mood.labelPt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                if (isMuted) onStopSound()
                            }
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Ativar som" else "Silenciar",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = {
                                onStopSound()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("close_animation_player_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar animação", tint = Color.White)
                        }
                    }
                }
            }

            // Bottom subtitles & transport controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnimatedContent(
                        targetState = beats[beatIdx],
                        transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(250)) },
                        label = "subtitle_beat"
                    ) { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (record.scenes.size > 1) {
                        IconButton(
                            onClick = {
                                if (safeSceneIdx > 0) {
                                    elapsedMs = 0f
                                    sceneIdx = safeSceneIdx - 1
                                    isPlaying = true
                                }
                            },
                            enabled = safeSceneIdx > 0
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Cena anterior", tint = Color.White)
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        onClick = {
                            if (!isPlaying && safeSceneIdx == record.scenes.lastIndex && elapsedMs >= sceneDurationMs) {
                                elapsedMs = 0f
                                sceneIdx = 0
                            }
                            isPlaying = !isPlaying
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("toggle_animation_playback_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                                tint = Color(0xFF1A1432),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    if (record.scenes.size > 1) {
                        IconButton(
                            onClick = {
                                if (safeSceneIdx < record.scenes.lastIndex) {
                                    elapsedMs = 0f
                                    sceneIdx = safeSceneIdx + 1
                                    isPlaying = true
                                }
                            },
                            enabled = safeSceneIdx < record.scenes.lastIndex
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Próxima cena", tint = Color.White)
                        }
                    }

                    IconButton(
                        onClick = {
                            elapsedMs = 0f
                            sceneIdx = 0
                            isPlaying = true
                        }
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reiniciar animação", tint = Color.White)
                    }
                }
            }
        }
    }
}

private data class MoodPalette(
    val first: Color,
    val second: Color,
    val third: Color,
    val accent: Color
)

private fun moodColors(mood: AnimationMood): MoodPalette = when (mood) {
    AnimationMood.SUNNY_DAY -> MoodPalette(Color(0xFF2D9CDB), Color(0xFF7AD3FF), Color(0xFFFFE599), Color(0xFFFFD54F))
    AnimationMood.STARRY_NIGHT -> MoodPalette(Color(0xFF0E1335), Color(0xFF232B66), Color(0xFF45367A), Color(0xFFFFE082))
    AnimationMood.MAGIC_FOREST -> MoodPalette(Color(0xFF134E4A), Color(0xFF1F7A6E), Color(0xFF56B89A), Color(0xFFA7F3D0))
    AnimationMood.OCEAN_BREEZE -> MoodPalette(Color(0xFF0C4A6E), Color(0xFF0284C7), Color(0xFF7DD3FC), Color(0xFFE0F2FE))
    AnimationMood.SUNSET_WARM -> MoodPalette(Color(0xFF7C2D12), Color(0xFFEA580C), Color(0xFFFCD34D), Color(0xFFFFEDD5))
    AnimationMood.CLOUDY_DREAM -> MoodPalette(Color(0xFF4C1D95), Color(0xFF8B5CF6), Color(0xFFF5D0FE), Color(0xFFFFFFFF))
    AnimationMood.COZY_BEDTIME -> MoodPalette(Color(0xFF1E1B4B), Color(0xFF3730A3), Color(0xFF6366F1), Color(0xFFFDE68A))
}

private fun cameraTransform(
    motion: AnimationCameraMotion,
    progress: Float,
    gentleFloat: Float
): Triple<Float, Float, Float> = when (motion) {
    AnimationCameraMotion.ZOOM_IN -> Triple(1.0f + progress * 0.16f, 0f, gentleFloat * 6f)
    AnimationCameraMotion.ZOOM_OUT -> Triple(1.16f - progress * 0.16f, 0f, gentleFloat * 6f)
    AnimationCameraMotion.PAN_LEFT -> Triple(1.14f, (0.5f - progress) * 44f, 0f)
    AnimationCameraMotion.PAN_RIGHT -> Triple(1.14f, (progress - 0.5f) * 44f, 0f)
    AnimationCameraMotion.FLOAT_GENTLE -> Triple(1.08f, gentleFloat * 14f, cos(progress * 2f * PI.toFloat()) * 10f)
}

@Composable
private fun ProceduralStorybookBackdrop(
    palette: MoodPalette,
    mood: AnimationMood,
    phase: Float,
    gentleFloat: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Celestial orb (sun or moon)
        val orbCenter = Offset(
            x = w * 0.28f + sin(phase * 2f * PI.toFloat()) * w * 0.04f,
            y = h * 0.26f + gentleFloat * 12f
        )
        drawCircle(color = palette.accent.copy(alpha = 0.22f), radius = w * 0.22f, center = orbCenter)
        drawCircle(color = palette.accent.copy(alpha = 0.85f), radius = w * 0.10f, center = orbCenter)

        // Rolling storybook hills
        val backHill = Path().apply {
            moveTo(0f, h * 0.68f)
            quadraticTo(w * 0.28f, h * 0.56f + gentleFloat * 8f, w * 0.62f, h * 0.67f)
            quadraticTo(w * 0.84f, h * 0.72f, w, h * 0.62f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(backHill, color = Color.Black.copy(alpha = 0.22f))

        val frontHill = Path().apply {
            moveTo(0f, h * 0.78f)
            quadraticTo(w * 0.35f, h * 0.68f, w * 0.75f, h * 0.77f - gentleFloat * 6f)
            quadraticTo(w * 0.90f, h * 0.80f, w, h * 0.73f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            frontHill,
            color = if (mood == AnimationMood.SUNNY_DAY) Color(0xFF2E7D32).copy(alpha = 0.5f)
            else Color.Black.copy(alpha = 0.42f)
        )
    }
}

@Composable
private fun AnimationParticleLayer(
    particleType: AnimationParticleType,
    phase: Float,
    accentColor: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val count = when (particleType) {
            AnimationParticleType.RAINDROPS -> 34
            AnimationParticleType.SNOWFLAKES -> 28
            AnimationParticleType.CLOUDS -> 6
            else -> 22
        }

        for (i in 0 until count) {
            val seed = (i * 0.3721f + 0.13f) % 1f
            val speed = 0.65f + (i % 5) * 0.22f
            val t = (phase * speed + seed) % 1f

            when (particleType) {
                AnimationParticleType.RAINDROPS -> {
                    val x = ((seed * 1.13f + phase * 0.2f) % 1f) * w
                    val y = t * h
                    drawLine(
                        color = Color.White.copy(alpha = 0.45f),
                        start = Offset(x, y),
                        end = Offset(x - 6f, y + 26f),
                        strokeWidth = 3f
                    )
                }
                AnimationParticleType.SNOWFLAKES -> {
                    val x = (seed + sin(t * 2f * PI.toFloat() + i) * 0.04f) * w
                    val y = t * h
                    drawCircle(
                        color = Color.White.copy(alpha = 0.7f),
                        radius = 4f + (i % 3) * 2.5f,
                        center = Offset(x, y)
                    )
                }
                AnimationParticleType.BUBBLES -> {
                    val x = (seed + sin(t * 3f * PI.toFloat() + i) * 0.03f) * w
                    val y = (1f - t) * h
                    drawCircle(
                        color = Color.White.copy(alpha = 0.28f),
                        radius = 10f + (i % 4) * 6f,
                        center = Offset(x, y)
                    )
                }
                AnimationParticleType.CLOUDS -> {
                    val x = t * (w + 180f) - 90f
                    val y = (0.14f + (i % 3) * 0.14f) * h
                    drawCircle(Color.White.copy(alpha = 0.14f), radius = 48f, center = Offset(x, y))
                    drawCircle(Color.White.copy(alpha = 0.14f), radius = 38f, center = Offset(x + 42f, y + 8f))
                    drawCircle(Color.White.copy(alpha = 0.14f), radius = 36f, center = Offset(x - 36f, y + 10f))
                }
                else -> {
                    val twinkle = (0.35f + 0.65f * ((sin((phase * 6f + i) * PI.toFloat()) + 1f) / 2f))
                    val x = (seed + cos(t * 2f * PI.toFloat() + i) * 0.05f) * w
                    val y = if (particleType == AnimationParticleType.PETALS || particleType == AnimationParticleType.LEAVES) {
                        t * h
                    } else {
                        ((seed * 1.4f + i * 0.09f) % 0.86f) * h + sin(phase * 4f * PI.toFloat() + i) * 14f
                    }
                    val color = when (particleType) {
                        AnimationParticleType.HEARTS -> Color(0xFFFF80AB).copy(alpha = twinkle * 0.85f)
                        AnimationParticleType.PETALS -> Color(0xFFFFCDD2).copy(alpha = twinkle * 0.85f)
                        AnimationParticleType.LEAVES -> Color(0xFFFFB74D).copy(alpha = twinkle * 0.85f)
                        AnimationParticleType.FIREFLIES -> Color(0xFFFFEE58).copy(alpha = twinkle * 0.9f)
                        else -> accentColor.copy(alpha = twinkle * 0.9f)
                    }
                    drawCircle(
                        color = color,
                        radius = 4f + (i % 4) * 2.2f,
                        center = Offset(x.coerceIn(0f, w), y.coerceIn(0f, h))
                    )
                }
            }
        }
    }
}

private fun propIcon(prop: AnimationPropType): ImageVector = when (prop) {
    AnimationPropType.CASTLE -> Icons.Default.Castle
    AnimationPropType.MOON -> Icons.Default.NightsStay
    AnimationPropType.SUN -> Icons.Default.WbSunny
    AnimationPropType.BUTTERFLY -> Icons.Default.FlutterDash
    AnimationPropType.BIRD -> Icons.Default.FlutterDash
    AnimationPropType.RAINBOW -> Icons.Default.Looks
    AnimationPropType.ROCKET -> Icons.Default.RocketLaunch
    AnimationPropType.HEART -> Icons.Default.Favorite
    AnimationPropType.STAR -> Icons.Default.Star
    AnimationPropType.FLOWER -> Icons.Default.LocalFlorist
    AnimationPropType.CLOUD -> Icons.Default.Cloud
    AnimationPropType.MUSIC_NOTE -> Icons.Default.MusicNote
}
