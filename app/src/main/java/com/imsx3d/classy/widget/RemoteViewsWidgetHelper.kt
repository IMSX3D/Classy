package com.imsx3d.classy.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import com.imsx3d.classy.data.StudioCommitGate
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import com.imsx3d.classy.R

object RemoteViewsWidgetHelper {

    private const val TAG = "RVWidgetHelper"

    internal fun courseSizeDp(context: Context, opts: android.os.Bundle): Pair<Int, Int> =
        computeSizeDp(opts, context.resources.configuration.orientation)

    fun computeSizeDp(opts: android.os.Bundle, orientation: Int = 0): Pair<Int, Int> {
        var wDp = 0
        var hDp = 0
        // Launcher3 reports the width and height minima from different rotations.
        // Match an actual host size before measuring the list and its adapter rows.
        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        val hintW = if (orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE && maxW > 0) maxW else minW
        val hintH = if (orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT && maxH > 0) maxH else minH
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            opts.getParcelableArrayList(
                AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java
            )?.map { it.width to it.height }
                ?.let { picked -> WidgetSizeCore.pickSizeDp(picked, hintW.toFloat() to hintH.toFloat())
                    ?.let { wDp = it.first.toInt(); hDp = it.second.toInt() } }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION", "UncheckedCast")
            val legacy = opts.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            legacy?.map { it.width to it.height }
                ?.let { picked -> WidgetSizeCore.pickSizeDp(picked, hintW.toFloat() to hintH.toFloat())
                    ?.let { wDp = it.first.toInt(); hDp = it.second.toInt() } }
        }
        if (wDp <= 0 || hDp <= 0) {
            val fb = WidgetSizeCore.fallbackSizeDp(
                hintW,
                hintH,
                opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH),
                opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            )
            wDp = fb.first
            hDp = fb.second
        }
        return wDp to hDp
    }

    fun <T> renderAndPush(
        context: Context,
        awm: AppWidgetManager,
        widgetId: Int,
        tag: String,
        loadData: () -> T,
        renderBitmap: (data: T, wDp: Float, hDp: Float) -> Bitmap,
        layoutRes: Int = R.layout.widget_bitmap_container,
        configureViews: ((RemoteViews) -> Unit)? = null,
        pushGen: Long = 0L,
        appearanceToken: Long = StudioCommitGate.token(),
    ) {
        val data = loadData()
        val opts = awm.getAppWidgetOptions(widgetId)
        val (wDp, hDp) = computeSizeDp(opts)
        val density = context.resources.displayMetrics.density
        val wPx = (wDp * density).toInt().coerceAtLeast((180 * density).toInt())
        val hPx = (hDp * density).toInt().coerceAtLeast((150 * density).toInt())

        val bmp = renderBitmap(data, wDp.toFloat(), hDp.toFloat())
        val views = RemoteViews(context.packageName, layoutRes)
        views.setImageViewBitmap(R.id.widget_bitmap, bmp)
        val pi = PendingIntent.getActivity(
            context, WidgetRoutes.tapRequestCode(widgetId),
            WidgetRoutes.tapIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_bitmap, pi)
        configureViews?.invoke(views)
        if (pushGen > 0 && WidgetResizeCore.isStale(widgetId, pushGen)) {
            Log.d(tag, "renderAndPush skip stale id=$widgetId gen=$pushGen")
            return
        }
        if (!StudioCommitGate.publishIfCurrent(appearanceToken) {
            awm.updateAppWidget(widgetId, views)
        }) return
        Log.d(tag, "renderAndPush id=$widgetId ${wDp}x${hDp}dp → ${wPx}x${hPx}px")
    }

    private fun transparent1px(): Bitmap =
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

    fun pushScrollable(
        context: Context,
        awm: AppWidgetManager,
        widgetId: Int,
        tag: String,
        layoutRes: Int,
        shellBitmap: Bitmap?,
        scopeExtra: String,
        configureViews: ((RemoteViews) -> Unit)? = null,
        stripHeaderless: Boolean = false,
        pushGen: Long = 0L,
        appearanceToken: Long = StudioCommitGate.token(),
    ) {
        val views = RemoteViews(context.packageName, layoutRes)
        views.setImageViewBitmap(R.id.widget_shell, shellBitmap ?: transparent1px())

        val svcIntent = Intent(context, ScrollStripService::class.java).apply {
            putExtra(ScrollStripService.StripFactory.EXTRA_WIDGET_ID, widgetId)
            putExtra(ScrollStripService.StripFactory.EXTRA_SCOPE, scopeExtra)
            putExtra(ScrollStripService.StripFactory.EXTRA_EMPTY_HEADER, stripHeaderless)
            data = android.net.Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }
        views.setRemoteAdapter(R.id.widget_strip_list, svcIntent)

        val template = PendingIntent.getActivity(
            context, WidgetRoutes.tapRequestCode(widgetId),
            WidgetRoutes.tapIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setPendingIntentTemplate(R.id.widget_strip_list, template)

        configureViews?.invoke(views)
        if (pushGen > 0 && WidgetResizeCore.isStale(widgetId, pushGen)) {
            Log.d(tag, "pushScrollable skip stale id=$widgetId gen=$pushGen")
            return
        }
        if (!StudioCommitGate.publishIfCurrent(appearanceToken) {
            awm.updateAppWidget(widgetId, views)
            awm.notifyAppWidgetViewDataChanged(widgetId, R.id.widget_strip_list)
        }) return
        Log.d(tag, "pushScrollable id=$widgetId scope=$scopeExtra")
    }
}
