package com.imsx3d.classy.widget

import com.imsx3d.classy.util.AppPrefs
import android.view.View
import com.imsx3d.classy.util.CourseCompletion
import java.time.LocalDateTime
import android.content.Context
import android.content.Intent
import android.os.Build
import android.content.res.ColorStateList
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import android.widget.RemoteViewsService.RemoteViewsFactory
import com.imsx3d.classy.R
import com.imsx3d.classy.util.CourseColorUtil
import com.imsx3d.classy.util.CourseDisplayUtil
import com.imsx3d.classy.util.TimeTableUtils
import androidx.compose.ui.graphics.toArgb

class WeekGridRowService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        WeekGridRowFactory(applicationContext, intent)
}

class WeekGridRowFactory(
    private val context: Context,
    intent: Intent,
    private val dataLoader: (Context, Int) -> WeekData = { c, id -> WeekGridWidgetProvider.loadWeekData(c, id) },
    private val optionsLoader: (Context, Int) -> android.os.Bundle = { c, id ->
        android.appwidget.AppWidgetManager.getInstance(c).getAppWidgetOptions(id)
    }
) : RemoteViewsFactory {

    companion object {
        const val EXTRA_WIDGET_ID = "widget_id"
    }

    private val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, -1)

    private class Snapshot(
        val nodeCount: Int,
        val days: List<DayData>,
        val now: LocalDateTime,
        val starts: List<String>,
        val scheme: WidgetScheme,
        val visibleDays: List<Int>,
        val barStyle: Boolean,
        val colorless: Boolean,
        val colors: WidgetCourseColors,
        val periodHeight: Int,
        val cardWidthPx: Int
    )

    @Volatile
    private var snap: Snapshot? = null

    override fun onCreate() {}

    override fun onDestroy() {}

    override fun onDataSetChanged() {
        try {
            val appearanceToken = com.imsx3d.classy.data.StudioCommitGate.token()
            val data = dataLoader(context, widgetId)
            val courses = data.days.flatMap { it.courses }
            val slots = WeekGridWidgetProvider.timeSlotStarts(
                data.days.firstOrNull()?.timeJson ?: ""
            )
            val maxNode = courses.maxOfOrNull { it.startNode + it.step - 1 } ?: 0
            val (width, height) = RemoteViewsWidgetHelper.computeSizeDp(optionsLoader(context, widgetId))
            val res = context.resources
            val defaultRow = 2 * res.getDimensionPixelSize(R.dimen.widget_grid_half_row_h)
            val available = (height - 2 * res.getDimension(R.dimen.widget_content_inset) /
                res.displayMetrics.density - 40) * res.displayMetrics.density
            val periodHeight = if (Build.VERSION.SDK_INT >= 31 && maxNode > 0)
                (available / maxNode).toInt().coerceIn(defaultRow * 3 / 4, defaultRow * 3 / 2)
            else defaultRow
            val next = Snapshot(
                periodHeight = periodHeight,
                nodeCount = maxNode,
                days = data.days,
                now = LocalDateTime.now(),
                starts = slots,
                scheme = resolveSchemePublic(context, data.themeKey, data.isDark),
                visibleDays = data.visibleDays.sorted(),
                barStyle = AppPrefs.getCourseColorStyle(context) == AppPrefs.COURSE_STYLE_BAR,
                colorless = AppPrefs.isWidgetColorless(context),
                colors = WidgetCourseColors(context,data.colorCourses,data.isDark,
                    resolveSchemePublic(context,data.themeKey,data.isDark).primary),
                cardWidthPx = WeekGridVisibleColumns.cardWidthPx(context,
                    width,
                    data.visibleDays.size)
            )
            com.imsx3d.classy.data.StudioCommitGate.publishIfCurrent(appearanceToken) { snap = next }
            android.util.Log.d("WeekGridRow", "id=$widgetId nodes=$maxNode courses=${courses.size}")
        } catch (e: Throwable) {
            android.util.Log.e("WeekGridRow", "onDataSetChanged failed id=$widgetId", e)
        }
    }

    override fun getCount(): Int = if ((snap?.nodeCount ?: 0) > 0) 1 else 0

    private val colIds = intArrayOf(
        R.id.wg_col1, R.id.wg_col2, R.id.wg_col3, R.id.wg_col4,
        R.id.wg_col5, R.id.wg_col6, R.id.wg_col7
    )

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_weekgrid_grid)
        val s = snap ?: return views
        if (position != 0 || s.nodeCount <= 0) return views
        WeekGridVisibleColumns.bindBody(views, s.visibleDays.size)

        for (id in intArrayOf(R.id.wg_timecol, *colIds)) {
            views.removeAllViews(id)
        }

        val useAlias = com.imsx3d.classy.util.AppPrefs.isWidgetUseAlias(context)
        val nameColor = s.scheme.onSurface.toArgb()
        val metaColor = s.scheme.onSurfaceVariant.toArgb()
        val typography = GridBlockTypography(context)

        val holidayDates = s.days.associate { day -> day.date to
            com.imsx3d.classy.util.ScheduleHolidaySnapshot.load(context, day.date.toString(), 1) }

        fun spacer() = RemoteViews(context.packageName, R.layout.widget_weekgrid_spacer).apply {
            if (Build.VERSION.SDK_INT >= 31) setViewLayoutHeight(R.id.wg_spacer,
                s.periodHeight.toFloat(), android.util.TypedValue.COMPLEX_UNIT_PX)
        }
        for (node in 1..s.nodeCount) {
            val cell = RemoteViews(context.packageName, R.layout.widget_weekgrid_timecell)
            if (Build.VERSION.SDK_INT >= 31) cell.setViewLayoutHeight(R.id.wg_time_sizer,
                s.periodHeight.toFloat(), android.util.TypedValue.COMPLEX_UNIT_PX)
            cell.setTextViewText(R.id.wg_t_node, node.toString())
            cell.setTextViewText(R.id.wg_t_start, s.starts.getOrNull(node - 1) ?: "")
            cell.setTextColor(R.id.wg_t_node, nameColor)
            cell.setTextColor(R.id.wg_t_start, metaColor)
            views.addView(R.id.wg_timecol, cell)
        }

        val copy = widgetCopyContext(context)
        for ((idx, dow) in s.visibleDays.withIndex()) {
            if (idx >= colIds.size) break
            val colId = colIds[idx]
            val day = s.days.firstOrNull { it.dayOfWeek == dow }
            val dayCourses = day?.courses.orEmpty().sortedBy { it.startNode }
            var node = 1
            for (slot in com.imsx3d.classy.util.ConflictLayoutEngine.mergeOverlapping(dayCourses)) {
                val course = slot.first()
                if (course.startNode > s.nodeCount) continue
                while (node < course.startNode) {
                    views.addView(colId, spacer())
                    node++
                }
                val span = (slot.maxOf { it.startNode + it.step } - course.startNode).coerceAtLeast(1)
                    .coerceAtMost(s.nodeCount - course.startNode + 1)
                val block = RemoteViews(context.packageName, R.layout.widget_weekgrid_block)
                repeat(span) {
                    block.addView(R.id.wg_blk_sizer, spacer())
                }
                val completed = day != null && CourseCompletion.isCompleted(course,day.date,day.timeJson,s.now)
                val holidayGrey = day != null && holidayDates[day.date]?.grey(day.date,
                    AppPrefs.getHolidayTransfers(context,course.tableId)) == true
                val mode = AppPrefs.getCompletedGridMode(context).forOccurrence(course,day!!.date,day.timeJson,s.now)
                val original = s.colors.skin(course, completed, holidayGrey)
                val skin = if (s.barStyle || s.colorless || original.gradient != null) original else {
                    val base = s.scheme.bg
                    original.copy(
                        fill = androidx.compose.ui.graphics.lerp(base, original.fill, if (s.scheme.isDark) 0.43f else 0.52f),
                        progressFill = androidx.compose.ui.graphics.lerp(base, original.progressFill, 0.6f),
                        ink = s.scheme.onSurface
                    )
                }
                val density = context.resources.displayMetrics.density
                val width = s.cardWidthPx
                val height = span * s.periodHeight
                val bitmap = android.graphics.Bitmap.createBitmap(width,height,android.graphics.Bitmap.Config.ARGB_8888)
                val progress = day?.let { com.imsx3d.classy.util.ScheduleMoment.progress(course,it.date,it.timeJson,s.now) }
                drawWidgetCourseSurface(android.graphics.Canvas(bitmap),android.graphics.RectF(density, 2*density, width-density, height-2*density),
                    skin,density,9f*density,progress,stripe=false)
                block.setInt(R.id.wg_blk_bg,"setBackgroundColor",android.graphics.Color.TRANSPARENT)
                block.setImageViewBitmap(R.id.wg_blk_bg,bitmap)
                block.setViewVisibility(R.id.wg_blk_indicator,if(skin.stripe!=null) View.VISIBLE else View.GONE)
                block.setInt(R.id.wg_blk_indicator,"setColorFilter",(skin.stripe ?: skin.fill).toArgb())
                val displayName = if (slot.size == 1) CourseDisplayUtil.displayName(course, useAlias)
                    else copy.getString(R.string.import_conflicts)
                val room = if (slot.size > 1) widgetCourseCountText(copy, slot.size) else course.room.filter { it != '\n' }
                typography.apply(block, height, room, s.barStyle)
                block.setTextViewText(R.id.wg_blk_name, displayName)
                block.setTextColor(R.id.wg_blk_name, skin.ink.toArgb())
                block.setTextViewText(R.id.wg_blk_room, room)
                block.setTextColor(R.id.wg_blk_room, skin.ink.toArgb())
                val details = slot.joinToString(", ") {
                    listOf(it.courseName, it.room, TimeTableUtils.courseTimeString(it.startNode, it.step,
                        day.timeJson, it.ownTime, it.startTime, it.endTime)).filterNot { part ->
                        part.isNullOrBlank()
                    }.joinToString(", ")
                }
                block.setContentDescription(R.id.wg_blk_root, widgetWeekdayText(copy, day.date) + ", " + details)
                if (slot.size == 1 && mode == com.imsx3d.classy.util.CompletedGridMode.Hide) {
                    for (id in listOf(R.id.wg_blk_bg,R.id.wg_blk_indicator,R.id.wg_blk_name,R.id.wg_blk_room))
                        block.setViewVisibility(id,View.INVISIBLE)
                    block.setContentDescription(R.id.wg_blk_root,displayName)
                }
                views.addView(colId, block)
                node = course.startNode + span
            }
            while (node <= s.nodeCount) {
                views.addView(colId, spacer())
                node++
            }
        }

        views.setOnClickFillInIntent(R.id.wg_grid, Intent())
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = 0L

    override fun hasStableIds(): Boolean = false
}
