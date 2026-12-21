package com.imsx3d.classy.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodTableRoundTripTest {

    private val timeJson = """
        [{"node":1,"start":"08:20","end":"09:05"},
         {"node":2,"start":"09:15","end":"10:00"}]
    """.trimIndent()

    private fun exported(withPeriodTable: Boolean): String {
        val pt = if (withPeriodTable) SleepyNativeExporter.PeriodTableExport(
            id = 5L, name = "春季作息", nodesPerDay = 2, timeJson = timeJson
        ) else null
        return SleepyNativeExporter.exportFile(
            tableName = "2026 春季课表",
            startDate = "2026-02-23",
            maxWeek = 18,
            nodesPerDay = 2,
            timeJson = timeJson,
            courses = emptyList(),
            periodTable = pt
        )
    }

    @Test
    fun export_with_period_table_parses_back_losslessly() {
        val exported = exported(withPeriodTable = true)
        val result = ScheduleParser.parse(exported, defaultTableId = 999L)
        assertTrue("Parse should succeed, got: ${result.exceptionOrNull()}", result.isSuccess)
        val parsed = result.getOrThrow()

        val pt = parsed.periodTable
        assertNotNull("P 区块必须解析出来", pt)
        assertEquals(5L, pt!!.sourceId)
        assertEquals("春季作息", pt.name)
        assertEquals(2, pt.nodesPerDay)
        val rows = com.imsx3d.classy.util.TimeTableUtils.parseTimeSlotRows(pt.timeJson)
        assertEquals(2, rows.size)
        assertEquals("08:20", rows[0].start)
        assertEquals("09:05", rows[0].end)
        assertEquals("09:15", rows[1].start)
        assertEquals("10:00", rows[1].end)
    }

    @Test
    fun compat_timejson_always_present_for_old_versions() {
        val exported = exported(withPeriodTable = true)
        val result = ScheduleParser.parse(exported, defaultTableId = 999L)
        val parsed = result.getOrThrow()
        val rows = com.imsx3d.classy.util.TimeTableUtils.parseTimeSlotRows(parsed.timeJson)
        assertEquals("兼容列 N 行不得因 P 区块缺失", 2, rows.size)
        assertEquals("08:20", rows[0].start)
    }

    @Test
    fun export_without_period_table_yields_null_period_table() {
        val exported = exported(withPeriodTable = false)
        val result = ScheduleParser.parse(exported, defaultTableId = 999L)
        assertTrue(result.isSuccess)
        assertNull(result.getOrThrow().periodTable)
    }

    @Test
    fun crc_check_passes_with_period_table_block() {
        val exported = exported(withPeriodTable = true)
        val result = ScheduleParser.parse(exported, defaultTableId = 999L)
        val parsed = result.getOrThrow()
        assertTrue(
            "P 区块不得破坏 crc 校验: warnings=${parsed.warnings}",
            parsed.warnings.none { it.contains("校验") }
        )
    }

    @Test
    fun share_text_form_round_trips_period_table() {
        val exported = SleepyNativeExporter.exportShareText(
            tableName = "分享课表",
            startDate = "2026-02-23",
            maxWeek = 16,
            nodesPerDay = 2,
            timeJson = timeJson,
            courses = emptyList(),
            periodTable = SleepyNativeExporter.PeriodTableExport(
                id = 9L, name = "考试周作息", nodesPerDay = 2, timeJson = timeJson
            )
        )
        val result = ScheduleParser.parse(exported, defaultTableId = 999L)
        assertTrue(result.isSuccess)
        val pt = result.getOrThrow().periodTable
        assertNotNull(pt)
        assertEquals(9L, pt!!.sourceId)
        assertEquals("考试周作息", pt.name)
    }

    @Test
    fun nd_preset_period_table_exports_as_pd_and_expands_back() {
        val exported = SleepyNativeExporter.exportFile(
            tableName = "ND表",
            startDate = "2026-02-23",
            maxWeek = 16,
            nodesPerDay = 12,
            timeJson = com.imsx3d.classy.util.TimeTableUtils.DEFAULT_TIME_JSON,
            courses = emptyList(),
            periodTable = SleepyNativeExporter.PeriodTableExport(
                id = 3L, name = "默认作息", nodesPerDay = 12,
                timeJson = com.imsx3d.classy.util.TimeTableUtils.DEFAULT_TIME_JSON
            )
        )
        assertTrue("Pd 行必须出现", exported.contains("Pd"))
        val result = ScheduleParser.parse(exported, defaultTableId = 999L)
        assertTrue(result.isSuccess)
        val pt = result.getOrThrow().periodTable
        assertNotNull(pt)
        val rows = com.imsx3d.classy.util.TimeTableUtils.parseTimeSlotRows(pt!!.timeJson)
        assertEquals(12, rows.size)
        assertEquals("08:00", rows[0].start)
        assertEquals("22:30", rows[11].end)
    }
}
