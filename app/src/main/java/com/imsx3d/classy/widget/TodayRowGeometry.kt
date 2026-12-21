package com.imsx3d.classy.widget

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.ConflictLayoutEngine

object TodayRowGeometry {

    const val ROW_H_DP = 30f

    const val ROW_GAP_DP = 4f

    const val STACK_GAP_DP = 3f

    const val PAD_TOP_DP = 10f

    const val HEADER_ADVANCE_DP = 20f

    const val PAD_BOTTOM_DP = 14f

    data class RowSpan(
        val rowIndex: Int,
        val row: ConflictLayoutEngine.WeekLaneRow,
        val topDp: Float,
        val bottomDp: Float
    )

    fun contentTopDp(headerSpace: Boolean): Float =
        if (headerSpace) PAD_TOP_DP else PAD_TOP_DP + HEADER_ADVANCE_DP

    fun rowSpans(
        courses: List<CourseEntity>,
        headerSpace: Boolean,
        timeJson: String? = null
    ): List<RowSpan> {
        val spans = ArrayList<RowSpan>()
        var y = contentTopDp(headerSpace)
        ConflictLayoutEngine.weekLaneRows(courses, timeJson).forEachIndexed { idx, row ->
            val h = rowHeightDp(row)
            spans += RowSpan(idx, row, y, y + h)
            y += h + ROW_GAP_DP
        }
        return spans
    }

    fun rowHeightDp(row: ConflictLayoutEngine.WeekLaneRow): Float =
        if (row.laneCount == 1) ROW_H_DP
        else {
            val maxStack = row.courses.groupBy { row.laneOf[it.id] }.values
                .maxOf { it.size }.coerceAtLeast(1)
            maxStack * ROW_H_DP + (maxStack - 1) * STACK_GAP_DP
        }

    fun contentHeightDp(
        courses: List<CourseEntity>,
        headerSpace: Boolean,
        timeJson: String? = null
    ): Float =
        rowSpans(courses, headerSpace, timeJson).lastOrNull()?.let { it.bottomDp + PAD_BOTTOM_DP }
            ?: contentTopDp(headerSpace) + PAD_BOTTOM_DP

}
