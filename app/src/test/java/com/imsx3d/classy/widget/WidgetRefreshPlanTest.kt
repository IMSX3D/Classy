package com.imsx3d.classy.widget

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

class WidgetRefreshPlanTest {
    private fun at(time: String) = LocalDateTime.parse("2026-11-08T$time")
    private val midnight = LocalDateTime.parse("2026-11-09T00:00")
    private fun row(start: String = "09:00", end: String = "10:00", grid: Boolean = false) =
        WidgetRefreshOccurrence(at(start), at(end), progress = grid)

    @Test fun noPreClassFifteenMinuteOrSixMinuteRefreshWithoutAVisibleChange() {
        val rows = listOf(row())
        assertEquals(at("10:00"), WidgetRefreshPlan.next(rows, at("08:44")))
        assertEquals(midnight, WidgetRefreshPlan.next(rows, at("10:00")))
        assertEquals(midnight, WidgetRefreshPlan.next(rows, at("10:06")))
    }
    @Test fun classStatusChangesOnlyAtStartAndEnd() {
        val rows = listOf(row().copy(showStart = true))
        assertEquals(at("09:00"), WidgetRefreshPlan.next(rows, at("08:59:59")))
        assertNull(WidgetRefreshPlan.nextProgress(rows, at("09:00")))
        assertEquals(at("10:00"), WidgetRefreshPlan.next(rows, at("09:00")))
        assertEquals(midnight, WidgetRefreshPlan.next(rows, at("10:00")))
    }
    @Test fun overlappingLessonsKeepIndividualEnds() {
        val rows = listOf(row(end = "10:00"), row(start = "09:30", end = "10:05"))
        assertEquals(at("10:00"), WidgetRefreshPlan.next(rows, at("09:59")))
        assertEquals(at("10:05"), WidgetRefreshPlan.next(rows, at("10:00")))
        assertEquals(midnight, WidgetRefreshPlan.next(rows, at("10:05")))
    }
    @Test fun subminuteEndIsARefreshBoundary() {
        val rows = listOf(row(end = "10:00:30"))
        assertEquals(at("10:00:30"), WidgetRefreshPlan.next(rows, at("10:00:29")))
        assertEquals(midnight, WidgetRefreshPlan.next(rows, at("10:00:30")))
    }
    @Test fun localMidnightRollsDateAndWeekEvenOnAnEmptyDay() {
        assertEquals(midnight, WidgetRefreshPlan.next(emptyList(), at("12:00")))
        assertEquals(midnight, WidgetRefreshPlan.next(listOf(row(start = "23:00", end = "23:55")), at("23:56")))
        assertEquals(midnight.plusDays(1), WidgetRefreshPlan.next(emptyList(), midnight))
    }
    @Test fun crossingLessonEndWhileLoadingTriggersCatchUpBeforeTheNextLessonEnd() {
        val rows = listOf(row(), row(start = "10:00", end = "11:00"))
        val snapshot = at("09:59:59")
        val afterLoad = at("10:00:01")
        var refreshes = 0
        fun arm(from: LocalDateTime, to: LocalDateTime) =
            WidgetRefreshPlan.nextAlarmAt(rows, from, to) { refreshes++ }
        assertEquals(at("10:00"), arm(snapshot, snapshot))
        assertEquals(0, refreshes)
        assertEquals(at("11:00"), arm(snapshot, afterLoad))
        assertEquals(1, refreshes)
        // A provider finishing its own update immediately reuses the same alarm.
        assertEquals(at("11:00"), arm(afterLoad, afterLoad))
        assertEquals(midnight, arm(at("11:00"), at("11:00")))
        assertEquals(1, refreshes)
    }

    @Test fun crossingMidnightWhileLoadingRefreshesBeforeArmingTheNewDay() {
        val afterLoad = midnight.plusSeconds(1)
        var refreshes = 0
        val fallback = WidgetRefreshPlan.nextAlarmAt(emptyList(), at("23:59:59"), afterLoad) { refreshes++ }
        assertEquals(1, refreshes)
        assertEquals(midnight.plusDays(1), fallback)
        val tomorrow = listOf(WidgetRefreshOccurrence(null, midnight.plusHours(10)))
        val next = WidgetRefreshPlan.nextAlarmAt(tomorrow, afterLoad, afterLoad) { refreshes++ }
        assertEquals(midnight.plusHours(10), next)
        assertEquals(1, refreshes)
    }

    @Test fun screenOnAfterMissedEndsRearmsAtTheNextEndWithoutReplayingStaleOnes() {
        val rows = listOf(row(), row(end = "10:05"), row(end = "11:00"))
        var refreshes = 0
        val next = WidgetRefreshPlan.nextAlarmAt(rows, at("10:06"), at("10:06:01")) { refreshes++ }
        assertEquals(at("11:00"), next)
        assertEquals(0, refreshes)
        val last = WidgetRefreshPlan.nextAlarmAt(rows, at("10:59:59"), at("11:00")) { refreshes++ }
        assertEquals(midnight, last)
        assertEquals(1, refreshes)
    }

    @Test fun gridProgressOnlyTicksDuringTheLesson() {
        val rows = listOf(row(grid = true))
        assertEquals(at("09:00"), WidgetRefreshPlan.next(rows, at("08:59")))
        assertEquals(at("09:01"), WidgetRefreshPlan.next(rows, at("09:00")))
        assertEquals(at("10:00"), WidgetRefreshPlan.next(rows, at("09:59:50")))
        assertEquals(LocalDateTime.parse("2026-11-09T00:00"), WidgetRefreshPlan.next(rows, at("10:00")))
    }
    @Test fun requeryAfterAClockMoveUsesStrictlyFutureBoundaries() {
        val rows = listOf(row())
        assertEquals(midnight, WidgetRefreshPlan.next(rows, at("10:07")))
        assertEquals(at("10:00"), WidgetRefreshPlan.next(rows, at("09:58")))
        assertEquals(LocalDateTime.parse("2026-11-09T00:00"), WidgetRefreshPlan.next(rows, at("12:00")))
    }
    @Test fun gridBreakWaitsForActualTeachingToResume() {
        val paused = row(grid = false).copy(resume = at("09:45"))
        assertEquals(at("09:45"), WidgetRefreshPlan.next(listOf(paused), at("09:40")))
    }
    @Test fun requestCodeCannotCollideWithNotificationOrFixtureCodes() {
        assertTrue(WidgetRefreshPlan.REQUEST_CODE in 0x5700_0000..0x5700_0fff)
        assertFalse(WidgetRefreshPlan.REQUEST_CODE in 1000..1999)
        assertFalse(WidgetRefreshPlan.REQUEST_CODE in 97600..97699)
        assertEquals(15L, WidgetRefreshPlan.FALLBACK_MINUTES)
        assertTrue(WidgetRefreshPlan.PROGRESS_REQUEST_CODE in 0x5700_0000..0x5700_ffff)
        assertNotEquals(WidgetRefreshPlan.REQUEST_CODE, WidgetRefreshPlan.PROGRESS_REQUEST_CODE)
    }

    @Test fun minuteProgressNeverReplacesTheRealWakeupBoundary() {
        val rows = listOf(row(grid = true))
        assertEquals(at("10:00"), WidgetRefreshPlan.nextBoundary(rows, at("09:00:30")))
        assertEquals(at("09:01"), WidgetRefreshPlan.nextProgress(rows, at("09:00:30")))
        assertEquals(at("09:00"), WidgetRefreshPlan.nextBoundary(rows, at("08:59")))
        assertNull(WidgetRefreshPlan.nextProgress(rows, at("08:59")))
        assertNull(WidgetRefreshPlan.nextProgress(rows, at("09:59:30")))
        assertNull(WidgetRefreshPlan.nextProgress(rows, at("10:00")))
    }

    @Test fun overlappingBoundaryWinsOverSameMinuteProgressAndBreaksHaveNoProgress() {
        val rows = listOf(row(grid = true), row(end = "09:31"))
        assertEquals(at("09:31"), WidgetRefreshPlan.nextBoundary(rows, at("09:30:10")))
        assertNull(WidgetRefreshPlan.nextProgress(rows, at("09:30:10")))
        val paused = row().copy(resume = at("09:45"))
        assertEquals(at("09:45"), WidgetRefreshPlan.nextBoundary(listOf(paused), at("09:40")))
        assertNull(WidgetRefreshPlan.nextProgress(listOf(paused), at("09:40")))
        assertNull(WidgetRefreshPlan.nextProgress(emptyList(), at("09:40")))
    }
}
