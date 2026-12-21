package com.imsx3d.classy.ui.screen.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IrregularOptionsCollapseTest {


    @Test
    fun new_normal_block_collapsed_by_default() {
        val b = draft(isIrregularNode = false, isIrregularTime = false)
        assertFalse("新建普通课程卡: 折叠栏必须默认收起", b.irregularOptionsExpanded)
    }

    @Test
    fun editing_irregular_node_block_expands_by_default() {
        val b = draft(isIrregularNode = true, isIrregularTime = false)
        assertTrue("编辑已启用非常规节次的卡: 折叠栏必须自动展开", b.irregularOptionsExpanded)
    }

    @Test
    fun editing_irregular_time_block_expands_by_default() {
        val b = draft(isIrregularNode = false, isIrregularTime = true)
        assertTrue("编辑已启用非常规时间的卡: 折叠栏必须自动展开", b.irregularOptionsExpanded)
    }

    @Test
    fun editing_both_irregular_block_expands_by_default() {
        val b = draft(isIrregularNode = true, isIrregularTime = true)
        assertTrue("两项都启用时折叠栏必须自动展开", b.irregularOptionsExpanded)
    }

    private fun draft(isIrregularNode: Boolean, isIrregularTime: Boolean) = MeetingBlockDraft(
        id = 1,
        days = androidx.compose.runtime.mutableStateListOf(1),
        startNode = 1,
        step = 2,
        startTime = "08:00",
        endTime = "09:40",
        isIrregularNode = isIrregularNode,
        isIrregularTime = isIrregularTime
    )


    @Test
    fun summary_blank_when_no_option_active() {
        assertEquals(
            "",
            irregularOptionsSummary(
                isIrregularNode = false, isIrregularTime = false,
                startTime = "08:00", endTime = "09:40",
                nodeSwitchLabel = "非常规节次", edgeNodeLabel = "第 0 节",
                timeSwitchLabel = "非常规时间"
            )
        )
    }

    @Test
    fun summary_lists_node_when_only_node_active() {
        assertEquals(
            "非常规节次 · 第 0 节",
            irregularOptionsSummary(
                isIrregularNode = true, isIrregularTime = false,
                startTime = "", endTime = "",
                nodeSwitchLabel = "非常规节次", edgeNodeLabel = "第 0 节",
                timeSwitchLabel = "非常规时间"
            )
        )
    }

    @Test
    fun summary_lists_time_when_only_time_active() {
        assertEquals(
            "非常规时间 · 19:00–20:40",
            irregularOptionsSummary(
                isIrregularNode = false, isIrregularTime = true,
                startTime = "19:00", endTime = "20:40",
                nodeSwitchLabel = "非常规节次", edgeNodeLabel = "第 0 节",
                timeSwitchLabel = "非常规时间"
            )
        )
    }

    @Test
    fun summary_lists_both_joined_with_slash() {
        assertEquals(
            "非常规节次 · 第 -1 节 / 非常规时间 · 19:00–20:40",
            irregularOptionsSummary(
                isIrregularNode = true, isIrregularTime = true,
                startTime = "19:00", endTime = "20:40",
                nodeSwitchLabel = "非常规节次", edgeNodeLabel = "第 -1 节",
                timeSwitchLabel = "非常规时间"
            )
        )
    }

    @Test
    fun summary_time_without_valid_range_shows_label_only() {
        assertEquals(
            "非常规时间",
            irregularOptionsSummary(
                isIrregularNode = false, isIrregularTime = true,
                startTime = "23:00", endTime = "",
                nodeSwitchLabel = "非常规节次", edgeNodeLabel = "第 0 节",
                timeSwitchLabel = "非常规时间"
            )
        )
    }
}
