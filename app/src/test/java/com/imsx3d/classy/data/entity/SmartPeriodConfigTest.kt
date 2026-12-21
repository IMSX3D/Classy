package com.imsx3d.classy.data.entity

import org.junit.Assert.assertEquals
import org.junit.Test

class SmartPeriodConfigTest {

    @Test
    fun `derive - default 0 minute breaks (consecutive)`() {
        val cfg = SmartPeriodConfig(
            startTime = "08:00",
            periodMinutes = 1,
            totalPeriods = 5,
            breaks = emptyList(),
            transitionAssignments = emptyList()
        )
        val rows = cfg.derive()
        assertEquals(5, rows.size)
        assertEquals("08:00", rows[0].start)
        assertEquals("08:01", rows[0].end)
        assertEquals("08:01", rows[1].start)
        assertEquals("08:05", rows[4].end)
    }

    @Test
    fun `derive - one small break per transition`() {
        val cfg = SmartPeriodConfig(
            startTime = "08:00",
            periodMinutes = 1,
            totalPeriods = 5,
            breaks = listOf(BreakOption(1, isLong = false)),
            transitionAssignments = listOf(0, 0, 0, 0)
        )
        val rows = cfg.derive()
        assertEquals(5, rows.size)
        assertEquals("08:00", rows[0].start)
        assertEquals("08:01", rows[0].end)
        assertEquals("08:02", rows[1].start)
        assertEquals("08:03", rows[1].end)
        assertEquals("08:04", rows[2].start)
        assertEquals("08:09", rows[4].end)
    }

    @Test
    fun `derive - HEU real example 5 breaks`() {
        val cfg = SmartPeriodConfig(
            startTime = "08:00",
            periodMinutes = 45,
            totalPeriods = 5,
            breaks = listOf(
                BreakOption(10, isLong = false),
                BreakOption(15, isLong = true),
                BreakOption(65, isLong = true),
            ),
            transitionAssignments = listOf(0, 1, 0, 1, null)
        )
        val rows = cfg.derive()
        assertEquals(5, rows.size)
        assertEquals("08:00", rows[0].start)
        assertEquals("08:45", rows[0].end)
        assertEquals("08:55", rows[1].start)
        assertEquals("09:40", rows[1].end)
        assertEquals("09:55", rows[2].start)
        assertEquals("10:40", rows[2].end)
        assertEquals("10:50", rows[3].start)
        assertEquals("11:35", rows[3].end)
        assertEquals("11:50", rows[4].start)
        assertEquals("12:35", rows[4].end)
    }

    @Test
    fun `effectiveAssignments - null positions default to 0 minute`() {
        val cfg = SmartPeriodConfig(
            startTime = "08:00",
            periodMinutes = 45,
            totalPeriods = 5,
            breaks = listOf(BreakOption(10)),
            transitionAssignments = listOf(null, 0, null, null)
        )
        val assigns = cfg.effectiveAssignments()
        assertEquals(4, assigns.size)
        assertEquals(null, assigns[0])
        assertEquals(0, assigns[1])
        assertEquals(null, assigns[2])
        assertEquals(null, assigns[3])
    }

    @Test
    fun `effectiveAssignments - invalid index fallback to null`() {
        val cfg = SmartPeriodConfig(
            startTime = "08:00",
            periodMinutes = 45,
            totalPeriods = 5,
            breaks = listOf(BreakOption(10)),
            transitionAssignments = listOf(5, 0, -1, 99)
        )
        val assigns = cfg.effectiveAssignments()
        assertEquals(null, assigns[0])
        assertEquals(0, assigns[1])
        assertEquals(null, assigns[2])
        assertEquals(null, assigns[3])
    }

    @Test
    fun `effectiveTransitionMinutes - mixed breaks`() {
        val cfg = SmartPeriodConfig(
            startTime = "08:00",
            periodMinutes = 45,
            totalPeriods = 5,
            breaks = listOf(
                BreakOption(10, false),
                BreakOption(15, true)
            ),
            transitionAssignments = listOf(0, 1, null, 0)
        )
        val mins = cfg.effectiveTransitionMinutes()
        assertEquals(listOf(10, 15, 0, 10), mins)
    }

    @Test
    fun `old JSON defaults new duration fields`() {
        val cfg = kotlinx.serialization.json.Json.decodeFromString<SmartPeriodConfig>(
            """{"startTime":"08:00","periodMinutes":45,"totalPeriods":2,"breaks":[],"transitionAssignments":[]}"""
        )

        assertEquals(emptyList<DurationOption>(), cfg.durations)
        assertEquals(emptyList<Int?>(), cfg.periodAssignments)
        assertEquals(listOf("08:00" to "08:45", "08:45" to "09:30"), cfg.derive().map { it.start to it.end })
    }

    @Test
    fun `derive - mixed primary and assigned durations`() {
        val cfg = SmartPeriodConfig(
            startTime = "08:00",
            periodMinutes = 45,
            totalPeriods = 3,
            durations = listOf(DurationOption(30, isLong = false)),
            periodAssignments = listOf(null, 0, null)
        )

        assertEquals(listOf("08:00" to "08:45", "08:45" to "09:15", "09:15" to "10:00"), cfg.derive().map { it.start to it.end })
        assertEquals(listOf(45, 30, 45), cfg.effectivePeriodMinutes())
    }

    @Test
    fun `invalid duration assignment falls back to primary duration`() {
        val cfg = SmartPeriodConfig(
            periodMinutes = 45,
            totalPeriods = 3,
            durations = listOf(DurationOption(30)),
            periodAssignments = listOf(5, -1, null, 0)
        )

        assertEquals(listOf(null, null, null), cfg.effectivePeriodAssignments())
        assertEquals(listOf(45, 45, 45), cfg.effectivePeriodMinutes())
    }

    @Test
    fun `deleting duration group remaps later assignments`() {
        val assignments = listOf<Int?>(0, 2, 1, null)

        assertEquals(listOf<Int?>(0, 1, null, null), remapDurationAssignmentsAfterDeletion(assignments, deletedIndex = 1))
    }

    @Test
    fun `duration option display label uses custom or length-aware default`() {
        assertEquals("午休", DurationOption(60, isLong = true, label = "午休").displayLabel(2))
        assertEquals("短课时 30 分钟", DurationOption(30).displayLabel(0))
        assertEquals("长课时 45 分钟", DurationOption(45, isLong = true).displayLabel(1))
    }

    @Test
    fun `total periods minimum 1`() {
        val cfg = SmartPeriodConfig(totalPeriods = 1)
        val rows = cfg.derive()
        assertEquals(1, rows.size)
    }
}