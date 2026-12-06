package io.github.cursedgrove.glass

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Small vibrations for taps, slider ticks and toggles. */
object Haptics {
  private var vibrator: Vibrator? = null

  fun init(context: Context) {
    vibrator = runCatching {
          (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        }
        .getOrNull()
  }

  private fun play(predefined: Int, fallbackMs: Long, amp: Int) {
    val v = vibrator ?: return
    runCatching { v.vibrate(VibrationEffect.createPredefined(predefined)) }
        .onFailure { runCatching { v.vibrate(VibrationEffect.createOneShot(fallbackMs, amp)) } }
  }

  /** A button press. */
  fun tap() = play(VibrationEffect.EFFECT_CLICK, 20, 140)

  /** A light tick, e.g. while dragging a slider. */
  fun tick() = play(VibrationEffect.EFFECT_TICK, 8, 60)

  /** A stronger confirm. */
  fun confirm() = play(VibrationEffect.EFFECT_HEAVY_CLICK, 35, 220)
}
