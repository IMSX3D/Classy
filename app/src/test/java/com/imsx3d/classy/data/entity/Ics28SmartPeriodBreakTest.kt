package com.imsx3d.classy.data.entity

import com.imsx3d.classy.util.TimeTableUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class Ics28SmartPeriodBreakTest {

    private val withBreak = SmartPeriodConfig(
        breaks = listOf(BreakOption(minutes = 20)),
        transitionAssignments = List(11) { i -> if (i == 1) 0 else null }
    )

    @Test
    fun baseDerive_isContinuousFortyFiveMinPeriods() {
        val rows = SmartPeriodConfig().derive()
        assertEquals(12, rows.size)
        assertEquals("08:00" to "08:45", rows[0].start to rows[0].end)
        assertEquals("08:45" to "09:30", rows[1].start to rows[1].end)
        assertEquals("09:30" to "10:15", rows[2].start to rows[2].end)
        assertEquals("16:15" to "17:00", rows.last().start to rows.last().end)
    }

    @Test
    fun addingBreak_shiftsOnlyRowsAfterTheBreak() {
        val base = SmartPeriodConfig().derive()
        val rows = withBreak.derive()

        assertEquals(base[0].start to base[0].end, rows[0].start to rows[0].end)
        assertEquals(base[1].start to base[1].end, rows[1].start to rows[1].end)
        assertEquals("09:50" to "10:35", rows[2].start to rows[2].end)
        assertEquals("17:20", rows.last().end)
    }

    @Test
    fun derivedRows_roundTripThroughTimeJson_lossless() {
        val expected = withBreak.derive()
        val json = TimeTableUtils.buildTimeJsonFromRows(expected)
        val rows = TimeTableUtils.parseTimeSlotRows(json)
        assertEquals(expected.map { Triple(it.node, it.start, it.end) }, rows.map { Triple(it.node, it.start, it.end) })
    }
}
