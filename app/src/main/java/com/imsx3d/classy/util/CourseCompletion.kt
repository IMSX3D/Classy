package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object CourseCompletion {
    fun canCollapse(course: CourseEntity, occurrenceDate: LocalDate, timeJson: String?,
        now: LocalDateTime): Boolean = occurrenceDate == now.toLocalDate() &&
        collapseAt(course, occurrenceDate, timeJson)?.let { now >= it } == true

    fun collapseAt(course: CourseEntity, occurrenceDate: LocalDate, timeJson: String?): LocalDateTime? =
        endTime(course, timeJson)?.let { occurrenceDate.atTime(it) }

    data class Partition(val visible: List<CourseEntity>, val collapsed: List<CourseEntity>)

    fun partition(courses: List<CourseEntity>, occurrenceDate: LocalDate, timeJson: String?,
        now: LocalDateTime, enabled: Boolean): Partition {
        val (collapsed, visible) = courses.partition { enabled && canCollapse(it, occurrenceDate, timeJson, now) }
        return Partition(visible, collapsed)
    }

    private data class RangeKey(val json: String, val node: Int, val step: Int)
    private val ends = LinkedHashMap<RangeKey, LocalTime?>(64, .75f, true)

    fun endTime(course: CourseEntity, timeJson: String?): LocalTime? {
        if (course.ownTime || timeJson.isNullOrBlank() || timeJson.length > 16_384)
            return resolveEnd(course, timeJson)
        val key = RangeKey(timeJson, course.startNode, course.step)
        synchronized(ends) {
            if (ends.containsKey(key)) return ends[key]
        }
        val result = resolveEnd(course, timeJson)
        synchronized(ends) {
            ends[key] = result
            if (ends.size > 64) ends.remove(ends.keys.first())
        }
        return result
    }

    private fun resolveEnd(course: CourseEntity, timeJson: String?): LocalTime? = runCatching {
        // The display parser has default slots for corrupt JSON; do not infer completion from them.
        if (!course.ownTime) {
            if (timeJson.isNullOrBlank()) return@runCatching null
            org.json.JSONArray(timeJson)
        }
        val times = TimeTableUtils.effectiveCourseTime(
            course.ownTime, course.startTime, course.endTime,
            course.startNode, course.step, timeJson.orEmpty()
        ) ?: return null
        val start = LocalTime.parse(times.first)
        val end = LocalTime.parse(times.second)
        end.takeIf { it > start }
    }.getOrNull()

    fun isCompleted(
        course: CourseEntity,
        occurrenceDate: LocalDate,
        timeJson: String?,
        now: LocalDateTime
    ): Boolean = when {
        occurrenceDate < now.toLocalDate() -> true
        occurrenceDate > now.toLocalDate() -> false
        else -> endTime(course, timeJson)?.let { now.toLocalTime() >= it } ?: false
    }
}
