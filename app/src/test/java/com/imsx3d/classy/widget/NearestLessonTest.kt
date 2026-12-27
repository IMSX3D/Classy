package com.imsx3d.classy.widget

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class NearestLessonTest {
    private val date = LocalDate.of(2026, 12, 26)
    private fun course(start: String, end: String) = CourseEntity(groupId = start, tableId = 1,
        courseName = start, day = 6, startNode = 1, step = 1, startWeek = 1, endWeek = 3,
        color = "#123456", ownTime = true, startTime = start, endTime = end)
    private val first = course("09:00", "09:45")
    private val second = course("11:00", "11:45")

    @Test fun currentThenUpcomingRegardlessOfInputOrder() {
        fun at(hour: Int, minute: Int) = nearestLesson(date.atTime(hour, minute), date, "") {
            listOf(second, first, course("07:00", "07:30"), course("10:20", "10:00"))
        }?.course
        assertEquals(first, at(8, 0))
        assertEquals(first, at(9, 0))
        assertEquals(first, at(9, 44))
        assertEquals(second, at(9, 45))
        assertNull(at(11, 45))
    }

    @Test fun currentLabelUsesTheOccurrenceDateAndExclusiveEnd() {
        val lesson = requireNotNull(widgetLesson(first, date, ""))
        assertEquals(false, lesson.isLive(date.atTime(8, 59)))
        assertEquals(true, lesson.isLive(date.atTime(9, 0)))
        assertEquals(false, lesson.isLive(date.atTime(9, 45)))
        assertEquals(false, lesson.copy(date = date.plusDays(1)).isLive(date.atTime(9, 15)))
    }

    @Test fun skipsEmptyDatesAndStopsAtSemesterEnd() {
        val next = date.plusDays(3)
        val now = date.atTime(18, 0)
        assertEquals(next, nearestLesson(now, next, "") { if (it == next) listOf(second) else emptyList() }?.date)
        assertNull(nearestLesson(now, date.minusDays(1), "") { error("past semester") })
    }
}
