package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.domain.model.AgeGroup
import com.example.domain.model.VisualStyle
import com.example.domain.service.AiIllustrationGenerator
import com.example.domain.service.SafetyModerationPolicy
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "GeminiSvgArtGen"

class GeminiIllustrationGenerator(
    private val context: Context
) : AiIllustrationGenerator {

    private val artistSystemInstruction = content {
        text(
            "Você é um ilustrador vetorial de livros infantis. " +
                "Responda EXCLUSIVAMENTE com o código SVG 1.1 válido começando com <svg e terminando com </svg>. " +
                "NÃO use markdown, NÃO use JSON, NÃO escreva explicações antes ou depois. " +
                "Use apenas primitivas SVG 1.1 suportadas pelo AndroidSVG: <defs>, <linearGradient>, <radialGradient>, " +
                "<stop>, <rect>, <circle>, <ellipse>, <polygon>, <polyline>, <line>, <path>, <g>. " +
                "NUNCA use <text>, <tspan>, <style>, <image>, <foreignObject>, <script>, comentários <!-- --> ou links externos. " +
                "Mantenha o SVG conciso (entre 18 e 40 elementos bem desenhados), colorido e com fundo completo."
        )
    }

    private fun buildArtConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // Free-tier Google AI models (Spark plan, zero cost)
    private val primaryArtModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildArtConfig(ThinkingLevel.LOW),
            systemInstruction = artistSystemInstruction
        )
    }

    private val fallbackArtModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildArtConfig(ThinkingLevel.MINIMAL),
            systemInstruction = artistSystemInstruction
        )
    }

    override suspend fun generateIllustration(
        storyId: String,
        chapterIndex: Int,
        scenePrompt: String,
        characterGuide: String,
        style: VisualStyle,
        customDirective: String,
        existingImagePath: String
    ): Result<String> {
        if (customDirective.isNotBlank()) {
            val safety = SafetyModerationPolicy.validateUserPrompt(customDirective)
            if (!safety.allowed) {
                return Result.failure(IllegalArgumentException(safety.reason ?: "Instrução visual não permitida."))
            }
        }

        val previousSvg = withContext(Dispatchers.IO) {
            if (customDirective.isNotBlank()) readSiblingSvgIfExists(existingImagePath) else ""
        }

        val prompt = buildChapterIllustrationPrompt(
            scenePrompt = scenePrompt,
            characterGuide = characterGuide,
            style = style,
            customDirective = customDirective,
            existingSvgMarkup = previousSvg
        )
        val compactPrompt = buildCompactFallbackPrompt(
            width = 1024,
            height = 768,
            description = "$scenePrompt. Estilo: ${style.labelPt}."
        )

        return synthesizeAndSaveSvgAsPng(
            storyId = storyId,
            filePrefix = "page_${chapterIndex}",
            primaryPrompt = prompt,
            fallbackPrompt = compactPrompt,
            width = 1024,
            height = 768,
            emptyResultMsg = "Nenhuma ilustração vetorial foi retornada pelo modelo."
        )
    }

    override suspend fun generateCover(
        storyId: String,
        title: String,
        summary: String,
        characterGuide: String,
        genre: String,
        ageGroup: AgeGroup,
        style: VisualStyle,
        customDirective: String,
        existingCoverPath: String
    ): Result<String> {
        if (customDirective.isNotBlank()) {
            val safety = SafetyModerationPolicy.validateUserPrompt(customDirective)
            if (!safety.allowed) {
                return Result.failure(IllegalArgumentException(safety.reason ?: "Instrução visual não permitida."))
            }
        }

        val previousSvg = withContext(Dispatchers.IO) {
            if (customDirective.isNotBlank()) readSiblingSvgIfExists(existingCoverPath) else ""
        }

        val prompt = buildCoverIllustrationPrompt(
            title = title,
            summary = summary,
            characterGuide = characterGuide,
            genre = genre,
            ageGroup = ageGroup,
            style = style,
            customDirective = customDirective,
            existingSvgMarkup = previousSvg
        )
        val compactPrompt = buildCompactFallbackPrompt(
            width = 768,
            height = 1024,
            description = "Capa de livro infantil: $title. $summary. Personagens: $characterGuide. Estilo: ${style.labelPt}."
        )

        return synthesizeAndSaveSvgAsPng(
            storyId = storyId,
            filePrefix = "cover",
            primaryPrompt = prompt,
            fallbackPrompt = compactPrompt,
            width = 768,
            height = 1024,
            emptyResultMsg = "Nenhuma capa vetorial foi retornada pelo modelo."
        )
    }

    private suspend fun synthesizeAttempt(
        model: GenerativeModel,
        prompt: String,
        width: Int,
        height: Int,
        emptyResultMsg: String,
        useUnary: Boolean
    ): Pair<String, Bitmap> {
        val rawResponse = FirebaseAiResilience.collectModelText(
            model = model,
            prompt = prompt,
            useUnary = useUnary
        ).trim()
        if (rawResponse.isBlank()) {
            throw IllegalStateException(emptyResultMsg)
        }
        val rawSvg = extractSvgFromRawOrJson(rawResponse)
        val cleanSvg = SvgBitmapRenderer.sanitizeSvg(rawSvg)
        val bitmap = withContext(Dispatchers.IO) {
            SvgBitmapRenderer.renderToBitmap(cleanSvg, width, height)
        }
        return cleanSvg to bitmap
    }

    private suspend fun synthesizeAndSaveSvgAsPng(
        storyId: String,
        filePrefix: String,
        primaryPrompt: String,
        fallbackPrompt: String,
        width: Int,
        height: Int,
        emptyResultMsg: String
    ): Result<String> {
        val safeId = storyId.ifBlank { "draft_${System.currentTimeMillis()}" }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

        return try {
            val (cleanSvg, bitmap) = FirebaseAiResilience.runWithResilientFallback(
                tag = TAG,
                primaryModel = primaryArtModel,
                fallbackModel = fallbackArtModel,
                startUnary = true
            ) { model, isFallback, useUnary ->
                synthesizeAttempt(
                    model = model,
                    prompt = if (isFallback) fallbackPrompt else primaryPrompt,
                    width = width,
                    height = height,
                    emptyResultMsg = emptyResultMsg,
                    useUnary = useUnary
                )
            }

            val savedFile = withContext(Dispatchers.IO) {
                try {
                    val dir = File(context.filesDir, "illustrations/$safeId")
                    if (!dir.exists()) dir.mkdirs()
                    val stamp = System.currentTimeMillis()
                    val pngFile = File(dir, "${filePrefix}_$stamp.png")
                    FileOutputStream(pngFile).use { stream ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
                    }
                    File(dir, "${filePrefix}_$stamp.svg").writeText(cleanSvg)
                    pngFile
                } finally {
                    bitmap.recycle()
                }
            }
            Result.success(savedFile.absolutePath)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Free SVG art generation timed out", e)
            Result.failure(Exception("A geração da arte demorou mais do que o esperado. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Free SVG art generation failed", e)
            Result.failure(Exception(formatImageError(e)))
        }
    }

    private fun readSiblingSvgIfExists(pngPath: String): String {
        if (pngPath.isBlank()) return ""
        val svgPath = pngPath.replace(Regex("\\.png$", RegexOption.IGNORE_CASE), ".svg")
        val svgFile = File(svgPath)
        return if (svgFile.exists()) svgFile.readText().take(4500) else ""
    }

    companion object {
        internal fun extractSvgFromResponseJson(jsonString: String): String {
            val json = JSONObject(jsonString)
            return json.optString("svgMarkup", "").trim()
        }

        internal fun extractSvgFromRawOrJson(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.contains("<svg", ignoreCase = true) && trimmed.contains("</svg>", ignoreCase = true)) {
                // If model returned JSON with escaped quotes inside svgMarkup, try JSON parse first
                if (trimmed.startsWith("{") && trimmed.contains("\\\"")) {
                    runCatching {
                        val parsed = extractSvgFromResponseJson(trimmed)
                        if (parsed.contains("<svg", ignoreCase = true)) return parsed
                    }
                }
                return trimmed
            }
            if (trimmed.startsWith("{")) {
                runCatching {
                    val parsed = extractSvgFromResponseJson(trimmed)
                    if (parsed.isNotBlank()) return parsed
                }
            }
            return trimmed
        }

        internal fun buildChapterIllustrationPrompt(
            scenePrompt: String,
            characterGuide: String,
            style: VisualStyle,
            customDirective: String = "",
            existingSvgMarkup: String = ""
        ): String = buildString {
            appendLine("Crie uma ilustração vetorial SVG 1.1 infantil em paisagem: <svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 1024 768\" width=\"1024\" height=\"768\">...</svg>.")
            appendLine("Estilo artístico: ${style.labelPt} (${style.promptDirective}).")
            if (characterGuide.isNotBlank()) {
                appendLine("Personagens: $characterGuide.")
            }
            appendLine("Cena: ${scenePrompt.take(450)}")
            if (customDirective.isNotBlank()) {
                appendLine("Personalização: ${customDirective.trim().take(240)}")
            }
            if (existingSvgMarkup.isNotBlank()) {
                appendLine("Refine o SVG anterior mantendo os personagens:")
                appendLine(existingSvgMarkup)
            }
            appendLine("Use de 18 a 38 formas simples com gradientes no fundo e personagem expressivo no centro. Sem <text>. Responda SOMENTE o código SVG.")
        }

        internal fun buildCoverIllustrationPrompt(
            title: String,
            summary: String,
            characterGuide: String,
            genre: String,
            ageGroup: AgeGroup,
            style: VisualStyle,
            customDirective: String = "",
            existingSvgMarkup: String = ""
        ): String = buildString {
            appendLine("Crie uma capa vertical de livro infantil em SVG 1.1: <svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 768 1024\" width=\"768\" height=\"1024\">...</svg>.")
            appendLine("Gênero: $genre • Idade: ${ageGroup.labelPt} • Estilo: ${style.labelPt} (${style.promptDirective}).")
            if (characterGuide.isNotBlank()) {
                appendLine("Personagens: $characterGuide.")
            }
            appendLine("Título inspirador: ${title.take(120)}")
            appendLine("Resumo: ${summary.take(300)}")
            if (customDirective.isNotBlank()) {
                appendLine("Personalização: ${customDirective.trim().take(240)}")
            }
            if (existingSvgMarkup.isNotBlank()) {
                appendLine("Refine a capa SVG anterior mantendo a identidade:")
                appendLine(existingSvgMarkup)
            }
            appendLine("Use de 18 a 38 formas bem compostas com céu/gradiente, moldura atmosférica e protagonista centralizado. Sem <text>. Responda SOMENTE o código SVG.")
        }

        internal fun buildCompactFallbackPrompt(
            width: Int,
            height: Int,
            description: String
        ): String =
            "Retorne SOMENTE um SVG 1.1 simples e colorido com viewBox=\"0 0 $width $height\" width=\"$width\" height=\"$height\" " +
                "(15 a 25 elementos: fundo com linearGradient, colinas/estrelas e personagem central fofo). " +
                "Sem <text>, sem markdown, sem explicação. Cena: ${description.take(360)}"

        internal fun describeCauseChain(e: Throwable): String =
            FirebaseAiResilience.describeCauseChain(e)

        internal fun shouldRetryWithFallback(e: Exception): Boolean =
            FirebaseAiResilience.shouldRetryWithFallback(e)

        internal fun shouldPreferUnaryFallback(e: Exception): Boolean =
            FirebaseAiResilience.shouldPreferUnaryFallback(e)

        internal fun formatImageError(e: Exception): String =
            FirebaseAiResilience.formatError(
                e = e,
                defaultMsg = "Erro inesperado ao gerar a ilustração com a IA. Tente novamente.",
                stoppedMsg = "O desenho vetorial ficou complexo demais para uma resposta. Tente novamente com descrição mais simples.",
                blockedMsg = "A descrição da cena foi bloqueada pelo filtro de segurança infantil. Tente personalizar com outra ideia."
            )
    }
}
