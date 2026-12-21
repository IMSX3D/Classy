package com.imsx3d.classy.widget

import android.content.Context
import android.os.Bundle
import androidx.compose.ui.graphics.toArgb
import android.view.View
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.RemoteViews
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppPrefs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class CourseRowInitialViewport(
    val rowLayout: Int,
    val availableHeight: Int,
    val rowHeights: List<Int>,
    val bottomPadding: Int,
    val availableWidth: Int,
    val topInset: Int = 0,
) {
    val canShowWholeCourse: Boolean get() = rowHeights.all { it <= availableHeight - bottomPadding }
}

internal suspend fun courseRowViewportSkeleton(
    context: Context, id: Int, data: WidgetData, scheme: WidgetScheme,
): RemoteViews {
    val copy = widgetCopyContext(context)
    val showName = AppPrefs.isWidgetShowTableName(context)
    val headerName = runCatching {
        (WidgetTableResolver.resolveBoundTable(id) ?: WidgetTableResolver.resolveCurrentTable())?.name
    }.getOrNull().orEmpty()
    return RemoteViews(context.packageName, R.layout.widget_course_list).apply {
        setTextViewText(R.id.widget_list_header, headerName)
        setViewVisibility(R.id.widget_list_header, if (showName) View.VISIBLE else View.GONE)
        setTextViewText(R.id.widget_list_header_date, widgetTodayHeaderText(copy, data.date,
            runCatching { com.imsx3d.classy.util.HolidayManager.dayHolidayName(copy, data.date) }.getOrNull()))
        bindCalendar(context, this, id, data, scheme)
        CompletedWidgetCourses.footer(copy, this, id, data.completedCount, scheme, data.date)
    }
}

internal suspend fun measureCourseRowInitialViewport(
    context: Context,
    id: Int,
    options: Bundle,
    data: WidgetData,
    scheme: WidgetScheme,
): CourseRowInitialViewport {
    val skeleton = courseRowViewportSkeleton(context, id, data, scheme)
    // ListView construction requires a Looper even for a detached measurement tree.
    val (listWidth, listHeight) = withContext(Dispatchers.Main.immediate) {
        val root = skeleton.apply(context, FrameLayout(context))
        val (widthDp, heightDp) = RemoteViewsWidgetHelper.computeSizeDp(options)
        val density = context.resources.displayMetrics.density
        val width = (widthDp * density).roundToInt().coerceAtLeast(1)
        val height = (heightDp * density).roundToInt().coerceAtLeast(1)
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, width, height)
        val list = root.findViewById<ListView>(R.id.widget_course_list)
        list.width.coerceAtLeast(1) to list.height
    }
    val compact = android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetInfo(id)
        ?.provider?.className == TodaySmallWidgetReceiver::class.java.name
    val narrow = listWidth / context.resources.displayMetrics.density / context.resources.configuration.fontScale < 204f
    val candidates = if (compact || narrow) listOf(R.layout.widget_course_row_compact)
        else listOf(R.layout.widget_course_row, R.layout.widget_course_row_compact, R.layout.widget_course_row_short)
    var last = CourseRowInitialViewport(candidates.last(), listHeight, emptyList(), 0, listWidth)
    for (layout in candidates) {
        val intent = courseRowAdapterIntent(context, id, CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY,
            scheme, data.date, layout)
        val factory = CourseRowWidgetService.CourseRowFactory(context, intent, data)
        factory.onDataSetChanged()
        val expectedCount = data.courses.count { it.id == 0L } + data.courses.filter { it.id != 0L }.distinctBy { it.id }.size
        check(factory.getCount() == expectedCount) { "Course row measurement did not build all source rows" }
        val rows = (0 until factory.getCount()).map { requireNotNull(factory.getViewAt(it)) }
        val heights = withContext(Dispatchers.Main.immediate) {
            rows.map { remote ->
                val row = remote.apply(context, FrameLayout(context))
                row.measure(View.MeasureSpec.makeMeasureSpec(listWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                row.measuredHeight
            }
        }
        var used = 0
        for (rowHeight in heights) {
            if (used + rowHeight > listHeight) break
            used += rowHeight
            if (compact) break
        }
        last = CourseRowInitialViewport(layout, listHeight, heights,
            if (used > 0 && used < heights.sum()) listHeight - used else 0, listWidth)
        if (compact && heights.isNotEmpty() && listHeight >= heights.first()) {
            val spare = (listHeight - heights.max()).coerceAtLeast(0)
            val top = minOf(spare / 2, (12 * context.resources.displayMetrics.density).roundToInt())
            return last.copy(bottomPadding = spare - top, topInset = top)
        }
        if (last.canShowWholeCourse) return last
    }
    return last.copy(bottomPadding = 0)
}

internal fun courseRowStartMinute(course: com.imsx3d.classy.data.entity.CourseEntity, timeJson: String): Int? =
    runCatching {
        val clock = com.imsx3d.classy.util.TimeTableUtils.effectiveCourseTime(
            course.ownTime, course.startTime, course.endTime, course.startNode, course.step, timeJson)?.first
            ?: return@runCatching null
        java.time.LocalTime.parse(clock).let { it.hour * 60 + it.minute }
    }.getOrNull()

internal suspend fun bindCalendar(context: Context, views: RemoteViews, id: Int, data: WidgetData, scheme: WidgetScheme) {
    val options = android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
    val (width, height) = RemoteViewsWidgetHelper.computeSizeDp(options)
    val scale = context.resources.configuration.fontScale
    val copy = widgetCopyContext(context)
    val wide = width >= 322 * scale && height >= 148 * scale && width >= 310
    val paper = !AppPrefs.isWidgetShowTableName(context) && height >= 132 && width >= 146 * scale
    val holiday = runCatching { com.imsx3d.classy.util.HolidayManager.dayHolidayName(copy, data.date) }.getOrNull()
    val calendar = wide && holiday.isNullOrBlank()
    with(views) {
        val inset = if (height < 140 || width < 140)
            (10 * context.resources.displayMetrics.density).roundToInt()
        else context.resources.getDimensionPixelSize(R.dimen.widget_content_inset)
        setViewPadding(R.id.widget_list_root, inset, inset, inset, inset)
        setViewVisibility(R.id.widget_calendar, if (calendar) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_list_header_date, if (calendar) View.GONE else View.VISIBLE)
        setViewVisibility(R.id.widget_small_paper, if (!calendar && paper) View.VISIBLE else View.GONE)
        if (calendar) {
            val label = data.date.format(java.time.format.DateTimeFormatter.ofPattern(
                android.text.format.DateFormat.getBestDateTimePattern(copy.resources.configuration.locales[0], "MMMEEE"),
                copy.resources.configuration.locales[0]))
            setTextViewText(R.id.widget_calendar_label, label)
            setTextViewText(R.id.widget_calendar_day, data.date.dayOfMonth.toString())
            setTextColor(R.id.widget_calendar_day, scheme.onSurface.toArgb())
            setTextColor(R.id.widget_calendar_label, scheme.onSurfaceVariant.toArgb())
        }
        if (calendar || paper) setImageViewBitmap(if (calendar) R.id.widget_calendar_paper else R.id.widget_small_paper,
            paperMark(when {
                data.loadFailed -> PaperState.Attention
                !data.hasTable -> PaperState.Waiting
                data.completedCount > 0 && (data.courses.isEmpty() ||
                    data.courses.size == data.completedCount && CompletedWidgetCourses.isRevealed(context, id, data.date)) ->
                    PaperState.Complete
                data.courses.isEmpty() -> PaperState.Rest
                else -> PaperState.Ready
            }))
    }
}
