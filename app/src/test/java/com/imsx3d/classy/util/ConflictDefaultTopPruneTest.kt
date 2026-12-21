package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictDefaultTopPruneTest {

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


    @Test
    fun prune_removes_entries_pointing_to_deleted_courses() {
        val a = course(1, 1, 1, 3)
        val b = course(2, 1, 1, 3)
        val stored = mapOf("1:1:3" to 2L)

        val pruned = ConflictLayoutEngine.pruneConflictDefaultTop(stored, listOf(a))
        assertFalse("entry pointing to deleted course 2 must be pruned", pruned.containsKey("1:1:3"))

        val intact = ConflictLayoutEngine.pruneConflictDefaultTop(stored, listOf(a, b))
        assertEquals(2L, intact["1:1:3"])
    }


    @Test
    fun prune_removes_entries_when_cluster_dissolves() {
        val a = course(1, 1, 1, 3)
        val b = course(2, 1, 2, 4)
        val c = course(3, 1, 5, 2)
        val stored = mapOf("1:2:4" to 1L, "1:5:2" to 3L)

        val kept = ConflictLayoutEngine.pruneConflictDefaultTop(stored, listOf(a, b, c))
        assertEquals(1L, kept["1:2:4"])
        assertFalse("single course has no cluster — entry must go", kept.containsKey("1:5:2"))
    }


    @Test
    fun prune_drops_stale_keys_whose_anchor_no_longer_exists() {
        val anchor = course(1, 2, 3, 2)
        val other = course(2, 2, 3, 3)
        val stored = mapOf("2:3:2" to 2L)

        val pruned = ConflictLayoutEngine.pruneConflictDefaultTop(stored, listOf(other))
        assertFalse("stale key must be pruned when anchor deleted", pruned.containsKey("2:3:2"))
    }


    @Test
    fun prune_empty_inputs_are_safe() {
        val some = mapOf("1:1:3" to 1L)
        assertTrue(ConflictLayoutEngine.pruneConflictDefaultTop(some, emptyList()).isEmpty())
        assertTrue(ConflictLayoutEngine.pruneConflictDefaultTop(emptyMap(), listOf(course(1, 1, 1, 2))).isEmpty())
    }


    @Test
    fun cluster_key_formula_matches_ui_string_template() {
        val anchor = course(7, 3, 5, 4)
        assertEquals("3:5:4", ConflictLayoutEngine.conflictClusterKey(anchor))
        val a = course(1, 1, 1, 3)
        val b = course(2, 1, 1, 3)
        val clusters = ConflictLayoutEngine.findClusters(listOf(a, b))
        assertEquals(
            ConflictLayoutEngine.conflictClusterKey(clusters.first().courses.first()),
            ConflictLayoutEngine.conflictClusterKey(clusters.first())
        )
    }
}
