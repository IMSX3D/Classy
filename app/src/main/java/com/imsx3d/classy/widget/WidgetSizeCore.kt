package com.imsx3d.classy.widget

object WidgetSizeCore {

    private const val MIRROR_TOLERANCE_DP = 2f

    private fun isValidSize(size: Pair<Float, Float>): Boolean {
        val (width, height) = size
        return width.isFinite() && height.isFinite() && width > 0f && height > 0f
    }

    fun pickSizeDp(
        sizes: List<Pair<Float, Float>>,
        hint: Pair<Float, Float>? = null
    ): Pair<Float, Float>? {
        val valid = sizes.filter(::isValidSize).distinct()
        if (valid.isEmpty()) return null
        if (valid.size == 1) return valid[0]
        val hDp = hint?.takeIf(::isValidSize)
        if (valid.size == 2 && kotlin.math.abs(valid[0].first - valid[1].first) <= MIRROR_TOLERANCE_DP) {
            val (a, b) = valid
            // 跨方向时宿主最小宽高可能来自不同布局，仍按矮项保守布局。
            val sameOrientation = (a.second >= a.first) == (b.second >= b.first)
            if (sameOrientation && hDp != null && hDp in valid) return hDp
            return valid.minWithOrNull(
                compareBy<Pair<Float, Float>> { it.second }.thenByDescending { it.first }
            )
        }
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
