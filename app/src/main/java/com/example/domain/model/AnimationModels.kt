package com.example.domain.model

enum class AnimationMood(val labelPt: String) {
    SUNNY_DAY("Dia Ensolarado"),
    STARRY_NIGHT("Noite Estrelada"),
    MAGIC_FOREST("Floresta Mágica"),
    OCEAN_BREEZE("Brisa do Mar"),
    SUNSET_WARM("Pôr do Sol Dourado"),
    CLOUDY_DREAM("Nuvem de Sonhos"),
    COZY_BEDTIME("Hora de Dormir");

    companion object {
        fun fromRaw(raw: String?): AnimationMood =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MAGIC_FOREST
    }
}

enum class AnimationCameraMotion {
    ZOOM_IN,
    ZOOM_OUT,
    PAN_LEFT,
    PAN_RIGHT,
    FLOAT_GENTLE;

    companion object {
        fun fromRaw(raw: String?): AnimationCameraMotion =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ZOOM_IN
    }
}

enum class AnimationParticleType {
    SPARKLES,
    STARS,
    FIREFLIES,
    PETALS,
    RAINDROPS,
    SNOWFLAKES,
    BUBBLES,
    LEAVES,
    CLOUDS,
    HEARTS;

    companion object {
        fun fromRaw(raw: String?): AnimationParticleType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: SPARKLES
    }
}

enum class AnimationPropType {
    CASTLE,
    MOON,
    SUN,
    BUTTERFLY,
    BIRD,
    RAINBOW,
    ROCKET,
    HEART,
    STAR,
    FLOWER,
    CLOUD,
    MUSIC_NOTE;

    companion object {
        fun fromRaw(raw: String?): AnimationPropType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: STAR
    }
}

enum class AnimationTransitionType {
    FADE,
    SLIDE_LEFT,
    ZOOM_CROSS;

    companion object {
        fun fromRaw(raw: String?): AnimationTransitionType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: FADE
    }
}

data class AnimationSceneSpec(
    val chapterIndex: Int,
    val title: String,
    val mood: AnimationMood = AnimationMood.MAGIC_FOREST,
    val cameraMotion: AnimationCameraMotion = AnimationCameraMotion.ZOOM_IN,
    val particleType: AnimationParticleType = AnimationParticleType.SPARKLES,
    val propType: AnimationPropType = AnimationPropType.STAR,
    val transition: AnimationTransitionType = AnimationTransitionType.FADE,
    val beats: List<String> = emptyList(),
    val suggestedSoundId: String = "",
    val durationSeconds: Int = 10
)

data class StoryAnimationRecord(
    val storyId: String,
    val isFullStory: Boolean,
    val chapterIndex: Int, // -1 for full story
    val scenes: List<AnimationSceneSpec>,
    val createdAtEpochMs: Long = 0L
) {
    val storageKey: String
        get() = if (isFullStory) "${storyId}_full" else "${storyId}_ch$chapterIndex"
}

data class WeeklyAnimationUsage(
    val weekResetEpochMs: Long = 0L,
    val chapterAnimationsUsed: Int = 0,
    val fullStoryAnimationsUsed: Int = 0
)

sealed interface AnimationQuotaCheck {
    data object Allowed : AnimationQuotaCheck
    data object RequiresPaidPlan : AnimationQuotaCheck
    data class NeedsRewardedAd(
        val isFullStory: Boolean,
        val isOverLimit: Boolean,
        val weeklyUsed: Int,
        val weeklyLimit: Int
    ) : AnimationQuotaCheck
}

data class PendingAnimationAdAction(
    val story: Story,
    val isFullStory: Boolean,
    val chapterIndex: Int,
    val isOverLimit: Boolean,
    val weeklyUsed: Int,
    val weeklyLimit: Int,
    val regenerate: Boolean
)
