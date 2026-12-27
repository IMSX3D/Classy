package com.imsx3d.classy.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import com.imsx3d.classy.data.StudioCommitGate
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.DateUtils
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import kotlin.math.roundToInt

// A host can keep the old ListView offset even when its adapter URI changes.
// Alternate on actual publication dates, including gaps and clock corrections.
internal data class TwoDayPublication(val date: LocalDate, val alternate: Boolean) {
    fun forDate(today: LocalDate) = if (today == date) this else TwoDayPublication(today, !alternate)

    fun save(context: Context, id: Int) {
        store(context).edit().putLong("date_$id", date.toEpochDay())
            .putBoolean("alternate_$id", alternate).apply()
    }

    companion object {
        private fun store(context: Context) = context.getSharedPreferences("twoday_publications", Context.MODE_PRIVATE)

        fun read(context: Context, id: Int): TwoDayPublication? {
            val prefs = store(context)
            if (!prefs.contains("date_$id")) return null
            return TwoDayPublication(LocalDate.ofEpochDay(prefs.getLong("date_$id", 0L)),
                prefs.getBoolean("alternate_$id", false))
        }

        fun remove(context: Context, id: Int) {
            store(context).edit().remove("date_$id").remove("alternate_$id").apply()
        }
    }
}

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
            render(context, manager, id, generation, null, appearanceToken)
        }
    }

    suspend fun toggleCompleted(context: Context, manager: AppWidgetManager, id: Int, date: LocalDate) {
        val appearanceToken = StudioCommitGate.token()
        updates.withLock {
            if (date != LocalDate.now()) return
            CompletedWidgetCourses.toggle(context, id, date)
            render(context, manager, id, null, date, appearanceToken)
        }
    }

    private suspend fun render(
        context: Context, manager: AppWidgetManager, id: Int, generation: Long?,
        toggleDate: LocalDate?, appearanceToken: Long,
    ) {
        repeat(2) {
            val today = LocalDate.now()
            val data = TwoDayWidgetReceiver.loadDataSync(context, id)
            val previous = TwoDayPublication.read(context, id)
            val publication = previous?.forDate(today) ?: TwoDayPublication(today, alternate = true)
            val partial = toggleDate == today && previous?.date == today
            if (today != LocalDate.now()) return@repeat
            if (partial && data.days.firstOrNull()?.date != today) return
            val active = if (partial) columns.take(1) else columns
            val copyContext = widgetCopyContext(context)
            val scheme = resolveSchemePublic(context, data.themeKey, data.isDark)
            val layout = if (publication.alternate) R.layout.widget_twoday_columns_fresh
                else R.layout.widget_twoday_columns
            val views = RemoteViews(context.packageName, layout)
            val (width, height) = RemoteViewsWidgetHelper.courseSizeDp(context, manager.getAppWidgetOptions(id))
            val resources = context.resources
            val inset = resources.getDimensionPixelSize(R.dimen.widget_content_inset)
            val vertical = if (height < 128 * resources.configuration.fontScale)
                (10 * resources.displayMetrics.density).roundToInt() else inset
            // The action already provides its own top inset inside the 48dp touch target.
            val showName = AppPrefs.isWidgetShowTableName(context)
            val hasAction = (data.days.firstOrNull()?.completedCount ?: 0) > 0
            val top = if (hasAction && !showName) 0 else vertical
            val bottom = if (hasAction) (10 * resources.displayMetrics.density).roundToInt() else vertical
            views.setViewPadding(R.id.twoday_root, inset, top, inset, bottom)
            val table = if (data.hasTable) WidgetTableResolver.resolveBoundTable(id) ?: WidgetTableResolver.resolveCurrentTable() else null
            views.setTextViewText(R.id.twoday_header, table?.name.orEmpty())
            views.setViewVisibility(R.id.twoday_header_row, if (showName) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.twoday_date, DateUtils.shortDateSlash(today))
            if (!partial) setCourseRowShell(context, manager, id, views, scheme, CourseWidget.TWO_DAY)
            listOf(R.id.twoday_header, R.id.twoday_date).forEach {
                views.setTextColor(it, scheme.onSurfaceVariant.toArgb())
            }
            val click = PendingIntent.getActivity(context, WidgetRoutes.tapRequestCode(id),
                WidgetRoutes.tapIntent(context), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.twoday_root, click)
            active.forEachIndexed { index, column ->
                val space = if (index == 0) R.id.twoday_left_touch_space else R.id.twoday_right_touch_space
                val lift = if (height >= 146 && !showName) (if (hasAction) 12 else 8) else 0
                views.setViewPadding(column.empty, 0, 0, 0, (2 * lift * resources.displayMetrics.density).roundToInt())
                views.setViewVisibility(space, if (hasAction) View.VISIBLE else View.GONE)
                // Move both labels together within the existing 48dp action area.
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    val shift = when {
                        !hasAction || resources.configuration.fontScale > 1f -> 0
                        !showName && height in 160..190 -> 8
                        else -> 16
                    }
                    val pad = (shift * resources.displayMetrics.density).roundToInt()
                    views.setViewLayoutHeight(space, 48f - shift, android.util.TypedValue.COMPLEX_UNIT_DIP)
                    views.setViewPadding(column.heading, 0, pad, 0, 0)
                    views.setViewPadding(column.completed, 0, pad, 0, 0)
                }
                val day = data.days.getOrNull(index)
                val date = day?.date ?: today.plusDays(index.toLong())
                listOf(column.count, column.empty).forEach {
                    views.setTextColor(it, scheme.onSurfaceVariant.toArgb())
                }
                views.setTextColor(column.title, scheme.onSurface.toArgb())
                views.setTextColor(column.completed, scheme.onSurfaceVariant.toArgb())
                bindHeading(context, copyContext, views, id, column, day, date, today, showName, width, scheme.onSurface.toArgb())
            }
            val sizes = measureTwoDayColumns(context, views, width, height, active.map { it.list })
            val plans = active.mapIndexed { index, column ->
                val day = data.days.getOrNull(index)
                views.prepareTwoDayViewport(context, id, column.list, column.scope, scheme, day,
                    today.plusDays(index.toLong()), sizes[index])
            }
            if (!showName && resources.configuration.fontScale <= 1f && height in 160..190) {
                balanceColumns(plans, resources.displayMetrics.density)
            } else plans.forEach { it.bind(emptyList()) }
            active.forEach { column ->
                views.setEmptyView(column.list, column.empty)
                views.setPendingIntentTemplate(column.list, click)
                views.setOnClickPendingIntent(column.empty, click)
            }
            if (!partial) {
                val message = when {
                    data.loadFailed -> WidgetReadTime.cardFailure(copyContext, id)
                    !data.hasTable -> copyContext.getString(R.string.widget_create_schedule)
                    !showName && data.days.size == 2 && data.days.all { it.courses.isEmpty() && it.completedCount == 0 } ->
                        copyContext.getString(R.string.widget_both_free)
                    else -> null
                }
                views.setViewVisibility(R.id.twoday_root, if (message == null) View.VISIBLE else View.GONE)
                views.setViewVisibility(R.id.twoday_status, if (message == null) View.GONE else View.VISIBLE)
                if (message != null) {
                    val state = when {
                        data.loadFailed -> PaperState.Attention
                        !data.hasTable -> PaperState.Waiting
                        else -> PaperState.Rest
                    }
                    val lift = if (state == PaperState.Rest && height >= 140)
                        (6 * resources.displayMetrics.density).roundToInt() else 0
                    views.setViewPadding(R.id.twoday_status, inset, inset - lift, inset, inset + lift)
                    views.setOnClickPendingIntent(R.id.twoday_status, click)
                    views.setImageViewBitmap(R.id.twoday_status_mark, paperMark(state))
                    views.setImageViewBitmap(R.id.twoday_status_next, paperMark(state, tomorrow = true))
                    views.setViewVisibility(R.id.twoday_status_next, if (state == PaperState.Rest) View.VISIBLE else View.GONE)
                    views.setTextViewText(R.id.twoday_status_text, message)
                    views.setTextColor(R.id.twoday_status_text, scheme.onSurfaceVariant.toArgb())
                }
            }
            if (generation != null && WidgetResizeCore.isStale(id, generation)) return
            // A refresh started before midnight may finish after the date has changed.
            if (today != LocalDate.now()) return@repeat
            StudioCommitGate.publishIfCurrent(appearanceToken) {
                if (partial) manager.partiallyUpdateAppWidget(id, views)
                else {
                    manager.updateAppWidget(id, views)
                    if (publication != previous) publication.save(context, id)
                }
                if (!partial && data.hasTable && !data.loadFailed) WidgetReadTime.record(context, id)
                active.forEach { manager.notifyAppWidgetViewDataChanged(id, it.list) }
            }
            return
        }
    }

    private fun bindHeading(
        context: Context, copyContext: Context, views: RemoteViews, id: Int, column: Column,
        day: DayData?, date: LocalDate, today: LocalDate, showName: Boolean, width: Int, titleColor: Int,
    ) {
        val tomorrow = date != today
        val mark = if (column == columns.first()) R.id.twoday_left_mark else R.id.twoday_right_mark
        val room = width / context.resources.configuration.fontScale
        val fullDate = room >= if (copyContext.resources.configuration.locales[0].language == "zh") 330 else 430
        views.setViewVisibility(mark, if (day != null && room >= 290) View.VISIBLE else View.GONE)
        views.setImageViewBitmap(mark, paperMark(when {
            !day?.courses.isNullOrEmpty() -> PaperState.Ready
            (day?.completedCount ?: 0) > 0 -> PaperState.Complete
            else -> PaperState.Rest
        }, tomorrow))
        val title = widgetTwoDayTitle(copyContext, date, today, includeDate = !showName && fullDate)
        val completedCount = day?.completedCount ?: 0
        val showAction = date == today && completedCount > 0
        views.setTextViewText(column.title, title)
        views.setTextViewText(column.empty, copyContext.getString(
            if (completedCount > 0) R.string.widget_column_done else R.string.widget_column_free))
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
            val shortTitle = widgetTwoDayTitle(copyContext, date, today, includeDate = false)
            CompletedWidgetCourses.bindCompact(views, column.completed, copyContext, shortTitle,
                completedCount, revealed, titleColor)
            val description = copyContext.getString(
                if (revealed) R.string.completed_courses_collapse else R.string.completed_courses_view,
                completedCount,
            )
            views.setContentDescription(column.completed, "$title, $description")
            val toggle = CompletedWidgetCourses.toggleIntent(context, id, date)
            views.setOnClickPendingIntent(column.completed, toggle)
            views.setOnClickPendingIntent(if (column == columns.first()) R.id.twoday_left_hit else R.id.twoday_right_hit, toggle)
        }
    }
}
