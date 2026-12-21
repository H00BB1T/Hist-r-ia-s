package com.example.domain.model

enum class InteractiveSoundType(
    val labelPt: String,
    val categoryPt: String,
    val emoji: String,
    val promptHint: String
) {
    MAGIC_SPARKLE(
        labelPt = "Brilho Mágico",
        categoryPt = "Magia",
        emoji = "✨",
        promptHint = "feitiço, varinha, estrela brilhando, descoberta mágica"
    ),
    HAPPY_CHIME(
        labelPt = "Sino Alegre",
        categoryPt = "Magia",
        emoji = "🔔",
        promptHint = "comemoração, abraço, conquista, final feliz"
    ),
    MUSIC_BOX(
        labelPt = "Caixinha de Música",
        categoryPt = "Magia",
        emoji = "🎵",
        promptHint = "sonho, ninar, paz, momento emocionante"
    ),
    SOFT_RAIN(
        labelPt = "Chuva Suave",
        categoryPt = "Natureza",
        emoji = "🌧️",
        promptHint = "chuva, nuvem chovendo, gotinhas na janela"
    ),
    THUNDER(
        labelPt = "Trovão Distante",
        categoryPt = "Natureza",
        emoji = "⛈️",
        promptHint = "tempestade, relâmpago, céu escuro"
    ),
    WIND_WHOOSH(
        labelPt = "Vento Misterioso",
        categoryPt = "Natureza",
        emoji = "🍃",
        promptHint = "brisa, folhas voando, rajada de vento, voo"
    ),
    FOREST_BIRDS(
        labelPt = "Passarinhos",
        categoryPt = "Natureza",
        emoji = "🐦",
        promptHint = "floresta, manhã, jardim, árvores, passarinhos cantando"
    ),
    OCEAN_WAVES(
        labelPt = "Ondas do Mar",
        categoryPt = "Natureza",
        emoji = "🌊",
        promptHint = "praia, mar, oceano, barco navegando"
    ),
    SPLASH(
        labelPt = "Mergulho",
        categoryPt = "Natureza",
        emoji = "💦",
        promptHint = "pular na água, poça, rio, lago, natação"
    ),
    OWLET_HOOT(
        labelPt = "Coruja da Noite",
        categoryPt = "Animais",
        emoji = "🦉",
        promptHint = "noite, lua, coruja, bosque ao anoitecer"
    ),
    CAT_MEOW(
        labelPt = "Miado Fofinho",
        categoryPt = "Animais",
        emoji = "🐱",
        promptHint = "gato, gatinho, felino"
    ),
    DOG_BARK(
        labelPt = "Latido Alegre",
        categoryPt = "Animais",
        emoji = "🐶",
        promptHint = "cachorro, cachorrinho, filhote correndo"
    ),
    FOOTSTEPS(
        labelPt = "Passinhos",
        categoryPt = "Ação",
        emoji = "👣",
        promptHint = "caminhando, correndo, trilha, passos na aventura"
    ),
    DOOR_KNOCK(
        labelPt = "Toc Toc",
        categoryPt = "Ação",
        emoji = "🚪",
        promptHint = "bater na porta, madeira, chegada inesperada"
    ),
    LAUGH_GIGGLE(
        labelPt = "Risadinha Musical",
        categoryPt = "Ação",
        emoji = "😄",
        promptHint = "brincadeira, piada, gargalhada, momento engraçado"
    ),
    HEARTBEAT_SOFT(
        labelPt = "Suspense Levinho",
        categoryPt = "Ação",
        emoji = "💓",
        promptHint = "mistério, surpresa, coração batendo antes de abrir algo"
    );

    companion object {
        fun fromNameOrNull(raw: String?): InteractiveSoundType? {
            if (raw.isNullOrBlank()) return null
            val normalized = raw.trim().uppercase()
            return entries.firstOrNull { it.name == normalized }
        }
    }
}

data class StorySoundCue(
    val id: String,
    val storyId: String,
    val chapterIndex: Int,
    val sentenceIndex: Int,
    val soundType: InteractiveSoundType,
    val label: String,
    val triggerPhrase: String = ""
)

sealed interface SoundCueQuotaCheck {
    data object Allowed : SoundCueQuotaCheck
    data class NeedsRewardedAd(val limit: Int, val currentCount: Int) : SoundCueQuotaCheck
    data class LimitReached(val tier: PlanTier, val limit: Int) : SoundCueQuotaCheck
}
