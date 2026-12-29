package com.example.domain.service

import com.example.domain.model.AnimationQuotaCheck
import com.example.domain.model.CharacterVaultQuotaCheck
import com.example.domain.model.CreditPack
import com.example.domain.model.ParentVoiceQuotaCheck
import com.example.domain.model.PlanTier
import com.example.domain.model.RemotePlanConfig
import com.example.domain.model.SoundCueQuotaCheck
import com.example.domain.model.StoryBranchQuotaCheck
import com.example.domain.model.UserAccount
import com.example.domain.model.VisualStyle

data class PlanQuotaSnapshot(
    val tier: PlanTier,
    val weeklyStoryLimit: Int,
    val weeklyImageLimit: Int,
    val weeklyNarrationLimit: Int,
    val weeklyExportLimit: Int, // -1 means fair-use unlimited
    val requiresAdForStories: Boolean,
    val requiresRewardedAdForImages: Boolean,
    val maxInteractiveSoundsPerStory: Int,
    val requiresRewardedAdForSounds: Boolean,
    val maxParentRecordings: Int, // 0 = blocked, -1 = unlimited (fair use)
    val maxBranchChoicesPerStory: Int, // 0 = blocked
    val maxSavedCharacters: Int,
    val weeklyChapterAnimationsLimit: Int,
    val weeklyFullStoryAnimationsLimit: Int, // 0 = paid only
    val requiresRewardedAdForAnimations: Boolean,
    val imageResolutionLabel: String,
    val estimatedUnitCostBrl: Double,
    val estimatedMarginPercent: Int
)

sealed interface QuotaCheckResult {
    data object Allowed : QuotaCheckResult
    data object NeedsStoryAd : QuotaCheckResult
    data object NeedsRewardedAd : QuotaCheckResult
    data class NeedsOverLimitAds(
        val tier: PlanTier,
        val weeklyUsed: Int,
        val weeklyLimit: Int
    ) : QuotaCheckResult
    data class Denied(val message: String) : QuotaCheckResult
}

object QuotaAndPlanPolicy {
    private const val ONE_WEEK_MS = 7L * 24L * 60L * 60L * 1000L

    val creditPacks = listOf(
        CreditPack("pack_10", "Pacote Estrelinha", 10, 9.90, "10 ilustrações extras em qualquer plano"),
        CreditPack("pack_30", "Pacote Aventura", 30, 24.90, "30 ilustrações extras (economize 16%)"),
        CreditPack("pack_80", "Pacote Biblioteca", 80, 54.90, "80 ilustrações extras para famílias e escolas")
    )

    fun quotaForTier(tier: PlanTier, config: RemotePlanConfig): PlanQuotaSnapshot = when (tier) {
        PlanTier.FREE -> PlanQuotaSnapshot(
            tier = PlanTier.FREE,
            weeklyStoryLimit = config.freeWeeklyStories.toInt(),
            weeklyImageLimit = config.freeWeeklyImages.toInt(),
            weeklyNarrationLimit = config.freeWeeklyNarrations.toInt(),
            weeklyExportLimit = config.freeWeeklyExports.toInt(),
            requiresAdForStories = true,
            requiresRewardedAdForImages = true,
            maxInteractiveSoundsPerStory = 2,
            requiresRewardedAdForSounds = true,
            maxParentRecordings = 0,
            maxBranchChoicesPerStory = 0,
            maxSavedCharacters = 2,
            weeklyChapterAnimationsLimit = 2,
            weeklyFullStoryAnimationsLimit = 0,
            requiresRewardedAdForAnimations = true,
            imageResolutionLabel = "Padrão 1K (Famílias)",
            estimatedUnitCostBrl = 1.15,
            estimatedMarginPercent = 0
        )
        PlanTier.PREMIUM -> PlanQuotaSnapshot(
            tier = PlanTier.PREMIUM,
            weeklyStoryLimit = config.premiumWeeklyStories.toInt(),
            weeklyImageLimit = config.premiumWeeklyImages.toInt(),
            weeklyNarrationLimit = config.premiumWeeklyNarrations.toInt(),
            weeklyExportLimit = 25,
            requiresAdForStories = false,
            requiresRewardedAdForImages = false,
            maxInteractiveSoundsPerStory = 6,
            requiresRewardedAdForSounds = false,
            maxParentRecordings = 5,
            maxBranchChoicesPerStory = 3,
            maxSavedCharacters = 10,
            weeklyChapterAnimationsLimit = 5,
            weeklyFullStoryAnimationsLimit = 2,
            requiresRewardedAdForAnimations = false,
            imageResolutionLabel = "Alta Definição 1K",
            estimatedUnitCostBrl = 8.40,
            estimatedMarginPercent = 66
        )
        PlanTier.PREMIUM_PLUS -> PlanQuotaSnapshot(
            tier = PlanTier.PREMIUM_PLUS,
            weeklyStoryLimit = config.premiumPlusWeeklyStories.toInt(),
            weeklyImageLimit = config.premiumPlusWeeklyImages.toInt(),
            weeklyNarrationLimit = config.premiumPlusWeeklyNarrations.toInt(),
            weeklyExportLimit = -1,
            requiresAdForStories = false,
            requiresRewardedAdForImages = false,
            maxInteractiveSoundsPerStory = 12,
            requiresRewardedAdForSounds = false,
            maxParentRecordings = -1,
            maxBranchChoicesPerStory = 6,
            maxSavedCharacters = 30,
            weeklyChapterAnimationsLimit = 12,
            weeklyFullStoryAnimationsLimit = 6,
            requiresRewardedAdForAnimations = false,
            imageResolutionLabel = "Qualidade Estúdio Prioritária",
            estimatedUnitCostBrl = 21.50,
            estimatedMarginPercent = 57
        )
    }

    fun shouldResetWeeklyUsage(account: UserAccount, nowEpochMs: Long): Boolean {
        return account.weekResetEpochMs <= 0L || (nowEpochMs - account.weekResetEpochMs) >= ONE_WEEK_MS
    }

    fun canCreateStory(
        account: UserAccount,
        config: RemotePlanConfig,
        adConfirmed: Boolean = false
    ): QuotaCheckResult {
        val quota = quotaForTier(account.tierEnum, config)
        if (account.weeklyStoriesUsed >= quota.weeklyStoryLimit) {
            return QuotaCheckResult.Denied(
                "Limite semanal de ${quota.weeklyStoryLimit} histórias atingido no plano ${quota.tier.displayName}. Faça upgrade ou aguarde a renovação semanal."
            )
        }
        if (quota.requiresAdForStories && !adConfirmed) {
            return QuotaCheckResult.NeedsStoryAd
        }
        return QuotaCheckResult.Allowed
    }

    fun canGenerateImage(
        account: UserAccount,
        config: RemotePlanConfig,
        style: VisualStyle,
        adConfirmed: Boolean
    ): QuotaCheckResult {
        val tier = account.tierEnum
        if (tier.ordinal < style.minTier.ordinal) {
            return QuotaCheckResult.Denied(
                "O estilo '${style.labelPt}' está disponível a partir do plano ${style.minTier.displayName}."
            )
        }
        if (account.extraImageCredits > 0L) {
            return QuotaCheckResult.Allowed
        }
        val quota = quotaForTier(tier, config)
        if (account.weeklyImagesUsed >= quota.weeklyImageLimit) {
            return QuotaCheckResult.NeedsOverLimitAds(
                tier = tier,
                weeklyUsed = account.weeklyImagesUsed.toInt(),
                weeklyLimit = quota.weeklyImageLimit
            )
        }
        if (quota.requiresRewardedAdForImages && !adConfirmed) {
            return QuotaCheckResult.NeedsRewardedAd
        }
        return QuotaCheckResult.Allowed
    }

    fun canNarrate(account: UserAccount, config: RemotePlanConfig): QuotaCheckResult {
        val quota = quotaForTier(account.tierEnum, config)
        return if (account.weeklyNarrationsUsed < quota.weeklyNarrationLimit) {
            QuotaCheckResult.Allowed
        } else {
            QuotaCheckResult.Denied(
                "Limite semanal de ${quota.weeklyNarrationLimit} narrações atingido no plano ${quota.tier.displayName}."
            )
        }
    }

    fun canExport(account: UserAccount, config: RemotePlanConfig): QuotaCheckResult {
        val quota = quotaForTier(account.tierEnum, config)
        if (quota.weeklyExportLimit < 0) return QuotaCheckResult.Allowed
        return if (account.weeklyExportsUsed < quota.weeklyExportLimit) {
            QuotaCheckResult.Allowed
        } else {
            QuotaCheckResult.Denied(
                "Limite semanal de ${quota.weeklyExportLimit} exportações atingido no plano ${quota.tier.displayName}."
            )
        }
    }

    fun nearLimitWarnings(account: UserAccount, config: RemotePlanConfig): List<String> {
        val quota = quotaForTier(account.tierEnum, config)
        val warnings = mutableListOf<String>()
        if (quota.weeklyStoryLimit > 0 && account.weeklyStoriesUsed >= (quota.weeklyStoryLimit - 1).coerceAtLeast(1)) {
            warnings += "Histórias semanais quase no limite (${account.weeklyStoriesUsed}/${quota.weeklyStoryLimit})."
        }
        if (quota.weeklyImageLimit > 0 && account.extraImageCredits == 0L &&
            account.weeklyImagesUsed >= (quota.weeklyImageLimit * 0.8).toInt()
        ) {
            warnings += "Ilustrações semanais próximas do limite (${account.weeklyImagesUsed}/${quota.weeklyImageLimit})."
        }
        return warnings
    }

    fun maxInteractiveSoundsForTier(tier: PlanTier, config: RemotePlanConfig = RemotePlanConfig()): Int =
        quotaForTier(tier, config).maxInteractiveSoundsPerStory

    fun canAddInteractiveSound(
        tier: PlanTier,
        currentSoundCount: Int,
        config: RemotePlanConfig = RemotePlanConfig(),
        adConfirmed: Boolean = false
    ): SoundCueQuotaCheck {
        val quota = quotaForTier(tier, config)
        if (currentSoundCount >= quota.maxInteractiveSoundsPerStory) {
            return SoundCueQuotaCheck.LimitReached(
                tier = tier,
                limit = quota.maxInteractiveSoundsPerStory
            )
        }
        if (quota.requiresRewardedAdForSounds && !adConfirmed) {
            return SoundCueQuotaCheck.NeedsRewardedAd(
                limit = quota.maxInteractiveSoundsPerStory,
                currentCount = currentSoundCount
            )
        }
        return SoundCueQuotaCheck.Allowed
    }

    fun canRecordParentVoice(
        tier: PlanTier,
        currentRecordingCount: Int,
        isReplacingExisting: Boolean = false,
        config: RemotePlanConfig = RemotePlanConfig()
    ): ParentVoiceQuotaCheck {
        val max = quotaForTier(tier, config).maxParentRecordings
        if (max == 0) return ParentVoiceQuotaCheck.RequiresPaidPlan
        if (max < 0 || isReplacingExisting) return ParentVoiceQuotaCheck.Allowed
        return if (currentRecordingCount < max) {
            ParentVoiceQuotaCheck.Allowed
        } else {
            ParentVoiceQuotaCheck.LimitReached(tier = tier, limit = max)
        }
    }

    fun canUseStoryBranch(
        tier: PlanTier,
        branchesAlreadyAdded: Int,
        config: RemotePlanConfig = RemotePlanConfig()
    ): StoryBranchQuotaCheck {
        val max = quotaForTier(tier, config).maxBranchChoicesPerStory
        if (max == 0) return StoryBranchQuotaCheck.RequiresPaidPlan
        return if (branchesAlreadyAdded < max) {
            StoryBranchQuotaCheck.Allowed
        } else {
            StoryBranchQuotaCheck.LimitReached(tier = tier, limit = max)
        }
    }

    fun canSaveCharacter(
        tier: PlanTier,
        currentCount: Int,
        config: RemotePlanConfig = RemotePlanConfig()
    ): CharacterVaultQuotaCheck {
        val max = quotaForTier(tier, config).maxSavedCharacters
        return if (currentCount < max) {
            CharacterVaultQuotaCheck.Allowed
        } else {
            CharacterVaultQuotaCheck.LimitReached(tier = tier, limit = max)
        }
    }

    fun canCreateAnimation(
        tier: PlanTier,
        isFullStory: Boolean,
        weeklyUsed: Int,
        config: RemotePlanConfig = RemotePlanConfig(),
        adConfirmed: Boolean = false
    ): AnimationQuotaCheck {
        val quota = quotaForTier(tier, config)
        val limit = if (isFullStory) quota.weeklyFullStoryAnimationsLimit else quota.weeklyChapterAnimationsLimit
        if (isFullStory && limit == 0) {
            return AnimationQuotaCheck.RequiresPaidPlan
        }
        val isOverLimit = weeklyUsed >= limit
        if ((quota.requiresRewardedAdForAnimations || isOverLimit) && !adConfirmed) {
            return AnimationQuotaCheck.NeedsRewardedAd(
                isFullStory = isFullStory,
                isOverLimit = isOverLimit,
                weeklyUsed = weeklyUsed,
                weeklyLimit = limit
            )
        }
        return AnimationQuotaCheck.Allowed
    }
}
