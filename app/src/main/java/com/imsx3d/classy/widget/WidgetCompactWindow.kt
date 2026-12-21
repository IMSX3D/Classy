package com.imsx3d.classy.widget

import com.imsx3d.classy.data.repository.ScheduleRepository
import com.imsx3d.classy.util.DateUtils
import java.time.LocalDate

internal object WidgetCompactWindow {

    suspend fun build(
        repo: ScheduleRepository,
        tableId: Long,
        timeJson: String,
        startDate: String,
        maxWeek: Int,
        today: LocalDate,
        todayFirst: Boolean,
        displayWeek: Int? = null,
        targetDate: LocalDate? = null,
    ): List<DayData> {
        val dates = if (targetDate != null) {
            WidgetCompactWindowCore.dates(today, targetDate, todayFirst)
        } else if (displayWeek != null) {
            (1..3).map { day -> DateUtils.dateOfWeek(startDate, displayWeek, day) }
        } else {
            WidgetCompactWindowCore.dates(today, null, todayFirst)
        }
        val courses = repo.getCourses(tableId)
        val transfers = com.imsx3d.classy.util.AppPrefs.getHolidayTransfers(com.imsx3d.classy.SleepyApp.get(), tableId)
        return dates.map { effectiveDate ->
            val dow = effectiveDate.dayOfWeek.value
            val visible = com.imsx3d.classy.util.CourseDateResolver.coursesOn(
                effectiveDate, startDate, maxWeek, courses, transfers
            )
            DayData(date = effectiveDate, dayOfWeek = dow, courses = visible, timeJson = timeJson)
        }
    }
}
