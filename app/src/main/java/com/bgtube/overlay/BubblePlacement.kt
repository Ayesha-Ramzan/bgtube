package com.bgtube.overlay

import kotlin.math.abs
import kotlin.math.roundToInt

/** Side and relative height, so a remembered spot stays on screen after a rotation. */
data class BubblePosition(val onRight: Boolean, val yFraction: Float)

data class PixelPoint(val x: Int, val y: Int)

/** Pure bubble geometry; [size] is the bubble's width and height in pixels. */
object BubblePlacement {
    val DEFAULT = BubblePosition(onRight = true, yFraction = 0.35f)

    fun toPixels(position: BubblePosition, screenWidth: Int, screenHeight: Int, size: Int): PixelPoint {
        val fraction = position.yFraction.takeUnless { it.isNaN() }?.coerceIn(0f, 1f) ?: DEFAULT.yFraction
        return PixelPoint(
            x = if (position.onRight) (screenWidth - size).coerceAtLeast(0) else 0,
            y = (fraction * (screenHeight - size).coerceAtLeast(0)).roundToInt(),
        )
    }

    /** Where a bubble released at [x], [y] comes to rest: the nearer side edge. */
    fun snap(x: Int, y: Int, screenWidth: Int, screenHeight: Int, size: Int): BubblePosition {
        val room = (screenHeight - size).coerceAtLeast(1)
        return BubblePosition(
            onRight = x + size / 2 > screenWidth / 2,
            yFraction = (y.toFloat() / room).coerceIn(0f, 1f),
        )
    }

    /** A finger that moved less than [slop] is a tap, not a drag. */
    fun isDrag(dx: Float, dy: Float, slop: Int): Boolean = abs(dx) > slop || abs(dy) > slop
}
