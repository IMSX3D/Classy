package com.imsx3d.classy.widget

object WidgetSizeCore {

    private const val MIRROR_TOLERANCE_DP = 2f

    fun pickSizeDp(
        sizes: List<Pair<Float, Float>>,
        hint: Pair<Float, Float>? = null
    ): Pair<Float, Float>? {
        val valid = sizes.filter { (w, h) -> w > 0f && h > 0f }
        if (valid.isEmpty()) return null
        if (valid.size == 1) return valid[0]
        val sortedByWidth = valid.sortedByDescending { it.first }
        val widest = sortedByWidth.first()
        val second = sortedByWidth[1]
        val mirrorPair = valid.size == 2 &&
            kotlin.math.abs(widest.first - second.first) <= MIRROR_TOLERANCE_DP
        if (mirrorPair) {
            return if (widest.second <= second.second) widest else second
        }
        val hDp = hint?.takeIf { it.first > 0f && it.second > 0f }
        return valid.minWithOrNull(
            if (hDp != null) {
                compareBy<Pair<Float, Float>> {
                    kotlin.math.abs(it.first - hDp.first) + kotlin.math.abs(it.second - hDp.second)
                }.thenBy { it.first * it.second }
            } else {
                compareBy<Pair<Float, Float>> { if (it.second >= it.first) 0 else 1 }
                    .thenByDescending { it.first }
                    .thenBy { it.second }
            }
        )
    }

    fun fallbackSizeDp(minW: Int, minH: Int, maxW: Int, maxH: Int): Pair<Int, Int> {
        val w = minW.takeIf { it > 0 } ?: maxW.takeIf { it > 0 } ?: 250
        val h = minH.takeIf { it > 0 } ?: maxH.takeIf { it > 0 } ?: 100
        return w to h
    }
}
