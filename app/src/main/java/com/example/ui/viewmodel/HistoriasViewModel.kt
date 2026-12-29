package com.example.ui.viewmodel

import android.app.Activity
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AnimationDirectorAi
import com.example.data.firebase.FirebaseAccountRepository
import com.example.data.preferences.ReadingAchievementsRepository
import com.example.data.preferences.StoryAnimationRepository
import com.example.domain.model.AccountTransaction
import com.example.domain.model.AgeGroup
import com.example.domain.model.AnimationQuotaCheck
import com.example.domain.model.CharacterVaultQuotaCheck
import com.example.domain.model.ChildAchievementProgress
import com.example.domain.model.ChildProfile
import com.example.domain.model.ContentReport
import com.example.domain.model.CreditPack
import com.example.domain.model.ExportPageFormat
import com.example.domain.model.InteractiveSoundType
import com.example.domain.model.MagicWordDefinition
import com.example.domain.model.NarrationVoicePreset
import com.example.domain.model.ParentVoiceQuotaCheck
import com.example.domain.model.ParentVoiceRecording
import com.example.domain.model.PendingAnimationAdAction
import com.example.domain.model.PlanTier
import com.example.domain.model.PublicStory
import com.example.domain.model.RemotePlanConfig
import com.example.domain.model.ReportStatus
import com.example.domain.model.SavedCharacter
import com.example.domain.model.SoundCueQuotaCheck
import com.example.domain.model.Story
import com.example.domain.model.StoryAnimationRecord
import com.example.domain.model.StoryBranchChoice
import com.example.domain.model.StoryBranchQuotaCheck
import com.example.domain.model.StoryGenerationRequest
import com.example.domain.model.StoryGenre
import com.example.domain.model.StoryLength
import com.example.domain.model.StoryQuizResult
import com.example.domain.model.StoryReaction
import com.example.domain.model.StorySoundCue
import com.example.domain.model.UserAccount
import com.example.domain.model.VisualStyle
import com.example.domain.model.WeeklyAnimationUsage
import com.example.domain.service.AccountRepository
import com.example.domain.service.AdDisplayOutcome
import com.example.domain.service.AdMonetizationManager
import com.example.domain.service.AiIllustrationGenerator
import com.example.domain.service.AiStoryGenerator
import com.example.domain.service.BillingPurchaseEvent
import com.example.domain.service.BillingUiSnapshot
import com.example.domain.service.CharacterVaultRepository
import com.example.domain.service.CommunityRepository
import com.example.domain.service.NarrationPlaybackState
import com.example.domain.service.ParentVoiceEngine
import com.example.domain.service.ParentVoicePlaybackState
import com.example.domain.service.ParentVoiceRepository
import com.example.domain.service.PlayBillingService
import com.example.domain.service.QuotaAndPlanPolicy
import com.example.domain.service.QuotaCheckResult
import com.example.domain.service.StoryCompanionAi
import com.example.domain.service.StoryExporter
import com.example.domain.service.StoryNarrator
import com.example.domain.service.StoryRepository
import com.example.domain.service.StorySoundCuesRepository
import com.example.domain.service.StorySoundPlayer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface OverLimitAdTarget {
    val isFromOverLimit: Boolean
    data class Chapter(
        val story: Story,
        val chapterIndex: Int,
        val customDirective: String,
        val weeklyLimit: Int
    ) : OverLimitAdTarget {
        override val isFromOverLimit: Boolean = true
    }

    data class Cover(
        val story: Story,
        val customDirective: String,
        val weeklyLimit: Int
    ) : OverLimitAdTarget {
        override val isFromOverLimit: Boolean = true
    }

    data object CreditsOnly : OverLimitAdTarget {
        override val isFromOverLimit: Boolean = false
    }
}

data class StoryDraftUiState(
    val prompt: String = "",
    val ageGroup: AgeGroup = AgeGroup.AGE_6_8,
    val genre: StoryGenre = StoryGenre.FANTASIA,
    val length: StoryLength = StoryLength.SHORT,
    val visualStyle: VisualStyle = VisualStyle.STORYBOOK_2D,
    val characterNames: String = "",
    val traits: String = "",
    val setting: String = "",
    val moralTheme: String = "",
    val isGeneratingStory: Boolean = false,
    val isGeneratingIdea: Boolean = false,
    val isRegeneratingStory: Boolean = false,
    val regeneratingChapter: Int? = null,
    val streamingChars: Int = 0,
    val generatingImageChapter: Int? = null,
    val isGeneratingCover: Boolean = false,
    val lastVisualGuide: String = "",
    val pendingAdRewardChapter: Int? = null,
    val pendingAdRewardCover: Boolean = false,
    val pendingAdStoryId: String? = null,
    val pendingAdCustomDirective: String = "",
    val pendingOverLimitAdPrompt: OverLimitAdTarget? = null,
    val isShowingAd: Boolean = false,
    val adBatchProgressCurrent: Int = 0,
    val adBatchProgressTotal: Int = 0,
    val continuationFromStoryTitle: String? = null,
    val continuationContextSummary: String? = null,
    val isBatchIllustrating: Boolean = false,
    val batchIllustrateCurrent: Int = 0,
    val batchIllustrateTotal: Int = 0,
    val batchIllustrateLabel: String = "",
    val batchIllustrateFailedCount: Int = 0
)

data class StoryQuizUiState(
    val storyId: String? = null,
    val isLoading: Boolean = false,
    val quiz: StoryQuizResult? = null,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val errorMessage: String? = null
) {
    val isCompleted: Boolean
        get() = quiz != null && quiz.questions.isNotEmpty() && selectedAnswers.size >= quiz.questions.size
    val correctCount: Int
        get() = quiz?.questions?.withIndex()?.count { (idx, q) -> selectedAnswers[idx] == q.correctIndex } ?: 0
}

data class MagicDictionaryUiState(
    val isVisible: Boolean = false,
    val queryWord: String = "",
    val isLoading: Boolean = false,
    val definition: MagicWordDefinition? = null,
    val errorMessage: String? = null
)

sealed interface PendingSoundAdAction {
    data class AddCue(
        val story: Story,
        val cue: StorySoundCue,
        val limit: Int
    ) : PendingSoundAdAction

    data class SuggestWithAi(
        val story: Story,
        val maxToAdd: Int,
        val limit: Int
    ) : PendingSoundAdAction
}

data class InteractiveSoundsUiState(
    val isSuggesting: Boolean = false,
    val pendingAdAction: PendingSoundAdAction? = null,
    val isShowingAd: Boolean = false
)

data class StoryBranchUiState(
    val storyId: String? = null,
    val isLoadingChoices: Boolean = false,
    val isGeneratingChapter: Boolean = false,
    val choices: List<StoryBranchChoice> = emptyList(),
    val branchesAddedByStory: Map<String, Int> = emptyMap(),
    val errorMessage: String? = null
)

data class StoryAnimationUiState(
    val isGeneratingChapter: Int? = null,
    val isGeneratingFullStory: Boolean = false,
    val pendingAdAction: PendingAnimationAdAction? = null,
    val isShowingAd: Boolean = false,
    val activeRecord: StoryAnimationRecord? = null
)

data class HistoriasMainUiState(
    val account: UserAccount? = null,
    val children: List<ChildProfile> = emptyList(),
    val stories: List<Story> = emptyList(),
    val transactions: List<AccountTransaction> = emptyList(),
    val publicStories: List<PublicStory> = emptyList(),
    val pendingModerationStories: List<PublicStory> = emptyList(),
    val reports: List<ContentReport> = emptyList(),
    val planConfig: RemotePlanConfig = RemotePlanConfig(),
    val achievementProgressByChild: Map<String, ChildAchievementProgress> = emptyMap(),
    val activeStoryId: String? = null,
    val activePublicStoryId: String? = null,
    val activeReaction: StoryReaction? = null,
    val parentalUnlocked: Boolean = false,
    val isAdmin: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null
) {
    val activeChild: ChildProfile?
        get() = children.firstOrNull { it.id == account?.activeChildId } ?: children.firstOrNull()

    val activeChildKey: String
        get() = activeChild?.id?.takeIf { it.isNotBlank() } ?: "default_child"

    val activeChildStories: List<Story>
        get() = if (activeChild == null) stories
        else stories.filter { it.childId == activeChild?.id || it.childId.isBlank() }

    val activeChildAchievements: ChildAchievementProgress
        get() = achievementProgressByChild[activeChildKey] ?: ChildAchievementProgress()

    val activeStory: Story?
        get() = stories.firstOrNull { it.id == activeStoryId } ?: stories.firstOrNull()

    val activePublicStory: PublicStory?
        get() = publicStories.firstOrNull { it.id == activePublicStoryId }
}

class HistoriasViewModel(
    private val currentUserId: String,
    private val currentDisplayName: String,
    private val currentEmail: String,
    private val accountRepo: AccountRepository,
    private val storyRepo: StoryRepository,
    private val communityRepo: CommunityRepository,
    private val storyAi: AiStoryGenerator,
    private val illustrationAi: AiIllustrationGenerator,
    private val exporter: StoryExporter,
    private val narrator: StoryNarrator,
    private val adManager: AdMonetizationManager,
    private val billingService: PlayBillingService,
    initialPreferredAgeGroup: AgeGroup = AgeGroup.AGE_6_8,
    private val companionAi: StoryCompanionAi? = null,
    private val achievementsRepo: ReadingAchievementsRepository? = null,
    private val soundCuesRepo: StorySoundCuesRepository? = null,
    private val soundPlayer: StorySoundPlayer? = null,
    private val parentVoiceRepo: ParentVoiceRepository? = null,
    private val parentVoiceEngine: ParentVoiceEngine? = null,
    private val characterVaultRepo: CharacterVaultRepository? = null,
    private val animationDirector: AnimationDirectorAi? = null,
    private val animationRepo: StoryAnimationRepository? = null
) : ViewModel() {

    companion object {
        private const val TAG = "HistoriasVM"
        private const val ADMIN_EMAIL = "guilhermemedeiros119@gmail.com"
    }

    private val isAdminUser = currentEmail.equals(ADMIN_EMAIL, ignoreCase = true)

    @Volatile
    private var explicitRestoreRequested = false

    private val _selectedStoryId = MutableStateFlow<String?>(null)
    private val _selectedPublicStoryId = MutableStateFlow<String?>(null)
    private val _activeReaction = MutableStateFlow<StoryReaction?>(null)
    private val _parentalUnlocked = MutableStateFlow(false)
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val _draft = MutableStateFlow(StoryDraftUiState(ageGroup = initialPreferredAgeGroup))
    val draft: StateFlow<StoryDraftUiState> = _draft.asStateFlow()

    private val _quizState = MutableStateFlow(StoryQuizUiState())
    val quizState: StateFlow<StoryQuizUiState> = _quizState.asStateFlow()

    private val _dictionaryState = MutableStateFlow(MagicDictionaryUiState())
    val dictionaryState: StateFlow<MagicDictionaryUiState> = _dictionaryState.asStateFlow()

    private val _soundsUiState = MutableStateFlow(InteractiveSoundsUiState())
    val soundsUiState: StateFlow<InteractiveSoundsUiState> = _soundsUiState.asStateFlow()

    private val _inMemorySoundCues = MutableStateFlow<Map<String, List<StorySoundCue>>>(emptyMap())
    val soundCuesByStory: StateFlow<Map<String, List<StorySoundCue>>> =
        (soundCuesRepo?.allSoundCues ?: _inMemorySoundCues)
            .safeToResult(emptyMap())
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = emptyMap()
            )

    private val _fallbackPlayingCueId = MutableStateFlow<String?>(null)
    val playingSoundCueId: StateFlow<String?> = soundPlayer?.playingCueId ?: _fallbackPlayingCueId.asStateFlow()

    private val _inMemoryParentRecordings = MutableStateFlow<Map<String, ParentVoiceRecording>>(emptyMap())
    val parentRecordings: StateFlow<Map<String, ParentVoiceRecording>> =
        (parentVoiceRepo?.allRecordings ?: _inMemoryParentRecordings)
            .safeToResult(emptyMap())
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = emptyMap()
            )

    private val _fallbackParentVoiceState = MutableStateFlow(ParentVoicePlaybackState())
    val parentVoiceState: StateFlow<ParentVoicePlaybackState> =
        parentVoiceEngine?.state ?: _fallbackParentVoiceState.asStateFlow()

    private val _branchState = MutableStateFlow(StoryBranchUiState())
    val branchState: StateFlow<StoryBranchUiState> = _branchState.asStateFlow()

    private val _inMemoryCharacters = MutableStateFlow<List<SavedCharacter>>(emptyList())
    val savedCharacters: StateFlow<List<SavedCharacter>> =
        (characterVaultRepo?.characters ?: _inMemoryCharacters)
            .safeToResult(emptyList())
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = emptyList()
            )

    private val _inMemoryAnimations = MutableStateFlow<Map<String, StoryAnimationRecord>>(emptyMap())
    val savedAnimations: StateFlow<Map<String, StoryAnimationRecord>> =
        (animationRepo?.animations ?: _inMemoryAnimations)
            .safeToResult(emptyMap())
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = emptyMap()
            )

    private val _inMemoryAnimationUsage = MutableStateFlow(WeeklyAnimationUsage())
    val animationUsage: StateFlow<WeeklyAnimationUsage> =
        (animationRepo?.weeklyUsage ?: _inMemoryAnimationUsage)
            .safeToResult(WeeklyAnimationUsage())
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = WeeklyAnimationUsage()
            )

    private val _animationUiState = MutableStateFlow(StoryAnimationUiState())
    val animationUiState: StateFlow<StoryAnimationUiState> = _animationUiState.asStateFlow()

    private var narratingStoryId: String? = null
    private var lastAutoPlayedSoundKey: String? = null

    private val quizCache = mutableMapOf<String, StoryQuizResult>()
    private val dictionaryCache = mutableMapOf<String, MagicWordDefinition>()
    private var batchIllustrationJob: Job? = null

    val narrationState: StateFlow<NarrationPlaybackState> = narrator.state
    val billingState: StateFlow<BillingUiSnapshot> = billingService.state

    private fun <T> Flow<T>.safeToResult(default: T): Flow<T> = this.catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        Log.w(TAG, "Stream error: ${(fsError ?: error).message}", fsError ?: error)
        _errorMessage.value = (fsError ?: error).localizedMessage ?: "Erro ao sincronizar dados."
        emit(default)
    }

    private val coreStreams = combine(
        accountRepo.observeAccount(currentUserId).safeToResult(null),
        accountRepo.observeChildren(currentUserId).safeToResult(emptyList()),
        storyRepo.observeStories(currentUserId).safeToResult(emptyList()),
        accountRepo.observeTransactions(currentUserId).safeToResult(emptyList()),
        accountRepo.observeRemotePlanConfig().safeToResult(RemotePlanConfig())
    ) { account, children, stories, transactions, config ->
        CoreDataBundle(account, children, stories, transactions, config)
    }

    private val publicFeedsBundle = combine(
        communityRepo.observeApprovedPublicStories().safeToResult(emptyList()),
        communityRepo.observePendingModerationStories(isAdminUser).safeToResult(emptyList()),
        communityRepo.observeReports(currentUserId, isAdminUser).safeToResult(emptyList())
    ) { approved, pending, reports ->
        Triple(approved, pending, reports)
    }

    private val communityStreams = combine(
        publicFeedsBundle,
        _selectedStoryId,
        _selectedPublicStoryId,
        _activeReaction
    ) { feeds, storyId, pubId, reaction ->
        CommunityDataBundle(
            publicStories = feeds.first,
            pendingModerationStories = feeds.second,
            reports = feeds.third,
            activeStoryId = storyId,
            activePublicStoryId = pubId,
            activeReaction = reaction
        )
    }

    private val achievementsStream: Flow<Map<String, ChildAchievementProgress>> =
        (achievementsRepo?.allProgress ?: flowOf(emptyMap())).safeToResult(emptyMap())

    private val metaFlagsStream = combine(
        _parentalUnlocked,
        _snackbarMessage,
        _errorMessage,
        achievementsStream
    ) { unlocked, snackbar, err, achievements ->
        MetaFlagsBundle(unlocked, snackbar, err, achievements)
    }

    val uiState: StateFlow<UiState<HistoriasMainUiState>> = combine(
        coreStreams,
        communityStreams,
        metaFlagsStream
    ) { core, comm, meta ->
        UiState.Success(
            HistoriasMainUiState(
                account = core.account,
                children = core.children,
                stories = core.stories,
                transactions = core.transactions,
                publicStories = comm.publicStories,
                pendingModerationStories = comm.pendingModerationStories,
                reports = comm.reports,
                planConfig = core.config,
                achievementProgressByChild = meta.achievements,
                activeStoryId = comm.activeStoryId,
                activePublicStoryId = comm.activePublicStoryId,
                activeReaction = comm.activeReaction,
                parentalUnlocked = meta.unlocked,
                isAdmin = isAdminUser,
                snackbarMessage = meta.snackbar,
                errorMessage = meta.error
            )
        ) as UiState<HistoriasMainUiState>
    }.catch { error ->
        if (error is CancellationException) throw error
        emit(UiState.Error(error.localizedMessage ?: "Erro inesperado ao carregar aplicativo."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    init {
        adManager.warmUp()
        billingService.startConnection(currentUserId)
        viewModelScope.launch {
            accountRepo.ensureAccountInitialized(currentUserId, currentDisplayName, currentEmail)
                .onFailure { e -> _errorMessage.value = e.localizedMessage }
        }
        viewModelScope.launch {
            billingService.events.collect { event ->
                when (event) {
                    is BillingPurchaseEvent.SubscriptionActivated -> {
                        explicitRestoreRequested = false
                        accountRepo.changePlanTier(
                            userId = currentUserId,
                            newTier = event.tier,
                            annualBilling = event.annualBilling,
                            purchaseToken = event.purchaseToken
                        ).onSuccess {
                            _snackbarMessage.value = "Assinatura ${event.tier.displayName} ativa na Google Play!"
                        }.onFailure { _errorMessage.value = it.localizedMessage }
                    }
                    is BillingPurchaseEvent.CreditPackPurchased -> {
                        accountRepo.purchaseCreditPack(
                            userId = currentUserId,
                            credits = event.credits,
                            priceBrl = event.priceBrl,
                            title = event.title,
                            purchaseToken = event.purchaseToken
                        ).onSuccess {
                            _snackbarMessage.value = "+${event.credits} créditos liberados pela Google Play!"
                        }.onFailure { _errorMessage.value = it.localizedMessage }
                    }
                    BillingPurchaseEvent.NoActiveSubscription -> {
                        if (explicitRestoreRequested) {
                            explicitRestoreRequested = false
                            val currentTier = (uiState.value as? UiState.Success)?.data?.account?.tierEnum
                            if (currentTier != null && currentTier != PlanTier.FREE) {
                                accountRepo.changePlanTier(currentUserId, PlanTier.FREE, false)
                                    .onSuccess {
                                        _snackbarMessage.value =
                                            "Nenhuma assinatura ativa encontrada na Google Play. Conta retornada ao Plano Gratuito."
                                    }
                                    .onFailure { _errorMessage.value = it.localizedMessage }
                            } else {
                                _snackbarMessage.value = "Compras verificadas na Google Play."
                            }
                        }
                    }
                    is BillingPurchaseEvent.Pending -> {
                        _snackbarMessage.value = event.message
                    }
                    is BillingPurchaseEvent.Error -> {
                        explicitRestoreRequested = false
                        _errorMessage.value = event.message
                    }
                }
            }
        }
        viewModelScope.launch {
            narrator.state.collect { playback ->
                if (!playback.isPlaying) {
                    if (!playback.isPaused) {
                        lastAutoPlayedSoundKey = null
                    }
                    return@collect
                }
                val storyId = narratingStoryId ?: return@collect
                val momentKey = "$storyId:${playback.currentChapterIndex}:${playback.currentSentenceIndex}"
                if (momentKey == lastAutoPlayedSoundKey) return@collect
                val cue = soundCuesByStory.value[storyId].orEmpty().firstOrNull {
                    it.chapterIndex == playback.currentChapterIndex &&
                        it.sentenceIndex == playback.currentSentenceIndex
                }
                if (cue != null) {
                    lastAutoPlayedSoundKey = momentKey
                    soundPlayer?.playSound(cue.soundType, cue.id)
                }
            }
        }
    }

    fun clearMessages() {
        _snackbarMessage.value = null
        _errorMessage.value = null
    }

    fun setAdTestMode(enabled: Boolean) {
        adManager.setTestAdsEnabled(enabled)
    }

    fun testInterstitialAd(activity: Activity?) {
        viewModelScope.launch {
            _draft.update { it.copy(isShowingAd = true) }
            val outcome = adManager.showStoryCreationInterstitial(activity)
            _draft.update { it.copy(isShowingAd = false) }
            when (outcome) {
                AdDisplayOutcome.Completed -> {
                    _snackbarMessage.value = "Anúncio intersticial exibido com sucesso!"
                }
                AdDisplayOutcome.DismissedBeforeReward -> {
                    _snackbarMessage.value = "Anúncio intersticial fechado."
                }
                is AdDisplayOutcome.Unavailable -> {
                    _errorMessage.value = outcome.reason
                }
            }
        }
    }

    fun testRewardedAd(activity: Activity?) {
        viewModelScope.launch {
            _draft.update { it.copy(isShowingAd = true) }
            val outcome = adManager.showRewardedAd(activity)
            _draft.update { it.copy(isShowingAd = false) }
            when (outcome) {
                AdDisplayOutcome.Completed -> {
                    _snackbarMessage.value = "Anúncio premiado concluído! Recompensa validada (teste)."
                }
                AdDisplayOutcome.DismissedBeforeReward -> {
                    _snackbarMessage.value = "Anúncio fechado antes do fim da recompensa."
                }
                is AdDisplayOutcome.Unavailable -> {
                    _errorMessage.value = outcome.reason
                }
            }
        }
    }

    fun openAdInspector(activity: Activity?) {
        adManager.openAdInspector(activity) { msg ->
            _snackbarMessage.value = msg
        }
    }

    fun updateDraft(transform: (StoryDraftUiState) -> StoryDraftUiState) {
        _draft.update(transform)
    }

    fun selectActiveChild(childId: String) {
        viewModelScope.launch {
            accountRepo.updateActiveChild(currentUserId, childId)
                .onSuccess {
                    val child = (uiState.value as? UiState.Success)?.data?.children?.firstOrNull { it.id == childId }
                    if (child != null) {
                        _draft.update { it.copy(ageGroup = child.ageGroupEnum) }
                    }
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun addChildProfile(name: String, ageGroup: AgeGroup, avatarColor: String, favoriteGenre: String) {
        viewModelScope.launch {
            accountRepo.addChildProfile(currentUserId, name, ageGroup.name, avatarColor, favoriteGenre)
                .onSuccess { _snackbarMessage.value = "Perfil de $name adicionado!" }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun updateChildProfile(child: ChildProfile) {
        viewModelScope.launch {
            accountRepo.updateChildProfile(currentUserId, child)
                .onSuccess { _snackbarMessage.value = "Perfil de ${child.name} atualizado!" }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun deleteChildProfile(childId: String) {
        viewModelScope.launch {
            accountRepo.deleteChildProfile(currentUserId, childId)
                .onSuccess { _snackbarMessage.value = "Perfil infantil removido." }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun generateRandomIdea() {
        viewModelScope.launch {
            _draft.update { it.copy(isGeneratingIdea = true) }
            storyAi.generateRandomPrompt()
                .onSuccess { idea ->
                    _draft.update { it.copy(prompt = idea, isGeneratingIdea = false) }
                }
                .onFailure { e ->
                    _draft.update { it.copy(isGeneratingIdea = false) }
                    _errorMessage.value = e.localizedMessage
                }
        }
    }

    fun generateAndSaveStory(
        activity: Activity? = null,
        adConfirmed: Boolean = false,
        onStoryCreated: (String) -> Unit
    ) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val account = currentData.account ?: return
        val draftState = _draft.value

        when (val check = QuotaAndPlanPolicy.canCreateStory(account, currentData.planConfig, adConfirmed)) {
            is QuotaCheckResult.Denied -> {
                _errorMessage.value = check.message
                return
            }
            QuotaCheckResult.NeedsStoryAd -> {
                viewModelScope.launch {
                    _draft.update { it.copy(isShowingAd = true) }
                    val outcome = adManager.showStoryCreationInterstitial(activity)
                    _draft.update { it.copy(isShowingAd = false) }
                    when (outcome) {
                        AdDisplayOutcome.Completed -> {
                            executeStoryGeneration(currentData, draftState, onStoryCreated)
                        }
                        AdDisplayOutcome.DismissedBeforeReward -> {
                            _errorMessage.value = "Assista ao anúncio para liberar a criação da história no plano Gratuito."
                        }
                        is AdDisplayOutcome.Unavailable -> {
                            _errorMessage.value = outcome.reason
                        }
                    }
                }
                return
            }
            else -> Unit
        }

        viewModelScope.launch {
            executeStoryGeneration(currentData, draftState, onStoryCreated)
        }
    }

    private suspend fun executeStoryGeneration(
        currentData: HistoriasMainUiState,
        draftState: StoryDraftUiState,
        onStoryCreated: (String) -> Unit
    ) {
        _draft.update { it.copy(isGeneratingStory = true, streamingChars = 0) }
        val request = StoryGenerationRequest(
            prompt = draftState.prompt,
            ageGroup = draftState.ageGroup,
            genre = draftState.genre,
            length = draftState.length,
            visualStyle = draftState.visualStyle,
            characterNames = draftState.characterNames,
            traits = draftState.traits,
            setting = draftState.setting,
            moralTheme = draftState.moralTheme,
            continuationContext = draftState.continuationContextSummary.orEmpty()
        )
        val wasContinuation = draftState.continuationFromStoryTitle != null

        storyAi.generateStory(request) { preview ->
            _draft.update { it.copy(streamingChars = preview.length) }
        }.onSuccess { generated ->
            val story = Story(
                userId = currentUserId,
                childId = currentData.activeChild?.id.orEmpty(),
                title = generated.title,
                summary = generated.summary,
                prompt = draftState.prompt,
                ageGroup = draftState.ageGroup.name,
                genre = draftState.genre.labelPt,
                length = draftState.length.name,
                visualStyle = draftState.visualStyle.labelPt,
                characterNames = draftState.characterNames,
                moralTheme = generated.moralTheme,
                chapters = generated.chapters,
                imagePaths = List(generated.chapters.size) { "" }
            )
            storyRepo.saveStory(currentUserId, story)
                .onSuccess { newId ->
                    accountRepo.recordStoryConsumed(currentUserId)
                    if (wasContinuation) {
                        achievementsRepo?.incrementSequelCreated(currentData.activeChildKey)
                    }
                    _selectedStoryId.value = newId
                    _draft.update {
                        it.copy(
                            isGeneratingStory = false,
                            lastVisualGuide = generated.characterVisualGuide,
                            continuationFromStoryTitle = null,
                            continuationContextSummary = null
                        )
                    }
                    _snackbarMessage.value = if (wasContinuation) {
                        "Continuação '${generated.title}' criada!"
                    } else {
                        "História '${generated.title}' criada!"
                    }
                    onStoryCreated(newId)
                }
                .onFailure { e ->
                    _draft.update { it.copy(isGeneratingStory = false) }
                    _errorMessage.value = e.localizedMessage
                }
        }.onFailure { e ->
            _draft.update { it.copy(isGeneratingStory = false) }
            _errorMessage.value = e.localizedMessage
        }
    }

    fun selectStory(storyId: String) {
        _selectedStoryId.value = storyId
        val story = (uiState.value as? UiState.Success)?.data?.stories?.firstOrNull { it.id == storyId }
        if (story != null) {
            narrator.loadStory(story.chapters)
        }
    }

    fun updateStoryContent(story: Story, newTitle: String, newChapters: List<String>) {
        viewModelScope.launch {
            storyRepo.updateStory(
                currentUserId,
                story.copy(title = newTitle, chapters = newChapters)
            ).onSuccess {
                narrator.loadStory(newChapters)
                _snackbarMessage.value = "Alterações salvas na biblioteca."
            }.onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun regenerateFullStory(
        story: Story,
        adjustmentPrompt: String,
        activity: Activity? = null,
        adConfirmed: Boolean = false
    ) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val account = currentData.account ?: return
        when (val check = QuotaAndPlanPolicy.canCreateStory(account, currentData.planConfig, adConfirmed)) {
            is QuotaCheckResult.Denied -> {
                _errorMessage.value = check.message
                return
            }
            QuotaCheckResult.NeedsStoryAd -> {
                viewModelScope.launch {
                    _draft.update { it.copy(isShowingAd = true) }
                    val outcome = adManager.showStoryCreationInterstitial(activity)
                    _draft.update { it.copy(isShowingAd = false) }
                    when (outcome) {
                        AdDisplayOutcome.Completed -> executeRegenerateFullStory(story, adjustmentPrompt)
                        AdDisplayOutcome.DismissedBeforeReward -> {
                            _errorMessage.value = "Assista ao anúncio para liberar a reescrita no plano Gratuito."
                        }
                        is AdDisplayOutcome.Unavailable -> _errorMessage.value = outcome.reason
                    }
                }
                return
            }
            else -> Unit
        }
        viewModelScope.launch {
            executeRegenerateFullStory(story, adjustmentPrompt)
        }
    }

    private suspend fun executeRegenerateFullStory(story: Story, adjustmentPrompt: String) {
        _draft.update { it.copy(isRegeneratingStory = true, streamingChars = 0) }
        storyAi.regenerateStory(story, adjustmentPrompt) { preview ->
            _draft.update { it.copy(streamingChars = preview.length) }
        }.onSuccess { generated ->
            val updated = story.copy(
                title = generated.title,
                summary = generated.summary,
                moralTheme = generated.moralTheme,
                chapters = generated.chapters,
                imagePaths = List(generated.chapters.size) { idx ->
                    story.imagePaths.getOrNull(idx).orEmpty()
                }
            )
            storyRepo.updateStory(currentUserId, updated)
                .onSuccess {
                    accountRepo.recordStoryConsumed(currentUserId)
                    narrator.loadStory(updated.chapters)
                    _draft.update {
                        it.copy(
                            isRegeneratingStory = false,
                            lastVisualGuide = generated.characterVisualGuide
                        )
                    }
                    _snackbarMessage.value = "História regenerada com sucesso!"
                }
                .onFailure { e ->
                    _draft.update { it.copy(isRegeneratingStory = false) }
                    _errorMessage.value = e.localizedMessage
                }
        }.onFailure { e ->
            _draft.update { it.copy(isRegeneratingStory = false) }
            _errorMessage.value = e.localizedMessage
        }
    }

    fun regenerateSingleChapter(story: Story, chapterIndex: Int, adjustmentPrompt: String) {
        viewModelScope.launch {
            _draft.update { it.copy(regeneratingChapter = chapterIndex) }
            storyAi.regenerateChapter(story, chapterIndex, adjustmentPrompt)
                .onSuccess { newChapterText ->
                    val updatedChapters = story.chapters.toMutableList()
                    if (chapterIndex in updatedChapters.indices) {
                        updatedChapters[chapterIndex] = newChapterText
                    }
                    storyRepo.updateStory(currentUserId, story.copy(chapters = updatedChapters))
                        .onSuccess {
                            narrator.loadStory(updatedChapters)
                            _draft.update { it.copy(regeneratingChapter = null) }
                            _snackbarMessage.value = "Capítulo ${chapterIndex + 1} reescrito!"
                        }
                        .onFailure { e ->
                            _draft.update { it.copy(regeneratingChapter = null) }
                            _errorMessage.value = e.localizedMessage
                        }
                }
                .onFailure { e ->
                    _draft.update { it.copy(regeneratingChapter = null) }
                    _errorMessage.value = e.localizedMessage
                }
        }
    }

    fun toggleFavorite(story: Story) {
        viewModelScope.launch {
            storyRepo.toggleFavorite(currentUserId, story.id, !story.favorite)
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            storyRepo.deleteStory(currentUserId, storyId)
                .onSuccess { _snackbarMessage.value = "História removida." }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun requestIllustrationGeneration(
        story: Story,
        chapterIndex: Int,
        adConfirmed: Boolean = false,
        customDirective: String = ""
    ) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val account = currentData.account ?: return
        val style = story.visualStyleEnum

        when (val check = QuotaAndPlanPolicy.canGenerateImage(account, currentData.planConfig, style, adConfirmed)) {
            is QuotaCheckResult.Denied -> {
                _errorMessage.value = check.message
                return
            }
            is QuotaCheckResult.NeedsOverLimitAds -> {
                _draft.update {
                    it.copy(
                        pendingAdRewardChapter = null,
                        pendingAdRewardCover = false,
                        pendingAdStoryId = null,
                        pendingOverLimitAdPrompt = OverLimitAdTarget.Chapter(
                            story = story,
                            chapterIndex = chapterIndex,
                            customDirective = customDirective,
                            weeklyLimit = check.weeklyLimit
                        )
                    )
                }
                return
            }
            is QuotaCheckResult.NeedsRewardedAd -> {
                _draft.update {
                    it.copy(
                        pendingAdRewardChapter = chapterIndex,
                        pendingAdRewardCover = false,
                        pendingAdStoryId = story.id,
                        pendingAdCustomDirective = customDirective
                    )
                }
                return
            }
            else -> Unit
        }

        val usedExtra = account.extraImageCredits > 0L
        viewModelScope.launch {
            executeChapterIllustrationGeneration(story, chapterIndex, customDirective, usedExtra)
        }
    }

    fun requestCoverGeneration(
        story: Story,
        adConfirmed: Boolean = false,
        customDirective: String = ""
    ) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val account = currentData.account ?: return
        val style = story.visualStyleEnum

        when (val check = QuotaAndPlanPolicy.canGenerateImage(account, currentData.planConfig, style, adConfirmed)) {
            is QuotaCheckResult.Denied -> {
                _errorMessage.value = check.message
                return
            }
            is QuotaCheckResult.NeedsOverLimitAds -> {
                _draft.update {
                    it.copy(
                        pendingAdRewardChapter = null,
                        pendingAdRewardCover = false,
                        pendingAdStoryId = null,
                        pendingOverLimitAdPrompt = OverLimitAdTarget.Cover(
                            story = story,
                            customDirective = customDirective,
                            weeklyLimit = check.weeklyLimit
                        )
                    )
                }
                return
            }
            is QuotaCheckResult.NeedsRewardedAd -> {
                _draft.update {
                    it.copy(
                        pendingAdRewardChapter = null,
                        pendingAdRewardCover = true,
                        pendingAdStoryId = story.id,
                        pendingAdCustomDirective = customDirective
                    )
                }
                return
            }
            else -> Unit
        }

        val usedExtra = account.extraImageCredits > 0L
        viewModelScope.launch {
            executeCoverGeneration(story, customDirective, usedExtra)
        }
    }

    fun confirmSingleRewardedAd(story: Story, activity: Activity?) {
        val draftState = _draft.value
        val isCover = draftState.pendingAdRewardCover
        val chapterIndex = draftState.pendingAdRewardChapter ?: 0
        val directive = draftState.pendingAdCustomDirective

        viewModelScope.launch {
            _draft.update { it.copy(isShowingAd = true) }
            val outcome = adManager.showRewardedAd(activity)
            _draft.update { it.copy(isShowingAd = false) }
            when (outcome) {
                AdDisplayOutcome.Completed -> {
                    if (isCover) {
                        executeCoverGeneration(story, directive, usedExtraCredit = false)
                    } else {
                        executeChapterIllustrationGeneration(story, chapterIndex, directive, usedExtraCredit = false)
                    }
                }
                AdDisplayOutcome.DismissedBeforeReward -> {
                    _errorMessage.value = "Assista ao anúncio até o fim para liberar a ilustração."
                }
                is AdDisplayOutcome.Unavailable -> {
                    _errorMessage.value = outcome.reason
                }
            }
        }
    }

    fun openEarnExtraImagesDialog() {
        _draft.update { it.copy(pendingOverLimitAdPrompt = OverLimitAdTarget.CreditsOnly) }
    }

    fun dismissOverLimitAdDialog() {
        if (_draft.value.isShowingAd) return
        _draft.update {
            it.copy(
                pendingOverLimitAdPrompt = null,
                adBatchProgressCurrent = 0,
                adBatchProgressTotal = 0
            )
        }
    }

    fun unlockExtraImagesWithAds(desiredQuantity: Int, activity: Activity?) {
        val target = _draft.value.pendingOverLimitAdPrompt ?: return
        val safeQty = desiredQuantity.coerceIn(1, 10)
        viewModelScope.launch {
            var earnedCount = 0
            for (step in 1..safeQty) {
                _draft.update {
                    it.copy(
                        isShowingAd = true,
                        adBatchProgressCurrent = step,
                        adBatchProgressTotal = safeQty
                    )
                }
                when (val outcome = adManager.showRewardedAd(activity)) {
                    AdDisplayOutcome.Completed -> {
                        val grantResult = accountRepo.recordRewardedImagePack(currentUserId, 1)
                        if (grantResult.isSuccess) {
                            earnedCount++
                        } else {
                            _errorMessage.value = grantResult.exceptionOrNull()?.localizedMessage
                                ?: "Falha ao creditar recompensa."
                            break
                        }
                    }
                    AdDisplayOutcome.DismissedBeforeReward -> {
                        _errorMessage.value = if (earnedCount > 0) {
                            "Você liberou $earnedCount ilustração(ões) extra(s). Assista aos anúncios restantes quando desejar."
                        } else {
                            "Assista ao anúncio até o fim para ganhar o crédito da ilustração."
                        }
                        break
                    }
                    is AdDisplayOutcome.Unavailable -> {
                        _errorMessage.value = if (earnedCount > 0) {
                            "$earnedCount crédito(s) salvo(s). ${outcome.reason}"
                        } else {
                            outcome.reason
                        }
                        break
                    }
                }
            }

            _draft.update {
                it.copy(
                    isShowingAd = false,
                    adBatchProgressCurrent = 0,
                    adBatchProgressTotal = 0,
                    pendingOverLimitAdPrompt = if (earnedCount > 0) null else it.pendingOverLimitAdPrompt
                )
            }

            if (earnedCount > 0) {
                _snackbarMessage.value = "+$earnedCount ilustração(ões) extra(s) liberada(s)!"
                when (target) {
                    is OverLimitAdTarget.Chapter -> {
                        executeChapterIllustrationGeneration(
                            story = target.story,
                            chapterIndex = target.chapterIndex,
                            customDirective = target.customDirective,
                            usedExtraCredit = true
                        )
                    }
                    is OverLimitAdTarget.Cover -> {
                        executeCoverGeneration(
                            story = target.story,
                            customDirective = target.customDirective,
                            usedExtraCredit = true
                        )
                    }
                    OverLimitAdTarget.CreditsOnly -> Unit
                }
            }
        }
    }

    private suspend fun executeChapterIllustrationGeneration(
        story: Story,
        chapterIndex: Int,
        customDirective: String,
        usedExtraCredit: Boolean
    ) {
        val style = story.visualStyleEnum
        val sceneText = story.chapters.getOrNull(chapterIndex) ?: story.summary
        val guide = _draft.value.lastVisualGuide.ifBlank { story.characterNames }
        val existingPath = story.imagePaths.getOrNull(chapterIndex).orEmpty()

        _draft.update {
            it.copy(
                generatingImageChapter = chapterIndex,
                pendingAdRewardChapter = null,
                pendingAdRewardCover = false,
                pendingAdStoryId = null,
                pendingAdCustomDirective = ""
            )
        }
        illustrationAi.generateIllustration(
            storyId = story.id,
            chapterIndex = chapterIndex,
            scenePrompt = "${story.title}. $sceneText",
            characterGuide = guide,
            style = style,
            customDirective = customDirective,
            existingImagePath = existingPath
        ).onSuccess { savedPath ->
            storyRepo.attachIllustrationPath(currentUserId, story.id, chapterIndex, savedPath)
                .onSuccess {
                    accountRepo.recordImageConsumed(currentUserId, usedExtraCredit)
                    _draft.update { it.copy(generatingImageChapter = null) }
                    _snackbarMessage.value = "Ilustração do capítulo ${chapterIndex + 1} criada!"
                }
                .onFailure { e ->
                    _draft.update { it.copy(generatingImageChapter = null) }
                    _errorMessage.value = e.localizedMessage
                        ?: "A imagem foi gerada, mas não foi possível salvar na história."
                }
        }.onFailure { e ->
            _draft.update { it.copy(generatingImageChapter = null) }
            _errorMessage.value = e.localizedMessage
        }
    }

    private suspend fun executeCoverGeneration(
        story: Story,
        customDirective: String,
        usedExtraCredit: Boolean
    ) {
        val style = story.visualStyleEnum
        val guide = _draft.value.lastVisualGuide.ifBlank { story.characterNames }

        _draft.update {
            it.copy(
                isGeneratingCover = true,
                pendingAdRewardChapter = null,
                pendingAdRewardCover = false,
                pendingAdStoryId = null,
                pendingAdCustomDirective = ""
            )
        }
        illustrationAi.generateCover(
            storyId = story.id,
            title = story.title,
            summary = story.summary,
            characterGuide = guide,
            genre = story.genre,
            ageGroup = story.ageGroupEnum,
            style = style,
            customDirective = customDirective,
            existingCoverPath = story.coverImagePath
        ).onSuccess { savedPath ->
            storyRepo.attachCoverPath(currentUserId, story.id, savedPath)
                .onSuccess {
                    accountRepo.recordImageConsumed(currentUserId, usedExtraCredit)
                    _draft.update { it.copy(isGeneratingCover = false) }
                    _snackbarMessage.value = "Capa personalizada criada para '${story.title}'!"
                }
                .onFailure { e ->
                    _draft.update { it.copy(isGeneratingCover = false) }
                    _errorMessage.value = e.localizedMessage
                        ?: "A capa foi gerada, mas não foi possível salvar na história."
                }
        }.onFailure { e ->
            _draft.update { it.copy(isGeneratingCover = false) }
            _errorMessage.value = e.localizedMessage
        }
    }

    fun dismissAdRewardDialog() {
        _draft.update {
            it.copy(
                pendingAdRewardChapter = null,
                pendingAdRewardCover = false,
                pendingAdStoryId = null,
                pendingAdCustomDirective = ""
            )
        }
    }

    fun startNarration(story: Story, chapterIndex: Int = 0) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val account = currentData.account ?: return
        when (val check = QuotaAndPlanPolicy.canNarrate(account, currentData.planConfig)) {
            is QuotaCheckResult.Denied -> {
                _errorMessage.value = check.message
                return
            }
            else -> Unit
        }
        viewModelScope.launch {
            accountRepo.recordNarrationConsumed(currentUserId)
            achievementsRepo?.incrementNarrationSession(currentData.activeChildKey)
        }
        narratingStoryId = story.id
        lastAutoPlayedSoundKey = null
        narrator.loadStory(story.chapters)
        narrator.playChapter(chapterIndex)
    }

    fun pauseNarration() = narrator.pause()
    fun resumeNarration() = narrator.resume()
    fun stopNarration() {
        narratingStoryId = null
        lastAutoPlayedSoundKey = null
        soundPlayer?.stop()
        narrator.stop()
    }
    fun setNarrationPreset(preset: NarrationVoicePreset) = narrator.setPreset(preset)
    fun setNarrationSpeed(speed: Float) = narrator.setSpeed(speed)
    fun setNarrationSleepTimer(minutes: Int?) = narrator.setSleepTimer(minutes)

    fun previewSound(soundType: InteractiveSoundType) {
        soundPlayer?.playSound(soundType, cueId = "preview_${soundType.name}")
    }

    fun playSoundCue(cue: StorySoundCue) {
        soundPlayer?.playSound(cue.soundType, cue.id)
    }

    fun stopSoundCue() {
        soundPlayer?.stop()
    }

    fun requestAddSoundCue(story: Story, cue: StorySoundCue) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val tier = currentData.account?.tierEnum ?: PlanTier.FREE
        val existing = soundCuesByStory.value[story.id].orEmpty()
        when (val check = QuotaAndPlanPolicy.canAddInteractiveSound(tier, existing.size, currentData.planConfig)) {
            is SoundCueQuotaCheck.LimitReached -> {
                _errorMessage.value = when (tier) {
                    PlanTier.FREE -> "Limite de ${check.limit} sons por história atingido no plano Gratuito. Assine o Premium (até 6) ou Premium Plus (até 12)!"
                    PlanTier.PREMIUM -> "Limite de ${check.limit} sons por história atingido no plano Premium. Faça upgrade para o Premium Plus (até 12 sons)!"
                    PlanTier.PREMIUM_PLUS -> "Limite máximo de ${check.limit} sons por história atingido."
                }
            }
            is SoundCueQuotaCheck.NeedsRewardedAd -> {
                _soundsUiState.update {
                    it.copy(
                        pendingAdAction = PendingSoundAdAction.AddCue(
                            story = story,
                            cue = cue,
                            limit = check.limit
                        )
                    )
                }
            }
            SoundCueQuotaCheck.Allowed -> {
                viewModelScope.launch {
                    persistAddedSoundCue(story.id, cue)
                }
            }
        }
    }

    fun requestSuggestSoundCues(story: Story) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        if (companionAi == null) {
            _errorMessage.value = "Sugestão automática de sons indisponível no momento."
            return
        }
        val tier = currentData.account?.tierEnum ?: PlanTier.FREE
        val existing = soundCuesByStory.value[story.id].orEmpty()
        val limit = QuotaAndPlanPolicy.maxInteractiveSoundsForTier(tier, currentData.planConfig)
        val remaining = limit - existing.size
        if (remaining <= 0) {
            _errorMessage.value = "Esta história já está com todos os $limit sons do plano ${tier.displayName}."
            return
        }
        when (val check = QuotaAndPlanPolicy.canAddInteractiveSound(tier, existing.size, currentData.planConfig)) {
            is SoundCueQuotaCheck.NeedsRewardedAd -> {
                _soundsUiState.update {
                    it.copy(
                        pendingAdAction = PendingSoundAdAction.SuggestWithAi(
                            story = story,
                            maxToAdd = 1,
                            limit = check.limit
                        )
                    )
                }
            }
            is SoundCueQuotaCheck.LimitReached -> {
                _errorMessage.value = "Limite de ${check.limit} sons por história atingido."
            }
            SoundCueQuotaCheck.Allowed -> {
                viewModelScope.launch {
                    executeSuggestSoundCues(story, remaining)
                }
            }
        }
    }

    fun confirmSoundRewardedAd(activity: Activity?) {
        val action = _soundsUiState.value.pendingAdAction ?: return
        viewModelScope.launch {
            _soundsUiState.update { it.copy(isShowingAd = true) }
            val outcome = adManager.showRewardedAd(activity)
            _soundsUiState.update { it.copy(isShowingAd = false) }
            when (outcome) {
                AdDisplayOutcome.Completed -> {
                    _soundsUiState.update { it.copy(pendingAdAction = null) }
                    when (action) {
                        is PendingSoundAdAction.AddCue -> {
                            persistAddedSoundCue(action.story.id, action.cue)
                        }
                        is PendingSoundAdAction.SuggestWithAi -> {
                            executeSuggestSoundCues(action.story, action.maxToAdd)
                        }
                    }
                }
                AdDisplayOutcome.DismissedBeforeReward -> {
                    _errorMessage.value = "Assista ao anúncio até o fim para liberar o som interativo."
                }
                is AdDisplayOutcome.Unavailable -> {
                    _errorMessage.value = outcome.reason
                }
            }
        }
    }

    fun dismissSoundAdDialog() {
        if (_soundsUiState.value.isShowingAd) return
        _soundsUiState.update { it.copy(pendingAdAction = null) }
    }

    fun deleteSoundCue(storyId: String, cueId: String) {
        if (playingSoundCueId.value == cueId) {
            soundPlayer?.stop()
        }
        viewModelScope.launch {
            if (soundCuesRepo != null) {
                soundCuesRepo.deleteCue(storyId, cueId)
            } else {
                _inMemorySoundCues.update { map ->
                    val updated = map[storyId].orEmpty().filterNot { it.id == cueId }
                    if (updated.isEmpty()) map - storyId else map + (storyId to updated)
                }
            }
            _snackbarMessage.value = "Som removido da história."
        }
    }

    fun clearSoundCues(storyId: String) {
        soundPlayer?.stop()
        viewModelScope.launch {
            if (soundCuesRepo != null) {
                soundCuesRepo.clearForStory(storyId)
            } else {
                _inMemorySoundCues.update { it - storyId }
            }
            _snackbarMessage.value = "Todos os sons desta história foram removidos."
        }
    }

    private suspend fun persistAddedSoundCue(storyId: String, cue: StorySoundCue) {
        if (soundCuesRepo != null) {
            soundCuesRepo.addCue(cue)
        } else {
            _inMemorySoundCues.update { map ->
                val list = (map[storyId].orEmpty() + cue)
                    .sortedWith(compareBy({ it.chapterIndex }, { it.sentenceIndex }, { it.id }))
                map + (storyId to list)
            }
        }
        soundPlayer?.playSound(cue.soundType, cue.id)
        _snackbarMessage.value = "Som '${cue.label}' adicionado ao capítulo ${cue.chapterIndex + 1}!"
    }

    private suspend fun executeSuggestSoundCues(story: Story, maxToAdd: Int) {
        val service = companionAi ?: return
        _soundsUiState.update { it.copy(isSuggesting = true) }
        val existing = soundCuesByStory.value[story.id].orEmpty()
        service.suggestInteractiveSounds(story, maxToAdd)
            .onSuccess { suggested ->
                val existingMoments = existing.map { it.chapterIndex to it.sentenceIndex }.toSet()
                val fresh = suggested
                    .filterNot { (it.chapterIndex to it.sentenceIndex) in existingMoments }
                    .take(maxToAdd)
                if (fresh.isEmpty()) {
                    _snackbarMessage.value = "A IA não encontrou novos momentos livres. Tente adicionar manualmente!"
                } else {
                    val merged = (existing + fresh)
                        .sortedWith(compareBy({ it.chapterIndex }, { it.sentenceIndex }, { it.id }))
                    if (soundCuesRepo != null) {
                        soundCuesRepo.replaceForStory(story.id, merged)
                    } else {
                        _inMemorySoundCues.update { it + (story.id to merged) }
                    }
                    _snackbarMessage.value = if (fresh.size == 1) {
                        "1 som interativo sugerido pela IA!"
                    } else {
                        "${fresh.size} sons interativos adicionados pela IA!"
                    }
                }
            }
            .onFailure { e ->
                _errorMessage.value = e.localizedMessage ?: "Não foi possível sugerir sons agora."
            }
        _soundsUiState.update { it.copy(isSuggesting = false) }
    }

    fun prepareContinuation(story: Story) {
        val genreEnum = StoryGenre.entries.firstOrNull { it.labelPt.equals(story.genre, ignoreCase = true) }
            ?: StoryGenre.AVENTURA
        val endingExcerpt = story.chapters.lastOrNull().orEmpty().take(380)
        val characters = story.characterNames.trim()
        val promptSeed = if (characters.isNotBlank()) {
            "Nova aventura de $characters logo após os acontecimentos de '${story.title}'."
        } else {
            "Continuação direta de '${story.title}', trazendo um novo desafio mágico e positivo."
        }
        _draft.update {
            it.copy(
                prompt = promptSeed,
                ageGroup = story.ageGroupEnum,
                genre = genreEnum,
                length = story.lengthEnum,
                visualStyle = story.visualStyleEnum,
                characterNames = characters,
                moralTheme = story.moralTheme,
                setting = "",
                lastVisualGuide = it.lastVisualGuide.ifBlank { characters },
                continuationFromStoryTitle = story.title,
                continuationContextSummary = buildString {
                    appendLine("Título anterior: ${story.title}")
                    appendLine("Resumo anterior: ${story.summary}")
                    if (characters.isNotBlank()) appendLine("Personagens: $characters")
                    if (endingExcerpt.isNotBlank()) appendLine("Final do episódio anterior: $endingExcerpt")
                }.trim()
            )
        }
    }

    fun clearContinuation() {
        _draft.update {
            it.copy(
                continuationFromStoryTitle = null,
                continuationContextSummary = null
            )
        }
    }

    fun markStoryReadCompleted(story: Story) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        if (story.id.isBlank()) return
        if (story.id in currentData.activeChildAchievements.completedStoryIds) return
        viewModelScope.launch {
            achievementsRepo?.markStoryCompleted(currentData.activeChildKey, story.id)
        }
    }

    fun generateQuizForStory(story: Story, forceRefresh: Boolean = false) {
        val service = companionAi
        if (service == null) {
            _quizState.value = StoryQuizUiState(
                storyId = story.id,
                errorMessage = "Serviço de perguntas indisponível no momento."
            )
            return
        }
        val cached = quizCache[story.id]
        if (!forceRefresh && cached != null) {
            _quizState.value = StoryQuizUiState(
                storyId = story.id,
                quiz = cached,
                selectedAnswers = if (_quizState.value.storyId == story.id) _quizState.value.selectedAnswers else emptyMap()
            )
            return
        }
        viewModelScope.launch {
            _quizState.value = StoryQuizUiState(storyId = story.id, isLoading = true)
            service.generateQuizAndConversation(story)
                .onSuccess { result ->
                    quizCache[story.id] = result
                    _quizState.value = StoryQuizUiState(
                        storyId = story.id,
                        quiz = result
                    )
                }
                .onFailure { e ->
                    _quizState.value = StoryQuizUiState(
                        storyId = story.id,
                        errorMessage = e.localizedMessage ?: "Não foi possível gerar o quiz agora."
                    )
                }
        }
    }

    fun answerQuizQuestion(story: Story, questionIndex: Int, optionIndex: Int) {
        val current = _quizState.value
        if (current.storyId != story.id || current.quiz == null) return
        val updatedAnswers = current.selectedAnswers + (questionIndex to optionIndex)
        val newState = current.copy(selectedAnswers = updatedAnswers)
        _quizState.value = newState
        if (newState.isCompleted) {
            val currentData = (uiState.value as? UiState.Success)?.data
            val childKey = currentData?.activeChildKey ?: "default_child"
            viewModelScope.launch {
                achievementsRepo?.markQuizCompleted(childKey, story.id)
            }
        }
    }

    fun lookupMagicWord(word: String, contextSentence: String, ageGroup: AgeGroup) {
        val cleaned = word.trim { !it.isLetterOrDigit() && it != '-' }
        if (cleaned.isBlank()) return
        val service = companionAi
        if (service == null) {
            _dictionaryState.value = MagicDictionaryUiState(
                isVisible = true,
                queryWord = cleaned,
                errorMessage = "Dicionário Mágico indisponível no momento."
            )
            return
        }
        val cacheKey = "${cleaned.lowercase()}|${ageGroup.name}"
        val cached = dictionaryCache[cacheKey]
        val currentData = (uiState.value as? UiState.Success)?.data
        val childKey = currentData?.activeChildKey ?: "default_child"
        if (cached != null) {
            _dictionaryState.value = MagicDictionaryUiState(
                isVisible = true,
                queryWord = cleaned,
                definition = cached
            )
            viewModelScope.launch {
                achievementsRepo?.recordExploredWord(childKey, cleaned)
            }
            return
        }
        viewModelScope.launch {
            _dictionaryState.value = MagicDictionaryUiState(
                isVisible = true,
                queryWord = cleaned,
                isLoading = true
            )
            service.explainWord(cleaned, contextSentence, ageGroup)
                .onSuccess { definition ->
                    dictionaryCache[cacheKey] = definition
                    achievementsRepo?.recordExploredWord(childKey, cleaned)
                    _dictionaryState.value = MagicDictionaryUiState(
                        isVisible = true,
                        queryWord = cleaned,
                        definition = definition
                    )
                }
                .onFailure { e ->
                    _dictionaryState.value = MagicDictionaryUiState(
                        isVisible = true,
                        queryWord = cleaned,
                        errorMessage = e.localizedMessage ?: "Não foi possível explicar essa palavra."
                    )
                }
        }
    }

    fun dismissMagicDictionary() {
        _dictionaryState.update { it.copy(isVisible = false) }
    }

    fun illustrateEntireBook(
        story: Story,
        includeCover: Boolean = true,
        regenerateExisting: Boolean = false
    ) {
        if (_draft.value.isBatchIllustrating || _draft.value.isGeneratingCover || _draft.value.generatingImageChapter != null) {
            return
        }
        val tasks = buildList {
            if (includeCover && (regenerateExisting || story.coverImagePath.isBlank())) {
                add(-1) // -1 represents cover
            }
            story.chapters.indices.forEach { idx ->
                val hasArt = story.imagePaths.getOrNull(idx).orEmpty().isNotBlank()
                if (regenerateExisting || !hasArt) {
                    add(idx)
                }
            }
        }
        if (tasks.isEmpty()) {
            _snackbarMessage.value = "Este livro já possui todas as ilustrações!"
            return
        }

        batchIllustrationJob?.cancel()
        batchIllustrationJob = viewModelScope.launch {
            var completedCount = 0
            var failedCount = 0
            var lastFailureReason: String? = null
            var stoppedReason: String? = null
            var latestStory = story

            _draft.update {
                it.copy(
                    isBatchIllustrating = true,
                    batchIllustrateCurrent = 0,
                    batchIllustrateTotal = tasks.size,
                    batchIllustrateLabel = "Preparando estúdio...",
                    batchIllustrateFailedCount = 0
                )
            }

            try {
                for ((stepIndex, target) in tasks.withIndex()) {
                    val currentData = (uiState.value as? UiState.Success)?.data ?: break
                    val account = currentData.account ?: break
                    latestStory = currentData.stories.firstOrNull { it.id == story.id } ?: latestStory

                    val check = QuotaAndPlanPolicy.canGenerateImage(
                        account = account,
                        config = currentData.planConfig,
                        style = latestStory.visualStyleEnum,
                        adConfirmed = false
                    )
                    when (check) {
                        is QuotaCheckResult.Denied -> {
                            stoppedReason = check.message
                            break
                        }
                        is QuotaCheckResult.NeedsOverLimitAds -> {
                            stoppedReason = "Limite semanal atingido após $completedCount arte(s). Use anúncios extras ou créditos para continuar."
                            break
                        }
                        is QuotaCheckResult.NeedsRewardedAd -> {
                            stoppedReason = "No plano Gratuito, libere as demais artes individualmente ou faça upgrade para ilustrar tudo de uma vez."
                            break
                        }
                        else -> Unit
                    }

                    val usedExtra = account.extraImageCredits > 0L
                    val label = if (target == -1) "Desenhando capa..." else "Ilustrando capítulo ${target + 1}..."
                    _draft.update {
                        it.copy(
                            batchIllustrateCurrent = stepIndex + 1,
                            batchIllustrateLabel = label,
                            isGeneratingCover = target == -1,
                            generatingImageChapter = if (target >= 0) target else null
                        )
                    }

                    val guide = _draft.value.lastVisualGuide.ifBlank { latestStory.characterNames }
                    val result = if (target == -1) {
                        illustrationAi.generateCover(
                            storyId = latestStory.id,
                            title = latestStory.title,
                            summary = latestStory.summary,
                            characterGuide = guide,
                            genre = latestStory.genre,
                            ageGroup = latestStory.ageGroupEnum,
                            style = latestStory.visualStyleEnum,
                            existingCoverPath = latestStory.coverImagePath
                        )
                    } else {
                        val sceneText = latestStory.chapters.getOrNull(target) ?: latestStory.summary
                        illustrationAi.generateIllustration(
                            storyId = latestStory.id,
                            chapterIndex = target,
                            scenePrompt = "${latestStory.title}. $sceneText",
                            characterGuide = guide,
                            style = latestStory.visualStyleEnum,
                            existingImagePath = latestStory.imagePaths.getOrNull(target).orEmpty()
                        )
                    }

                    val savedPath = result.getOrNull()
                    if (savedPath != null) {
                        val attachResult = if (target == -1) {
                            storyRepo.attachCoverPath(currentUserId, latestStory.id, savedPath)
                        } else {
                            storyRepo.attachIllustrationPath(currentUserId, latestStory.id, target, savedPath)
                        }
                        if (attachResult.isSuccess) {
                            accountRepo.recordImageConsumed(currentUserId, usedExtra)
                            completedCount++
                        } else {
                            failedCount++
                            lastFailureReason = attachResult.exceptionOrNull()?.localizedMessage
                        }
                    } else {
                        failedCount++
                        lastFailureReason = result.exceptionOrNull()?.localizedMessage
                    }

                    _draft.update { it.copy(batchIllustrateFailedCount = failedCount) }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _draft.update {
                    it.copy(
                        isBatchIllustrating = false,
                        isGeneratingCover = false,
                        generatingImageChapter = null,
                        batchIllustrateLabel = ""
                    )
                }
            }

            when {
                stoppedReason != null -> _errorMessage.value = stoppedReason
                completedCount == 0 && failedCount > 0 && !lastFailureReason.isNullOrBlank() ->
                    _errorMessage.value = lastFailureReason
                failedCount > 0 && !lastFailureReason.isNullOrBlank() ->
                    _snackbarMessage.value = "Lote finalizado: $completedCount/${tasks.size} artes salvas ($failedCount falha(s)). Último erro: $lastFailureReason"
                failedCount > 0 ->
                    _snackbarMessage.value = "Lote finalizado: $completedCount/${tasks.size} artes salvas ($failedCount falha(s))."
                else -> _snackbarMessage.value = "Livro ilustrado! $completedCount arte(s) criada(s) com sucesso!"
            }
        }
    }

    fun cancelBatchIllustration() {
        batchIllustrationJob?.cancel()
        batchIllustrationJob = null
        _draft.update {
            it.copy(
                isBatchIllustrating = false,
                isGeneratingCover = false,
                generatingImageChapter = null,
                batchIllustrateLabel = ""
            )
        }
        _snackbarMessage.value = "Ilustração em sequência cancelada."
    }

    fun exportPdf(story: Story, format: ExportPageFormat, printOptimized: Boolean, shareAfter: Boolean) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val account = currentData.account ?: return
        when (val check = QuotaAndPlanPolicy.canExport(account, currentData.planConfig)) {
            is QuotaCheckResult.Denied -> {
                _errorMessage.value = check.message
                return
            }
            else -> Unit
        }
        viewModelScope.launch {
            exporter.exportStoryPdf(story, format, printOptimized)
                .onSuccess { file ->
                    accountRepo.recordExportConsumed(currentUserId)
                    _snackbarMessage.value = "PDF gerado: ${file.name}"
                    if (shareAfter) {
                        exporter.shareFile(file, "application/pdf", "Compartilhar ${story.title}")
                    }
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun exportIllustrationPng(story: Story, chapterIndex: Int) {
        val path = story.imagePaths.getOrNull(chapterIndex).orEmpty()
        if (path.isBlank()) {
            _errorMessage.value = "Gere uma ilustração para este capítulo primeiro."
            return
        }
        viewModelScope.launch {
            exporter.exportIllustrationPng(story.title, path, chapterIndex)
                .onSuccess { file ->
                    exporter.shareFile(file, "image/png", "Ilustração - ${story.title}")
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun exportCoverPng(story: Story) {
        val path = story.coverImagePath.ifBlank { story.effectiveCoverPath.orEmpty() }
        if (path.isBlank()) {
            _errorMessage.value = "Gere uma capa personalizada primeiro."
            return
        }
        viewModelScope.launch {
            exporter.exportCoverPng(story.title, path)
                .onSuccess { file ->
                    exporter.shareFile(file, "image/png", "Capa - ${story.title}")
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun publishStoryToCommunity(story: Story) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val account = currentData.account ?: return
        if (!account.allowCommunityPublishing) {
            _errorMessage.value = "Publicação na comunidade está desativada no Controle Parental."
            return
        }
        viewModelScope.launch {
            if (story.published && story.publishedStoryId.isNotBlank()) {
                communityRepo.updatePublishedStory(currentUserId, story.publishedStoryId, story)
                    .onSuccess {
                        _snackbarMessage.value = "Versão publicada na comunidade atualizada!"
                    }
                    .onFailure { _errorMessage.value = it.localizedMessage }
            } else {
                val authorAlias = "Família ${account.displayName.substringBefore(' ').ifBlank { "Histór'IA's" }}"
                communityRepo.publishStory(currentUserId, authorAlias, story)
                    .onSuccess {
                        _snackbarMessage.value = "História publicada na comunidade!"
                    }
                    .onFailure { _errorMessage.value = it.localizedMessage }
            }
        }
    }

    fun sharePublicStory(story: PublicStory) {
        val textBody = buildString {
            appendLine(story.title)
            appendLine("Por ${story.authorLabel} • ${story.genre} (${story.ageGroupEnum.labelPt})")
            appendLine()
            appendLine(story.summary)
            appendLine()
            story.chapters.take(2).forEachIndexed { idx, ch ->
                appendLine("Capítulo ${idx + 1}:")
                appendLine(ch)
                appendLine()
            }
            append("Criado no aplicativo Histór'IA's")
        }
        exporter.shareText("História: ${story.title}", textBody)
    }

    fun startPublicStoryNarration(story: PublicStory) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val account = currentData.account ?: return
        when (val check = QuotaAndPlanPolicy.canNarrate(account, currentData.planConfig)) {
            is QuotaCheckResult.Denied -> {
                _errorMessage.value = check.message
                return
            }
            else -> Unit
        }
        viewModelScope.launch {
            accountRepo.recordNarrationConsumed(currentUserId)
            achievementsRepo?.incrementNarrationSession(currentData.activeChildKey)
        }
        narrator.loadStory(story.chapters)
        narrator.playChapter(0)
    }

    fun selectPublicStory(publicStoryId: String) {
        _selectedPublicStoryId.value = publicStoryId
        viewModelScope.launch {
            communityRepo.observeUserReaction(publicStoryId, currentUserId)
                .safeToResult(null)
                .collect { reaction ->
                    _activeReaction.value = reaction
                }
        }
    }

    fun togglePublicLike(story: PublicStory, currentlyLiked: Boolean) {
        viewModelScope.launch {
            communityRepo.toggleLike(story.id, currentUserId, currentlyLiked)
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun togglePublicFavorite(story: PublicStory, currentlyFavorited: Boolean) {
        viewModelScope.launch {
            communityRepo.toggleCommunityFavorite(story.id, currentUserId, currentlyFavorited)
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun ratePublicStory(story: PublicStory, stars: Int) {
        viewModelScope.launch {
            communityRepo.rateStory(story.id, currentUserId, stars)
                .onSuccess { _snackbarMessage.value = "Avaliação registrada!" }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun reportPublicStory(story: PublicStory, reason: String, details: String) {
        viewModelScope.launch {
            communityRepo.reportStory(currentUserId, story, reason, details)
                .onSuccess { _snackbarMessage.value = "Denúncia enviada para moderação." }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun usePromptAsInspiration(publicStory: PublicStory) {
        _draft.update {
            it.copy(
                prompt = publicStory.prompt,
                ageGroup = publicStory.ageGroupEnum,
                visualStyle = VisualStyle.fromLabelOrName(publicStory.visualStyle)
            )
        }
        _snackbarMessage.value = "Prompt carregado! Personalize e crie sua versão."
    }

    fun verifyOrSetParentalPin(pin: String): Boolean {
        val account = (uiState.value as? UiState.Success)?.data?.account ?: return false
        val clean = pin.trim()
        if (clean.length < 4) return false
        val hash = FirebaseAccountRepository.hashPin(clean)
        if (account.parentalPinHash.isBlank()) {
            viewModelScope.launch {
                accountRepo.updateParentalSettings(
                    userId = currentUserId,
                    allowCommunityPublishing = account.allowCommunityPublishing,
                    allowChildPublicBrowsing = account.allowChildPublicBrowsing,
                    lgpdConsentAccepted = account.lgpdConsentAccepted,
                    parentalPinHash = hash
                )
            }
            _parentalUnlocked.value = true
            return true
        }
        val valid = account.parentalPinHash == hash
        if (valid) _parentalUnlocked.value = true
        return valid
    }

    fun changeParentalPin(currentPin: String, newPin: String): Boolean {
        val account = (uiState.value as? UiState.Success)?.data?.account ?: return false
        val cleanCurrent = currentPin.trim()
        val cleanNew = newPin.trim()
        if (cleanNew.length < 4) return false
        if (account.parentalPinHash.isNotBlank() &&
            account.parentalPinHash != FirebaseAccountRepository.hashPin(cleanCurrent)
        ) {
            return false
        }
        val newHash = FirebaseAccountRepository.hashPin(cleanNew)
        viewModelScope.launch {
            accountRepo.updateParentalSettings(
                userId = currentUserId,
                allowCommunityPublishing = account.allowCommunityPublishing,
                allowChildPublicBrowsing = account.allowChildPublicBrowsing,
                lgpdConsentAccepted = account.lgpdConsentAccepted,
                parentalPinHash = newHash
            ).onSuccess {
                _snackbarMessage.value = "PIN parental atualizado!"
            }.onFailure { _errorMessage.value = it.localizedMessage }
        }
        return true
    }

    fun lockParentalArea() {
        _parentalUnlocked.value = false
    }

    fun updateParentalControls(
        allowPublishing: Boolean,
        allowBrowsing: Boolean,
        lgpdConsent: Boolean
    ) {
        viewModelScope.launch {
            accountRepo.updateParentalSettings(
                userId = currentUserId,
                allowCommunityPublishing = allowPublishing,
                allowChildPublicBrowsing = allowBrowsing,
                lgpdConsentAccepted = lgpdConsent,
                parentalPinHash = null
            ).onSuccess {
                _snackbarMessage.value = "Configurações parentais atualizadas."
            }.onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun purchasePlan(tier: PlanTier, annualBilling: Boolean, activity: Activity?) {
        if (tier == PlanTier.FREE) {
            val activeTier = (uiState.value as? UiState.Success)?.data?.account?.tierEnum ?: PlanTier.FREE
            billingService.openSubscriptionManagement(activity, activeTier)
            return
        }
        billingService.launchSubscriptionPurchase(activity, tier, annualBilling, currentUserId)
    }

    fun openSubscriptionManagement(tier: PlanTier, activity: Activity?) {
        billingService.openSubscriptionManagement(activity, tier)
    }

    fun purchaseCreditPack(pack: CreditPack, activity: Activity?) {
        billingService.launchCreditPackPurchase(activity, pack, currentUserId)
    }

    fun restorePlayPurchases() {
        explicitRestoreRequested = true
        billingService.refreshCatalogAndPurchases()
    }

    fun updateRemoteLimits(config: RemotePlanConfig) {
        viewModelScope.launch {
            accountRepo.updateRemotePlanConfig(config)
                .onSuccess { _snackbarMessage.value = "Limites remotos dos planos atualizados!" }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun moderatePendingStory(storyId: String, approve: Boolean) {
        viewModelScope.launch {
            communityRepo.moderatePublicStory(storyId, approve)
                .onSuccess {
                    _snackbarMessage.value = if (approve) "História aprovada na comunidade!" else "História removida da fila."
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun resolveReport(report: ContentReport, removeStory: Boolean) {
        viewModelScope.launch {
            if (removeStory) {
                communityRepo.moderatePublicStory(report.storyId, approve = false)
                communityRepo.resolveReport(report.id, ReportStatus.REMOVED)
            } else {
                communityRepo.resolveReport(report.id, ReportStatus.DISMISSED)
            }
            _snackbarMessage.value = "Ocorrência processada."
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            accountRepo.deleteAccountAndAllData(currentUserId)
                .onSuccess { onDeleted() }
                .onFailure { _errorMessage.value = it.localizedMessage }
        }
    }

    fun startParentVoiceRecording(story: Story, chapterIndex: Int) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val tier = currentData.account?.tierEnum ?: PlanTier.FREE
        val key = "${story.id}_ch$chapterIndex"
        val isReplacing = parentRecordings.value.containsKey(key)
        when (val check = QuotaAndPlanPolicy.canRecordParentVoice(tier, parentRecordings.value.size, isReplacing, currentData.planConfig)) {
            ParentVoiceQuotaCheck.RequiresPaidPlan -> {
                _errorMessage.value = "A Voz dos Pais está disponível nos planos Premium (até 5 gravações) e Premium Plus (ilimitadas)."
                return
            }
            is ParentVoiceQuotaCheck.LimitReached -> {
                _errorMessage.value = "Limite de ${check.limit} gravações atingido no plano ${check.tier.displayName}. Exclua uma antiga ou faça upgrade para Premium Plus!"
                return
            }
            ParentVoiceQuotaCheck.Allowed -> Unit
        }
        narrator.stop()
        parentVoiceEngine?.startRecording(key)
            ?.onFailure { e -> _errorMessage.value = e.localizedMessage ?: "Não foi possível gravar áudio agora." }
    }

    fun stopAndSaveParentVoiceRecording(story: Story, chapterIndex: Int, recordedByLabel: String) {
        val engine = parentVoiceEngine ?: return
        val key = "${story.id}_ch$chapterIndex"
        val previousPath = parentRecordings.value[key]?.filePath
        engine.stopRecording()
            .onSuccess { (path, durationSec) ->
                if (!previousPath.isNullOrBlank() && previousPath != path) {
                    engine.deleteFile(previousPath)
                }
                val rec = ParentVoiceRecording(
                    storyId = story.id,
                    chapterIndex = chapterIndex,
                    filePath = path,
                    durationSec = durationSec.coerceAtLeast(1),
                    recordedByLabel = recordedByLabel.ifBlank { "Mamãe/Papai" }
                )
                viewModelScope.launch {
                    if (parentVoiceRepo != null) {
                        parentVoiceRepo.saveRecording(rec)
                    } else {
                        _inMemoryParentRecordings.update { it + (rec.storageKey to rec) }
                    }
                    _snackbarMessage.value = "Voz de ${rec.recordedByLabel} salva no capítulo ${chapterIndex + 1}!"
                }
            }
            .onFailure { e ->
                _errorMessage.value = e.localizedMessage ?: "Não foi possível salvar a gravação."
            }
    }

    fun cancelParentVoiceRecording() {
        parentVoiceEngine?.cancelRecording()
    }

    fun playParentVoiceRecording(recording: ParentVoiceRecording) {
        narrator.stop()
        parentVoiceEngine?.playRecording(recording.storageKey, recording.filePath)
    }

    fun stopParentVoicePlayback() {
        parentVoiceEngine?.stopPlayback()
    }

    fun deleteParentVoiceRecording(recording: ParentVoiceRecording) {
        if (parentVoiceState.value.playingKey == recording.storageKey) {
            parentVoiceEngine?.stopPlayback()
        }
        parentVoiceEngine?.deleteFile(recording.filePath)
        viewModelScope.launch {
            if (parentVoiceRepo != null) {
                parentVoiceRepo.deleteRecording(recording.storageKey)
            } else {
                _inMemoryParentRecordings.update { it - recording.storageKey }
            }
            _snackbarMessage.value = "Gravação removida."
        }
    }

    fun requestBranchChoices(story: Story, chapterIndex: Int) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        val tier = currentData.account?.tierEnum ?: PlanTier.FREE
        val addedCount = _branchState.value.branchesAddedByStory[story.id] ?: 0
        when (val check = QuotaAndPlanPolicy.canUseStoryBranch(tier, addedCount, currentData.planConfig)) {
            StoryBranchQuotaCheck.RequiresPaidPlan -> {
                _errorMessage.value = "Escolha o Caminho está disponível nos planos Premium (até 3 escolhas/história) e Premium Plus (até 6)."
                return
            }
            is StoryBranchQuotaCheck.LimitReached -> {
                _errorMessage.value = "Limite de ${check.limit} escolhas interativas atingido nesta história no plano ${check.tier.displayName}."
                return
            }
            StoryBranchQuotaCheck.Allowed -> Unit
        }
        val service = companionAi
        if (service == null) {
            _errorMessage.value = "IA de caminhos indisponível no momento."
            return
        }
        viewModelScope.launch {
            _branchState.update {
                it.copy(
                    storyId = story.id,
                    isLoadingChoices = true,
                    choices = emptyList(),
                    errorMessage = null
                )
            }
            service.suggestBranchChoices(story, chapterIndex)
                .onSuccess { options ->
                    _branchState.update {
                        it.copy(
                            storyId = story.id,
                            isLoadingChoices = false,
                            choices = options,
                            errorMessage = if (options.isEmpty()) "A IA não trouxe caminhos agora. Tente de novo." else null
                        )
                    }
                }
                .onFailure { e ->
                    _branchState.update {
                        it.copy(
                            isLoadingChoices = false,
                            errorMessage = e.localizedMessage ?: "Não foi possível gerar os caminhos."
                        )
                    }
                }
        }
    }

    fun selectStoryBranch(
        story: Story,
        choice: StoryBranchChoice,
        onNewChapterReady: (Int) -> Unit
    ) {
        val service = companionAi ?: return
        viewModelScope.launch {
            _branchState.update { it.copy(isGeneratingChapter = true, errorMessage = null) }
            service.generateBranchChapter(story, choice)
                .onSuccess { newChapterText ->
                    val updatedChapters = story.chapters + newChapterText
                    val updatedImages = story.imagePaths + ""
                    val updatedStory = story.copy(
                        chapters = updatedChapters,
                        imagePaths = updatedImages
                    )
                    storyRepo.updateStory(currentUserId, updatedStory)
                        .onSuccess {
                            val newIndex = updatedChapters.lastIndex
                            _branchState.update { st ->
                                val nextCount = (st.branchesAddedByStory[story.id] ?: 0) + 1
                                st.copy(
                                    storyId = story.id,
                                    isGeneratingChapter = false,
                                    choices = emptyList(),
                                    branchesAddedByStory = st.branchesAddedByStory + (story.id to nextCount)
                                )
                            }
                            _snackbarMessage.value = "Novo capítulo criado: '${choice.label}'!"
                            onNewChapterReady(newIndex)
                        }
                        .onFailure { e ->
                            _branchState.update { it.copy(isGeneratingChapter = false) }
                            _errorMessage.value = e.localizedMessage ?: "Erro ao salvar o novo capítulo."
                        }
                }
                .onFailure { e ->
                    _branchState.update {
                        it.copy(
                            isGeneratingChapter = false,
                            errorMessage = e.localizedMessage ?: "Não foi possível escrever o próximo capítulo."
                        )
                    }
                }
        }
    }

    fun clearBranchChoices() {
        _branchState.update { it.copy(choices = emptyList(), errorMessage = null) }
    }

    fun saveCharacter(character: SavedCharacter): Boolean {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return false
        val tier = currentData.account?.tierEnum ?: PlanTier.FREE
        val existing = savedCharacters.value
        val isEditing = existing.any { it.id == character.id }
        if (!isEditing) {
            when (val check = QuotaAndPlanPolicy.canSaveCharacter(tier, existing.size, currentData.planConfig)) {
                is CharacterVaultQuotaCheck.LimitReached -> {
                    _errorMessage.value = when (tier) {
                        PlanTier.FREE -> "Limite de ${check.limit} heróis no Baú do plano Gratuito. Assine Premium (10) ou Premium Plus (30)!"
                        PlanTier.PREMIUM -> "Limite de ${check.limit} heróis no Premium. Faça upgrade para o Premium Plus (até 30)!"
                        PlanTier.PREMIUM_PLUS -> "Limite máximo de ${check.limit} heróis atingido."
                    }
                    return false
                }
                CharacterVaultQuotaCheck.Allowed -> Unit
            }
        }
        viewModelScope.launch {
            if (characterVaultRepo != null) {
                characterVaultRepo.upsertCharacter(character)
            } else {
                _inMemoryCharacters.update { list ->
                    val idx = list.indexOfFirst { it.id == character.id }
                    if (idx >= 0) list.toMutableList().apply { set(idx, character) }
                    else listOf(character) + list
                }
            }
            _snackbarMessage.value = "${character.name} salvo no Baú de Personagens!"
        }
        return true
    }

    fun deleteCharacter(characterId: String) {
        viewModelScope.launch {
            if (characterVaultRepo != null) {
                characterVaultRepo.deleteCharacter(characterId)
            } else {
                _inMemoryCharacters.update { list -> list.filterNot { it.id == characterId } }
            }
            _snackbarMessage.value = "Personagem removido do Baú."
        }
    }

    fun applyCharacterToDraft(character: SavedCharacter) {
        _draft.update { d ->
            val currentNames = d.characterNames.trim()
            val mergedNames = when {
                currentNames.isBlank() -> character.name
                currentNames.contains(character.name, ignoreCase = true) -> currentNames
                else -> "$currentNames, ${character.name}"
            }
            val traitBits = listOfNotNull(
                character.speciesOrRole.takeIf { it.isNotBlank() },
                character.personality.takeIf { it.isNotBlank() },
                character.catchphrase.takeIf { it.isNotBlank() }?.let { "bordão: \"$it\"" }
            ).joinToString(", ")
            val mergedTraits = when {
                d.traits.isBlank() -> traitBits
                traitBits.isBlank() || d.traits.contains(traitBits) -> d.traits
                else -> "${d.traits}; $traitBits"
            }
            val guideBit = character.toPromptSummary()
            val mergedGuide = when {
                d.lastVisualGuide.isBlank() -> guideBit
                d.lastVisualGuide.contains(character.name, ignoreCase = true) -> d.lastVisualGuide
                else -> "${d.lastVisualGuide}; $guideBit"
            }
            d.copy(
                characterNames = mergedNames,
                traits = mergedTraits,
                lastVisualGuide = mergedGuide
            )
        }
        _snackbarMessage.value = "${character.name} adicionado à sua história!"
    }

    fun requestChapterAnimation(story: Story, chapterIndex: Int, regenerate: Boolean = false) {
        val safeIdx = chapterIndex.coerceIn(0, (story.chapters.size - 1).coerceAtLeast(0))
        val key = "${story.id}_ch$safeIdx"
        val existing = savedAnimations.value[key]
        if (!regenerate && existing != null) {
            openAnimationPlayer(existing)
            return
        }
        requestAnimationWithQuota(story, isFullStory = false, chapterIndex = safeIdx, regenerate = regenerate)
    }

    fun requestFullStoryAnimation(story: Story, regenerate: Boolean = false) {
        val key = "${story.id}_full"
        val existing = savedAnimations.value[key]
        if (!regenerate && existing != null) {
            openAnimationPlayer(existing)
            return
        }
        requestAnimationWithQuota(story, isFullStory = true, chapterIndex = -1, regenerate = regenerate)
    }

    private fun requestAnimationWithQuota(
        story: Story,
        isFullStory: Boolean,
        chapterIndex: Int,
        regenerate: Boolean
    ) {
        val data = (uiState.value as? UiState.Success)?.data
        val tier = data?.account?.tierEnum ?: PlanTier.FREE
        val planConfig = data?.planConfig ?: RemotePlanConfig()
        val usage = animationUsage.value
        val used = if (isFullStory) usage.fullStoryAnimationsUsed else usage.chapterAnimationsUsed
        when (
            val check = QuotaAndPlanPolicy.canCreateAnimation(
                tier = tier,
                isFullStory = isFullStory,
                weeklyUsed = used,
                config = planConfig,
                adConfirmed = false
            )
        ) {
            AnimationQuotaCheck.RequiresPaidPlan -> {
                _errorMessage.value = "O Filme Completo da História é exclusivo dos planos Premium e Premium Plus."
            }
            is AnimationQuotaCheck.NeedsRewardedAd -> {
                _animationUiState.update {
                    it.copy(
                        pendingAdAction = PendingAnimationAdAction(
                            story = story,
                            isFullStory = isFullStory,
                            chapterIndex = chapterIndex,
                            isOverLimit = check.isOverLimit,
                            weeklyUsed = check.weeklyUsed,
                            weeklyLimit = check.weeklyLimit,
                            regenerate = regenerate
                        )
                    )
                }
            }
            AnimationQuotaCheck.Allowed -> {
                executeGenerateAnimation(story, isFullStory, chapterIndex)
            }
        }
    }

    fun confirmAnimationRewardedAd(activity: Activity?) {
        val pending = _animationUiState.value.pendingAdAction ?: return
        viewModelScope.launch {
            _animationUiState.update { it.copy(isShowingAd = true) }
            val outcome = adManager.showRewardedAd(activity)
            _animationUiState.update { it.copy(isShowingAd = false) }
            when (outcome) {
                AdDisplayOutcome.Completed -> {
                    _animationUiState.update { it.copy(pendingAdAction = null) }
                    executeGenerateAnimation(pending.story, pending.isFullStory, pending.chapterIndex)
                }
                AdDisplayOutcome.DismissedBeforeReward -> {
                    _errorMessage.value = "Assista ao anúncio até o fim para liberar a mini animação."
                }
                is AdDisplayOutcome.Unavailable -> {
                    _errorMessage.value = outcome.reason
                }
            }
        }
    }

    fun dismissAnimationAdDialog() {
        if (_animationUiState.value.isShowingAd) return
        _animationUiState.update { it.copy(pendingAdAction = null) }
    }

    private fun executeGenerateAnimation(story: Story, isFullStory: Boolean, chapterIndex: Int) {
        val director = animationDirector
        if (director == null) {
            _errorMessage.value = "Diretor de animação indisponível no momento."
            return
        }
        viewModelScope.launch {
            _animationUiState.update {
                it.copy(
                    isGeneratingChapter = if (isFullStory) null else chapterIndex,
                    isGeneratingFullStory = isFullStory
                )
            }
            val scenesResult = if (isFullStory) {
                director.directFullStoryAnimation(story)
            } else {
                director.directChapterAnimation(story, chapterIndex).map { listOf(it) }
            }
            _animationUiState.update {
                it.copy(isGeneratingChapter = null, isGeneratingFullStory = false)
            }
            scenesResult.onSuccess { scenes ->
                val record = StoryAnimationRecord(
                    storyId = story.id,
                    isFullStory = isFullStory,
                    chapterIndex = if (isFullStory) -1 else chapterIndex,
                    scenes = scenes,
                    createdAtEpochMs = System.currentTimeMillis()
                )
                if (animationRepo != null) {
                    animationRepo.saveAnimation(record)
                    animationRepo.recordUsage(isFullStory)
                } else {
                    _inMemoryAnimations.update { it + (record.storageKey to record) }
                    _inMemoryAnimationUsage.update { current ->
                        if (isFullStory) current.copy(fullStoryAnimationsUsed = current.fullStoryAnimationsUsed + 1)
                        else current.copy(chapterAnimationsUsed = current.chapterAnimationsUsed + 1)
                    }
                }
                openAnimationPlayer(record)
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Não foi possível gerar a mini animação."
            }
        }
    }

    fun openAnimationPlayer(record: StoryAnimationRecord) {
        narrator.stop()
        parentVoiceEngine?.stopPlayback()
        _animationUiState.update { it.copy(activeRecord = record) }
    }

    fun dismissAnimationPlayer() {
        soundPlayer?.stop()
        _animationUiState.update { it.copy(activeRecord = null) }
    }

    fun playAnimationSound(soundType: InteractiveSoundType) {
        soundPlayer?.playSound(soundType, cueId = "anim_${soundType.name}")
    }

    fun stopAnimationSound() {
        soundPlayer?.stop()
    }

    override fun onCleared() {
        super.onCleared()
        batchIllustrationJob?.cancel()
        soundPlayer?.release()
        parentVoiceEngine?.release()
        narrator.release()
        billingService.release()
    }

    private data class CoreDataBundle(
        val account: UserAccount?,
        val children: List<ChildProfile>,
        val stories: List<Story>,
        val transactions: List<AccountTransaction>,
        val config: RemotePlanConfig
    )

    private data class CommunityDataBundle(
        val publicStories: List<PublicStory>,
        val pendingModerationStories: List<PublicStory>,
        val reports: List<ContentReport>,
        val activeStoryId: String?,
        val activePublicStoryId: String?,
        val activeReaction: StoryReaction?
    )

    private data class MetaFlagsBundle(
        val unlocked: Boolean,
        val snackbar: String?,
        val error: String?,
        val achievements: Map<String, ChildAchievementProgress>
    )
}
