// Adapted from rit3zh/expo-glass-custom-menu (0021efd8). See assets/licenses/expo-glass-custom-menu.txt.
package io.github.lp9258.linkchoice.glass.motion

import io.github.lp9258.linkchoice.glass.records.GlassAbsorbRecord
import io.github.lp9258.linkchoice.glass.records.GlassShrinkRecord
import kotlin.math.max

internal class GlassMorphTuning(shrink: GlassShrinkRecord?, absorb: GlassAbsorbRecord?) {
  private val shrinkDuration = max(shrink?.duration ?: DefaultShrinkDuration, MinimumDuration)
  private val shrinkDamping = shrink?.damping?.coerceIn(MinimumDamping, 1f)

  val shrinkScale = (shrink?.scale ?: DefaultShrinkScale).coerceIn(.05f, 1f)
  val collapse = GlassSpringSpec(shrinkDamping ?: 1f, shrinkDuration)
  val eject = GlassSpringSpec(shrinkDamping ?: DefaultEjectDamping, shrinkDuration * EjectRatio)
  val absorb = GlassSpringSpec(
    absorb?.damping?.coerceIn(MinimumDamping, 1f) ?: DefaultAbsorbDamping,
    max(absorb?.duration ?: DefaultAbsorbDuration, MinimumDuration),
  )
  val neckHold = max(shrinkDuration / DefaultShrinkDuration, 1f)

  private companion object {
    const val DefaultShrinkDuration = .21f
    const val DefaultShrinkScale = .25f
    const val DefaultEjectDamping = .75f
    const val DefaultAbsorbDuration = .35f
    const val DefaultAbsorbDamping = .8f
    const val EjectRatio = .32f / .21f
    const val MinimumDuration = .02f
    const val MinimumDamping = .1f
  }
}
