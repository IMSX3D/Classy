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
): Intent = Intent(context, CourseRowWidgetService::class.java).apply {
    putExtra(CourseRowWidgetService.CourseRowFactory.EXTRA_WIDGET_ID, widgetId)
    putExtra(CourseRowWidgetService.CourseRowFactory.EXTRA_SCOPE, scope)
    CourseRowPalette.from(scheme).bind(this, widgetId, scope, scheme.bg.toArgb(), date)
    putExtra(CourseRowWidgetService.CourseRowFactory.EXTRA_ROW_LAYOUT, rowLayout)
    if (scope == CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY) {
        data = data!!.buildUpon().appendQueryParameter("row_layout", rowLayout.toString())
            .appendQueryParameter("completed", CompletedWidgetCourses.isRevealed(context, widgetId, date).toString()).build()
    }
}

class CourseRowWidgetService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        CourseRowFactory(applicationContext, intent)

    class CourseRowFactory(
        private val context: Context,
        intent: Intent,
        private val todayData: WidgetData? = null,
        private val twoDayData: TwoDayData? = null,
    ) : RemoteViewsFactory {

        companion object {
            private const val TAG = "CourseRowWidget"
            const val EXTRA_WIDGET_ID = "widget_id"
            const val EXTRA_SCOPE = "scope"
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
            it == R.layout.widget_course_row || it == R.layout.widget_course_row_compact || it == R.layout.widget_course_row_short
        } ?: if (scope == SCOPE_LEFT || scope == SCOPE_RIGHT ||
            android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetInfo(widgetId)?.provider?.className == TodaySmallWidgetReceiver::class.java.name)
            R.layout.widget_course_row_compact else R.layout.widget_course_row
        private val compactRows = rowLayout != R.layout.widget_course_row

        private fun widgetDimensions(): Pair<Int, Int> {
            val options = android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId)
            return RemoteViewsWidgetHelper.computeSizeDp(options)
        }

        private var dimensions = 0 to 0

        private data class Row(
            val id: Long,
            val name: String,
            val meta: String,
            val time: String,
            val barColor: Int,
            val period: String,
            val nameColor: Int,
            val metaColor: Int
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
                val d = twoDayData ?: TwoDayWidgetReceiver.loadDataSync(context, widgetId)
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
                    .map { rowFor(copy, slice.label, it, it in conflicts, slice.timeJson, courseColors, palette, CourseCompletion.isCompleted(it, slice.date, slice.timeJson, now), holiday.grey(slice.date, com.imsx3d.classy.util.AppPrefs.getHolidayTransfers(context, it.tableId))) }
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
            holidayGrey: Boolean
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
            return Row(
                id = course.id,
                name = if (conflict) "! $name" else name,
                meta = meta.ifBlank { "—" },
                time = widgetRowTimeText(copy, course.startNode, course.startNode + course.step - 1, clock, true),
                period = if (clock.isNullOrBlank()) "" else widgetRowTimeText(copy, course.startNode,
                    course.startNode + course.step - 1, null, false),
                barColor = (skin.stripe ?: skin.fill).toArgb(),
                nameColor = palette.name,
                metaColor = palette.detail
            )
        }

        override fun getCount(): Int = rows.size

        override fun getViewAt(position: Int): RemoteViews? {
            val r = rows.getOrNull(position) ?: return null
            val views = RemoteViews(context.packageName, rowLayout)
            views.apply {
                setTextViewText(R.id.widget_row_name, r.name)
                setTextViewText(R.id.widget_row_meta, r.meta)
                setTextViewText(R.id.widget_row_time, r.time)
                setInt(R.id.widget_row_root, "setBackgroundColor", AndroidColor.TRANSPARENT)
                if (!compactRows || rowLayout == R.layout.widget_course_row_short) {
                    setInt(R.id.widget_row_bar, "setBackgroundColor", r.barColor)
                } else {
                    val single = scope == SCOPE_TODAY
                    val scale = context.resources.configuration.fontScale
                    val stack = single || dimensions.first < 320 * scale
                    setViewVisibility(R.id.widget_row_meta, if (stack) android.view.View.GONE else android.view.View.VISIBLE)
                    setInt(R.id.widget_row_time, "setMaxLines", if (stack) 2 else 1)
                    if (stack) setTextViewText(R.id.widget_row_time, r.time + "\n" + r.meta)
                    if (!single) {
                        setInt(R.id.widget_row_name, "setMaxLines", if (dimensions.second < 128 * scale) 1 else 2)
                    } else {
                        val cramped = dimensions.first < 125 * scale || dimensions.second < 120 * scale
                        val padding = if (cramped) 0 else (8 * context.resources.displayMetrics.density).roundToInt()
                        setViewPadding(R.id.widget_row_root, 0, padding, 0, padding)
                        setInt(R.id.widget_row_name, "setMaxLines", if (cramped) 1 else 2)
                        setTextViewTextSize(R.id.widget_row_name, android.util.TypedValue.COMPLEX_UNIT_SP, if (cramped) 14f else 17f)
                        setTextViewTextSize(R.id.widget_row_time, android.util.TypedValue.COMPLEX_UNIT_SP, if (cramped) 12f else 14f)
                    }
                }
                if (!compactRows) {
                    setTextViewText(R.id.widget_row_period, r.period)
                    setTextColor(R.id.widget_row_period, r.metaColor)
                }
                setTextColor(R.id.widget_row_name, r.nameColor)
                setTextColor(R.id.widget_row_meta, r.metaColor)
                setTextColor(R.id.widget_row_time, if (compactRows) r.metaColor else r.nameColor)
                val name = if (r.name.startsWith("! ")) widgetCopyContext(context).getString(R.string.import_conflicts) +
                    ", " + r.name.drop(2) else r.name
                setContentDescription(R.id.widget_row_root, listOf(name, r.time, r.meta).joinToString(", "))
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
        if (state == PaperState.Complete) {
            c.drawLine(x - 2f, 24f, x, 21f, p)
            c.drawLine(x, 21f, x + 2f, 24f, p)
        } else if (state == PaperState.Waiting) c.drawLine(x, 24f, x + 2f, 23f, p)
        else if (state == PaperState.Attention) c.drawLine(x, 20f, x, 26f, p)
        else if (state == PaperState.Reading) c.drawLine(x + 2f, 24f, x + 2f, 27f, p)
        else if (state == PaperState.Rest) c.drawLine(x - 2f, 25f, x + 2f, 25f, p)
        else if (tomorrow && x == 28f) {
            c.drawLine(x - 2f, 21f, x + 1f, 23f, p)
            c.drawLine(x + 1f, 23f, x - 2f, 25f, p)
        } else c.drawLine(x, 21f, x, 25f, p)
    }
    return b
}
