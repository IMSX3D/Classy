package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class CourseCompletionTest {
    @Test fun repeatedLessonsKeepTheirIdsAndOrderAcrossEditsAndMidnight() {
        val first = management.copy(id = 11, ownTime = false, step = 1)
        val second = first.copy(id = 12, startNode = 2)
        val custom = first.copy(id = 13, ownTime = true, endTime = "09:45:15")
        val courses = listOf(second, first, custom)
        val table = """[{"node":1,"start":"09:00","end":"09:45"},{"node":2,"start":"09:45","end":"10:30"}]"""
        val edited = table.replace("09:45", "09:45:30")
        val end = friday.atTime(9, 45)
        fun remaining(at: LocalDateTime, json: String) =
            CourseCompletion.partition(courses, friday, json, at, true).visible.map { it.id }

        assertEquals(listOf(12L, 11L, 13L), remaining(end.minusNanos(1), table))
        assertEquals(listOf(12L, 13L), remaining(end, table))
        assertEquals(listOf(12L, 11L), remaining(end.plusSeconds(15), edited))
        assertEquals(listOf(12L), remaining(end.plusSeconds(15), table))
        assertEquals(emptyList<Long>(), remaining(friday.atTime(10, 30), table))
        assertEquals(listOf(12L, 11L, 13L), remaining(friday.plusDays(1).atStartOfDay(), table))
    }

    @Test fun damagedSlotsCannotSupplyACompletionBoundary() {
        val course = management.copy(ownTime = false, startNode = 0, step = 3)
        val first = """{"node":0,"start":"07:00","end":"07:45","edge":"before"}"""
        val middle = """{"node":1,"start":"08:00","end":"08:45"}"""
        val last = """{"node":2,"start":"09:00","end":"09:45"}"""
        val now = friday.atTime(12, 0)
        for (table in listOf(
            "[$first,$last]",
            "[$first,null,$last]",
            "[$first,$middle,$middle,$last]",
            "[$first,${middle.replace("08:45", "07:30")},$last]",
            """[$first,$middle,{"node":2,"start":"09:00"}]"""
        )) {
            assertNull(table, CourseCompletion.collapseAt(course, friday, table))
            assertFalse(table, CourseCompletion.isCompleted(course, friday, table, now))
        }
        assertTrue(CourseCompletion.canCollapse(course, friday, "[$first,$middle,$last]", now))
    }

    @Test fun repeatedSlotLookupsRespectTableEditsRangesOverridesAndCorruptJson() {
        val first = """[{"node":1,"start":"08:00","end":"08:45"},{"node":2,"start":"09:00","end":"09:45"}]"""
        val edited = first.replace("09:45", "09:46:15")
        val standard = management.copy(ownTime = false)
        repeat(3) {
            assertEquals(java.time.LocalTime.of(9,45), CourseCompletion.endTime(standard, first))
            assertEquals(java.time.LocalTime.of(8,45), CourseCompletion.endTime(standard.copy(step = 1), first))
            assertEquals(java.time.LocalTime.of(9,46,15), CourseCompletion.endTime(standard, edited))
            assertEquals(java.time.LocalTime.of(10,0), CourseCompletion.endTime(management, edited))
            assertEquals(java.time.LocalTime.of(9,45), CourseCompletion.endTime(standard.copy(isIrregularTime = true, startTime = "bad", endTime = "bad"), first))
            assertNull(CourseCompletion.endTime(standard, "corrupt"))
            assertNull(CourseCompletion.endTime(standard.copy(startNode = 4), first))
        }
    }

    @Test fun `exact entry time preserves second level start progress and completion`() {
        val course = management.copy(startTime = "10:00:30", endTime = "10:45:30")
        val lessons = ScheduleMoment.orderedLessons(listOf(course), "")
        val started = friday.atTime(10, 0, 45)
        assertEquals(course.id, ScheduleMoment.forOrderedLessons(lessons, started.toLocalTime(), "").current?.course?.id)
        assertEquals(15f / 2700f, ScheduleMoment.progress(course, friday, "", started)!!, 0.000001f)
        assertFalse(CourseCompletion.isCompleted(course, friday, "", started))
        val ended = friday.atTime(10, 45, 45)
        val partition = com.imsx3d.classy.ui.screen.today.todayPartition(lessons, "", ended.toLocalTime())
        assertEquals(setOf(course.id), partition.completedIds)
        assertTrue(CourseCompletion.isCompleted(course, friday, "", ended))
        assertNull(ScheduleMoment.progress(course, friday, "", ended))
        assertEquals(listOf(course), CourseCompletion.partition(listOf(course), friday, "", ended, false).visible)
        assertEquals(listOf(course), CourseCompletion.partition(listOf(course), friday, "", ended, true).collapsed)
        val nextDay = friday.plusDays(1).atStartOfDay()
        assertTrue(CourseCompletion.isCompleted(course, friday, "", nextDay))
        assertFalse(CourseCompletion.canCollapse(course, friday, "", nextDay))
        assertFalse(CourseCompletion.isCompleted(course, friday.plusWeeks(1), "", nextDay))
    }

    @Test fun `collapse begins at the exact end including seconds`() {
        val course = management.copy(endTime = "10:00:30")
        val end = friday.atTime(10, 0, 30)
        assertFalse(CourseCompletion.canCollapse(course, friday, "", end.minusNanos(1)))
        assertTrue(CourseCompletion.canCollapse(course, friday, "", end))
        assertTrue(CourseCompletion.isCompleted(course, friday, "", end))
    }

    @Test fun `list clock wakes at a subminute end then resumes minute ticks`() {
        val end = java.time.LocalTime.of(23, 59, 30)
        assertEquals(1L, com.imsx3d.classy.ui.component.courseClockDelayMillis(end.minusNanos(1), setOf(end)))
        assertEquals(1000L, com.imsx3d.classy.ui.component.courseClockDelayMillis(end.minusSeconds(1), setOf(end)))
        assertEquals(30_000L, com.imsx3d.classy.ui.component.courseClockDelayMillis(end, setOf(end)))
        assertEquals(31_000L, com.imsx3d.classy.ui.component.courseClockDelayMillis(end.minusSeconds(1), emptySet()))
    }

    @Test fun `collapse applies only to today including transferred occurrences`() {
        val now = LocalDateTime.parse("2026-10-09T10:10")
        val transferred = management.copy(day = 1)
        assertTrue(CourseCompletion.canCollapse(transferred, friday, "", now))
        for (date in listOf(friday.minusDays(1), friday.minusWeeks(1), friday.plusDays(1), friday.plusWeeks(1)))
            assertFalse(CourseCompletion.canCollapse(transferred, date, "", now))
    }

    @Test fun `invalid times never collapse and late lessons do not affect tomorrow`() {
        val now = LocalDateTime.parse("2026-10-09T23:59")
        assertFalse(CourseCompletion.canCollapse(management.copy(ownTime = false), friday, "bad", now))
        val late = management.copy(startTime = "23:00", endTime = "23:55")
        assertEquals(friday.atTime(23, 55), CourseCompletion.collapseAt(late, friday, ""))
        assertTrue(CourseCompletion.canCollapse(late, friday, "", now))
        assertFalse(CourseCompletion.canCollapse(late, friday, "", friday.plusDays(1).atStartOfDay()))
    }

    @Test fun `partition preserves order conflicts and disabling restores original list`() {
        val next = management.copy(id = 2, startTime = "11:00", endTime = "12:00")
        val overlap = management.copy(id = 3, endTime = "10:20")
        val courses = listOf(next, management, overlap)
        val now = LocalDateTime.parse("2026-10-09T10:10")
        val filtered = CourseCompletion.partition(courses, friday, "", now, true)
        assertEquals(listOf(management), filtered.collapsed)
        assertEquals(listOf(next, overlap), filtered.visible)
        assertEquals(courses, CourseCompletion.partition(courses, friday, "", now, false).visible)
    }
    private val friday = LocalDate.of(2026, 10, 9)
    private val management = CourseEntity(
        groupId = "management", tableId = 1, courseName = "管理学", day = 5,
        startNode = 1, step = 2, startWeek = 1, endWeek = 20, color = "#FF6750A4",
        ownTime = true, startTime = "09:00", endTime = "10:00"
    )
    private fun done(course: CourseEntity = management, date: LocalDate = friday,
                     at: String = "2026-10-09T10:10", json: String = "") =
        CourseCompletion.isCompleted(course, date, json, LocalDateTime.parse(at))

    @Test fun `management dims at 10 and music stays normal at 1010`() {
        assertFalse(done(at = "2026-10-09T09:59:59"))
        assertTrue(done(at = "2026-10-09T10:00"))
        assertTrue(done())
        assertFalse(done(management.copy(startTime = "10:10", endTime = "11:00")))
    }

    @Test fun `Thursday and every day of last week are completed on Friday`() {
        assertTrue(done(date = friday.minusDays(1)))
        for (day in 1..7) {
            assertTrue(done(date = DateUtils.dateOfWeek("2026-08-31", 5, day)))
        }
    }

    @Test fun `same weekday in next week is not completed`() {
        assertFalse(done(date = friday.plusWeeks(1)))
        assertFalse(done(date = friday.plusDays(1)))
    }

    @Test fun `ongoing PE at 1116 is normal until 1230`() {
        val pe = management.copy(startTime = "11:00", endTime = "12:30")
        assertFalse(done(pe, at = "2026-10-09T11:16"))
        assertTrue(done(pe, at = "2026-10-09T12:30"))
    }

    @Test fun `multi period course ends at last slot not first slot`() {
        val json = TimeTableUtils.buildTimeJsonFromRows(listOf(
            TimeTableUtils.TimeSlotRow(1, "09:00", "09:45"),
            TimeTableUtils.TimeSlotRow(2, "09:50", "10:35")
        ))
        val regular = management.copy(ownTime = false)
        assertFalse(done(regular, json = json))
        assertTrue(done(regular, at = "2026-10-09T10:35", json = json))
        assertTrue(done(management, json = json))
    }

    @Test fun `invalid or missing times leave today normal but past days still dim`() {
        for (course in listOf(management.copy(endTime = "bad"),
            management.copy(startTime = "11:00"), management.copy(ownTime = false))) {
            assertFalse(done(course))
            assertTrue(done(course, date = friday.minusDays(1)))
        }
        assertFalse(done(management.copy(ownTime = false), json = "bad json"))
        assertFalse(done(management.copy(ownTime = false), json = "[]"))
    }

    @Test fun `display occurrence date wins over original transferred weekday`() {
        val transferred = management.copy(day = 1)
        assertFalse(done(transferred, date = friday.plusDays(1)))
        assertTrue(done(transferred, date = friday.minusDays(1)))
    }

    @Test fun `midnight dims previous day but not new day`() {
        assertTrue(done(date = friday, at = "2026-10-10T00:00"))
        assertFalse(done(date = friday.plusDays(1), at = "2026-10-10T00:00"))
    }
}
