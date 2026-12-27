package com.imsx3d.classy.ui.screen.edit

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupSlotsForEditTest {

    private fun course(
        startNode: Int, step: Int,
        startWeek: Int, endWeek: Int, type: Int,
        day: Int = 1, ownTime: Boolean = false,
        startTime: String = "", endTime: String = ""
    ) = CourseEntity(
        groupId = "g", tableId = 1L, courseName = "课", day = day,
        startNode = startNode, step = step,
        startWeek = startWeek, endWeek = endWeek, type = type,
        color = "#FF6750A4", ownTime = ownTime, startTime = startTime, endTime = endTime
    )

    @Test
    fun userReportedCase_twoGroups() {
        val courses = listOf(
            course(1, 3, 1, 5, 0),
            course(5, 3, 6, 10, 0)
        )
        val groups = groupSlotsForEdit(courses)
        assertEquals(2, groups.size)
    }

    @Test
    fun sameSlotDifferentDays_oneGroup() {
        val courses = listOf(
            course(1, 2, 1, 16, 0, day = 1),
            course(1, 2, 1, 16, 0, day = 3)
        )
        assertEquals(1, groupSlotsForEdit(courses).size)
    }

    @Test
    fun sameNodeDifferentWeeks_twoGroups() {
        val courses = listOf(
            course(1, 2, 1, 8, 0),
            course(1, 2, 9, 16, 0)
        )
        assertEquals(2, groupSlotsForEdit(courses).size)
    }

    @Test
    fun sameRangeDifferentType_twoGroups() {
        val courses = listOf(
            course(1, 2, 1, 16, 1),
            course(1, 2, 1, 16, 2)
        )
        assertEquals(2, groupSlotsForEdit(courses).size)
    }

    @Test
    fun ownTimeDifferentTimes_twoGroups() {
        val courses = listOf(
            course(1, 2, 1, 16, 0, ownTime = true, startTime = "08:00", endTime = "09:40"),
            course(1, 2, 1, 16, 0, ownTime = true, startTime = "10:00", endTime = "11:40")
        )
        assertEquals(2, groupSlotsForEdit(courses).size)
    }

    @Test
    fun otherwiseIdenticalMeetingsKeepTheirOwnNotes() {
        val first = course(1, 2, 1, 16, 0).copy(note = "Bring the workbook")
        val second = first.copy(day = 3, note = "Bring the calculator")
        assertEquals(listOf(listOf(first), listOf(second)), groupSlotsForEdit(listOf(first, second)))
    }

    @Test
    fun roomAndTeacherCanContainSeparatorsWithoutMergingMeetings() {
        val first = course(1, 2, 1, 16, 0).copy(room = "A|B", teacher = "C")
        val second = first.copy(day = 3, room = "A", teacher = "B|C")
        assertEquals(listOf(listOf(first), listOf(second)), groupSlotsForEdit(listOf(first, second)))
    }

    @Test
    fun groupMembersPreserved() {
        val courses = listOf(
            course(1, 2, 1, 16, 0, day = 1),
            course(1, 2, 1, 16, 0, day = 3),
            course(5, 2, 1, 16, 0, day = 1)
        )
        val groups = groupSlotsForEdit(courses)
        assertEquals(2, groups.size)
        assertEquals(2, groups.first { it[0].startNode == 1 }.size)
    }
}
