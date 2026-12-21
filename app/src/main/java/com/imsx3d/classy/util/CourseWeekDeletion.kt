package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity

private fun actualWeekBounds(course: CourseEntity): IntRange? {
    if (course.startWeek > course.endWeek) return null
    val first = if (course.inWeek(course.startWeek)) course.startWeek.toLong() else course.startWeek.toLong() + 1
    val last = if (course.inWeek(course.endWeek)) course.endWeek.toLong() else course.endWeek.toLong() - 1
    return if (first <= last) first.toInt()..last.toInt() else null
}

fun courseSpansMultipleWeeks(course: CourseEntity): Boolean =
    actualWeekBounds(course)?.let { it.first < it.last } == true

fun splitCourseWeeks(course: CourseEntity, week: Int): List<CourseEntity> {
    if (!course.inWeek(week)) return listOf(course)
    val retained = buildList {
        if (week > course.startWeek) {
            val before = course.copy(endWeek = week - 1)
            actualWeekBounds(before)?.let { add(before.copy(startWeek = it.first, endWeek = it.last)) }
        }
        if (week < course.endWeek) {
            val after = course.copy(startWeek = week + 1)
            actualWeekBounds(after)?.let { add(after.copy(startWeek = it.first, endWeek = it.last)) }
        }
    }
    return retained.mapIndexed { index, row -> if (index == 0) row else row.copy(id = 0) }
}
