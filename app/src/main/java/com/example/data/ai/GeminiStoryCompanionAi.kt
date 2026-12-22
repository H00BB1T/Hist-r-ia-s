package com.example.data.ai

import android.util.Log
import com.example.data.media.AndroidStoryNarrator
import com.example.domain.model.AgeGroup
import com.example.domain.model.InteractiveSoundType
import com.example.domain.model.MagicWordDefinition
import com.example.domain.model.Story
import com.example.domain.model.StoryBranchChoice
import com.example.domain.model.StoryQuizQuestion
import com.example.domain.model.StoryQuizResult
import com.example.domain.model.StorySoundCue
import com.example.domain.service.StoryCompanionAi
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
import java.util.UUID

private const val TAG = "GeminiCompanionAi"

class GeminiStoryCompanionAi : StoryCompanionAi {

    private val systemPrompt = content {
        text(
            "Você é um educador infantil brasileiro carinhoso e criativo. " +
                "Responda sempre em português brasileiro claro, positivo, seguro e adequado à faixa etária da criança."
        )
    }

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string("Pergunta divertida de compreensão sobre a história"),
                        "options" to Schema.array(
                            items = Schema.string("Alternativa curta"),
                            description = "Exatamente 3 alternativas de resposta"
                        ),
                        "correctIndex" to Schema.integer("Índice da resposta correta (0, 1 ou 2)"),
                        "explanation" to Schema.string("Explicação acolhedora e curta (1 frase)")
                    )
                ),
                description = "Lista com 3 perguntas sobre a história"
            ),
            "conversationPrompts" to Schema.array(
                items = Schema.string("Pergunta aberta para pais e filhos conversarem sobre o valor moral"),
                description = "Lista com 2 perguntas reflexivas em família"
            )
        )
    )

    private val dictionarySchema = Schema.obj(
        properties = mapOf(
            "word" to Schema.string("A palavra consultada em português"),
            "syllables" to Schema.string("Separação silábica simples, ex: co-ra-gem"),
            "meaning" to Schema.string("Explicação simples e encantadora adequada à idade"),
            "exampleSentence" to Schema.string("Uma frase curta de exemplo do dia a dia infantil"),
            "funTip" to Schema.string("Uma curiosidade, sinônimo ou dica divertida para lembrar da palavra")
        )
    )

    private fun quizConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = quizSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = quizConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = quizConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val soundCuesSchema = Schema.obj(
        properties = mapOf(
            "cues" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "chapterIndex" to Schema.integer("Índice do capítulo (base 0)"),
                        "sentenceIndex" to Schema.integer("Índice da frase dentro do capítulo (base 0)"),
                        "soundType" to Schema.string("Exatamente um dos IDs da lista de sons disponíveis"),
                        "label" to Schema.string("Rótulo curto em português (ex: Chuva começa no jardim)"),
                        "triggerPhrase" to Schema.string("Trecho curto da frase onde o som acontece")
                    )
                ),
                description = "Lista de momentos ideais para tocar sons interativos na história"
            )
        )
    )

    private val branchChoicesSchema = Schema.obj(
        properties = mapOf(
            "choices" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string("Título curto da escolha (máximo 6 palavras)"),
                        "shortPreview" to Schema.string("Frase curta despertando curiosidade sobre o caminho"),
                        "toneHint" to Schema.string("Clima do caminho (ex: Aventura, Mistério, Amizade)")
                    )
                ),
                description = "Exatamente 2 escolhas divertidas e positivas para continuar a história"
            )
        )
    )

    private val branchChoicesModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = branchChoicesSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private val branchChapterPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 1536
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private val branchChapterFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 1536
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private val dictionaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = dictionarySchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private val soundSuggestionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = soundCuesSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt
        )
    }

    override suspend fun generateQuizAndConversation(story: Story): Result<StoryQuizResult> {
        val condensedStory = story.chapters.mapIndexed { index, text ->
            "Capítulo ${index + 1}: ${text.take(450)}"
        }.joinToString("\n")

        val prompt = buildString {
            appendLine("Crie um Quiz divertido e perguntas para conversa em família sobre esta história infantil:")
            appendLine("Título: ${story.title}")
            appendLine("Faixa etária: ${story.ageGroupEnum.labelPt} (${story.ageGroupEnum.descriptionPt})")
            if (story.moralTheme.isNotBlank()) appendLine("Valor moral: ${story.moralTheme}")
            appendLine("Resumo: ${story.summary}")
            appendLine("Trechos:")
            appendLine(condensedStory)
            appendLine()
            appendLine("Regras:")
            appendLine("- Crie exatamente 3 perguntas curtas e lúdicas com 3 alternativas cada.")
            appendLine("- Informe correctIndex como 0, 1 ou 2.")
            appendLine("- Crie exatamente 2 perguntas abertas para pais e filhos conversarem sobre o ensinamento.")
        }

        return try {
            val jsonString = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = primaryQuizModel,
                fallbackModel = fallbackQuizModel,
                startUnary = true
            ) { model, _, useUnary ->
                FirebaseAiResilience.collectModelText(model, prompt, useUnary)
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("A IA não retornou perguntas. Tente novamente."))
            }
            Result.success(parseQuizJson(jsonString))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Quiz generation timed out", e)
            Result.failure(Exception("A criação do quiz demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quiz generation failed", e)
            Result.failure(
                Exception(
                    GeminiStoryGenerator.formatUserFacingError(
                        e,
                        "Não foi possível criar as perguntas divertidas agora."
                    )
                )
            )
        }
    }

    override suspend fun explainWord(
        word: String,
        contextSentence: String,
        ageGroup: AgeGroup
    ): Result<MagicWordDefinition> {
        val cleanWord = word.trim()
        if (cleanWord.isBlank()) {
            return Result.failure(IllegalArgumentException("Escolha uma palavra para explorar."))
        }

        val prompt = buildString {
            appendLine("Explique a palavra \"$cleanWord\" para uma criança de ${ageGroup.labelPt} (${ageGroup.descriptionPt}).")
            if (contextSentence.isNotBlank()) {
                appendLine("Frase onde ela apareceu: \"$contextSentence\"")
            }
            appendLine("Use linguagem muito carinhosa, clara e divertida em português brasileiro.")
        }

        return try {
            val jsonString = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = dictionaryModel,
                fallbackModel = dictionaryModel,
                startUnary = true
            ) { model, _, useUnary ->
                FirebaseAiResilience.collectModelText(model, prompt, useUnary)
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("A IA retornou uma resposta vazia."))
            }
            Result.success(parseWordDefinitionJson(cleanWord, jsonString))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Magic dictionary timed out", e)
            Result.failure(Exception("O Dicionário Mágico demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Magic dictionary failed", e)
            Result.failure(
                Exception(
                    GeminiStoryGenerator.formatUserFacingError(
                        e,
                        "Não foi possível explicar essa palavra agora."
                    )
                )
            )
        }
    }

    override suspend fun suggestInteractiveSounds(
        story: Story,
        maxCount: Int
    ): Result<List<StorySoundCue>> {
        if (story.chapters.isEmpty() || maxCount <= 0) {
            return Result.success(emptyList())
        }
        val chapterSentences = story.chapters.map { AndroidStoryNarrator.splitSentences(it) }
        val catalog = InteractiveSoundType.entries.joinToString("\n") {
            "- ${it.name}: ${it.labelPt} (${it.promptHint})"
        }
        val numberedStory = chapterSentences.mapIndexed { cIdx, sentences ->
            buildString {
                appendLine("Capítulo $cIdx:")
                sentences.take(10).forEachIndexed { sIdx, line ->
                    appendLine("  [$sIdx] ${line.take(180)}")
                }
            }
        }.joinToString("\n")

        val prompt = buildString {
            appendLine("Escolha até $maxCount momentos mágicos e bem distribuídos entre os capítulos para tocar efeitos sonoros interativos nesta história infantil.")
            appendLine("Título: ${story.title}")
            appendLine()
            appendLine("Sons disponíveis (use EXATAMENTE o ID em maiúsculas em soundType):")
            appendLine(catalog)
            appendLine()
            appendLine("História numerada por capítulo e frase:")
            appendLine(numberedStory)
            appendLine()
            appendLine("Regras:")
            appendLine("- Retorne no máximo $maxCount itens, escolhendo frases diferentes.")
            appendLine("- Use chapterIndex e sentenceIndex exatamente conforme os índices mostrados acima.")
            appendLine("- label deve ser bem curto e divertido em português (máximo 5 palavras).")
        }

        return try {
            val jsonString = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = soundSuggestionModel,
                fallbackModel = soundSuggestionModel,
                startUnary = true
            ) { model, _, useUnary ->
                FirebaseAiResilience.collectModelText(model, prompt, useUnary)
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("A IA não sugeriu sons agora. Tente novamente."))
            }
            val parsed = parseSoundCuesJson(
                storyId = story.id,
                jsonString = jsonString,
                chapterSentenceCounts = chapterSentences.map { it.size },
                maxCount = maxCount
            )
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Sound suggestion timed out", e)
            Result.failure(Exception("A sugestão de sons demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Sound suggestion failed", e)
            Result.failure(
                Exception(
                    GeminiStoryGenerator.formatUserFacingError(
                        e,
                        "Não foi possível sugerir sons interativos agora."
                    )
                )
            )
        }
    }

    override suspend fun suggestBranchChoices(
        story: Story,
        chapterIndex: Int
    ): Result<List<StoryBranchChoice>> {
        val currentText = story.chapters.getOrNull(chapterIndex).orEmpty().ifBlank {
            story.chapters.lastOrNull().orEmpty()
        }
        val prompt = buildString {
            appendLine("Sugira exatamente 2 escolhas criativas, seguras e empolgantes para uma criança decidir como continuar esta história!")
            appendLine("Título: ${story.title}")
            appendLine("Faixa etária: ${story.ageGroupEnum.labelPt}")
            if (story.characterNames.isNotBlank()) appendLine("Personagens: ${story.characterNames}")
            appendLine("Trecho mais recente:")
            appendLine(currentText.take(650))
            appendLine()
            appendLine("Regras: retorne exatamente 2 caminhos bem diferentes e positivos em português brasileiro.")
        }
        return try {
            val jsonString = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = branchChoicesModel,
                fallbackModel = branchChoicesModel,
                startUnary = true
            ) { model, _, useUnary ->
                FirebaseAiResilience.collectModelText(model, prompt, useUnary)
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("A IA não sugeriu caminhos agora. Tente novamente."))
            }
            Result.success(parseBranchChoicesJson(jsonString))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("A criação das escolhas demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Branch choices failed", e)
            Result.failure(
                Exception(
                    GeminiStoryGenerator.formatUserFacingError(
                        e,
                        "Não foi possível sugerir os caminhos agora."
                    )
                )
            )
        }
    }

    override suspend fun generateBranchChapter(
        story: Story,
        choice: StoryBranchChoice
    ): Result<String> {
        val previousSummary = story.chapters.lastOrNull().orEmpty().take(700)
        val prompt = buildString {
            appendLine("Escreva o próximo capítulo desta história infantil seguindo EXATAMENTE a escolha feita pela criança!")
            appendLine("Título: ${story.title}")
            appendLine("Faixa etária: ${story.ageGroupEnum.labelPt} (${story.ageGroupEnum.descriptionPt})")
            if (story.characterNames.isNotBlank()) appendLine("Personagens: ${story.characterNames}")
            if (story.moralTheme.isNotBlank()) appendLine("Valor moral: ${story.moralTheme}")
            appendLine("Final do capítulo anterior:")
            appendLine(previousSummary)
            appendLine()
            appendLine("ESCOLHA DA CRIANÇA: ${choice.label} — ${choice.shortPreview}")
            appendLine()
            appendLine("Regras:")
            appendLine("- Escreva apenas o texto narrativo do novo capítulo em português brasileiro (2 a 3 parágrafos curtos e encantadores).")
            appendLine("- Não inclua título do capítulo, marcadores nem JSON.")
            appendLine("- Mantenha o tom carinhoso, positivo e seguro para crianças.")
        }
        return try {
            val chapterText = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = branchChapterPrimaryModel,
                fallbackModel = branchChapterFallbackModel,
                startUnary = true
            ) { model, _, useUnary ->
                FirebaseAiResilience.collectModelText(model, prompt, useUnary)
            }.trim()
            if (chapterText.isBlank()) {
                Result.failure(IllegalStateException("A IA não escreveu o próximo capítulo. Tente novamente."))
            } else {
                Result.success(chapterText)
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("A criação do novo capítulo demorou demais. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Branch chapter generation failed", e)
            Result.failure(
                Exception(
                    GeminiStoryGenerator.formatUserFacingError(
                        e,
                        "Não foi possível escrever o novo capítulo agora."
                    )
                )
            )
        }
    }

    companion object {
        internal fun parseQuizJson(jsonString: String): StoryQuizResult {
            val root = JSONObject(jsonString)
            val qArray = root.getJSONArray("questions")
            val questions = buildList {
                for (i in 0 until qArray.length()) {
                    val obj = qArray.getJSONObject(i)
                    val optsArray = obj.getJSONArray("options")
                    val opts = (0 until optsArray.length())
                        .map { optsArray.getString(it).trim() }
                        .filter { it.isNotBlank() }
                    val qText = obj.getString("question").trim()
                    if (qText.isNotBlank() && opts.size >= 2) {
                        val safeCorrect = obj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex)
                        add(
                            StoryQuizQuestion(
                                question = qText,
                                options = opts,
                                correctIndex = safeCorrect,
                                explanation = obj.optString("explanation", "Muito bem!").trim()
                            )
                        )
                    }
                }
            }
            val convArray = root.optJSONArray("conversationPrompts")
            val prompts = if (convArray != null) {
                (0 until convArray.length())
                    .map { convArray.getString(it).trim() }
                    .filter { it.isNotBlank() }
            } else emptyList()

            if (questions.isEmpty()) {
                throw IllegalStateException("Nenhuma pergunta válida foi retornada.")
            }
            return StoryQuizResult(questions = questions, conversationPrompts = prompts)
        }

        internal fun parseWordDefinitionJson(fallbackWord: String, jsonString: String): MagicWordDefinition {
            val root = JSONObject(jsonString)
            return MagicWordDefinition(
                word = root.optString("word", fallbackWord).trim().ifBlank { fallbackWord },
                syllables = root.optString("syllables", fallbackWord).trim(),
                meaning = root.getString("meaning").trim(),
                exampleSentence = root.optString("exampleSentence", "").trim(),
                funTip = root.optString("funTip", "").trim()
            )
        }

        internal fun parseSoundCuesJson(
            storyId: String,
            jsonString: String,
            chapterSentenceCounts: List<Int>,
            maxCount: Int
        ): List<StorySoundCue> {
            if (chapterSentenceCounts.isEmpty() || maxCount <= 0) return emptyList()
            val root = JSONObject(jsonString)
            val arr = root.optJSONArray("cues") ?: return emptyList()
            val usedMoments = mutableSetOf<Pair<Int, Int>>()
            return buildList {
                for (i in 0 until arr.length()) {
                    if (size >= maxCount) break
                    val obj = arr.optJSONObject(i) ?: continue
                    val soundType = InteractiveSoundType.fromNameOrNull(obj.optString("soundType"))
                        ?: continue
                    val chapterIdx = obj.optInt("chapterIndex", 0)
                        .coerceIn(0, chapterSentenceCounts.lastIndex)
                    val maxSentence = (chapterSentenceCounts[chapterIdx] - 1).coerceAtLeast(0)
                    val sentenceIdx = obj.optInt("sentenceIndex", 0)
                        .coerceIn(0, maxSentence)
                    val key = chapterIdx to sentenceIdx
                    if (!usedMoments.add(key)) continue
                    val label = obj.optString("label", soundType.labelPt)
                        .trim()
                        .ifBlank { soundType.labelPt }
                        .take(40)
                    val trigger = obj.optString("triggerPhrase", "").trim().take(80)
                    add(
                        StorySoundCue(
                            id = UUID.randomUUID().toString(),
                            storyId = storyId,
                            chapterIndex = chapterIdx,
                            sentenceIndex = sentenceIdx,
                            soundType = soundType,
                            label = label,
                            triggerPhrase = trigger
                        )
                    )
                }
            }.sortedWith(compareBy({ it.chapterIndex }, { it.sentenceIndex }))
        }

        internal fun parseBranchChoicesJson(jsonString: String): List<StoryBranchChoice> {
            val root = JSONObject(jsonString)
            val arr = root.optJSONArray("choices") ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    if (size >= 2) break
                    val obj = arr.optJSONObject(i) ?: continue
                    val label = obj.optString("label", "").trim().take(52)
                    val preview = obj.optString("shortPreview", "").trim().take(120)
                    val tone = obj.optString("toneHint", "Aventura").trim().take(24)
                    if (label.isNotBlank()) {
                        add(
                            StoryBranchChoice(
                                id = UUID.randomUUID().toString(),
                                label = label,
                                shortPreview = preview.ifBlank { "Descubra o que acontece nesse caminho!" },
                                toneHint = tone
                            )
                        )
                    }
                }
            }
        }
    }
}
