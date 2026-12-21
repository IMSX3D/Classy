package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class ConflictDetailWeekScopeTest {

    private fun c(
        id: Long, day: Int, startNode: Int, endNode: Int,
        startWeek: Int, endWeek: Int, type: Int = 0,
        name: String = "电路与电子II"
    ) = CourseEntity(
        id = id, groupId = "g$id", tableId = 1, courseName = name,
        day = day, startNode = startNode, step = endNode - startNode + 1,
        startWeek = startWeek, endWeek = endWeek, type = type, color = ""
    )

    private val thursdayRows = listOf(
        c(1, 4, 1, 2, 2, 4, 0, "工程设计与计算"),
        c(2, 4, 1, 4, 16, 16, 0, "电路与电子II"),
        c(3, 4, 3, 4, 1, 4, 0, "大学物理C（二）"),
        c(3+9, 4, 3, 4, 6, 13, 0, "大学物理C（二）"),
        c(4, 4, 6, 9, 16, 16, 0, "电路与电子II"),
        c(5, 4, 8, 10, 1, 4, 0, "电路与电子II"),
        c(6, 4, 8, 10, 6, 13, 0, "电路与电子II"),
        c(7, 4, 11, 13, 6, 6, 0, "迈克尔逊"),
    )

    @Test
    fun week_filtered_thursday_has_no_phantom_conflict_at_nodes_8_10() {
        val week2 = thursdayRows.filter { it.inWeek(2) }
        val nodes89 = week2.filter { it.startNode <= 8 && 8 <= it.startNode + it.step - 1 }
        assertEquals("week 2 has exactly one 8-10 row", 1, nodes89.count { it.startNode == 8 })

        val clusters = ConflictLayoutEngine.findClusters(week2)
        val tappedCluster = clusters.firstOrNull { cl -> cl.courses.any { it.id == 5L } }
        assertNull("week 2: tapped 8-10 has NO conflict cluster (weeks 1-4 rows only overlap 工设1-2/物理3-4 — not 8-10)", tappedCluster)
    }

    @Test
    fun week_filtered_week6_keeps_real_layering_for_tapped_course() {
        val week6 = thursdayRows.filter { it.inWeek(6) }
        val clusters = ConflictLayoutEngine.findClusters(week6)
        val tappedCluster = clusters.firstOrNull { cl -> cl.courses.any { it.id == 6L } }
        assertNull("week 6: tapped 8-10(b) has no overlapping neighbor", tappedCluster)
    }

    @Test
    fun unfiltered_courses_reproduce_reported_three_layers() {
        val clusters = ConflictLayoutEngine.findClusters(thursdayRows)
        val tappedCluster = clusters.first { cl -> cl.courses.any { it.id == 6L } }
        val layers = ConflictLayoutEngine.chainGroups(tappedCluster.courses)
        assertEquals(3, layers.size)
    }

    @Test
    fun week16_lab_rows_form_no_phantom_cluster() {
        val week16 = thursdayRows.filter { it.inWeek(16) }
        assertEquals(2, week16.size)
        val clusters = ConflictLayoutEngine.findClusters(week16)
        assertNull(
            "week16: lab rows 1-4 / 6-9 don't overlap nodes — no cluster",
            clusters.firstOrNull { cl -> cl.courses.any { it.id == 4L } }
        )
    }
}
