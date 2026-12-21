package com.imsx3d.classy.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialogButtonsLayoutPolicyTest {

    private companion object {
        const val FONT_DP_PER_CJK_CHAR = 14f
        const val FONT_DP_PER_CHAR = 14f
        const val BUTTON_H_PADDING_DP = 32f
        const val ROW_GAP_DP = 8f
    }

    private fun btnTextWidth(label: String): Float =
        label.length * FONT_DP_PER_CJK_CHAR + BUTTON_H_PADDING_DP

    @Test
    fun threeLongLabels_280dpRow_fallsBackToVertical() {
        val fits = DialogButtonsLayoutPolicy.fitsInRow(
            labels = listOf("继续导入", "退出并保留草稿", "退出并删除草稿"),
            availableWidthDp = 280f,
            fontDpPerChar = FONT_DP_PER_CJK_CHAR,
            buttonHPaddingDp = BUTTON_H_PADDING_DP,
            rowGapDp = ROW_GAP_DP
        )
        assertFalse("88dp×3 + 2×8dp gap = 280dp 恰好挤爆, 7 字键必须竖排", fits)
    }

    @Test
    fun twoShortLabels_280dpRow_staysHorizontal() {
        val fits = DialogActionsLayoutPolicyBridge.fit(
            labels = listOf("取消", "删除"),
            availableWidthDp = 280f
        )
        assertTrue("两键短标签必须保住一行布局", fits)
    }

    @Test
    fun threeConciseLabels_afterCopyDiet_fitRow() {
        val fits = DialogActionsLayoutPolicyBridge.fit(
            labels = listOf("继续导入", "保留草稿", "删除草稿"),
            availableWidthDp = 280f
        )
        assertTrue("精炼后 3×(4×14+32)+16 = 232dp ≤ 280dp → 一行", fits)
    }

    @Test
    fun verticalFallback_alwaysShowsFullText_noTruncation() {
        val veryLong = listOf("继续导入当前教务系统", "退出并保留当前草稿", "退出并删除所有草稿数据")
        val fitsInRow = DialogActionsLayoutPolicyBridge.fit(veryLong, availableWidthDp = 280f)
        assertFalse("超长标签必须触发竖排", fitsInRow)
        val widest = veryLong.maxOf { DialogButtonsLayoutPolicy.buttonTextWidth(it, FONT_DP_PER_CJK_CHAR, BUTTON_H_PADDING_DP) }
        assertTrue("竖排全宽按钮 280dp ≥ 最长标签 142dp → 无截断", 280f >= widest)
    }

    @Test
    fun singleButton_alwaysFits() {
        val fits = DialogActionsLayoutPolicyBridge.fit(listOf("确定"), availableWidthDp = 100f)
        assertTrue(fits)
    }

    @Test
    fun buttonTextWidth_linearInCjkChars() {
        val w4 = DialogButtonsLayoutPolicy.buttonTextWidth("保留草稿", FONT_DP_PER_CJK_CHAR, BUTTON_H_PADDING_DP)
        val w7 = DialogButtonsLayoutPolicy.buttonTextWidth("退出并保留草稿", FONT_DP_PER_CJK_CHAR, BUTTON_H_PADDING_DP)
        assertEquals(4 * FONT_DP_PER_CJK_CHAR + BUTTON_H_PADDING_DP, w4, 0.01f)
        assertEquals(7 * FONT_DP_PER_CJK_CHAR + BUTTON_H_PADDING_DP, w7, 0.01f)
    }

    @Test
    fun horizontalWeights_areProportionalToRequiredButtonWidths() {
        val widths = DialogButtonsLayoutPolicy.requiredButtonWidths(
            labels = listOf("知道了", "导出排查全量包"),
            fontDpPerChar = FONT_DP_PER_CJK_CHAR,
            buttonHPaddingDp = BUTTON_H_PADDING_DP
        )
        assertTrue("长按钮必须比短按钮获得更大 weight", widths[1] > widths[0])
        assertEquals(3 * FONT_DP_PER_CJK_CHAR + BUTTON_H_PADDING_DP, widths[0], 0.01f)
        assertEquals(7 * FONT_DP_PER_CHAR + BUTTON_H_PADDING_DP, widths[1], 0.01f)
    }

    @Test
    fun horizontalWeights_sumToOne_andPreserveRatio() {
        val weights = DialogButtonsLayoutPolicy.normalizedWeights(
            listOf("知道了", "导出排查全量包"), FONT_DP_PER_CHAR, BUTTON_H_PADDING_DP
        )
        assertEquals(1f, weights.sum(), 0.001f)
        assertEquals((3 * FONT_DP_PER_CHAR + BUTTON_H_PADDING_DP) /
            (7 * FONT_DP_PER_CHAR + BUTTON_H_PADDING_DP), weights[0] / weights[1], 0.001f)
    }
}
