package com.example.data.ai

import android.util.Log
import com.example.domain.model.GeneratedStoryResult
import com.example.domain.model.Story
import com.example.domain.model.StoryGenerationRequest
import com.example.domain.service.AiStoryGenerator
import com.example.domain.service.SafetyModerationPolicy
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

private const val TAG = "GeminiStoryGen"

class GeminiStoryGenerator : AiStoryGenerator {

    private val storySchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Título encantador da história em português brasileiro"),
            "summary" to Schema.string("Resumo acolhedor de 1 a 2 frases"),
            "moralTheme" to Schema.string("Ensinamento ou valor positivo da história"),
            "characterVisualGuide" to Schema.string(
                "Descrição visual detalhada e consistente dos personagens principais para orientar ilustrações"
            ),
            "chapters" to Schema.array(
                items = Schema.string("Texto completo de um capítulo bem escrito para crianças"),
                description = "Lista sequencial dos capítulos da história"
            )
        )
    )

    private val systemPrompt = content {
        text(
            "Você é um premiado autor brasileiro de literatura infantil. " +
                "Crie histórias mágicas, educativas, seguras e adequadas à faixa etária solicitada, " +
                "em português brasileiro natural e envolvente. Nunca inclua violência, medo excessivo, " +
                "preconceito, temas adultos ou solicitação de dados pessoais."
        )
    }

    private fun buildStoryConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = storySchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildChapterConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // Free-tier Google AI backend models (no Vertex AI / Blaze billing required)
    private val primaryStoryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildStoryConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackStoryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildStoryConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryChapterModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildChapterConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackChapterModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildChapterConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryIdeaModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt
        )
    }

    override suspend fun generateStory(
        request: StoryGenerationRequest,
        onStreamingPreview: (String) -> Unit
    ): Result<GeneratedStoryResult> {
        val safety = SafetyModerationPolicy.validateUserPrompt(request.prompt, request.characterNames)
        if (!safety.allowed) {
            return Result.failure(IllegalArgumentException(safety.reason ?: "Pedido não permitido."))
        }

        val promptText = buildString {
            appendLine("Escreva uma história infantil completa em português brasileiro:")
            appendLine("- Ideia principal: ${request.prompt}")
            appendLine("- Faixa etária: ${request.ageGroup.labelPt} (${request.ageGroup.descriptionPt})")
            appendLine("- Gênero: ${request.genre.labelPt}")
            appendLine("- Quantidade exata de capítulos: ${request.length.chapterCount} (${request.length.wordsHint})")
            if (request.characterNames.isNotBlank()) {
                appendLine("- Nomes dos personagens: ${request.characterNames}")
            }
            if (request.traits.isNotBlank()) {
                appendLine("- Características dos personagens: ${request.traits}")
            }
            if (request.setting.isNotBlank()) {
                appendLine("- Cenário principal: ${request.setting}")
            }
            if (request.moralTheme.isNotBlank()) {
                appendLine("- Valor ou tema central: ${request.moralTheme}")
            }
            if (request.continuationContext.isNotBlank()) {
                appendLine()
                appendLine("MODO CONTINUAÇÃO (EPISÓDIO 2 / SEQUÊNCIA):")
                appendLine("Mantenha exatamente os mesmos personagens, personalidades e estilo da história anterior.")
                appendLine("Contexto do episódio anterior:")
                appendLine(request.continuationContext)
                appendLine("Crie um novo título criativo indicando continuação (ex: com 'e o...', '2', ou subtítulo novo) e uma aventura inédita que avance a jornada!")
            }
            appendLine("- Estilo visual desejado: ${request.visualStyle.labelPt}")
            appendLine("Retorne JSON estritamente conforme o esquema, com exatos ${request.length.chapterCount} capítulos bem estruturados.")
        }

        return try {
            val jsonString = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = primaryStoryModel,
                fallbackModel = fallbackStoryModel,
                startUnary = false
            ) { model, _, useUnary ->
                FirebaseAiResilience.collectModelText(
                    model = model,
                    prompt = promptText,
                    useUnary = useUnary,
                    onStreamingPreview = onStreamingPreview
                )
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("O modelo retornou uma resposta vazia."))
            }

            Result.success(
                parseStoryJson(
                    jsonString = jsonString,
                    fallbackMoralTheme = request.moralTheme.ifBlank { "Amizade e coragem" }
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Story generation timed out", e)
            Result.failure(Exception("A geração demorou mais do que o esperado. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Story generation failed", e)
            Result.failure(Exception(formatUserFacingError(e, "Não foi possível gerar a história.")))
        }
    }

    override suspend fun regenerateStory(
        story: Story,
        adjustmentPrompt: String,
        onStreamingPreview: (String) -> Unit
    ): Result<GeneratedStoryResult> {
        if (adjustmentPrompt.isNotBlank()) {
            val safety = SafetyModerationPolicy.validateUserPrompt(adjustmentPrompt, story.characterNames)
            if (!safety.allowed) {
                return Result.failure(IllegalArgumentException(safety.reason ?: "Pedido não permitido."))
            }
        }
        val promptText = buildString {
            appendLine("Reescreva e aprimore esta história infantil em português brasileiro mantendo o encanto para a idade:")
            appendLine("- Título anterior: ${story.title}")
            appendLine("- Ideia original: ${story.prompt}")
            appendLine("- Faixa etária: ${story.ageGroupEnum.labelPt} (${story.ageGroupEnum.descriptionPt})")
            appendLine("- Gênero: ${story.genre}")
            appendLine("- Quantidade exata de capítulos: ${story.lengthEnum.chapterCount}")
            if (story.characterNames.isNotBlank()) {
                appendLine("- Personagens: ${story.characterNames}")
            }
            if (story.moralTheme.isNotBlank()) {
                appendLine("- Valor central: ${story.moralTheme}")
            }
            if (adjustmentPrompt.isNotBlank()) {
                appendLine("- Ajuste solicitado pelo leitor/responsável: $adjustmentPrompt")
            }
            appendLine("Retorne JSON estritamente conforme o esquema, com exatos ${story.lengthEnum.chapterCount} capítulos inéditos e envolventes.")
        }

        return try {
            val jsonString = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = primaryStoryModel,
                fallbackModel = fallbackStoryModel,
                startUnary = false
            ) { model, _, useUnary ->
                FirebaseAiResilience.collectModelText(
                    model = model,
                    prompt = promptText,
                    useUnary = useUnary,
                    onStreamingPreview = onStreamingPreview
                )
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("O modelo retornou uma resposta vazia."))
            }
            Result.success(
                parseStoryJson(
                    jsonString = jsonString,
                    fallbackMoralTheme = story.moralTheme.ifBlank { "Amizade e coragem" }
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Story regeneration timed out", e)
            Result.failure(Exception("A regeneração demorou mais do que o esperado. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Story regeneration failed", e)
            Result.failure(Exception(formatUserFacingError(e, "Não foi possível regenerar a história.")))
        }
    }

    override suspend fun regenerateChapter(
        story: Story,
        chapterIndex: Int,
        adjustmentPrompt: String
    ): Result<String> {
        if (adjustmentPrompt.isNotBlank()) {
            val safety = SafetyModerationPolicy.validateUserPrompt(adjustmentPrompt, story.characterNames)
            if (!safety.allowed) {
                return Result.failure(IllegalArgumentException(safety.reason ?: "Pedido não permitido."))
            }
        }
        val currentChapter = story.chapters.getOrNull(chapterIndex).orEmpty()
        val prevChapter = story.chapters.getOrNull(chapterIndex - 1).orEmpty()
        val nextChapter = story.chapters.getOrNull(chapterIndex + 1).orEmpty()

        val prompt = buildString {
            appendLine("Reescreva apenas o Capítulo ${chapterIndex + 1} desta história infantil em português brasileiro, mantendo coerência com os capítulos vizinhos:")
            appendLine("- Título: ${story.title}")
            appendLine("- Faixa etária: ${story.ageGroupEnum.labelPt}")
            if (prevChapter.isNotBlank()) appendLine("- Resumo/texto do capítulo anterior: ${prevChapter.take(400)}")
            appendLine("- Texto atual do capítulo a melhorar: $currentChapter")
            if (nextChapter.isNotBlank()) appendLine("- Próximo capítulo para manter continuidade: ${nextChapter.take(400)}")
            if (adjustmentPrompt.isNotBlank()) appendLine("- Pedido de ajuste: $adjustmentPrompt")
            appendLine("Responda APENAS com o novo texto do capítulo (sem título ou numeração).")
        }

        return try {
            val text = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = primaryChapterModel,
                fallbackModel = fallbackChapterModel,
                startUnary = true
            ) { model, _, useUnary ->
                FirebaseAiResilience.collectModelText(model, prompt, useUnary).trim()
            }
            if (text.isBlank()) {
                Result.failure(IllegalStateException("Não foi possível reescrever o capítulo."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chapter regeneration timed out", e)
            Result.failure(Exception("A reescrita do capítulo demorou mais que o esperado. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chapter regeneration failed", e)
            Result.failure(Exception(formatUserFacingError(e, "Erro ao regenerar capítulo.")))
        }
    }

    override suspend fun generateRandomPrompt(): Result<String> {
        return try {
            val text = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = primaryIdeaModel,
                fallbackModel = primaryIdeaModel,
                startUnary = true
            ) { model, _, useUnary ->
                FirebaseAiResilience.collectModelText(
                    model = model,
                    prompt = "Crie 1 ideia curta, criativa e encantadora (máximo 22 palavras) para uma história infantil em português brasileiro. Responda apenas com a frase da ideia, sem aspas.",
                    useUnary = useUnary
                ).trim()
            }
            if (text.isBlank()) {
                Result.failure(IllegalStateException("Resposta vazia ao gerar ideia."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Random prompt timed out", e)
            Result.failure(Exception("A sugestão de ideia demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Random prompt generation failed", e)
            Result.failure(Exception(formatUserFacingError(e, "Erro ao gerar ideia aleatória.")))
        }
    }

    companion object {
        internal fun parseStoryJson(
            jsonString: String,
            fallbackMoralTheme: String = "Amizade e coragem"
        ): GeneratedStoryResult {
            val json = JSONObject(jsonString)
            val title = json.getString("title").trim()
            val summary = json.getString("summary").trim()
            val moralTheme = json.optString("moralTheme", fallbackMoralTheme).trim()
                .ifBlank { fallbackMoralTheme }
            val guide = json.optString("characterVisualGuide", "").trim()
            val chaptersArray = json.getJSONArray("chapters")
            val chapters = (0 until chaptersArray.length())
                .map { chaptersArray.getString(it).trim() }
                .filter { it.isNotBlank() }

            if (title.isBlank() || chapters.isEmpty()) {
                throw IllegalStateException("Nenhum capítulo foi gerado.")
            }

            return GeneratedStoryResult(
                title = title,
                summary = summary,
                moralTheme = moralTheme,
                characterVisualGuide = guide,
                chapters = chapters
            )
        }

        internal fun formatUserFacingError(e: Exception, defaultMsg: String): String =
            FirebaseAiResilience.formatError(
                e = e,
                defaultMsg = defaultMsg,
                stoppedMsg = "A história ficou longa demais para uma única resposta. Tente um tamanho menor ou ajuste o pedido.",
                appCheckMsg = "Falha na verificação Firebase App Check. Reabra o app após a sincronização do projeto."
            )
    }
}
