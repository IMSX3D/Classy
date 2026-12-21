package com.imsx3d.classy.ui.classy

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.tanh

internal object ClassyDockPhysics {
    const val HEIGHT = 62f
    const val PAD = 4f
    const val MIN_LENS = 84f
    const val LENS_BLEED = 4f
    const val LIFT = 16f
    const val ICON = 28f

    fun rubberBand(value: Float, limit: Float, coefficient: Float = .55f): Float {
        if (value == 0f || limit <= 0f) return 0f
        val r = abs(value) * coefficient / limit
        return sign(value) * limit * (1f - 1f / (r + 1f))
    }

    fun flingTarget(hover: Int, position: Float, velocity: Float, count: Int): Int =
        (position + velocity * .1f).roundToInt()
            .coerceIn(hover - 1, hover + 1).coerceIn(0, (count - 1).coerceAtLeast(0))

    @Suppress("UNUSED_PARAMETER")
    fun releaseTarget(start: Int, dragged: Boolean, hover: Int, position: Float, velocity: Float, count: Int): Int =
        if (dragged) nearestCenterTarget(start, hover, position, count)
        else start.coerceIn(0, (count - 1).coerceAtLeast(0))

    internal fun nearestCenterTarget(start: Int, hover: Int, position: Float, count: Int): Int {
        val last = (count - 1).coerceAtLeast(0)
        if (count <= 0) return 0
        val clamped = position.coerceIn(0f, last.toFloat())
        val lower = floor(clamped).toInt()
        val fraction = clamped - lower
        if (abs(fraction - .5f) <= .0001f) {
            val upper = (lower + 1).coerceAtMost(last)
            if (hover == lower || hover == upper) return hover
            if (start == lower || start == upper) return start
            return lower
        }
        return clamped.roundToInt().coerceIn(0, last)
    }

    fun withinHorizontalDragBand(bounds: Rect, y: Float, touchSlop: Float): Boolean =
        y >= bounds.top - touchSlop && y < bounds.bottom + touchSlop

    fun horizontalSettleVelocity(position: Float, target: Int, visibleVelocity: Float): Float {
        val distance = target - position
        return if (abs(distance) > .05f && visibleVelocity * distance > 0f)
            visibleVelocity.coerceIn(-3f, 3f) else 0f
    }

    fun capsuleContains(bounds: Rect, point: Offset): Boolean {
        if (!bounds.contains(point)) return false
        val radius = bounds.minDimension / 2f
        val gapX = (abs(point.x - bounds.center.x) - (bounds.width / 2f - radius)).coerceAtLeast(0f)
        val gapY = (abs(point.y - bounds.center.y) - (bounds.height / 2f - radius)).coerceAtLeast(0f)
        return gapX * gapX + gapY * gapY <= radius * radius
    }

    fun canSettle(lift: Float, position: Float, target: Int): Boolean =
        lift >= .975f && abs(position - target) <= .04f

    fun jelly(speed: Float, brake: Float): Float =
        (.2f * tanh(speed / 3f) - .15f * tanh(brake / 25f)).coerceIn(-1f / 7f, .4f / 2.96f)

    fun lensWidth(seat: Float): Float = maxOf(seat + LENS_BLEED * 2, MIN_LENS)

    fun horizontalPosition(raw: Float, count: Int): Float =
        raw.coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())

    fun dragPosition(raw: Float, count: Int): Float {
        val last = (count - 1).coerceAtLeast(0).toFloat()
        return when {
            raw < 0f -> -rubberBand(-raw, .35f)
            raw > last -> last + rubberBand(raw - last, .35f)
            else -> raw
        }.coerceIn(-.35f, last + .35f)
    }

    fun hoverIndex(position: Float, count: Int): Int =
        position.coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat()).roundToInt()

    fun tapIndex(coordinate: Float, pad: Float, seat: Float, count: Int): Int =
        if (seat <= 0f || count <= 0) 0
        else floor((coordinate - pad) / seat).toInt().coerceIn(0, count - 1)

    fun lensStart(position: Float, seat: Float, pad: Float, lens: Float): Float =
        pad + (position + .5f) * seat - lens / 2f
}
