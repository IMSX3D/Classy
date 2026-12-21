package com.imsx3d.classy.util

data class AppFontSize(val custom: Boolean = false, val scale: Float = 1f) {
    fun normalized(): AppFontSize {
        val finite = if (scale.isFinite()) scale else 1f
        return copy(scale = (kotlin.math.round(finite.coerceIn(.8f,1.4f) * 20f) / 20f))
    }
}
