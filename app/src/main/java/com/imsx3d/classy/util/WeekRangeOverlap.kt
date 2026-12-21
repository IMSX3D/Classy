package com.imsx3d.classy.util

fun weekRangesOverlap(
    aStart: Int, aEnd: Int, aType: Int,
    bStart: Int, bEnd: Int, bType: Int
): Boolean {
    val lo = maxOf(aStart, bStart)
    val hi = minOf(aEnd, bEnd)
    if (lo > hi) return false
    fun hits(week: Int, type: Int): Boolean = when (type) {
        1 -> week % 2 == 1
        2 -> week % 2 == 0
        else -> true
    }
    for (week in lo..hi) {
        if (hits(week, aType) && hits(week, bType)) return true
    }
    return false
}
