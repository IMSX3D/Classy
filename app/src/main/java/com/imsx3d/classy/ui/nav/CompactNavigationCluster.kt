package com.imsx3d.classy.ui.nav

internal class CompactNavigationCluster private constructor(
    private val width: Int,
    private val actionWidth: Int,
    val gap: Int,
    val capsuleMaxWidth: Int,
) {
    fun capsuleStart(capsuleWidth: Int, actionInset: Int): Int {
        val slack = width - capsuleWidth - gap - actionWidth
        return ((slack + actionInset) / 2).coerceAtMost(slack)
    }

    fun actionStart(capsuleStart: Int, capsuleWidth: Int, visibleCapsuleWidth: Int): Int {
        val trailingInset = (capsuleWidth - visibleCapsuleWidth) / 2
        return capsuleStart + capsuleWidth - trailingInset + gap
    }

    fun withNarrowWidthBudget(
        narrowCapsuleWidth: Int,
        minimumOuterPadding: Int,
        budgetGap: Int = gap,
        baselineCapsuleMaxWidth: Int = capsuleMaxWidth,
        allowSymmetricRemainder: Boolean = false,
    ): CompactNavigationCluster {
        val available = width - actionWidth - budgetGap - 2 * minimumOuterPadding
        if (narrowCapsuleWidth < baselineCapsuleMaxWidth || narrowCapsuleWidth > available) return this
        val budget = if (allowSymmetricRemainder && available - narrowCapsuleWidth == 2) available
            else narrowCapsuleWidth
        if (budget == capsuleMaxWidth) return this
        return CompactNavigationCluster(width, actionWidth, gap, budget)
    }

    companion object {
        fun measure(
            width: Int,
            actionWidth: Int,
            minimumCapsuleWidth: Int,
            preferredGap: Int,
            preferredOuterPadding: Int,
        ): CompactNavigationCluster {
            val available = width - actionWidth
            val spare = (available - minimumCapsuleWidth).coerceAtLeast(0)
            val gap = preferredGap.coerceAtMost(spare)
            val outerPadding = preferredOuterPadding.coerceAtMost((spare - gap) / 2)
            return CompactNavigationCluster(width, actionWidth, gap, available - gap - 2 * outerPadding)
        }
    }
}
