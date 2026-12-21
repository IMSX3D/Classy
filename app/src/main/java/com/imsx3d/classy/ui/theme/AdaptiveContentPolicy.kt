package com.imsx3d.classy.ui.theme

object AdaptiveContentPolicy {
    fun showTimeFieldsSideBySide(widthDp: Float, fontScale: Float, minimumFieldWidthDp: Float = 136f): Boolean =
        widthDp >= 2f * minimumFieldWidthDp * fontScale.coerceAtLeast(1f) + 12f

    fun showCourseDetailPane(widthDp: Float, heightDp: Float, fontScale: Float): Boolean {
        val scale = fontScale.coerceAtLeast(1f)
        return widthDp >= maxOf(840f, 720f * scale) && heightDp >= 480f
    }
}
