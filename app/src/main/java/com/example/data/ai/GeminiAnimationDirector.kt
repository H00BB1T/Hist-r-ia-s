package com.example.data.ai

import com.example.data.media.AndroidStoryNarrator
import com.example.domain.model.AnimationCameraMotion
import com.example.domain.model.AnimationMood
import com.example.domain.model.AnimationParticleType
import com.example.domain.model.AnimationPropType
import com.example.domain.model.AnimationSceneSpec
import com.example.domain.model.AnimationTransitionType
import com.example.domain.model.InteractiveSoundType
import com.example.domain.model.Story
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import org.json.JSONObject

private const val TAG = "GeminiAnimationDirector"

interface AnimationDirectorAi {
    suspend fun directChapterAnimation(story: Story, chapterIndex: Int): Result<AnimationSceneSpec>
    suspend fun directFullStoryAnimation(story: Story): Result<List<AnimationSceneSpec>>
}

class GeminiAnimationDirector : AnimationDirectorAi {

    private val systemPrompt = content {
        text(
            "Você é um diretor de animação infantil brasileiro especializado em livros ilustrados animados. " +
                "Responda sempre em JSON válido e em português brasileiro alegre, seguro e encantador."
        )
    }

    private val sceneItemSchema = Schema.obj(
        properties = mapOf(
            "chapterIndex" to Schema.integer("Índice do capítulo (base 0)"),
            "title" to Schema.string("Título poético bem curto da cena (máx. 5 palavras)"),
            "mood" to Schema.string("Um valor exato: SUNNY_DAY, STARRY_NIGHT, MAGIC_FOREST, OCEAN_BREEZE, SUNSET_WARM, CLOUDY_DREAM, COZY_BEDTIME"),
            "cameraMotion" to Schema.string("Um valor exato: ZOOM_IN, ZOOM_OUT, PAN_LEFT, PAN_RIGHT, FLOAT_GENTLE"),
            "particleType" to Schema.string("Um valor exato: SPARKLES, STARS, FIREFLIES, PETALS, RAINDROPS, SNOWFLAKES, BUBBLES, LEAVES, CLOUDS, HEARTS"),
            "propType" to Schema.string("Um valor exato: CASTLE, MOON, SUN, BUTTERFLY, BIRD, RAINBOW, ROCKET, HEART, STAR, FLOWER, CLOUD, MUSIC_NOTE"),
            "transition" to Schema.string("Um valor exato: FADE, SLIDE_LEFT, ZOOM_CROSS"),
            "beats" to Schema.array(
                items = Schema.string("Frase curta da narrativa (máx. 14 palavras) para legenda animada"),
                description = "Exatamente 3 frases curtas em ordem cronológica"
            ),
            "suggestedSoundId" to Schema.string("ID de um som da lista fornecida (ex: MAGIC_SPARKLE, FOREST_BIRDS, SOFT_RAIN)"),
            "durationSeconds" to Schema.integer("Duração sugerida da cena em segundos (entre 8 e 14)")
        )
    )

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "scenes" to Schema.array(
                items = sceneItemSchema,
                description = "Lista ordenada de cenas animadas"
            )
        )
    )

    private fun storyboardConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = storyboardSchema
        maxOutputTokens = 3072
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = storyboardConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = storyboardConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    override suspend fun directChapterAnimation(story: Story, chapterIndex: Int): Result<AnimationSceneSpec> {
        val safeIdx = chapterIndex.coerceIn(0, (story.chapters.size - 1).coerceAtLeast(0))
        val chapterText = story.chapters.getOrNull(safeIdx).orEmpty().ifBlank { story.summary }
        val soundIds = InteractiveSoundType.entries.joinToString(", ") { it.name }
        val prompt = buildString {
            appendLine("Crie o roteiro de UMA mini animação mágica para este capítulo de história infantil.")
            appendLine("Título da história: ${story.title}")
            appendLine("Faixa etária: ${story.ageGroup} | Gênero: ${story.genre}")
            appendLine("Capítulo ${safeIdx + 1} de ${story.chapters.size}:")
            appendLine(chapterText.take(1800))
            appendLine("Sons disponíveis (escolha exatamente 1 ID): $soundIds")
            appendLine("Retorne o JSON com 1 item em 'scenes' (chapterIndex=$safeIdx) e 3 frases curtas em 'beats'.")
        }
        return runStoryboardCall(
            prompt = prompt,
            expectedChapters = listOf(safeIdx to chapterText)
        ).map { list -> list.first() }
    }

    override suspend fun directFullStoryAnimation(story: Story): Result<List<AnimationSceneSpec>> {
        val chapters = story.chapters.ifEmpty { listOf(story.summary) }.take(12)
        val soundIds = InteractiveSoundType.entries.joinToString(", ") { it.name }
        val prompt = buildString {
            appendLine("Crie o roteiro de uma mini animação completa (mini filme) com UMA cena por capítulo.")
            appendLine("Título da história: ${story.title}")
            appendLine("Faixa etária: ${story.ageGroup} | Gênero: ${story.genre}")
            chapters.forEachIndexed { idx, text ->
                appendLine("\n--- Capítulo ${idx + 1} (chapterIndex=$idx) ---")
                appendLine(text.take(900))
            }
            appendLine("\nSons disponíveis (escolha exatamente 1 ID por cena): $soundIds")
            appendLine("Varie mood, cameraMotion, particleType e propType entre cenas para ficar bem dinâmico e mágico.")
            appendLine("Retorne o JSON com exatamente ${chapters.size} itens em 'scenes'.")
        }
        return runStoryboardCall(
            prompt = prompt,
            expectedChapters = chapters.mapIndexed { idx, text -> idx to text }
        )
    }

    private suspend fun runStoryboardCall(
        prompt: String,
        expectedChapters: List<Pair<Int, String>>
    ): Result<List<AnimationSceneSpec>> {
        return try {
            val scenes = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = primaryModel,
                fallbackModel = fallbackModel,
                startUnary = true
            ) { model, _, useUnary ->
                val raw = FirebaseAiResilience.collectModelText(model, prompt, useUnary)
                parseAnimationScenesJson(raw, expectedChapters)
            }
            Result.success(scenes)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("A criação da mini animação demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                Exception(
                    FirebaseAiResilience.formatError(
                        e = e,
                        defaultMsg = "Não foi possível dirigir a mini animação agora. Tente novamente."
                    )
                )
            )
        }
    }

    companion object {
        internal fun parseAnimationScenesJson(
            raw: String,
            expectedChapters: List<Pair<Int, String>>
        ): List<AnimationSceneSpec> {
            val cleaned = raw.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            val jsonSlice = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
            val root = JSONObject(jsonSlice)
            val arr = root.optJSONArray("scenes")
            val parsedByIndex = mutableMapOf<Int, AnimationSceneSpec>()
            val sequential = mutableListOf<AnimationSceneSpec>()

            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val idx = obj.optInt("chapterIndex", i).coerceAtLeast(0)
                    val beatsArr = obj.optJSONArray("beats")
                    val beats = buildList {
                        if (beatsArr != null) {
                            for (j in 0 until beatsArr.length()) {
                                val line = beatsArr.optString(j).trim()
                                if (line.isNotEmpty()) add(line.take(120))
                            }
                        }
                    }
                    val rawSound = obj.optString("suggestedSoundId").trim()
                    val validSound = InteractiveSoundType.fromNameOrNull(rawSound)?.name.orEmpty()
                    val spec = AnimationSceneSpec(
                        chapterIndex = idx,
                        title = obj.optString("title", "Cena ${i + 1}").trim().ifBlank { "Cena ${i + 1}" }.take(48),
                        mood = AnimationMood.fromRaw(obj.optString("mood")),
                        cameraMotion = AnimationCameraMotion.fromRaw(obj.optString("cameraMotion")),
                        particleType = AnimationParticleType.fromRaw(obj.optString("particleType")),
                        propType = AnimationPropType.fromRaw(obj.optString("propType")),
                        transition = AnimationTransitionType.fromRaw(obj.optString("transition")),
                        beats = beats,
                        suggestedSoundId = validSound,
                        durationSeconds = obj.optInt("durationSeconds", 10).coerceIn(8, 14)
                    )
                    parsedByIndex[idx] = spec
                    sequential += spec
                }
            }

            return expectedChapters.mapIndexed { pos, (chapterIdx, chapterText) ->
                val matched = parsedByIndex[chapterIdx] ?: sequential.getOrNull(pos)
                val fallbackBeats = AndroidStoryNarrator.splitSentences(chapterText)
                    .map { it.trim().take(120) }
                    .filter { it.isNotEmpty() }
                    .take(3)
                    .ifEmpty { listOf("Uma cena mágica ganha vida...") }

                if (matched != null) {
                    matched.copy(
                        chapterIndex = chapterIdx,
                        beats = matched.beats.ifEmpty { fallbackBeats },
                        suggestedSoundId = matched.suggestedSoundId.ifBlank {
                            defaultSoundForMood(matched.mood).name
                        }
                    )
                } else {
                    val mood = AnimationMood.entries[pos % AnimationMood.entries.size]
                    AnimationSceneSpec(
                        chapterIndex = chapterIdx,
                        title = "Capítulo ${chapterIdx + 1}",
                        mood = mood,
                        cameraMotion = AnimationCameraMotion.entries[pos % AnimationCameraMotion.entries.size],
                        particleType = defaultParticlesForMood(mood),
                        propType = defaultPropForMood(mood),
                        transition = AnimationTransitionType.FADE,
                        beats = fallbackBeats,
                        suggestedSoundId = defaultSoundForMood(mood).name,
                        durationSeconds = 10
                    )
                }
            }
        }

        internal fun defaultSoundForMood(mood: AnimationMood): InteractiveSoundType = when (mood) {
            AnimationMood.SUNNY_DAY -> InteractiveSoundType.FOREST_BIRDS
            AnimationMood.STARRY_NIGHT -> InteractiveSoundType.MAGIC_SPARKLE
            AnimationMood.MAGIC_FOREST -> InteractiveSoundType.MAGIC_SPARKLE
            AnimationMood.OCEAN_BREEZE -> InteractiveSoundType.OCEAN_WAVES
            AnimationMood.SUNSET_WARM -> InteractiveSoundType.HAPPY_CHIME
            AnimationMood.CLOUDY_DREAM -> InteractiveSoundType.WIND_WHOOSH
            AnimationMood.COZY_BEDTIME -> InteractiveSoundType.MUSIC_BOX
        }

        private fun defaultParticlesForMood(mood: AnimationMood): AnimationParticleType = when (mood) {
            AnimationMood.SUNNY_DAY -> AnimationParticleType.PETALS
            AnimationMood.STARRY_NIGHT -> AnimationParticleType.STARS
            AnimationMood.MAGIC_FOREST -> AnimationParticleType.FIREFLIES
            AnimationMood.OCEAN_BREEZE -> AnimationParticleType.BUBBLES
            AnimationMood.SUNSET_WARM -> AnimationParticleType.LEAVES
            AnimationMood.CLOUDY_DREAM -> AnimationParticleType.CLOUDS
            AnimationMood.COZY_BEDTIME -> AnimationParticleType.STARS
        }

        private fun defaultPropForMood(mood: AnimationMood): AnimationPropType = when (mood) {
            AnimationMood.SUNNY_DAY -> AnimationPropType.SUN
            AnimationMood.STARRY_NIGHT -> AnimationPropType.MOON
            AnimationMood.MAGIC_FOREST -> AnimationPropType.BUTTERFLY
            AnimationMood.OCEAN_BREEZE -> AnimationPropType.CLOUD
            AnimationMood.SUNSET_WARM -> AnimationPropType.RAINBOW
            AnimationMood.CLOUDY_DREAM -> AnimationPropType.STAR
            AnimationMood.COZY_BEDTIME -> AnimationPropType.MOON
        }
    }
}
