package io.github.cursedgrove.glass

import com.meta.spatial.core.Hand
import com.meta.spatial.core.Query
import com.meta.spatial.core.SpatialInterface
import com.meta.spatial.core.SystemBase
import com.meta.spatial.toolkit.AvatarAttachment
import com.meta.spatial.toolkit.Controller

/** Small controller vibrations for taps, slider ticks and toggles. */
object Haptics {
  var spatial: SpatialInterface? = null
  @Volatile var lastHand: Hand? = null

  private fun buzz(amplitude: Float, durationMs: Long, frequency: Float = 200f) {
    val s = spatial ?: return
    val hands = lastHand?.let { listOf(it) } ?: Hand.values().toList()
    hands.forEach { h -> runCatching { s.applyHapticFeedback(h, amplitude, durationMs * 1_000_000L, frequency) } }
  }

  /** A button press. */
  fun tap() = buzz(0.45f, 22)

  /** A light tick, e.g. while dragging a slider. */
  fun tick() = buzz(0.15f, 8, 320f)

  /** A stronger confirm, e.g. play/pause. */
  fun confirm() = buzz(0.7f, 35, 160f)
}

/** Remembers which controller you last pressed a button on, so only that one vibrates. */
class LastHandSystem : SystemBase() {
  override fun execute() {
    for (e in Query.where { has(Controller.id) }.eval()) {
      val c = e.getComponent<Controller>()
      if (!c.isActive || (c.changedButtons and c.buttonState) == 0) continue
      val type = e.tryGetComponent<AvatarAttachment>()?.type ?: continue
      val left = type.contains("left", ignoreCase = true)
      Haptics.lastHand =
          Hand.values().firstOrNull { h -> h.name.contains(if (left) "LEFT" else "RIGHT", ignoreCase = true) }
              ?: Haptics.lastHand
    }
  }
}
