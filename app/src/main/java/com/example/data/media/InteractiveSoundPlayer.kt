package com.example.data.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.domain.model.InteractiveSoundType
import com.example.domain.service.StorySoundPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * On-device procedural sound effect synthesizer for interactive children's stories.
 * Uses Android AudioTrack with 16-bit mono PCM (22050 Hz) so all 16 effects play
 * offline with zero network dependency, zero extra permissions, and zero copyright risk.
 */
class InteractiveSoundPlayer(
    @Suppress("UNUSED_PARAMETER") context: Context? = null
) : StorySoundPlayer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null
    private var activeTrack: AudioTrack? = null

    private val _playingCueId = MutableStateFlow<String?>(null)
    override val playingCueId: StateFlow<String?> = _playingCueId.asStateFlow()

    override fun playSound(soundType: InteractiveSoundType, cueId: String?) {
        stop()
        val tokenId = cueId ?: "preview_${soundType.name}"
        _playingCueId.value = tokenId
        playJob = scope.launch {
            var track: AudioTrack? = null
            try {
                val pcm = synthesizePcm(soundType)
                if (!isActive || pcm.isEmpty()) return@launch

                val byteSize = pcm.size * 2
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(byteSize)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                activeTrack = track
                track.write(pcm, 0, pcm.size)
                if (!isActive) return@launch
                track.play()

                val durationMs = ((pcm.size.toDouble() / SAMPLE_RATE) * 1000.0).toLong().coerceAtLeast(250L)
                kotlinx.coroutines.delay(durationMs + 80L)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Sound synthesis/playback failed for $soundType", e)
            } finally {
                runCatching {
                    track?.stop()
                    track?.release()
                }
                if (activeTrack === track) {
                    activeTrack = null
                }
                if (_playingCueId.value == tokenId) {
                    _playingCueId.value = null
                }
            }
        }
    }

    override fun stop() {
        playJob?.cancel()
        playJob = null
        runCatching {
            activeTrack?.pause()
            activeTrack?.flush()
            activeTrack?.stop()
            activeTrack?.release()
        }
        activeTrack = null
        _playingCueId.value = null
    }

    override fun release() {
        stop()
        scope.cancel()
    }

    companion object {
        private const val TAG = "InteractiveSoundPlayer"
        const val SAMPLE_RATE = 22050
        private const val TWO_PI = 2.0 * PI

        internal fun synthesizePcm(soundType: InteractiveSoundType): ShortArray {
            val rng = Random(soundType.ordinal * 9973 + 42)
            val samples: DoubleArray = when (soundType) {
                InteractiveSoundType.MAGIC_SPARKLE -> renderSparkle()
                InteractiveSoundType.HAPPY_CHIME -> renderHappyChime()
                InteractiveSoundType.MUSIC_BOX -> renderMusicBox()
                InteractiveSoundType.SOFT_RAIN -> renderSoftRain(rng)
                InteractiveSoundType.THUNDER -> renderThunder(rng)
                InteractiveSoundType.WIND_WHOOSH -> renderWind(rng)
                InteractiveSoundType.FOREST_BIRDS -> renderBirds()
                InteractiveSoundType.OCEAN_WAVES -> renderOceanWaves(rng)
                InteractiveSoundType.SPLASH -> renderSplash(rng)
                InteractiveSoundType.OWLET_HOOT -> renderOwlHoot()
                InteractiveSoundType.CAT_MEOW -> renderCatMeow()
                InteractiveSoundType.DOG_BARK -> renderDogBark(rng)
                InteractiveSoundType.FOOTSTEPS -> renderFootsteps(rng)
                InteractiveSoundType.DOOR_KNOCK -> renderDoorKnock(rng)
                InteractiveSoundType.LAUGH_GIGGLE -> renderLaughGiggle()
                InteractiveSoundType.HEARTBEAT_SOFT -> renderHeartbeat()
            }
            return normalizeToPcm16(samples, targetPeak = 0.72)
        }

        private fun normalizeToPcm16(samples: DoubleArray, targetPeak: Double): ShortArray {
            var peak = 0.0
            for (s in samples) {
                val abs = kotlin.math.abs(s)
                if (abs > peak) peak = abs
            }
            val scale = if (peak > 1e-6) (targetPeak / peak).coerceAtMost(1.0) else 0.0
            val out = ShortArray(samples.size)
            for (i in samples.indices) {
                val clamped = (samples[i] * scale).coerceIn(-0.98, 0.98)
                out[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
            }
            return out
        }

        private fun makeBuf(durationSec: Double): DoubleArray =
            DoubleArray((SAMPLE_RATE * durationSec).toInt().coerceAtLeast(1))

        private fun addTone(
            buf: DoubleArray,
            startSec: Double,
            durationSec: Double,
            freqStart: Double,
            freqEnd: Double = freqStart,
            amp: Double = 0.5,
            attackSec: Double = 0.015,
            decayRate: Double = 4.5,
            overtoneAmp: Double = 0.2
        ) {
            val startIdx = (startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
            val len = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
            var phase = 0.0
            for (i in 0 until len) {
                val idx = startIdx + i
                if (idx >= buf.size) break
                val t = i.toDouble() / SAMPLE_RATE
                val frac = i.toDouble() / len
                val freq = freqStart + (freqEnd - freqStart) * frac
                phase += TWO_PI * freq / SAMPLE_RATE
                val attack = if (t < attackSec) (t / attackSec) else 1.0
                val release = if (frac > 0.85) ((1.0 - frac) / 0.15) else 1.0
                val env = attack * release * exp(-decayRate * t)
                val sig = sin(phase) + overtoneAmp * sin(phase * 2.0) + 0.08 * sin(phase * 3.0)
                buf[idx] += sig * env * amp
            }
        }

        private fun renderSparkle(): DoubleArray {
            val buf = makeBuf(1.35)
            val notes = doubleArrayOf(880.0, 1174.66, 1318.51, 1567.98, 1760.0, 2093.0, 2637.0)
            notes.forEachIndexed { idx, freq ->
                addTone(
                    buf = buf,
                    startSec = idx * 0.085,
                    durationSec = 0.65,
                    freqStart = freq,
                    amp = 0.42 - idx * 0.025,
                    attackSec = 0.008,
                    decayRate = 5.5,
                    overtoneAmp = 0.35
                )
            }
            return buf
        }

        private fun renderHappyChime(): DoubleArray {
            val buf = makeBuf(1.3)
            val chord = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
            chord.forEachIndexed { idx, freq ->
                addTone(
                    buf = buf,
                    startSec = idx * 0.09,
                    durationSec = 0.85,
                    freqStart = freq,
                    amp = 0.48,
                    attackSec = 0.01,
                    decayRate = 3.8,
                    overtoneAmp = 0.25
                )
            }
            return buf
        }

        private fun renderMusicBox(): DoubleArray {
            val buf = makeBuf(2.0)
            // Gentle lullaby arpeggio (C major 9 feel)
            val melody = listOf(
                0.00 to 523.25,
                0.22 to 659.25,
                0.44 to 783.99,
                0.66 to 987.77,
                0.90 to 1046.50,
                1.14 to 783.99,
                1.38 to 659.25
            )
            melody.forEach { (start, freq) ->
                addTone(
                    buf = buf,
                    startSec = start,
                    durationSec = 0.65,
                    freqStart = freq,
                    amp = 0.45,
                    attackSec = 0.005,
                    decayRate = 4.2,
                    overtoneAmp = 0.18
                )
            }
            return buf
        }

        private fun renderSoftRain(rng: Random): DoubleArray {
            val buf = makeBuf(1.9)
            var lp = 0.0
            for (i in buf.indices) {
                val frac = i.toDouble() / buf.size
                val env = sin(PI * frac).coerceAtLeast(0.0)
                val white = rng.nextDouble(-1.0, 1.0)
                // Gentle low-pass hiss
                lp = lp * 0.78 + white * 0.22
                val droplet = if (rng.nextInt(1400) == 0) rng.nextDouble(0.25, 0.55) else 0.0
                buf[i] = (lp * 0.65 + droplet) * env * 0.85
            }
            return buf
        }

        private fun renderThunder(rng: Random): DoubleArray {
            val buf = makeBuf(1.9)
            var lp1 = 0.0
            var lp2 = 0.0
            for (i in buf.indices) {
                val t = i.toDouble() / SAMPLE_RATE
                val attack = if (t < 0.08) t / 0.08 else 1.0
                val rumble = attack * exp(-1.9 * t) * (0.8 + 0.2 * sin(TWO_PI * 3.1 * t))
                val white = rng.nextDouble(-1.0, 1.0)
                lp1 = lp1 * 0.94 + white * 0.06
                lp2 = lp2 * 0.95 + lp1 * 0.05
                val sub = sin(TWO_PI * 52.0 * t) * 0.25
                buf[i] = (lp2 * 2.1 + sub) * rumble * 0.9
            }
            return buf
        }

        private fun renderWind(rng: Random): DoubleArray {
            val buf = makeBuf(1.75)
            var lp = 0.0
            for (i in buf.indices) {
                val frac = i.toDouble() / buf.size
                val env = sin(PI * frac) * (0.65 + 0.35 * sin(TWO_PI * 1.4 * frac))
                val white = rng.nextDouble(-1.0, 1.0)
                val cutoff = 0.84 + 0.10 * sin(TWO_PI * 1.1 * frac)
                lp = lp * cutoff + white * (1.0 - cutoff)
                buf[i] = lp * env * 1.4
            }
            return buf
        }

        private fun renderBirds(): DoubleArray {
            val buf = makeBuf(1.45)
            val chirps = listOf(
                Triple(0.05, 2100.0, 2950.0),
                Triple(0.18, 2500.0, 3200.0),
                Triple(0.48, 2350.0, 1850.0),
                Triple(0.64, 2400.0, 3300.0),
                Triple(0.95, 2600.0, 3450.0),
                Triple(1.10, 2900.0, 2250.0)
            )
            chirps.forEach { (start, f0, f1) ->
                addTone(
                    buf = buf,
                    startSec = start,
                    durationSec = 0.13,
                    freqStart = f0,
                    freqEnd = f1,
                    amp = 0.45,
                    attackSec = 0.012,
                    decayRate = 9.0,
                    overtoneAmp = 0.10
                )
            }
            return buf
        }

        private fun renderOceanWaves(rng: Random): DoubleArray {
            val buf = makeBuf(2.1)
            var lp = 0.0
            for (i in buf.indices) {
                val frac = i.toDouble() / buf.size
                val swell = (0.35 + 0.65 * sin(PI * frac)) * (0.65 + 0.35 * sin(TWO_PI * 0.9 * frac))
                val white = rng.nextDouble(-1.0, 1.0)
                val alpha = 0.06 + 0.08 * sin(PI * frac)
                lp = lp * (1.0 - alpha) + white * alpha
                buf[i] = lp * swell * 1.8
            }
            return buf
        }

        private fun renderSplash(rng: Random): DoubleArray {
            val buf = makeBuf(0.95)
            var lp = 0.0
            for (i in buf.indices) {
                val t = i.toDouble() / SAMPLE_RATE
                val env = (if (t < 0.02) t / 0.02 else 1.0) * exp(-4.8 * t)
                val white = rng.nextDouble(-1.0, 1.0)
                lp = lp * 0.68 + white * 0.32
                val plop = if (t < 0.18) sin(TWO_PI * (240.0 + 480.0 * (t / 0.18)) * t) * 0.45 else 0.0
                buf[i] = (lp * 0.75 + plop) * env
            }
            return buf
        }

        private fun renderOwlHoot(): DoubleArray {
            val buf = makeBuf(1.55)
            // Classic soft two-note "hoo... hoo-oo"
            addTone(buf, startSec = 0.08, durationSec = 0.42, freqStart = 415.0, freqEnd = 392.0, amp = 0.52, attackSec = 0.06, decayRate = 2.6, overtoneAmp = 0.05)
            addTone(buf, startSec = 0.68, durationSec = 0.58, freqStart = 430.0, freqEnd = 370.0, amp = 0.48, attackSec = 0.07, decayRate = 2.4, overtoneAmp = 0.05)
            return buf
        }

        private fun renderCatMeow(): DoubleArray {
            val buf = makeBuf(0.95)
            val len = buf.size
            var phase = 0.0
            for (i in 0 until len) {
                val frac = i.toDouble() / len
                val freq = when {
                    frac < 0.25 -> 490.0 + 340.0 * (frac / 0.25)
                    frac < 0.68 -> 830.0 - 90.0 * ((frac - 0.25) / 0.43)
                    else -> 740.0 - 270.0 * ((frac - 0.68) / 0.32)
                }
                phase += TWO_PI * freq / SAMPLE_RATE
                val env = sin(PI * frac) * 0.85
                buf[i] = (sin(phase) + 0.32 * sin(phase * 2.0) + 0.14 * sin(phase * 3.0)) * env * 0.55
            }
            return buf
        }

        private fun renderDogBark(rng: Random): DoubleArray {
            val buf = makeBuf(0.85)
            listOf(0.04, 0.36).forEach { start ->
                val startIdx = (start * SAMPLE_RATE).toInt()
                val dur = (0.19 * SAMPLE_RATE).toInt()
                var phase = 0.0
                for (i in 0 until dur) {
                    val idx = startIdx + i
                    if (idx >= buf.size) break
                    val frac = i.toDouble() / dur
                    val freq = 360.0 - 140.0 * frac + 25.0 * sin(PI * frac)
                    phase += TWO_PI * freq / SAMPLE_RATE
                    val env = sin(PI * frac) * exp(-2.2 * frac)
                    val grit = rng.nextDouble(-0.18, 0.18)
                    buf[idx] += (sin(phase) + 0.4 * sin(phase * 2.0) + grit) * env * 0.58
                }
            }
            return buf
        }

        private fun renderFootsteps(rng: Random): DoubleArray {
            val buf = makeBuf(1.35)
            val steps = doubleArrayOf(0.04, 0.34, 0.64, 0.94)
            steps.forEachIndexed { stepIdx, start ->
                val startIdx = (start * SAMPLE_RATE).toInt()
                val len = (0.095 * SAMPLE_RATE).toInt()
                val baseFreq = if (stepIdx % 2 == 0) 115.0 else 102.0
                for (i in 0 until len) {
                    val idx = startIdx + i
                    if (idx >= buf.size) break
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = exp(-36.0 * t)
                    val thud = sin(TWO_PI * (baseFreq - 30.0 * (i.toDouble() / len)) * t)
                    val crunch = rng.nextDouble(-0.35, 0.35)
                    buf[idx] += (thud * 0.8 + crunch) * env * 0.72
                }
            }
            return buf
        }

        private fun renderDoorKnock(rng: Random): DoubleArray {
            val buf = makeBuf(1.0)
            val knocks = doubleArrayOf(0.05, 0.27, 0.49)
            knocks.forEachIndexed { idx, start ->
                val startIdx = (start * SAMPLE_RATE).toInt()
                val len = (0.08 * SAMPLE_RATE).toInt()
                val pitch = 195.0 + idx * 12.0
                for (i in 0 until len) {
                    val p = startIdx + i
                    if (p >= buf.size) break
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = exp(-48.0 * t)
                    val wood = sin(TWO_PI * pitch * t) + 0.4 * sin(TWO_PI * pitch * 2.1 * t)
                    val tap = rng.nextDouble(-0.25, 0.25)
                    buf[p] += (wood + tap) * env * 0.78
                }
            }
            return buf
        }

        private fun renderLaughGiggle(): DoubleArray {
            val buf = makeBuf(1.05)
            // Playful ascending/bouncing giggling chimes
            val hops = listOf(
                0.04 to 660.0,
                0.18 to 784.0,
                0.32 to 740.0,
                0.46 to 880.0,
                0.60 to 1046.5
            )
            hops.forEach { (start, freq) ->
                addTone(buf, startSec = start, durationSec = 0.14, freqStart = freq, freqEnd = freq * 1.12, amp = 0.48, attackSec = 0.012, decayRate = 8.0, overtoneAmp = 0.22)
            }
            return buf
        }

        private fun renderHeartbeat(): DoubleArray {
            val buf = makeBuf(1.35)
            val beats = listOf(0.06 to 0.72, 0.25 to 0.50, 0.72 to 0.72, 0.91 to 0.50)
            beats.forEach { (start, amp) ->
                addTone(buf, startSec = start, durationSec = 0.16, freqStart = 88.0, freqEnd = 52.0, amp = amp, attackSec = 0.015, decayRate = 12.0, overtoneAmp = 0.15)
            }
            return buf
        }
    }
}
