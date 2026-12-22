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
    ),
    FAIRY_DUST(
        labelPt = "Pó de Fada",
        categoryPt = "Magia",
        emoji = "🧚",
        promptHint = "fada, pozinho brilhante, asas mágicas, brilho no ar"
    ),
    MAGIC_PORTAL(
        labelPt = "Portal Mágico",
        categoryPt = "Magia",
        emoji = "🌀",
        promptHint = "portal, viagem no tempo, teletransporte, passagem secreta"
    ),
    TREASURE_FANFARE(
        labelPt = "Fanfarra de Vitória",
        categoryPt = "Magia",
        emoji = "🏆",
        promptHint = "tesouro encontrado, vitória, festa, prêmio, final triunfante"
    ),
    CAMPFIRE(
        labelPt = "Fogueira",
        categoryPt = "Natureza",
        emoji = "🔥",
        promptHint = "acampamento, fogueira, lareira, noite quentinha contando histórias"
    ),
    CRICKETS_NIGHT(
        labelPt = "Grilos à Noite",
        categoryPt = "Natureza",
        emoji = "🌙",
        promptHint = "noite tranquila, campo, jardim à noite, estrela cadente, hora de dormir"
    ),
    SNOW_CRUNCH(
        labelPt = "Passos na Neve",
        categoryPt = "Natureza",
        emoji = "❄️",
        promptHint = "neve, inverno, gelo, caminhar na montanha nevada"
    ),
    FROG_CROAK(
        labelPt = "Sapo na Lagoa",
        categoryPt = "Animais",
        emoji = "🐸",
        promptHint = "sapo, rã, lagoa, vitória-régia, brejo"
    ),
    ROOSTER_CROW(
        labelPt = "Galo da Manhã",
        categoryPt = "Animais",
        emoji = "🐓",
        promptHint = "galo, amanhecer, fazenda, acordar cedo, sol nascendo"
    ),
    LION_ROAR(
        labelPt = "Rugido Amigável",
        categoryPt = "Animais",
        emoji = "🦁",
        promptHint = "leão, savana, rei da floresta, rugido"
    ),
    DUCK_QUACK(
        labelPt = "Quack do Pato",
        categoryPt = "Animais",
        emoji = "🦆",
        promptHint = "pato, patinho, lago, parque"
    ),
    HORSE_GALLOP(
        labelPt = "Galope",
        categoryPt = "Animais",
        emoji = "🐴",
        promptHint = "cavalo, pônei, unicórnio, galopar, carruagem"
    ),
    BOING_JUMP(
        labelPt = "Pulo Mola",
        categoryPt = "Ação",
        emoji = "🤸",
        promptHint = "pular bem alto, salto divertido, quicar, cama elástica"
    ),
    SLIDE_WHISTLE(
        labelPt = "Assobio Divertido",
        categoryPt = "Ação",
        emoji = "😙",
        promptHint = "escorregar, subir e descer, momento cômico, travessura"
    ),
    APPLAUSE(
        labelPt = "Palmas",
        categoryPt = "Ação",
        emoji = "👏",
        promptHint = "aplausos, parabéns, show, plateia, todos bateram palmas"
    ),
    CLOCK_TICK(
        labelPt = "Relógio Tic-Tac",
        categoryPt = "Ação",
        emoji = "⏰",
        promptHint = "relógio, tempo passando, contagem, meia-noite"
    ),
    TRAIN_WHISTLE(
        labelPt = "Apito do Trem",
        categoryPt = "Aventura",
        emoji = "🚂",
        promptHint = "trem, locomotiva, estação, viagem pelos trilhos"
    ),
    ROCKET_LAUNCH(
        labelPt = "Foguete Espacial",
        categoryPt = "Aventura",
        emoji = "🚀",
        promptHint = "foguete, espaço, astronauta, viagem para a lua ou planetas"
    ),
    PIRATE_BELL(
        labelPt = "Sino do Navio",
        categoryPt = "Aventura",
        emoji = "⚓",
        promptHint = "navio, pirata, porto, âncora, ilha do tesouro"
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
