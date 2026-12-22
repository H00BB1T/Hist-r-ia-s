package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AgeGroup
import com.example.domain.model.VisualStyle
import com.example.ui.theme.DeepIndigoInk
import com.example.ui.theme.LanternAmber
import com.example.ui.theme.StarGold
import com.example.ui.theme.TwilightIndigo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreenOverlay(
    delayMillis: Long = 1350L,
    onFinished: () -> Unit
) {
    var entranceStarted by remember { mutableStateOf(false) }

    LaunchedEffect(delayMillis) {
        entranceStarted = true
        delay(delayMillis)
        onFinished()
    }

    val logoScale by animateFloatAsState(
        targetValue = if (entranceStarted) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splash_logo_scale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (entranceStarted) 1f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "splash_logo_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "splash_starlight")
    val haloPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splash_halo_pulse"
    )
    val twinkleAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splash_twinkle"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("splash_screen_overlay")
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        TwilightIndigo,
                        DeepIndigoInk,
                        Color(0xFF17133B)
                    )
                )
            )
            .drawBehind {
                val starPoints = listOf(
                    Offset(0.14f, 0.16f) to 3.5f,
                    Offset(0.28f, 0.11f) to 2.2f,
                    Offset(0.82f, 0.15f) to 4.0f,
                    Offset(0.71f, 0.24f) to 2.4f,
                    Offset(0.18f, 0.34f) to 2.6f,
                    Offset(0.88f, 0.38f) to 3.0f,
                    Offset(0.12f, 0.72f) to 3.2f,
                    Offset(0.84f, 0.74f) to 3.6f,
                    Offset(0.25f, 0.85f) to 2.5f,
                    Offset(0.68f, 0.87f) to 2.8f
                )
                starPoints.forEachIndexed { index, (rel, radiusDp) ->
                    val alpha = if (index % 2 == 0) twinkleAlpha else 1.15f - twinkleAlpha
                    drawCircle(
                        color = StarGold.copy(alpha = alpha.coerceIn(0.2f, 0.95f)),
                        radius = radiusDp.dp.toPx(),
                        center = Offset(size.width * rel.x, size.height * rel.y)
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LanternAmber.copy(alpha = 0.28f),
                            StarGold.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                        radius = size.minDimension * 0.42f * haloPulse
                    ),
                    radius = size.minDimension * 0.42f * haloPulse,
                    center = Offset(size.width * 0.5f, size.height * 0.44f)
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier
                    .size(134.dp)
                    .scale(logoScale)
                    .alpha(logoAlpha),
                shape = RoundedCornerShape(34.dp),
                color = Color.White.copy(alpha = 0.12f),
                border = BorderStroke(2.dp, StarGold.copy(alpha = 0.72f)),
                shadowElevation = 12.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_historias_icon),
                    contentDescription = "Ícone do aplicativo Histór'IA's",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                        .clip(RoundedCornerShape(26.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            AnimatedVisibility(
                visible = entranceStarted,
                enter = fadeIn(tween(420, delayMillis = 120)) +
                    slideInVertically(tween(420, delayMillis = 120)) { it / 3 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Histór'IA's",
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        modifier = Modifier.testTag("splash_app_title")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Histórias infantis mágicas com IA",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = StarGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Preparando sua biblioteca encantada...",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class GuardianPillar(
    val id: String,
    val title: String,
    val summary: String,
    val icon: ImageVector
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialAgeGroup: AgeGroup = AgeGroup.AGE_6_8,
    initialBedtimeMode: Boolean = false,
    onAgeGroupSelected: (AgeGroup) -> Unit = {},
    onBedtimeModeChanged: (Boolean) -> Unit = {},
    onFinish: () -> Unit
) {
    val pageCount = 4
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val scope = rememberCoroutineScope()

    var selectedAgeGroup by remember(initialAgeGroup) { mutableStateOf(initialAgeGroup) }
    var selectedVisualStyle by remember { mutableStateOf(VisualStyle.WATERCOLOR) }
    var bedtimeModeEnabled by remember(initialBedtimeMode) { mutableStateOf(initialBedtimeMode) }
    var expandedPillarIndex by remember { mutableIntStateOf(0) }
    var showLgpdDialog by remember { mutableStateOf(false) }

    val guardianPillars = remember {
        listOf(
            GuardianPillar(
                id = "profiles",
                title = "Perfis infantis por apelido",
                summary = "Cada criança tem sua própria estante e faixa etária sem exibir nomes reais ou dados sensíveis.",
                icon = Icons.Default.Face
            ),
            GuardianPillar(
                id = "pin",
                title = "PIN parental e controle de compras",
                summary = "Planos, créditos e acesso à biblioteca da comunidade ficam protegidos por PIN do responsável.",
                icon = Icons.Default.Lock
            ),
            GuardianPillar(
                id = "lgpd",
                title = "Moderação automática e LGPD",
                summary = "Prompts com telefone, e-mail ou endereço são bloqueados na hora, e você pode excluir a conta a qualquer momento.",
                icon = Icons.Default.VerifiedUser
            )
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Histór'IA's",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} de $pageCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("onboarding_step_badge")
                            )
                        }
                    }
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.testTag("skip_onboarding_button")
                    ) {
                        Text("Pular", maxLines = 1, softWrap = false)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(pageCount) { index ->
                        val active = index <= pagerState.currentPage
                        val barColor by animateColorAsState(
                            targetValue = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                            label = "onboarding_progress_$index"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("onboarding_pager")
                ) { page ->
                    when (page) {
                        0 -> OnboardingCreateSlide(
                            selectedAgeGroup = selectedAgeGroup,
                            onSelectAgeGroup = { age ->
                                selectedAgeGroup = age
                                onAgeGroupSelected(age)
                            }
                        )
                        1 -> OnboardingAudioArtSlide(
                            selectedStyle = selectedVisualStyle,
                            bedtimeMode = bedtimeModeEnabled,
                            onSelectStyle = { selectedVisualStyle = it },
                            onToggleBedtime = { enabled ->
                                bedtimeModeEnabled = enabled
                                onBedtimeModeChanged(enabled)
                            }
                        )
                        2 -> OnboardingParentsSlide(
                            pillars = guardianPillars,
                            expandedIndex = expandedPillarIndex,
                            onSelectPillar = { expandedPillarIndex = it },
                            onOpenLgpd = { showLgpdDialog = true }
                        )
                        else -> OnboardingReadySlide(
                            selectedAgeGroup = selectedAgeGroup,
                            bedtimeMode = bedtimeModeEnabled,
                            onSelectAgeGroup = { age ->
                                selectedAgeGroup = age
                                onAgeGroupSelected(age)
                            },
                            onToggleBedtime = { enabled ->
                                bedtimeModeEnabled = enabled
                                onBedtimeModeChanged(enabled)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(pageCount) { idx ->
                        val dotWidth by animateDpAsState(
                            targetValue = if (idx == pagerState.currentPage) 26.dp else 8.dp,
                            label = "onboarding_dot_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (idx == pagerState.currentPage) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (pagerState.currentPage > 0) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(0.42f)
                                .heightIn(min = 52.dp)
                                .testTag("onboarding_back_button"),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Voltar",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (pagerState.currentPage < pageCount - 1) {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            } else {
                                onFinish()
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(if (pagerState.currentPage > 0) 0.58f else 1f)
                            .heightIn(min = 52.dp)
                            .testTag("onboarding_next_button"),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            text = if (pagerState.currentPage < pageCount - 1) "Continuar" else "Começar agora",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null
                        )
                    }
                }
            }
        }
    }

    if (showLgpdDialog) {
        AlertDialog(
            onDismissRequest = { showLgpdDialog = false },
            title = { Text("Privacidade Infantil e LGPD") },
            text = {
                Text(
                    "O Histór'IA's coleta apenas o mínimo necessário da conta Google do responsável para autenticação e sincronização privada de histórias, personagens, sons e figurinhas. " +
                        "Perfis infantis utilizam somente apelido e faixa etária, nunca exibidos na comunidade pública. O microfone é opcional (Voz dos Pais) e fica salvo somente neste aparelho. " +
                        "Prompts com possíveis dados pessoais (telefone, e-mail, endereço) são bloqueados antes da geração, e todos os dados podem ser removidos no Painel Parental."
                )
            },
            confirmButton = {
                OutlinedButton(onClick = { showLgpdDialog = false }) {
                    Text("Entendi")
                }
            }
        )
    }
}

@Composable
private fun OnboardingSlideArtwork(
    drawableRes: Int,
    contentDescription: String,
    badgeLabel: String,
    badgeIcon: ImageVector
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
    ) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = contentDescription,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(28.dp)),
            contentScale = ContentScale.Crop
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingCreateSlide(
    selectedAgeGroup: AgeGroup,
    onSelectAgeGroup: (AgeGroup) -> Unit
) {
    val agePreviewCopy = when (selectedAgeGroup) {
        AgeGroup.AGE_3_5 ->
            "Frases curtinhas, rimas suaves e personagens gentis — ideal para despertar o encantamento antes de dormir."
        AgeGroup.AGE_6_8 ->
            "Aventuras criativas com diálogos divertidos, mistérios leves e valores de amizade e empatia."
        AgeGroup.AGE_9_12 ->
            "Capítulos envolventes com escolhas corajosas, humor inteligente e vocabulário mais rico."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OnboardingSlideArtwork(
            drawableRes = R.drawable.img_onboarding_hero,
            contentDescription = "Ilustração de boas-vindas com livro mágico, raposa e coruja",
            badgeLabel = "Criação com IA",
            badgeIcon = Icons.Default.AutoAwesome
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Crie histórias únicas em segundos",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Escolha personagens, gênero e acontecimentos — ou toque para experimentar como a narrativa se adapta a cada idade:",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.testTag("onboarding_age_selector")
        ) {
            AgeGroup.entries.forEach { age ->
                FilterChip(
                    selected = selectedAgeGroup == age,
                    onClick = { onSelectAgeGroup(age) },
                    label = { Text(age.labelPt) },
                    modifier = Modifier.testTag("onboarding_age_${age.name}")
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            AnimatedContent(
                targetState = agePreviewCopy,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "onboarding_age_copy"
            ) { copy ->
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = copy,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("onboarding_age_preview_text")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingAudioArtSlide(
    selectedStyle: VisualStyle,
    bedtimeMode: Boolean,
    onSelectStyle: (VisualStyle) -> Unit,
    onToggleBedtime: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OnboardingSlideArtwork(
            drawableRes = R.drawable.img_onboarding_voice_art_1797605477041,
            contentDescription = "Livro mágico iluminado com notas musicais e bichinhos ouvindo a história",
            badgeLabel = "Arte & Narração PT-BR",
            badgeIcon = Icons.Default.RecordVoiceOver
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Ilustrações vivas e narração em voz",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Gere ilustrações exclusivas para cada capítulo, ouça em português com acompanhamento do texto e exporte em PDF.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VisualStyle.entries.forEach { style ->
                FilterChip(
                    selected = selectedStyle == style,
                    onClick = { onSelectStyle(style) },
                    label = { Text(style.labelPt) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("onboarding_style_${style.name}")
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (bedtimeMode) Icons.Default.Bedtime else Icons.Default.WbSunny,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Column {
                        Text(
                            text = "Testar Modo Hora de Dormir",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Estilo escolhido: ${selectedStyle.labelPt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("onboarding_style_preview")
                        )
                    }
                }
                Switch(
                    checked = bedtimeMode,
                    onCheckedChange = onToggleBedtime,
                    modifier = Modifier.testTag("onboarding_bedtime_switch")
                )
            }
        }
    }
}

@Composable
private fun OnboardingParentsSlide(
    pillars: List<GuardianPillar>,
    expandedIndex: Int,
    onSelectPillar: (Int) -> Unit,
    onOpenLgpd: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OnboardingSlideArtwork(
            drawableRes = R.drawable.img_onboarding_parents_1797605478281,
            contentDescription = "Responsável e criança lendo juntos sob luz acolhedora e proteção estrelada",
            badgeLabel = "Para os Responsáveis",
            badgeIcon = Icons.Default.Shield
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Ambiente seguro para toda a família",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Toque nos pilares abaixo para conhecer os controles dedicados a pais e responsáveis:",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            pillars.forEachIndexed { index, pillar ->
                val expanded = index == expandedIndex
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_pillar_${pillar.id}")
                        .clickable { onSelectPillar(index) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (expanded) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .padding(14.dp)
                            .animateContentSize()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = pillar.icon,
                                    contentDescription = null,
                                    tint = if (expanded) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = pillar.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (expanded) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = expanded) {
                            Text(
                                text = pillar.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        TextButton(
            onClick = onOpenLgpd,
            modifier = Modifier.testTag("onboarding_lgpd_button")
        ) {
            Text("Ler resumo completo de Privacidade e LGPD")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingReadySlide(
    selectedAgeGroup: AgeGroup,
    bedtimeMode: Boolean,
    onSelectAgeGroup: (AgeGroup) -> Unit,
    onToggleBedtime: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(84.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.tertiaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(44.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Tudo pronto para começar!",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Confirme suas preferências iniciais antes de conectar com a conta Google do responsável:",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Faixa etária inicial",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AgeGroup.entries.forEach { age ->
                        FilterChip(
                            selected = selectedAgeGroup == age,
                            onClick = { onSelectAgeGroup(age) },
                            label = { Text(age.labelPt) }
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
                            text = if (bedtimeMode) "Modo Hora de Dormir ativo" else "Modo Diurno Iluminado",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Pode ser alterado depois no Painel da Família.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = bedtimeMode,
                        onCheckedChange = onToggleBedtime
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "No próximo passo você poderá:",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "• Entrar com a conta Google do responsável\n" +
                        "• Criar o primeiro perfil infantil e definir o PIN parental\n" +
                        "• Gerar sua primeira história ilustrada gratuitamente",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}
