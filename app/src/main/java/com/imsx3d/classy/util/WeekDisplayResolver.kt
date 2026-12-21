package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class WeekDisplayStatus {
    NORMAL,
    NEAREST_BUSY_DAY
}

data class WeekDisplayContext(
    val actualWeek: Int,
    val targetDate: LocalDate,
    val targetWeek: Int,
    val todayHasRemaining: Boolean,
    val status: WeekDisplayStatus,
    val semesterStatus: DateUtils.SemesterStatus,
    val today: LocalDate,
    val enabled: Boolean
)

object WeekDisplayResolver {
    fun resolve(
        startDate: String,
        maxWeek: Int,
        now: LocalDateTime,
        courses: List<CourseEntity>,
        timeJson: String,
        enabled: Boolean,
        transfers: List<HolidayTransferEntry> = emptyList()
    ): WeekDisplayContext {
        val safeMaxWeek = maxWeek.coerceAtLeast(1)
        val today = now.toLocalDate()
        val semesterStatus = DateUtils.semesterStatus(startDate, safeMaxWeek, today)
        val actualWeek = DateUtils.currentWeek(startDate, today).coerceIn(1, safeMaxWeek)

        val todayHasRemaining = semesterStatus == DateUtils.SemesterStatus.IN_RANGE &&
            hasRemainingCourse(actualWeek, today, now.toLocalTime(),
                CourseDateResolver.coursesOn(today, startDate, maxWeek, courses, transfers)
                    .map { it.copy(day = today.dayOfWeek.value, startWeek = actualWeek, endWeek = actualWeek, type = 0) }, timeJson)

        val targetDate = when {
            !enabled -> today
            semesterStatus != DateUtils.SemesterStatus.IN_RANGE -> today
            todayHasRemaining -> today
            else -> findNearestBusyDay(
                startDate = startDate,
                actualWeek = actualWeek,
                maxWeek = safeMaxWeek,
                today = today,
                courses = courses, transfers = transfers
            )
        }
        val targetWeek = if (targetDate == today) actualWeek
            else DateUtils.currentWeek(startDate, targetDate).coerceIn(1, safeMaxWeek)

        val status = when {
            !enabled || semesterStatus != DateUtils.SemesterStatus.IN_RANGE ->
                WeekDisplayStatus.NORMAL
            targetDate == today -> WeekDisplayStatus.NORMAL
            else -> WeekDisplayStatus.NEAREST_BUSY_DAY
        }
        return WeekDisplayContext(
            actualWeek = actualWeek,
            targetDate = targetDate,
            targetWeek = targetWeek,
            todayHasRemaining = todayHasRemaining,
            status = status,
            semesterStatus = semesterStatus,
            today = today,
            enabled = enabled
        )
    }

    fun statusForSelectedWeek(
        context: WeekDisplayContext,
        selectedWeek: Int
    ): WeekDisplayStatus = when {
        !context.enabled -> WeekDisplayStatus.NORMAL
        context.status == WeekDisplayStatus.NEAREST_BUSY_DAY &&
            selectedWeek == context.targetWeek -> WeekDisplayStatus.NEAREST_BUSY_DAY
        else -> WeekDisplayStatus.NORMAL
    }

    private fun findNearestBusyDay(
        startDate: String,
        actualWeek: Int,
        maxWeek: Int,
        today: LocalDate,
        courses: List<CourseEntity>,
        transfers: List<HolidayTransferEntry>
    ): LocalDate {
        val endDate = DateUtils.dateOfWeek(startDate, maxWeek, 7)
        var cursor = today.plusDays(1)
        while (!cursor.isAfter(endDate)) {
            val cursorWeek = DateUtils.currentWeek(startDate, cursor).coerceIn(1, maxWeek)
            if (cursorWeek < actualWeek) {
                cursor = cursor.plusDays(1)
                continue
            }
            val dow = cursor.dayOfWeek.value
            val hasAny = CourseDateResolver.coursesOn(cursor, startDate, maxWeek, courses, transfers).isNotEmpty()
            if (hasAny) return cursor
            cursor = cursor.plusDays(1)
        }
        return today
    }

    private fun hasRemainingCourse(
        actualWeek: Int,
        today: LocalDate,
        now: LocalTime,
        courses: List<CourseEntity>,
        timeJson: String
    ): Boolean {
        val todayDow = today.dayOfWeek.value
        return courses.asSequence()
            .filter { it.inWeek(actualWeek) && it.day == todayDow }
            .any { course ->
                courseEndMinutes(course, timeJson)
                    ?.let { it > now.hour * 60 + now.minute }
                    ?: true
            }
    }

    private fun courseEndMinutes(course: CourseEntity, timeJson: String): Int? {
        val effective = TimeTableUtils.effectiveCourseTime(
            course.isIrregularTime || course.ownTime,
            course.startTime,
            course.endTime,
            course.startNode,
            course.step,
            timeJson
        ) ?: return null
        val end = runCatching { LocalTime.parse(effective.second) }.getOrNull() ?: return null
        return end.hour * 60 + end.minute
    }
}
