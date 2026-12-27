package com.imsx3d.classy.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToInt

internal data class Lesson(val course: CourseEntity, val date: LocalDate, val start: LocalTime, val end: LocalTime) {
    fun isLive(now: LocalDateTime) = date == now.toLocalDate() && now.toLocalTime() >= start && now.toLocalTime() < end
}

internal fun widgetLesson(course: CourseEntity, day: LocalDate, timeJson: String): Lesson? {
    val range = TimeTableUtils.effectiveCourseTime(course.ownTime, course.startTime, course.endTime,
        course.startNode, course.step, timeJson) ?: return null
    val start = runCatching { LocalTime.parse(range.first) }.getOrNull() ?: return null
    val end = runCatching { LocalTime.parse(range.second) }.getOrNull() ?: return null
    return if (end <= start) null else Lesson(course, day, start, end)
}

internal fun nearestLesson(now: LocalDateTime, last: LocalDate, timeJson: String,
    coursesOn: (LocalDate) -> List<CourseEntity>): Lesson? {
    var day = now.toLocalDate()
    while (day <= last) {
        val next = coursesOn(day).mapNotNull { course ->
            widgetLesson(course, day, timeJson)?.takeIf { day.atTime(it.end) > now }
        }.minWithOrNull(compareBy<Lesson> { it.start }.thenBy { it.course.id })
        if (next != null) return next
        day = day.plusDays(1)
    }
    return null
}

internal data class NearestCard(val views: RemoteViews, val readSuccessfully: Boolean)

internal suspend fun nearestViews(context: Context, manager: AppWidgetManager, id: Int): NearestCard {
    val copy = widgetCopyContext(context)
    val now = LocalDateTime.now()
    val result = runCatching { WidgetWeekDataLoader.resolve(id, now) }
    val source = result.getOrNull()
    val lesson = source?.let {
        val last = DateUtils.dateOfWeek(source.table.startDate, source.table.maxWeek, 7)
        nearestLesson(now, last, source.table.timeJson, source::coursesOn)
    }
    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    val scheme = resolveSchemePublic(context, AppPrefs.getThemeKey(context), AppPrefs.isDarkMode(context, night))
    val (width, height) = RemoteViewsWidgetHelper.courseSizeDp(context, manager.getAppWidgetOptions(id))
    val density = context.resources.displayMetrics.density
    val tight = width < 155 || height < 50
    val live = lesson?.isLive(now) == true
    val name = when {
        result.isFailure -> copy.getString(R.string.widget_read_error_short)
        source == null -> copy.getString(R.string.widget_create_short)
        lesson == null -> copy.getString(R.string.widget_upcoming_short)
        AppPrefs.isWidgetUseAlias(context) && lesson.course.alias.isNotBlank() -> lesson.course.alias
        else -> lesson.course.courseName
    }
    val detail = if (result.isFailure) WidgetReadTime.shortFailure(copy, id) else if (lesson == null) "" else with(lesson) {
        val day = when (date) {
            now.toLocalDate() -> ""
            now.toLocalDate().plusDays(1) -> copy.getString(R.string.widget_day_tomorrow) + " "
            else -> "${date.monthValue}/${date.dayOfMonth} "
        }
        val clock = if (live) copy.getString(R.string.widget_ends_at, end.toString().take(5))
        else start.toString().take(5) + if (day.isEmpty() && !tight) "–${end.toString().take(5)}" else ""
        day + clock + if (course.room.isBlank()) "" else " · ${course.room}"
    }
    val metrics = context.resources.displayMetrics
    fun measure(text: String, sp: Float, bold: Boolean = false) = android.text.TextPaint().apply {
        textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, sp, metrics)
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }.measureText(text) / density
    val titleWidth = measure(name, if (tight) 13f else 15f, true)
    val lineWidth = measure(detail, if (tight) 11f else 12f)
    val room = width - maxOf(titleWidth, lineWidth)
    val corner = height >= 56 && width - titleWidth >= 58 && !tight
    val left = when {
        corner -> 16f
        tight -> 10f
        else -> (room * .37f).coerceIn(14f, 22f)
    }
    val right = if (tight) 10f else 13f
    // Keep the room number visible when the full time range would crowd it out.
    val visibleDetail = if (live && lineWidth > width - left - right - 1f) detail.substringBefore(" · ")
    else if (!tight && lesson != null && lesson.date == now.toLocalDate() &&
        lesson.course.room.isNotBlank() && lineWidth > width - left - right - 1f) {
        "${lesson.start.toString().take(5)} · ${lesson.course.room}"
    } else detail
    val displayDetail = android.text.SpannableString(visibleDetail)
    val end = visibleDetail.indexOf(" · ")
    if (!live && end > 0) displayDetail.setSpan(android.text.style.ForegroundColorSpan(
        androidx.core.graphics.ColorUtils.blendARGB(scheme.onSurfaceVariant.toArgb(), scheme.onSurface.toArgb(), .52f)),
        0, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    if (live) displayDetail.setSpan(android.text.style.ForegroundColorSpan(liveClockColor(scheme.isDark)),
        0, visibleDetail.substringBefore(" · ").length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    val paper = when {
        result.isFailure -> PaperState.Attention
        source == null -> PaperState.Waiting
        lesson == null -> PaperState.Rest
        else -> PaperState.Ready
    }
    val views = RemoteViews(context.packageName, if (scheme.isDark) R.layout.widget_nearest_semibold else R.layout.widget_nearest).apply {
        setCourseRowShell(context, manager, id, this, scheme, CourseWidget.NEAREST)
        setViewPadding(R.id.widget_nearest_content, (left*density).roundToInt(), 0, (right*density).roundToInt(), 0)
        setViewVisibility(R.id.nearest_corner, if (corner) android.view.View.VISIBLE else android.view.View.GONE)
        if (corner) setImageViewBitmap(R.id.nearest_corner, paperMark(paper))
        setTextViewText(R.id.widget_row_name, name)
        setTextViewText(R.id.widget_row_time, displayDetail)
        setContentDescription(R.id.widget_row_time, if (live && lesson != null)
            "${lesson.start}–${lesson.end}, $detail" else detail)
        setTextColor(R.id.widget_row_name, scheme.onSurface.toArgb())
        setTextColor(R.id.widget_row_time, scheme.onSurfaceVariant.toArgb())
        setTextViewTextSize(R.id.widget_row_name, android.util.TypedValue.COMPLEX_UNIT_SP, if (tight) 13f else 15f)
        setTextViewTextSize(R.id.widget_row_time, android.util.TypedValue.COMPLEX_UNIT_SP, if (tight) 11f else 12f)
        setViewVisibility(R.id.widget_row_time, if (detail.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE)
    }
    return NearestCard(views, source != null)
}
