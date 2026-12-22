package com.example.domain.model

data class ParentVoiceRecording(
    val storyId: String,
    val chapterIndex: Int,
    val filePath: String,
    val durationSec: Int = 0,
    val recordedByLabel: String = "Mamãe/Papai",
    val recordedAtEpochMs: Long = System.currentTimeMillis()
) {
    val storageKey: String
        get() = "${storyId}_ch$chapterIndex"
}

data class StoryBranchChoice(
    val id: String,
    val label: String,
    val shortPreview: String,
    val toneHint: String = ""
)

data class SavedCharacter(
    val id: String,
    val name: String,
    val speciesOrRole: String,
    val appearance: String,
    val personality: String,
    val catchphrase: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    fun toPromptSummary(): String = buildString {
        append(name)
        if (speciesOrRole.isNotBlank()) append(" ($speciesOrRole)")
        if (appearance.isNotBlank()) append(" — visual: $appearance")
        if (personality.isNotBlank()) append(" — jeito: $personality")
        if (catchphrase.isNotBlank()) append(" — bordão: \"$catchphrase\"")
    }
}

sealed interface ParentVoiceQuotaCheck {
    data object Allowed : ParentVoiceQuotaCheck
    data object RequiresPaidPlan : ParentVoiceQuotaCheck
    data class LimitReached(val tier: PlanTier, val limit: Int) : ParentVoiceQuotaCheck
}

sealed interface StoryBranchQuotaCheck {
    data object Allowed : StoryBranchQuotaCheck
    data object RequiresPaidPlan : StoryBranchQuotaCheck
    data class LimitReached(val tier: PlanTier, val limit: Int) : StoryBranchQuotaCheck
}

sealed interface CharacterVaultQuotaCheck {
    data object Allowed : CharacterVaultQuotaCheck
    data class LimitReached(val tier: PlanTier, val limit: Int) : CharacterVaultQuotaCheck
}
