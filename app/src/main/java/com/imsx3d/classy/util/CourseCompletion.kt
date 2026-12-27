package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.json.JSONArray
import org.json.JSONObject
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
        if (!course.ownTime) {
            if (timeJson.isNullOrBlank()) return@runCatching null
            return@runCatching slotEnd(course, JSONArray(timeJson))
        }
        val start = LocalTime.parse(course.startTime.trim())
        val end = LocalTime.parse(course.endTime.trim())
        end.takeIf { it > start }
    }.getOrNull()

    // Display defaults are not evidence that a lesson has ended.
    private fun slotEnd(course: CourseEntity, rows: JSONArray): LocalTime? {
        if (course.step !in 1..rows.length()) return null
        val slots = arrayOfNulls<JSONObject>(course.step)
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: continue
            // Older tables can identify slots by position. Explicit edge nodes may be <= 0.
            val node = if (row.has("node")) {
                row.optString("node").toIntOrNull() ?: continue
            } else index + 1
            val offset = node.toLong() - course.startNode
            if (offset < 0 || offset >= course.step) continue
            if (slots[offset.toInt()] != null) return null
            slots[offset.toInt()] = row
        }
        var previousEnd: LocalTime? = null
        for (slot in slots) {
            if (slot == null) return null
            val start = LocalTime.parse(slot.getString("start"))
            val end = LocalTime.parse(slot.getString("end"))
            if (end <= start || (previousEnd != null && start < previousEnd)) return null
            previousEnd = end
        }
        return previousEnd
    }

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
