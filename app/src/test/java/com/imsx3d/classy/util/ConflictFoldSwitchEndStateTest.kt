package com.imsx3d.classy.util

import com.imsx3d.classy.ui.component.CourseDrawItem
import com.imsx3d.classy.ui.component.overlayMarkOrder

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.ConflictCluster
import com.imsx3d.classy.util.ConflictLayoutEngine
import com.imsx3d.classy.util.ConflictVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictFoldSwitchEndStateTest {

    private fun course(
        id: Long,
        day: Int,
        startNode: Int,
        step: Int,
        courseName: String = "课程"
    ) = CourseEntity(
        id = id,
        groupId = "grp-$id",
        tableId = 1L,
        courseName = courseName,
        day = day,
        startNode = startNode,
        step = step,
        startWeek = 1,
        endWeek = 16,
        color = ""
    )

    private val stripHead = course(1, 1, 1, 3)
    private val stripTail = course(2, 1, 4, 3)
    private val overlapper = course(3, 1, 1, 4)

    private fun foldLaid(topOverrideId: Long?) = ConflictLayoutEngine.layoutCluster(
        ConflictCluster(1, listOf(stripHead, stripTail, overlapper)),
        "fold",
        topOverrideId,
        12
    )


    @Test
    fun foldEndState_sunk_chain_members_hidden_so_dash_outline_covers_them() {
        val byId = foldLaid(3L).associateBy { it.course.id }
        assertTrue("4-6 must be hidden in FOLD end-state (dash outline instead of naked card)",
            byId.getValue(2L).hidden)
        assertTrue("1-3 must be hidden in FOLD end-state (dash outline)",
            byId.getValue(1L).hidden)
        assertEquals(ConflictVariant.FOLD, byId.getValue(1L).variant)
        assertEquals(ConflictVariant.FOLD, byId.getValue(2L).variant)
        val order = overlayMarkOrder(foldLaid(3L))
        val marks = order.filterIsInstance<CourseDrawItem.Mark>()
        assertEquals(setOf(1L, 2L), marks.map { it.hiddenCourseId }.toSet())
    }


    @Test
    fun foldSwitchHitArea_available_whenever_next_layer_exists_regardless_of_strip_active() {
        val endState = foldLaid(3L)
        val stripState = foldLaid(1L)
        assertEquals(2, ConflictLayoutEngine.chainGroups(listOf(stripHead, stripTail, overlapper)).size)
        assertTrue(endState.any { it.zRank == 0 })
        assertTrue(stripState.any { it.zRank == 0 && it.chainFront })
    }


    @Test
    fun stackStyle_sunk_chain_members_stay_real_cards_not_hidden() {
        val byId = ConflictLayoutEngine.layoutCluster(
            ConflictCluster(1, listOf(stripHead, stripTail, overlapper)),
            "stack",
            3L,
            12
        ).associateBy { it.course.id }
        assertFalse(byId.getValue(1L).hidden)
        assertFalse(byId.getValue(2L).hidden)
        assertEquals(ConflictVariant.NONE, byId.getValue(1L).variant)
    }

    @Test
    fun foldStripState_unchanged_when_strip_on_top() {
        val byId = foldLaid(1L).associateBy { it.course.id }
        assertFalse(byId.getValue(1L).hidden)
        assertFalse(byId.getValue(2L).hidden)
    }


    @Test
    fun fold_partialOverlap_pair_both_directions_hidden_with_real_switch_target() {
        val a = course(20, 3, 1, 3, "物理")
        val b = course(21, 3, 2, 4, "数据结构")
        val default = ConflictLayoutEngine.layoutCluster(
            ConflictCluster(3, listOf(a, b)), "fold", null, 12
        ).associateBy { it.course.id }
        assertFalse(default.getValue(21L).hidden)
        assertTrue("partial-overlap 1-3 must be hidden in FOLD (user: 全部是折角)",
            default.getValue(20L).hidden)
        assertEquals(ConflictVariant.FOLD, default.getValue(20L).variant)
        val switched = ConflictLayoutEngine.layoutCluster(
            ConflictCluster(3, listOf(a, b)), "fold", 20L, 12
        ).associateBy { it.course.id }
        assertFalse(switched.getValue(20L).hidden)
        assertTrue("partial-overlap 2-4 must be hidden after switch (bug: 又变成重叠)",
            switched.getValue(21L).hidden)
        assertEquals(ConflictVariant.FOLD, switched.getValue(21L).variant)
        val marksDefault = overlayMarkOrder(
            ConflictLayoutEngine.layoutCluster(ConflictCluster(3, listOf(a, b)), "fold", null, 12)
        ).filterIsInstance<CourseDrawItem.Mark>()
        assertEquals(listOf(20L), marksDefault.map { it.hiddenCourseId })
        val marksSwitched = overlayMarkOrder(
            ConflictLayoutEngine.layoutCluster(ConflictCluster(3, listOf(a, b)), "fold", 20L, 12)
        ).filterIsInstance<CourseDrawItem.Mark>()
        assertEquals(listOf(21L), marksSwitched.map { it.hiddenCourseId })
    }

    @Test
    fun fold_partialOverlap_chain_of_three_every_non_front_layer_hidden() {
        val c1 = course(30, 4, 1, 3)
        val c2 = course(31, 4, 2, 4)
        val c3 = course(32, 4, 3, 5)
        val cluster = ConflictCluster(4, listOf(c1, c2, c3))
        assertEquals(3, ConflictLayoutEngine.chainGroups(listOf(c1, c2, c3)).size)
        val byId = ConflictLayoutEngine.layoutCluster(cluster, "fold", null, 12)
            .associateBy { it.course.id }
        assertFalse(byId.getValue(32L).hidden)
        assertTrue(byId.getValue(30L).hidden)
        assertTrue(byId.getValue(31L).hidden)
        assertEquals(ConflictVariant.FOLD, byId.getValue(30L).variant)
        assertEquals(ConflictVariant.FOLD, byId.getValue(31L).variant)
        val mid = ConflictLayoutEngine.layoutCluster(cluster, "fold", 31L, 12)
            .associateBy { it.course.id }
        assertFalse(mid.getValue(31L).hidden)
        assertTrue(mid.getValue(30L).hidden)
        assertTrue(mid.getValue(32L).hidden)
    }


    @Test
    fun foldClassic_pair_overlapped_hidden_semantics_unchanged() {
        val a = course(10, 2, 1, 3)
        val b = course(11, 2, 1, 3)
        val byId = ConflictLayoutEngine.layoutCluster(
            ConflictCluster(2, listOf(a, b)), "fold", null, 12
        ).associateBy { it.course.id }
        assertFalse(byId.getValue(10L).hidden)
        assertTrue(byId.getValue(11L).hidden)
        assertEquals(ConflictVariant.FOLD, byId.getValue(11L).variant)
    }
}
