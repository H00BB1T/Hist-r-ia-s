package com.example.domain.service

import android.app.Activity
import android.graphics.Bitmap
import com.example.domain.model.AccountTransaction
import com.example.domain.model.AgeGroup
import com.example.domain.model.ChildProfile
import com.example.domain.model.ContentReport
import com.example.domain.model.CreditPack
import com.example.domain.model.ExportPageFormat
import com.example.domain.model.GeneratedStoryResult
import com.example.domain.model.InteractiveSoundType
import com.example.domain.model.MagicWordDefinition
import com.example.domain.model.NarrationVoicePreset
import com.example.domain.model.ParentVoiceRecording
import com.example.domain.model.PlanTier
import com.example.domain.model.PublicStory
import com.example.domain.model.RemotePlanConfig
import com.example.domain.model.ReportStatus
import com.example.domain.model.SavedCharacter
import com.example.domain.model.Story
import com.example.domain.model.StoryBranchChoice
import com.example.domain.model.StoryGenerationRequest
import com.example.domain.model.StoryQuizResult
import com.example.domain.model.StoryReaction
import com.example.domain.model.StorySoundCue
import com.example.domain.model.UserAccount
import com.example.domain.model.VisualStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

interface AccountRepository {
    fun observeAccount(userId: String): Flow<UserAccount?>
    fun observeChildren(userId: String): Flow<List<ChildProfile>>
    fun observeTransactions(userId: String): Flow<List<AccountTransaction>>
    fun observeRemotePlanConfig(): Flow<RemotePlanConfig>

    suspend fun ensureAccountInitialized(
        userId: String,
        displayName: String,
        email: String
    ): Result<UserAccount>

    suspend fun updateActiveChild(userId: String, childId: String): Result<Unit>
    suspend fun addChildProfile(
        userId: String,
        name: String,
        ageGroup: String,
        avatarColor: String,
        favoriteGenre: String
    ): Result<String>

    suspend fun updateChildProfile(userId: String, child: ChildProfile): Result<Unit>
    suspend fun deleteChildProfile(userId: String, childId: String): Result<Unit>

    suspend fun updateParentalSettings(
        userId: String,
        allowCommunityPublishing: Boolean,
        allowChildPublicBrowsing: Boolean,
        lgpdConsentAccepted: Boolean,
        parentalPinHash: String?
    ): Result<Unit>

    suspend fun recordStoryConsumed(userId: String): Result<Unit>
    suspend fun recordImageConsumed(userId: String, usedExtraCredit: Boolean): Result<Unit>
    suspend fun recordNarrationConsumed(userId: String): Result<Unit>
    suspend fun recordExportConsumed(userId: String): Result<Unit>

    suspend fun changePlanTier(
        userId: String,
        newTier: PlanTier,
        annualBilling: Boolean,
        purchaseToken: String = ""
    ): Result<Unit>
    suspend fun purchaseCreditPack(
        userId: String,
        credits: Int,
        priceBrl: Double,
        title: String,
        purchaseToken: String = ""
    ): Result<Unit>
    suspend fun recordRewardedImagePack(userId: String, creditsGranted: Int): Result<Unit>
    suspend fun updateRemotePlanConfig(config: RemotePlanConfig): Result<Unit>
    suspend fun deleteAccountAndAllData(userId: String): Result<Unit>
}

interface StoryRepository {
    fun observeStories(userId: String): Flow<List<Story>>
    suspend fun saveStory(userId: String, story: Story): Result<String>
    suspend fun updateStory(userId: String, story: Story): Result<Unit>
    suspend fun toggleFavorite(userId: String, storyId: String, favorite: Boolean): Result<Unit>
    suspend fun attachIllustrationPath(userId: String, storyId: String, chapterIndex: Int, path: String): Result<Unit>
    suspend fun attachCoverPath(userId: String, storyId: String, path: String): Result<Unit>
    suspend fun deleteStory(userId: String, storyId: String): Result<Unit>
}

interface CommunityRepository {
    fun observeApprovedPublicStories(): Flow<List<PublicStory>>
    fun observePendingModerationStories(isAdmin: Boolean): Flow<List<PublicStory>>
    fun observeUserReaction(storyId: String, userId: String): Flow<StoryReaction?>
    fun observeReports(userId: String, isAdmin: Boolean): Flow<List<ContentReport>>

    suspend fun publishStory(userId: String, authorLabel: String, story: Story): Result<String>
    suspend fun updatePublishedStory(userId: String, publicStoryId: String, story: Story): Result<Unit>
    suspend fun toggleLike(storyId: String, userId: String, currentlyLiked: Boolean): Result<Unit>
    suspend fun toggleCommunityFavorite(storyId: String, userId: String, currentlyFavorited: Boolean): Result<Unit>
    suspend fun rateStory(storyId: String, userId: String, stars: Int): Result<Unit>
    suspend fun reportStory(reporterUid: String, story: PublicStory, reason: String, details: String): Result<Unit>
    suspend fun moderatePublicStory(storyId: String, approve: Boolean): Result<Unit>
    suspend fun resolveReport(reportId: String, newStatus: ReportStatus): Result<Unit>
}

interface AiStoryGenerator {
    suspend fun generateStory(
        request: StoryGenerationRequest,
        onStreamingPreview: (String) -> Unit = {}
    ): Result<GeneratedStoryResult>

    suspend fun regenerateStory(
        story: Story,
        adjustmentPrompt: String,
        onStreamingPreview: (String) -> Unit = {}
    ): Result<GeneratedStoryResult>

    suspend fun regenerateChapter(
        story: Story,
        chapterIndex: Int,
        adjustmentPrompt: String
    ): Result<String>

    suspend fun generateRandomPrompt(): Result<String>
}

interface AiIllustrationGenerator {
    suspend fun generateIllustration(
        storyId: String,
        chapterIndex: Int,
        scenePrompt: String,
        characterGuide: String,
        style: VisualStyle,
        customDirective: String = "",
        existingImagePath: String = ""
    ): Result<String> // Returns saved local PNG path

    suspend fun generateCover(
        storyId: String,
        title: String,
        summary: String,
        characterGuide: String,
        genre: String,
        ageGroup: AgeGroup,
        style: VisualStyle,
        customDirective: String = "",
        existingCoverPath: String = ""
    ): Result<String> // Returns saved local PNG cover path
}

interface StoryExporter {
    suspend fun exportStoryPdf(
        story: Story,
        format: ExportPageFormat,
        printOptimized: Boolean
    ): Result<File>

    suspend fun exportIllustrationPng(
        storyTitle: String,
        imagePath: String,
        chapterIndex: Int
    ): Result<File>

    suspend fun exportCoverPng(
        storyTitle: String,
        coverPath: String
    ): Result<File>

    fun shareFile(file: File, mimeType: String, title: String)
    fun shareText(title: String, body: String)
}

interface StoryCompanionAi {
    suspend fun generateQuizAndConversation(story: Story): Result<StoryQuizResult>
    suspend fun explainWord(
        word: String,
        contextSentence: String,
        ageGroup: AgeGroup
    ): Result<MagicWordDefinition>

    suspend fun suggestInteractiveSounds(
        story: Story,
        maxCount: Int
    ): Result<List<StorySoundCue>> = Result.success(emptyList())

    suspend fun suggestBranchChoices(
        story: Story,
        chapterIndex: Int
    ): Result<List<StoryBranchChoice>> = Result.success(emptyList())

    suspend fun generateBranchChapter(
        story: Story,
        choice: StoryBranchChoice
    ): Result<String> = Result.failure(UnsupportedOperationException("Indisponível no momento."))
}

interface StorySoundPlayer {
    val playingCueId: StateFlow<String?>
    fun playSound(soundType: InteractiveSoundType, cueId: String? = null)
    fun stop()
    fun release()
}

interface StorySoundCuesRepository {
    val allSoundCues: Flow<Map<String, List<StorySoundCue>>>
    suspend fun addCue(cue: StorySoundCue)
    suspend fun replaceForStory(storyId: String, cues: List<StorySoundCue>)
    suspend fun deleteCue(storyId: String, cueId: String)
    suspend fun clearForStory(storyId: String)
}

data class ParentVoicePlaybackState(
    val isRecording: Boolean = false,
    val recordingTargetKey: String? = null,
    val recordingSeconds: Int = 0,
    val isPlaying: Boolean = false,
    val playingKey: String? = null,
    val playbackPositionSec: Int = 0,
    val playbackDurationSec: Int = 0,
    val errorMessage: String? = null
)

interface ParentVoiceEngine {
    val state: StateFlow<ParentVoicePlaybackState>
    fun startRecording(storageKey: String): Result<String>
    fun stopRecording(): Result<Pair<String, Int>>
    fun cancelRecording()
    fun playRecording(storageKey: String, filePath: String)
    fun stopPlayback()
    fun deleteFile(filePath: String)
    fun release()
}

interface ParentVoiceRepository {
    val allRecordings: Flow<Map<String, ParentVoiceRecording>>
    suspend fun saveRecording(recording: ParentVoiceRecording)
    suspend fun deleteRecording(storageKey: String)
}

interface CharacterVaultRepository {
    val characters: Flow<List<SavedCharacter>>
    suspend fun upsertCharacter(character: SavedCharacter)
    suspend fun deleteCharacter(characterId: String)
}

data class NarrationPlaybackState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val currentChapterIndex: Int = 0,
    val currentSentenceIndex: Int = 0,
    val activeVoice: NarrationVoicePreset = NarrationVoicePreset.WARM_MOTHER,
    val speed: Float = 0.92f,
    val sleepTimerMinutes: Int? = null,
    val sleepTimerRemainingSeconds: Int = 0,
    val sleepFadeOutActive: Boolean = false,
    val statusMessage: String? = null
)

interface StoryNarrator {
    val state: StateFlow<NarrationPlaybackState>
    fun loadStory(chapters: List<String>)
    fun playChapter(chapterIndex: Int)
    fun pause()
    fun resume()
    fun stop()
    fun setPreset(preset: NarrationVoicePreset)
    fun setSpeed(speed: Float)
    fun setSleepTimer(minutes: Int?) {}
    fun release()
}

sealed interface AdDisplayOutcome {
    data object Completed : AdDisplayOutcome
    data object DismissedBeforeReward : AdDisplayOutcome
    data class Unavailable(val reason: String) : AdDisplayOutcome
}

interface AdMonetizationManager {
    val isTestAdsEnabled: Boolean get() = true
    fun warmUp()
    fun setTestAdsEnabled(enabled: Boolean) {}
    fun openAdInspector(activity: Activity?, onResult: (String) -> Unit) {}
    suspend fun showStoryCreationInterstitial(activity: Activity?): AdDisplayOutcome
    suspend fun showRewardedAd(activity: Activity?): AdDisplayOutcome
}

data class BillingUiSnapshot(
    val isBillingAvailable: Boolean = false,
    val isCatalogLoaded: Boolean = false,
    val activeSubscriptionProductId: String? = null,
    val planPriceLabels: Map<String, String> = emptyMap(),
    val packPriceLabels: Map<String, String> = emptyMap(),
    val statusMessage: String? = null
)

sealed interface BillingPurchaseEvent {
    data class SubscriptionActivated(
        val tier: PlanTier,
        val annualBilling: Boolean,
        val purchaseToken: String
    ) : BillingPurchaseEvent

    data class CreditPackPurchased(
        val packId: String,
        val credits: Int,
        val priceBrl: Double,
        val title: String,
        val purchaseToken: String
    ) : BillingPurchaseEvent

    data object NoActiveSubscription : BillingPurchaseEvent
    data class Pending(val message: String) : BillingPurchaseEvent
    data class Error(val message: String) : BillingPurchaseEvent
}

interface PlayBillingService {
    val state: StateFlow<BillingUiSnapshot>
    val events: Flow<BillingPurchaseEvent>
    fun startConnection(userId: String)
    fun refreshCatalogAndPurchases()
    fun launchSubscriptionPurchase(activity: Activity?, tier: PlanTier, annualBilling: Boolean, userId: String)
    fun launchCreditPackPurchase(activity: Activity?, pack: CreditPack, userId: String)
    fun openSubscriptionManagement(activity: Activity?, tier: PlanTier)
    fun release()
}
