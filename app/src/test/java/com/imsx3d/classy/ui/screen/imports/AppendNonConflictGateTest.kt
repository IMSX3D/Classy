package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.ConflictLayoutEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppendNonConflictGateTest {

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

    private fun newlyExceededDays(
        keep: List<CourseEntity>,
        candidate: CourseEntity
    ): Set<Int> = ConflictLayoutEngine.daysExceedingTwoLanes(keep + candidate) -
        ConflictLayoutEngine.daysExceedingTwoLanes(keep)

    private fun gate(keep: List<CourseEntity>, candidates: List<CourseEntity>): List<CourseEntity> =
        candidates.filter { cand -> newlyExceededDays(keep, cand).isEmpty() }

    @Test
    fun `pre-existing three-lane day does not veto non-conflicting candidates`() {
        val existing = listOf(
            course(1, day = 1, startNode = 1, step = 2, courseName = "甲"),
            course(2, day = 1, startNode = 2, step = 2, courseName = "乙"),
            course(3, day = 1, startNode = 3, step = 2, courseName = "丙")
        )
        val incoming = course(9, day = 1, startNode = 6, step = 2, courseName = "新课")

        assertEquals(0, incomingConflictCount(incoming, existing))
        assertTrue(newlyExceededDays(existing, incoming).isEmpty())
        assertEquals(listOf(incoming), gate(existing, listOf(incoming)))
    }

    @Test
    fun `eight courses on pre-exceeded days all survive`() {
        val existing = listOf(
            course(1, day = 1, startNode = 1, step = 3, courseName = "一1"),
            course(2, day = 1, startNode = 2, step = 3, courseName = "一2"),
            course(3, day = 1, startNode = 3, step = 3, courseName = "一3"),
            course(4, day = 3, startNode = 5, step = 2, courseName = "三1"),
            course(5, day = 3, startNode = 6, step = 2, courseName = "三2"),
            course(6, day = 3, startNode = 7, step = 2, courseName = "三3")
        )
        val incoming = (10..17).map { i ->
            course(i.toLong(), day = if (i % 2 == 0) 1 else 3, startNode = 10 + (i - 10) % 3 * 1, step = 1, courseName = "新增$i")
        }
        assertEquals(8, incoming.size)
        assertTrue(incoming.all { incomingConflictCount(it, existing) == 0 })
        assertEquals(incoming, gate(existing, incoming))
    }

    @Test
    fun `candidate that deepens overlap to a new lane is still dropped`() {
        val existing = listOf(
            course(1, day = 1, startNode = 1, step = 3, courseName = "甲"),
            course(2, day = 1, startNode = 2, step = 3, courseName = "乙")
        )
        val worsening = course(9, day = 1, startNode = 2, step = 2, courseName = "双撞")
        assertEquals(setOf(1), newlyExceededDays(existing, worsening))
        assertEquals(emptyList<CourseEntity>(), gate(existing, listOf(worsening)))
    }

    @Test
    fun `gate message wording no longer claims conflict when nothing dropped`() {
        val existing = listOf(course(1, day = 1, startNode = 1, step = 2))
        val clean = listOf(course(9, day = 5, startNode = 3, step = 1))
        assertTrue(gate(existing, clean).isNotEmpty())
    }

    private fun incomingConflictCount(incoming: CourseEntity, existing: List<CourseEntity>): Int =
        existing.count { existingCourse ->
            existingCourse.day == incoming.day &&
                existingCourse.endWeek >= incoming.startWeek &&
                incoming.endWeek >= existingCourse.startWeek &&
                existingCourse.startNode <= incoming.startNode + incoming.step - 1 &&
                incoming.startNode <= existingCourse.startNode + existingCourse.step - 1
        }
}
