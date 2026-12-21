package com.imsx3d.classy.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.util.TypedValue
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.imsx3d.classy.R
import kotlin.math.ceil

class ScrollStripService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        StripFactory(applicationContext, intent)

    class StripFactory(
        private val context: Context,
        intent: Intent
    ) : RemoteViewsFactory {

        companion object {
            const val EXTRA_WIDGET_ID = "widget_id"
            const val EXTRA_SCOPE = "scope"
            const val EXTRA_EMPTY_HEADER = "intent_extra_key_empty_header"
            const val SCOPE_TODAY = "today"
            const val SCOPE_TWODAY = "twoday"
            const val SCOPE_WEEKLIST = "weeklist"
            const val SCOPE_WEEKVIEW = "weekview"
            const val SCOPE_WEEKGRID = "weekgrid"
        }

        private val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, -1)
        private val scope = intent.getStringExtra(EXTRA_SCOPE) ?: SCOPE_TODAY
        private val emptyHeader = intent.getBooleanExtra(EXTRA_EMPTY_HEADER, false)

        @Volatile
        private var strips: List<Bitmap> = emptyList()

        override fun onCreate() {}

        override fun onDestroy() {
        }

        private fun blankRowViews(position: Int, total: Int): RemoteViews =
            RemoteViews(context.packageName, R.layout.widget_scroll_row).apply {
                setOnClickFillInIntent(R.id.widget_row_bitmap, Intent())
                setContentDescription(
                    R.id.widget_row_bitmap, "whole ${position + 1}/$total $scope id=$widgetId blank"
                )
            }

        override fun onDataSetChanged() {
            try {
                onDataSetChangedInner()
            } catch (e: Throwable) {
                android.util.Log.e("ScrollStrip", "onDataSetChanged failed id=$widgetId", e)
            }
        }

        private fun onDataSetChangedInner() {
            val appearanceToken = com.imsx3d.classy.data.StudioCommitGate.token()
            val awm = AppWidgetManager.getInstance(context)
            val opts = awm.getAppWidgetOptions(widgetId)
            val (wDp, hDp) = RemoteViewsWidgetHelper.computeSizeDp(opts)
            val density = context.resources.displayMetrics.density

            val genBefore = WidgetResizeCore.current(widgetId)
            if (genBefore > 0 && WidgetResizeCore.isStale(widgetId, genBefore)) {
                return
            }

            val contentHdp: Float
            var full: Bitmap? = null
            var rowCount = -1
            when (scope) {
                SCOPE_TODAY -> {
                    val d = TodayWidgetReceiver.loadDataSync(context, widgetId)
                    contentHdp = WidgetBitmapRenderers.todayContentHeightDp(d, headerSpace = emptyHeader)
                    rowCount = TodayRowGeometry.rowSpans(d.courses, emptyHeader, d.timeJson).size
                    val renderH = ceil(contentHdp)
                    full = WidgetBitmapRenderers.renderToday(
                        context, d, wDp.toFloat(), renderH,
                        emptyHeader = emptyHeader, headerSpace = emptyHeader,
                        showBackToToday = false
                    )
                }
                SCOPE_TWODAY -> {
                    val d = TwoDayWidgetReceiver.loadDataSync(context, widgetId)
                    contentHdp = WidgetBitmapRenderers.twoDayContentHeightDp(d)
                    val renderH = ceil(contentHdp)
                    full = WidgetBitmapRenderers.renderTwoDay(context, d, wDp.toFloat(), renderH)
                }
                SCOPE_WEEKLIST -> {
                    val d = WeekListWidgetReceiver.loadDataSync(context, widgetId)
                    contentHdp = WidgetBitmapRenderers.weekListContentHeightDp(context, d)
                    val renderH = ceil(contentHdp)
                    full = WidgetBitmapRenderers.renderWeekList(context, d, wDp.toFloat(), renderH)
                }
                SCOPE_WEEKVIEW -> {
                    val d = WeekViewWidgetReceiver.loadDataSync(context, widgetId)
                    contentHdp = WidgetBitmapRenderers.weekViewContentHeightDp(context, d, wDp.toFloat())
                    val renderH = ceil(contentHdp)
                    full = WidgetBitmapRenderers.renderWeekView(
                        context, d, wDp.toFloat(), renderH,
                        maxCoursesPerDay = Int.MAX_VALUE
                    )
                }
                SCOPE_WEEKGRID -> {
                    val d = WeekGridWidgetProvider.loadWeekData(context, widgetId)
                    val maxNode = WeekGridWidgetProvider.weekGridMaxNode(d)
                    val requiredPx = WeekGridWidgetProvider.weekGridRequiredHPx(density, maxNode)
                    contentHdp = requiredPx / density
                    full = WeekGridWidgetProvider.renderBitmap(
                        context, d, (wDp * density).toInt().coerceAtLeast(1), requiredPx
                    )
                    rowCount = maxNode
                }
                else -> return
            }

            if (WidgetResizeCore.isStale(widgetId, genBefore)) {
                android.util.Log.d("ScrollStrip", "skip stale strips id=$widgetId gen=$genBefore")
                return
            }
            com.imsx3d.classy.data.StudioCommitGate.publishIfCurrent(appearanceToken) { strips = listOf(full!!) }
            android.util.Log.d("ScrollStrip",
                "scope=$scope id=$widgetId ${wDp}x${hDp}dp content=${contentHdp}dp render=${full!!.height / density}dp rows=$rowCount wholeImage=1")
        }

        override fun getCount(): Int {
            val snapshot = strips
            return snapshot.size
        }

        override fun getViewAt(position: Int): RemoteViews {
            val snapshot = strips
            if (position < 0 || position >= snapshot.size) {
                return blankRowViews(position, snapshot.size)
            }
            val bmp = snapshot[position]
            return RemoteViews(context.packageName, R.layout.widget_scroll_row).apply {
                setImageViewBitmap(R.id.widget_row_bitmap, bmp)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setViewLayoutHeight(
                        R.id.widget_row_bitmap,
                        bmp.height / context.resources.displayMetrics.density,
                        TypedValue.COMPLEX_UNIT_DIP
                    )
                }
                setContentDescription(
                    R.id.widget_row_bitmap, "whole ${position + 1}/${snapshot.size} $scope id=$widgetId bmp=${bmp.width}x${bmp.height}"
                )
                setOnClickFillInIntent(R.id.widget_row_bitmap, Intent())
            }
        }

        override fun getLoadingView(): RemoteViews? = null

        override fun getViewTypeCount(): Int = 1

        override fun getItemId(position: Int): Long = position.toLong()

        override fun hasStableIds(): Boolean = false
    }
}
