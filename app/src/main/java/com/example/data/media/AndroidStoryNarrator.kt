package com.example.data.media

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.domain.model.NarrationVoicePreset
import com.example.domain.service.NarrationPlaybackState
import com.example.domain.service.StoryNarrator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

private const val TAG = "AndroidStoryNarrator"
private const val FADE_OUT_WINDOW_SECONDS = 30

class AndroidStoryNarrator(context: Context) : StoryNarrator {

    private val _state = MutableStateFlow(NarrationPlaybackState())
    override val state: StateFlow<NarrationPlaybackState> = _state.asStateFlow()

    private val narratorScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sleepTimerJob: Job? = null
    @Volatile
    private var sleepVolume: Float = 1.0f
    @Volatile
    private var activeSpeakToken: Int = 0

    private var tts: TextToSpeech? = null
    private var chapters: List<String> = emptyList()
    private var currentSentences: List<String> = emptyList()
    private var pendingAutoPlayChapter: Int? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val ptBr = Locale.forLanguageTag("pt-BR")
                val langResult = engine.setLanguage(ptBr)
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.forLanguageTag("pt"))
                }
                applyVoiceParameters(_state.value.activeVoice, _state.value.speed)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        val parsed = parseUtteranceId(utteranceId) ?: return
                        if (parsed.token != activeSpeakToken) return
                        _state.update {
                            it.copy(
                                isPlaying = true,
                                isPaused = false,
                                currentChapterIndex = parsed.chapterIndex,
                                currentSentenceIndex = parsed.sentenceIndex
                            )
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        val parsed = parseUtteranceId(utteranceId) ?: return
                        if (parsed.token != activeSpeakToken) return
                        val nextSentence = parsed.sentenceIndex + 1
                        if (nextSentence < currentSentences.size) {
                            narratorScope.launch {
                                if (parsed.token == activeSpeakToken && _state.value.isPlaying) {
                                    speakSingleSentence(parsed.chapterIndex, nextSentence, parsed.token)
                                }
                            }
                        } else if (parsed.chapterIndex + 1 < chapters.size) {
                            narratorScope.launch {
                                if (parsed.token == activeSpeakToken && _state.value.isPlaying) {
                                    playChapter(parsed.chapterIndex + 1)
                                }
                            }
                        } else {
                            narratorScope.launch {
                                if (parsed.token == activeSpeakToken) {
                                    cancelSleepTimerInternal(clearSelection = false)
                                    _state.update {
                                        it.copy(
                                            isPlaying = false,
                                            isPaused = false,
                                            currentSentenceIndex = 0,
                                            sleepFadeOutActive = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        val parsed = parseUtteranceId(utteranceId)
                        if (parsed != null && parsed.token != activeSpeakToken) return
                        _state.update {
                            it.copy(isPlaying = false, statusMessage = "Erro na reprodução de voz.")
                        }
                    }
                })
                _state.update { it.copy(isReady = true, statusMessage = null) }
                pendingAutoPlayChapter?.let { ch ->
                    pendingAutoPlayChapter = null
                    playChapter(ch)
                }
            } else {
                Log.w(TAG, "TTS initialization failed with status=$status")
                _state.update {
                    it.copy(isReady = false, statusMessage = "Síntese de voz indisponível neste dispositivo.")
                }
            }
        }
    }

    override fun loadStory(chapters: List<String>) {
        stop()
        this.chapters = chapters
        _state.update { it.copy(currentChapterIndex = 0, currentSentenceIndex = 0) }
    }

    override fun playChapter(chapterIndex: Int) {
        if (chapters.isEmpty()) return
        val safeChapter = chapterIndex.coerceIn(0, chapters.lastIndex)
        if (!_state.value.isReady) {
            pendingAutoPlayChapter = safeChapter
            return
        }
        val chapterText = chapters[safeChapter]
        currentSentences = splitSentences(chapterText)
        speakFrom(safeChapter, 0)
    }

    private fun speakFrom(chapterIndex: Int, startSentenceIndex: Int) {
        val engine = tts ?: return
        activeSpeakToken++
        val token = activeSpeakToken
        engine.stop()
        applyVoiceParameters(_state.value.activeVoice, _state.value.speed)
        if (currentSentences.isEmpty()) return

        speakSingleSentence(chapterIndex, startSentenceIndex, token)
        _state.update {
            it.copy(
                isPlaying = true,
                isPaused = false,
                currentChapterIndex = chapterIndex,
                currentSentenceIndex = startSentenceIndex,
                statusMessage = null
            )
        }
    }

    private fun speakSingleSentence(chapterIndex: Int, sentenceIndex: Int, token: Int) {
        val engine = tts ?: return
        val sentence = currentSentences.getOrNull(sentenceIndex) ?: return
        val effectiveRate = if (_state.value.sleepFadeOutActive) {
            (_state.value.speed * 0.88f).coerceAtLeast(0.65f)
        } else {
            _state.value.speed
        }
        engine.setSpeechRate(effectiveRate)
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, sleepVolume.coerceIn(0.05f, 1.0f))
        }
        engine.speak(sentence, TextToSpeech.QUEUE_FLUSH, params, "$token:$chapterIndex:$sentenceIndex")
    }

    override fun pause() {
        activeSpeakToken++
        tts?.stop()
        _state.update { it.copy(isPlaying = false, isPaused = true) }
    }

    override fun resume() {
        val current = _state.value
        if (chapters.isEmpty()) return
        val ch = current.currentChapterIndex.coerceIn(0, chapters.lastIndex)
        if (currentSentences.isEmpty()) {
            currentSentences = splitSentences(chapters[ch])
        }
        val sen = current.currentSentenceIndex.coerceIn(0, (currentSentences.size - 1).coerceAtLeast(0))
        speakFrom(ch, sen)
    }

    override fun stop() {
        activeSpeakToken++
        tts?.stop()
        cancelSleepTimerInternal(clearSelection = true)
        _state.update {
            it.copy(
                isPlaying = false,
                isPaused = false,
                currentSentenceIndex = 0,
                sleepFadeOutActive = false
            )
        }
    }

    override fun setPreset(preset: NarrationVoicePreset) {
        _state.update { it.copy(activeVoice = preset, speed = preset.rate) }
        applyVoiceParameters(preset, preset.rate)
        if (_state.value.isPlaying) {
            resume()
        }
    }

    override fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.65f, 1.5f)
        _state.update { it.copy(speed = clamped) }
        applyVoiceParameters(_state.value.activeVoice, clamped)
        if (_state.value.isPlaying) {
            resume()
        }
    }

    override fun setSleepTimer(minutes: Int?) {
        cancelSleepTimerInternal(clearSelection = true)
        if (minutes == null || minutes <= 0) {
            return
        }
        val totalSeconds = minutes * 60
        sleepVolume = 1.0f
        _state.update {
            it.copy(
                sleepTimerMinutes = minutes,
                sleepTimerRemainingSeconds = totalSeconds,
                sleepFadeOutActive = false,
                statusMessage = null
            )
        }
        sleepTimerJob = narratorScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1_000L)
                remaining--
                val fading = remaining in 1..FADE_OUT_WINDOW_SECONDS
                sleepVolume = if (fading) {
                    (remaining.toFloat() / FADE_OUT_WINDOW_SECONDS.toFloat()).coerceIn(0.06f, 1.0f)
                } else {
                    1.0f
                }
                _state.update {
                    it.copy(
                        sleepTimerRemainingSeconds = remaining,
                        sleepFadeOutActive = fading
                    )
                }
            }
            // Timer completed: stop narration softly and restore volume for next session
            activeSpeakToken++
            tts?.stop()
            sleepVolume = 1.0f
            _state.update {
                it.copy(
                    isPlaying = false,
                    isPaused = false,
                    sleepTimerMinutes = null,
                    sleepTimerRemainingSeconds = 0,
                    sleepFadeOutActive = false,
                    statusMessage = "Temporizador de dormir concluído. Bons sonhos!"
                )
            }
        }
    }

    private fun cancelSleepTimerInternal(clearSelection: Boolean) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepVolume = 1.0f
        if (clearSelection) {
            _state.update {
                it.copy(
                    sleepTimerMinutes = null,
                    sleepTimerRemainingSeconds = 0,
                    sleepFadeOutActive = false
                )
            }
        }
    }

    private fun applyVoiceParameters(preset: NarrationVoicePreset, speed: Float) {
        val engine = tts ?: return
        engine.setPitch(preset.pitch)
        engine.setSpeechRate(speed)
        runCatching {
            val ptVoices = engine.voices?.filter { it.locale.language == "pt" }.orEmpty()
            if (ptVoices.isNotEmpty()) {
                val chosen = when (preset) {
                    NarrationVoicePreset.CALM_FATHER -> ptVoices.lastOrNull()
                    else -> ptVoices.firstOrNull()
                }
                if (chosen != null) engine.voice = chosen
            }
        }
    }

    override fun release() {
        activeSpeakToken++
        cancelSleepTimerInternal(clearSelection = true)
        narratorScope.cancel()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private data class UtteranceParts(
        val token: Int,
        val chapterIndex: Int,
        val sentenceIndex: Int
    )

    companion object {
        private fun parseUtteranceId(utteranceId: String?): UtteranceParts? {
            val parts = utteranceId?.split(":") ?: return null
            if (parts.size != 3) return null
            return UtteranceParts(
                token = parts[0].toIntOrNull() ?: return null,
                chapterIndex = parts[1].toIntOrNull() ?: return null,
                sentenceIndex = parts[2].toIntOrNull() ?: return null
            )
        }

        fun formatRemainingTime(seconds: Int): String {
            val safe = seconds.coerceAtLeast(0)
            val mins = safe / 60
            val secs = safe % 60
            return String.format(Locale.forLanguageTag("pt-BR"), "%02d:%02d", mins, secs)
        }

        fun splitSentences(text: String): List<String> {
            return text.split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf(text.trim()) }
        }
    }
}
