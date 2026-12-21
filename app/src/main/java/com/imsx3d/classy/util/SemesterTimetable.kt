package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class SemesterProgress(val total: Int, val completed: Int, val outsideTerm: Int, val unknownTime: Int) {
    val remaining: Int get() = total - completed
    val fraction: Float get() = if (total == 0) 0f else completed.toFloat() / total
}

data class SemesterSlotCourse(val group: SemesterCourse, val course: CourseEntity,
    val occurrences: List<SemesterOccurrence>, val weeks: Set<Int>) {
    val key: String get() = "${group.id}:${course.day}:${course.startNode}:${course.step}:${course.id}"
}
data class SemesterGridSlot(val day: Int, val start: Int, val end: Int, val courses: List<SemesterSlotCourse>)

object SemesterTimetable {
    fun hasStartDate(table: TimeTableEntity): Boolean = runCatching { LocalDate.parse(table.startDate) }.isSuccess

    fun project(table: TimeTableEntity, courses: List<CourseEntity>, transfers: List<HolidayTransferEntry>): List<SemesterCourse> =
        if (hasStartDate(table)) SemesterSchedule.build(table, courses, transfers)
        else courses.sortedBy { it.id }.groupBy {
            Triple(it.groupId.ifBlank { "row:${it.id}" }, it.courseName, it.teacher.trim())
        }.values.map { SemesterCourse(it, emptyList()) }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    fun week(table: TimeTableEntity, date: LocalDate): Int = if (!hasStartDate(table)) 0 else Math.floorDiv(
        ChronoUnit.DAYS.between(DateUtils.dateOfWeek(table.startDate, 1, 1), date).toInt(), 7) + 1

    fun endAt(occurrence: SemesterOccurrence, table: TimeTableEntity): LocalDateTime? =
        ScheduleMoment.lesson(occurrence.course, table.timeJson)?.end?.atDate(occurrence.date)

    fun finished(occurrence: SemesterOccurrence, table: TimeTableEntity, now: LocalDateTime): Boolean =
        endAt(occurrence, table)?.let { !it.isAfter(now) } ?: false

    fun progress(occurrences: List<SemesterOccurrence>, table: TimeTableEntity, now: LocalDateTime): SemesterProgress =
        SemesterProgress(occurrences.size, occurrences.count { finished(it, table, now) },
            occurrences.count { week(table, it.date) !in 1..table.maxWeek },
            occurrences.count { endAt(it, table) == null })

    fun next(group: SemesterCourse, table: TimeTableEntity, now: LocalDateTime): List<SemesterOccurrence> =
        group.occurrences.filter {
            ScheduleMoment.lesson(it.course, table.timeJson)?.start?.atDate(it.date)?.let { start -> start >= now }
                ?: it.date.isAfter(now.toLocalDate())
        }.sortedWith(compareBy<SemesterOccurrence> { it.date }.thenBy { it.time.orEmpty() }).take(3)

    fun sort(groups: List<SemesterCourse>, table: TimeTableEntity, now: LocalDateTime): List<SemesterCourse> =
        groups.sortedWith(compareBy<SemesterCourse> { progress(it.occurrences, table, now).remaining == 0 }
            .thenBy { progress(it.occurrences, table, now).remaining }.thenBy { it.name })

    fun parity(weeks: Set<Int>): Int {
        val sorted = weeks.sorted()
        return if (sorted.size < 2 || sorted.zipWithNext().any { (a,b) -> b-a != 2 }) 0
            else if (sorted.first() % 2 == 1) 1 else 2
    }
    fun weekRanges(weeks: Set<Int>): String {
        val sorted = weeks.sorted()
        if (sorted.isEmpty()) return ""
        if (parity(weeks) != 0) return "${sorted.first()}–${sorted.last()}"
        val ranges = mutableListOf<String>()
        var first = sorted.first(); var last = first
        fun append() { ranges += if (first == last) "$first" else "$first–$last" }
        sorted.drop(1).forEach { if (it == last+1) last=it else { append(); first=it; last=it } }
        append()
        return ranges.joinToString("、")
    }

    fun slots(groups: List<SemesterCourse>, table: TimeTableEntity): List<SemesterGridSlot> {
        val entries = if (!hasStartDate(table)) groups.flatMap { group -> group.rows.map { row ->
            val course = row.normalizeNode(table.timeJson)
            val weeks = (1..table.maxWeek).filter(row::inWeek).toSet()
            SemesterSlotCourse(group, course, emptyList(), weeks)
        } } else groups.flatMap { group ->
            group.occurrences.groupBy { occurrence ->
                val row = occurrence.course.normalizeNode(table.timeJson)
                listOf(occurrence.date.dayOfWeek.value, row.startNode, row.step, row.room,
                    occurrence.time.orEmpty())
            }.values.map { dated ->
                val course = dated.first().course.normalizeNode(table.timeJson).copy(day = dated.first().date.dayOfWeek.value)
                SemesterSlotCourse(group, course, dated, dated.map { week(table,it.date) }.filter { it in 1..table.maxWeek }.toSet())
            }
        }
        return (1..7).flatMap { day ->
            val result = mutableListOf<SemesterGridSlot>()
            entries.filter { it.course.day == day }.sortedBy { it.course.startNode }.forEach { entry ->
                val start=entry.course.startNode; val end=start+entry.course.step-1
                val old=result.lastOrNull()
                if (old != null && start <= old.end) result[result.lastIndex] = old.copy(end=maxOf(old.end,end),courses=old.courses+entry)
                else result += SemesterGridSlot(day,start,end,listOf(entry))
            }
            result
        }
    }

    fun overlaps(a: SemesterSlotCourse, b: SemesterSlotCourse, table: TimeTableEntity): Boolean {
        if (!hasStartDate(table)) {
            if (a.weeks.intersect(b.weeks).isEmpty()) return false
            val left = ScheduleMoment.lesson(a.course, table.timeJson)
            val right = ScheduleMoment.lesson(b.course, table.timeJson)
            return if (left != null && right != null) left.start < right.end && right.start < left.end
            else a.course.startNode < b.course.startNode + b.course.step && b.course.startNode < a.course.startNode + a.course.step
        }
        return a.occurrences.any { left -> b.occurrences.any { right ->
            if (left.date != right.date) false else {
                val lt=ScheduleMoment.lesson(left.course,table.timeJson)
                val rt=ScheduleMoment.lesson(right.course,table.timeJson)
                if (lt != null && rt != null) lt.start < rt.end && rt.start < lt.end
                else left.course.startNode < right.course.startNode+right.course.step &&
                    right.course.startNode < left.course.startNode+left.course.step
            }
        } }
    }

    fun layers(entries: List<SemesterSlotCourse>, table: TimeTableEntity): List<List<SemesterSlotCourse>> {
        val remaining=entries.toMutableList(); val result=mutableListOf<List<SemesterSlotCourse>>()
        while (remaining.isNotEmpty()) {
            val connected=mutableListOf(remaining.removeAt(0))
            do {
                val adding=remaining.filter { candidate -> connected.any { overlaps(it,candidate,table) } }
                connected.addAll(adding); remaining.removeAll(adding.toSet())
            } while (adding.isNotEmpty())
            result += connected
        }
        return result
    }

    fun primary(entries: List<SemesterSlotCourse>, table: TimeTableEntity, now: LocalDateTime): SemesterSlotCourse {
        val ordered=entries.sortedWith(compareBy<SemesterSlotCourse> { it.course.startNode }.thenBy { it.course.id })
        return ordered.firstOrNull { entry -> entry.occurrences.any { occurrence ->
            val time=ScheduleMoment.lesson(occurrence.course,table.timeJson)
            occurrence.date == now.toLocalDate() && time != null && now.toLocalTime() >= time.start && now.toLocalTime() < time.end
        } } ?: ordered.first()
    }

    fun nearestWeek(x: Float, width: Float, weeks: Int): Int =
        if (width <= 0f) 1 else (x/width*weeks).toInt().coerceIn(0,weeks-1)+1
}
