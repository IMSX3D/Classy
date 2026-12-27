package com.imsx3d.classy.widget

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.HolidayEntry
import com.imsx3d.classy.util.HolidayManager
import com.imsx3d.classy.util.HolidayRange
import com.imsx3d.classy.util.HolidayRangeOps
import com.imsx3d.classy.util.LocaleHelper
import java.time.LocalDate

internal fun widgetCopyContext(context: Context): Context {
    val locale = LocaleHelper.getLocale(AppPrefs.getLanguage(context))
    val configuration = Configuration(context.resources.configuration).apply {
        setLocales(LocaleList(locale))
    }
    return context.createConfigurationContext(configuration)
}

internal fun widgetWeekdayText(context: Context, date: LocalDate): String =
    DateUtils.localizedDay(date.dayOfWeek.value, context)

internal fun widgetTodayHeaderText(context: Context, date: LocalDate, holidayName: String?): String {
    val day = "${widgetWeekdayText(context, date)} ${DateUtils.shortDateSlash(date)}"
    val holiday = holidayName?.takeIf(String::isNotBlank) ?: return day
    val holidayLabel = if (context.resources.configuration.locales[0].language == "zh") holiday
        else context.getString(R.string.holiday_type_holiday)
    return "$day · $holidayLabel"
}

internal fun widgetTwoDayTitle(context: Context, date: LocalDate, referenceDate: LocalDate, includeDate: Boolean): String {
    val label = when (date) {
        referenceDate -> context.getString(R.string.widget_day_today)
        referenceDate.plusDays(1) -> context.getString(R.string.widget_day_tomorrow)
        else -> widgetWeekdayText(context, date)
    }
    return if (includeDate) "$label · ${DateUtils.shortDateSlash(date)}" else label
}

internal fun widgetEmptyDayText(context: Context, completedCount: Int, isToday: Boolean = false): String =
    context.getString(when {
        completedCount > 0 -> R.string.completed_courses_all_done
        isToday -> R.string.widget_today_empty
        else -> R.string.widget_day_empty
    })

internal fun widgetRowTimeText(context: Context, startPeriod: Int, endPeriod: Int, clock: String?, compact: Boolean): String {
    if (compact && !clock.isNullOrBlank()) return clock
    val period = if (startPeriod == endPeriod) {
        context.getString(R.string.widget_period_single, startPeriod)
    } else {
        context.getString(R.string.widget_period_range, startPeriod, endPeriod)
    }
    return if (clock.isNullOrBlank()) period else "$period · $clock"
}

internal fun widgetCourseCountText(context: Context, count: Int): String =
    context.resources.getQuantityString(R.plurals.widget_course_count, count, count)

internal data class WeekGridDateCopy(
    val dayLabel: String,
    val date: String,
    val dateDescription: String? = null,
)

internal data class WeekGridHoliday(val isWorkday: Boolean, val name: String?, val isUserNamed: Boolean)

internal fun weekGridHolidays(
    dates: Collection<LocalDate>,
    published: List<HolidayEntry>,
    overrides: List<HolidayRange>,
): Map<LocalDate, WeekGridHoliday> {
    if (dates.isEmpty() || (published.isEmpty() && overrides.isEmpty())) return emptyMap()
    val active = HolidayRangeOps.mergeSegments(published, overrides).active
    val namesFromUser = overrides.mapTo(mutableSetOf(), HolidayRange::id)
    return buildMap {
        for (date in dates) {
            val matching = active.filter { date in it.startDate..it.endDate }
            val workday = matching.any { it.type == HolidayManager.TYPE_TRANSFER_WORKDAY }
            val holiday = matching.lastOrNull { it.id in namesFromUser && it.type == HolidayManager.TYPE_PUBLIC_HOLIDAY }
                ?: matching.lastOrNull { it.type == HolidayManager.TYPE_PUBLIC_HOLIDAY }
            if (workday || holiday != null) {
                put(date, WeekGridHoliday(workday, holiday?.name, holiday != null && holiday.id in namesFromUser))
            }
        }
    }
}

internal fun widgetWeekGridDateCopy(context: Context, dayOfWeek: Int, date: LocalDate?, holiday: WeekGridHoliday?): WeekGridDateCopy {
    val weekday = DateUtils.localizedDay(dayOfWeek, context)
    if (date == null) return WeekGridDateCopy(weekday, "")
    val dayNumber = date.dayOfMonth
    if (holiday == null) return WeekGridDateCopy(weekday, dayNumber.toString())
    val chinese = context.resources.configuration.locales[0].language == "zh"
    val name = holiday.name?.takeIf { it.isNotBlank() && (holiday.isUserNamed || chinese) }
    val type = context.getString(if (holiday.isWorkday) R.string.holiday_type_workday else R.string.holiday_type_holiday)
    val description = "$weekday · ${DateUtils.shortDateSlash(date)} · $type"
    val label = if (chinese) {
        if (holiday.isWorkday) weekday else name ?: weekday
    } else {
        val labelRes = if (holiday.isWorkday) R.string.widget_week_grid_workday_short else R.string.widget_week_grid_holiday_short
        if (holiday.isWorkday) context.getString(labelRes) else name ?: context.getString(labelRes)
    }
    val dateRes = if (holiday.isWorkday) R.string.widget_week_grid_workday_date else R.string.widget_week_grid_holiday_date
    return WeekGridDateCopy(label, context.getString(dateRes, dayNumber), description)
}

internal fun widgetWeekGridStatusText(context: Context, hasTable: Boolean, status: DateUtils.SemesterStatus, isEmpty: Boolean): String {
    if (!hasTable) return if (isEmpty) context.getString(R.string.widget_create_schedule) else ""
    return when (status) {
        DateUtils.SemesterStatus.BEFORE_START -> context.getString(R.string.semester_not_started)
        DateUtils.SemesterStatus.AFTER_END -> context.getString(R.string.semester_ended)
        DateUtils.SemesterStatus.IN_RANGE -> if (isEmpty) context.getString(R.string.widget_week_grid_empty) else ""
    }
}

internal object WidgetReadTime {
    private fun store(context: Context) = context.getSharedPreferences("widget_local_reads", Context.MODE_PRIVATE)

    fun record(context: Context, id: Int) {
        store(context).edit().putLong(id.toString(), System.currentTimeMillis()).apply()
    }

    fun clear(context: Context, id: Int) {
        store(context).edit().remove(id.toString()).apply()
    }

    fun shortFailure(context: Context, id: Int): String {
        val read = store(context).getLong(id.toString(), 0)
        if (read !in 1..System.currentTimeMillis()) return context.getString(R.string.widget_retry_short)
        val last = java.time.Instant.ofEpochMilli(read).atZone(java.time.ZoneId.systemDefault())
        val today = LocalDate.now()
        val pattern = when {
            last.toLocalDate() == today -> "HH:mm"
            last.year == today.year -> "M/d HH:mm"
            else -> "yyyy/M/d HH:mm"
        }
        val stamp = last.format(java.time.format.DateTimeFormatter.ofPattern(pattern, context.resources.configuration.locales[0]))
        return context.getString(R.string.widget_last_short, stamp)
    }

    fun cardFailure(context: Context, id: Int): String {
        return context.getString(R.string.widget_read_error_short) + "\n" + shortFailure(context, id)
    }

    fun failure(context: Context, id: Int): String {
        val read = store(context).getLong(id.toString(), 0)
        if (read !in 1..System.currentTimeMillis()) return context.getString(R.string.settings_widget_refresh_error)
        val stamp = android.text.format.DateUtils.formatDateTime(context, read,
            android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_SHOW_TIME or
                android.text.format.DateUtils.FORMAT_ABBREV_MONTH)
        return context.getString(R.string.widget_failed_last_read, stamp)
    }
}
