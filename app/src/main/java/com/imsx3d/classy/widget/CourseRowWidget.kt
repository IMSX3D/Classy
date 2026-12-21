package com.imsx3d.classy.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import com.imsx3d.classy.data.StudioCommitGate
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.R
import com.imsx3d.classy.util.HolidayManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

open class CourseRowWidgetReceiver : AppWidgetProvider() {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    open val scope: String = CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY

    override fun onUpdate(context: Context, awm: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        ioScope.launch {
            try {
                com.imsx3d.classy.diagnostics.DiagnosticWidgetEvents.updated(context, ids)
                for (id in ids) {
                    try {
                        push(context, awm, id)
                    } catch (e: Throwable) {
                        Log.e(TAG, "push failed id=$id scope=$scope", e)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, awm: AppWidgetManager, id: Int, newOptions: Bundle
    ) {
        val pending = goAsync()
        ioScope.launch {
            try {
                push(context, awm, id)
            } catch (e: Throwable) {
                Log.e(TAG, "optionsChanged push failed id=$id", e)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val pending = goAsync()
        ioScope.launch {
            try { com.imsx3d.classy.diagnostics.DiagnosticWidgetEvents.deleted(context, appWidgetIds) }
            finally { pending.finish() }
        }
        for (id in appWidgetIds) { CompletedWidgetCourses.remove(context, id); WidgetResizeCore.remove(id) }
    }

    private suspend fun push(context: Context, awm: AppWidgetManager, id: Int) =
        CourseRowPusher.push(context, awm, id, scope)

    private companion object {
        const val TAG = "CourseRowWidget"
    }
}

class CourseRowTodayWidgetReceiver : CourseRowWidgetReceiver() {
    override val scope: String = CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY
}

class CourseRowTwoDayWidgetReceiver : CourseRowWidgetReceiver() {
    override val scope: String = CourseRowWidgetService.CourseRowFactory.SCOPE_TWODAY
}

internal object CourseRowPusher {

    private const val TAG = "CourseRowPusher"

    private val updates = kotlinx.coroutines.sync.Mutex()

    suspend fun push(context: Context, awm: AppWidgetManager, id: Int, scope: String) {
        updates.withLock { pushLocked(context, awm, id, scope) }
    }

    suspend fun toggleCompleted(context: Context, manager: AppWidgetManager, id: Int, date: java.time.LocalDate) {
        updates.withLock {
            if (date != java.time.LocalDate.now()) return
            val appearanceToken = StudioCommitGate.token()
            val data = TodayWidgetReceiver.loadDataSync(context, id)
            if (data.date != date || data.completedCount <= 0) return
            CompletedWidgetCourses.toggle(context, id, date)
            val updated = TodayWidgetReceiver.loadDataSync(context, id)
            val copyContext = widgetCopyContext(context)
            val scheme = resolveSchemePublic(context, updated.themeKey, updated.isDark)
            val views = RemoteViews(context.packageName, R.layout.widget_course_list)
            CompletedWidgetCourses.footer(copyContext, views, id, updated.completedCount, scheme, updated.date)
            views.setTextViewText(R.id.widget_list_empty,
                widgetEmptyDayText(copyContext, updated.completedCount, updated.isToday))
            bindInitialViewport(context, manager, id, views, updated, scheme)
            views.setScrollPosition(R.id.widget_course_list, 0)
            StudioCommitGate.publishIfCurrent(appearanceToken) {
                manager.partiallyUpdateAppWidget(id, views)
                manager.notifyAppWidgetViewDataChanged(id, R.id.widget_course_list)
            }
        }
    }

    private suspend fun bindInitialViewport(
        context: Context, manager: AppWidgetManager, id: Int, views: RemoteViews,
        data: WidgetData, scheme: WidgetScheme,
    ) {
        val viewport = measureCourseRowInitialViewport(context, id, manager.getAppWidgetOptions(id), data, scheme)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            // Widget options round host sizes to dp. Fix the measured viewport to avoid a partial extra row.
            views.setViewLayoutMargin(R.id.widget_course_list, RemoteViews.MARGIN_TOP,
                viewport.topInset.toFloat(), android.util.TypedValue.COMPLEX_UNIT_PX)
            views.setViewLayoutHeight(R.id.widget_course_list,
                (viewport.availableHeight - viewport.bottomPadding - viewport.topInset).toFloat(), android.util.TypedValue.COMPLEX_UNIT_PX)
            views.setViewLayoutWidth(R.id.widget_course_list,
                viewport.availableWidth.toFloat(), android.util.TypedValue.COMPLEX_UNIT_PX)
            views.setViewPadding(R.id.widget_course_list, 0, 0, 0, 0)
        } else {
            views.setViewPadding(R.id.widget_course_list, 0, viewport.topInset, 0, viewport.bottomPadding)
        }
        views.setRemoteAdapter(R.id.widget_course_list, courseRowAdapterIntent(context, id,
            CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY, scheme, data.date, viewport.rowLayout))
    }

    private suspend fun pushLocked(context: Context, awm: AppWidgetManager, id: Int, scope: String) {
        val appearanceToken = StudioCommitGate.token()
        val gen = WidgetResizeCore.bump(id)
        if (scope == CourseRowWidgetService.CourseRowFactory.SCOPE_TWODAY) {
            TwoDayColumnsPusher.push(context, awm, id, gen)
            return
        }

        val data = TodayWidgetReceiver.loadDataSync(context, id)
        val copyContext = widgetCopyContext(context)
        val emptyText = when {
            data.loadFailed -> WidgetReadTime.failure(copyContext, id)
            !data.hasTable -> copyContext.getString(R.string.widget_create_schedule)
            else -> widgetEmptyDayText(copyContext, data.completedCount, data.isToday)
        }
        val headerName = runCatching { (WidgetTableResolver.resolveBoundTable(id) ?: WidgetTableResolver.resolveCurrentTable())?.name }
            .getOrNull().orEmpty()
        val holiday = runCatching { HolidayManager.dayHolidayName(copyContext, data.date) }.getOrNull()
        val headerDate = widgetTodayHeaderText(copyContext, data.date, holiday)

        val views = RemoteViews(context.packageName, R.layout.widget_course_list)
        views.setTextViewText(R.id.widget_list_header, headerName)
        views.setViewVisibility(R.id.widget_list_header,
            if (com.imsx3d.classy.util.AppPrefs.isWidgetShowTableName(context))
                android.view.View.VISIBLE else android.view.View.GONE)
        views.setTextViewText(R.id.widget_list_header_date, headerDate)
        views.setTextViewText(R.id.widget_list_empty, emptyText)
        val scheme = resolveSchemePublic(context, data.themeKey, data.isDark)
        setCourseRowShell(context, awm, id, views, scheme)
        views.setTextColor(R.id.widget_list_header, scheme.onSurfaceVariant.toArgb())
        views.setTextColor(R.id.widget_list_header_date, scheme.onSurface.toArgb())
        views.setTextColor(R.id.widget_list_empty, scheme.onSurfaceVariant.toArgb())
        bindCalendar(context, views, id, data, scheme)
        CompletedWidgetCourses.footer(copyContext, views, id, data.completedCount, scheme, data.date)

        views.setInt(R.id.widget_course_list, "setBackgroundColor", Color.TRANSPARENT)
        bindInitialViewport(context, awm, id, views, data, scheme)
        views.setEmptyView(R.id.widget_course_list, R.id.widget_list_empty)

        val template = PendingIntent.getActivity(
            context, WidgetRoutes.tapRequestCode(id), WidgetRoutes.tapIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setPendingIntentTemplate(R.id.widget_course_list, template)
        views.setOnClickPendingIntent(R.id.widget_list_root, template)
        if (gen > 0 && WidgetResizeCore.isStale(id, gen)) {
            Log.d(TAG, "skip stale id=$id gen=$gen")
            return
        }
        if (!StudioCommitGate.publishIfCurrent(appearanceToken) {
            awm.updateAppWidget(id, views)
            if (data.hasTable && !data.loadFailed) WidgetReadTime.record(context, id)
            awm.notifyAppWidgetViewDataChanged(id, R.id.widget_course_list)
        }) return
        Log.d(TAG, "push id=$id scope=$scope name=$headerName date=$headerDate")
    }
}

internal fun setCourseRowShell(
    context: Context,
    manager: AppWidgetManager,
    id: Int,
    views: RemoteViews,
    scheme: WidgetScheme
) {
    val (width, height) = RemoteViewsWidgetHelper.computeSizeDp(manager.getAppWidgetOptions(id))
    val resources = context.resources
    val radius = resources.getDimension(R.dimen.widget_corner_radius) / resources.displayMetrics.density
    val surface = scheme.bg.toArgb()
    views.setImageViewBitmap(R.id.widget_card_background, courseRowShellBitmap(width, height, radius, surface))
    views.setInt(R.id.widget_card_background, "setColorFilter", surface)
}

internal fun courseRowShellBitmap(widthDp: Int, heightDp: Int, radiusDp: Float, surface: Int): Bitmap {
    val scale = (640f / maxOf(widthDp, heightDp, 1)).coerceAtMost(1f)
    val width = (widthDp * scale).roundToInt().coerceAtLeast(1)
    val height = (heightDp * scale).roundToInt().coerceAtLeast(1)
    val radius = radiusDp * scale
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface }
        Canvas(this).drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
    }
}
