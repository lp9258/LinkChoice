// Placement adapted from GlassMenuSession in rit3zh/expo-glass-custom-menu (0021efd8).
// See assets/licenses/expo-glass-custom-menu.txt.
package io.github.lp9258.linkchoice.glass

import android.graphics.Point
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

/** Screen coordinates. The source is captured once so dismiss never uses the outside tap. */
internal class LinkPlacement(area: Rect, line: Rect?, tap: Point?, width: Int, height: Int, density: Float) {
    val source: RectF
    val opensFromRight: Boolean
    val opensAbove: Boolean
    val left: Int
    val top: Int

    init {
        val x = tap?.x ?: line?.centerX() ?: area.centerX()
        val cx = if (line == null) x else x.coerceIn(line.left, line.right)
        val cy = line?.centerY() ?: tap?.y ?: area.centerY()
        val w = min(50f * density, width.toFloat())
        val h = min(30f * density, height.toFloat())
        val sx = (cx - w / 2f).coerceIn(area.left.toFloat(), max(area.left.toFloat(), area.right - w))
        val sy = (cy - h / 2f).coerceIn(area.top.toFloat(), max(area.top.toFloat(), area.bottom - h))
        source = RectF(sx, sy, sx + w, sy + h)

        opensFromRight = source.centerX() > area.exactCenterX()
        val roomBelow = area.bottom - source.top
        val roomAbove = source.bottom - area.top
        opensAbove = roomBelow < height && roomAbove > roomBelow
        left = (if (opensFromRight) source.right - width else source.left).toInt()
            .coerceIn(area.left, max(area.left, area.right - width))
        top = (if (opensAbove) source.bottom - height else source.top).toInt()
            .coerceIn(area.top, max(area.top, area.bottom - height))
    }
}
