package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import java.time.Duration
import java.time.LocalDate

object WeekSchedule {
    data class Section(val days: List<Int>, val courses: List<CourseEntity>)
    fun lessonTime(course: CourseEntity, timeJson: String): ScheduleMoment.Lesson? {
        if (!course.ownTime && !course.isIrregularTime) {
            val nodes = TimeTableUtils.parseNodes(timeJson)
            if (nodes.none { it.node == course.startNode } ||
                nodes.none { it.node == course.startNode + course.step - 1 }) return null
        }
        return ScheduleMoment.lesson(course, timeJson)
    }
    fun sections(courses: List<CourseEntity>, visibleDays: Set<Int>, hideEmpty: Boolean): List<Section> {
        val result = mutableListOf<Section>()
        for (day in visibleDays.sorted()) {
            val rows = courses.filter { it.day == day }.sortedBy { it.startNode }
            if (rows.isEmpty() && hideEmpty) continue
            val previous = result.lastOrNull()
            if (rows.isEmpty() && previous?.courses?.isEmpty() == true && previous.days.last() + 1 == day)
                result[result.lastIndex] = previous.copy(days = previous.days + day)
            else result += Section(listOf(day), rows)
        }
        return result
    }

    fun landingDay(sections: List<Section>, dateOf: (Int) -> LocalDate?, today: LocalDate): Int? {
        val days = sections.flatMap { it.days }
        val todayDay = (1..7).firstOrNull { dateOf(it) == today }
        if (todayDay != null) {
            if (sections.any { todayDay in it.days && it.courses.isNotEmpty() }) return todayDay
            return sections.firstOrNull { it.courses.isNotEmpty() && (dateOf(it.days.first()) ?: LocalDate.MIN) > today }
                ?.days?.first() ?: todayDay.takeIf { it in days } ?: days.lastOrNull()
        }
        return days.firstOrNull()
    }

    fun columns(sections: List<Section>, twoColumn: Boolean): List<List<Section>> {
        if (!twoColumn || sections.size < 2) return sections.map { listOf(it) }
        val split = (sections.size + 1) / 2
        return (0 until split).map { i -> listOfNotNull(sections[i], sections.getOrNull(i + split)) }
    }

    fun gapBefore(courses: List<CourseEntity>, row: List<CourseEntity>, timeJson: String): Int? {
        val starts = row.mapNotNull { lessonTime(it, timeJson)?.start }
        val start = starts.minOrNull() ?: return null
        val earlier = courses.filter { it !in row }.mapNotNull { lessonTime(it, timeJson) }
            .filter { it.start < start }
        val previousEnd = earlier.maxOfOrNull { it.end } ?: return null
        return Duration.between(previousEnd, start).toMinutes().toInt().takeIf { it >= 30 }
    }
}
