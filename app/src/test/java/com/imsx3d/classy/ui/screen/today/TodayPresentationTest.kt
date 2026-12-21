package com.imsx3d.classy.ui.screen.today

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.util.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class TodayPresentationTest {
    @Test fun localizedClockKeepsTheEntireTimeTogetherWithoutChangingItsCharacters() {
        assertEquals("8:00\u00a0AM", todayClockAtom("8:00 AM"))
        assertEquals("下午6:30", todayClockAtom("下午6:30"))
        assertEquals("08:00", todayClockAtom("08:00"))
        assertEquals("8:00\u202fAM", todayClockAtom("8:00\u202fAM"))
    }
    private fun course(id: Long = 1, start: String = "08:00", end: String = "09:40", day: Int = 1,
        weekType: Int = 0) = CourseEntity(id = id, tableId = 1, groupId = "$id", courseName = "Course $id",
        day = day, startNode = 1, step = 2, startWeek = 1, endWeek = 16, type = weekType,
        ownTime = true, startTime = start, endTime = end, color = "#AACCEE")
    private fun time(value: String) = LocalTime.parse(value)
    private fun now(value: String) = LocalDateTime.parse("2026-11-02T$value")

    @Test fun openDetailResolvesTheChosenCalendarDayAndTableNotTheNewTomorrow() {
        val selectedDay = LocalDate.parse("2026-11-02")
        val table = TimeTableEntity(id = 1, name = "A", startDate = selectedDay.toString())
        val selected = course()
        val newTomorrow = course(id = 2, day = 3)
        val otherTable = course(id = 3).copy(tableId = 2)
        val rows = listOf(selected, newTomorrow, otherTable)
        assertEquals(listOf(selected.id), todayDetailCourses(selectedDay, 1L, table, rows, emptyList()).map { it.id })
        assertEquals(listOf(newTomorrow.id), todayDetailCourses(selectedDay.plusDays(2), 1L, table, rows, emptyList()).map { it.id })
        assertTrue(todayDetailCourses(selectedDay, 1L, table.copy(id = 2), rows, emptyList()).isEmpty())
    }

    @Test fun fourWordingsProtectRemainingVersusBeforeAndSixtyMinuteBoundary() {
        val lesson = ScheduleMoment.lesson(course(), "")!!
        assertEquals(TodayNowLabel(TodayNowKind.Current, 35, time("09:40")), todayNowLabel(lesson, time("09:05"), null))
        assertEquals(TodayNowKind.Next, todayNowLabel(lesson, time("06:59"), null).kind)
        assertEquals(TodayNowLabel(TodayNowKind.Soon, 60, time("08:00")), todayNowLabel(lesson, time("07:00"), null))
        assertEquals(25, todayNowLabel(lesson, time("07:35"), null).minutes)
        val standard = course().copy(ownTime = false, startTime = "", endTime = "")
        val standardLesson = ScheduleMoment.lesson(standard, TimeTableUtils.DEFAULT_TIME_JSON)!!
        val gap = todayNowLabel(standardLesson, time("08:50"), TimeTableUtils.DEFAULT_TIME_JSON)
        assertEquals(TodayNowLabel(TodayNowKind.Break, time = time("08:55")), gap)
    }

    @Test fun ordinaryMinutesDoNotChangeStructureButExactEndImmediatelyMovesCourse() {
        val storedRows = listOf(course(2, "10:00", "11:00"), course())
        val lessons = ScheduleMoment.orderedLessons(storedRows, "")
        fun partition(at: String) = todayPartition(lessons, null, time(at))

        val a = partition("09:05")
        assertEquals(a, partition("09:06"))
        assertEquals(1L, a.focusId)
        assertEquals(emptySet<Long>(), partition("09:39").completedIds)
        assertEquals(TodayPartition(2, setOf(1)), partition("09:40"))
        assertEquals(TodayPartition(null, setOf(1, 2)), partition("11:00"))
    }

    @Test fun footerHasExactlyOneStateAndDoesNotInventNextSteps() {
        val range = DateUtils.SemesterStatus.IN_RANGE
        assertEquals(TodayFooter.NoTable, todayFooter(false, range, false, false, false))
        assertEquals(TodayFooter.BeforeTerm, todayFooter(true, DateUtils.SemesterStatus.BEFORE_START, false, false, false))
        assertEquals(TodayFooter.AfterTerm, todayFooter(true, DateUtils.SemesterStatus.AFTER_END, false, false, false))
        assertEquals(TodayFooter.Holiday, todayFooter(true, range, true, false, false))
        assertEquals(TodayFooter.Free, todayFooter(true, range, false, false, false))
        assertEquals(TodayFooter.Done, todayFooter(true, range, false, true, false))
        assertEquals(TodayFooter.None, todayFooter(true, range, false, true, true))
    }

    @Test fun crossWeekMakeUpUsesTheWeekOfTheProjectedLessonsNotTheTargetWeek() {
        val start = "2026-11-23"
        val friday = LocalDate.parse("2026-11-27")
        val tuesday = LocalDate.parse("2026-12-01")
        val transfers = listOf(HolidayTransferEntry(friday, tuesday, "make-up"))
        val source = CourseDateResolver.teachingDate(tuesday, transfers)!!
        val sourceLesson = course(day = 5).copy(endWeek = 1)
        val targetLesson = course(id = 2, day = 2).copy(startWeek = 2)
        assertEquals(listOf(sourceLesson), CourseDateResolver.coursesOn(tuesday, start, 16,
            listOf(sourceLesson, targetLesson), transfers))
        assertEquals(2, DateUtils.currentWeek(start, tuesday))
        assertEquals(1, todayMakeUpSourceWeek(start, tuesday, source))
    }

    @Test fun sameWeekMakeUpAndOrdinaryDateKeepTheRegularWeekContext() {
        val start = "2026-11-23"
        val tuesday = LocalDate.parse("2026-12-01")
        val friday = LocalDate.parse("2026-12-04")
        val transfers = listOf(HolidayTransferEntry(tuesday, friday, "make-up"))
        assertEquals(tuesday, CourseDateResolver.teachingDate(friday, transfers))
        assertNull(todayMakeUpSourceWeek(start, friday, CourseDateResolver.teachingDate(friday, transfers)!!))
        val wednesday = tuesday.plusDays(1)
        assertNull(todayMakeUpSourceWeek(start, wednesday, CourseDateResolver.teachingDate(wednesday, transfers)!!))
    }

    @Test fun nextClassSummaryStaysWithTodayAndDoesNotDuplicateWideTomorrowContent() {
        for (footer in listOf(TodayFooter.Free, TodayFooter.Holiday, TodayFooter.Done)) {
            assertTrue(todayShowsUpcomingSummary(footer, hasDate = true, showsTomorrowRows = false, roomy = false))
            assertFalse(todayShowsUpcomingSummary(footer, hasDate = false, showsTomorrowRows = false, roomy = true))
            assertFalse(todayShowsUpcomingSummary(footer, hasDate = true, showsTomorrowRows = true, roomy = true))
        }
        assertFalse(todayShowsUpcomingSummary(TodayFooter.None, hasDate = true, showsTomorrowRows = false, roomy = false))
        assertTrue(todayShowsUpcomingSummary(TodayFooter.None, hasDate = true, showsTomorrowRows = false, roomy = true))
        assertFalse(todayShowsUpcomingSummary(TodayFooter.NoTable, hasDate = true, showsTomorrowRows = false, roomy = true))
    }

    @Test fun splitUsesAvailableWidthAndHeightAndFallsBackAtLargeFonts() {
        assertFalse(todayHasRoomForColumns(759.9f, 640f, 1f))
        assertTrue(todayHasRoomForColumns(760f, 420f, 1f))
        assertTrue(todayHasRoomForColumns(1000f, 640f, 1.29f))
        assertFalse(todayHasRoomForColumns(1000f, 640f, 1.3f))
        assertFalse(todayHasRoomForColumns(1000f, 640f, 2f))
        assertFalse(todayHasRoomForColumns(1000f, 419.9f, 1f))
    }

    @Test fun futureQuerySkipsHolidayAndOffWeeksAndStopsAtTermEnd() {
        val start = "2026-11-02"
        val rows = listOf(course(day = 2), course(2, day = 3, weekType = 2), course(3, day = 4))
        val result = ScheduleMoment.onDate(rows, start, 16, emptyList(), now("20:00"), "",
            setOf(LocalDate.parse("2026-11-03")))
        assertNull(result.tomorrow)
        assertEquals(LocalDate.parse("2026-11-05"), result.upcomingDate)
        assertEquals(3L, result.upcoming?.course?.id)
        assertNull(ScheduleMoment.onDate(rows, start, 1, emptyList(), LocalDateTime.parse("2026-11-09T08:00"), "").upcoming)
    }

    @Test fun previewMovesAtMidnightAndUsesTheCrossYearMakeUpDate() {
        val start = "2026-12-28"
        val eve = LocalDate.parse("2026-12-30")
        val teachingDate = LocalDate.parse("2026-12-28")
        val makeUpDate = LocalDate.parse("2027-01-02")
        val eveCourse = course(id = 2, day = 4).copy(endWeek = 1)
        val makeUpCourse = course(day = 1).copy(endWeek = 1)
        val rows = listOf(eveCourse, makeUpCourse)
        val transfers = listOf(HolidayTransferEntry(teachingDate, makeUpDate, "make-up"))
        fun previewAt(now: LocalDateTime): TodayUpcomingClass? {
            val moment = ScheduleMoment.onDate(rows, start, 16, transfers, now, "")
            return todayUpcomingClass(now.toLocalDate(), moment.upcomingDate, moment.upcoming, moment.tomorrow)
        }
        assertEquals(TodayUpcomingClass(eve.plusDays(1), ScheduleMoment.lesson(eveCourse, "")), previewAt(eve.atTime(23, 59)))
        assertEquals(TodayUpcomingClass(makeUpDate, ScheduleMoment.lesson(makeUpCourse, "")), previewAt(eve.plusDays(1).atStartOfDay()))
    }

    @Test fun incompletePreviewNeverBorrowsTomorrowsLessonForAnotherDate() {
        val today = LocalDate.parse("2026-11-29")
        val tomorrowLesson = ScheduleMoment.lesson(course(), "")
        assertEquals(TodayUpcomingClass(today.plusDays(2), null), todayUpcomingClass(today, today.plusDays(2), null, tomorrowLesson))
        assertEquals(TodayUpcomingClass(today.plusDays(1), tomorrowLesson), todayUpcomingClass(today, null, null, tomorrowLesson))
    }
}
