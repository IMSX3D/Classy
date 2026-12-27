package com.imsx3d.classy.widget

import android.content.Context
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import com.imsx3d.classy.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

// Mixed row heights need different space at the two ends. Attach the gap to
// the outermost course so it scrolls away instead of covering the next one.
internal data class CourseEdges(val height: Int, val first: Int = 0, val last: Int = 0, val firstGapAfter: Int = 0)

internal fun courseEdges(available: Int, rows: List<Int>): CourseEdges {
    if (rows.sum() <= available || rows.any { it <= 0 }) return CourseEdges(available)
    fun whole(ordered: List<Int>): Int {
        var used = 0
        for (height in ordered) {
            if (used + height > available) break
            used += height
        }
        return used
    }
    // An oversized course can prevent alignment at one end without affecting the other.
    fun gap(used: Int) = if (used == 0) 0 else available - used
    // Keep all spare pixels inside the scrolling rows, never below the list.
    return CourseEdges(available, gap(whole(rows)), gap(whole(rows.asReversed())))
}

// Keep the first visible courses together. A row shared with the bottom viewport
// must not carry the top gap, or scrolling to the end would clip the previous row.
internal fun twoDayEdges(available: Int, rows: List<Int>): CourseEdges {
    val edges = courseEdges(available, rows)
    if (edges.first == 0) return edges
    var prefix = 0
    var outsideSuffix = rows.sum()
    var after = 0
    for ((index, height) in rows.withIndex()) {
        prefix += height
        if (prefix > available || outsideSuffix <= available) break
        after = index
        outsideSuffix -= height
    }
    return edges.copy(firstGapAfter = after)
}

internal data class TwoDayViewport(val height: Int, val shortRows: Boolean)

internal fun twoDayViewport(available: Int, rows: List<Int>, shortRows: List<Int>?): TwoDayViewport {
    val full = TwoDayViewport(available, false)
    if (available <= 0 || rows.any { it <= 0 } || rows.sum() <= available) return full

    fun wholeRowHeights(ordered: List<Int>): List<Int> = buildList {
        var used = 0
        for (row in ordered) {
            if (used + row > available) break
            used += row
            add(used)
        }
    }

    fun alignedHeights(heights: List<Int>): Pair<Int?, Int?> {
        // A viewport at least as tall as the largest row keeps every course reachable.
        val suffixes = wholeRowHeights(heights.asReversed()).filter { it >= heights.max() }
        val prefixes = wholeRowHeights(heights).toSet()
        return suffixes.lastOrNull { it in prefixes } to suffixes.lastOrNull()
    }

    val short = shortRows?.takeIf { it.size == rows.size && it.all { height -> height > 0 } }
    val (compactBoth, compactBottom) = alignedHeights(rows)
    if (compactBoth != null && (short == null || available - compactBoth < short.min())) {
        return TwoDayViewport(compactBoth, false)
    }
    if (short == null) return TwoDayViewport(compactBottom ?: available, false)
    if (short.sum() <= available) return TwoDayViewport(available, true)
    val (shortBoth, shortBottom) = alignedHeights(short)
    // Unequal rows may have no shared top and bottom boundary. Prefer a whole suffix.
    if (shortBoth != null) return TwoDayViewport(shortBoth, true)
    if (compactBoth != null) return TwoDayViewport(compactBoth, false)
    if (shortBottom != null) return TwoDayViewport(shortBottom, true)
    if (compactBottom != null) return TwoDayViewport(compactBottom, false)
    return TwoDayViewport(available, true)
}

internal suspend fun measureTwoDayColumns(
    context: Context, views: RemoteViews, widthDp: Int, heightDp: Int, lists: List<Int>,
): List<Pair<Int, Int>> = withContext(Dispatchers.Main.immediate) {
    val density = context.resources.displayMetrics.density
    val root = views.apply(context, FrameLayout(context))
    fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * density).roundToInt(), View.MeasureSpec.EXACTLY)
    root.measure(exact(widthDp), exact(heightDp))
    root.layout(0, 0, root.measuredWidth, root.measuredHeight)
    lists.map { root.findViewById<View>(it).let { list -> list.width to list.height } }
}

internal data class DayRows(val heights: List<Int>, val available: Int, val after: Int, val bind: (List<Int>) -> Unit)

internal fun balanceColumns(columns: List<DayRows>, density: Float) {
    val populated = columns.filter { it.heights.isNotEmpty() }
    fun dp(n: Int) = (n * density).roundToInt()
    val pairs = populated.filter { it.heights.size > 1 }
    // Align both courses to the taller row of each pair. Reserve the last few dp
    // for rounding and the bottom of a wrapped location.
    val anchor = pairs.maxOfOrNull { it.heights.first() } ?: 0
    val spare = pairs.minOfOrNull { it.available - anchor - it.heights[1] } ?: 0
    val canAlign = spare >= 0 && populated.all { it.heights.first() <= it.available } &&
        pairs.all { it.heights.size == 2 || it.after == 1 || it.heights.take(2).sum() == it.available }
    val first = (spare - dp(8)).coerceIn(0, dp(12)) / 3 - dp(4)
    val second = minOf(dp(7), spare / 2 - dp(3))
    for (column in columns) {
        val rows = column.heights
        val offsets = when {
            rows.isEmpty() || !canAlign -> emptyList()
            rows.size == 1 && pairs.isEmpty() -> listOf(((column.available - rows[0]) * 2 / 5).coerceIn(0, dp(26)))
            rows.size == 1 -> listOf(first)
            else -> listOf(first, anchor - rows[0] + second)
        }
        column.bind(offsets)
    }
}

internal suspend fun RemoteViews.prepareTwoDayViewport(
    context: Context, id: Int, list: Int, scope: String, scheme: WidgetScheme,
    day: DayData?, date: LocalDate, size: Pair<Int, Int>,
): DayRows {
    var measured = emptyList<Int>()
    val (width, height) = size
    fun adapter(layout: Int, viewport: Int, edges: CourseEdges? = null) = courseRowAdapterIntent(context, id, scope, scheme,
        date, layout, day?.completedCount ?: 0, width to viewport, edges)
    val compact = R.layout.widget_course_row_compact
    val short = R.layout.widget_course_row_short
    var edges = CourseEdges(height)
    val plan = if (day == null || day.courses.isEmpty() || width <= 0 || height <= 0) {
        TwoDayViewport(height, false)
    } else {
        suspend fun measureRows(layout: Int): List<Int>? {
            val factory = CourseRowWidgetService.CourseRowFactory(context, adapter(layout, height))
            factory.onDataSetChanged()
            val rows = (0 until factory.getCount()).mapNotNull { factory.getViewAt(it) }
            return withContext(Dispatchers.Main.immediate) {
                val parent = FrameLayout(context)
                val widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
                val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                rows.map { remote ->
                    val row = remote.apply(context, parent)
                    row.measure(widthSpec, heightSpec)
                    if (layout == short && !row.showsShortRowDetails()) return@withContext null
                    row.measuredHeight
                }
            }
        }
        val heights = measureRows(compact).orEmpty()
        measured = heights
        if (heights.sum() <= height) TwoDayViewport(height, false)
        else {
            val shortHeights = measureRows(short)
            val selected = twoDayViewport(height, heights, shortHeights)
            val rows = if (selected.shortRows) requireNotNull(shortHeights) else heights
            edges = twoDayEdges(height, rows)
            selected.copy(height = edges.height)
        }
    }
    // Reset any prior constraint when a new date, empty state or larger host fits all rows.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setViewPadding(list, 0, 0, 0, 0)
        val target = if (edges.first > 0 || edges.last > 0) height else ViewGroup.LayoutParams.MATCH_PARENT
        setViewLayoutHeight(list, target.toFloat(), TypedValue.COMPLEX_UNIT_PX)
    } else {
        setViewPadding(list, 0, 0, 0, 0)
    }
    val intent = adapter(if (plan.shortRows) short else compact, plan.height, edges)
    return DayRows(if (plan.shortRows) emptyList() else measured, height, edges.firstGapAfter) { offsets ->
        if (offsets.isNotEmpty()) intent.data = intent.data!!.buildUpon()
            .appendQueryParameter("offsets", offsets.joinToString(",")).build()
        setRemoteAdapter(list, intent)
    }
}

internal fun View.showsShortRowDetails(): Boolean =
    listOf(R.id.widget_row_time, R.id.widget_row_meta).all { id ->
        val detail = findViewById<TextView>(id)
        val textLayout = detail.layout ?: return@all false
        textLayout.width > 0 && textLayout.lineCount == 1 && textLayout.getEllipsisCount(0) == 0 &&
            textLayout.getLineEnd(0) == detail.length()
    }
