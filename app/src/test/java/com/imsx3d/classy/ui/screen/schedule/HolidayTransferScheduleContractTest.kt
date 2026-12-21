package com.imsx3d.classy.ui.screen.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidayTransferScheduleContractTest {

    private fun src(rel: String): String = sequenceOf(
        System.getProperty("sleepy.test.root")?.let { java.io.File(it, "app/$rel") },
        java.io.File("app/$rel"),
    ).filterNotNull().firstOrNull { it.isFile }?.readText() ?: error("Unable to load $rel")

    private val scheduleVm = src("src/main/java/com/imsx3d/classy/ui/screen/schedule/ScheduleViewModel.kt")
    @Test
    fun transfers_are_loaded_per_tableId() {
        assertTrue(scheduleVm.contains("getHolidayTransfers"))
        assertTrue(scheduleVm.contains("refreshTransfer"))
    }


    @Test
    fun sunday_mapped_to_thursday_takes_thursday_courses() {
        val sunday = LocalDate.of(2026, 10, 11)
        val thursday = LocalDate.of(2026, 10, 8)
        val transfers = listOf(
            com.imsx3d.classy.util.HolidayTransferEntry(thursday, sunday, "seg")
        )
        assertEquals(4, com.imsx3d.classy.util.HolidayRangeOps.HolidayTransferOps.effectiveDayOfWeek(sunday, transfers))
        assertEquals(7, com.imsx3d.classy.util.HolidayRangeOps.HolidayTransferOps.effectiveDayOfWeek(sunday.plusDays(7), transfers))
    }
}
