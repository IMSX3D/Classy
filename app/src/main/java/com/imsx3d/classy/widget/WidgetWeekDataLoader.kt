package com.imsx3d.classy.widget

import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.WeekDisplayContext
import com.imsx3d.classy.util.WeekDisplayResolver
import java.time.LocalDateTime

internal data class WidgetWeekSource(
    val table: TimeTableEntity,
    val courses: List<CourseEntity>,
    val display: WeekDisplayContext,
    val transfers: List<com.imsx3d.classy.util.HolidayTransferEntry> = emptyList()
) {
    fun coursesFor(dayOfWeek: Int, week: Int = display.targetWeek): List<CourseEntity> =
        courses.asSequence()
            .filter { it.day == dayOfWeek && it.inWeek(week) }
            .sortedBy { it.startNode }
            .toList()

    fun coursesOn(date: java.time.LocalDate): List<CourseEntity> =
        com.imsx3d.classy.util.CourseDateResolver.coursesOn(date, table.startDate, table.maxWeek, courses, transfers)

    fun dateFor(dayOfWeek: Int): java.time.LocalDate =
        DateUtils.dateOfWeek(table.startDate, display.targetWeek, dayOfWeek)

    fun resolvedToday(now: java.time.LocalDate = java.time.LocalDate.now()): java.time.LocalDate =
        if (display.status == com.imsx3d.classy.util.WeekDisplayStatus.NEAREST_BUSY_DAY)
            display.targetDate
        else now
}

internal object WidgetWeekDataLoader {
    suspend fun resolve(appWidgetId: Int, now: LocalDateTime = LocalDateTime.now()): WidgetWeekSource? {
        val app = SleepyApp.get()
        val repo = app.repository
        val table = WidgetTableResolver.resolveBoundTable(appWidgetId)
            ?: WidgetTableResolver.resolveCurrentTable()
            ?: return null
        val courses = repo.getCourses(table.id)
        val display = WeekDisplayResolver.resolve(
            startDate = table.startDate,
            maxWeek = table.maxWeek,
            now = now,
            courses = courses,
            timeJson = table.timeJson,
            enabled = AppPrefs.isNearestBusyDay(app),
            transfers = AppPrefs.getHolidayTransfers(app, table.id)
        )
        return WidgetWeekSource(table, courses, display, AppPrefs.getHolidayTransfers(app, table.id))
    }
}