package com.imsx3d.classy.widget

import com.imsx3d.classy.util.CourseCompletion
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.Log
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.TimeTableUtils

internal data class CourseRowPalette(
    val isDark: Boolean,
    val primary: Int,
    val name: Int,
    val detail: Int
) {
    companion object {
        private const val EXTRA_PALETTE = "course_row_palette"

        fun from(scheme: WidgetScheme) = CourseRowPalette(
            scheme.isDark, scheme.primary.toArgb(), scheme.onSurface.toArgb(),
            scheme.onSurfaceVariant.toArgb()
        )

        fun read(intent: Intent): CourseRowPalette? {
            val values = intent.getIntArrayExtra(EXTRA_PALETTE)?.takeIf { it.size == 4 } ?: return null
            return CourseRowPalette(values[0] != 0, values[1], values[2], values[3])
        }
    }

    fun bind(intent: Intent, widgetId: Int, scope: String, surface: Int, date: LocalDate) {
        val values = intArrayOf(if (isDark) 1 else 0, primary, name, detail)
        intent.putExtra(EXTRA_PALETTE, values)
        intent.data = Uri.Builder().scheme("classy-course-row").authority("adapter")
            .appendPath(widgetId.toString()).appendPath(scope).appendPath(date.toString())
            .appendPath(values.joinToString("_") + "_" + surface).build()
    }
}

internal fun courseRowAdapterIntent(
    context: Context,
    widgetId: Int,
    scope: String,
    scheme: WidgetScheme,
    date: LocalDate,
    rowLayout: Int = 0,
    completedCount: Int = 0,
    viewportSize: Pair<Int, Int>? = null,
    edges: CourseEdges? = null,
    gaps: List<Int> = emptyList(),
): Intent = Intent(context, CourseRowWidgetService::class.java).apply {
    putExtra(CourseRowWidgetService.CourseRowFactory.EXTRA_WIDGET_ID, widgetId)
    putExtra(CourseRowWidgetService.CourseRowFactory.EXTRA_SCOPE, scope)
    CourseRowPalette.from(scheme).bind(this, widgetId, scope, scheme.bg.toArgb(), date)
    putExtra(CourseRowWidgetService.CourseRowFactory.EXTRA_ROW_LAYOUT, rowLayout)
    viewportSize?.let { putExtra(CourseRowWidgetService.CourseRowFactory.EXTRA_LIST_WIDTH, it.first) }
    data = data!!.buildUpon().appendQueryParameter("row_layout", rowLayout.toString())
        .appendQueryParameter("completed_count", completedCount.toString())
        // Hosts reuse a matching adapter and its old scroll offset even after a resize.
        .apply { viewportSize?.let { (w, h) -> appendQueryParameter("viewport", "${w}x$h") } }
        .apply { if (edges != null && (edges.first != 0 || edges.last != 0)) {
            if (gaps.isNotEmpty()) appendQueryParameter("gaps", gaps.joinToString(","))
            if (edges.firstGapAfter > 0) appendQueryParameter("gap_after", edges.firstGapAfter.toString())
            appendQueryParameter("first_gap", edges.first.toString())
            appendQueryParameter("last_gap", edges.last.toString())
        } }
        .appendQueryParameter("revealed", CompletedWidgetCourses.isRevealed(context, widgetId, date).toString()).build()
}

class CourseRowWidgetService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        CourseRowFactory(applicationContext, intent)

    class CourseRowFactory(
        private val context: Context,
        intent: Intent,
        private val todayData: WidgetData? = null,
    ) : RemoteViewsFactory {

        companion object {
            private const val TAG = "CourseRowWidget"
            const val EXTRA_WIDGET_ID = "widget_id"
            const val EXTRA_SCOPE = "scope"
            const val EXTRA_LIST_WIDTH = "list_width"
            const val EXTRA_ROW_LAYOUT = "row_layout"
            const val SCOPE_TODAY = "today"
            const val SCOPE_TWODAY = "twoday"
            const val SCOPE_LEFT = "twoday_left"
            const val SCOPE_RIGHT = "twoday_right"
        }

        private val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, -1)
        private val scope = intent.getStringExtra(EXTRA_SCOPE) ?: SCOPE_TODAY
        private val boundPalette = CourseRowPalette.read(intent)
        private val rowLayout = intent.getIntExtra(EXTRA_ROW_LAYOUT, 0).takeIf {
            (scope == SCOPE_TODAY && it == R.layout.widget_course_row_today) ||
                it == R.layout.widget_course_row || it == R.layout.widget_course_row_compact || it == R.layout.widget_course_row_short
        } ?: if (scope == SCOPE_LEFT || scope == SCOPE_RIGHT ||
            android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetInfo(widgetId)?.provider?.className == TodaySmallWidgetReceiver::class.java.name)
            R.layout.widget_course_row_compact else R.layout.widget_course_row
        private val compactRows = rowLayout != R.layout.widget_course_row && rowLayout != R.layout.widget_course_row_today
        private val gaps = intent.data?.getQueryParameter("gaps")?.split(',')?.mapNotNull { it.toIntOrNull() }.orEmpty()
        private val offsets = intent.data?.getQueryParameter("offsets")?.split(',')?.mapNotNull { it.toIntOrNull() }.orEmpty()
        private val firstGapAfter = intent.data?.getQueryParameter("gap_after")?.toIntOrNull() ?: 0
        private val firstGap = intent.data?.getQueryParameter("first_gap")?.toIntOrNull() ?: 0
        private val lastGap = intent.data?.getQueryParameter("last_gap")?.toIntOrNull() ?: 0
        private val listWidth = intent.getIntExtra(EXTRA_LIST_WIDTH, 0)

        private fun widgetDimensions(): Pair<Int, Int> {
            val options = android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId)
            return RemoteViewsWidgetHelper.courseSizeDp(context, options)
        }

        private val smallToday get() = scope == SCOPE_TODAY && dimensions.first in 1 until 240
        private var dimensions = 0 to 0

        private data class Row(
            val id: Long,
            val name: String,
            val meta: String,
            val time: String,
            val barColor: Int,
            val period: String,
            val nameColor: Int,
            val metaColor: Int,
            val originalTime: String?
        )

        private data class Slice(
            val label: String?,
            val date: LocalDate,
            val courses: List<CourseEntity>,
            val timeJson: String
        )

        @Volatile
        private var rows: List<Row> = emptyList()

        override fun onCreate() {}

        override fun onDestroy() {}

        override fun onDataSetChanged() {
            try {
                val appearanceToken = com.imsx3d.classy.data.StudioCommitGate.token()
                if (compactRows) dimensions = widgetDimensions()
                val next = buildRows()
                com.imsx3d.classy.data.StudioCommitGate.publishIfCurrent(appearanceToken) { rows = next }
            } catch (t: Throwable) {
                Log.e(TAG, "onDataSetChanged failed id=$widgetId scope=$scope", t)
            }
        }

        private fun buildRows(): List<Row> {
            val copy = widgetCopyContext(context)
            val palette: CourseRowPalette
            val slices: List<Slice>
            val courseColors: WidgetCourseColors
            if (scope in setOf(SCOPE_TWODAY, SCOPE_LEFT, SCOPE_RIGHT)) {
                val d = TwoDayWidgetReceiver.loadDataSync(context, widgetId)
                palette = paletteFor(d.themeKey, d.isDark)
                courseColors = WidgetCourseColors(context,d.colorCourses,palette.isDark,Color(palette.primary),
                    com.imsx3d.classy.util.CourseAppearance.BAR)
                val selectedDays = when (scope) {
                    SCOPE_LEFT -> d.days.take(1)
                    SCOPE_RIGHT -> d.days.drop(1).take(1)
                    else -> d.days
                }
                val firstDate = d.days.firstOrNull()?.date
                slices = selectedDays.map { day ->
                    val label = if (scope == SCOPE_TWODAY && firstDate != null)
                        widgetTwoDayTitle(copy, day.date, firstDate, includeDate = false) else null
                    Slice(label, day.date, day.courses, day.timeJson)
                }
            } else {
                val d = todayData ?: TodayWidgetReceiver.loadDataSync(context, widgetId)
                palette = paletteFor(d.themeKey, d.isDark)
                courseColors = WidgetCourseColors(context,d.colorCourses,palette.isDark,Color(palette.primary),
                    com.imsx3d.classy.util.CourseAppearance.BAR)
                slices = listOf(Slice(null, d.date, d.courses, d.timeJson))
            }
            val now = LocalDateTime.now()
            return slices.flatMap { slice ->
                val holiday = com.imsx3d.classy.util.ScheduleHolidaySnapshot.load(context, slice.date.toString(), 1)
                val seen = HashSet<Long>()
                val ordered = slice.courses.filter { it.id == 0L || seen.add(it.id) }.let { courses ->
                    if (scope == SCOPE_TODAY) courses.sortedWith(
                        compareBy<CourseEntity> { courseRowStartMinute(it, slice.timeJson) ?: Int.MAX_VALUE }
                            .thenBy { it.startNode }.thenBy { it.id })
                    else courses.sortedBy { it.startNode }
                }
                val conflicts = com.imsx3d.classy.util.ConflictLayoutEngine.findClusters(ordered, slice.timeJson)
                    .flatMap { it.courses }.toSet()
                ordered
                    .map { course ->
                        val current = if (compactRows && slice.date == now.toLocalDate())
                            widgetLesson(course, slice.date, slice.timeJson)?.takeIf { it.isLive(now) }
                        else null
                        rowFor(copy, slice.label, course, course in conflicts, slice.timeJson, courseColors, palette,
                            CourseCompletion.isCompleted(course, slice.date, slice.timeJson, now),
                            holiday.grey(slice.date, com.imsx3d.classy.util.AppPrefs.getHolidayTransfers(context, course.tableId)),
                            current?.let { copy.getString(R.string.widget_ends_at, it.end.toString().take(5)) })
                    }
            }
        }

        private fun paletteFor(themeKey: String, isDark: Boolean): CourseRowPalette =
            boundPalette ?: CourseRowPalette.from(resolveSchemePublic(context, themeKey, isDark))

        private fun rowFor(
            copy: Context,
            dayLabel: String?,
            course: CourseEntity,
            conflict: Boolean,
            timeJson: String,
            courseColors: WidgetCourseColors,
            palette: CourseRowPalette,
            completed: Boolean,
            holidayGrey: Boolean,
            liveTime: String?,
        ): Row {
            val skin = courseColors.skin(course,completed,holidayGrey)
            val name = if (com.imsx3d.classy.util.AppPrefs.isWidgetUseAlias(context) && course.alias.isNotBlank()) course.alias else course.courseName
            val compact = compactRows
            val place = (if (compact) listOf(course.room) else listOf(course.room, course.teacher)).filter { it.isNotBlank() }
            val meta = buildString {
                if (dayLabel != null) {
                    append(dayLabel)
                    if (place.isNotEmpty()) append(" · ")
                }
                append(place.joinToString(" · "))
            }
            val clock = TimeTableUtils.courseTimeString(
                course.startNode, course.step, timeJson,
                course.ownTime, course.startTime, course.endTime
            )
            val time = widgetRowTimeText(copy, course.startNode, course.startNode + course.step - 1,
                if (compactRows) clock?.replace('-', '–') else clock, true)
            return Row(
                id = course.id,
                name = if (conflict) "! $name" else name,
                meta = meta.ifBlank { "—" },
                time = liveTime ?: time,
                period = if (clock.isNullOrBlank()) "" else widgetRowTimeText(copy, course.startNode,
                    course.startNode + course.step - 1, null, false),
                barColor = (skin.stripe ?: skin.fill).toArgb(),
                nameColor = palette.name,
                metaColor = palette.detail,
                originalTime = if (liveTime != null) time else null
            )
        }

        override fun getCount(): Int = rows.size

        override fun getViewAt(position: Int): RemoteViews? {
            val r = rows.getOrNull(position) ?: return null
            val layout = if (boundPalette?.isDark == true) when (rowLayout) {
                R.layout.widget_course_row_compact -> R.layout.widget_course_row_compact_semibold
                R.layout.widget_course_row_short -> R.layout.widget_course_row_short_semibold
                else -> rowLayout
            } else rowLayout
            val views = RemoteViews(context.packageName, layout)
            views.apply {
                if (rowLayout != R.layout.widget_course_row) {
                    val gap = when {
                        position == rows.lastIndex -> lastGap
                        position in gaps.indices -> gaps[position]
                        position == firstGapAfter -> firstGap
                        else -> 0
                    }
                    // Keep the first title anchored when a few pixels remain below the group.
                    val anchored = scope == SCOPE_LEFT || scope == SCOPE_RIGHT || smallToday
                    val before = if (position <= firstGapAfter && anchored) 0 else gap / 2
                    // Move spare pixels inside the row, preserving both scroll anchors.
                    val lead = offsets.getOrNull(position)?.minus((4 * context.resources.displayMetrics.density).roundToInt())?.coerceAtLeast(0) ?: 0
                    setViewPadding(R.id.widget_row_edge, 0, before + lead, 0, (gap - before - lead).coerceAtLeast(0))
                }
                setTextViewText(R.id.widget_row_name, r.name)
                setTextViewText(R.id.widget_row_meta, r.meta)
                val clockColor = if (r.originalTime != null) liveClockColor(boundPalette?.isDark == true)
                else if (compactRows) androidx.core.graphics.ColorUtils.blendARGB(
                    r.metaColor, r.nameColor, .52f) else r.nameColor
                fun bindDetail(detail: android.text.SpannableString) {
                    detail.setSpan(android.text.style.ForegroundColorSpan(clockColor), 0, r.time.length,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setTextViewText(R.id.widget_row_time, detail)
                }
                setTextViewText(R.id.widget_row_time, r.time)
                setInt(R.id.widget_row_root, "setBackgroundColor", AndroidColor.TRANSPARENT)
                if (!compactRows || rowLayout == R.layout.widget_course_row_short) {
                    setInt(R.id.widget_row_bar, "setBackgroundColor", r.barColor)
                } else {
                    val single = scope == SCOPE_TODAY
                    val scale = context.resources.configuration.fontScale
                    if (single) {
                        val cramped = dimensions.first < 125 * scale || dimensions.second < 120 * scale
                        val shortCard = dimensions.second < 170 * scale
                        val smallCard = smallToday && !cramped && (shortCard || dimensions.first < 190 * scale)
                        val paddingDp = if (cramped || smallCard) 0 else if (shortCard) 2 else 4
                        val padding = (paddingDp * context.resources.displayMetrics.density).roundToInt()
                        val detailSize = if (smallCard) 11f else if (cramped || shortCard) 12f else 13f
                        val metrics = context.resources.displayMetrics
                        val paint = android.text.TextPaint().apply {
                            textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, detailSize, metrics)
                        }
                        // The launcher may give the row more width than its option bundle reports.
                        // Let TextView wrap short room codes at the space in either direction.
                        val roomCode = r.meta.isNotEmpty() && r.meta.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' } &&
                            paint.measureText(r.meta) <= paint.measureText(r.time)
                        val lineWidth = paint.measureText(r.time + "  " + r.meta)
                        val lineFit = (listWidth - 2 * metrics.density) / lineWidth.coerceAtLeast(1f)
                        val snug = smallCard && lineFit >= 0.92f && lineFit < 1f
                        val inline = roomCode || lineFit >= 1f || snug
                        // Bias single-line content upward inside the existing 48dp minimum row.
                        val balance = smallCard && scale <= 1f && dimensions.second in 146..169 &&
                            inline && dimensions.first >= 146 && paint.apply {
                                textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 15f, metrics)
                                typeface = android.graphics.Typeface.DEFAULT_BOLD
                            }.measureText(r.name) <= listWidth - 2 * metrics.density
                        val lowerInset = if (balance) (4 * metrics.density).roundToInt() else padding
                        setViewPadding(R.id.widget_row_root, 0, padding, 0, lowerInset)
                        setInt(R.id.widget_row_name, "setMaxLines", if (cramped) 1 else 2)
                        setTextViewTextSize(R.id.widget_row_name, android.util.TypedValue.COMPLEX_UNIT_SP, if (cramped) 14f else if (smallCard) 15f else 16f)
                        setTextViewTextSize(R.id.widget_row_time, android.util.TypedValue.COMPLEX_UNIT_SP, detailSize)
                        setViewVisibility(R.id.widget_row_meta, android.view.View.GONE)
                        setInt(R.id.widget_row_time, "setMaxLines", 2)
                        val detail = android.text.SpannableString(r.time + (if (inline) "  " else "\n") + r.meta)
                        if (snug) detail.setSpan(android.text.style.ScaleXSpan(lineFit), 0, detail.length,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        // Keep the time at its normal width for longer rooms. Fit a modest room overflow without
                        // adding a third line that would push the next class below the viewport.
                        val roomWidth = paint.measureText(r.meta)
                        if (!inline && listWidth > 0 && roomWidth > listWidth) {
                            val fit = (listWidth - metrics.density * 2) / roomWidth
                            if (fit >= 0.85f) detail.setSpan(android.text.style.ScaleXSpan(fit),
                                detail.length - r.meta.length, detail.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        bindDetail(detail)
                    } else {
                        val metrics = context.resources.displayMetrics
                        val pad = (4 * metrics.density).roundToInt()
                        // Redistribute the existing vertical padding without changing scroll bounds.
                        val lift = offsets.getOrNull(position)?.let { -it.coerceIn(-pad, pad) } ?: when {
                            scale > 1f || dimensions.second < 146 -> 0
                            dimensions.second in 160..190 && position == 0 -> pad
                            dimensions.second in 160..190 && position == 1 -> -pad
                            position == 0 -> pad / 2
                            else -> 0
                        }
                        setViewPadding(R.id.widget_row_root, 0, pad - lift, 0, pad + lift)
                        // Match the small card's secondary type in equally narrow day columns.
                        val narrow = (scope == SCOPE_LEFT || scope == SCOPE_RIGHT) &&
                            scale <= 1f && listWidth in 1..(130 * metrics.density).roundToInt()
                        val size = if (narrow) 11f else 12f
                        val paint = android.text.TextPaint().apply {
                            textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, size, metrics)
                        }
                        val line = r.time + "  " + r.meta
                        val fit = (listWidth - 2 * metrics.density) / paint.measureText(line).coerceAtLeast(1f)
                        val snug = narrow && fit >= 0.92f && fit < 1f
                        val stack = fit < 1f && !snug
                        val detail = android.text.SpannableString(if (stack) r.time + "\n" + r.meta else line)
                        if (snug) detail.setSpan(android.text.style.ScaleXSpan(fit), 0, detail.length,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        setTextViewTextSize(R.id.widget_row_time, android.util.TypedValue.COMPLEX_UNIT_SP, size)
                        setViewVisibility(R.id.widget_row_meta, android.view.View.GONE)
                        setInt(R.id.widget_row_time, "setMaxLines", if (stack) 2 else 1)
                        bindDetail(detail)
                        setInt(R.id.widget_row_name, "setMaxLines", if (dimensions.second < 128 * scale) 1 else 2)
                    }
                }
                if (!compactRows) {
                    if (rowLayout == R.layout.widget_course_row_today) {
                        setViewVisibility(R.id.widget_row_period, if (r.period.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE)
                    }
                    setTextViewText(R.id.widget_row_period, r.period)
                    setTextColor(R.id.widget_row_period, r.metaColor)
                }
                setTextColor(R.id.widget_row_name, r.nameColor)
                setTextColor(R.id.widget_row_meta, r.metaColor)
                setTextColor(R.id.widget_row_time, if (rowLayout == R.layout.widget_course_row_compact) r.metaColor else clockColor)
                val name = if (r.name.startsWith("! ")) widgetCopyContext(context).getString(R.string.import_conflicts) +
                    ", " + r.name.drop(2) else r.name
                setContentDescription(R.id.widget_row_root, listOfNotNull(name, r.originalTime, r.time, r.meta).joinToString(", "))
                setOnClickFillInIntent(R.id.widget_row_root, Intent())
            }
            return views
        }

        override fun getLoadingView(): RemoteViews? = null

        override fun getViewTypeCount(): Int = 1

        override fun getItemId(position: Int): Long =
            if (hasStableIds()) rows.getOrNull(position)?.id ?: -1L else position.toLong()

        override fun hasStableIds(): Boolean = scope != SCOPE_TWODAY
    }
}

internal fun liveClockColor(dark: Boolean) = if (dark) 0xff83baff.toInt() else 0xff1967cc.toInt()

internal enum class PaperState { Ready, Reading, Waiting, Attention, Complete, Rest }

internal fun paperMark(state: PaperState, tomorrow: Boolean = false): android.graphics.Bitmap {
    val b = android.graphics.Bitmap.createBitmap(144, 132, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(b)
    c.scale(3f, 3f)
    c.rotate(when {
        state == PaperState.Attention -> 0f
        tomorrow -> 9f
        state == PaperState.Waiting -> -15f
        else -> -9f
    }, 24f, 22f)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    p.color = when {
        state == PaperState.Attention -> 0xffad4d28.toInt()
        tomorrow -> 0xff7656ce.toInt()
        else -> 0xff1967cc.toInt()
    }
    val sheet = android.graphics.Path().apply {
        moveTo(12f, 4f); lineTo(29f, 4f); lineTo(40f, 15f); lineTo(40f, 34f)
        quadTo(40f, 40f, 34f, 40f); lineTo(12f, 40f); quadTo(6f, 40f, 6f, 34f)
        lineTo(6f, 10f); quadTo(6f, 4f, 12f, 4f); close()
    }
    c.drawPath(sheet, p)
    p.color = 0x99ffffff.toInt()
    c.drawPath(android.graphics.Path().apply {
        moveTo(29f, 4f); lineTo(29f, 11f); quadTo(29f, 15f, 33f, 15f); lineTo(40f, 15f); close()
    }, p)
    p.color = AndroidColor.WHITE
    p.strokeCap = android.graphics.Paint.Cap.ROUND
    p.strokeWidth = 3.4f
    for (x in listOf(18f, 28f)) {
        if (state == PaperState.Complete || state == PaperState.Rest) {
            val smile = state == PaperState.Complete
            val edge = if (smile) 25f else 23f
            p.style = android.graphics.Paint.Style.STROKE
            c.drawPath(android.graphics.Path().apply {
                moveTo(x - 2.5f, edge)
                quadTo(x, if (smile) 18f else 28f, x + 2.5f, edge)
            }, p)
        } else if (state == PaperState.Waiting) c.drawLine(x, 24f, x + 2f, 23f, p)
        else if (state == PaperState.Attention) c.drawLine(x, 20f, x, 26f, p)
        else if (state == PaperState.Reading) c.drawLine(x + 2f, 24f, x + 2f, 27f, p)
        else if (tomorrow && x == 28f) {
            c.drawLine(x - 2f, 21f, x + 1f, 23f, p)
            c.drawLine(x + 1f, 23f, x - 2f, 25f, p)
        } else c.drawLine(x, 21f, x, 25f, p)
    }
    return b
}
