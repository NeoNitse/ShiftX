package com.sv.shiftxo.presentation.feedback

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class ShiftHapticEngine(context: Context) {

    @Volatile
    var isEnabled: Boolean = true

    private val vibrator: Vibrator? = resolveVibrator(context.applicationContext)

    fun onPickUp() {
        vibrateSafely { vib ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                val amp = if (vib.hasAmplitudeControl()) 65 else VibrationEffect.DEFAULT_AMPLITUDE
                vib.vibrate(VibrationEffect.createOneShot(10L, amp))
            }
        }
    }

    fun onDrop() {
        vibrateSafely { vib ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                val amp = if (vib.hasAmplitudeControl()) 175 else VibrationEffect.DEFAULT_AMPLITUDE
                vib.vibrate(VibrationEffect.createOneShot(20L, amp))
            }
        }
    }

    fun onInvalid() {
        vibrateSafely { vib ->
            val timings = longArrayOf(0L, 14L, 32L, 14L)
            val effect = if (vib.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, intArrayOf(0, 140, 0, 120), -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            vib.vibrate(effect)
        }
    }

    fun onVictory() {
        vibrateSafely { vib ->
            val timings = longArrayOf(0L, 22L, 45L, 32L, 45L, 58L)
            val effect = if (vib.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, intArrayOf(0, 110, 0, 175, 0, 240), -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            vib.vibrate(effect)
        }
    }

    fun onDefeat() {
        vibrateSafely { vib ->
            val timings = longArrayOf(0L, 35L, 55L, 22L)
            val effect = if (vib.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, intArrayOf(0, 150, 0, 75), -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            vib.vibrate(effect)
        }
    }

    fun onDraw() {
        vibrateSafely { vib ->
            val timings = longArrayOf(0L, 18L, 55L, 18L)
            val effect = if (vib.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, intArrayOf(0, 95, 0, 95), -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            vib.vibrate(effect)
        }
    }

    private inline fun vibrateSafely(action: (Vibrator) -> Unit) {
        if (!isEnabled) return
        val vib = vibrator ?: return
        runCatching {
            if (vib.hasVibrator()) {
                action(vib)
            }
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(VibratorManager::class.java)
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }
}
