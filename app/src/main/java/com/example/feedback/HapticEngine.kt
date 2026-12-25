package com.example.feedback

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Crisp tactile Android VibrationEffect engine compatible across API 24-37+.
 * Never buzzes continuously; enforces redline tension pulse cooldown.
 */
class HapticEngine(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    @Volatile var isEnabled: Boolean = true
    private var lastRedlineTickMs: Long = 0L

    private fun canVibrate(): Boolean = isEnabled && (vibrator?.hasVibrator() == true)

    fun onLatch() {
        if (!canVibrate()) return
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(12L)
        }
    }

    fun onApexRelease() {
        if (!canVibrate()) return
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(18L, 190))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(18L)
        }
    }

    fun onBounce() {
        if (!canVibrate()) return
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(14L, 150))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(14L)
        }
    }

    fun onRedlineTension(ratio: Float) {
        if (!canVibrate() || ratio < 0.82f) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastRedlineTickMs < REDLINE_COOLDOWN_MS) return
        lastRedlineTickMs = now
        val v = vibrator ?: return
        val amp = (90 + ((ratio - 0.82f) / 0.25f).coerceIn(0f, 1f) * 140).toInt().coerceIn(60, 230)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(14L, amp))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(14L)
        }
    }

    fun onSnapOrCrash() {
        if (!canVibrate()) return
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(42L, 255))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(42L)
        }
    }

    fun onPersonalBest() {
        if (!canVibrate()) return
        val v = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 18L, 60L, 26L), -1))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(longArrayOf(0L, 18L, 60L, 26L), -1)
        }
    }

    companion object {
        private const val REDLINE_COOLDOWN_MS = 135L
    }
}
