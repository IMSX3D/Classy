package com.imsx3d.classy.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidayGreyTransferTest {

    private val nationalDay = LocalDate.of(2026, 10, 1)
    private val workday = LocalDate.of(2026, 10, 10)

    private val holidays = setOf(nationalDay, LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 3))
    private val workdays = setOf(workday)

    @Test
    fun mapped_source_date_never_greys_even_if_holiday() {
        val transfers = listOf(HolidayTransferEntry(nationalDay, LocalDate.of(2026, 10, 8), "seg"))
        val ops = HolidayRangeOps.HolidayTransferOps
        val isMapped = { d: LocalDate -> ops.transferFor(d, transfers) != null }
        assertFalse(
            HolidayManager.decideGrey(
                date = nationalDay,
                holidays = holidays,
                workdays = workdays,
                greyHoliday = true,
                greyWeekend = true,
                ignoreWorkday = true,
                dateHasTransfer = isMapped(nationalDay)
            )
        )
    }

    @Test
    fun unmapped_holiday_still_greys() {
        val transfers = listOf(HolidayTransferEntry(nationalDay, LocalDate.of(2026, 10, 8), "seg"))
        val ops = HolidayRangeOps.HolidayTransferOps
        val isMapped = { d: LocalDate -> ops.transferFor(d, transfers) != null }
        assertTrue(
            HolidayManager.decideGrey(
                date = LocalDate.of(2026, 10, 2),
                holidays = holidays,
                workdays = workdays,
                greyHoliday = true,
                greyWeekend = true,
                ignoreWorkday = true,
                dateHasTransfer = isMapped(LocalDate.of(2026, 10, 2))
            )
        )
    }

    @Test
    fun empty_transfers_keeps_legacy_grey_behavior() {
        val legacy = HolidayManager.decideGrey(
            date = nationalDay, holidays = holidays, workdays = workdays,
            greyHoliday = true, greyWeekend = true, ignoreWorkday = true
        )
        val withFlag = HolidayManager.decideGrey(
            date = nationalDay, holidays = holidays, workdays = workdays,
            greyHoliday = true, greyWeekend = true, ignoreWorkday = true,
            dateHasTransfer = false
        )
        assertTrue(legacy)
        assertTrue(legacy == withFlag)
    }
}
