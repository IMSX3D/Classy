package com.imsx3d.classy.util

internal object GridDayWindows {
    fun capacity(width: Float, axis: Float, gap: Float, fontScale: Float, dayCount: Int): Int {
        if (fontScale < 1.3f || width > 380f || dayCount <= 1) return dayCount
        val minimumWidth = 92f * (fontScale / 1.5f).coerceIn(0.9f, 1.25f)
        return ((width - axis - gap) / (minimumWidth + gap)).toInt().coerceIn(1, dayCount)
    }

    fun pages(days: List<Int>, capacity: Int): List<List<Int>> =
        if (days.isEmpty()) listOf(emptyList())
        else days.chunked(capacity.coerceAtLeast(1))

    fun pageOf(pages: List<List<Int>>, anchorDay: Int): Int = pages.indexOfFirst { anchorDay in it }.coerceAtLeast(0)
}
