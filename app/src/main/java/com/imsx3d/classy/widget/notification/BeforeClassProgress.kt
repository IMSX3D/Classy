package com.imsx3d.classy.widget.notification

internal fun beforeClassProgressSegments(notifyEpoch: Long, classEpoch: Long): List<Int> {
    val total = (classEpoch - notifyEpoch).coerceAtLeast(1L)
    val finalInterval = minOf(60_000L, total / 2).coerceAtLeast(1L)
    val first = ((total - finalInterval) * 100L / total).toInt().coerceIn(1, 99)
    return listOf(first, 100 - first)
}
