package com.imsx3d.classy.data.parser

import com.imsx3d.classy.util.TimeTableUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Ics28NeuPeriodsTest {

    private val ics: String by lazy {
        javaClass.getResourceAsStream("/neu-schedule-2026-2027-1.ics")
            ?.bufferedReader()?.use { it.readText() } ?: error("NEU fixture missing")
    }

    private fun parse() = ScheduleParser.parse(ics, defaultTableId = 1L).getOrThrow()

    @Test
    fun neuIcs_eventsSpanAtomicBlocks_notInflated() {
        val pr = parse()
        val expected = setOf(
            1 to 2,
            1 to 4,
            3 to 2,
            5 to 2,
            5 to 4,
            7 to 2,
            9 to 4
        )
        val actual = pr.courses.map { it.startNode to it.step }.toSet()
        assertTrue(
            "span set mismatch: missing=${expected - actual} unexpected=${actual - expected}",
            actual == expected
        )
    }

    @Test
    fun neuIcs_timetableIsCompleteMonotonicAndAnchored() {
        val pr = parse()
        val rows = TimeTableUtils.parseTimeSlotRows(pr.timeJson)

        assertEquals("nodesPerDay", 12, pr.nodesPerDay)
        assertEquals("timetable rows", (1..12).toList(), rows.map { it.node })

        for (i in 1 until rows.size) {
            assertTrue(
                "node ${rows[i].node} start ${rows[i].start} not after node ${rows[i - 1].node} start ${rows[i - 1].start}",
                rows[i - 1].start < rows[i].start
            )
        }
        rows.forEach { row ->
            assertTrue("node ${row.node} start>=end (${row.start}>=${row.end})", row.start < row.end)
        }

        val anchors = mapOf(
            1 to "08:00", 2 to "09:40",
            3 to "10:00", 4 to "11:40",
            5 to "14:00", 6 to "15:40",
            7 to "16:00", 8 to "17:40",
            9 to "18:30", 12 to "22:00"
        )
        anchors.forEach { (node, time) ->
            val row = rows.first { it.node == node }
            val actual = if (node in setOf(1, 3, 5, 7, 9)) row.start else row.end
            assertTrue("node $node expected $time got start=${row.start} end=${row.end}", actual == time)
        }
    }
}
