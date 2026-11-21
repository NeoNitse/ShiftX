package com.sv.shiftxo.presentation.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class ShiftSoundEngine(context: Context) {

    private enum class SoundKey(val fileName: String) {
        PICKUP("shiftxo_sfx_pickup.wav"),
        PLACE("shiftxo_sfx_place.wav"),
        MOVE("shiftxo_sfx_move.wav"),
        INVALID("shiftxo_sfx_invalid.wav"),
        VICTORY("shiftxo_sfx_victory.wav"),
        DEFEAT("shiftxo_sfx_defeat.wav"),
        DRAW("shiftxo_sfx_draw.wav"),
    }

    @Volatile
    var isEnabled: Boolean = true

    private val isReleased = AtomicBoolean(false)
    private val cacheDir: File = context.applicationContext.cacheDir
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val soundIds = ConcurrentHashMap<SoundKey, Int>()
    private val loadedIds = ConcurrentHashMap<Int, Boolean>()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
        .apply {
            setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    loadedIds[sampleId] = true
                }
            }
        }

    init {
        scope.launch {
            if (isReleased.get()) return@launch
            prepareSound(SoundKey.PICKUP, synthesizePickup())
            prepareSound(SoundKey.PLACE, synthesizePlace())
            prepareSound(SoundKey.MOVE, synthesizeMove())
            prepareSound(SoundKey.INVALID, synthesizeInvalid())
            prepareSound(SoundKey.VICTORY, synthesizeVictory())
            prepareSound(SoundKey.DEFEAT, synthesizeDefeat())
            prepareSound(SoundKey.DRAW, synthesizeDraw())
        }
    }

    fun playPickUp() {
        play(key = SoundKey.PICKUP, volume = 0.65f, rate = 1.0f)
    }

    fun playPlace(moveStep: Int) {
        play(key = SoundKey.PLACE, volume = 0.85f, rate = tonalRateForStep(moveStep))
    }

    fun playMove(moveStep: Int) {
        play(key = SoundKey.MOVE, volume = 0.90f, rate = tonalRateForStep(moveStep))
    }

    fun playInvalid() {
        play(key = SoundKey.INVALID, volume = 0.72f, rate = 1.0f)
    }

    fun playVictory() {
        play(key = SoundKey.VICTORY, volume = 0.92f, rate = 1.0f)
    }

    fun playDefeat() {
        play(key = SoundKey.DEFEAT, volume = 0.80f, rate = 1.0f)
    }

    fun playDraw() {
        play(key = SoundKey.DRAW, volume = 0.72f, rate = 1.0f)
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        scope.cancel()
        runCatching {
            soundPool.release()
        }
        soundIds.clear()
        loadedIds.clear()
    }

    private fun tonalRateForStep(moveStep: Int): Float {
        val steps = (moveStep - 1).coerceAtLeast(0)
        return (1.0f + steps * 0.03f).coerceIn(1.0f, 1.36f)
    }

    private fun play(key: SoundKey, volume: Float, rate: Float) {
        if (!isEnabled || isReleased.get()) return
        val soundId = soundIds[key] ?: return
        if (loadedIds[soundId] != true) return
        runCatching {
            soundPool.play(soundId, volume, volume, 1, 0, rate)
        }
    }

    private fun prepareSound(key: SoundKey, samples: ShortArray) {
        if (isReleased.get()) return
        runCatching {
            val wavFile = File(cacheDir, key.fileName)
            writeWavFile(wavFile, samples)
            if (isReleased.get()) return
            val id = soundPool.load(wavFile.absolutePath, 1)
            soundIds[key] = id
        }
    }

    // 1. Light, dry tactile lift (~35 ms, subtle warm upward chirp)
    private fun synthesizePickup(): ShortArray {
        val durationSec = 0.035
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var phase = 0.0
        var overtonePhase = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / count
            val freq = 540.0 + 220.0 * progress
            phase += TWO_PI * freq / SAMPLE_RATE
            overtonePhase += TWO_PI * (freq * 1.5) / SAMPLE_RATE

            val env = smoothAttack(t, 0.002) * exp(-t * 92.0) * smoothTail(i, count)
            val transient = sin(TWO_PI * 1650.0 * t) * exp(-t * 420.0) * 0.16
            val body = sin(phase) * 0.72 + sin(overtonePhase) * 0.16
            samples[i] = floatToPcm16((body + transient) * env * 0.62)
        }
        return samples
    }

    // 2. Matte acrylic / wooden piece snapping into socket (~55 ms)
    private fun synthesizePlace(): ShortArray {
        val durationSec = 0.055
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var bodyPhase = 0.0
        var knockPhase = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val bodyFreq = 195.0 - 52.0 * (1.0 - exp(-t * 55.0))
            val knockFreq = 490.0 - 110.0 * (1.0 - exp(-t * 95.0))
            bodyPhase += TWO_PI * bodyFreq / SAMPLE_RATE
            knockPhase += TWO_PI * knockFreq / SAMPLE_RATE

            val bodyEnv = smoothAttack(t, 0.0014) * exp(-t * 56.0)
            val knockEnv = smoothAttack(t, 0.0008) * exp(-t * 140.0)
            val clickEnv = exp(-t * 520.0)

            val signal = (
                sin(bodyPhase) * 0.68 * bodyEnv +
                    sin(knockPhase) * 0.42 * knockEnv +
                    sin(TWO_PI * 1380.0 * t) * 0.16 * clickEnv
                ) * smoothTail(i, count)

            samples[i] = floatToPcm16(signal * 0.78)
        }
        return samples
    }

    // 3. Slightly richer resonant socket lock for MOVEMENT (~65 ms)
    private fun synthesizeMove(): ShortArray {
        val durationSec = 0.065
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var bodyPhase = 0.0
        var chimePhase = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val bodyFreq = 235.0 - 55.0 * (1.0 - exp(-t * 48.0))
            val chimeFreq = 587.33 // D5 soft woody harmonic
            bodyPhase += TWO_PI * bodyFreq / SAMPLE_RATE
            chimePhase += TWO_PI * chimeFreq / SAMPLE_RATE

            val bodyEnv = smoothAttack(t, 0.0016) * exp(-t * 46.0)
            val chimeEnv = smoothAttack(t, 0.0022) * exp(-t * 68.0)
            val tapEnv = exp(-t * 460.0)

            val signal = (
                sin(bodyPhase) * 0.64 * bodyEnv +
                    sin(chimePhase) * 0.34 * chimeEnv +
                    sin(TWO_PI * 1180.0 * t) * 0.14 * tapEnv
                ) * smoothTail(i, count)

            samples[i] = floatToPcm16(signal * 0.78)
        }
        return samples
    }

    // 4. Soft damped low thud for invalid drop (~50 ms)
    private fun synthesizeInvalid(): ShortArray {
        val durationSec = 0.050
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var phase = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val freq = 128.0 - 38.0 * (i.toDouble() / count)
            phase += TWO_PI * freq / SAMPLE_RATE

            val env = smoothAttack(t, 0.0025) * exp(-t * 64.0) * smoothTail(i, count)
            val signal = (sin(phase) * 0.82 + sin(phase * 2.0) * 0.14) * env
            samples[i] = floatToPcm16(signal * 0.65)
        }
        return samples
    }

    // 5. Warm crystalline 3-note major arpeggio (C5 - E5 - G5 + gentle C6 shimmer, ~380 ms)
    private fun synthesizeVictory(): ShortArray {
        val durationSec = 0.380
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)

        val notes = listOf(
            Triple(523.25, 0.000, 0.44), // C5
            Triple(659.25, 0.082, 0.44), // E5
            Triple(783.99, 0.164, 0.48), // G5
            Triple(1046.50, 0.172, 0.22), // C6 soft crystalline shimmer
        )

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0

            for ((freq, startSec, amp) in notes) {
                val localT = t - startSec
                if (localT >= 0.0) {
                    val env = smoothAttack(localT, 0.003) * exp(-localT * 11.5)
                    val fundamental = sin(TWO_PI * freq * localT)
                    val softOver = sin(TWO_PI * freq * 2.0 * localT) * 0.18 * exp(-localT * 24.0)
                    mix += (fundamental + softOver) * env * amp
                }
            }

            samples[i] = floatToPcm16(mix * smoothTail(i, count, tailMs = 14.0) * 0.78)
        }
        return samples
    }

    // 6. Warm, gentle descending minor cadence for CPU defeat (~340 ms, soft & never harsh)
    private fun synthesizeDefeat(): ShortArray {
        val durationSec = 0.340
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)

        val notes = listOf(
            Triple(329.63, 0.000, 0.44), // E4
            Triple(293.66, 0.095, 0.44), // D4
            Triple(246.94, 0.195, 0.50), // B3
        )

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0

            for ((freq, startSec, amp) in notes) {
                val localT = t - startSec
                if (localT >= 0.0) {
                    val env = smoothAttack(localT, 0.005) * exp(-localT * 11.0)
                    val body = sin(TWO_PI * freq * localT)
                    val warmSub = sin(TWO_PI * (freq * 0.5) * localT) * 0.22 * exp(-localT * 14.0)
                    mix += (body + warmSub) * env * amp
                }
            }

            samples[i] = floatToPcm16(mix * smoothTail(i, count, tailMs = 18.0) * 0.76)
        }
        return samples
    }

    // 6. Calm neutral 2-note resolution for a draw (D5 -> C5, ~210 ms)
    private fun synthesizeDraw(): ShortArray {
        val durationSec = 0.210
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)

        val notes = listOf(
            Triple(587.33, 0.000, 0.42), // D5
            Triple(523.25, 0.088, 0.44), // C5
        )

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0
            for ((freq, startSec, amp) in notes) {
                val localT = t - startSec
                if (localT >= 0.0) {
                    val env = smoothAttack(localT, 0.004) * exp(-localT * 18.0)
                    mix += sin(TWO_PI * freq * localT) * env * amp
                }
            }
            samples[i] = floatToPcm16(mix * smoothTail(i, count, tailMs = 12.0) * 0.72)
        }
        return samples
    }

    private fun smoothAttack(t: Double, attackSec: Double): Double {
        if (t >= attackSec) return 1.0
        if (t <= 0.0) return 0.0
        val x = t / attackSec
        return x * x * (3.0 - 2.0 * x)
    }

    private fun smoothTail(index: Int, totalCount: Int, tailMs: Double = 3.5): Double {
        val tailSamples = (SAMPLE_RATE * (tailMs / 1000.0)).toInt().coerceAtLeast(1)
        val remaining = totalCount - 1 - index
        if (remaining >= tailSamples) return 1.0
        val x = remaining.toDouble() / tailSamples
        return x * x * (3.0 - 2.0 * x)
    }

    private fun floatToPcm16(value: Double): Short {
        val clamped = value.coerceIn(-0.98, 0.98)
        return (clamped * Short.MAX_VALUE).toInt().toShort()
    }

    private fun writeWavFile(file: File, samples: ShortArray) {
        val dataSize = samples.size * 2
        val headerAndData = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)

        // RIFF header
        headerAndData.put('R'.code.toByte())
        headerAndData.put('I'.code.toByte())
        headerAndData.put('F'.code.toByte())
        headerAndData.put('F'.code.toByte())
        headerAndData.putInt(36 + dataSize)
        headerAndData.put('W'.code.toByte())
        headerAndData.put('A'.code.toByte())
        headerAndData.put('V'.code.toByte())
        headerAndData.put('E'.code.toByte())

        // fmt chunk (PCM 16-bit mono 44100 Hz)
        headerAndData.put('f'.code.toByte())
        headerAndData.put('m'.code.toByte())
        headerAndData.put('t'.code.toByte())
        headerAndData.put(' '.code.toByte())
        headerAndData.putInt(16) // PCM chunk size
        headerAndData.putShort(1) // AudioFormat = PCM
        headerAndData.putShort(1) // Channels = Mono
        headerAndData.putInt(SAMPLE_RATE)
        headerAndData.putInt(SAMPLE_RATE * 2) // ByteRate
        headerAndData.putShort(2) // BlockAlign
        headerAndData.putShort(16) // BitsPerSample

        // data chunk
        headerAndData.put('d'.code.toByte())
        headerAndData.put('a'.code.toByte())
        headerAndData.put('t'.code.toByte())
        headerAndData.put('a'.code.toByte())
        headerAndData.putInt(dataSize)

        for (sample in samples) {
            headerAndData.putShort(sample)
        }

        FileOutputStream(file).use { out ->
            out.write(headerAndData.array())
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val MAX_STREAMS = 6
        private const val TWO_PI = 2.0 * PI
    }
}
