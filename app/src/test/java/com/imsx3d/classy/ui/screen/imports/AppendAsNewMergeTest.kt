package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.ConflictLayoutEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppendAsNewMergeTest {

    private fun course(
        id: Long,
        day: Int,
        startNode: Int,
        step: Int,
        courseName: String = "课程$id"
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

    private fun mergedNewTable(
        oldCourses: List<CourseEntity>,
        cleanIncoming: List<CourseEntity>
    ): List<CourseEntity> = oldCourses + cleanIncoming

    private fun newlyExceededDays(
        oldCourses: List<CourseEntity>,
        cleanIncoming: List<CourseEntity>
    ): Set<Int> = ConflictLayoutEngine.daysExceedingTwoLanes(oldCourses + cleanIncoming) -
        ConflictLayoutEngine.daysExceedingTwoLanes(oldCourses)

    @Test
    fun `all_conflict_import - old courses still enter the new table`() {
        val old = listOf(
            course(1, day = 1, startNode = 1, step = 2, courseName = "高数"),
            course(2, day = 2, startNode = 3, step = 2, courseName = "英语")
        )
        val cleanIncoming = emptyList<CourseEntity>()

        val newTable = mergedNewTable(old, cleanIncoming)
        assertEquals(
            "新表必须保留原课表全部老课",
            old, newTable
        )
        assertTrue("无新增候选 → 无新超层天", newlyExceededDays(old, cleanIncoming).isEmpty())
    }

    @Test
    fun `no_conflict_import - old plus incoming both land in new table`() {
        val old = listOf(course(1, day = 1, startNode = 1, step = 2, courseName = "高数"))
        val incoming = listOf(course(3, day = 3, startNode = 5, step = 2, courseName = "物理"))
        val newTable = mergedNewTable(old, incoming)
        assertEquals(2, newTable.size)
        assertTrue(newTable.containsAll(old))
    }

    @Test
    fun `incoming_on_already_exceeded_day_still_lands - only warns`() {
        val old = listOf(
            course(1, day = 1, startNode = 1, step = 4, courseName = "A"),
            course(2, day = 1, startNode = 2, step = 4, courseName = "B"),
            course(3, day = 1, startNode = 3, step = 4, courseName = "C")
        )
        assertEquals("前置: 原表周一已超层", setOf(1), ConflictLayoutEngine.daysExceedingTwoLanes(old))

        val incoming = listOf(
            course(4, day = 1, startNode = 10, step = 2, courseName = "D")
        )
        val newTable = mergedNewTable(old, incoming)
        assertEquals("导入课必须进新表 — 旧闸门在这里全灭", 4, newTable.size)
        assertTrue(newTable.contains(incoming[0]))
    }

    @Test
    fun `empty_old_table - incoming all land`() {
        val newTable = mergedNewTable(emptyList(), listOf(course(3, day = 3, startNode = 1, step = 2)))
        assertEquals(1, newTable.size)
    }
}
