package com.imsx3d.classy.widget

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppPrefs
import kotlin.math.roundToInt

internal class GridBlockTypography(context: Context) {
    private val resources = context.resources
    private val density = resources.displayMetrics.density
    private val titleGravity = Gravity.CENTER_HORIZONTAL or
        if (AppPrefs.isCourseTitleCentered(context, widget = true)) Gravity.CENTER_VERTICAL else Gravity.TOP
    private val verticalPadding = resources.getDimensionPixelSize(R.dimen.widget_grid_block_padding) * 2
    private val roomSpacing = resources.getDimensionPixelSize(R.dimen.widget_grid_block_room_spacing)
    private val titleLine = lineHeight(R.dimen.widget_grid_block_name_size, Typeface.DEFAULT_BOLD)
    private val roomLine = lineHeight(R.dimen.widget_grid_block_room_size, Typeface.DEFAULT)

    private fun lineHeight(size: Int, face: Typeface): Int = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = resources.getDimensionPixelSize(size).toFloat()
        typeface = face
    }.fontMetricsInt.let { it.descent - it.ascent }

    fun apply(block: RemoteViews, blockHeight: Int, room: String, barStyle: Boolean) {
        val contentHeight = blockHeight - verticalPadding
        val showRoom = room.isNotBlank() && contentHeight >= titleLine + roomLine + roomSpacing
        val titleHeight = if (showRoom) contentHeight - roomLine - roomSpacing else contentHeight
        val maxTitleLines = (titleHeight / titleLine).coerceIn(1, 5)
        block.setInt(R.id.wg_blk_name, "setMaxLines", maxTitleLines)
        block.setInt(R.id.wg_blk_name, "setGravity", titleGravity)
        block.setViewVisibility(R.id.wg_blk_bg, if (barStyle) View.GONE else View.VISIBLE)
        val start = ((if (barStyle) 9f else 1f) * density).roundToInt()
        val end = density.roundToInt()
        block.setViewPadding(R.id.wg_blk_name, start, 0, end, 0)
        block.setViewPadding(R.id.wg_blk_room, start, roomSpacing, end, 0)
        block.setViewVisibility(R.id.wg_blk_room, if (showRoom) View.VISIBLE else View.GONE)
    }
}
