package com.imsx3d.classy.ui.classy

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset

internal object NavigationPressBudget {
    const val Maximum = 1.2f
    const val BarShare = .5f
    fun barAxes(factor: Float, width: Float, height: Float): Offset {
        val growth = minOf(width, height) * (factor - 1f)
        return Offset(1f + growth / width.coerceAtLeast(1f), 1f + growth / height.coerceAtLeast(1f))
    }
    data class Scale(val x: Float, val y: Float, val bar: Float)
    fun scale(press: Float, jelly: Float, vertical: Boolean, reduced: Boolean,
              maximum: Float = Maximum): Scale {
        if (reduced) return Scale(1f, 1f, 1f)
        val limit = maximum.coerceIn(1f, Maximum)
        val p = press.coerceIn(0f, 1f)
        val size = 1f + (limit - 1f) * p
        val along = (size * (1f + jelly)).coerceIn(1f / limit, limit)
        val cross = (size * (1f - 1.4f * jelly)).coerceIn(1f / limit, limit)
        return Scale(if (vertical) cross else along, if (vertical) along else cross,
            1f + (limit - 1f) * p * BarShare)
    }
}

internal val LocalNavigationPressLimit = staticCompositionLocalOf { NavigationPressBudget.Maximum }

internal data class NavigationPressFrame(val bar: Rect, val thumb: Rect, val scaleX: Float,
    val scaleY: Float, val barScale: Float, val press: Float, val material: String,
    val lensPosition: Float, val selectedSeat: Int, val seatAnchor: Offset)
internal val LocalNavigationPressObserver = staticCompositionLocalOf<((NavigationPressFrame) -> Unit)?> { null }
