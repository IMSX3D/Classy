package com.imsx3d.classy.widget

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.CourseCompletion
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class WidgetCompletionBoundaryTest {
    private val now = LocalDateTime.of(2026, 10, 9, 9, 59, 59)

    @Test fun refreshFollowsValidLessonEndsAfterTableEdit() {
        val regular = CourseEntity(
            id = 21, groupId = "lab", tableId = 1, courseName = "Lab", day = 5,
            startNode = 1, step = 1, startWeek = 1, endWeek = 20, color = "#FF6750A4"
        )
        val custom = regular.copy(id = 22, ownTime = true, startTime = "09:30", endTime = "10:00:15")
        val damaged = regular.copy(id = 23, startNode = 2)
        val table = """[{"node":1,"start":"09:00","end":"10:00"},{"node":2,"end":"10:00:05"}]"""
        val edited = table.replace("10:00\"", "10:00:30\"")
        fun next(json: String, at: LocalDateTime): LocalDateTime {
            val ends = listOf(custom, damaged, regular).mapNotNull { CourseCompletion.endTime(it, json) }
            return WidgetBoundaryScheduler.nextRefreshAt(ends, at)
        }

        val ten = now.plusSeconds(1)
        assertEquals(ten, next(table, now))
        assertEquals(ten.plusSeconds(15), next(table, ten))
        assertEquals(ten.plusSeconds(15), next(edited, now))
        assertEquals(ten.plusSeconds(30), next(edited, ten.plusSeconds(15)))
        assertEquals(ten.toLocalDate().plusDays(1).atStartOfDay(), next(edited, ten.plusSeconds(31)))
    }

    @Test fun `schedule exact lesson end without extra minute`() {
        assertEquals(now.withHour(10).withMinute(0).withSecond(0),
            WidgetBoundaryScheduler.nextRefreshAt(listOf(LocalTime.of(10, 0)), now))
    }

    @Test fun `no more lessons still schedules midnight`() {
        assertEquals(LocalDateTime.of(2026, 10, 10, 0, 0),
            WidgetBoundaryScheduler.nextRefreshAt(emptyList(), now))
        assertEquals(LocalDateTime.of(2026, 10, 10, 0, 0),
            WidgetBoundaryScheduler.nextRefreshAt(listOf(LocalTime.of(9, 0)), now))
    }

    @Test fun `finished end advances to the next course end without an alarm loop`() {
        val ten = now.withHour(10).withMinute(0).withSecond(0)
        assertEquals(ten.plusHours(1), WidgetBoundaryScheduler.nextRefreshAt(
            listOf(LocalTime.of(10, 0), LocalTime.of(11, 0)), ten))
        assertEquals(ten.plusHours(1), WidgetBoundaryScheduler.nextRefreshAt(
            listOf(LocalTime.of(10, 0), LocalTime.of(11, 0)), ten.plusSeconds(1)))
    }
}
