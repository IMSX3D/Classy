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
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.R
import java.time.LocalDate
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

    suspend fun toggleCompleted(context: Context, manager: AppWidgetManager, id: Int, date: LocalDate) {
        updates.withLock {
            if (date != LocalDate.now()) return
            val appearanceToken = StudioCommitGate.token()
            val data = TodayWidgetReceiver.loadDataSync(context, id)
            if (data.date != date || data.completedCount <= 0) return
            CompletedWidgetCourses.toggle(context, id, date)
            val updated = TodayWidgetReceiver.loadDataSync(context, id)
            val copyContext = widgetCopyContext(context)
            val scheme = resolveSchemePublic(context, updated.themeKey, updated.isDark)
            val views = courseListViews(context, manager, id)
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

    private fun courseListViews(context: Context, manager: AppWidgetManager, id: Int): RemoteViews {
        // A host can reapply a layout with a stale scroll offset even when its root ID changes.
        // Use a distinct layout identity across the short/tall row transition only.
        val (_, height) = RemoteViewsWidgetHelper.courseSizeDp(context, manager.getAppWidgetOptions(id))
        val layout = if (height < 170 * context.resources.configuration.fontScale)
            R.layout.widget_course_list_short else R.layout.widget_course_list
        return RemoteViews(context.packageName, layout)
    }

    private suspend fun bindInitialViewport(
        context: Context, manager: AppWidgetManager, id: Int, views: RemoteViews,
        data: WidgetData, scheme: WidgetScheme,
    ) {
        val viewport = measureCourseRowInitialViewport(context, id, manager.getAppWidgetOptions(id), data, scheme)
        bindCourseRowHeader(context, views, id, data, scheme, viewport.extraHeight)
        val small = RemoteViewsWidgetHelper.courseSizeDp(context, manager.getAppWidgetOptions(id)).first < 240
        val density = context.resources.displayMetrics.density
        val edges = if (small) smallCourseEdges(viewport.availableHeight, viewport.rowHeights, density) else courseEdges(viewport.availableHeight, viewport.rowHeights)
        // Pin measured pixels on overflowing lists to avoid dp rounding fragments.
        val fitted = viewport.takeIf { it.rowHeights.sum() > it.availableHeight && it.availableHeight > 0 }
            ?.copy(bottomPadding = viewport.availableHeight - edges.height)
        // Reuse only space trimmed from both scroll ends when one large lesson fits.
        val top = if (small && fitted != null && context.resources.configuration.fontScale > 1f &&
            viewport.rowHeights.take(2).sum() > viewport.availableHeight) {
            minOf(fitted.bottomPadding / 2, (12 * density).roundToInt())
        } else viewport.topInset
        views.bindCourseRowListViewport(top, fitted?.copy(bottomPadding = fitted.bottomPadding - top))
        views.setRemoteAdapter(R.id.widget_course_list, courseRowAdapterIntent(context, id,
            CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY, scheme, data.date, viewport.rowLayout,
            data.completedCount, viewportSize = viewport.availableWidth to edges.height, edges = edges,
            gaps = if (small) smallCourseGaps(edges, viewport.rowHeights, density) else emptyList()))
    }

    private suspend fun pushLocked(context: Context, awm: AppWidgetManager, id: Int, scope: String) {
        val appearanceToken = StudioCommitGate.token()
        val gen = WidgetResizeCore.bump(id)
        if (scope == CourseRowWidgetService.CourseRowFactory.SCOPE_TWODAY) {
            TwoDayColumnsPusher.push(context, awm, id, gen)
            return
        }

        val height = RemoteViewsWidgetHelper.courseSizeDp(context, awm.getAppWidgetOptions(id)).second
        // Keep already placed square cards working under their original provider ID.
        if (height < 110 && awm.getAppWidgetInfo(id)?.provider?.className == TodaySmallWidgetReceiver::class.java.name) {
            val (single, read) = nearestViews(context, awm, id)
            single.setOnClickPendingIntent(R.id.widget_list_root, PendingIntent.getActivity(context,
                WidgetRoutes.tapRequestCode(id), WidgetRoutes.tapIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            if (!WidgetResizeCore.isStale(id, gen)) StudioCommitGate.publishIfCurrent(appearanceToken) {
                awm.updateAppWidget(id, single)
                if (read) WidgetReadTime.record(context, id)
            }
            return
        }
        val data = TodayWidgetReceiver.loadDataSync(context, id)
        val copyContext = widgetCopyContext(context)
        val emptyText = when {
            data.loadFailed -> WidgetReadTime.cardFailure(copyContext, id)
            !data.hasTable -> copyContext.getString(R.string.widget_create_schedule)
            else -> widgetEmptyDayText(copyContext, data.completedCount, data.isToday)
        }
        val headerName = runCatching { (WidgetTableResolver.resolveBoundTable(id) ?: WidgetTableResolver.resolveCurrentTable())?.name }
            .getOrNull().orEmpty()
        val views = courseListViews(context, awm, id)
        views.setTextViewText(R.id.widget_list_header, headerName)
        views.setViewVisibility(R.id.widget_list_header,
            if (com.imsx3d.classy.util.AppPrefs.isWidgetShowTableName(context))
                android.view.View.VISIBLE else android.view.View.GONE)
        views.setTextViewText(R.id.widget_list_empty, emptyText)
        val scheme = resolveSchemePublic(context, data.themeKey, data.isDark)
        setCourseRowShell(context, awm, id, views, scheme, CourseWidget.TODAY)
        views.setTextColor(R.id.widget_list_header, scheme.onSurfaceVariant.toArgb())
        views.setTextColor(R.id.widget_list_header_date, scheme.onSurface.toArgb())
        views.setTextColor(R.id.widget_list_empty, scheme.onSurfaceVariant.toArgb())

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
        Log.d(TAG, "push id=$id scope=$scope date=${data.date}")
    }
}

internal fun RemoteViews.bindCourseRowListViewport(topInset: Int, fitted: CourseRowInitialViewport? = null) {
    val list = R.id.widget_course_list
    // Options are truncated to dp. Subtracting spare pixels from the actual host
    // can still expose the next row. Use the measured whole-row height directly.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setViewLayoutMargin(list, RemoteViews.MARGIN_TOP, topInset.toFloat(), TypedValue.COMPLEX_UNIT_PX)
        // A host can reapply these views on a list still carrying old fixed dimensions.
        setViewLayoutWidth(list, MATCH_PARENT.toFloat(), TypedValue.COMPLEX_UNIT_PX)
        val height = fitted?.let { it.availableHeight - it.bottomPadding - topInset } ?: MATCH_PARENT
        setViewLayoutHeight(list, height.toFloat(), TypedValue.COMPLEX_UNIT_PX)
        setViewPadding(list, 0, 0, 0, 0)
    } else {
        setViewPadding(list, 0, topInset, 0, fitted?.bottomPadding ?: 0)
    }
}

internal fun setCourseRowShell(
    context: Context,
    manager: AppWidgetManager,
    id: Int,
    views: RemoteViews,
    scheme: WidgetScheme,
    widget: CourseWidget,
) {
    val (width, height) = RemoteViewsWidgetHelper.courseSizeDp(context, manager.getAppWidgetOptions(id))
    val resources = context.resources
    val surface = WidgetEditCore.backgroundArgb(scheme.bg.toArgb(), WidgetBindingStore.transparency(context, id))
    bindCourseRowBackground(views, width, height, widget.maxRadiusDp, surface, resources.displayMetrics.density)
}

internal fun bindCourseRowBackground(
    views: RemoteViews, width: Int, height: Int, radius: Float, surface: Int, density: Float = 1f,
) {
    // Only the bitmap carries alpha. Replace any tint retained by a reapplying host.
    views.setImageViewBitmap(R.id.widget_card_background, courseRowShellBitmap(width, height, radius, surface, density))
    views.setInt(R.id.widget_card_background, "setColorFilter", surface or Color.BLACK)
}

internal fun courseRowShellBitmap(
    widthDp: Int, heightDp: Int, radiusDp: Float, surface: Int, density: Float = 1f,
): Bitmap {
    // Rasterize at host density. Bound unusually large RemoteViews to ~4 MiB of ARGB.
    val area = widthDp.coerceAtLeast(1).toFloat() * heightDp.coerceAtLeast(1)
    val scale = minOf(density, 1024f / kotlin.math.sqrt(area), 2048f / maxOf(widthDp, heightDp, 1))
    val width = (widthDp * scale).roundToInt().coerceAtLeast(1)
    val height = (heightDp * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface }
        Canvas(this).drawWidgetSurface(width, height, scale, minOf(widthDp, heightDp).toFloat(), radiusDp, paint)
    }
}
