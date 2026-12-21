package com.imsx3d.classy.util

import android.content.Context
import java.time.LocalDate

data class ScheduleHolidaySnapshot(
    val holidays: Set<LocalDate> = emptySet(),
    val workdays: Set<LocalDate> = emptySet(),
    val greyHoliday: Boolean = true,
    val greyWeekend: Boolean = true,
    val ignoreWorkday: Boolean = true,
    val names: Map<LocalDate, String> = emptyMap(),
) {
    fun marker(date: LocalDate): String? = when (date) {
        in workdays -> "补"
        in holidays -> "休"
        else -> null
    }

    fun grey(date: LocalDate, transfers: List<HolidayTransferEntry>): Boolean =
        HolidayManager.decideGrey(date, holidays, workdays, greyHoliday, greyWeekend,
            ignoreWorkday, transfers.any { it.targetDate == date })

    fun courseHolidays(transfers: List<HolidayTransferEntry>): Set<LocalDate> =
        holidays - workdays - transfers.map { it.targetDate }.toSet()

    companion object {
        fun load(context: Context, startDate: String, maxWeek: Int): ScheduleHolidaySnapshot {
            val start = runCatching { LocalDate.parse(startDate) }.getOrElse { LocalDate.now() }
            val end = start.plusWeeks(maxWeek.coerceIn(1, 100).toLong())
            val entries = (start.year..end.year).flatMap { HolidayManager.cachedYearEntries(context, it) }
            val merged = HolidayRangeOps.mergeSegments(entries, AppPrefs.getHolidayRanges(context))
            val (holidays, workdays) = HolidayRangeOps.toSets(merged.active)
            return ScheduleHolidaySnapshot(holidays, workdays,
                AppPrefs.isHolidayGreyHoliday(context), AppPrefs.isHolidayGreyWeekend(context),
                AppPrefs.isHolidayIgnoreWorkday(context), merged.active.flatMap { range ->
                    generateSequence(range.startDate) { it.plusDays(1) }.takeWhile { it <= range.endDate }
                        .map { it to range.name }.toList()
                }.toMap())
        }
    }
}
