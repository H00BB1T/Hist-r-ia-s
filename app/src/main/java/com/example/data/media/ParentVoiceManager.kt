package com.example.data.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.example.domain.service.ParentVoiceEngine
import com.example.domain.service.ParentVoicePlaybackState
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class ParentVoiceManager(
    private val context: Context
) : ParentVoiceEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var timerJob: Job? = null
    private var playbackPollJob: Job? = null
    private var currentOutputFile: File? = null
    private var currentRecordingKey: String? = null
    private var recordingStartMs: Long = 0L

    private val _state = MutableStateFlow(ParentVoicePlaybackState())
    override val state: StateFlow<ParentVoicePlaybackState> = _state.asStateFlow()

    private fun recordingsDir(): File {
        val dir = File(context.filesDir, "parent_recordings")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    override fun startRecording(storageKey: String): Result<String> {
        stopPlayback()
        cancelRecording()
        val safeName = storageKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(recordingsDir(), "${safeName}_${System.currentTimeMillis()}.m4a")
        return try {
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(22_050)
                setMaxDuration(MAX_RECORDING_MS)
                setOutputFile(file.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        stopRecording()
                    }
                }
                prepare()
                start()
            }
            recorder = mediaRecorder
            currentOutputFile = file
            currentRecordingKey = storageKey
            recordingStartMs = System.currentTimeMillis()
            _state.update {
                it.copy(
                    isRecording = true,
                    recordingTargetKey = storageKey,
                    recordingSeconds = 0,
                    errorMessage = null
                )
            }
            timerJob?.cancel()
            timerJob = scope.launch {
                while (isActive) {
                    delay(500L)
                    val elapsedSec = ((System.currentTimeMillis() - recordingStartMs) / 1000L).toInt()
                    _state.update { st ->
                        if (st.isRecording) st.copy(recordingSeconds = elapsedSec) else st
                    }
                }
            }
            Result.success(file.absolutePath)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            runCatching { file.delete() }
            recorder = null
            currentOutputFile = null
            currentRecordingKey = null
            _state.update {
                it.copy(
                    isRecording = false,
                    recordingTargetKey = null,
                    errorMessage = "Não foi possível iniciar o microfone agora."
                )
            }
            Result.failure(e)
        }
    }

    override fun stopRecording(): Result<Pair<String, Int>> {
        val activeRecorder = recorder
        val file = currentOutputFile
        timerJob?.cancel()
        timerJob = null
        recorder = null
        currentOutputFile = null
        currentRecordingKey = null

        val elapsedSec = (((System.currentTimeMillis() - recordingStartMs).coerceAtLeast(1000L)) / 1000L).toInt()
        _state.update {
            it.copy(
                isRecording = false,
                recordingTargetKey = null,
                recordingSeconds = 0
            )
        }

        if (activeRecorder == null || file == null) {
            return Result.failure(IllegalStateException("Nenhuma gravação ativa."))
        }
        return try {
            activeRecorder.stop()
            activeRecorder.release()
            if (!file.exists() || file.length() == 0L) {
                Result.failure(IllegalStateException("A gravação ficou vazia. Tente novamente."))
            } else {
                Result.success(file.absolutePath to elapsedSec)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to finalize recording", e)
            runCatching { activeRecorder.release() }
            runCatching { file.delete() }
            Result.failure(IllegalStateException("Gravação muito curta ou interrompida. Tente gravar por pelo menos 1 segundo."))
        }
    }

    override fun cancelRecording() {
        timerJob?.cancel()
        timerJob = null
        val activeRecorder = recorder
        val file = currentOutputFile
        recorder = null
        currentOutputFile = null
        currentRecordingKey = null
        if (activeRecorder != null) {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.release() }
        }
        if (file != null) {
            runCatching { file.delete() }
        }
        _state.update {
            it.copy(
                isRecording = false,
                recordingTargetKey = null,
                recordingSeconds = 0
            )
        }
    }

    override fun playRecording(storageKey: String, filePath: String) {
        stopPlayback()
        val file = File(filePath)
        if (!file.exists() || file.length() == 0L) {
            _state.update { it.copy(errorMessage = "Arquivo de voz não encontrado neste aparelho.") }
            return
        }
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener { stopPlayback() }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    true
                }
                prepare()
                start()
            }
            player = mp
            val durSec = (mp.duration / 1000).coerceAtLeast(1)
            _state.update {
                it.copy(
                    isPlaying = true,
                    playingKey = storageKey,
                    playbackPositionSec = 0,
                    playbackDurationSec = durSec,
                    errorMessage = null
                )
            }
            playbackPollJob?.cancel()
            playbackPollJob = scope.launch {
                while (isActive && player != null) {
                    delay(400L)
                    val pos = runCatching { (player?.currentPosition ?: 0) / 1000 }.getOrDefault(0)
                    _state.update { st ->
                        if (st.isPlaying) st.copy(playbackPositionSec = pos) else st
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play recording", e)
            stopPlayback()
            _state.update { it.copy(errorMessage = "Não foi possível reproduzir o áudio gravado.") }
        }
    }

    override fun stopPlayback() {
        playbackPollJob?.cancel()
        playbackPollJob = null
        val mp = player
        player = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        _state.update {
            it.copy(
                isPlaying = false,
                playingKey = null,
                playbackPositionSec = 0
            )
        }
    }

    override fun deleteFile(filePath: String) {
        if (filePath.isBlank()) return
        runCatching {
            val f = File(filePath)
            if (f.exists()) f.delete()
        }
    }

    override fun release() {
        cancelRecording()
        stopPlayback()
        scope.cancel()
    }

    companion object {
        private const val TAG = "ParentVoiceManager"
        private const val MAX_RECORDING_MS = 5 * 60 * 1000 // 5 minutes per chapter
    }
}
