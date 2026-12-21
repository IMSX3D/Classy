package com.imsx3d.classy.util

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DateUtilsTest {
    @Test fun beforeSemesterNeverProducesNegativeWeek() {
        assertEquals(1, DateUtils.currentWeek("2026-09-07", LocalDate.parse("2026-08-24")))
        assertEquals(DateUtils.SemesterStatus.BEFORE_START, DateUtils.semesterStatus("2026-09-07", 20, LocalDate.parse("2026-08-24")))
    }

    @Test fun detectsAfterSemester() {
        assertEquals(DateUtils.SemesterStatus.AFTER_END, DateUtils.semesterStatus("2026-09-07", 20, LocalDate.parse("2027-02-01")))
    }


    @Test fun semesterStartDayIsInRange() {
        assertEquals(DateUtils.SemesterStatus.IN_RANGE, DateUtils.semesterStatus("2026-09-07", 20, LocalDate.parse("2026-09-07")))
    }

    @Test fun lastDayOfMaxWeekIsStillInRange() {
        assertEquals(DateUtils.SemesterStatus.IN_RANGE, DateUtils.semesterStatus("2026-09-07", 20, LocalDate.parse("2027-01-24")))
    }

    @Test fun dayAfterMaxWeekIsAfterEnd() {
        assertEquals(DateUtils.SemesterStatus.AFTER_END, DateUtils.semesterStatus("2026-09-07", 20, LocalDate.parse("2027-01-25")))
    }

    @Test fun invalidStartDateFallsBackToInRange() {
        assertEquals(DateUtils.SemesterStatus.IN_RANGE, DateUtils.semesterStatus("garbage", 20, LocalDate.parse("2026-08-24")))
    }


    @Test fun afterEndWeekIsClampedForBrowsing() {
        assertEquals(20, DateUtils.currentWeek("2026-09-07", LocalDate.parse("2027-02-01")).coerceAtMost(20))
    }

    @Test fun firstDayIsWeekOne() {
        assertEquals(1, DateUtils.currentWeek("2026-09-07", LocalDate.parse("2026-09-07")))
    }

    @Test fun invalidStartFallbackIsWeekOne() {
        assertEquals(1, DateUtils.currentWeek("bad-date", LocalDate.parse("2026-08-24")))
    }

    @Test fun onlyTheConcreteDateIsTodayAcrossWeeks() {
        val today = LocalDate.parse("2026-09-19")
        val currentSaturday = DateUtils.dateOfWeek("2026-09-14", 1, 6)
        val nextSaturday = DateUtils.dateOfWeek("2026-09-14", 2, 6)

        assertEquals(true, DateUtils.isDateToday(currentSaturday, today))
        assertEquals(false, DateUtils.isDateToday(nextSaturday, today))
        assertEquals(false, DateUtils.isDateToday(DateUtils.dateOfWeek("2026-09-14", 1, 5), today))
    }
}


class DateUtilsMondayNormalizeTest {

    @Test fun normalizeTuesdayToItsMonday() {
        assertEquals(LocalDate.parse("2026-08-31"), DateUtils.mondayOf(LocalDate.parse("2026-09-01")))
    }

    @Test fun normalizeIsIdentityForMonday() {
        assertEquals(LocalDate.parse("2026-08-31"), DateUtils.mondayOf(LocalDate.parse("2026-08-31")))
    }

    @Test fun normalizeSundayToSameWeekMonday() {
        assertEquals(LocalDate.parse("2026-08-31"), DateUtils.mondayOf(LocalDate.parse("2026-09-06")))
    }

    @Test fun dateOfWeekNormalizesNonMondayStart() {
        assertEquals(LocalDate.parse("2026-08-31"), DateUtils.dateOfWeek("2026-09-01", 1, 1))
    }

    @Test fun dateOfWeekTuesdayFromNonMondayStart() {
        assertEquals(LocalDate.parse("2026-09-01"), DateUtils.dateOfWeek("2026-09-01", 1, 2))
    }

    @Test fun dateOfWeekSundayFromNonMondayStart() {
        assertEquals(LocalDate.parse("2026-09-06"), DateUtils.dateOfWeek("2026-09-01", 1, 7))
    }

    @Test fun dateOfWeekMondayStartUnchanged() {
        assertEquals(LocalDate.parse("2026-09-07"), DateUtils.dateOfWeek("2026-09-07", 1, 1))
        assertEquals(LocalDate.parse("2026-09-08"), DateUtils.dateOfWeek("2026-09-07", 1, 2))
        assertEquals(LocalDate.parse("2026-09-14"), DateUtils.dateOfWeek("2026-09-07", 2, 1))
    }

    @Test fun currentWeekTreatsNonMondayStartAsItsMonday() {
        assertEquals(1, DateUtils.currentWeek("2026-09-01", LocalDate.parse("2026-09-01")))
        assertEquals(1, DateUtils.currentWeek("2026-09-01", LocalDate.parse("2026-08-31")))
        assertEquals(2, DateUtils.currentWeek("2026-09-01", LocalDate.parse("2026-09-07")))
    }

    @Test fun normalizeStartDateString() {
        assertEquals("2026-08-31", DateUtils.normalizeStartDate("2026-09-01"))
        assertEquals("2026-08-31", DateUtils.normalizeStartDate("2026-09-06"))
        assertEquals("2026-08-31", DateUtils.normalizeStartDate("2026-08-31"))
    }

    @Test fun normalizeStartDateInvalidPassthrough() {
        assertEquals("garbage", DateUtils.normalizeStartDate("garbage"))
        assertEquals("", DateUtils.normalizeStartDate(""))
    }


    @Test fun semesterStatusTreatsNonMondayStartAsItsMonday() {
        assertEquals(
            DateUtils.SemesterStatus.IN_RANGE,
            DateUtils.semesterStatus("2026-09-01", 20, LocalDate.parse("2026-08-31"))
        )
    }

    @Test fun semesterStatusWeekOneSundayInRangeForNonMondayStart() {
        assertEquals(
            DateUtils.SemesterStatus.IN_RANGE,
            DateUtils.semesterStatus("2026-09-01", 20, LocalDate.parse("2026-09-06"))
        )
    }

    @Test fun semesterStatusAfterEndBoundaryUsesNormalizedStart() {
        assertEquals(
            DateUtils.SemesterStatus.AFTER_END,
            DateUtils.semesterStatus("2026-09-01", 1, LocalDate.parse("2026-09-07"))
        )
    }

    @Test fun semesterStatusMondayStartBehaviorUnchanged() {
        assertEquals(
            DateUtils.SemesterStatus.BEFORE_START,
            DateUtils.semesterStatus("2026-09-07", 20, LocalDate.parse("2026-09-06"))
        )
        assertEquals(
            DateUtils.SemesterStatus.IN_RANGE,
            DateUtils.semesterStatus("2026-09-07", 20, LocalDate.parse("2026-09-07"))
        )
        assertEquals(
            DateUtils.SemesterStatus.AFTER_END,
            DateUtils.semesterStatus("2026-09-07", 1, LocalDate.parse("2026-09-14"))
        )
    }

    @Test fun semesterStatusAgreesWithCurrentWeekOnNormalization() {
        for (day in listOf("2026-08-31", "2026-09-01", "2026-09-06")) {
            val today = LocalDate.parse(day)
            assertEquals(1, DateUtils.currentWeek("2026-09-01", today))
            assertEquals(
                "currentWeek(2026-09-01, $day)=1 但 semesterStatus 不在学期内 (D1 劈叉)",
                DateUtils.SemesterStatus.IN_RANGE,
                DateUtils.semesterStatus("2026-09-01", 20, today)
            )
        }
    }
}
