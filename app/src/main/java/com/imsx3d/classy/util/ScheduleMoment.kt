package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object ScheduleMoment {
    enum class Scene { Current, Break, Soon, Next, Done, Free, Tomorrow, Holiday, BeforeTerm, AfterTerm }
    fun scene(moment: Now, now: LocalDateTime, holidayWeek: Boolean = false): Scene = when {
        moment.current != null && moment.resumeAt != null -> Scene.Break
        moment.current != null -> Scene.Current
        moment.semesterStatus == DateUtils.SemesterStatus.BEFORE_START -> Scene.BeforeTerm
        moment.semesterStatus == DateUtils.SemesterStatus.AFTER_END -> Scene.AfterTerm
        moment.holidayToday -> Scene.Holiday
        moment.next != null && java.time.Duration.between(now.toLocalTime(), moment.next.start).seconds in 0..600 -> Scene.Soon
        now.hour >= 21 && moment.tomorrow != null -> Scene.Tomorrow
        moment.next != null -> Scene.Next
        holidayWeek -> Scene.Holiday
        moment.hasToday -> Scene.Done
        else -> Scene.Free
    }
    fun rotationIndex(date: LocalDate, count: Int): Int = Math.floorMod(date.toEpochDay(), count.toLong()).toInt()
    fun showHint(stored: Boolean?): Boolean = stored ?: true

    fun showHeaderHint(moment: Now?, now: LocalDateTime, enabled: Boolean): Boolean {
        if (!enabled || moment == null) return false
        if (moment.current != null) return true
        val next = moment.next ?: return false
        return java.time.Duration.between(now.toLocalTime(), next.start).seconds in 0..900
    }

    data class Line(val withRoom: String, val withoutRoom: String = withRoom,
                    val course: String = "", val room: String = "", val warm: String? = null) {
        private fun render(template: String, name: String = course): String =
            template.replace("{course}", name).replace("{room}", room).trim().removePrefix("·").trim()
        val information: String get() = render(if (room.isBlank()) withoutRoom else withRoom)
        fun fit(fits: (String) -> Boolean): String {
            warm?.takeIf(fits)?.let { return it }
            if (fits(information)) return information
            val noRoom = render(withoutRoom)
            if (fits(noRoom)) return noRoom
            val points = course.codePoints().toArray()
            for (n in points.size-1 downTo 0) {
                val name = if (n == 0) "" else String(points, 0, n) + "…"
                val candidate = render(withoutRoom, name)
                if (fits(candidate)) return candidate
            }
            return render(withoutRoom, "")
        }
    }
    data class Lesson(val course: CourseEntity, val start: LocalTime, val end: LocalTime)
    data class Now(val current: Lesson?, val next: Lesson?, val tomorrow: Lesson?, val hasToday: Boolean = false,
        val upcoming: Lesson? = null, val upcomingDate: LocalDate? = null,
        val semesterStatus: DateUtils.SemesterStatus = DateUtils.SemesterStatus.IN_RANGE,
        val resumeAt: LocalTime? = null, val holidayToday: Boolean = false)

    fun isHolidayWeek(courses: List<CourseEntity>, startDate: String, maxWeek: Int,
        transfers: List<HolidayTransferEntry>, date: LocalDate, holidays: Set<LocalDate>): Boolean {
        if (DateUtils.semesterStatus(startDate,maxWeek,date) != DateUtils.SemesterStatus.IN_RANGE) return false
        val monday = date.minusDays(date.dayOfWeek.value.toLong()-1)
        val teachingDays = (0L..6L).map { monday.plusDays(it) }.filter {
            CourseDateResolver.coursesOn(it,startDate,maxWeek,courses,transfers).isNotEmpty()
        }
        return teachingDays.isNotEmpty() && teachingDays.all { it in holidays }
    }
    fun onDate(courses: List<CourseEntity>, startDate: String, maxWeek: Int,
               transfers: List<HolidayTransferEntry>, now: LocalDateTime, timeJson: String,
               holidays: Set<LocalDate> = emptySet()): Now {
        val date = now.toLocalDate()
        val tomorrow = date.plusDays(1)
        fun lessons(day: LocalDate) = lessonsOn(day, courses, startDate, maxWeek, transfers, timeJson, holidays)
        val tomorrowLesson = lessons(tomorrow).firstOrNull()
        val firstSearch = maxOf(tomorrow, runCatching { LocalDate.parse(startDate) }.getOrDefault(date))
        val upcoming = (0 until (maxWeek.coerceIn(1, 100) * 7)).firstNotNullOfOrNull { offset ->
            val day = firstSearch.plusDays(offset.toLong())
            val first = if (day == tomorrow) tomorrowLesson else lessons(day).firstOrNull()
            first?.let { day to it }
        }
        return forOrderedLessons(lessons(date), now.toLocalTime(), timeJson).copy(
            tomorrow = tomorrowLesson, upcoming = upcoming?.second, upcomingDate = upcoming?.first,
            semesterStatus = DateUtils.semesterStatus(startDate, maxWeek, date), holidayToday = date in holidays)
    }

    internal fun lessonsOn(date: LocalDate, courses: List<CourseEntity>, startDate: String, maxWeek: Int,
                           transfers: List<HolidayTransferEntry>, timeJson: String,
                           holidays: Set<LocalDate>): List<Lesson> =
        if (date in holidays) emptyList()
        else orderedLessons(CourseDateResolver.coursesOn(date, startDate, maxWeek, courses, transfers), timeJson)

    internal fun orderedLessons(courses: List<CourseEntity>, timeJson: String): List<Lesson> =
        courses.mapNotNull { lesson(it, timeJson) }.sortedBy { it.start }

    fun lesson(course: CourseEntity, timeJson: String): Lesson? {
        val times = TimeTableUtils.effectiveCourseTime(course.ownTime || course.isIrregularTime,
            course.startTime, course.endTime, course.startNode, course.step, timeJson) ?: return null
        return runCatching { Lesson(course, LocalTime.parse(times.first), LocalTime.parse(times.second)) }
            .getOrNull()?.takeIf { it.end > it.start }
    }
    fun at(courses: List<CourseEntity>, week: Int, day: Int, time: LocalTime, timeJson: String): Now {
        val today = courses.filter { it.day == day && it.inWeek(week) }.mapNotNull { lesson(it, timeJson) }.sortedBy { it.start }
        val tomorrowDay = if (day == 7) 1 else day + 1
        val tomorrowWeek = if (day == 7) week + 1 else week
        val tomorrow = courses.filter { it.day == tomorrowDay && it.inWeek(tomorrowWeek) }.mapNotNull { lesson(it, timeJson) }.minByOrNull { it.start }
        return forLessons(today, time, timeJson).copy(tomorrow = tomorrow)
    }

    fun forLessons(today: List<Lesson>, time: LocalTime, timeJson: String): Now =
        forOrderedLessons(today.sortedBy { it.start }, time, timeJson)

    internal fun forOrderedLessons(ordered: List<Lesson>, time: LocalTime, timeJson: String): Now {
        val current = ordered.firstOrNull { time >= it.start && time < it.end }
        return Now(current, ordered.firstOrNull { it.start > time }, null, ordered.isNotEmpty(),
            resumeAt = current?.let { breakResumeAt(it.course, timeJson, time) })
    }

    fun minutesRemaining(lesson: Lesson, time: LocalTime): Int =
        java.time.Duration.between(time, lesson.end).toMinutes().coerceAtLeast(1).toInt()

    private fun teachingPeriods(course: CourseEntity, timeJson: String): List<TimeTableUtils.NodeTime>? {
        if (course.ownTime || course.isIrregularTime || course.step < 2 || timeJson.isBlank()) return null
        val nodes = TimeTableUtils.parseNodes(timeJson)
        val periods = (course.startNode until course.startNode + course.step).map { node ->
            nodes.singleOrNull { it.node == node } ?: return null
        }
        if (periods.any { it.end <= it.start } || periods.zipWithNext().any { (a,b) -> b.start < a.end }) return null
        return periods
    }

    fun breakResumeAt(course: CourseEntity, timeJson: String, time: LocalTime): LocalTime? =
        teachingPeriods(course, timeJson)?.zipWithNext()?.firstOrNull { (a,b) ->
            time >= a.end && time < b.start
        }?.second?.start

    fun progress(course: CourseEntity, date: LocalDate, timeJson: String, now: LocalDateTime): Float? {
        if (date != now.toLocalDate()) return null
        val lesson = lesson(course, timeJson) ?: return null
        val minute = now.toLocalTime().toSecondOfDay()
        if (minute !in lesson.start.toSecondOfDay() until lesson.end.toSecondOfDay()) return null
        teachingPeriods(course, timeJson)?.let { periods ->
            val total = periods.sumOf { it.end.toSecondOfDay() - it.start.toSecondOfDay() }
            val elapsed = periods.sumOf {
                (minute - it.start.toSecondOfDay()).coerceIn(0, it.end.toSecondOfDay() - it.start.toSecondOfDay())
            }
            return elapsed.toFloat() / total
        }
        return (minute - lesson.start.toSecondOfDay()).toFloat() / (lesson.end.toSecondOfDay() - lesson.start.toSecondOfDay())
    }
    data class Occurrences(val ordinal: Int, val total: Int, val remaining: Int)
    fun occurrences(course: CourseEntity, rows: List<CourseEntity>, week: Int, maxWeek: Int): Occurrences {
        val group = rows.filter { it.groupId == course.groupId }.ifEmpty { listOf(course) }
        val sessions = (1..maxWeek.coerceIn(1, 100)).flatMap { w -> group.filter { it.inWeek(w) }.map { Triple(w, it.day, it.startNode) } }
            .distinct().sortedWith(compareBy({ it.first }, { it.second }, { it.third }))
        val index = sessions.indexOf(Triple(week, course.day, course.startNode))
        val ordinal = if (index >= 0) index + 1 else sessions.count { it.first < week }
        return Occurrences(ordinal, sessions.size, (sessions.size - ordinal).coerceAtLeast(0))
    }
}
