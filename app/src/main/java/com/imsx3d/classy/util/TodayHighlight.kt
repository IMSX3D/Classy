package com.imsx3d.classy.util

object TodayHighlight {

    const val DARK_PILL_ALPHA = 0.26f

    const val DARK_INNER_ALPHA = 0f

    const val LIGHT_INNER_ALPHA = 0.22f

    fun darkContainerArgb(primary: Int, alpha: Float = DARK_PILL_ALPHA): Int =
        (primary and 0x00FFFFFF) or ((alpha * 255f).toInt().coerceIn(0, 255) shl 24)

    fun darkInnerArgb(primary: Int): Int = darkContainerArgb(primary, DARK_INNER_ALPHA)
}
