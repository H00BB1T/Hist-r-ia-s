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
                InteractiveSoundType.FAIRY_DUST -> renderFairyDust(rng)
                InteractiveSoundType.MAGIC_PORTAL -> renderMagicPortal()
                InteractiveSoundType.TREASURE_FANFARE -> renderTreasureFanfare()
                InteractiveSoundType.CAMPFIRE -> renderCampfire(rng)
                InteractiveSoundType.CRICKETS_NIGHT -> renderCrickets()
                InteractiveSoundType.SNOW_CRUNCH -> renderSnowCrunch(rng)
                InteractiveSoundType.FROG_CROAK -> renderFrogCroak()
                InteractiveSoundType.ROOSTER_CROW -> renderRoosterCrow()
                InteractiveSoundType.LION_ROAR -> renderLionRoar(rng)
                InteractiveSoundType.DUCK_QUACK -> renderDuckQuack()
                InteractiveSoundType.HORSE_GALLOP -> renderHorseGallop(rng)
                InteractiveSoundType.BOING_JUMP -> renderBoingJump()
                InteractiveSoundType.SLIDE_WHISTLE -> renderSlideWhistle()
                InteractiveSoundType.APPLAUSE -> renderApplause(rng)
                InteractiveSoundType.CLOCK_TICK -> renderClockTick(rng)
                InteractiveSoundType.TRAIN_WHISTLE -> renderTrainWhistle()
                InteractiveSoundType.ROCKET_LAUNCH -> renderRocketLaunch(rng)
                InteractiveSoundType.PIRATE_BELL -> renderPirateBell()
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

        private fun renderFairyDust(rng: Random): DoubleArray {
            val buf = makeBuf(1.6)
            repeat(18) { i ->
                val start = i * 0.068 + rng.nextDouble(0.0, 0.025)
                val freq = 1568.0 + rng.nextDouble(0.0, 2200.0)
                addTone(
                    buf = buf,
                    startSec = start,
                    durationSec = 0.36,
                    freqStart = freq,
                    freqEnd = freq * 1.04,
                    amp = 0.28 + rng.nextDouble(0.0, 0.16),
                    attackSec = 0.005,
                    decayRate = 8.5,
                    overtoneAmp = 0.42
                )
            }
            return buf
        }

        private fun renderMagicPortal(): DoubleArray {
            val buf = makeBuf(1.8)
            var p1 = 0.0
            var p2 = 0.0
            for (i in buf.indices) {
                val frac = i.toDouble() / buf.size
                val env = sin(PI * frac) * (0.75 + 0.25 * sin(TWO_PI * 4.5 * frac))
                val sweep = 260.0 + 780.0 * frac * frac
                val wobble = 1.0 + 0.14 * sin(TWO_PI * 6.0 * frac)
                p1 += TWO_PI * (sweep * wobble) / SAMPLE_RATE
                p2 += TWO_PI * (sweep * 1.498) / SAMPLE_RATE
                buf[i] = (sin(p1) * 0.55 + sin(p2) * 0.35 + sin(p1 * 2.0) * 0.18) * env
            }
            return buf
        }

        private fun renderTreasureFanfare(): DoubleArray {
            val buf = makeBuf(1.65)
            // Bright playful C5-E5-G5-C6 horn fanfare
            val notes = listOf(
                Triple(0.04, 0.16, 523.25),
                Triple(0.22, 0.16, 659.25),
                Triple(0.40, 0.18, 783.99),
                Triple(0.60, 0.85, 1046.50)
            )
            notes.forEach { (start, dur, freq) ->
                addTone(buf, startSec = start, durationSec = dur, freqStart = freq, amp = 0.50, attackSec = 0.015, decayRate = 2.1, overtoneAmp = 0.42)
            }
            // Sparkle harmony underneath the final note
            addTone(buf, startSec = 0.60, durationSec = 0.85, freqStart = 659.25, amp = 0.26, attackSec = 0.02, decayRate = 2.4, overtoneAmp = 0.20)
            addTone(buf, startSec = 0.60, durationSec = 0.85, freqStart = 783.99, amp = 0.26, attackSec = 0.02, decayRate = 2.4, overtoneAmp = 0.20)
            return buf
        }

        private fun renderCampfire(rng: Random): DoubleArray {
            val buf = makeBuf(2.0)
            var lp = 0.0
            for (i in buf.indices) {
                val frac = i.toDouble() / buf.size
                val env = sin(PI * frac).coerceAtLeast(0.0)
                val white = rng.nextDouble(-1.0, 1.0)
                lp = lp * 0.90 + white * 0.10
                val crackle = if (rng.nextInt(950) == 0) rng.nextDouble(0.45, 0.95) * (if (rng.nextBoolean()) 1.0 else -1.0) else 0.0
                buf[i] = (lp * 0.62 + crackle * 0.72) * env
            }
            return buf
        }

        private fun renderCrickets(): DoubleArray {
            val buf = makeBuf(1.9)
            val pulseStarts = doubleArrayOf(0.05, 0.16, 0.27, 0.72, 0.83, 0.94, 1.38, 1.49)
            pulseStarts.forEach { start ->
                val startIdx = (start * SAMPLE_RATE).toInt()
                val len = (0.075 * SAMPLE_RATE).toInt()
                for (i in 0 until len) {
                    val idx = startIdx + i
                    if (idx >= buf.size) break
                    val t = i.toDouble() / SAMPLE_RATE
                    val frac = i.toDouble() / len
                    val env = sin(PI * frac) * (0.65 + 0.35 * sin(TWO_PI * 48.0 * t))
                    buf[idx] += sin(TWO_PI * 4120.0 * t) * env * 0.55
                }
            }
            return buf
        }

        private fun renderSnowCrunch(rng: Random): DoubleArray {
            val buf = makeBuf(1.45)
            val steps = doubleArrayOf(0.05, 0.52, 0.98)
            steps.forEach { start ->
                val startIdx = (start * SAMPLE_RATE).toInt()
                val len = (0.24 * SAMPLE_RATE).toInt()
                var prev = 0.0
                for (i in 0 until len) {
                    val idx = startIdx + i
                    if (idx >= buf.size) break
                    val frac = i.toDouble() / len
                    val env = sin(PI * frac) * exp(-2.2 * frac)
                    val white = rng.nextDouble(-1.0, 1.0)
                    // High-pass icy crunch + grit
                    val hp = white - prev * 0.72
                    prev = white
                    buf[idx] += hp * env * 0.55
                }
            }
            return buf
        }

        private fun renderFrogCroak(): DoubleArray {
            val buf = makeBuf(1.15)
            val croaks = listOf(0.06 to 0.26, 0.54 to 0.32)
            croaks.forEach { (start, dur) ->
                val startIdx = (start * SAMPLE_RATE).toInt()
                val len = (dur * SAMPLE_RATE).toInt()
                var phase = 0.0
                for (i in 0 until len) {
                    val idx = startIdx + i
                    if (idx >= buf.size) break
                    val t = i.toDouble() / SAMPLE_RATE
                    val frac = i.toDouble() / len
                    val freq = 165.0 + 75.0 * sin(PI * frac)
                    phase += TWO_PI * freq / SAMPLE_RATE
                    val rattle = 0.5 + 0.5 * sin(TWO_PI * 32.0 * t)
                    val env = sin(PI * frac) * rattle
                    buf[idx] += (sin(phase) + 0.55 * sin(phase * 2.0) + 0.25 * sin(phase * 3.0)) * env * 0.55
                }
            }
            return buf
        }

        private fun renderRoosterCrow(): DoubleArray {
            val buf = makeBuf(1.55)
            // Classic playful 4-syllable "có-có-ri-có!" contour
            val parts = listOf(
                Triple(0.06, 0.14, 620.0 to 740.0),
                Triple(0.24, 0.14, 700.0 to 820.0),
                Triple(0.44, 0.18, 760.0 to 980.0),
                Triple(0.68, 0.58, 920.0 to 620.0)
            )
            parts.forEach { (start, dur, freqs) ->
                addTone(buf, startSec = start, durationSec = dur, freqStart = freqs.first, freqEnd = freqs.second, amp = 0.48, attackSec = 0.02, decayRate = 1.9, overtoneAmp = 0.45)
            }
            return buf
        }

        private fun renderLionRoar(rng: Random): DoubleArray {
            val buf = makeBuf(1.55)
            var lp = 0.0
            var phase = 0.0
            for (i in buf.indices) {
                val frac = i.toDouble() / buf.size
                val env = (if (frac < 0.12) frac / 0.12 else 1.0) * exp(-1.6 * frac) * sin(PI * frac.coerceAtMost(0.99))
                val baseFreq = 128.0 - 46.0 * frac + 6.0 * sin(TWO_PI * 11.0 * frac)
                phase += TWO_PI * baseFreq / SAMPLE_RATE
                val white = rng.nextDouble(-1.0, 1.0)
                lp = lp * 0.86 + white * 0.14
                buf[i] = (sin(phase) * 0.52 + sin(phase * 2.0) * 0.25 + lp * 0.65) * env * 1.1
            }
            return buf
        }

        private fun renderDuckQuack(): DoubleArray {
            val buf = makeBuf(0.95)
            listOf(0.05, 0.40).forEach { start ->
                val startIdx = (start * SAMPLE_RATE).toInt()
                val len = (0.22 * SAMPLE_RATE).toInt()
                var phase = 0.0
                for (i in 0 until len) {
                    val idx = startIdx + i
                    if (idx >= buf.size) break
                    val frac = i.toDouble() / len
                    val freq = 390.0 + 180.0 * (1.0 - frac) + 45.0 * sin(PI * frac)
                    phase += TWO_PI * freq / SAMPLE_RATE
                    val env = sin(PI * frac) * (0.7 + 0.3 * sin(TWO_PI * 24.0 * frac))
                    // Nasal harmonic richness
                    buf[idx] += (sin(phase) * 0.5 + sin(phase * 2.0) * 0.45 + sin(phase * 3.0) * 0.35 + sin(phase * 4.0) * 0.2) * env * 0.42
                }
            }
            return buf
        }

        private fun renderHorseGallop(rng: Random): DoubleArray {
            val buf = makeBuf(1.6)
            // Classic clip-clop triplet pattern
            val hooves = listOf(
                0.04 to 340.0, 0.16 to 430.0, 0.28 to 310.0,
                0.56 to 345.0, 0.68 to 440.0, 0.80 to 305.0,
                1.08 to 340.0, 1.20 to 435.0, 1.32 to 315.0
            )
            hooves.forEach { (start, pitch) ->
                val startIdx = (start * SAMPLE_RATE).toInt()
                val len = (0.065 * SAMPLE_RATE).toInt()
                for (i in 0 until len) {
                    val idx = startIdx + i
                    if (idx >= buf.size) break
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = exp(-58.0 * t)
                    val hollow = sin(TWO_PI * pitch * t) + 0.45 * sin(TWO_PI * pitch * 1.9 * t)
                    val tap = rng.nextDouble(-0.22, 0.22)
                    buf[idx] += (hollow + tap) * env * 0.78
                }
            }
            return buf
        }

        private fun renderBoingJump(): DoubleArray {
            val buf = makeBuf(0.95)
            var phase = 0.0
            for (i in buf.indices) {
                val frac = i.toDouble() / buf.size
                val t = i.toDouble() / SAMPLE_RATE
                val glide = 170.0 + 460.0 * frac
                val vibrato = 1.0 + 0.24 * sin(TWO_PI * 16.0 * t) * exp(-2.2 * t)
                phase += TWO_PI * (glide * vibrato) / SAMPLE_RATE
                val env = (if (t < 0.015) t / 0.015 else 1.0) * exp(-2.8 * t)
                buf[i] = (sin(phase) + 0.22 * sin(phase * 2.0)) * env * 0.78
            }
            return buf
        }

        private fun renderSlideWhistle(): DoubleArray {
            val buf = makeBuf(1.15)
            var phase = 0.0
            for (i in buf.indices) {
                val frac = i.toDouble() / buf.size
                val freq = if (frac < 0.52) {
                    520.0 + 1380.0 * (frac / 0.52)
                } else {
                    1900.0 - 1340.0 * ((frac - 0.52) / 0.48)
                }
                phase += TWO_PI * freq / SAMPLE_RATE
                val env = sin(PI * frac) * 0.85
                buf[i] = (sin(phase) + 0.09 * sin(phase * 2.0)) * env * 0.65
            }
            return buf
        }

        private fun renderApplause(rng: Random): DoubleArray {
            val buf = makeBuf(1.75)
            // Soft cheerful layered hand-claps
            repeat(28) {
                val start = rng.nextDouble(0.02, 1.38)
                val startIdx = (start * SAMPLE_RATE).toInt()
                val len = (0.075 * SAMPLE_RATE).toInt()
                var prev = 0.0
                val gain = rng.nextDouble(0.25, 0.55)
                for (i in 0 until len) {
                    val idx = startIdx + i
                    if (idx >= buf.size) break
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = exp(-52.0 * t)
                    val white = rng.nextDouble(-1.0, 1.0)
                    val snap = white - prev * 0.45
                    prev = white
                    buf[idx] += snap * env * gain
                }
            }
            // Overall gentle fade-out
            for (i in buf.indices) {
                val frac = i.toDouble() / buf.size
                if (frac > 0.72) buf[i] *= (1.0 - frac) / 0.28
            }
            return buf
        }

        private fun renderClockTick(rng: Random): DoubleArray {
            val buf = makeBuf(1.7)
            val ticks = listOf(0.08 to 720.0, 0.52 to 540.0, 0.96 to 720.0, 1.40 to 540.0)
            ticks.forEach { (start, pitch) ->
                val startIdx = (start * SAMPLE_RATE).toInt()
                val len = (0.055 * SAMPLE_RATE).toInt()
                for (i in 0 until len) {
                    val idx = startIdx + i
                    if (idx >= buf.size) break
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = exp(-85.0 * t)
                    val click = sin(TWO_PI * pitch * t) + 0.35 * sin(TWO_PI * pitch * 2.4 * t) + rng.nextDouble(-0.2, 0.2)
                    buf[idx] += click * env * 0.85
                }
            }
            return buf
        }

        private fun renderTrainWhistle(): DoubleArray {
            val buf = makeBuf(1.7)
            // Classic nostalgic two-blast steam train chord (F#4 + A#4 + C#5)
            val blasts = listOf(0.06 to 0.55, 0.82 to 0.72)
            val freqs = doubleArrayOf(370.0, 466.16, 554.37)
            blasts.forEach { (start, dur) ->
                freqs.forEachIndexed { idx, freq ->
                    addTone(
                        buf = buf,
                        startSec = start,
                        durationSec = dur,
                        freqStart = freq,
                        freqEnd = freq * 0.992,
                        amp = if (idx == 0) 0.36 else 0.28,
                        attackSec = 0.06,
                        decayRate = 1.2,
                        overtoneAmp = 0.28
                    )
                }
            }
            return buf
        }

        private fun renderRocketLaunch(rng: Random): DoubleArray {
            val buf = makeBuf(2.0)
            var lp = 0.0
            var phase = 0.0
            for (i in buf.indices) {
                val frac = i.toDouble() / buf.size
                val env = (if (frac < 0.14) frac / 0.14 else 1.0) * (if (frac > 0.78) (1.0 - frac) / 0.22 else 1.0)
                val white = rng.nextDouble(-1.0, 1.0)
                val alpha = 0.08 + 0.28 * frac
                lp = lp * (1.0 - alpha) + white * alpha
                val whineFreq = 180.0 + 760.0 * frac * frac
                phase += TWO_PI * whineFreq / SAMPLE_RATE
                buf[i] = (lp * 0.95 + sin(phase) * 0.18) * env
            }
            return buf
        }

        private fun renderPirateBell(): DoubleArray {
            val buf = makeBuf(1.65)
            // Classic deep metallic ship bell double-clang
            listOf(0.06, 0.52).forEach { start ->
                addTone(buf, startSec = start, durationSec = 0.95, freqStart = 587.33, amp = 0.48, attackSec = 0.005, decayRate = 2.8, overtoneAmp = 0.18)
                addTone(buf, startSec = start, durationSec = 0.75, freqStart = 1174.66, amp = 0.26, attackSec = 0.004, decayRate = 3.9, overtoneAmp = 0.12)
                addTone(buf, startSec = start, durationSec = 0.60, freqStart = 1620.0, amp = 0.22, attackSec = 0.004, decayRate = 5.2, overtoneAmp = 0.08)
            }
            return buf
        }
    }
}
