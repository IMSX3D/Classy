package com.imsx3d.classy.ui.component

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.CourseCompletion
import com.imsx3d.classy.util.DateUtils
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.LocalDate
import java.time.LocalTime

internal val LocalCourseClockOverride = staticCompositionLocalOf<LocalDateTime?> { null }
private val LocalCourseClockSnapshot = compositionLocalOf<LocalDateTime?> { null }

@Composable
fun rememberCourseClock(): LocalDateTime {
    LocalCourseClockOverride.current?.let { return it }
    LocalCourseClockSnapshot.current?.let { return it }
    return rememberCourseClockState().value
}

@Composable
internal fun rememberCourseClockState(lessonEnds: Set<LocalTime> = emptySet()): State<LocalDateTime> {
    LocalCourseClockOverride.current?.let { return rememberUpdatedState(it) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(LocalDateTime.now(), lifecycle, lessonEnds) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = LocalDateTime.now()
                value = now
                delay(courseClockDelayMillis(now.toLocalTime(), lessonEnds))
            }
        }
    }
}

internal fun courseClockDelayMillis(now: LocalTime, lessonEnds: Set<LocalTime>): Long {
    val nanosPerMinute = 60_000_000_000L
    val nowNanos = now.toNanoOfDay()
    val untilMinute = nanosPerMinute - nowNanos % nanosPerMinute
    val untilEnd = lessonEnds.asSequence().filter { it > now }.minOrNull()?.toNanoOfDay()?.minus(nowNanos)
    val untilTick = minOf(untilMinute, untilEnd ?: untilMinute)
    return (untilTick + 999_999L) / 1_000_000L
}

internal val LocalCourseProgress = staticCompositionLocalOf<(CourseEntity) -> Float?> { { null } }
internal val LocalNextCourseId = staticCompositionLocalOf<Long?> { null }
internal val LocalCourseTimeJson = staticCompositionLocalOf { "" }
internal val LocalCourseCompleted = staticCompositionLocalOf<(CourseEntity) -> Boolean> { { false } }
internal val LocalCourseHoliday = staticCompositionLocalOf<(CourseEntity) -> Boolean> { { false } }
internal val LocalCompletedGridMode = staticCompositionLocalOf<(CourseEntity) -> com.imsx3d.classy.util.CompletedGridMode> {
    { com.imsx3d.classy.util.CompletedGridMode.Off }
}

@Composable
fun CourseCompletionProvider(startDate: String, week: Int, timeJson: String?,
    holidays: Set<LocalDate> = emptySet(), content: @Composable () -> Unit) {
    CourseCompletionAtClock(startDate, week, timeJson, holidays, rememberCourseClock(), content)
}

@Composable
internal fun CourseCompletionAtClock(startDate: String, week: Int, timeJson: String?,
    holidays: Set<LocalDate>, now: LocalDateTime, content: @Composable () -> Unit) {
    val gridMode = com.imsx3d.classy.util.AppPrefs.getCompletedGridMode(androidx.compose.ui.platform.LocalContext.current)
    val today = now.toLocalDate()
    val clock = rememberUpdatedState(now)
    val monday = remember(startDate, week) {
        runCatching { DateUtils.dateOfWeek(startDate, week, 1) }.getOrNull()
    }
    val completed: (CourseEntity) -> Boolean = remember(monday, timeJson, today, clock) { { course ->
        val date = runCatching { monday?.plusDays((course.day - 1).toLong()) }.getOrNull()
        when {
            date == null || date > today -> false
            date < today -> true
            else -> CourseCompletion.isCompleted(course, date, timeJson, clock.value)
        }
    } }
    val progress: (CourseEntity) -> Float? = remember(monday, timeJson, today, clock) { { course ->
        val date = runCatching { monday?.plusDays((course.day - 1).toLong()) }.getOrNull()
        if (date != today || timeJson == null) null
        else com.imsx3d.classy.util.ScheduleMoment.progress(course, today, timeJson, clock.value)
    } }
    val holiday: (CourseEntity) -> Boolean = remember(monday, holidays) { { course ->
        runCatching { monday?.plusDays((course.day - 1).toLong()) }.getOrNull() in holidays
    } }
    val completionMode: (CourseEntity) -> com.imsx3d.classy.util.CompletedGridMode = remember(gridMode, completed) {
        { gridMode.forCompletion(completed(it)) }
    }
    CompositionLocalProvider(LocalCourseClockSnapshot provides now,
        LocalCourseCompleted provides completed, LocalCourseProgress provides progress,
        LocalCourseHoliday provides holiday,
        LocalCompletedGridMode provides completionMode,
        LocalCourseTimeJson provides timeJson.orEmpty(), content = content)
}
