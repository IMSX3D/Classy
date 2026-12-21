package com.imsx3d.classy.util

object DialogButtonsLayoutPolicy {

    const val BUTTON_H_PADDING_DP = 32f

    const val ROW_GAP_DP = 8f

    fun buttonTextWidth(label: String, fontDpPerChar: Float, buttonHPaddingDp: Float = BUTTON_H_PADDING_DP): Float =
        label.length * fontDpPerChar + buttonHPaddingDp

    fun fitsInRow(
        labels: List<String>,
        availableWidthDp: Float,
        fontDpPerChar: Float,
        buttonHPaddingDp: Float = BUTTON_H_PADDING_DP,
        rowGapDp: Float = ROW_GAP_DP
    ): Boolean {
        if (labels.isEmpty()) return true
        val totalNeeded = labels.sumOf { buttonTextWidth(it, fontDpPerChar, buttonHPaddingDp).toDouble() } +
            (labels.size - 1) * rowGapDp
        return totalNeeded <= availableWidthDp
    }

    fun requiredButtonWidths(
        labels: List<String>,
        fontDpPerChar: Float,
        buttonHPaddingDp: Float = BUTTON_H_PADDING_DP
    ): List<Float> = labels.map { buttonTextWidth(it, fontDpPerChar, buttonHPaddingDp) }

    fun normalizedWeights(
        labels: List<String>,
        fontDpPerChar: Float,
        buttonHPaddingDp: Float = BUTTON_H_PADDING_DP
    ): List<Float> {
        val widths = requiredButtonWidths(labels, fontDpPerChar, buttonHPaddingDp)
        val total = widths.sum()
        if (total <= 0f || widths.isEmpty()) return widths.map { 1f / maxOf(widths.size, 1) }
        return widths.map { it / total }
    }
}

object DialogActionsLayoutPolicyBridge {
    const val LABEL_LARGE_FONT_DP_PER_CJK_CHAR = 14f

    fun fit(labels: List<String>, availableWidthDp: Float): Boolean =
        DialogButtonsLayoutPolicy.fitsInRow(
            labels = labels,
            availableWidthDp = availableWidthDp,
            fontDpPerChar = LABEL_LARGE_FONT_DP_PER_CJK_CHAR
        )
}
