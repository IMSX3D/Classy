package com.imsx3d.classy.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class TimeTableUtilsEdgeNodeTest {

    private fun rows(json: String) = TimeTableUtils.parseTimeSlotRows(json)

    private val baseStandard = TimeTableUtils.DEFAULT_TIME_JSON


    @Test
    fun insertEdgeNode_before_first_call_inserts_node_zero() {
        val json = TimeTableUtils.insertEdgeNode(baseStandard, TimeTableUtils.EdgeClass.Before, "07:30", "08:00")
        val rs = rows(json)
        assertEquals("标准 1..12 + 前置 0 = 13 行", 13, rs.size)
        val zero = rs.firstOrNull { it.node == 0 }
        assertNotNull("节点 0 必须存在", zero)
        assertEquals("07:30", zero!!.start)
        assertEquals("08:00", zero.end)
    }

    @Test
    fun insertEdgeNode_before_when_zero_exists_inserts_minus_one() {
        val once = TimeTableUtils.insertEdgeNode(baseStandard, TimeTableUtils.EdgeClass.Before, "07:30", "08:00")
        val twice = TimeTableUtils.insertEdgeNode(once, TimeTableUtils.EdgeClass.Before, "07:00", "07:30")
        val rs = rows(twice)
        assertEquals("13 + 1 = 14 行", 14, rs.size)
        val minus1 = rs.firstOrNull { it.node == -1 }
        val zero = rs.firstOrNull { it.node == 0 }
        assertNotNull("节点 -1 必须存在", minus1)
        assertEquals("07:00", minus1!!.start)
        assertNotNull("节点 0 仍存在", zero)
    }

    @Test
    fun insertEdgeNode_before_keeps_standard_one_through_n_unchanged() {
        val json = TimeTableUtils.insertEdgeNode(baseStandard, TimeTableUtils.EdgeClass.Before, "07:30", "08:00")
        val rs = rows(json)
        for (n in 1..12) {
            val r = rs.firstOrNull { it.node == n }
            assertNotNull("标准节次 $n 必须保留", r)
        }
    }


    @Test
    fun insertEdgeNode_after_first_call_inserts_node_max_plus_one() {
        val json = TimeTableUtils.insertEdgeNode(baseStandard, TimeTableUtils.EdgeClass.After, "22:30", "23:15")
        val rs = rows(json)
        assertEquals("12 + 1 = 13 行", 13, rs.size)
        val n13 = rs.firstOrNull { it.node == 13 }
        assertNotNull("节点 13 必须存在", n13)
        assertEquals("22:30", n13!!.start)
        assertEquals("23:15", n13.end)
    }

    @Test
    fun insertEdgeNode_after_when_thirteen_exists_inserts_fourteen() {
        val once = TimeTableUtils.insertEdgeNode(baseStandard, TimeTableUtils.EdgeClass.After, "22:30", "23:15")
        val twice = TimeTableUtils.insertEdgeNode(once, TimeTableUtils.EdgeClass.After, "23:15", "24:00")
        val rs = rows(twice)
        assertEquals(14, rs.size)
        val n14 = rs.firstOrNull { it.node == 14 }
        assertNotNull(n14)
        assertEquals("23:15", n14!!.start)
    }

    @Test
    fun insertEdgeNode_after_when_both_standard_and_edge_present_uses_edge_max_plus_one() {
        val fourteenStandard = TimeTableUtils.buildTimeJsonFromRows(
            (1..14).map { TimeTableUtils.TimeSlotRow(it, "08:00", "08:45") }
        )
        val once = TimeTableUtils.insertEdgeNode(fourteenStandard, TimeTableUtils.EdgeClass.After, "23:00", "23:45")
        val rs = rows(once)
        assertEquals(15, rs.size)
        assertNotNull(rs.firstOrNull { it.node == 15 })
    }


    @Test
    fun removeEdgeNodeIfUnused_returns_unchanged_when_node_still_referenced() {
        val json = TimeTableUtils.insertEdgeNode(baseStandard, TimeTableUtils.EdgeClass.Before, "07:30", "08:00")
        val usedNodes = setOf(0)
        val result = TimeTableUtils.removeEdgeNodeIfUnused(json, 0, usedNodes)
        assertEquals(json, result)
    }

    @Test
    fun removeEdgeNodeIfUnused_removes_when_no_course_references() {
        val json = TimeTableUtils.insertEdgeNode(baseStandard, TimeTableUtils.EdgeClass.Before, "07:30", "08:00")
        val usedNodes = emptySet<Int>()
        val result = TimeTableUtils.removeEdgeNodeIfUnused(json, 0, usedNodes)
        val rs = rows(result)
        assertEquals("回到 12 行", 12, rs.size)
        assertNull("节点 0 必须被移除", rs.firstOrNull { it.node == 0 })
    }

    @Test
    fun removeEdgeNodeIfUnused_does_not_remove_standard_node() {
        val result = TimeTableUtils.removeEdgeNodeIfUnused(baseStandard, 5, emptySet())
        assertEquals(baseStandard, result)
    }


    @Test
    fun edgeNodesOf_Before_returns_descending_list() {
        var json = baseStandard
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.Before, "07:30", "08:00")
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.Before, "07:00", "07:30")
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.Before, "06:30", "07:00")
        val edges = TimeTableUtils.edgeNodesOf(json, TimeTableUtils.EdgeClass.Before)
        assertEquals(listOf(0, -1, -2), edges)
    }

    @Test
    fun edgeNodesOf_After_returns_ascending_list() {
        var json = baseStandard
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.After, "22:30", "23:15")
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.After, "23:15", "24:00")
        val edges = TimeTableUtils.edgeNodesOf(json, TimeTableUtils.EdgeClass.After)
        assertEquals(listOf(13, 14), edges)
    }

    @Test
    fun edgeNodesOf_empty_when_no_edge() {
        assertEquals(emptyList<Int>(), TimeTableUtils.edgeNodesOf(baseStandard, TimeTableUtils.EdgeClass.Before))
        assertEquals(emptyList<Int>(), TimeTableUtils.edgeNodesOf(baseStandard, TimeTableUtils.EdgeClass.After))
    }


    @Test
    fun reclaimUnusedEdgeNodes_removes_all_unused_before_edges() {
        var json = baseStandard
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.Before, "07:30", "08:00")
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.Before, "07:00", "07:30")
        val reclaimed = TimeTableUtils.reclaimUnusedEdgeNodes(json, emptySet())
        assertEquals(12, rows(reclaimed).size)
        assertNull(rows(reclaimed).firstOrNull { it.node == 0 })
        assertNull(rows(reclaimed).firstOrNull { it.node == -1 })
    }

    @Test
    fun reclaimUnusedEdgeNodes_removes_all_unused_after_edges() {
        var json = baseStandard
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.After, "22:30", "23:15")
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.After, "23:15", "24:00")
        val reclaimed = TimeTableUtils.reclaimUnusedEdgeNodes(json, emptySet())
        assertEquals(12, rows(reclaimed).size)
        assertNull(rows(reclaimed).firstOrNull { it.node == 13 })
        assertNull(rows(reclaimed).firstOrNull { it.node == 14 })
    }

    @Test
    fun reclaimUnusedEdgeNodes_keeps_referenced_edges() {
        var json = baseStandard
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.Before, "07:30", "08:00")
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.Before, "07:00", "07:30")
        val reclaimed = TimeTableUtils.reclaimUnusedEdgeNodes(json, setOf(0))
        val rs = rows(reclaimed)
        assertEquals(13, rs.size)
        assertNotNull(rs.firstOrNull { it.node == 0 })
        assertNull(rs.firstOrNull { it.node == -1 })
    }

    @Test
    fun reclaimUnusedEdgeNodes_handles_mixed_before_and_after() {
        var json = baseStandard
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.Before, "07:30", "08:00")
        json = TimeTableUtils.insertEdgeNode(json, TimeTableUtils.EdgeClass.After, "22:30", "23:15")
        val reclaimed = TimeTableUtils.reclaimUnusedEdgeNodes(json, setOf(13))
        val rs = rows(reclaimed)
        assertEquals(13, rs.size)
        assertNull(rs.firstOrNull { it.node == 0 })
        assertNotNull(rs.firstOrNull { it.node == 13 })
    }

    @Test
    fun reclaimUnusedEdgeNodes_noop_when_no_edges_present() {
        assertEquals(baseStandard, TimeTableUtils.reclaimUnusedEdgeNodes(baseStandard, emptySet()))
    }

    @Test
    fun reclaimUnusedEdgeNodes_does_not_remove_standard_nodes() {
        assertEquals(baseStandard, TimeTableUtils.reclaimUnusedEdgeNodes(baseStandard, emptySet()))
    }
}