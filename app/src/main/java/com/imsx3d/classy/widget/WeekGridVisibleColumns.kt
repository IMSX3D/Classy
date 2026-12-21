package com.imsx3d.classy.widget

import android.content.Context
import kotlin.math.roundToInt
import android.view.View
import android.widget.RemoteViews
import com.imsx3d.classy.R

internal object WeekGridVisibleColumns {
    val headerIds = intArrayOf(
        R.id.wg_hdr1_column, R.id.wg_hdr2_column, R.id.wg_hdr3_column,
        R.id.wg_hdr4_column, R.id.wg_hdr5_column, R.id.wg_hdr6_column, R.id.wg_hdr7_column,
    )
    val bodyIds = intArrayOf(
        R.id.wg_col1, R.id.wg_col2, R.id.wg_col3, R.id.wg_col4,
        R.id.wg_col5, R.id.wg_col6, R.id.wg_col7,
    )

    fun cardWidthPx(context: Context, widgetWidthDp: Int, count: Int): Int {
        val resources = context.resources
        val days = count.coerceIn(1, 7)
        val width = (widgetWidthDp * resources.displayMetrics.density).roundToInt()
        val inner = width - 2 * resources.getDimensionPixelSize(R.dimen.widget_content_inset) -
            resources.getDimensionPixelSize(R.dimen.widget_grid_time_width) -
            2 * days * resources.getDimensionPixelSize(R.dimen.widget_grid_day_margin)
        return (inner.toFloat() / days).roundToInt().coerceAtLeast(1)
    }

    fun bindHeader(views: RemoteViews, count: Int) = bind(views, headerIds, count)
    fun bindBody(views: RemoteViews, count: Int) = bind(views, bodyIds, count)

    private fun bind(views: RemoteViews, ids: IntArray, count: Int) {
        ids.forEachIndexed { index, id ->
            views.setViewVisibility(id, if (index < count.coerceIn(0, ids.size)) View.VISIBLE else View.GONE)
        }
    }
}
