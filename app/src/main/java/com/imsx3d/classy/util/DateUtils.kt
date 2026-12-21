package com.imsx3d.classy.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

object DateUtils {

    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val isoWeekFields = WeekFields.of(DayOfWeek.MONDAY, 1)

    enum class SemesterStatus { BEFORE_START, IN_RANGE, AFTER_END }

    fun semesterStatus(startDate: String, maxWeek: Int, today: LocalDate = LocalDate.now()): SemesterStatus {
        return try {
            val start = mondayOf(LocalDate.parse(startDate, dateFormat))
            when {
                today.isBefore(start) -> SemesterStatus.BEFORE_START
                ChronoUnit.DAYS.between(start, today) / 7 + 1 > maxWeek -> SemesterStatus.AFTER_END
                else -> SemesterStatus.IN_RANGE
            }
        } catch (_: Exception) { SemesterStatus.IN_RANGE }
    }

    fun currentWeek(startDate: String, today: LocalDate = LocalDate.now()): Int {
        return try {
            val start = mondayOf(LocalDate.parse(startDate, dateFormat))
            val days = ChronoUnit.DAYS.between(start, today)
            maxOf(1, (days / 7).toInt() + 1)
        } catch (e: Exception) {
            1
        }
    }

    fun todayDayOfWeek(today: LocalDate = LocalDate.now()): Int {
        return today.dayOfWeek.value
    }

    fun mondayOf(date: LocalDate): LocalDate =
        date.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun normalizeStartDate(startDate: String): String =
        try {
            fullDate(mondayOf(LocalDate.parse(startDate, dateFormat)))
        } catch (_: Exception) {
            startDate
        }

    fun dateOfWeek(startDate: String, week: Int, dayOfWeek: Int): LocalDate {
        val start = mondayOf(LocalDate.parse(startDate, dateFormat))
        return start.plusWeeks((week - 1).toLong()).plusDays((dayOfWeek - 1).toLong())
    }

    fun dateOfWeekDay(ref: LocalDate, dayOfWeek: Int): LocalDate {
        val offset = dayOfWeek - ref.dayOfWeek.value
        return ref.plusDays(offset.toLong())
    }

    fun isDateToday(date: LocalDate, today: LocalDate = LocalDate.now()): Boolean = date == today

    fun isoWeekNumber(date: LocalDate): Int = date.get(isoWeekFields.weekOfWeekBasedYear())

    fun shortDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("MM-dd"))

    fun fullDate(date: LocalDate): String = date.format(dateFormat)

    fun chineseDay(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        7 -> "周日"
        else -> ""
    }

    fun localizedDay(dayOfWeek: Int, dayNames: Array<String>): String {
        val idx = dayOfWeek - 1
        return if (idx in dayNames.indices) dayNames[idx] else ""
    }

    fun localizedDay(dayOfWeek: Int, context: android.content.Context): String {
        val names = context.resources.getStringArray(com.imsx3d.classy.R.array.day_names)
        return localizedDay(dayOfWeek, names)
    }

    fun shortDateSlash(date: LocalDate): String =
        "${date.monthValue}/${date.dayOfMonth}"
}
