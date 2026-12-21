package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal class CourseDetailProgress private constructor(
    private val position: ScheduleMoment.Occurrences,
    private val sessionCount: Int,
    private val lastEnd: LocalDateTime?,
) {
    data class Display(val position: ScheduleMoment.Occurrences, val completedTotal: Int?)

    fun at(now: LocalDateTime): Display =
        Display(position, sessionCount.takeIf { lastEnd != null && !lastEnd.isAfter(now) })

    companion object {
        fun resolve(rowId: Long, date: LocalDate, table: TimeTableEntity, rows: List<CourseEntity>,
            transfers: List<HolidayTransferEntry>, periodTable: PeriodTableEntity? = null): CourseDetailProgress? {
            if (table.maxWeek !in 1..104) return null
            val original = rows.firstOrNull { it.id == rowId && it.tableId == table.id } ?: return null
            val group = rows.filter { row -> row.tableId == table.id &&
                if (original.groupId.isBlank()) row.id == original.id else row.groupId == original.groupId }
            val first = runCatching { DateUtils.dateOfWeek(table.startDate, 1, 1) }.getOrNull() ?: return null
            val source = CourseDateResolver.teachingDate(date, transfers) ?: return null
            if (CourseDateResolver.coursesOn(date, table.startDate, table.maxWeek, group, transfers)
                    .none { it.id == rowId }) return null
            val position = ScheduleMoment.occurrences(original, group, DateUtils.currentWeek(table.startDate, source),
                table.maxWeek)
            val weekdays = group.map { it.day }.filter { it in 1..7 }.toSet()
            val dates = buildSet {
                repeat(table.maxWeek) { week ->
                    weekdays.forEach { day -> add(first.plusDays(week * 7L + day - 1)) }
                }
                transfers.forEach { add(it.targetDate) }
            }
            val periodSource = table.periodTableId?.let { boundId ->
                periodTable?.takeIf { it.id == boundId }?.timeJson.orEmpty()
            } ?: table.timeJson
            val nodes by lazy { TimeTableUtils.parseNodes(periodSource) }
            val endByRow = group.associate { row -> row.id to if (row.ownTime || row.isIrregularTime) {
                ScheduleMoment.lesson(row, periodSource)?.end
            } else provenPeriodEnd(row, nodes) }
            val ends = dates.flatMap { actual ->
                CourseDateResolver.coursesOn(actual, table.startDate, table.maxWeek, group, transfers)
                    .map { endByRow[it.id]?.atDate(actual) }
            }
            val lastEnd = if (ends.any { it == null }) null else ends.filterNotNull().maxOrNull()
            return CourseDetailProgress(position, ends.size, lastEnd)
        }

        private fun provenPeriodEnd(course: CourseEntity, nodes: List<TimeTableUtils.NodeTime>): LocalTime? {
            val lastNode = course.startNode.toLong() + course.step - 1
            val periods = nodes.filter { it.node >= course.startNode && it.node <= lastNode }
            if (course.step < 1 || periods.size != course.step || periods.withIndex().any { (index, period) ->
                    period.node.toLong() != course.startNode.toLong() + index || period.end <= period.start
                } || periods.zipWithNext().any { (left, right) -> right.start < left.end }) return null
            return periods.last().end
        }
    }
}
