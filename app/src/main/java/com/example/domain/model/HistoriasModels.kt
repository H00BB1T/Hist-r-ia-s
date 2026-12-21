package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AgeGroup(val labelPt: String, val descriptionPt: String) {
    AGE_3_5("3–5 anos", "Frases curtas, rimas suaves e vocabulário simples"),
    AGE_6_8("6–8 anos", "Aventuras lúdicas, diálogos leves e descobertas"),
    AGE_9_12("9–12 anos", "Tramas ricas, mistérios positivos e reflexão");

    companion object {
        fun fromRaw(raw: String?): AgeGroup =
            entries.firstOrNull { it.name == raw } ?: AGE_6_8
    }
}

enum class StoryLength(val labelPt: String, val chapterCount: Int, val wordsHint: String) {
    SHORT("Curta", 3, "3 capítulos curtos (~350 palavras)"),
    MEDIUM("Média", 5, "5 capítulos envolventes (~700 palavras)"),
    LONG("Longa", 7, "7 capítulos detalhados (~1.100 palavras)");

    companion object {
        fun fromRaw(raw: String?): StoryLength =
            entries.firstOrNull { it.name == raw } ?: SHORT
    }
}

enum class VisualStyle(
    val labelPt: String,
    val promptDirective: String,
    val minTier: PlanTier
) {
    STORYBOOK_2D(
        "Ilustração infantil 2D",
        "Original whimsical 2D children's storybook illustration, soft hand-drawn outlines, warm expressive colors, no text",
        PlanTier.FREE
    ),
    CARTOON_3D(
        "Desenho animado 3D",
        "Original charming 3D clay-and-storybook animated style, soft cinematic studio lighting, rounded friendly shapes, no text",
        PlanTier.FREE
    ),
    WATERCOLOR(
        "Aquarela",
        "Original delicate hand-painted watercolor on textured cotton paper, gentle pastel washes, dreamy children's book art, no text",
        PlanTier.FREE
    ),
    CLASSIC_BOOK(
        "Livro infantil clássico",
        "Original timeless classic picture book gouache and ink illustration, rich warm tones, cozy vintage charm, no text",
        PlanTier.PREMIUM
    ),
    FANTASY_ADVENTURE(
        "Fantasia e aventura",
        "Original vibrant fantasy adventure children's book art, glowing magical light, lush enchanted scenery, no text",
        PlanTier.PREMIUM
    ),
    EDUCATIONAL(
        "Ilustração educativa",
        "Original crisp educational children's book illustration, clear friendly visual storytelling, bright inviting palette, no text",
        PlanTier.PREMIUM
    ),
    MINIMALIST(
        "Artístico minimalista",
        "Original minimalist Nordic children's picture book art, clean geometric organic shapes, calm harmonious palette, no text",
        PlanTier.PREMIUM_PLUS
    );

    companion object {
        fun fromLabelOrName(raw: String?): VisualStyle =
            entries.firstOrNull { it.labelPt == raw || it.name == raw } ?: STORYBOOK_2D
    }
}

enum class StoryGenre(val labelPt: String) {
    AVENTURA("Aventura"),
    FANTASIA("Fantasia"),
    AMIZADE("Amizade"),
    EDUCACAO("Educação"),
    ANIMAIS("Animais"),
    SONO("Contos de dormir"),
    FAMILIA("Valores familiares"),
    ESPIRITUALIDADE("Valores e fé"),
    NATUREZA("Natureza e ciência")
}

enum class PlanTier(
    val displayName: String,
    val monthlyPriceBrl: Double,
    val annualPriceBrl: Double,
    val badgeText: String,
    val playProductId: String?
) {
    FREE("Gratuito", 0.0, 0.0, "Plano Inicial", null),
    PREMIUM("Premium", 24.90, 239.00, "Mais Popular", "historias_premium"),
    PREMIUM_PLUS("Premium Plus", 49.90, 479.00, "Estúdio Completo", "historias_premium_plus");

    companion object {
        fun fromRaw(raw: String?): PlanTier =
            entries.firstOrNull { it.name == raw } ?: FREE

        fun fromPlayProductId(productId: String?): PlanTier? =
            entries.firstOrNull { it.playProductId != null && it.playProductId == productId }
    }
}

enum class ExportPageFormat(val labelPt: String, val widthPt: Int, val heightPt: Int) {
    A4("Folha A4 (210 × 297 mm)", 595, 842),
    KIDS_BOOK("Livro Infantil Quadrado", 612, 612),
    PRINT_BOOK("Livro Ilustrado Paisagem", 792, 612)
}

enum class NarrationVoicePreset(val labelPt: String, val pitch: Float, val rate: Float) {
    WARM_MOTHER("Contadora Suave (Adulta)", 1.05f, 0.92f),
    CALM_FATHER("Contador Acolhedor (Adulto)", 0.85f, 0.90f),
    PLAYFUL_CHILD("Voz Infantil Alegre", 1.28f, 1.0f),
    BEDTIME_WHISPER("Modo Ninar Calmo", 0.96f, 0.80f)
}

enum class TransactionType {
    PLAN_UPGRADE,
    PLAN_DOWNGRADE,
    CREDIT_PACK,
    REWARDED_CREDIT,
    PLAN_CANCEL
}

enum class ModerationStatus {
    APPROVED,
    PENDING_REVIEW,
    REMOVED;

    companion object {
        fun fromRaw(raw: String?): ModerationStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_REVIEW
    }
}

enum class ReportStatus {
    OPEN,
    REVIEWED,
    DISMISSED,
    REMOVED;

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

data class CreditPack(
    val id: String,
    val title: String,
    val imageCredits: Int,
    val priceBrl: Double,
    val subtitle: String,
    val playProductId: String = "historias_$id"
)

data class StoryGenerationRequest(
    val prompt: String,
    val ageGroup: AgeGroup,
    val genre: StoryGenre,
    val length: StoryLength,
    val visualStyle: VisualStyle,
    val characterNames: String,
    val traits: String,
    val setting: String,
    val moralTheme: String,
    val continuationContext: String = ""
)

data class GeneratedStoryResult(
    val title: String,
    val summary: String,
    val moralTheme: String,
    val characterVisualGuide: String,
    val chapters: List<String>
)

data class StoryQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class StoryQuizResult(
    val questions: List<StoryQuizQuestion>,
    val conversationPrompts: List<String>
)

data class MagicWordDefinition(
    val word: String,
    val syllables: String,
    val meaning: String,
    val exampleSentence: String,
    val funTip: String
)

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val planTier: String = PlanTier.FREE.name,
    val weeklyStoriesUsed: Long = 0L,
    val weeklyImagesUsed: Long = 0L,
    val weeklyNarrationsUsed: Long = 0L,
    val weeklyExportsUsed: Long = 0L,
    val extraImageCredits: Long = 0L,
    val weekResetEpochMs: Long = 0L,
    val parentalPinHash: String = "",
    val allowCommunityPublishing: Boolean = true,
    val allowChildPublicBrowsing: Boolean = true,
    val lgpdConsentAccepted: Boolean = false,
    val activeChildId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val tierEnum: PlanTier get() = PlanTier.fromRaw(planTier)
}

@Keep
@IgnoreExtraProperties
data class ChildProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val ageGroup: String = AgeGroup.AGE_6_8.name,
    val avatarColor: String = "#3D3483",
    val favoriteGenre: String = StoryGenre.FANTASIA.labelPt,
    val safeModeStrict: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val ageGroupEnum: AgeGroup get() = AgeGroup.fromRaw(ageGroup)
}

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val userId: String = "",
    val childId: String = "",
    val title: String = "",
    val summary: String = "",
    val prompt: String = "",
    val ageGroup: String = AgeGroup.AGE_6_8.name,
    val genre: String = StoryGenre.FANTASIA.labelPt,
    val length: String = StoryLength.SHORT.name,
    val visualStyle: String = VisualStyle.STORYBOOK_2D.labelPt,
    val characterNames: String = "",
    val moralTheme: String = "",
    val chapters: List<String> = emptyList(),
    val imagePaths: List<String> = emptyList(),
    val coverImagePath: String = "",
    val published: Boolean = false,
    val publishedStoryId: String = "",
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val ageGroupEnum: AgeGroup get() = AgeGroup.fromRaw(ageGroup)
    @get:Exclude
    val lengthEnum: StoryLength get() = StoryLength.fromRaw(length)
    @get:Exclude
    val visualStyleEnum: VisualStyle get() = VisualStyle.fromLabelOrName(visualStyle)
    @get:Exclude
    val effectiveCoverPath: String?
        get() = coverImagePath.takeIf { it.isNotBlank() } ?: imagePaths.firstOrNull { it.isNotBlank() }
}

@Keep
@IgnoreExtraProperties
data class AccountTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.CREDIT_PACK.name,
    val description: String = "",
    val amountBrl: Double = 0.0,
    val creditsDelta: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicStory(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorLabel: String = "",
    val title: String = "",
    val summary: String = "",
    val prompt: String = "",
    val ageGroup: String = AgeGroup.AGE_6_8.name,
    val genre: String = StoryGenre.FANTASIA.labelPt,
    val visualStyle: String = VisualStyle.STORYBOOK_2D.labelPt,
    val chapters: List<String> = emptyList(),
    val likesCount: Long = 0L,
    val favoritesCount: Long = 0L,
    val ratingSum: Long = 0L,
    val ratingCount: Long = 0L,
    val moderationStatus: String = ModerationStatus.APPROVED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val ageGroupEnum: AgeGroup get() = AgeGroup.fromRaw(ageGroup)
    val averageRating: Double
        get() = if (ratingCount > 0) ratingSum.toDouble() / ratingCount.toDouble() else 0.0
}

@Keep
@IgnoreExtraProperties
data class StoryReaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val liked: Boolean = false,
    val favorited: Boolean = false,
    val rating: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val storyId: String = "",
    val storyTitle: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = ReportStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemotePlanConfig(
    @DocumentId val id: String = "plans",
    val freeWeeklyStories: Long = 3L,
    val freeWeeklyImages: Long = 6L,
    val freeWeeklyNarrations: Long = 2L,
    val freeWeeklyExports: Long = 2L,
    val premiumWeeklyStories: Long = 15L,
    val premiumWeeklyImages: Long = 30L,
    val premiumWeeklyNarrations: Long = 15L,
    val premiumPlusWeeklyStories: Long = 40L,
    val premiumPlusWeeklyImages: Long = 100L,
    val premiumPlusWeeklyNarrations: Long = 40L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
