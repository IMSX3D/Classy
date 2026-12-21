package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.data.parser.ScheduleParser
import com.imsx3d.classy.util.TimeTableUtils
import org.junit.Assert.*
import org.junit.Test

class ImportConfirmationRoutineTest {
    @Test fun missingRoutineUsesNewTableDefaultsWithDistinctIncreasingPeriods() {
        val parsed = ScheduleParser.parse("""{"name":"Audit","courses":[{"name":"Calculus","day":1,"startNode":1,"step":2,"startWeek":1,"endWeek":16}]}""", 0).getOrThrow()
        assertEquals("", parsed.timeJson)
        val result = importConfirmationTimeJson("", parsed.timeJson, parsed.nodesPerDay)
        val rows = TimeTableUtils.parseTimeSlotRows(result)
        assertEquals(TimeTableUtils.parseTimeSlotRows(TimeTableUtils.DEFAULT_TIME_JSON), rows)
        assertEquals(rows.size, rows.map { it.start to it.end }.distinct().size)
        rows.zipWithNext().forEach { (a, b) ->
            assertTrue(a.start < a.end)
            assertTrue(a.end < b.start)
        }
        assertEquals("08:00", rows[0].start)
        assertEquals("08:55", rows[1].start)
    }

    @Test fun explicitRoutineRetainsExactPreFixMergeResult() {
        val incoming = """[{"node":1,"start":"07:50","end":"08:35"},{"node":2,"start":"08:45","end":"09:30"}]"""
        for (current in listOf("", TimeTableUtils.DEFAULT_TIME_JSON)) {
            assertEquals(TimeTableUtils.mergeMostComplete(current, incoming, 2),
                importConfirmationTimeJson(current, incoming, 2))
        }
    }
    private val customRoutine = """[{"node":1,"start":"07:10","end":"07:55"},{"node":2,"start":"08:05","end":"08:50"}]"""

    @Test fun importWithoutSourceRoutinePreservesCurrentRoutine() {
        assertEquals(TimeTableUtils.parseTimeSlotRows(customRoutine),
            TimeTableUtils.parseTimeSlotRows(importConfirmationTimeJson(customRoutine, "", 2)))
    }

    @Test fun mergeExtensionStopsBeforeMidnightAndPreservesEmptyTail() {
        val firstTen = TimeTableUtils.buildTimeJsonFromRows(TimeTableUtils.parseTimeSlotRows(TimeTableUtils.DEFAULT_TIME_JSON).take(10))
        val rows = TimeTableUtils.parseTimeSlotRows(TimeTableUtils.mergeMostComplete(firstTen, "", 18))
        assertEquals(18, rows.size)
        assertEquals("22:40", rows[12].start)
        assertEquals("23:25", rows[12].end)
        rows.drop(13).forEach { row ->
            assertEquals("", row.start)
            assertEquals("", row.end)
        }
        rows.take(13).forEach { row -> assertTrue(row.start < row.end) }
        assertEquals(rows, TimeTableUtils.parseTimeSlotRows(TimeTableUtils.buildTimeJsonFromRows(rows)))
        rows.take(13).zipWithNext().forEach { (a,b) -> assertTrue(a.end < b.start) }
        assertEquals(13, rows.take(13).map { it.start to it.end }.distinct().size)
    }
    @Test fun explicitlySavedLateRoutineIsNotMigrated() {
        val saved = """[{"node":14,"start":"23:35","end":"00:20"}]"""
        val row = TimeTableUtils.parseTimeSlotRows(saved).single()
        assertEquals("23:35", row.start)
        assertEquals("00:20", row.end)
    }
    @Test fun missingFieldsBeyondMidnightStayEmpty() {
        val rows = TimeTableUtils.parseTimeSlotRows((1..18).joinToString(prefix="[",postfix="]") { "{}" })
        assertEquals("22:40", rows[12].start)
        assertTrue(rows.drop(13).all { it.start.isEmpty() && it.end.isEmpty() })
    }
    @Test fun invalidJsonFallsBackToTwelveDistinctDefaultPeriods() {
        val rows = TimeTableUtils.parseTimeSlotRows("not json")
        assertEquals(TimeTableUtils.parseTimeSlotRows(TimeTableUtils.DEFAULT_TIME_JSON), rows)
        rows.zipWithNext().forEach { (a,b) -> assertTrue(a.end < b.start) }
    }
    @Test fun missingFieldsUseTwelveDistinctDefaultPeriods() {
        val rows = TimeTableUtils.parseTimeSlotRows((1..12).joinToString(prefix="[",postfix="]") { "{}" })
        assertEquals(TimeTableUtils.parseTimeSlotRows(TimeTableUtils.DEFAULT_TIME_JSON), rows)
        rows.zipWithNext().forEach { (a,b) -> assertTrue(a.end < b.start) }
    }
    @Test fun missingTimesFollowTheDeclaredPeriodRatherThanArrayPosition() {
        val rows = TimeTableUtils.parseTimeSlotRows("""[{"node":12},{"node":3}]""")
        assertEquals("21:45",rows[0].start)
        assertEquals("10:00",rows[1].start)
    }

}
