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
    val extraHeight: Int = 0,
) {
    val canShowWholeCourse: Boolean get() = rowHeights.all { it <= availableHeight - topInset - bottomPadding }
}

// A wrapped title fills the 48dp minimum row and loses the normal text inset.
// Restore it below the lesson, without moving the first title or the last screen.
private fun gapWeights(edges: CourseEdges, rows: List<Int>, density: Float) =
    List(edges.firstGapAfter + 1) { index -> if (rows[index] > (48 * density).roundToInt()) 2 else 1 }

internal fun smallCourseEdges(height: Int, rows: List<Int>, density: Float): CourseEdges {
    val full = twoDayEdges(height, rows)
    if (full.first == 0 || full.last == 0) return full
    val target = (3 * density * gapWeights(full, rows, density).sum()).roundToInt()
    // Only reclaim spare pixels common to both ends. Never sacrifice a whole lesson.
    val trim = minOf(full.first - target, full.last, height - rows.max()).coerceAtLeast(0)
    return twoDayEdges(height - trim, rows)
}

internal fun smallCourseGaps(edges: CourseEdges, rows: List<Int>, density: Float): List<Int> {
    if (edges.first == 0) return emptyList()
    val weights = gapWeights(edges, rows, density)
    var units = weights.sum()
    var remaining = edges.first
    return weights.map { weight ->
        val gap = (remaining.toFloat() * weight / units).roundToInt()
        units -= weight
        remaining -= gap
        gap
    }
}

internal data class CourseRowViewportInsets(val top: Int, val bottom: Int)

internal fun courseRowViewportInsets(
    rowHeights: List<Int>,
    availableHeight: Int,
    compact: Boolean,
    density: Float,
): CourseRowViewportInsets {
    var used = 0
    for (rowHeight in rowHeights) {
        if (used + rowHeight > availableHeight) break
        used += rowHeight
    }
    if (used == 0 || rowHeights.any { it > used }) return CourseRowViewportInsets(0, 0)
    val spare = availableHeight - used
    return if (used < rowHeights.sum()) CourseRowViewportInsets(0, spare)
    else CourseRowViewportInsets(if (compact) minOf(spare / 2, (12 * density).roundToInt()) else 0, 0)
}

internal suspend fun courseRowViewportSkeleton(
    context: Context, id: Int, data: WidgetData, scheme: WidgetScheme,
): RemoteViews {
    val showName = AppPrefs.isWidgetShowTableName(context)
    val headerName = runCatching {
        (WidgetTableResolver.resolveBoundTable(id) ?: WidgetTableResolver.resolveCurrentTable())?.name
    }.getOrNull().orEmpty()
    return RemoteViews(context.packageName, R.layout.widget_course_list).apply {
        setTextViewText(R.id.widget_list_header, headerName)
        setViewVisibility(R.id.widget_list_header, if (showName) View.VISIBLE else View.GONE)
        bindCourseRowHeader(context, this, id, data, scheme)
    }
}

internal suspend fun measureCourseRowInitialViewport(
    context: Context,
    id: Int,
    options: Bundle,
    data: WidgetData,
    scheme: WidgetScheme,
): CourseRowInitialViewport {
    val compact = RemoteViewsWidgetHelper.courseSizeDp(context, options).first < 240
    val skeleton = courseRowViewportSkeleton(context, id, data, scheme)
    // ListView construction requires a Looper even for a detached measurement tree.
    val (listWidth, listHeight, spareInset) = withContext(Dispatchers.Main.immediate) {
        val root = skeleton.apply(context, FrameLayout(context))
        val (widthDp, heightDp) = RemoteViewsWidgetHelper.courseSizeDp(context, options)
        val density = context.resources.displayMetrics.density
        val width = (widthDp * density).roundToInt().coerceAtLeast(1)
        val height = (heightDp * density).roundToInt().coerceAtLeast(1)
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, width, height)
        val list = root.findViewById<ListView>(R.id.widget_course_list)
        val calendar = root.findViewById<View>(R.id.widget_calendar)
        val inset = if ((compact || calendar.visibility == View.VISIBLE) && data.completedCount > 0)
            root.findViewById<View>(R.id.widget_list_root).paddingBottom else 0
        Triple(list.width.coerceAtLeast(1), list.height, inset)
    }
    val narrow = listWidth / context.resources.displayMetrics.density / context.resources.configuration.fontScale < 204f
    val candidates = if (compact || narrow) listOf(R.layout.widget_course_row_compact, R.layout.widget_course_row_short)
        else listOf(R.layout.widget_course_row_today, R.layout.widget_course_row_compact, R.layout.widget_course_row_short)
    var last = CourseRowInitialViewport(candidates.last(), listHeight, emptyList(), 0, listWidth)
    for (layout in candidates) {
        val intent = courseRowAdapterIntent(context, id, CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY,
            scheme, data.date, layout, viewportSize = listWidth to listHeight)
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
                // The inline layout trades height for width. Never let that hide the room.
                if (layout == R.layout.widget_course_row_short && !row.showsShortRowDetails()) {
                    return@withContext null
                }
                row.measuredHeight
            }
        } ?: continue // Keep the measured stacked layout, including any scrollable overflow.
        // Reclaim only the exact shortfall for another whole course. Keep row spacing,
        // calendar position and the completed control unchanged.
        val extra = if ((compact || layout == R.layout.widget_course_row_today) && spareInset > 0)
            heights.runningFold(0, Int::plus).firstOrNull { it > listHeight }
                ?.minus(listHeight)?.takeIf { it in 1..spareInset } ?: 0 else 0
        val insets = courseRowViewportInsets(heights, listHeight + extra, compact,
            context.resources.displayMetrics.density)
        last = CourseRowInitialViewport(layout, listHeight + extra, heights, insets.bottom, listWidth,
            insets.top, extra)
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

internal suspend fun bindCourseRowHeader(context: Context, views: RemoteViews, id: Int, data: WidgetData, scheme: WidgetScheme, extraHeight: Int = 0) {
    val options = android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
    val (width, height) = RemoteViewsWidgetHelper.courseSizeDp(context, options)
    val scale = context.resources.configuration.fontScale
    val copy = widgetCopyContext(context)
    val wide = width >= 322 * scale && height >= 148 * scale && width >= 310
    val showName = AppPrefs.isWidgetShowTableName(context)
    val holiday = runCatching { com.imsx3d.classy.util.HolidayManager.dayHolidayName(copy, data.date) }.getOrNull()
    val calendar = wide && holiday.isNullOrBlank()
    with(views) {
        val completed = data.completedCount > 0
        val density = context.resources.displayMetrics.density
        val small = width < 240
        // A 48dp completion action must not consume the only visible course.
        // Keep it available on an empty day so completed courses can still be opened.
        val coursesOnly = data.courses.isNotEmpty() && !wide &&
            height < (if (completed) 102 else 80) * scale
        val inset = if (height < 140 || width < 140) (10 * density).roundToInt()
        else context.resources.getDimensionPixelSize(R.dimen.widget_content_inset)
        val vertical = when {
            completed && height < 120 * scale -> (6 * density).roundToInt()
            small && height < 170 * scale -> minOf(inset, (11 * density).roundToInt())
            else -> inset
        }
        val side = when {
            small && width >= 146 && width < 190 * scale && height >= 120 -> (14 * density).roundToInt()
            small && width >= 120 * scale -> maxOf(inset, (15 * density).roundToInt())
            else -> inset
        }
        val headingInset = if (small) (3 * density).roundToInt() else 0
        // The completion control is now above the list. Its own 48dp hit area
        // supplies the top inset without reserving a second band below the rows.
        val top = if (coursesOnly || (completed && !showName)) 0 else vertical
        val bottom = when {
            coursesOnly -> 0
            small && completed && !showName && height in 146..169 && scale <= 1f -> minOf(vertical, (10 * density).roundToInt())
            completed && !showName && (height < 170 * scale || (small && width < 190 * scale)) -> minOf(vertical, (8 * density).roundToInt())
            else -> vertical
        }
        setViewPadding(R.id.widget_list_root, side, top, side, bottom - extraHeight)
        setViewPadding(R.id.widget_calendar, 0, 0, 0, extraHeight)
        setViewPadding(R.id.widget_course_heading, headingInset, headingInset, 0,
            ((if (small) 1 else 4) * density).roundToInt())
        setViewVisibility(R.id.widget_calendar, if (calendar) View.VISIBLE else View.GONE)
        val dateLabel = widgetTodayHeaderText(copy, data.date, holiday)
        val metrics = context.resources.displayMetrics
        val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        fun fits(label: CharSequence, size: Float, reservedDp: Int): Boolean {
            paint.textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, size, metrics)
            return android.text.Layout.getDesiredWidth(label, paint) + reservedDp * density <= width * density - 2 * side
        }
        val paper = !showName && height >= 132 && (width >= 146 * scale ||
            (small && holiday.isNullOrBlank() && fits(dateLabel, 12f, 35)))
        if (data.hasTable && !data.loadFailed && data.isToday && data.courses.isEmpty() &&
            copy.resources.configuration.locales[0].language == "zh" &&
            !fits(widgetEmptyDayText(copy, data.completedCount, true), 13f, 2)) {
            setTextViewText(R.id.widget_list_empty, copy.getString(
                if (completed) R.string.widget_column_done else R.string.widget_column_free))
        }
        val lift = when {
            !data.hasTable || data.loadFailed || showName || height < 140 -> 0
            completed -> 12
            else -> 9
        }
        setViewPadding(R.id.widget_list_empty, 0, 0, 0, (2 * lift * density).roundToInt())
        setTextViewText(R.id.widget_list_header_date, dateLabel)
        setViewVisibility(R.id.widget_course_heading, if (coursesOnly || (completed && !showName)) View.GONE else View.VISIBLE)
        setViewVisibility(R.id.widget_list_header_date, if (calendar) View.GONE else View.VISIBLE)
        setViewVisibility(R.id.widget_small_paper, if (!calendar && paper) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_paper_space, if (!calendar && paper) View.VISIBLE else View.GONE)
        CompletedWidgetCourses.footer(copy, this, id, if (coursesOnly) 0 else data.completedCount, scheme, data.date,
            prefix = dateLabel.takeUnless { calendar || showName })
        // The action starts at y=0. An opaque rectangle would cover the curved corners.
        setInt(R.id.widget_completed_footer, "setBackgroundColor", android.graphics.Color.TRANSPARENT)
        val day = widgetWeekdayText(copy, data.date)
        val compact = small && completed && !coursesOnly && !showName && !calendar && holiday.isNullOrBlank()
        // Reserve the paper slot (26dp), chevron (8dp), gap (3dp) and pixel rounding.
        val regular = compact && fits(CompletedWidgetCourses.compactLabel(copy, day, data.completedCount, false), 12f, 38)
        val tight = compact && !regular && copy.resources.configuration.locales[0].language == "zh" &&
            fits(CompletedWidgetCourses.compactLabel(copy, day, data.completedCount, true), 11f, 38)
        val inline = regular || tight
        setViewVisibility(R.id.widget_completed_paper, if (inline) View.VISIBLE else View.GONE)
        val remaining = data.courses.size - if (CompletedWidgetCourses.isRevealed(context, id, data.date)) data.completedCount else 0
        val showRemaining = calendar && completed && remaining > 0 && !showName && width >= 334 * scale
        setViewVisibility(R.id.widget_remaining, if (showRemaining) View.VISIBLE else View.GONE)
        if (showRemaining) {
            setTextViewText(R.id.widget_remaining, copy.getString(R.string.widget_today_remaining, remaining))
            setTextColor(R.id.widget_remaining, scheme.onSurfaceVariant.toArgb())
        }
        val footerInset = if (inline) 0 else (4 * density).roundToInt()
        // Resize the header itself so the list receives the released space. Restore
        // its full height when the host reapplies a taller or multiline layout.
        val shortHeader = inline && height < 170 * scale && scale <= 1f
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            setViewLayoutHeight(R.id.widget_completed_footer, if (shortHeader) 44f else 48f,
                android.util.TypedValue.COMPLEX_UNIT_DIP)
        }
        val shift = when {
            shortHeader && height >= 146 -> (11 * density).roundToInt()
            tight -> (7 * density).roundToInt()
            inline -> (13 * density).roundToInt()
            else -> 0
        }
        setViewPadding(R.id.widget_completed_paper_slot, 0, shift, if (inline) (4 * density).roundToInt() else 0, 0)
        setTextViewTextSize(R.id.widget_completed_footer, android.util.TypedValue.COMPLEX_UNIT_SP, if (regular) 12f else 11f)
        val endInset = when {
            inline -> (26 * density).roundToInt()
            showRemaining -> (80 * density * scale).roundToInt()
            else -> footerInset
        }
        setViewPadding(R.id.widget_completed_footer, footerInset, shift, endInset, 0)
        // The label hugs the chevron. Its parent keeps the entire header tappable.
        if (completed && !coursesOnly) {
            setOnClickPendingIntent(R.id.widget_completed_hit, CompletedWidgetCourses.toggleIntent(context, id, data.date))
        }
        if (inline) {
            CompletedWidgetCourses.bindCompact(this, R.id.widget_completed_footer, copy, day, data.completedCount,
                CompletedWidgetCourses.isRevealed(context, id, data.date), scheme.onSurface.toArgb(), tight)
        } else {
            setTextViewCompoundDrawablesRelative(R.id.widget_completed_footer, 0, 0, 0, 0)
        }
        if (calendar) {
            val label = data.date.format(java.time.format.DateTimeFormatter.ofPattern(
                android.text.format.DateFormat.getBestDateTimePattern(copy.resources.configuration.locales[0], "MMMEEE"),
                copy.resources.configuration.locales[0]))
            setTextViewText(R.id.widget_calendar_label, label)
            setTextViewText(R.id.widget_calendar_day, data.date.dayOfMonth.toString())
            setTextColor(R.id.widget_calendar_day, scheme.onSurface.toArgb())
            setTextColor(R.id.widget_calendar_label, scheme.onSurfaceVariant.toArgb())
        }
        if (calendar || paper || inline) setImageViewBitmap(when {
            calendar -> R.id.widget_calendar_paper
            inline -> R.id.widget_completed_paper
            else -> R.id.widget_small_paper
        },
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
