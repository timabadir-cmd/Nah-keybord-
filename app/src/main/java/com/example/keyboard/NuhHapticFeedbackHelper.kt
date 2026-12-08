package com.example.keyboard

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

object NuhHapticFeedbackHelper {

  fun triggerKeyPress(
    view: View,
    enabled: Boolean,
    strength: HapticStrength,
    isRepeat: Boolean = false,
  ) {
    if (!enabled) return

    val vibrator = resolveVibrator(view.context)
    if (vibrator != null && vibrator.hasVibrator()) {
      val duration = if (isRepeat) {
        (strength.durationMs * 0.65f).toLong().coerceAtLeast(5L)
      } else {
        strength.durationMs
      }
      val amplitude = if (isRepeat) {
        (strength.amplitude * 0.7f).toInt().coerceAtLeast(28)
      } else {
        strength.amplitude
      }

      val vibrated = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          val resolvedAmplitude = if (vibrator.hasAmplitudeControl()) {
            amplitude.coerceIn(1, 255)
          } else {
            VibrationEffect.DEFAULT_AMPLITUDE
          }
          vibrator.vibrate(VibrationEffect.createOneShot(duration, resolvedAmplitude))
        } else {
          @Suppress("DEPRECATION")
          vibrator.vibrate(duration)
        }
      }.isSuccess

      if (vibrated) return
    }

    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
  }

  private fun resolveVibrator(context: Context): Vibrator? {
    return runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }
    }.getOrNull()
  }
}
