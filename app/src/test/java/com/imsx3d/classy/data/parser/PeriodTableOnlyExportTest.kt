package com.imsx3d.classy.data.parser

import com.imsx3d.classy.data.entity.PeriodTableEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodTableOnlyExportTest {

    private val timeJson = """
        [{"node":1,"start":"08:20","end":"09:05"},
         {"node":2,"start":"09:15","end":"10:00"},
         {"node":3,"start":"10:20","end":"11:05"}]
    """.trimIndent()

    private fun entity() = PeriodTableEntity(
        id = 7L, name = "春季作息", nodesPerDay = 3, timeJson = timeJson
    )


    @Test
    fun shareText_contains_magic_and_period_rows() {
        val text = SleepyNativeExporter.exportPeriodTableShareText(entity())
        assertTrue(text.contains("<<<CLASSY-BEGIN>>>"))
        assertTrue(text.contains("#classy-v1"))
        assertTrue(text.contains("P春季作息|7|3"))
        assertTrue(text.contains("Pn1|08:20|09:05"))
        assertTrue(text.contains("Pn3|10:20|11:05"))
        assertTrue(text.lines().none { it.startsWith("C") })
        assertTrue(text.lines().none { it.startsWith("T") })
    }

    @Test
    fun shareText_parses_back_to_pure_period_result() {
        val text = SleepyNativeExporter.exportPeriodTableShareText(entity())
        val r = ScheduleParser.parse(text, 1L).getOrThrow()
        assertEquals(0, r.courses.size)
        assertNotNull(r.periodTable)
        assertEquals("春季作息", r.periodTable!!.name)
        assertEquals(3, r.periodTable!!.nodesPerDay)
        val nodes = com.imsx3d.classy.util.TimeTableUtils.parseNodes(r.periodTable!!.timeJson)
        assertEquals(3, nodes.size)
        assertEquals("08:20", nodes[0].start.toString())
        assertEquals("11:05", nodes[2].end.toString())
    }

    @Test
    fun shareText_nd_preset_folds_to_pd() {
        val e = entity().copy(timeJson = com.imsx3d.classy.util.TimeTableUtils.DEFAULT_TIME_JSON)
        val text = SleepyNativeExporter.exportPeriodTableShareText(e)
        assertTrue(text.contains("Pd"))
    }


    @Test
    fun json_contains_name_nodes_time() {
        val json = SleepyNativeExporter.exportPeriodTableJson(entity())
        assertTrue(json.contains("\"name\""))
        assertTrue(json.contains("春季作息"))
        assertTrue(json.contains("\"nodesPerDay\""))
        assertTrue(json.contains("\"node\""))
        assertTrue(json.contains("\"startTime\""))
        assertTrue(json.contains("\"endTime\""))
    }

    @Test
    fun json_parses_back_to_pure_period_result() {
        val json = SleepyNativeExporter.exportPeriodTableJson(entity())
        val r = ScheduleParser.parse(json, 1L).getOrThrow()
        assertEquals(0, r.courses.size)
        assertNotNull(r.periodTable)
        assertEquals("春季作息", r.periodTable!!.name)
        assertEquals(3, r.periodTable!!.nodesPerDay)
        assertEquals(3, com.imsx3d.classy.util.TimeTableUtils.parseNodes(r.periodTable!!.timeJson).size)
    }


    @Test
    fun mixed_export_still_carries_courses() {
        val doc = "#sleepy-v1\nT表|2026-03-02|20|3\nP春季作息|7|3\nPn1|08:20|09:05\nPn2|09:15|10:00\nPn3|10:20|11:05\nC高数|2|1-2|1-16"
        val r = ScheduleParser.parse(doc, 1L).getOrThrow()
        assertEquals(1, r.courses.size)
        assertNotNull(r.periodTable)
    }

    @Test
    fun pure_period_without_time_rows_still_yields_null_period_table() {
        val doc = "#sleepy-v1\nP春季作息|7|3\n"
        val r = ScheduleParser.parse(doc, 1L).getOrThrow()
        assertNull(r.periodTable)
    }
}
