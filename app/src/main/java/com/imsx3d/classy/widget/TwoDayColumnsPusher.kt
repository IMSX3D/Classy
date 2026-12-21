package com.imsx3d.classy.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import com.imsx3d.classy.data.StudioCommitGate
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import android.widget.FrameLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.DateUtils
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import kotlin.math.roundToInt

internal object TwoDayColumnsPusher {
    private data class Column(
        val heading: Int, val title: Int, val count: Int, val completed: Int,
        val list: Int, val empty: Int, val scope: String,
    )

    private val columns = listOf(
        Column(R.id.twoday_left_heading, R.id.twoday_left_title, R.id.twoday_left_count,
            R.id.twoday_left_completed, R.id.twoday_left_list, R.id.twoday_left_empty,
            CourseRowWidgetService.CourseRowFactory.SCOPE_LEFT),
        Column(R.id.twoday_right_heading, R.id.twoday_right_title, R.id.twoday_right_count,
            R.id.twoday_right_completed, R.id.twoday_right_list, R.id.twoday_right_empty,
            CourseRowWidgetService.CourseRowFactory.SCOPE_RIGHT),
    )

    private val updates = Mutex()

    suspend fun push(context: Context, manager: AppWidgetManager, id: Int, generation: Long) {
        val appearanceToken = StudioCommitGate.token()
        updates.withLock {
            if (WidgetResizeCore.isStale(id, generation)) return
            val data = TwoDayWidgetReceiver.loadDataSync(context, id)
            val copyContext = widgetCopyContext(context)
            val scheme = resolveSchemePublic(context, data.themeKey, data.isDark)
            val views = RemoteViews(context.packageName, R.layout.widget_twoday_columns)
            val (width, height) = RemoteViewsWidgetHelper.computeSizeDp(manager.getAppWidgetOptions(id))
            val resources = context.resources
            val inset = resources.getDimensionPixelSize(R.dimen.widget_content_inset)
            val vertical = if (height < 128 * resources.configuration.fontScale)
                (10 * resources.displayMetrics.density).roundToInt() else inset
            views.setViewPadding(R.id.twoday_root, inset, vertical, inset, vertical)
            val table = if (data.hasTable) WidgetTableResolver.resolveBoundTable(id) ?: WidgetTableResolver.resolveCurrentTable() else null
            val showName = AppPrefs.isWidgetShowTableName(context)
            views.setTextViewText(R.id.twoday_header, table?.name.orEmpty())
            views.setViewVisibility(R.id.twoday_header_row, if (showName) View.VISIBLE else View.GONE)
            val today = LocalDate.now()
            views.setTextViewText(R.id.twoday_date, DateUtils.shortDateSlash(today))
            setCourseRowShell(context, manager, id, views, scheme)
            listOf(R.id.twoday_header, R.id.twoday_date).forEach {
                views.setTextColor(it, scheme.onSurfaceVariant.toArgb())
            }
            val click = PendingIntent.getActivity(context, WidgetRoutes.tapRequestCode(id),
                WidgetRoutes.tapIntent(context), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.twoday_root, click)
            columns.forEachIndexed { index, column ->
                val day = data.days.getOrNull(index)
                val date = day?.date ?: today.plusDays(index.toLong())
                listOf(column.title, column.count, column.empty).forEach {
                    views.setTextColor(it, scheme.onSurfaceVariant.toArgb())
                }
                views.setTextColor(column.completed, scheme.onSurface.toArgb())
                bindHeading(context, copyContext, views, id, column, day, date, today, showName, width)
                if (!data.hasTable) views.setTextViewText(column.empty,
                    if (data.loadFailed) WidgetReadTime.failure(copyContext, id) else copyContext.getString(R.string.widget_create_schedule))
            }
            fitColumns(context, views, width, height, id, data, scheme)
            columns.forEachIndexed { index, column ->
                val date = data.days.getOrNull(index)?.date ?: today.plusDays(index.toLong())
                views.setRemoteAdapter(column.list, courseRowAdapterIntent(context, id, column.scope, scheme, date))
                views.setEmptyView(column.list, column.empty)
                views.setPendingIntentTemplate(column.list, click)
                views.setOnClickPendingIntent(column.empty, click)
            }
            if (WidgetResizeCore.isStale(id, generation)) return
            StudioCommitGate.publishIfCurrent(appearanceToken) {
                manager.updateAppWidget(id, views)
                if (data.hasTable && !data.loadFailed) WidgetReadTime.record(context, id)
                columns.forEach { manager.notifyAppWidgetViewDataChanged(id, it.list) }
            }
        }
    }

    private suspend fun fitColumns(
        context: Context, views: RemoteViews, width: Int, height: Int, id: Int, data: TwoDayData, scheme: WidgetScheme,
    ) {
        if (data.days.none { it.courses.size > 1 }) return
        val sizes = withContext(Dispatchers.Main.immediate) {
            val root = views.apply(context, FrameLayout(context))
            val density = context.resources.displayMetrics.density
            fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * density).roundToInt(), View.MeasureSpec.EXACTLY)
            root.measure(exact(width), exact(height))
            columns.map { root.findViewById<View>(it.list).run { measuredWidth to measuredHeight } }
        }
        columns.forEachIndexed { index, column ->
            val day = data.days.getOrNull(index) ?: return@forEachIndexed
            if (day.courses.size < 2) return@forEachIndexed
            val intent = courseRowAdapterIntent(context, id, column.scope, scheme, day.date)
            val factory = CourseRowWidgetService.CourseRowFactory(context, intent, twoDayData = data)
            factory.onDataSetChanged()
            val rows = (0 until factory.getCount()).mapNotNull { factory.getViewAt(it) }
            val (w, h) = sizes[index]
            val used = withContext(Dispatchers.Main.immediate) {
                var total = 0
                for (remote in rows) {
                    val row = remote.apply(context, FrameLayout(context))
                    row.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), 0)
                    if (total + row.measuredHeight > h) break
                    total += row.measuredHeight
                }
                total
            }
            if (used > 0) views.setViewPadding(column.list, 0, 0, 0, h - used)
        }
    }

    suspend fun toggleCompleted(context: Context, manager: AppWidgetManager, id: Int, date: LocalDate) {
        val appearanceToken = StudioCommitGate.token()
        updates.withLock {
            if (date != LocalDate.now()) return
            CompletedWidgetCourses.toggle(context, id, date)
            val data = TwoDayWidgetReceiver.loadDataSync(context, id)
            val index = data.days.indexOfFirst { it.date == date }
            val column = columns.getOrNull(index) ?: return
            val views = RemoteViews(context.packageName, R.layout.widget_twoday_columns)
            bindHeading(context, widgetCopyContext(context), views, id, column, data.days[index], date,
                date, AppPrefs.isWidgetShowTableName(context),
                RemoteViewsWidgetHelper.computeSizeDp(manager.getAppWidgetOptions(id)).first)
            StudioCommitGate.publishIfCurrent(appearanceToken) {
                manager.partiallyUpdateAppWidget(id, views)
                manager.notifyAppWidgetViewDataChanged(id, column.list)
            }
        }
    }

    private fun bindHeading(
        context: Context, copyContext: Context, views: RemoteViews, id: Int, column: Column,
        day: DayData?, date: LocalDate, today: LocalDate, showName: Boolean, width: Int,
    ) {
        val tomorrow = date != today
        val mark = if (column == columns.first()) R.id.twoday_left_mark else R.id.twoday_right_mark
        val room = width / context.resources.configuration.fontScale
        val fullDate = room >= if (copyContext.resources.configuration.locales[0].language == "zh") 330 else 430
        views.setViewVisibility(mark, if (day != null && room >= 290) View.VISIBLE else View.GONE)
        views.setImageViewBitmap(mark, paperMark(if (day?.courses.isNullOrEmpty()) PaperState.Rest else PaperState.Ready, tomorrow))
        val title = widgetTwoDayTitle(copyContext, date, today, includeDate = !showName && fullDate)
        val completedCount = day?.completedCount ?: 0
        val showAction = date == today && completedCount > 0
        views.setTextViewText(column.title, title)
        views.setTextViewText(column.empty, widgetEmptyDayText(copyContext, completedCount, isToday = date == today))
        views.setViewVisibility(column.heading, if (showAction) View.GONE else View.VISIBLE)
        views.setViewVisibility(column.completed, if (showAction) View.VISIBLE else View.GONE)

        val courseCount = day?.courses?.size ?: 0
        val showCount = courseCount > 0 && !showAction && room >= 315
        views.setViewVisibility(column.count, if (showCount) View.VISIBLE else View.GONE)
        if (showCount) {
            views.setTextViewText(column.count, widgetCourseCountText(copyContext, courseCount))
            views.setContentDescription(column.count, widgetCourseCountText(copyContext, courseCount))
        }
        if (showAction) {
            val revealed = CompletedWidgetCourses.isRevealed(context, id, date)
            val action = copyContext.getString(
                if (revealed) R.string.widget_twoday_hide_completed else R.string.widget_twoday_show_completed,
                completedCount,
            )
            val shortTitle = widgetTwoDayTitle(copyContext, date, today, includeDate = false)
            views.setTextViewText(column.completed, "$shortTitle\n$action")
            val description = copyContext.getString(
                if (revealed) R.string.completed_courses_collapse else R.string.completed_courses_view,
                completedCount,
            )
            views.setContentDescription(column.completed, "$title, $description")
            views.setOnClickPendingIntent(column.completed, CompletedWidgetCourses.toggleIntent(context, id, date))
        }
    }
}
