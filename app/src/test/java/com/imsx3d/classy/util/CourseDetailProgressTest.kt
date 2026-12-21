package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CourseDetailProgressTest {
    private val monday = LocalDate.parse("2026-11-30")
    private val tuesday = monday.plusDays(1)
    private val table = TimeTableEntity(id = 20, name = "Term", startDate = monday.toString(), maxWeek = 2)
    private val english = CourseEntity(id = 2802, tableId = table.id, groupId = "english", courseName = "大学英语",
        room = "B203", day = 2, startNode = 3, step = 1, startWeek = 1, endWeek = 1, color = "",
        ownTime = true, startTime = "10:00", endTime = "10:45")

    @Test fun finalOccurrencePositionIsNotCompletionBeforeOrDuringClass() {
        val detail = checkNotNull(CourseDetailProgress.resolve(english.id, tuesday, table, listOf(english), emptyList()))
        val lastPosition = ScheduleMoment.Occurrences(1, 1, 0)
        assertEquals(lastPosition, detail.at(tuesday.minusDays(1).atTime(23, 59)).position)
        assertNull(detail.at(tuesday.minusDays(1).atTime(23, 59)).completedTotal)
        assertEquals(lastPosition, detail.at(tuesday.atTime(8, 40)).position)
        assertNull(detail.at(tuesday.atTime(8, 40)).completedTotal)
        assertNull(detail.at(tuesday.atTime(10, 30)).completedTotal)
        assertNull(detail.at(tuesday.atTime(10, 44, 59)).completedTotal)
        assertEquals(1, detail.at(tuesday.atTime(10, 45)).completedTotal)
        assertEquals(1, detail.at(tuesday.plusYears(1).atStartOfDay()).completedTotal)
    }

    @Test fun selectedEarlierPositionIsPreservedButCanShowWholeGroupDone() {
        val twoWeeks = english.copy(endWeek = 2)
        val detail = checkNotNull(CourseDetailProgress.resolve(english.id, tuesday, table, listOf(twoWeeks), emptyList()))
        assertEquals(ScheduleMoment.Occurrences(1, 2, 1), detail.at(tuesday.atTime(11, 0)).position)
        assertNull(detail.at(tuesday.atTime(11, 0)).completedTotal)
        assertEquals(2, detail.at(tuesday.plusWeeks(1).atTime(10, 45)).completedTotal)
    }

    @Test fun movedEarlierSourceCanFinishAfterTheSelectedFinalOrdinal() {
        val twoWeeks = english.copy(endWeek = 2)
        val target = tuesday.plusWeeks(4).plusDays(1)
        val transfers = listOf(HolidayTransferEntry(tuesday, target, "Makeup"))
        val rows = listOf(twoWeeks)
        val fromLastSource = checkNotNull(CourseDetailProgress.resolve(english.id, tuesday.plusWeeks(1), table, rows, transfers))
        assertEquals(ScheduleMoment.Occurrences(2, 2, 0), fromLastSource.at(target.atTime(10, 44)).position)
        assertNull(fromLastSource.at(target.atTime(10, 44)).completedTotal)
        assertEquals(2, fromLastSource.at(target.atTime(10, 45)).completedTotal)
        val fromTarget = checkNotNull(CourseDetailProgress.resolve(english.id, target, table, rows, transfers))
        assertEquals(ScheduleMoment.Occurrences(1, 2, 1), fromTarget.at(target.atTime(10, 45)).position)
        assertNull(CourseDetailProgress.resolve(english.id, tuesday, table, rows, transfers))
    }

    @Test fun overwrittenRegularDateDoesNotMasqueradeAsAnUnknownScheduledClass() {
        val replaced = english.copy(id = 2803, day = 3, startTime = "", endTime = "")
        val transfers = listOf(HolidayTransferEntry(monday, tuesday.plusDays(1), "Replaced"))
        val rows = listOf(english, replaced)
        val detail = checkNotNull(CourseDetailProgress.resolve(english.id, tuesday, table, rows, transfers))
        assertEquals(1, detail.at(tuesday.atTime(10, 45)).completedTotal)
        assertNull(CourseDetailProgress.resolve(replaced.id, tuesday.plusDays(1), table, rows, transfers))
    }

    @Test fun missingActualTimeBlocksCompletionEvenAfterTheSemester() {
        val unknown = english.copy(id = 2803, day = 3, startTime = "", endTime = "")
        val now = tuesday.plusYears(1).atStartOfDay()
        val detail = checkNotNull(CourseDetailProgress.resolve(english.id, tuesday, table, listOf(english, unknown), emptyList()))
        assertNull(detail.at(now).completedTotal)
        val afterDeletion = checkNotNull(CourseDetailProgress.resolve(english.id, tuesday, table, listOf(english), emptyList()))
        assertEquals(1, afterDeletion.at(now).completedTotal)
        assertNull(CourseDetailProgress.resolve(english.id, tuesday, table.copy(startDate = ""), listOf(english), emptyList()))
        assertNull(CourseDetailProgress.resolve(english.id, tuesday, table, listOf(unknown), emptyList()))
    }

    @Test fun periodSnapshotMustProveEveryPeriodWithoutGuessedDefaultEnd() {
        val standard = english.copy(ownTime = false, step = 2)
        val malformed = listOf("[]", """[{"node":3,"start":"10:00"},{"node":4,"start":"10:55","end":"11:40"}]""",
            """[{"node":3,"start":"10:00","end":"10:45"},{"node":4,"start":"10:55"}]""",
            """[{"node":3,"start":"10:00","end":"10:45"},{"node":3,"start":"10:00","end":"10:45"}]""")
        for (json in malformed) {
            val detail = checkNotNull(CourseDetailProgress.resolve(standard.id, tuesday, table.copy(timeJson = json),
                listOf(standard), emptyList()))
            assertNull(detail.at(tuesday.plusYears(1).atStartOfDay()).completedTotal)
        }
        val periods = """[{"node":3,"start":"10:00","end":"10:45"},{"node":4,"start":"10:55","end":"11:40"}]"""
        val detail = checkNotNull(CourseDetailProgress.resolve(standard.id, tuesday, table.copy(timeJson = periods),
            listOf(standard), emptyList()))
        assertNull(detail.at(tuesday.atTime(10, 50)).completedTotal)
        assertEquals(1, detail.at(tuesday.atTime(11, 40)).completedTotal)
    }

    @Test fun otherTableAndUnrelatedBlankGroupsCannotChangeCompletion() {
        val foreign = english.copy(id = 2803, tableId = table.id + 1, startTime = "", endTime = "")
        val now = tuesday.atTime(11, 0)
        val detail = checkNotNull(CourseDetailProgress.resolve(english.id, tuesday, table, listOf(english, foreign), emptyList()))
        assertEquals(1, detail.at(now).completedTotal)
        val legacy = english.copy(groupId = "")
        val unrelated = foreign.copy(tableId = table.id, groupId = "", day = 3)
        val legacyDetail = checkNotNull(CourseDetailProgress.resolve(legacy.id, tuesday, table, listOf(legacy, unrelated), emptyList()))
        assertEquals(1, legacyDetail.at(now).completedTotal)
    }

    @Test fun boundPeriodsDoNotUseLegacyTimesWhenTheSourceIsMissingOrDifferent() {
        val standard = english.copy(ownTime = false)
        val bound = table.copy(periodTableId = 22)
        val periodTable = PeriodTableEntity(id = 22, name = "Bound", timeJson =
            """[{"node":3,"start":"11:00","end":"11:45"}]""")
        fun resolve(period: PeriodTableEntity?) = checkNotNull(CourseDetailProgress.resolve(english.id, tuesday, bound,
            listOf(standard), emptyList(), period))
        assertNull(resolve(null).at(tuesday.atTime(12, 0)).completedTotal)
        assertNull(resolve(periodTable.copy(id = 23)).at(tuesday.atTime(12, 0)).completedTotal)
        assertNull(resolve(periodTable).at(tuesday.atTime(10, 45)).completedTotal)
        assertEquals(1, resolve(periodTable).at(tuesday.atTime(11, 45)).completedTotal)
    }
}
