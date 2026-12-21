package com.imsx3d.classy.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PeriodTableBindConfirmRowsTest {

    private fun feedbackScheduleJson(): String =
        TimeTableUtils.buildTimeJsonFromRows(
            listOf(
                1 to "08:10", 2 to "08:55", 3 to "09:40", 4 to "10:35",
                5 to "11:20", 6 to "14:50", 7 to "15:35", 8 to "16:20",
                9 to "17:05", 10 to "19:00", 11 to "19:45", 12 to "20:30",
                13 to "21:15"
            ).map { (n, s) ->
                val (sH, sM) = s.split(":").let { it[0].toInt() to it[1].toInt() }
                val eM = sM + 40
                val eH = sH + (if (eM >= 60) 1 else 0)
                val eMin = eM % 60
                TimeTableUtils.TimeSlotRow(n, s, String.format("%02d:%02d", eH, eMin))
            }
        )

    private val feedbackJson = feedbackScheduleJson()
    private val table42 = 42L to feedbackJson
    private val tables = listOf(table42)

    @Test
    fun bind_existing_table_hydrates_manual_blank_rows_with_table_times() {
        val manualBlank = (1..13).map { TimeTableUtils.TimeSlotRow(it, "", "") }
        val effective = TimeTableUtils.effectiveRowsForConfirm(manualBlank, bindId = 42L, tables = tables)
        assertEquals("绑表时 rows 必须来自该表, 与手动 rows 全空无关", 13, effective.size)
        assertEquals("第1节必须是表的时间 08:10, 不能再是空串(否则又误报)", "08:10", effective[0].start)
        assertEquals("08:50", effective[0].end)
        assertEquals("第13节时间必须到位", "21:15", effective[12].start)
        assertEquals("21:55", effective[12].end)
    }

    @Test
    fun bind_null_returns_manual_rows_unchanged() {
        val manual = listOf(TimeTableUtils.TimeSlotRow(1, "09:00", "09:45"))
        val effective = TimeTableUtils.effectiveRowsForConfirm(manual, bindId = null, tables = tables)
        assertSame("null = 走本表内置, manual rows 原样穿透", manual, effective)
    }

    @Test
    fun bind_minus_one_synthetic_uses_manual_rows() {
        val manual = listOf(TimeTableUtils.TimeSlotRow(1, "09:00", "09:45"))
        val effective = TimeTableUtils.effectiveRowsForConfirm(manual, bindId = -1L, tables = tables)
        assertSame("-1 = 自动建表, manual rows 落库即建", manual, effective)
    }

    @Test
    fun bind_existing_table_not_in_list_falls_back_to_manual() {
        val manual = listOf(TimeTableUtils.TimeSlotRow(1, "09:00", "09:45"))
        val effective = TimeTableUtils.effectiveRowsForConfirm(manual, bindId = 999L, tables = tables)
        assertSame("找不到表 = 兜底 manual, 不抛", manual, effective)
    }
}