package com.imsx3d.classy.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp

object CourseDimming {
    private const val DIM_OPACITY = 0.45f
    fun isDimmed(completed: Boolean, holiday: Boolean = false): Boolean = completed || holiday
    fun opacity(completed: Boolean, holiday: Boolean = false): Float =
        if (isDimmed(completed, holiday)) DIM_OPACITY else 1f

    fun color(base: Color, backdrop: Color, completed: Boolean, holiday: Boolean = false): Color =
        if (isDimmed(completed, holiday)) lerp(backdrop, base.compositeOver(backdrop), DIM_OPACITY) else base
}
