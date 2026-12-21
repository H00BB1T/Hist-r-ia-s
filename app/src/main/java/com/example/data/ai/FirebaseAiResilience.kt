package com.example.data.ai

import android.util.Log
import com.caverock.androidsvg.SVGParseException
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.UnsupportedUserLocationException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

internal object FirebaseAiResilience {
    const val PRIMARY_TIMEOUT_MS = 20_000L
    const val FALLBACK_TIMEOUT_MS = 20_000L
    const val FINAL_RETRY_TIMEOUT_MS = 16_000L
    const val FIRST_RETRY_DELAY_MS = 600L
    const val SECOND_RETRY_DELAY_MS = 1_200L

    private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_PHRASES = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    internal fun fullChainText(e: Throwable): String =
        generateSequence(e) { it.cause }
            .take(5)
            .joinToString(" | ") { "${it.javaClass.simpleName}: ${it.localizedMessage.orEmpty()}" }

    internal fun describeCauseChain(e: Throwable): String {
        val causes = generateSequence(e.cause) { it.cause }
            .take(3)
            .map { cause ->
                val msg = cause.localizedMessage?.trim().orEmpty()
                if (msg.isNotBlank()) "${cause.javaClass.simpleName}: ${msg.take(140)}"
                else cause.javaClass.simpleName
            }
            .toList()
        return causes.joinToString(" -> ")
    }

    internal fun isJsonDecodingFailure(e: Throwable): Boolean {
        if (e is SerializationException) return true
        val lower = fullChainText(e).lowercase()
        return "jsondecodingexception" in lower ||
            "serializationexception" in lower ||
            "expected end of the object" in lower ||
            "expected start of the object" in lower ||
            "unexpected json token" in lower
    }

    internal fun isNetworkFailure(e: Throwable): Boolean =
        generateSequence(e) { it.cause }.any {
            it is UnknownHostException || it is SocketTimeoutException || it is SSLException || it is IOException
        }

    internal fun hasNonTransientMarker(e: Throwable): Boolean {
        if (e is InvalidAPIKeyException || e is PermissionMissingException ||
            e is ServiceDisabledException || e is UnsupportedUserLocationException ||
            e is ContentBlockedException || e is PromptBlockedException
        ) {
            return true
        }
        val lower = fullChainText(e).lowercase()
        return "app check" in lower ||
            "appcheck" in lower ||
            "recaptcha" in lower ||
            "api key" in lower ||
            "permission_denied" in lower ||
            "billing" in lower ||
            NON_TRANSIENT_HTTP_REGEX.containsMatchIn(lower)
    }

    internal fun shouldRetryWithFallback(e: Exception): Boolean {
        if (hasNonTransientMarker(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException ||
            e is ResponseStoppedException || e is SerializationException ||
            e is UnknownException || e is IOException || isJsonDecodingFailure(e)
        ) {
            return true
        }
        if (e is SVGParseException || e is IllegalArgumentException || e is IllegalStateException) {
            return true
        }
        if (e is ServerException) {
            val msg = fullChainText(e).lowercase()
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    internal fun shouldPreferUnaryFallback(e: Exception): Boolean =
        e is UnknownException ||
            e is SerializationException ||
            e is RequestTimeoutException ||
            e is IOException ||
            isJsonDecodingFailure(e)

    internal fun shouldPerformFinalUnaryRetry(e: Exception): Boolean =
        !hasNonTransientMarker(e) && (
            isJsonDecodingFailure(e) ||
                e is UnknownException ||
                e is RequestTimeoutException ||
                e is QuotaExceededException ||
                isNetworkFailure(e) ||
                (e is ServerException && shouldRetryWithFallback(e))
            )

    suspend fun <T> runWithResilientFallback(
        tag: String,
        primaryModel: GenerativeModel,
        fallbackModel: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        finalRetryTimeoutMs: Long = FINAL_RETRY_TIMEOUT_MS,
        firstRetryDelayMs: Long = FIRST_RETRY_DELAY_MS,
        secondRetryDelayMs: Long = SECOND_RETRY_DELAY_MS,
        startUnary: Boolean = false,
        attemptBlock: suspend (model: GenerativeModel, isFallback: Boolean, useUnary: Boolean) -> T
    ): T {
        var preferUnary = startUnary
        try {
            return withTimeout(primaryTimeoutMs) {
                attemptBlock(primaryModel, false, startUnary)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            preferUnary = true
            Log.w(tag, "Attempt 1 (primary, unary=$startUnary) timed out; retrying on fallback (unary=true)", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!shouldRetryWithFallback(e)) throw e
            preferUnary = startUnary || shouldPreferUnaryFallback(e)
            Log.w(
                tag,
                "Attempt 1 (primary, unary=$startUnary) failed (${e.javaClass.simpleName}: ${describeCauseChain(e)}); " +
                    "retrying on fallback (unary=$preferUnary)",
                e
            )
        }

        if (firstRetryDelayMs > 0L) delay(firstRetryDelayMs)
        currentCoroutineContext().ensureActive()

        val retryAfterFallbackFailure: Exception = try {
            return withTimeout(fallbackTimeoutMs) {
                attemptBlock(fallbackModel, true, preferUnary)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(tag, "Attempt 2 (fallback, unary=$preferUnary) timed out; trying final unary retry", e)
            e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!shouldPerformFinalUnaryRetry(e)) throw e
            Log.w(
                tag,
                "Attempt 2 (fallback, unary=$preferUnary) failed (${e.javaClass.simpleName}: ${describeCauseChain(e)}); " +
                    "trying final unary retry",
                e
            )
            e
        }

        if (secondRetryDelayMs > 0L) delay(secondRetryDelayMs)
        currentCoroutineContext().ensureActive()

        return try {
            withTimeout(finalRetryTimeoutMs) {
                attemptBlock(fallbackModel, true, true)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                tag,
                "Attempt 3 (final unary fallback) also failed after ${retryAfterFallbackFailure.javaClass.simpleName}",
                e
            )
            throw e
        }
    }

    internal suspend fun collectModelText(
        model: GenerativeModel,
        prompt: String,
        useUnary: Boolean,
        onStreamingPreview: ((String) -> Unit)? = null
    ): String {
        return if (useUnary) {
            model.generateContent(prompt).text.orEmpty()
        } else {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamingPreview?.invoke(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    internal fun formatError(
        e: Exception,
        defaultMsg: String,
        quotaMsg: String = "Limite gratuito temporário da IA atingido. Aguarde alguns instantes e tente novamente.",
        stoppedMsg: String = "A resposta ficou longa demais para uma única tentativa. Tente simplificar o pedido.",
        appCheckMsg: String = "Falha na verificação de segurança (App Check/reCAPTCHA). Reabra o app com internet e tente novamente.",
        blockedMsg: String = "O conteúdo foi bloqueado pelo filtro de segurança infantil. Tente ajustar a descrição."
    ): String {
        val raw = e.localizedMessage.orEmpty().trim()
        val causeSummary = describeCauseChain(e)
        val chainLower = fullChainText(e).lowercase()
        val isGenericUnknown = e is UnknownException ||
            raw.equals("Something unexpected happened.", ignoreCase = true)

        return when {
            "app check" in chainLower || "appcheck" in chainLower || "recaptcha" in chainLower ||
                (e is ServerException && "403" in chainLower) -> {
                val detail = causeSummary.ifBlank { raw }
                "$appCheckMsg [$detail]"
            }
            e is QuotaExceededException -> quotaMsg
            e is ResponseStoppedException -> stoppedMsg
            e is ContentBlockedException || e is PromptBlockedException -> blockedMsg
            e is ServiceDisabledException || e is InvalidAPIKeyException || e is PermissionMissingException -> {
                val detail = causeSummary.ifBlank { raw }
                "Serviço de IA indisponível na configuração do projeto. [$detail]"
            }
            e is UnsupportedUserLocationException ->
                "A geração de IA não está disponível para esta região no momento."
            e is SVGParseException ->
                "Não foi possível renderizar o desenho vetorial gerado pela IA. Tente gerar novamente."
            isNetworkFailure(e) -> {
                val detail = causeSummary.ifBlank { e.javaClass.simpleName }
                "Falha de conexão com a IA. Verifique sua internet e tente novamente. [$detail]"
            }
            isJsonDecodingFailure(e) -> {
                val detail = causeSummary.ifBlank { raw.ifBlank { e.javaClass.simpleName } }
                "A resposta da IA chegou incompleta ou em formato inesperado. Tente novamente. [$detail]"
            }
            isGenericUnknown -> {
                val detail = causeSummary.ifBlank { e.javaClass.simpleName }
                "$defaultMsg [$detail]"
            }
            raw.isNotBlank() -> raw
            else -> "$defaultMsg [${e.javaClass.simpleName}]"
        }
    }
}
