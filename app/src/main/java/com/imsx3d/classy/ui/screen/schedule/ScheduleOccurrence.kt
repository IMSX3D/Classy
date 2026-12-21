package com.imsx3d.classy.ui.screen.schedule

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.util.CourseDateResolver
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.HolidayTransferEntry
import com.imsx3d.classy.util.SemesterTimetable
import java.time.LocalDate

internal data class ScheduleOccurrence(
    val tableId: Long,
    val rowId: Long,
    val date: LocalDate,
    val teachingDate: LocalDate,
) {
    companion object {
        fun fromPage(
            table: TimeTableEntity,
            week: Int,
            displayed: CourseEntity,
            transfers: List<HolidayTransferEntry>,
        ): ScheduleOccurrence? {
            if (displayed.tableId != table.id || week !in 1..table.maxWeek || displayed.day !in 1..7 ||
                !SemesterTimetable.hasStartDate(table)) return null
            val date = DateUtils.dateOfWeek(table.startDate, week, displayed.day)
            val source = CourseDateResolver.teachingDate(date, transfers) ?: return null
            return ScheduleOccurrence(table.id, displayed.id, date, source)
        }
    }
}

internal data class ResolvedScheduleOccurrence(
    val original: CourseEntity,
    val sourceWeek: Int,
    val originalRowsOnDate: List<CourseEntity>,
)

internal fun ScheduleOccurrence.resolve(state: ScheduleState): ResolvedScheduleOccurrence? {
    if (state.loading || state.selectedTableId != tableId) return null
    val table = state.currentTable ?: return null
    if (!SemesterTimetable.hasStartDate(table) ||
        DateUtils.semesterStatus(table.startDate, table.maxWeek, date) != DateUtils.SemesterStatus.IN_RANGE ||
        CourseDateResolver.teachingDate(date, state.transfers) != teachingDate) return null
    val rows = CourseDateResolver.coursesOn(date, table.startDate, table.maxWeek, state.courses, state.transfers)
        .filter { it.tableId == tableId }
    val original = rows.firstOrNull { it.id == rowId } ?: return null
    val sourceWeek = DateUtils.currentWeek(table.startDate, teachingDate)
    return ResolvedScheduleOccurrence(original, sourceWeek, rows)
}

internal data class OccurrenceDeletion(
    val occurrence: ScheduleOccurrence,
    val original: CourseEntity,
    val week: Int,
    val table: TimeTableEntity,
    val transfers: List<HolidayTransferEntry>,
) {
    fun matches(state: ScheduleState) = this == occurrence.deletion(state)
}

internal fun ScheduleOccurrence.deletion(state: ScheduleState): OccurrenceDeletion? {
    val resolved = resolve(state) ?: return null
    val table = state.effectiveCurrentTable ?: return null
    return OccurrenceDeletion(this, resolved.original, resolved.sourceWeek, table, state.transfers)
}
