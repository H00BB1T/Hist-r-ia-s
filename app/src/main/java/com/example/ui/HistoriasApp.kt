package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.BuildConfig
import com.example.R
import com.example.data.ads.FamilyAdManager
import com.example.data.ads.findActivity
import com.example.data.ai.GeminiAnimationDirector
import com.example.data.ai.GeminiIllustrationGenerator
import com.example.data.ai.GeminiStoryCompanionAi
import com.example.data.ai.GeminiStoryGenerator
import com.example.data.billing.PlayBillingManager
import com.example.data.firebase.FirebaseAccountRepository
import com.example.data.firebase.FirebaseCommunityRepository
import com.example.data.firebase.FirebaseStoryRepository
import com.example.data.firebase.SyncedCharacterVaultRepository
import com.example.data.firebase.SyncedReadingAchievementsRepository
import com.example.data.firebase.SyncedStorySoundCuesRepository
import com.example.data.media.AndroidStoryNarrator
import com.example.data.media.InteractiveSoundPlayer
import com.example.data.media.ParentVoiceManager
import com.example.data.media.PdfAndImageExporter
import com.example.data.preferences.CharacterVaultStore
import com.example.data.preferences.OnboardingPreferences
import com.example.data.preferences.ParentVoiceStore
import com.example.data.preferences.ReadingAchievementsStore
import com.example.data.preferences.StoryAnimationStore
import com.example.data.preferences.StorySoundCuesStore
import com.example.domain.model.AgeGroup
import com.example.domain.model.PlanTier
import com.example.domain.service.QuotaAndPlanPolicy
import com.example.ui.auth.signOut
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CharacterVaultScreen
import com.example.ui.screens.ChildProfilesScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.CreateStoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OverLimitImageAdsDialog
import com.example.ui.screens.ParentalAndAdminScreen
import com.example.ui.screens.ParentalPinDialog
import com.example.ui.screens.PlansAndCreditsScreen
import com.example.ui.screens.SplashScreenOverlay
import com.example.ui.screens.StickerAlbumScreen
import com.example.ui.screens.StoryReaderScreen
import com.example.ui.theme.HistoriasTheme
import com.example.ui.viewmodel.HistoriasViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object HistoriasRoutes {
    const val HOME = "home"
    const val CREATE = "create"
    const val COMMUNITY = "community"
    const val LIBRARY = "library"
    const val PROFILE = "profile"
    const val READER = "reader"
    const val CHILD_PROFILES = "child_profiles"
    const val PLANS = "plans"
    const val STICKERS = "stickers"
    const val CHARACTER_VAULT = "character_vault"
}

private enum class TopLevelTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val tag: String
) {
    HOME(HistoriasRoutes.HOME, "Início", Icons.Default.Home, "nav_home"),
    CREATE(HistoriasRoutes.CREATE, "Criar", Icons.Default.AddCircle, "nav_create"),
    COMMUNITY(HistoriasRoutes.COMMUNITY, "Comunidade", Icons.Default.Explore, "nav_community"),
    LIBRARY(HistoriasRoutes.LIBRARY, "Biblioteca", Icons.AutoMirrored.Filled.MenuBook, "nav_library"),
    PROFILE(HistoriasRoutes.PROFILE, "Família", Icons.Default.Person, "nav_profile")
}

private enum class RootStage { SPLASH, ONBOARDING, AUTH, APP }

private fun navigateToTopLevelTab(
    navController: NavHostController,
    route: String
) {
    if (route == HistoriasRoutes.HOME) {
        val popped = navController.popBackStack(HistoriasRoutes.HOME, inclusive = false)
        if (!popped) {
            navController.navigate(HistoriasRoutes.HOME) {
                popUpTo(navController.graph.startDestinationId) {
                    inclusive = false
                    saveState = false
                }
                launchSingleTop = true
                restoreState = false
            }
        }
        return
    }
    navController.navigate(route) {
        popUpTo(navController.graph.startDestinationId) {
            inclusive = false
            saveState = false
        }
        launchSingleTop = true
        restoreState = false
    }
}

@Composable
fun HistoriasAppRoot() {
    val context = LocalContext.current
    val prefs = remember(context) { OnboardingPreferences(context.applicationContext) }
    val onboardingDone by prefs.onboardingDone.collectAsStateWithLifecycle(initialValue = null)
    val bedtimeDarkMode by prefs.bedtimeDarkMode.collectAsStateWithLifecycle(initialValue = false)
    val readerFontScale by prefs.readerFontScale.collectAsStateWithLifecycle(initialValue = 1.0f)
    val preferredAgeGroup by prefs.preferredAgeGroup.collectAsStateWithLifecycle(initialValue = AgeGroup.AGE_6_8)
    val adTestModeEnabled by prefs.adTestModeEnabled.collectAsStateWithLifecycle(initialValue = BuildConfig.DEBUG)
    val scope = rememberCoroutineScope()

    var showSplash by remember { mutableStateOf(true) }
    var forceOnboarding by remember { mutableStateOf(false) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val stage = when {
        showSplash || onboardingDone == null -> RootStage.SPLASH
        onboardingDone == false || forceOnboarding -> RootStage.ONBOARDING
        currentUser == null -> RootStage.AUTH
        else -> RootStage.APP
    }

    HistoriasTheme(darkTheme = bedtimeDarkMode) {
        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                fadeIn(animationSpec = tween(320)) togetherWith fadeOut(animationSpec = tween(240))
            },
            label = "root_stage_transition"
        ) { currentStage ->
            when (currentStage) {
                RootStage.SPLASH -> {
                    SplashScreenOverlay(onFinished = { showSplash = false })
                }
                RootStage.ONBOARDING -> {
                    OnboardingScreen(
                        initialAgeGroup = preferredAgeGroup,
                        initialBedtimeMode = bedtimeDarkMode,
                        onAgeGroupSelected = { age ->
                            scope.launch { prefs.setPreferredAgeGroup(age) }
                        },
                        onBedtimeModeChanged = { enabled ->
                            scope.launch { prefs.setBedtimeDarkMode(enabled) }
                        },
                        onFinish = {
                            forceOnboarding = false
                            scope.launch { prefs.setOnboardingDone(true) }
                        }
                    )
                }
                RootStage.AUTH -> {
                    AuthScreen(
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                        onReplayOnboarding = { forceOnboarding = true }
                    )
                }
                RootStage.APP -> {
                    val user = currentUser
                    if (user != null) {
                        key(user.uid) {
                            AuthenticatedHistoriasContent(
                                user = user,
                                bedtimeDarkMode = bedtimeDarkMode,
                                readerFontScale = readerFontScale,
                                adTestModeEnabled = adTestModeEnabled,
                                initialPreferredAgeGroup = preferredAgeGroup,
                                onToggleBedtimeMode = { enabled ->
                                    scope.launch { prefs.setBedtimeDarkMode(enabled) }
                                },
                                onChangeReaderFontScale = { scale ->
                                    scope.launch { prefs.setReaderFontScale(scale) }
                                },
                                onToggleAdTestMode = { enabled ->
                                    scope.launch { prefs.setAdTestModeEnabled(enabled) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedHistoriasContent(
    user: FirebaseUser,
    bedtimeDarkMode: Boolean,
    readerFontScale: Float,
    adTestModeEnabled: Boolean,
    initialPreferredAgeGroup: AgeGroup,
    onToggleBedtimeMode: (Boolean) -> Unit,
    onChangeReaderFontScale: (Float) -> Unit,
    onToggleAdTestMode: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: HistoriasViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                HistoriasViewModel(
                    currentUserId = user.uid,
                    currentDisplayName = user.displayName.orEmpty(),
                    currentEmail = user.email.orEmpty(),
                    accountRepo = FirebaseAccountRepository(db),
                    storyRepo = FirebaseStoryRepository(db),
                    communityRepo = FirebaseCommunityRepository(db),
                    storyAi = GeminiStoryGenerator(),
                    illustrationAi = GeminiIllustrationGenerator(app),
                    exporter = PdfAndImageExporter(app),
                    narrator = AndroidStoryNarrator(app),
                    adManager = FamilyAdManager(app, initialTestAdsEnabled = adTestModeEnabled),
                    billingService = PlayBillingManager(app),
                    initialPreferredAgeGroup = initialPreferredAgeGroup,
                    companionAi = GeminiStoryCompanionAi(),
                    achievementsRepo = SyncedReadingAchievementsRepository(
                        userId = user.uid,
                        db = db,
                        local = ReadingAchievementsStore(app)
                    ),
                    soundCuesRepo = SyncedStorySoundCuesRepository(
                        userId = user.uid,
                        db = db,
                        local = StorySoundCuesStore(app)
                    ),
                    soundPlayer = InteractiveSoundPlayer(app),
                    parentVoiceRepo = ParentVoiceStore(app),
                    parentVoiceEngine = ParentVoiceManager(app),
                    characterVaultRepo = SyncedCharacterVaultRepository(
                        userId = user.uid,
                        db = db,
                        local = CharacterVaultStore(app)
                    ),
                    animationDirector = GeminiAnimationDirector(),
                    animationRepo = StoryAnimationStore(app)
                )
            }
        }
    )

    LaunchedEffect(adTestModeEnabled) {
        viewModel.setAdTestMode(adTestModeEnabled)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val narrationState by viewModel.narrationState.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val quizState by viewModel.quizState.collectAsStateWithLifecycle()
    val dictionaryState by viewModel.dictionaryState.collectAsStateWithLifecycle()
    val soundCuesByStory by viewModel.soundCuesByStory.collectAsStateWithLifecycle()
    val playingSoundCueId by viewModel.playingSoundCueId.collectAsStateWithLifecycle()
    val soundsUiState by viewModel.soundsUiState.collectAsStateWithLifecycle()
    val parentRecordings by viewModel.parentRecordings.collectAsStateWithLifecycle()
    val parentVoiceState by viewModel.parentVoiceState.collectAsStateWithLifecycle()
    val branchState by viewModel.branchState.collectAsStateWithLifecycle()
    val savedCharacters by viewModel.savedCharacters.collectAsStateWithLifecycle()
    val savedAnimations by viewModel.savedAnimations.collectAsStateWithLifecycle()
    val animationUsage by viewModel.animationUsage.collectAsStateWithLifecycle()
    val animationUiState by viewModel.animationUiState.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: HistoriasRoutes.HOME
    val snackbarHostState = remember { SnackbarHostState() }
    var showPinModalForPlans by remember { mutableStateOf(false) }

    val successData = (uiState as? UiState.Success)?.data

    LaunchedEffect(successData?.snackbarMessage, successData?.errorMessage) {
        val errorMsg = successData?.errorMessage
        val msg = errorMsg ?: successData?.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = msg,
                withDismissAction = !errorMsg.isNullOrBlank(),
                duration = if (!errorMsg.isNullOrBlank()) SnackbarDuration.Long else SnackbarDuration.Short
            )
            viewModel.clearMessages()
        }
    }

    val isTopLevelRoute = TopLevelTab.entries.any { it.route == currentRoute }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail && isTopLevelRoute) {
                    NavigationBar {
                        TopLevelTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = {
                                    navigateToTopLevelTab(navController, tab.route)
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail && isTopLevelRoute) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        TopLevelTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = {
                                    navigateToTopLevelTab(navController, tab.route)
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                    ) {
                        when (val state = uiState) {
                            is UiState.Loading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                            is UiState.Error -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = state.message,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(24.dp)
                                    )
                                }
                            }
                            is UiState.Success -> {
                                val data = state.data
                                NavHost(
                                    navController = navController,
                                    startDestination = HistoriasRoutes.HOME
                                ) {
                                    composable(HistoriasRoutes.HOME) {
                                        HomeScreen(
                                            state = data,
                                            onCreateStoryClick = { navigateToTopLevelTab(navController, HistoriasRoutes.CREATE) },
                                            onOpenChildSelector = { navController.navigate(HistoriasRoutes.CHILD_PROFILES) },
                                            onOpenStory = { storyId ->
                                                viewModel.selectStory(storyId)
                                                navController.navigate(HistoriasRoutes.READER)
                                            },
                                            onOpenCommunityStory = { pubId ->
                                                viewModel.selectPublicStory(pubId)
                                                navigateToTopLevelTab(navController, HistoriasRoutes.COMMUNITY)
                                            },
                                            onOpenPlans = { navController.navigate(HistoriasRoutes.PLANS) },
                                            onUnlockImagesWithAds = viewModel::openEarnExtraImagesDialog,
                                            onOpenStickers = { navController.navigate(HistoriasRoutes.STICKERS) },
                                            onOpenCharacterVault = { navController.navigate(HistoriasRoutes.CHARACTER_VAULT) },
                                            savedCharactersCount = savedCharacters.size
                                        )
                                    }
                                    composable(HistoriasRoutes.CREATE) {
                                        CreateStoryScreen(
                                            draft = draft,
                                            userPlanTier = data.account?.tierEnum ?: PlanTier.FREE,
                                            onUpdateDraft = viewModel::updateDraft,
                                            onGenerateRandomIdea = viewModel::generateRandomIdea,
                                            onGenerateStory = {
                                                viewModel.generateAndSaveStory(activity = activity) {
                                                    navController.navigate(HistoriasRoutes.READER)
                                                }
                                            },
                                            onClearContinuation = viewModel::clearContinuation,
                                            savedCharacters = savedCharacters,
                                            onPickCharacter = viewModel::applyCharacterToDraft,
                                            onOpenCharacterVault = { navController.navigate(HistoriasRoutes.CHARACTER_VAULT) }
                                        )
                                    }
                                    composable(HistoriasRoutes.READER) {
                                        BackHandler { navController.popBackStack() }
                                        val activeTier = data.account?.tierEnum ?: PlanTier.FREE
                                        val activeStoryId = data.activeStory?.id.orEmpty()
                                        val activeCues = soundCuesByStory[activeStoryId].orEmpty()
                                        val maxSounds = QuotaAndPlanPolicy.maxInteractiveSoundsForTier(activeTier, data.planConfig)
                                        StoryReaderScreen(
                                            story = data.activeStory,
                                            draft = draft,
                                            narrationState = narrationState,
                                            fontScale = readerFontScale,
                                            onBack = { navController.popBackStack() },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onUpdateStory = viewModel::updateStoryContent,
                                            onRegenerateStory = { story, adj ->
                                                viewModel.regenerateFullStory(story, adj, activity = activity)
                                            },
                                            onRegenerateChapter = viewModel::regenerateSingleChapter,
                                            onGenerateCover = viewModel::requestCoverGeneration,
                                            onGenerateIllustration = viewModel::requestIllustrationGeneration,
                                            onConfirmSingleRewardedAd = { story ->
                                                viewModel.confirmSingleRewardedAd(story, activity)
                                            },
                                            onDismissAdDialog = viewModel::dismissAdRewardDialog,
                                            onStartNarration = viewModel::startNarration,
                                            onPauseNarration = viewModel::pauseNarration,
                                            onResumeNarration = viewModel::resumeNarration,
                                            onStopNarration = viewModel::stopNarration,
                                            onSelectVoice = viewModel::setNarrationPreset,
                                            onChangeSpeed = viewModel::setNarrationSpeed,
                                            onPublishToCommunity = viewModel::publishStoryToCommunity,
                                            onExportPdf = viewModel::exportPdf,
                                            onExportPng = viewModel::exportIllustrationPng,
                                            onExportCoverPng = viewModel::exportCoverPng,
                                            quizState = quizState,
                                            dictionaryState = dictionaryState,
                                            onSetSleepTimer = viewModel::setNarrationSleepTimer,
                                            onCreateContinuation = { story ->
                                                viewModel.prepareContinuation(story)
                                                navigateToTopLevelTab(navController, HistoriasRoutes.CREATE)
                                            },
                                            onStartBatchIllustrate = viewModel::illustrateEntireBook,
                                            onCancelBatchIllustrate = viewModel::cancelBatchIllustration,
                                            onGenerateQuiz = viewModel::generateQuizForStory,
                                            onAnswerQuiz = viewModel::answerQuizQuestion,
                                            onLookupWord = viewModel::lookupMagicWord,
                                            onDismissDictionary = viewModel::dismissMagicDictionary,
                                            onStoryReachedEnd = viewModel::markStoryReadCompleted,
                                            soundCues = activeCues,
                                            playingSoundCueId = playingSoundCueId,
                                            planTier = activeTier,
                                            maxInteractiveSounds = maxSounds,
                                            soundsUiState = soundsUiState,
                                            onAddSoundCue = viewModel::requestAddSoundCue,
                                            onSuggestSoundCues = viewModel::requestSuggestSoundCues,
                                            onPlaySoundCue = viewModel::playSoundCue,
                                            onPreviewSound = viewModel::previewSound,
                                            onStopSoundCue = viewModel::stopSoundCue,
                                            onDeleteSoundCue = { story, cue ->
                                                viewModel.deleteSoundCue(story.id, cue.id)
                                            },
                                            onConfirmSoundAd = {
                                                viewModel.confirmSoundRewardedAd(activity)
                                            },
                                            onDismissSoundAd = viewModel::dismissSoundAdDialog,
                                            parentRecordings = parentRecordings,
                                            parentVoiceState = parentVoiceState,
                                            maxParentRecordings = QuotaAndPlanPolicy.quotaForTier(activeTier, data.planConfig).maxParentRecordings,
                                            onStartParentRecording = viewModel::startParentVoiceRecording,
                                            onStopParentRecording = viewModel::stopAndSaveParentVoiceRecording,
                                            onCancelParentRecording = viewModel::cancelParentVoiceRecording,
                                            onPlayParentRecording = viewModel::playParentVoiceRecording,
                                            onStopParentPlayback = viewModel::stopParentVoicePlayback,
                                            onDeleteParentRecording = viewModel::deleteParentVoiceRecording,
                                            branchState = branchState,
                                            maxBranchesPerStory = QuotaAndPlanPolicy.quotaForTier(activeTier, data.planConfig).maxBranchChoicesPerStory,
                                            onRequestBranchChoices = viewModel::requestBranchChoices,
                                            onSelectStoryBranch = viewModel::selectStoryBranch,
                                            savedAnimations = savedAnimations,
                                            animationUsage = animationUsage,
                                            animationUiState = animationUiState,
                                            chapterAnimationLimit = QuotaAndPlanPolicy.quotaForTier(activeTier, data.planConfig).weeklyChapterAnimationsLimit,
                                            fullStoryAnimationLimit = QuotaAndPlanPolicy.quotaForTier(activeTier, data.planConfig).weeklyFullStoryAnimationsLimit,
                                            onAnimateChapter = viewModel::requestChapterAnimation,
                                            onAnimateFullStory = viewModel::requestFullStoryAnimation,
                                            onPlayAnimation = viewModel::openAnimationPlayer,
                                            onConfirmAnimationAd = {
                                                viewModel.confirmAnimationRewardedAd(activity)
                                            },
                                            onDismissAnimationAd = viewModel::dismissAnimationAdDialog,
                                            onDismissAnimationPlayer = viewModel::dismissAnimationPlayer,
                                            onPlayAnimationSound = viewModel::playAnimationSound,
                                            onOpenPlans = { navController.navigate(HistoriasRoutes.PLANS) }
                                        )
                                    }
                                    composable(HistoriasRoutes.CHARACTER_VAULT) {
                                        BackHandler { navController.popBackStack() }
                                        val activeTier = data.account?.tierEnum ?: PlanTier.FREE
                                        CharacterVaultScreen(
                                            characters = savedCharacters,
                                            planTier = activeTier,
                                            maxCharacters = QuotaAndPlanPolicy.quotaForTier(activeTier, data.planConfig).maxSavedCharacters,
                                            onSaveCharacter = viewModel::saveCharacter,
                                            onDeleteCharacter = viewModel::deleteCharacter,
                                            onUseInNewStory = { character ->
                                                viewModel.applyCharacterToDraft(character)
                                                navigateToTopLevelTab(navController, HistoriasRoutes.CREATE)
                                            },
                                            onOpenPlans = { navController.navigate(HistoriasRoutes.PLANS) },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(HistoriasRoutes.STICKERS) {
                                        BackHandler { navController.popBackStack() }
                                        StickerAlbumScreen(
                                            childName = data.activeChild?.name ?: "Pequeno Leitor",
                                            storiesForChild = data.activeChildStories,
                                            progress = data.activeChildAchievements,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(HistoriasRoutes.COMMUNITY) {
                                        CommunityScreen(
                                            publicStories = data.publicStories,
                                            browsingAllowed = data.account?.allowChildPublicBrowsing != false,
                                            activePublicStory = data.activePublicStory,
                                            activeReaction = data.activeReaction,
                                            isNarrating = narrationState.isPlaying,
                                            onSelectPublicStory = viewModel::selectPublicStory,
                                            onDismissDetail = { viewModel.selectPublicStory("") },
                                            onToggleLike = viewModel::togglePublicLike,
                                            onToggleFavorite = viewModel::togglePublicFavorite,
                                            onRateStory = viewModel::ratePublicStory,
                                            onReportStory = viewModel::reportPublicStory,
                                            onSharePublicStory = viewModel::sharePublicStory,
                                            onListenPublicStory = viewModel::startPublicStoryNarration,
                                            onStopNarration = viewModel::stopNarration,
                                            onUsePromptAsInspiration = { pub ->
                                                viewModel.usePromptAsInspiration(pub)
                                                navigateToTopLevelTab(navController, HistoriasRoutes.CREATE)
                                            }
                                        )
                                    }
                                    composable(HistoriasRoutes.LIBRARY) {
                                        LibraryScreen(
                                            stories = data.stories,
                                            activeChildId = data.activeChild?.id,
                                            onOpenStory = { storyId ->
                                                viewModel.selectStory(storyId)
                                                navController.navigate(HistoriasRoutes.READER)
                                            },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onDeleteStory = viewModel::deleteStory
                                        )
                                    }
                                    composable(HistoriasRoutes.CHILD_PROFILES) {
                                        BackHandler { navController.popBackStack() }
                                        ChildProfilesScreen(
                                            children = data.children,
                                            activeChildId = data.activeChild?.id,
                                            onSelectChild = { id ->
                                                viewModel.selectActiveChild(id)
                                                navController.popBackStack()
                                            },
                                            onAddChild = viewModel::addChildProfile,
                                            onUpdateChild = viewModel::updateChildProfile,
                                            onDeleteChild = viewModel::deleteChildProfile,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(HistoriasRoutes.PLANS) {
                                        BackHandler { navController.popBackStack() }
                                        PlansAndCreditsScreen(
                                            account = data.account,
                                            planConfig = data.planConfig,
                                            transactions = data.transactions,
                                            parentalUnlocked = data.parentalUnlocked,
                                            billingState = billingState,
                                            onRequestUnlock = { showPinModalForPlans = true },
                                            onSubscribePlan = { tier, annual ->
                                                viewModel.purchasePlan(tier, annual, activity)
                                            },
                                            onManageSubscription = { tier ->
                                                viewModel.openSubscriptionManagement(tier, activity)
                                            },
                                            onBuyCreditPack = { pack ->
                                                viewModel.purchaseCreditPack(pack, activity)
                                            },
                                            onRestorePurchases = viewModel::restorePlayPurchases,
                                            onEarnImagesWithAds = viewModel::openEarnExtraImagesDialog,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(HistoriasRoutes.PROFILE) {
                                        ParentalAndAdminScreen(
                                            state = data,
                                            bedtimeDarkMode = bedtimeDarkMode,
                                            readerFontScale = readerFontScale,
                                            adTestModeEnabled = adTestModeEnabled,
                                            isTestingAd = draft.isShowingAd,
                                            onToggleBedtimeMode = onToggleBedtimeMode,
                                            onChangeReaderFontScale = onChangeReaderFontScale,
                                            onToggleAdTestMode = onToggleAdTestMode,
                                            onTestInterstitialAd = { viewModel.testInterstitialAd(activity) },
                                            onTestRewardedAd = { viewModel.testRewardedAd(activity) },
                                            onOpenAdInspector = { viewModel.openAdInspector(activity) },
                                            onVerifyOrSetPin = viewModel::verifyOrSetParentalPin,
                                            onChangePin = viewModel::changeParentalPin,
                                            onLockParentalArea = viewModel::lockParentalArea,
                                            onUpdateParentalControls = viewModel::updateParentalControls,
                                            onOpenChildProfiles = { navController.navigate(HistoriasRoutes.CHILD_PROFILES) },
                                            onOpenPlans = { navController.navigate(HistoriasRoutes.PLANS) },
                                            onUpdateRemoteLimits = viewModel::updateRemoteLimits,
                                            onModeratePendingStory = viewModel::moderatePendingStory,
                                            onResolveReport = viewModel::resolveReport,
                                            onDeleteAccount = {
                                                viewModel.deleteAccount {
                                                    signOut(credentialManager, scope)
                                                }
                                            },
                                            onSignOut = { signOut(credentialManager, scope) }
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

    if (showPinModalForPlans) {
        ParentalPinDialog(
            isCreating = successData?.account?.parentalPinHash.isNullOrBlank(),
            onDismiss = { showPinModalForPlans = false },
            onSubmit = { pin ->
                if (viewModel.verifyOrSetParentalPin(pin)) {
                    showPinModalForPlans = false
                    true
                } else false
            }
        )
    }

    val overLimitTarget = draft.pendingOverLimitAdPrompt
    if (overLimitTarget != null) {
        OverLimitImageAdsDialog(
            target = overLimitTarget,
            planTier = successData?.account?.tierEnum ?: PlanTier.FREE,
            isShowingAd = draft.isShowingAd,
            progressCurrent = draft.adBatchProgressCurrent,
            progressTotal = draft.adBatchProgressTotal,
            onDismiss = viewModel::dismissOverLimitAdDialog,
            onConfirmQuantity = { qty ->
                viewModel.unlockExtraImagesWithAds(qty, activity)
            }
        )
    }
}
