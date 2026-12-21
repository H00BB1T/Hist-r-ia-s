package com.example.domain.model

enum class StickerCategory(val labelPt: String) {
    READING("Leitura"),
    CREATION("Criação"),
    ART("Arte"),
    DISCOVERY("Descoberta")
}

enum class StickerId(
    val titlePt: String,
    val descriptionPt: String,
    val category: StickerCategory,
    val targetCount: Int
) {
    FIRST_STORY(
        titlePt = "Primeiro Capítulo",
        descriptionPt = "Crie a sua primeira história mágica.",
        category = StickerCategory.CREATION,
        targetCount = 1
    ),
    WORLD_EXPLORER(
        titlePt = "Explorador de Mundos",
        descriptionPt = "Crie 3 histórias diferentes neste perfil.",
        category = StickerCategory.CREATION,
        targetCount = 3
    ),
    YOUNG_AUTHOR(
        titlePt = "Autor Mirim",
        descriptionPt = "Alcance 5 histórias na sua estante.",
        category = StickerCategory.CREATION,
        targetCount = 5
    ),
    HEART_OF_READER(
        titlePt = "Coração de Leitor",
        descriptionPt = "Conclua a leitura de 1 história até o final.",
        category = StickerCategory.READING,
        targetCount = 1
    ),
    LITTLE_ILLUSTRATOR(
        titlePt = "Pequeno Ilustrador",
        descriptionPt = "Gere a primeira capa ou ilustração com IA.",
        category = StickerCategory.ART,
        targetCount = 1
    ),
    ENCHANTED_GALLERY(
        titlePt = "Galeria Encantada",
        descriptionPt = "Colecione 5 ilustrações ou capas criadas.",
        category = StickerCategory.ART,
        targetCount = 5
    ),
    COMPLETE_BOOK(
        titlePt = "Livro Completo",
        descriptionPt = "Ilustre a capa e todos os capítulos de 1 história.",
        category = StickerCategory.ART,
        targetCount = 1
    ),
    SEQUEL_MASTER(
        titlePt = "Mestre das Continuações",
        descriptionPt = "Crie uma continuação (Episódio 2) de uma história.",
        category = StickerCategory.CREATION,
        targetCount = 1
    ),
    WORD_DETECTIVE(
        titlePt = "Detetive das Palavras",
        descriptionPt = "Descubra 3 palavras no Dicionário Mágico.",
        category = StickerCategory.DISCOVERY,
        targetCount = 3
    ),
    QUIZ_GENIUS(
        titlePt = "Gênio do Quiz",
        descriptionPt = "Complete o quiz divertido de 1 história.",
        category = StickerCategory.DISCOVERY,
        targetCount = 1
    ),
    STAR_LISTENER(
        titlePt = "Ouvinte das Estrelas",
        descriptionPt = "Ouça 2 narrações em voz alta.",
        category = StickerCategory.READING,
        targetCount = 2
    ),
    COMMUNITY_STAR(
        titlePt = "Estrela da Comunidade",
        descriptionPt = "Publique 1 história para outras famílias.",
        category = StickerCategory.READING,
        targetCount = 1
    )
}

data class ChildAchievementProgress(
    val completedStoryIds: Set<String> = emptySet(),
    val quizCompletedStoryIds: Set<String> = emptySet(),
    val exploredWords: Set<String> = emptySet(),
    val narrationSessionsCount: Int = 0,
    val sequelsCreatedCount: Int = 0
)

data class StickerStatus(
    val sticker: StickerId,
    val currentProgress: Int,
    val targetProgress: Int
) {
    val isUnlocked: Boolean get() = currentProgress >= targetProgress
    val progressFraction: Float
        get() = if (targetProgress <= 0) 1f else (currentProgress.toFloat() / targetProgress.toFloat()).coerceIn(0f, 1f)
}

data class ReaderRank(
    val titlePt: String,
    val subtitlePt: String,
    val minStickers: Int
)

object ReadingAchievementsEngine {
    val ranks = listOf(
        ReaderRank("Pequeno Aprendiz", "Começando a jornada mágica", 0),
        ReaderRank("Explorador Curioso", "Desbravando livros e palavras", 3),
        ReaderRank("Contador de Histórias", "Criando mundos encantados", 6),
        ReaderRank("Mestre da Imaginação", "Uma biblioteca digna de lendas!", 10)
    )

    fun currentRank(unlockedCount: Int): ReaderRank =
        ranks.lastOrNull { unlockedCount >= it.minStickers } ?: ranks.first()

    fun evaluate(
        storiesForChild: List<Story>,
        progress: ChildAchievementProgress
    ): List<StickerStatus> {
        val storyCount = storiesForChild.size
        val totalArts = storiesForChild.sumOf { story ->
            val coverCount = if (story.coverImagePath.isNotBlank()) 1 else 0
            val chapterArts = story.imagePaths.count { it.isNotBlank() }
            coverCount + chapterArts
        }
        val completeBooks = storiesForChild.count { story ->
            story.chapters.isNotEmpty() &&
                story.coverImagePath.isNotBlank() &&
                story.chapters.indices.all { idx -> story.imagePaths.getOrNull(idx).orEmpty().isNotBlank() }
        }
        val publishedCount = storiesForChild.count { it.published }
        val inferredSequels = storiesForChild.count { story ->
            val lowerTitle = story.title.lowercase()
            val lowerPrompt = story.prompt.lowercase()
            "continuação" in lowerPrompt || "episódio 2" in lowerTitle || "parte 2" in lowerTitle
        }
        val sequelsCount = maxOf(progress.sequelsCreatedCount, inferredSequels)

        return StickerId.entries.map { sticker ->
            val current = when (sticker) {
                StickerId.FIRST_STORY,
                StickerId.WORLD_EXPLORER,
                StickerId.YOUNG_AUTHOR -> storyCount
                StickerId.HEART_OF_READER -> progress.completedStoryIds.size
                StickerId.LITTLE_ILLUSTRATOR,
                StickerId.ENCHANTED_GALLERY -> totalArts
                StickerId.COMPLETE_BOOK -> completeBooks
                StickerId.SEQUEL_MASTER -> sequelsCount
                StickerId.WORD_DETECTIVE -> progress.exploredWords.size
                StickerId.QUIZ_GENIUS -> progress.quizCompletedStoryIds.size
                StickerId.STAR_LISTENER -> progress.narrationSessionsCount
                StickerId.COMMUNITY_STAR -> publishedCount
            }
            StickerStatus(
                sticker = sticker,
                currentProgress = current.coerceAtMost(sticker.targetCount),
                targetProgress = sticker.targetCount
            )
        }
    }

    fun unlockedIds(
        storiesForChild: List<Story>,
        progress: ChildAchievementProgress
    ): Set<StickerId> = evaluate(storiesForChild, progress)
        .filter { it.isUnlocked }
        .map { it.sticker }
        .toSet()
}
