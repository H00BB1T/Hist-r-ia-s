package com.example

import android.app.Activity
import com.example.data.ai.GeminiIllustrationGenerator
import com.example.data.ai.GeminiStoryCompanionAi
import com.example.data.ai.GeminiStoryGenerator
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.UnknownException
import java.net.UnknownHostException
import com.example.data.firebase.FirebaseAccountRepository
import com.example.data.media.AndroidStoryNarrator
import com.example.data.billing.PlayBillingManager
import com.example.data.preferences.ReadingAchievementsRepository
import com.example.data.preferences.ReadingAchievementsStore
import com.example.domain.model.AccountTransaction
import com.example.domain.model.AgeGroup
import com.example.domain.model.ChildAchievementProgress
import com.example.domain.model.ChildProfile
import com.example.domain.model.ContentReport
import com.example.domain.model.CreditPack
import com.example.domain.model.ExportPageFormat
import com.example.domain.model.GeneratedStoryResult
import com.example.domain.model.MagicWordDefinition
import com.example.domain.model.NarrationVoicePreset
import com.example.domain.model.PlanTier
import com.example.domain.model.PublicStory
import com.example.domain.model.ReadingAchievementsEngine
import com.example.domain.model.RemotePlanConfig
import com.example.domain.model.ReportStatus
import com.example.domain.model.StickerId
import com.example.domain.model.Story
import com.example.domain.model.StoryGenerationRequest
import com.example.domain.model.StoryQuizQuestion
import com.example.domain.model.StoryQuizResult
import com.example.domain.model.StoryReaction
import com.example.domain.model.TransactionType
import com.example.domain.model.UserAccount
import com.example.domain.model.VisualStyle
import com.example.domain.service.AccountRepository
import com.example.domain.service.AdDisplayOutcome
import com.example.domain.service.AdMonetizationManager
import com.example.domain.service.AiIllustrationGenerator
import com.example.domain.service.AiStoryGenerator
import com.example.domain.service.BillingPurchaseEvent
import com.example.domain.service.BillingUiSnapshot
import com.example.domain.service.CommunityRepository
import com.example.domain.service.NarrationPlaybackState
import com.example.domain.service.PlayBillingService
import com.example.domain.service.QuotaAndPlanPolicy
import com.example.domain.service.QuotaCheckResult
import com.example.domain.service.SafetyModerationPolicy
import com.example.domain.service.StoryCompanionAi
import com.example.domain.service.StoryExporter
import com.example.domain.service.StoryNarrator
import com.example.domain.service.StoryRepository
import com.example.ui.viewmodel.HistoriasViewModel
import com.example.ui.viewmodel.OverLimitAdTarget
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class HistoriasDomainUnitTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `safety policy blocks PII and unsafe terms in prompts`() {
        val phonePrompt = SafetyModerationPolicy.validateUserPrompt("Ligue para 11 98765-4321 na história")
        assertFalse(phonePrompt.allowed)

        val emailPrompt = SafetyModerationPolicy.validateUserPrompt("Escreva para crianca@email.com")
        assertFalse(emailPrompt.allowed)

        val addressPrompt = SafetyModerationPolicy.validateUserPrompt("A menina mora na rua das flores")
        assertFalse(addressPrompt.allowed)

        val unsafePrompt = SafetyModerationPolicy.validateUserPrompt("Uma história com violência extrema")
        assertFalse(unsafePrompt.allowed)

        val validPrompt = SafetyModerationPolicy.validateUserPrompt(
            prompt = "Um esquilo que constrói uma ponte de folhas para ajudar os amigos",
            characterNames = "Tico"
        )
        assertTrue(validPrompt.allowed)
    }

    @Test
    fun `free plan enforces weekly limits and rewarded ad for stories and images`() {
        val config = RemotePlanConfig()
        val account = UserAccount(
            userId = "u1",
            planTier = PlanTier.FREE.name,
            weeklyStoriesUsed = 2,
            weeklyImagesUsed = 1,
            weeklyNarrationsUsed = 2,
            extraImageCredits = 0,
            weekResetEpochMs = System.currentTimeMillis()
        )

        assertEquals(QuotaCheckResult.NeedsStoryAd, QuotaAndPlanPolicy.canCreateStory(account, config, adConfirmed = false))
        assertEquals(QuotaCheckResult.Allowed, QuotaAndPlanPolicy.canCreateStory(account, config, adConfirmed = true))

        // Free tier requires ad confirmation when no extra credits
        assertEquals(
            QuotaCheckResult.NeedsRewardedAd,
            QuotaAndPlanPolicy.canGenerateImage(account, config, VisualStyle.WATERCOLOR, adConfirmed = false)
        )
        assertEquals(
            QuotaCheckResult.Allowed,
            QuotaAndPlanPolicy.canGenerateImage(account, config, VisualStyle.WATERCOLOR, adConfirmed = true)
        )

        // Locked style on Free tier
        assertTrue(
            QuotaAndPlanPolicy.canGenerateImage(account, config, VisualStyle.MINIMALIST, adConfirmed = true)
                is QuotaCheckResult.Denied
        )

        // Narration limit reached (2/2)
        assertTrue(QuotaAndPlanPolicy.canNarrate(account, config) is QuotaCheckResult.Denied)
    }

    @Test
    fun `paid plans skip story ads and trigger over-limit ad unlock when image quota exceeded`() {
        val config = RemotePlanConfig()
        val freeWithCredits = UserAccount(
            userId = "u2",
            planTier = PlanTier.FREE.name,
            weeklyImagesUsed = 6,
            extraImageCredits = 5,
            weekResetEpochMs = System.currentTimeMillis()
        )
        assertEquals(
            QuotaCheckResult.Allowed,
            QuotaAndPlanPolicy.canGenerateImage(freeWithCredits, config, VisualStyle.STORYBOOK_2D, adConfirmed = false)
        )

        val premiumWithinLimit = UserAccount(
            userId = "u3",
            planTier = PlanTier.PREMIUM.name,
            weeklyStoriesUsed = 10,
            weeklyImagesUsed = 20,
            weekResetEpochMs = System.currentTimeMillis()
        )
        assertEquals(QuotaCheckResult.Allowed, QuotaAndPlanPolicy.canCreateStory(premiumWithinLimit, config, adConfirmed = false))
        assertEquals(
            QuotaCheckResult.Allowed,
            QuotaAndPlanPolicy.canGenerateImage(premiumWithinLimit, config, VisualStyle.CLASSIC_BOOK, adConfirmed = false)
        )

        val premiumOverLimit = premiumWithinLimit.copy(weeklyImagesUsed = 30, extraImageCredits = 0)
        assertEquals(
            QuotaCheckResult.NeedsOverLimitAds(PlanTier.PREMIUM, 30, 30),
            QuotaAndPlanPolicy.canGenerateImage(premiumOverLimit, config, VisualStyle.CLASSIC_BOOK, adConfirmed = false)
        )

        val plusOverLimit = UserAccount(
            userId = "u4",
            planTier = PlanTier.PREMIUM_PLUS.name,
            weeklyStoriesUsed = 5,
            weeklyImagesUsed = 100,
            extraImageCredits = 0,
            weekResetEpochMs = System.currentTimeMillis()
        )
        assertEquals(QuotaCheckResult.Allowed, QuotaAndPlanPolicy.canCreateStory(plusOverLimit, config, adConfirmed = false))
        assertEquals(
            QuotaCheckResult.NeedsOverLimitAds(PlanTier.PREMIUM_PLUS, 100, 100),
            QuotaAndPlanPolicy.canGenerateImage(plusOverLimit, config, VisualStyle.MINIMALIST, adConfirmed = false)
        )
    }

    @Test
    fun `sentence splitter and pin hashing work deterministically`() {
        val sentences = AndroidStoryNarrator.splitSentences("Era uma vez! Uma coruja voou. Será que ela voltou?")
        assertEquals(3, sentences.size)

        val hash1 = FirebaseAccountRepository.hashPin("1234")
        val hash2 = FirebaseAccountRepository.hashPin("1234")
        val hash3 = FirebaseAccountRepository.hashPin("9999")
        assertEquals(hash1, hash2)
        assertNotEquals(hash1, hash3)
    }

    @Test
    fun `viewModel shows story ad on Free, skips on Paid, and unlocks desired image quantity on over-limit`() = runTest(testDispatcher) {
        val accountRepo = FakeAccountRepo()
        val storyRepo = FakeStoryRepo()
        val commRepo = FakeCommunityRepo()
        val adManager = FakeAdManager()
        val billingService = FakePlayBillingService()
        val vm = HistoriasViewModel(
            currentUserId = "uid1",
            currentDisplayName = "Maria Silva",
            currentEmail = "maria@example.com",
            accountRepo = accountRepo,
            storyRepo = storyRepo,
            communityRepo = commRepo,
            storyAi = FakeStoryAi(),
            illustrationAi = FakeIllustrationAi(),
            exporter = FakeExporter(),
            narrator = FakeNarrator(),
            adManager = adManager,
            billingService = billingService
        )

        val job = backgroundScope.launch(testDispatcher) { vm.uiState.collect() }

        // 1. Free plan story creation triggers story interstitial ad
        vm.updateDraft { it.copy(prompt = "Um coelho astronauta descobre planetas de chocolate") }
        vm.generateAndSaveStory { }
        assertEquals(1, adManager.storyInterstitialCalls)
        assertEquals(1L, accountRepo.accountFlow.value?.weeklyStoriesUsed)

        // 2. Paid plan (PREMIUM) skips story ad completely
        accountRepo.accountFlow.value = accountRepo.accountFlow.value?.copy(
            planTier = PlanTier.PREMIUM.name,
            weeklyImagesUsed = 30,
            extraImageCredits = 0
        )
        vm.generateAndSaveStory { }
        assertEquals(1, adManager.storyInterstitialCalls) // unchanged!
        assertEquals(2L, accountRepo.accountFlow.value?.weeklyStoriesUsed)

        // 3. Paid plan over image limit prompts for desired ad quantity, watches N ads, unlocks N credits & generates cover
        val latestStory = storyRepo.storiesFlow.value.last()
        vm.requestCoverGeneration(latestStory, customDirective = "estrelas brilhantes")
        assertTrue(vm.draft.value.pendingOverLimitAdPrompt is OverLimitAdTarget.Cover)

        vm.unlockExtraImagesWithAds(desiredQuantity = 3, activity = null)
        assertEquals(3, adManager.rewardedCalls)
        // +3 earned, -1 consumed immediately for the cover = 2 remaining
        assertEquals(2L, accountRepo.accountFlow.value?.extraImageCredits)
        assertEquals("/tmp/fake_cover.png", storyRepo.storiesFlow.value.last().coverImagePath)
        assertNull(vm.draft.value.pendingOverLimitAdPrompt)

        job.cancel()
    }

    @Test
    fun `viewModel generates regenerates illustrates and avoids duplicate publishing`() = runTest(testDispatcher) {
        val accountRepo = FakeAccountRepo()
        val storyRepo = FakeStoryRepo()
        val commRepo = FakeCommunityRepo()
        val adManager = FakeAdManager()
        val billingService = FakePlayBillingService()
        val vm = HistoriasViewModel(
            currentUserId = "uid1",
            currentDisplayName = "Maria Silva",
            currentEmail = "maria@example.com",
            accountRepo = accountRepo,
            storyRepo = storyRepo,
            communityRepo = commRepo,
            storyAi = FakeStoryAi(),
            illustrationAi = FakeIllustrationAi(),
            exporter = FakeExporter(),
            narrator = FakeNarrator(),
            adManager = adManager,
            billingService = billingService
        )

        val job = backgroundScope.launch(testDispatcher) { vm.uiState.collect() }

        vm.updateDraft { it.copy(prompt = "Um coelho astronauta descobre planetas de chocolate") }
        var createdId = ""
        vm.generateAndSaveStory { createdId = it }

        assertTrue(createdId.isNotBlank())
        val saved = storyRepo.storiesFlow.value.first()
        assertEquals("O Coelho Astronauta", saved.title)
        assertEquals(1L, accountRepo.accountFlow.value?.weeklyStoriesUsed)

        // Request illustration without ad confirmation triggers ad dialog state
        vm.requestIllustrationGeneration(saved, 0, adConfirmed = false)
        assertEquals(0, vm.draft.value.pendingAdRewardChapter)

        // Confirming ad generates and attaches illustration
        vm.requestIllustrationGeneration(saved, 0, adConfirmed = true)
        assertNull(vm.draft.value.pendingAdRewardChapter)
        assertEquals("/tmp/fake_0.png", storyRepo.storiesFlow.value.first().imagePaths[0])

        // Request custom cover without ad triggers cover ad reward state, then confirming attaches coverImagePath
        vm.requestCoverGeneration(storyRepo.storiesFlow.value.first(), adConfirmed = false, customDirective = "céu dourado")
        assertTrue(vm.draft.value.pendingAdRewardCover)
        assertEquals("céu dourado", vm.draft.value.pendingAdCustomDirective)
        vm.requestCoverGeneration(storyRepo.storiesFlow.value.first(), adConfirmed = true, customDirective = "céu dourado")
        assertFalse(vm.draft.value.pendingAdRewardCover)
        assertEquals("/tmp/fake_cover.png", storyRepo.storiesFlow.value.first().coverImagePath)
        assertEquals("/tmp/fake_cover.png", storyRepo.storiesFlow.value.first().effectiveCoverPath)

        // Regenerate single chapter
        vm.regenerateSingleChapter(storyRepo.storiesFlow.value.first(), 0, "mais divertido")
        assertEquals("Capítulo reescrito com ajuste: mais divertido", storyRepo.storiesFlow.value.first().chapters[0])

        // Regenerate full story
        vm.regenerateFullStory(storyRepo.storiesFlow.value.first(), "final calmo")
        assertEquals("Nova Versão Mágica", storyRepo.storiesFlow.value.first().title)

        // Publish story once, then update instead of duplicating
        val current = storyRepo.storiesFlow.value.first()
        vm.publishStoryToCommunity(current)
        assertEquals(1, commRepo.publishCount)
        assertEquals(0, commRepo.updateCount)

        val publishedStory = current.copy(published = true, publishedStoryId = "pub_1")
        vm.publishStoryToCommunity(publishedStory)
        assertEquals(1, commRepo.publishCount)
        assertEquals(1, commRepo.updateCount)

        // Parental PIN set & change
        assertTrue(vm.verifyOrSetParentalPin("1234"))
        assertFalse(vm.changeParentalPin("0000", "5678"))
        assertTrue(vm.changeParentalPin("1234", "5678"))
        assertEquals(FirebaseAccountRepository.hashPin("5678"), accountRepo.accountFlow.value?.parentalPinHash)

        job.cancel()
    }

    @Test
    fun `cover and illustration prompt builders embed style, character guide, and custom directive`() {
        val coverPrompt = GeminiIllustrationGenerator.buildCoverIllustrationPrompt(
            title = "O Dragão Jardineiro",
            summary = "Um dragão cultiva flores luminosas.",
            characterGuide = "Dragão verde pequeno com chapéu de palha",
            genre = "Fantasia",
            ageGroup = AgeGroup.AGE_6_8,
            style = VisualStyle.WATERCOLOR,
            customDirective = "arco-íris ao fundo"
        )
        assertTrue(coverPrompt.contains("watercolor", ignoreCase = true))
        assertTrue(coverPrompt.contains("Dragão verde pequeno"))
        assertTrue(coverPrompt.contains("arco-íris ao fundo"))

        val chapterPrompt = GeminiIllustrationGenerator.buildChapterIllustrationPrompt(
            scenePrompt = "Ele rega as tulipas mágicas.",
            characterGuide = "Dragão verde pequeno com chapéu de palha",
            style = VisualStyle.STORYBOOK_2D,
            customDirective = "luz dourada"
        )
        assertTrue(chapterPrompt.contains("luz dourada"))
        assertTrue(chapterPrompt.contains("Ele rega as tulipas mágicas."))
    }

    @Test
    fun `play billing catalog ids obfuscation and viewModel purchase lifecycle work idempotently`() = runTest(testDispatcher) {
        assertEquals(listOf("historias_premium", "historias_premium_plus"), PlayBillingManager.subscriptionProductIds())
        assertEquals(
            listOf("historias_pack_10", "historias_pack_30", "historias_pack_80"),
            PlayBillingManager.inAppProductIds()
        )
        val obf1 = PlayBillingManager.obfuscateUserId("uid1")
        val obf2 = PlayBillingManager.obfuscateUserId("uid1")
        assertEquals(64, obf1.length)
        assertEquals(obf1, obf2)

        val accountRepo = FakeAccountRepo()
        val billingService = FakePlayBillingService()
        val vm = HistoriasViewModel(
            currentUserId = "uid1",
            currentDisplayName = "Maria Silva",
            currentEmail = "maria@example.com",
            accountRepo = accountRepo,
            storyRepo = FakeStoryRepo(),
            communityRepo = FakeCommunityRepo(),
            storyAi = FakeStoryAi(),
            illustrationAi = FakeIllustrationAi(),
            exporter = FakeExporter(),
            narrator = FakeNarrator(),
            adManager = FakeAdManager(),
            billingService = billingService
        )

        val job = backgroundScope.launch(testDispatcher) { vm.uiState.collect() }

        // 1. Subscription purchase launches and activates once verified
        vm.purchasePlan(PlanTier.PREMIUM, annualBilling = true, activity = null)
        assertEquals(PlanTier.PREMIUM, billingService.lastLaunchedTier)
        assertEquals(true, billingService.lastLaunchedAnnual)

        billingService.emitEvent(
            BillingPurchaseEvent.SubscriptionActivated(
                tier = PlanTier.PREMIUM,
                annualBilling = true,
                purchaseToken = "tok_sub_1"
            )
        )
        assertEquals(PlanTier.PREMIUM.name, accountRepo.accountFlow.value?.planTier)
        assertEquals(1, accountRepo.txFlow.value.size)

        // Duplicate token emission does not duplicate transaction
        billingService.emitEvent(
            BillingPurchaseEvent.SubscriptionActivated(
                tier = PlanTier.PREMIUM,
                annualBilling = true,
                purchaseToken = "tok_sub_1"
            )
        )
        assertEquals(1, accountRepo.txFlow.value.size)

        // 2. Credit pack purchase grants credits once and deduplicates token
        val pack = QuotaAndPlanPolicy.creditPacks.first()
        vm.purchaseCreditPack(pack, activity = null)
        assertEquals(pack, billingService.lastLaunchedPack)

        billingService.emitEvent(
            BillingPurchaseEvent.CreditPackPurchased(
                packId = pack.id,
                credits = pack.imageCredits,
                priceBrl = pack.priceBrl,
                title = pack.title,
                purchaseToken = "tok_pack_1"
            )
        )
        assertEquals(10L, accountRepo.accountFlow.value?.extraImageCredits)
        assertEquals(2, accountRepo.txFlow.value.size)

        billingService.emitEvent(
            BillingPurchaseEvent.CreditPackPurchased(
                packId = pack.id,
                credits = pack.imageCredits,
                priceBrl = pack.priceBrl,
                title = pack.title,
                purchaseToken = "tok_pack_1"
            )
        )
        assertEquals(10L, accountRepo.accountFlow.value?.extraImageCredits)
        assertEquals(2, accountRepo.txFlow.value.size)

        // 3. Pending purchase shows notice without mutating plan/credits
        billingService.emitEvent(BillingPurchaseEvent.Pending("Aguardando Pix"))
        assertEquals("Aguardando Pix", (vm.uiState.value as UiState.Success).data.snackbarMessage)
        assertEquals(10L, accountRepo.accountFlow.value?.extraImageCredits)

        // 4. Downgrade to FREE routes to Google Play subscription management
        vm.purchasePlan(PlanTier.FREE, annualBilling = false, activity = null)
        assertEquals(PlanTier.PREMIUM, billingService.lastManagedTier)

        // 5. Explicit restore with no active Play subscription resets account tier to FREE
        vm.restorePlayPurchases()
        billingService.emitEvent(BillingPurchaseEvent.NoActiveSubscription)
        assertEquals(PlanTier.FREE.name, accountRepo.accountFlow.value?.planTier)

        job.cancel()
    }

    @Test
    fun `sleep timer formatting and achievements engine work properly`() {
        assertEquals("05:00", AndroidStoryNarrator.formatRemainingTime(300))
        assertEquals("00:29", AndroidStoryNarrator.formatRemainingTime(29))
        assertEquals("00:00", AndroidStoryNarrator.formatRemainingTime(-5))

        val sampleStory = Story(
            id = "s1",
            title = "Lia e a Estrela",
            chapters = listOf("c1", "c2"),
            coverImagePath = "/tmp/cover.png",
            imagePaths = listOf("/tmp/i0.png", "/tmp/i1.png"),
            published = true
        )
        val progress = ChildAchievementProgress(
            completedStoryIds = setOf("s1"),
            quizCompletedStoryIds = setOf("s1"),
            exploredWords = setOf("coragem", "estrela", "bosque"),
            narrationSessionsCount = 2,
            sequelsCreatedCount = 1
        )

        val unlocked = ReadingAchievementsEngine.unlockedIds(listOf(sampleStory), progress)
        assertTrue(StickerId.FIRST_STORY in unlocked)
        assertTrue(StickerId.HEART_OF_READER in unlocked)
        assertTrue(StickerId.COMPLETE_BOOK in unlocked)
        assertTrue(StickerId.SEQUEL_MASTER in unlocked)
        assertTrue(StickerId.WORD_DETECTIVE in unlocked)
        assertTrue(StickerId.QUIZ_GENIUS in unlocked)
        assertTrue(StickerId.STAR_LISTENER in unlocked)
        assertTrue(StickerId.COMMUNITY_STAR in unlocked)
        assertEquals("Contador de Histórias", ReadingAchievementsEngine.currentRank(unlocked.size).titlePt)
    }

    @Test
    fun `plan quotas and rewarded ad policy enforce expected interactive sound limits`() {
        assertEquals(2, QuotaAndPlanPolicy.maxInteractiveSoundsForTier(PlanTier.FREE))
        assertEquals(6, QuotaAndPlanPolicy.maxInteractiveSoundsForTier(PlanTier.PREMIUM))
        assertEquals(12, QuotaAndPlanPolicy.maxInteractiveSoundsForTier(PlanTier.PREMIUM_PLUS))

        val freeNeedsAd = QuotaAndPlanPolicy.canAddInteractiveSound(PlanTier.FREE, currentSoundCount = 0)
        assertTrue(freeNeedsAd is com.example.domain.model.SoundCueQuotaCheck.NeedsRewardedAd)

        val freeAfterAd = QuotaAndPlanPolicy.canAddInteractiveSound(PlanTier.FREE, currentSoundCount = 1, adConfirmed = true)
        assertEquals(com.example.domain.model.SoundCueQuotaCheck.Allowed, freeAfterAd)

        val freeLimit = QuotaAndPlanPolicy.canAddInteractiveSound(PlanTier.FREE, currentSoundCount = 2)
        assertTrue(freeLimit is com.example.domain.model.SoundCueQuotaCheck.LimitReached)

        assertEquals(
            com.example.domain.model.SoundCueQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canAddInteractiveSound(PlanTier.PREMIUM, currentSoundCount = 5)
        )
        assertTrue(
            QuotaAndPlanPolicy.canAddInteractiveSound(PlanTier.PREMIUM, currentSoundCount = 6)
                is com.example.domain.model.SoundCueQuotaCheck.LimitReached
        )
        assertEquals(
            com.example.domain.model.SoundCueQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canAddInteractiveSound(PlanTier.PREMIUM_PLUS, currentSoundCount = 11)
        )
        assertTrue(
            QuotaAndPlanPolicy.canAddInteractiveSound(PlanTier.PREMIUM_PLUS, currentSoundCount = 12)
                is com.example.domain.model.SoundCueQuotaCheck.LimitReached
        )
    }

    @Test
    fun `all 34 procedural sound effects synthesize non-empty bounded PCM buffers`() {
        assertEquals(34, com.example.domain.model.InteractiveSoundType.entries.size)
        com.example.domain.model.InteractiveSoundType.entries.forEach { sound ->
            val pcm = com.example.data.media.InteractiveSoundPlayer.synthesizePcm(sound)
            assertTrue("Expected non-empty buffer for $sound", pcm.size > 5_000)
            assertTrue("Expected audible peak for $sound", pcm.maxOf { kotlin.math.abs(it.toInt()) } > 8_000)
            assertTrue("Expected no clipping for $sound", pcm.maxOf { kotlin.math.abs(it.toInt()) } < Short.MAX_VALUE)
        }
    }

    @Test
    fun `viewModel requires rewarded ad on free tier and allows direct add on premium tier`() = runTest(testDispatcher) {
        val accountRepo = FakeAccountRepo()
        accountRepo.accountFlow.value = accountRepo.accountFlow.value?.copy(planTier = PlanTier.FREE.name)
        val story = Story(
            id = "sound_story",
            title = "A Chuva Mágica",
            chapters = listOf("Choveu forte no jardim. O coelho sorriu.")
        )
        val storyRepo = FakeStoryRepo()
        storyRepo.storiesFlow.value = listOf(story)
        val adManager = FakeAdManager()
        val soundPlayer = FakeStorySoundPlayer()

        val vm = HistoriasViewModel(
            currentUserId = "uid1",
            currentDisplayName = "Maria Silva",
            currentEmail = "maria@example.com",
            accountRepo = accountRepo,
            storyRepo = storyRepo,
            communityRepo = FakeCommunityRepo(),
            storyAi = FakeStoryAi(),
            illustrationAi = FakeIllustrationAi(),
            exporter = FakeExporter(),
            narrator = FakeNarrator(),
            adManager = adManager,
            billingService = FakePlayBillingService(),
            companionAi = FakeStoryCompanionAi(),
            soundPlayer = soundPlayer
        )
        val job = backgroundScope.launch(testDispatcher) { vm.uiState.collect() }

        val cue1 = com.example.domain.model.StorySoundCue(
            id = "c1",
            storyId = story.id,
            chapterIndex = 0,
            sentenceIndex = 0,
            soundType = com.example.domain.model.InteractiveSoundType.SOFT_RAIN,
            label = "Chuva no jardim"
        )
        vm.requestAddSoundCue(story, cue1)
        assertTrue(vm.soundsUiState.value.pendingAdAction is com.example.ui.viewmodel.PendingSoundAdAction.AddCue)
        assertEquals(0, vm.soundCuesByStory.value[story.id].orEmpty().size)

        vm.confirmSoundRewardedAd(activity = null)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, adManager.rewardedCalls)
        assertEquals(1, vm.soundCuesByStory.value[story.id].orEmpty().size)
        assertEquals(com.example.domain.model.InteractiveSoundType.SOFT_RAIN, soundPlayer.played.last().first)

        // Upgrade to Premium: direct add without ad
        accountRepo.accountFlow.value = accountRepo.accountFlow.value?.copy(planTier = PlanTier.PREMIUM.name)
        testDispatcher.scheduler.advanceUntilIdle()
        val cue2 = cue1.copy(id = "c2", sentenceIndex = 1, label = "Brilho")
        vm.requestAddSoundCue(story, cue2)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, adManager.rewardedCalls)
        assertEquals(2, vm.soundCuesByStory.value[story.id].orEmpty().size)

        vm.deleteSoundCue(story.id, "c1")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, vm.soundCuesByStory.value[story.id].orEmpty().size)

        job.cancel()
    }

    @Test
    fun `mini animation policy requires ad on free and over-limit paid, and locks full story on free`() {
        // Free tier: chapter requires rewarded ad even at 0 used and over limit; full story requires paid plan
        val freeCh = QuotaAndPlanPolicy.canCreateAnimation(PlanTier.FREE, isFullStory = false, weeklyUsed = 0)
        assertTrue(freeCh is com.example.domain.model.AnimationQuotaCheck.NeedsRewardedAd && !freeCh.isOverLimit)
        val freeOver = QuotaAndPlanPolicy.canCreateAnimation(PlanTier.FREE, isFullStory = false, weeklyUsed = 2)
        assertTrue(freeOver is com.example.domain.model.AnimationQuotaCheck.NeedsRewardedAd && freeOver.isOverLimit)
        val freeFull = QuotaAndPlanPolicy.canCreateAnimation(PlanTier.FREE, isFullStory = true, weeklyUsed = 0)
        assertEquals(com.example.domain.model.AnimationQuotaCheck.RequiresPaidPlan, freeFull)

        // Premium: 5 chapter + 2 full story included without ad; over limit requires rewarded ad
        assertEquals(
            com.example.domain.model.AnimationQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canCreateAnimation(PlanTier.PREMIUM, isFullStory = false, weeklyUsed = 4)
        )
        val premChOver = QuotaAndPlanPolicy.canCreateAnimation(PlanTier.PREMIUM, isFullStory = false, weeklyUsed = 5)
        assertTrue(premChOver is com.example.domain.model.AnimationQuotaCheck.NeedsRewardedAd && premChOver.isOverLimit)
        assertEquals(
            com.example.domain.model.AnimationQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canCreateAnimation(PlanTier.PREMIUM, isFullStory = true, weeklyUsed = 1)
        )
        val premFullOver = QuotaAndPlanPolicy.canCreateAnimation(PlanTier.PREMIUM, isFullStory = true, weeklyUsed = 2)
        assertTrue(premFullOver is com.example.domain.model.AnimationQuotaCheck.NeedsRewardedAd && premFullOver.isOverLimit)
        assertEquals(
            com.example.domain.model.AnimationQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canCreateAnimation(PlanTier.PREMIUM, isFullStory = true, weeklyUsed = 2, adConfirmed = true)
        )
    }

    @Test
    fun `viewModel enforces animation rewarded ads on free and allows paid full-story animation with replay`() = runTest(testDispatcher) {
        val accountRepo = FakeAccountRepo()
        accountRepo.accountFlow.value = accountRepo.accountFlow.value?.copy(planTier = PlanTier.FREE.name)
        val story = Story(
            id = "anim_story",
            title = "A Viagem das Estrelas",
            chapters = listOf("Era uma noite brilhante.", "Um foguete voou até a lua.")
        )
        val storyRepo = FakeStoryRepo()
        storyRepo.storiesFlow.value = listOf(story)
        val adManager = FakeAdManager()
        val fakeDirector = object : com.example.data.ai.AnimationDirectorAi {
            var calls = 0
            override suspend fun directChapterAnimation(story: Story, chapterIndex: Int) = Result.success(
                com.example.domain.model.AnimationSceneSpec(
                    chapterIndex = chapterIndex,
                    title = "Noite Mágica",
                    beats = listOf("Era uma noite brilhante.")
                )
            ).also { calls++ }

            override suspend fun directFullStoryAnimation(story: Story) = Result.success(
                story.chapters.mapIndexed { idx, txt ->
                    com.example.domain.model.AnimationSceneSpec(
                        chapterIndex = idx,
                        title = "Cena ${idx + 1}",
                        beats = listOf(txt)
                    )
                }
            ).also { calls++ }
        }

        val vm = HistoriasViewModel(
            currentUserId = "uid1",
            currentDisplayName = "Maria Silva",
            currentEmail = "maria@example.com",
            accountRepo = accountRepo,
            storyRepo = storyRepo,
            communityRepo = FakeCommunityRepo(),
            storyAi = FakeStoryAi(),
            illustrationAi = FakeIllustrationAi(),
            exporter = FakeExporter(),
            narrator = FakeNarrator(),
            adManager = adManager,
            billingService = FakePlayBillingService(),
            animationDirector = fakeDirector
        )
        val job = backgroundScope.launch(testDispatcher) { vm.uiState.collect() }

        // Free full-story blocked
        vm.requestFullStoryAnimation(story)
        testDispatcher.scheduler.advanceUntilIdle()
        val blockedMsg = (vm.uiState.value as? com.example.ui.viewmodel.UiState.Success)?.data?.errorMessage
        assertTrue(blockedMsg?.contains("exclusivo", ignoreCase = true) == true)
        assertEquals(0, fakeDirector.calls)

        // Free chapter triggers rewarded ad
        vm.requestChapterAnimation(story, chapterIndex = 0)
        assertTrue(vm.animationUiState.value.pendingAdAction != null)
        vm.confirmAnimationRewardedAd(activity = null)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, adManager.rewardedCalls)
        assertEquals(1, fakeDirector.calls)
        assertEquals(1, vm.animationUsage.value.chapterAnimationsUsed)
        assertTrue(vm.animationUiState.value.activeRecord != null)

        // Replay existing animation is free (no extra ad or AI call)
        vm.dismissAnimationPlayer()
        vm.requestChapterAnimation(story, chapterIndex = 0)
        assertEquals(1, adManager.rewardedCalls)
        assertEquals(1, fakeDirector.calls)
        assertTrue(vm.animationUiState.value.activeRecord != null)

        // Upgrade to Premium: full-story works without ad
        vm.dismissAnimationPlayer()
        accountRepo.accountFlow.value = accountRepo.accountFlow.value?.copy(planTier = PlanTier.PREMIUM.name)
        testDispatcher.scheduler.advanceUntilIdle()
        vm.requestFullStoryAnimation(story)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, adManager.rewardedCalls)
        assertEquals(2, fakeDirector.calls)
        assertEquals(1, vm.animationUsage.value.fullStoryAnimationsUsed)
        assertEquals(2, vm.animationUiState.value.activeRecord?.scenes?.size)

        job.cancel()
    }

    @Test
    fun `paid plan gating enforces limits for parent voice, story branches, and character vault`() {
        // Parent Voice: Free blocked, Premium 5 (replacing allowed), Premium Plus unlimited
        assertEquals(
            com.example.domain.model.ParentVoiceQuotaCheck.RequiresPaidPlan,
            QuotaAndPlanPolicy.canRecordParentVoice(PlanTier.FREE, 0)
        )
        assertEquals(
            com.example.domain.model.ParentVoiceQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canRecordParentVoice(PlanTier.PREMIUM, 4)
        )
        assertTrue(
            QuotaAndPlanPolicy.canRecordParentVoice(PlanTier.PREMIUM, 5)
                is com.example.domain.model.ParentVoiceQuotaCheck.LimitReached
        )
        assertEquals(
            com.example.domain.model.ParentVoiceQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canRecordParentVoice(PlanTier.PREMIUM, 5, isReplacingExisting = true)
        )
        assertEquals(
            com.example.domain.model.ParentVoiceQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canRecordParentVoice(PlanTier.PREMIUM_PLUS, 200)
        )

        // Choose-Your-Path: Free blocked, Premium 3, Premium Plus 6
        assertEquals(
            com.example.domain.model.StoryBranchQuotaCheck.RequiresPaidPlan,
            QuotaAndPlanPolicy.canUseStoryBranch(PlanTier.FREE, 0)
        )
        assertEquals(
            com.example.domain.model.StoryBranchQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canUseStoryBranch(PlanTier.PREMIUM, 2)
        )
        assertTrue(
            QuotaAndPlanPolicy.canUseStoryBranch(PlanTier.PREMIUM, 3)
                is com.example.domain.model.StoryBranchQuotaCheck.LimitReached
        )
        assertEquals(
            com.example.domain.model.StoryBranchQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canUseStoryBranch(PlanTier.PREMIUM_PLUS, 5)
        )
        assertTrue(
            QuotaAndPlanPolicy.canUseStoryBranch(PlanTier.PREMIUM_PLUS, 6)
                is com.example.domain.model.StoryBranchQuotaCheck.LimitReached
        )

        // Character Vault: Free 2, Premium 10, Premium Plus 30
        assertEquals(
            com.example.domain.model.CharacterVaultQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canSaveCharacter(PlanTier.FREE, 1)
        )
        assertTrue(
            QuotaAndPlanPolicy.canSaveCharacter(PlanTier.FREE, 2)
                is com.example.domain.model.CharacterVaultQuotaCheck.LimitReached
        )
        assertEquals(
            com.example.domain.model.CharacterVaultQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canSaveCharacter(PlanTier.PREMIUM, 9)
        )
        assertEquals(
            com.example.domain.model.CharacterVaultQuotaCheck.Allowed,
            QuotaAndPlanPolicy.canSaveCharacter(PlanTier.PREMIUM_PLUS, 29)
        )
    }

    @Test
    fun `viewModel supports character vault limit, draft apply, parent voice, and branching`() = runTest(testDispatcher) {
        val accountRepo = FakeAccountRepo()
        accountRepo.accountFlow.value = accountRepo.accountFlow.value?.copy(planTier = PlanTier.FREE.name)
        val story = Story(
            id = "branch_story",
            title = "A Floresta Luminosa",
            chapters = listOf("Pipoca encontrou duas trilhas mágicas."),
            imagePaths = listOf("")
        )
        val storyRepo = FakeStoryRepo()
        storyRepo.storiesFlow.value = listOf(story)
        val voiceEngine = FakeParentVoiceEngine()
        val companion = FakeStoryCompanionAi()

        val vm = HistoriasViewModel(
            currentUserId = "uid1",
            currentDisplayName = "Maria",
            currentEmail = "maria@example.com",
            accountRepo = accountRepo,
            storyRepo = storyRepo,
            communityRepo = FakeCommunityRepo(),
            storyAi = FakeStoryAi(),
            illustrationAi = FakeIllustrationAi(),
            exporter = FakeExporter(),
            narrator = FakeNarrator(),
            adManager = FakeAdManager(),
            billingService = FakePlayBillingService(),
            companionAi = companion,
            parentVoiceEngine = voiceEngine
        )
        val job = backgroundScope.launch(testDispatcher) { vm.uiState.collect() }

        // Free tier: Character Vault allows 2, blocks 3rd
        val h1 = com.example.domain.model.SavedCharacter(
            id = "h1", name = "Pipoca", speciesOrRole = "Coelho",
            appearance = "Amarelo", personality = "Curioso", catchphrase = "Lá vou eu!"
        )
        val h2 = h1.copy(id = "h2", name = "Luma")
        val h3 = h1.copy(id = "h3", name = "Toby")
        assertTrue(vm.saveCharacter(h1))
        assertTrue(vm.saveCharacter(h2))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, vm.savedCharacters.value.size)
        assertFalse(vm.saveCharacter(h3))

        // Apply character to draft
        vm.applyCharacterToDraft(h1)
        assertTrue(vm.draft.value.characterNames.contains("Pipoca"))
        assertTrue(vm.draft.value.lastVisualGuide.contains("Amarelo"))

        // Free tier blocks Parent Voice & Branch choices
        vm.startParentVoiceRecording(story, 0)
        assertFalse(voiceEngine.started)
        vm.requestBranchChoices(story, 0)
        assertTrue(vm.branchState.value.choices.isEmpty())

        // Upgrade to Premium: both unlock!
        accountRepo.accountFlow.value = accountRepo.accountFlow.value?.copy(planTier = PlanTier.PREMIUM.name)
        testDispatcher.scheduler.advanceUntilIdle()

        vm.startParentVoiceRecording(story, 0)
        assertTrue(voiceEngine.started)
        vm.stopAndSaveParentVoiceRecording(story, 0, "Mamãe")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, vm.parentRecordings.value.size)

        vm.requestBranchChoices(story, 0)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, vm.branchState.value.choices.size)

        var jumpedIndex = -1
        vm.selectStoryBranch(story, vm.branchState.value.choices.first()) { jumpedIndex = it }
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, jumpedIndex)
        assertEquals(2, storyRepo.storiesFlow.value.first().chapters.size)
        assertEquals(1, vm.branchState.value.branchesAddedByStory[story.id])

        job.cancel()
    }

    @Test
    fun `viewModel supports continuation, sleep timer, quiz, magic dictionary, and batch illustration`() = runTest(testDispatcher) {
        val accountRepo = FakeAccountRepo()
        accountRepo.accountFlow.value = accountRepo.accountFlow.value?.copy(planTier = PlanTier.PREMIUM.name)
        val storyRepo = FakeStoryRepo()
        val narrator = FakeNarrator()
        val companionAi = FakeStoryCompanionAi()
        val achievementsRepo = FakeAchievementsRepo()

        val vm = HistoriasViewModel(
            currentUserId = "uid1",
            currentDisplayName = "Maria Silva",
            currentEmail = "maria@example.com",
            accountRepo = accountRepo,
            storyRepo = storyRepo,
            communityRepo = FakeCommunityRepo(),
            storyAi = FakeStoryAi(),
            illustrationAi = FakeIllustrationAi(),
            exporter = FakeExporter(),
            narrator = narrator,
            adManager = FakeAdManager(),
            billingService = FakePlayBillingService(),
            companionAi = companionAi,
            achievementsRepo = achievementsRepo
        )
        val job = backgroundScope.launch(testDispatcher) { vm.uiState.collect() }

        // Seed story
        val seed = Story(
            id = "s1",
            childId = "c1",
            title = "O Urso Poeta",
            summary = "Um urso que escrevia versos na neve.",
            genre = "Fantasia",
            characterNames = "Tito",
            moralTheme = "Amizade",
            chapters = listOf("Era uma vez.", "E viveram felizes."),
            imagePaths = listOf("", "")
        )
        storyRepo.storiesFlow.value = listOf(seed)

        // 1. Continuation
        vm.prepareContinuation(seed)
        assertEquals("O Urso Poeta", vm.draft.value.continuationFromStoryTitle)
        assertEquals("Tito", vm.draft.value.characterNames)
        vm.generateAndSaveStory { }
        assertNull(vm.draft.value.continuationFromStoryTitle)
        assertEquals(1, achievementsRepo.allProgress.value["c1"]?.sequelsCreatedCount)

        // 2. Sleep timer
        vm.setNarrationSleepTimer(10)
        assertEquals(10, narrator.lastSleepTimerMinutes)

        // 3. Quiz & Sticker
        vm.generateQuizForStory(seed)
        assertEquals(1, vm.quizState.value.quiz?.questions?.size)
        vm.answerQuizQuestion(seed, 0, 0)
        assertTrue(vm.quizState.value.isCompleted)
        assertTrue("s1" in achievementsRepo.allProgress.value["c1"]?.quizCompletedStoryIds.orEmpty())

        // 4. Magic Dictionary + cache
        vm.lookupMagicWord("Coragem!", "Ele teve coragem.", AgeGroup.AGE_6_8)
        assertEquals(1, companionAi.explainCalls)
        assertEquals("Coragem", vm.dictionaryState.value.definition?.word)
        vm.lookupMagicWord("coragem", "Outra frase.", AgeGroup.AGE_6_8)
        assertEquals(1, companionAi.explainCalls) // Served from cache!
        assertTrue("coragem" in achievementsRepo.allProgress.value["c1"]?.exploredWords.orEmpty())

        // 5. Batch illustrate entire book (cover + 2 chapters = 3 arts on Premium)
        vm.illustrateEntireBook(seed, includeCover = true, regenerateExisting = false)
        val illustrated = storyRepo.storiesFlow.value.first { it.id == "s1" }
        assertEquals("/tmp/fake_cover.png", illustrated.coverImagePath)
        assertEquals("/tmp/fake_0.png", illustrated.imagePaths[0])
        assertEquals("/tmp/fake_1.png", illustrated.imagePaths[1])
        assertFalse(vm.draft.value.isBatchIllustrating)

        job.cancel()
    }

    @Test
    fun `illustration error handling unwraps UnknownException cause and fails over safely`() {
        fun makeUnknown(message: String, cause: Throwable): UnknownException =
            UnknownException::class.java
                .getDeclaredConstructor(String::class.java, Throwable::class.java)
                .apply { isAccessible = true }
                .newInstance(message, cause)

        fun makeSerialization(message: String, cause: Throwable): SerializationException =
            SerializationException::class.java
                .getDeclaredConstructor(String::class.java, Throwable::class.java)
                .apply { isAccessible = true }
                .newInstance(message, cause)

        val networkWrapped = makeUnknown(
            "Something unexpected happened.",
            UnknownHostException("generativelanguage.googleapis.com")
        )
        assertTrue(GeminiIllustrationGenerator.shouldRetryWithFallback(networkWrapped))
        assertTrue(GeminiIllustrationGenerator.shouldPreferUnaryFallback(networkWrapped))
        val networkMsg = GeminiIllustrationGenerator.formatImageError(networkWrapped)
        assertTrue(networkMsg.contains("Falha de conexão"))
        assertTrue(networkMsg.contains("UnknownHostException"))
        assertFalse(networkMsg.contains("Something unexpected happened."))

        val genericWrapped = makeUnknown(
            "Something unexpected happened.",
            IllegalStateException("Stream terminated early")
        )
        assertTrue(GeminiIllustrationGenerator.shouldRetryWithFallback(genericWrapped))
        assertTrue(GeminiIllustrationGenerator.shouldPreferUnaryFallback(genericWrapped))
        val genericMsg = GeminiIllustrationGenerator.formatImageError(genericWrapped)
        assertTrue(genericMsg.contains("Erro inesperado ao gerar a ilustração"))
        assertTrue(genericMsg.contains("Stream terminated early"))

        val appCheckWrapped = makeUnknown(
            "Something unexpected happened.",
            RuntimeException("App Check token failed: 403")
        )
        assertFalse(GeminiIllustrationGenerator.shouldRetryWithFallback(appCheckWrapped))
        val appCheckMsg = GeminiIllustrationGenerator.formatImageError(appCheckWrapped)
        assertTrue(appCheckMsg.contains("App Check"))
        assertTrue(appCheckMsg.contains("403"))

        val serializationError = makeSerialization(
            "Failed to parse response",
            IllegalArgumentException("Unexpected JSON token")
        )
        assertTrue(GeminiIllustrationGenerator.shouldRetryWithFallback(serializationError))
        assertTrue(GeminiIllustrationGenerator.shouldPreferUnaryFallback(serializationError))
        val serializationMsg = GeminiIllustrationGenerator.formatImageError(serializationError)
        assertTrue(serializationMsg.contains("incompleta ou em formato inesperado"))

        val jsonEofWrapped = makeUnknown(
            "Something unexpected happened.",
            RuntimeException("JsonDecodingException: Expected end of the object '}', but had 'EOF' instead at path: \$\nJSON input: {")
        )
        assertTrue(com.example.data.ai.FirebaseAiResilience.isJsonDecodingFailure(jsonEofWrapped))
        assertTrue(GeminiIllustrationGenerator.shouldRetryWithFallback(jsonEofWrapped))
        assertTrue(com.example.data.ai.FirebaseAiResilience.shouldPerformFinalUnaryRetry(jsonEofWrapped))
        val jsonEofMsg = GeminiIllustrationGenerator.formatImageError(jsonEofWrapped)
        assertTrue(jsonEofMsg.contains("incompleta ou em formato inesperado"))
        assertFalse(jsonEofMsg.contains("Something unexpected happened."))

        val storyUnknownMsg = GeminiStoryGenerator.formatUserFacingError(
            genericWrapped,
            "Erro ao gerar história."
        )
        assertTrue(storyUnknownMsg.contains("Erro ao gerar história."))
        assertTrue(storyUnknownMsg.contains("Stream terminated early"))
    }
}

private class FakeAccountRepo : AccountRepository {
    val accountFlow = MutableStateFlow<UserAccount?>(
        UserAccount(
            userId = "uid1",
            displayName = "Maria Silva",
            email = "maria@example.com",
            weekResetEpochMs = System.currentTimeMillis()
        )
    )
    val childrenFlow = MutableStateFlow(
        listOf(ChildProfile(id = "c1", userId = "uid1", name = "Léo", ageGroup = AgeGroup.AGE_6_8.name))
    )
    val txFlow = MutableStateFlow<List<AccountTransaction>>(emptyList())
    val configFlow = MutableStateFlow(RemotePlanConfig())

    override fun observeAccount(userId: String): Flow<UserAccount?> = accountFlow
    override fun observeChildren(userId: String): Flow<List<ChildProfile>> = childrenFlow
    override fun observeTransactions(userId: String): Flow<List<AccountTransaction>> = txFlow
    override fun observeRemotePlanConfig(): Flow<RemotePlanConfig> = configFlow

    override suspend fun ensureAccountInitialized(userId: String, displayName: String, email: String): Result<UserAccount> =
        Result.success(accountFlow.value!!)

    override suspend fun updateActiveChild(userId: String, childId: String): Result<Unit> {
        accountFlow.value = accountFlow.value?.copy(activeChildId = childId)
        return Result.success(Unit)
    }

    override suspend fun addChildProfile(userId: String, name: String, ageGroup: String, avatarColor: String, favoriteGenre: String): Result<String> =
        Result.success("c2")

    override suspend fun updateChildProfile(userId: String, child: ChildProfile): Result<Unit> = Result.success(Unit)
    override suspend fun deleteChildProfile(userId: String, childId: String): Result<Unit> = Result.success(Unit)

    override suspend fun updateParentalSettings(
        userId: String,
        allowCommunityPublishing: Boolean,
        allowChildPublicBrowsing: Boolean,
        lgpdConsentAccepted: Boolean,
        parentalPinHash: String?
    ): Result<Unit> {
        accountFlow.value = accountFlow.value?.copy(
            allowCommunityPublishing = allowCommunityPublishing,
            allowChildPublicBrowsing = allowChildPublicBrowsing,
            lgpdConsentAccepted = lgpdConsentAccepted,
            parentalPinHash = parentalPinHash ?: accountFlow.value?.parentalPinHash.orEmpty()
        )
        return Result.success(Unit)
    }

    override suspend fun recordStoryConsumed(userId: String): Result<Unit> {
        accountFlow.value = accountFlow.value?.let { it.copy(weeklyStoriesUsed = it.weeklyStoriesUsed + 1) }
        return Result.success(Unit)
    }

    override suspend fun recordImageConsumed(userId: String, usedExtraCredit: Boolean): Result<Unit> {
        accountFlow.value = accountFlow.value?.let {
            if (usedExtraCredit) it.copy(extraImageCredits = (it.extraImageCredits - 1L).coerceAtLeast(0L))
            else it.copy(weeklyImagesUsed = it.weeklyImagesUsed + 1L)
        }
        return Result.success(Unit)
    }

    private val recordedTokens = mutableSetOf<String>()

    override suspend fun recordNarrationConsumed(userId: String): Result<Unit> = Result.success(Unit)
    override suspend fun recordExportConsumed(userId: String): Result<Unit> = Result.success(Unit)
    override suspend fun changePlanTier(
        userId: String,
        newTier: PlanTier,
        annualBilling: Boolean,
        purchaseToken: String
    ): Result<Unit> {
        val key = if (purchaseToken.isNotBlank()) "sub_${purchaseToken}_${newTier.name}" else ""
        if (key.isNotBlank() && !recordedTokens.add(key)) {
            return Result.success(Unit)
        }
        accountFlow.value = accountFlow.value?.copy(planTier = newTier.name)
        txFlow.value = txFlow.value + AccountTransaction(
            id = "tx_${txFlow.value.size + 1}",
            userId = userId,
            type = TransactionType.PLAN_UPGRADE.name,
            description = newTier.displayName,
            amountBrl = if (annualBilling) newTier.annualPriceBrl else newTier.monthlyPriceBrl
        )
        return Result.success(Unit)
    }

    override suspend fun purchaseCreditPack(
        userId: String,
        credits: Int,
        priceBrl: Double,
        title: String,
        purchaseToken: String
    ): Result<Unit> {
        if (purchaseToken.isNotBlank() && !recordedTokens.add("inapp_$purchaseToken")) {
            return Result.success(Unit)
        }
        accountFlow.value = accountFlow.value?.let { it.copy(extraImageCredits = it.extraImageCredits + credits) }
        txFlow.value = txFlow.value + AccountTransaction(
            id = "tx_${txFlow.value.size + 1}",
            userId = userId,
            type = TransactionType.CREDIT_PACK.name,
            description = title,
            amountBrl = priceBrl,
            creditsDelta = credits.toLong()
        )
        return Result.success(Unit)
    }
    override suspend fun recordRewardedImagePack(userId: String, creditsGranted: Int): Result<Unit> {
        accountFlow.value = accountFlow.value?.let { it.copy(extraImageCredits = it.extraImageCredits + creditsGranted) }
        return Result.success(Unit)
    }
    override suspend fun updateRemotePlanConfig(config: RemotePlanConfig): Result<Unit> = Result.success(Unit)
    override suspend fun deleteAccountAndAllData(userId: String): Result<Unit> = Result.success(Unit)
}

private class FakeStoryRepo : StoryRepository {
    val storiesFlow = MutableStateFlow<List<Story>>(emptyList())

    override fun observeStories(userId: String): Flow<List<Story>> = storiesFlow

    override suspend fun saveStory(userId: String, story: Story): Result<String> {
        val id = "story_${storiesFlow.value.size + 1}"
        storiesFlow.value = storiesFlow.value + story.copy(id = id)
        return Result.success(id)
    }

    override suspend fun updateStory(userId: String, story: Story): Result<Unit> {
        storiesFlow.value = storiesFlow.value.map { if (it.id == story.id) story else it }
        return Result.success(Unit)
    }

    override suspend fun toggleFavorite(userId: String, storyId: String, favorite: Boolean): Result<Unit> = Result.success(Unit)

    override suspend fun attachIllustrationPath(userId: String, storyId: String, chapterIndex: Int, path: String): Result<Unit> {
        storiesFlow.value = storiesFlow.value.map { s ->
            if (s.id == storyId) {
                val paths = s.imagePaths.toMutableList()
                while (paths.size <= chapterIndex) paths.add("")
                paths[chapterIndex] = path
                s.copy(imagePaths = paths)
            } else s
        }
        return Result.success(Unit)
    }

    override suspend fun attachCoverPath(userId: String, storyId: String, path: String): Result<Unit> {
        storiesFlow.value = storiesFlow.value.map { s ->
            if (s.id == storyId) s.copy(coverImagePath = path) else s
        }
        return Result.success(Unit)
    }

    override suspend fun deleteStory(userId: String, storyId: String): Result<Unit> = Result.success(Unit)
}

private class FakeCommunityRepo : CommunityRepository {
    var publishCount = 0
    var updateCount = 0
    override fun observeApprovedPublicStories(): Flow<List<PublicStory>> = MutableStateFlow(emptyList())
    override fun observePendingModerationStories(isAdmin: Boolean): Flow<List<PublicStory>> = MutableStateFlow(emptyList())
    override fun observeUserReaction(storyId: String, userId: String): Flow<StoryReaction?> = MutableStateFlow(null)
    override fun observeReports(userId: String, isAdmin: Boolean): Flow<List<ContentReport>> = MutableStateFlow(emptyList())

    override suspend fun publishStory(userId: String, authorLabel: String, story: Story): Result<String> {
        publishCount++
        return Result.success("pub_$publishCount")
    }

    override suspend fun updatePublishedStory(userId: String, publicStoryId: String, story: Story): Result<Unit> {
        updateCount++
        return Result.success(Unit)
    }

    override suspend fun toggleLike(storyId: String, userId: String, currentlyLiked: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun toggleCommunityFavorite(storyId: String, userId: String, currentlyFavorited: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun rateStory(storyId: String, userId: String, stars: Int): Result<Unit> = Result.success(Unit)
    override suspend fun reportStory(reporterUid: String, story: PublicStory, reason: String, details: String): Result<Unit> = Result.success(Unit)
    override suspend fun moderatePublicStory(storyId: String, approve: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun resolveReport(reportId: String, newStatus: ReportStatus): Result<Unit> = Result.success(Unit)
}

private class FakeStoryAi : AiStoryGenerator {
    override suspend fun generateStory(request: StoryGenerationRequest, onStreamingPreview: (String) -> Unit): Result<GeneratedStoryResult> {
        return Result.success(
            GeneratedStoryResult(
                title = "O Coelho Astronauta",
                summary = "Uma viagem doce pelas estrelas.",
                moralTheme = "Curiosidade",
                characterVisualGuide = "Coelho branco de capacete azul",
                chapters = listOf("Cap 1", "Cap 2", "Cap 3")
            )
        )
    }

    override suspend fun regenerateStory(story: Story, adjustmentPrompt: String, onStreamingPreview: (String) -> Unit): Result<GeneratedStoryResult> {
        return Result.success(
            GeneratedStoryResult(
                title = "Nova Versão Mágica",
                summary = "Versão atualizada com $adjustmentPrompt",
                moralTheme = "Paz",
                characterVisualGuide = "Coelho branco",
                chapters = listOf("Novo Cap 1", "Novo Cap 2", "Novo Cap 3")
            )
        )
    }

    override suspend fun regenerateChapter(story: Story, chapterIndex: Int, adjustmentPrompt: String): Result<String> {
        return Result.success("Capítulo reescrito com ajuste: $adjustmentPrompt")
    }

    override suspend fun generateRandomPrompt(): Result<String> = Result.success("Uma raposa que coleta nuvens")
}

private class FakeIllustrationAi : AiIllustrationGenerator {
    override suspend fun generateIllustration(
        storyId: String,
        chapterIndex: Int,
        scenePrompt: String,
        characterGuide: String,
        style: VisualStyle,
        customDirective: String,
        existingImagePath: String
    ): Result<String> {
        return Result.success("/tmp/fake_$chapterIndex.png")
    }

    override suspend fun generateCover(
        storyId: String,
        title: String,
        summary: String,
        characterGuide: String,
        genre: String,
        ageGroup: AgeGroup,
        style: VisualStyle,
        customDirective: String,
        existingCoverPath: String
    ): Result<String> {
        return Result.success("/tmp/fake_cover.png")
    }
}

private class FakeExporter : StoryExporter {
    override suspend fun exportStoryPdf(story: Story, format: ExportPageFormat, printOptimized: Boolean): Result<File> =
        Result.success(File("/tmp/test.pdf"))
    override suspend fun exportIllustrationPng(storyTitle: String, imagePath: String, chapterIndex: Int): Result<File> =
        Result.success(File("/tmp/test.png"))
    override suspend fun exportCoverPng(storyTitle: String, coverPath: String): Result<File> =
        Result.success(File("/tmp/test_cover.png"))
    override fun shareFile(file: File, mimeType: String, title: String) = Unit
    override fun shareText(title: String, body: String) = Unit
}

private class FakeNarrator : StoryNarrator {
    var lastSleepTimerMinutes: Int? = null
    override val state: StateFlow<NarrationPlaybackState> = MutableStateFlow(NarrationPlaybackState(isReady = true))
    override fun loadStory(chapters: List<String>) = Unit
    override fun playChapter(chapterIndex: Int) = Unit
    override fun pause() = Unit
    override fun resume() = Unit
    override fun stop() = Unit
    override fun setPreset(preset: NarrationVoicePreset) = Unit
    override fun setSpeed(speed: Float) = Unit
    override fun setSleepTimer(minutes: Int?) { lastSleepTimerMinutes = minutes }
    override fun release() = Unit
}

private class FakeStoryCompanionAi : StoryCompanionAi {
    var explainCalls = 0
    override suspend fun generateQuizAndConversation(story: Story): Result<StoryQuizResult> =
        Result.success(
            StoryQuizResult(
                questions = listOf(
                    StoryQuizQuestion(
                        question = "Qual o valor principal?",
                        options = listOf("Amizade", "Pressa", "Silêncio"),
                        correctIndex = 0,
                        explanation = "Os amigos se ajudaram."
                    )
                ),
                conversationPrompts = listOf("Como você ajuda seus amigos?")
            )
        )

    override suspend fun explainWord(word: String, contextSentence: String, ageGroup: AgeGroup): Result<MagicWordDefinition> {
        explainCalls++
        return Result.success(
            MagicWordDefinition(
                word = word.replaceFirstChar { it.uppercase() },
                syllables = "co-ra-gem",
                meaning = "Força para tentar algo novo.",
                exampleSentence = "Ele teve coragem.",
                funTip = "Palavra amiga!"
            )
        )
    }

    override suspend fun suggestBranchChoices(story: Story, chapterIndex: Int): Result<List<com.example.domain.model.StoryBranchChoice>> =
        Result.success(
            listOf(
                com.example.domain.model.StoryBranchChoice("b1", "Entrar na caverna", "Há um brilho azul lá dentro.", "Mistério"),
                com.example.domain.model.StoryBranchChoice("b2", "Seguir o riacho", "O som da água chama os amigos.", "Aventura")
            )
        )

    override suspend fun generateBranchChapter(story: Story, choice: com.example.domain.model.StoryBranchChoice): Result<String> =
        Result.success("Pipoca escolheu '${choice.label}' e descobriu uma surpresa maravilhosa!")
}

private class FakeAchievementsRepo : ReadingAchievementsRepository {
    override val allProgress = MutableStateFlow<Map<String, ChildAchievementProgress>>(emptyMap())

    override suspend fun markStoryCompleted(childKey: String, storyId: String) {
        update(childKey) { it.copy(completedStoryIds = it.completedStoryIds + storyId) }
    }

    override suspend fun markQuizCompleted(childKey: String, storyId: String) {
        update(childKey) { it.copy(quizCompletedStoryIds = it.quizCompletedStoryIds + storyId) }
    }

    override suspend fun recordExploredWord(childKey: String, word: String) {
        update(childKey) { it.copy(exploredWords = it.exploredWords + word.lowercase()) }
    }

    override suspend fun incrementNarrationSession(childKey: String) {
        update(childKey) { it.copy(narrationSessionsCount = it.narrationSessionsCount + 1) }
    }

    override suspend fun incrementSequelCreated(childKey: String) {
        update(childKey) { it.copy(sequelsCreatedCount = it.sequelsCreatedCount + 1) }
    }

    private fun update(childKey: String, transform: (ChildAchievementProgress) -> ChildAchievementProgress) {
        val current = allProgress.value.toMutableMap()
        current[childKey] = transform(current[childKey] ?: ChildAchievementProgress())
        allProgress.value = current
    }
}

private class FakeAdManager : AdMonetizationManager {
    var storyInterstitialCalls = 0
    var rewardedCalls = 0
    var testAdsEnabledFlag = true
    var nextOutcome: AdDisplayOutcome = AdDisplayOutcome.Completed

    override val isTestAdsEnabled: Boolean get() = testAdsEnabledFlag

    override fun warmUp() = Unit

    override fun setTestAdsEnabled(enabled: Boolean) {
        testAdsEnabledFlag = enabled
    }

    override suspend fun showStoryCreationInterstitial(activity: Activity?): AdDisplayOutcome {
        storyInterstitialCalls++
        return nextOutcome
    }

    override suspend fun showRewardedAd(activity: Activity?): AdDisplayOutcome {
        rewardedCalls++
        return nextOutcome
    }
}

private class FakePlayBillingService : PlayBillingService {
    private val _state = MutableStateFlow(BillingUiSnapshot(isBillingAvailable = true, isCatalogLoaded = true))
    override val state: StateFlow<BillingUiSnapshot> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BillingPurchaseEvent>(extraBufferCapacity = 16)
    override val events: Flow<BillingPurchaseEvent> = _events.asSharedFlow()

    var lastLaunchedTier: PlanTier? = null
    var lastLaunchedAnnual: Boolean? = null
    var lastLaunchedPack: CreditPack? = null
    var lastManagedTier: PlanTier? = null
    var refreshCalls = 0

    override fun startConnection(userId: String) = Unit

    override fun refreshCatalogAndPurchases() {
        refreshCalls++
    }

    override fun launchSubscriptionPurchase(
        activity: Activity?,
        tier: PlanTier,
        annualBilling: Boolean,
        userId: String
    ) {
        lastLaunchedTier = tier
        lastLaunchedAnnual = annualBilling
    }

    override fun launchCreditPackPurchase(activity: Activity?, pack: CreditPack, userId: String) {
        lastLaunchedPack = pack
    }

    override fun openSubscriptionManagement(activity: Activity?, tier: PlanTier) {
        lastManagedTier = tier
    }

    override fun release() = Unit

    fun emitEvent(event: BillingPurchaseEvent) {
        _events.tryEmit(event)
    }
}

private class FakeStorySoundPlayer : com.example.domain.service.StorySoundPlayer {
    private val _playing = MutableStateFlow<String?>(null)
    override val playingCueId: StateFlow<String?> = _playing.asStateFlow()
    val played = mutableListOf<Pair<com.example.domain.model.InteractiveSoundType, String?>>()
    override fun playSound(soundType: com.example.domain.model.InteractiveSoundType, cueId: String?) {
        played += soundType to cueId
        _playing.value = cueId
    }
    override fun stop() { _playing.value = null }
    override fun release() { _playing.value = null }
}

private class FakeParentVoiceEngine : com.example.domain.service.ParentVoiceEngine {
    private val _state = MutableStateFlow(com.example.domain.service.ParentVoicePlaybackState())
    override val state: StateFlow<com.example.domain.service.ParentVoicePlaybackState> = _state.asStateFlow()
    var started = false
    override fun startRecording(storageKey: String): Result<String> {
        started = true
        _state.value = _state.value.copy(isRecording = true, recordingTargetKey = storageKey)
        return Result.success("/tmp/$storageKey.m4a")
    }
    override fun stopRecording(): Result<Pair<String, Int>> {
        val key = _state.value.recordingTargetKey ?: "rec"
        _state.value = _state.value.copy(isRecording = false, recordingTargetKey = null)
        return Result.success("/tmp/$key.m4a" to 12)
    }
    override fun cancelRecording() { _state.value = _state.value.copy(isRecording = false, recordingTargetKey = null) }
    override fun playRecording(storageKey: String, filePath: String) {
        _state.value = _state.value.copy(isPlaying = true, playingKey = storageKey)
    }
    override fun stopPlayback() { _state.value = _state.value.copy(isPlaying = false, playingKey = null) }
    override fun deleteFile(filePath: String) = Unit
    override fun release() = Unit
}
