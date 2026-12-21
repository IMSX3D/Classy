package com.imsx3d.classy.widget

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.ConflictLayoutEngine
import com.imsx3d.classy.util.TimeTableUtils
import java.time.LocalTime

object FixedWindowCore {

    const val FOOTER_H_DP = 20f

    enum class Mode { TIME_WINDOW, HEAD }

    enum class Status { NONE, ALL_DONE }

    data class WindowEntry(
        val row: ConflictLayoutEngine.WeekLaneRow,
        val heightDp: Float,
        val startMin: Int?,
        val endMin: Int?
    )

    data class WindowResult(
        val visible: List<WindowEntry>,
        val footer: Boolean,
        val hiddenAheadCourses: Int,
        val status: Status
    )

    fun courseStartEndMin(c: CourseEntity, timeJson: String?): Pair<Int, Int>? {
        val eff = TimeTableUtils.effectiveCourseTime(
            c.isIrregularTime || c.ownTime,
            c.startTime, c.endTime,
            c.startNode, c.step, timeJson ?: ""
        ) ?: return null
        val s = runCatching { LocalTime.parse(eff.first) }.getOrNull() ?: return null
        val e = runCatching { LocalTime.parse(eff.second) }.getOrNull() ?: return null
        if (e <= s) return null
        return s.toSecondOfDay() / 60 to e.toSecondOfDay() / 60
    }

    fun entriesOf(
        rows: List<ConflictLayoutEngine.WeekLaneRow>,
        timeJson: String?,
        heightOf: (ConflictLayoutEngine.WeekLaneRow) -> Float
    ): List<WindowEntry> = rows.map { row ->
        val times = row.courses.mapNotNull { courseStartEndMin(it, timeJson) }
        WindowEntry(
            row = row,
            heightDp = heightOf(row),
            startMin = times.minOfOrNull { it.first },
            endMin = times.maxOfOrNull { it.second }
        )
    }

    fun window(
        entries: List<WindowEntry>,
        availH: Float,
        mode: Mode,
        nowMin: Int?,
        gapDp: Float = 0f,
        footerH: Float = FOOTER_H_DP
    ): WindowResult {
        if (entries.isEmpty()) return WindowResult(emptyList(), false, 0, Status.NONE)

        val anchorIdx = if (mode == Mode.TIME_WINDOW && nowMin != null) {
            if (entries.all { it.endMin != null } && entries.maxOf { it.endMin!! } < nowMin) {
                return WindowResult(emptyList(), false, 0, Status.ALL_DONE)
            }
            val inProgress = entries.indexOfFirst {
                it.startMin != null && it.endMin != null &&
                    it.startMin <= nowMin && nowMin < it.endMin
            }
            if (inProgress >= 0) inProgress
            else {
                val upcoming = entries.filter { it.startMin != null && it.startMin > nowMin }
                upcoming.minByOrNull { it.startMin!! }?.let { entries.indexOf(it) } ?: 0
            }
        } else {
            0
        }

        val tail = entries.subList(anchorIdx, entries.size)
        val full = greedy(tail, availH, gapDp, forceFirst = true)
        if (full.size == tail.size) return WindowResult(full, false, 0, Status.NONE)

        if (footerH <= 0f) {
            return WindowResult(full, true, hiddenCourses(entries, anchorIdx + full.size), Status.NONE)
        }

        val withFooter = greedy(tail, availH - footerH, gapDp, forceFirst = false)
        return if (withFooter.isEmpty()) {
            WindowResult(full, false, hiddenCourses(entries, anchorIdx + full.size), Status.NONE)
        } else {
            WindowResult(withFooter, true, hiddenCourses(entries, anchorIdx + withFooter.size), Status.NONE)
        }
    }

    private fun hiddenCourses(entries: List<WindowEntry>, fromIndex: Int): Int =
        entries.drop(fromIndex).sumOf { it.row.courses.size }

    private fun greedy(
        tail: List<WindowEntry>,
        budget: Float,
        gapDp: Float,
        forceFirst: Boolean
    ): List<WindowEntry> {
        if (tail.isEmpty()) return emptyList()
        if (!forceFirst && tail.first().heightDp > budget + 0.01f) return emptyList()
        val out = ArrayList<WindowEntry>(tail.size)
        var used = 0f
        for (e in tail) {
            val add = if (out.isEmpty()) e.heightDp else gapDp + e.heightDp
            if (out.isEmpty() || used + add <= budget + 0.01f) {
                out += e
                used += add
            } else {
                break
            }
        }
        return out
    }
}
