package com.imsx3d.classy.data.entity

import com.imsx3d.classy.util.TimeTableUtils.TimeSlotRow
import kotlinx.serialization.Serializable

@Serializable
data class SmartPeriodConfig(
    val startTime: String = "08:00",
    val periodMinutes: Int = 45,
    val totalPeriods: Int = 12,
    val breaks: List<BreakOption> = emptyList(),
    val transitionAssignments: List<Int?> = emptyList(),
    val durations: List<DurationOption> = emptyList(),
    val periodAssignments: List<Int?> = emptyList(),
) {
    fun effectivePeriodAssignments(): List<Int?> {
        val n = totalPeriods.coerceAtLeast(0)
        val base = periodAssignments.take(n)
        return base.map { value ->
            if (value != null && value in durations.indices) value else null
        } + List((n - base.size).coerceAtLeast(0)) { null }
    }

    fun effectivePeriodMinutes(): List<Int> {
        return effectivePeriodAssignments().map { index ->
            if (index != null && index in durations.indices) durations[index].minutes else periodMinutes
        }
    }

    fun effectiveAssignments(): List<Int?> {
        val n = (totalPeriods - 1).coerceAtLeast(0)
        val base = transitionAssignments.take(n)
        return base.map { v ->
            if (v != null && v in breaks.indices) v else null
        } + List((n - base.size).coerceAtLeast(0)) { null }
    }

    fun effectiveTransitionMinutes(): List<Int> {
        val n = (totalPeriods - 1).coerceAtLeast(0)
        val assigns = effectiveAssignments()
        return (0 until n).map { i ->
            val idx = assigns[i]
            if (idx != null && idx in breaks.indices) breaks[idx].minutes else 0
        }
    }

    fun derive(): List<TimeSlotRow> {
        val rows = mutableListOf<TimeSlotRow>()
        val transMins = effectiveTransitionMinutes()
        val periodMins = effectivePeriodMinutes()
        val (h0, m0) = parseStart()
        var curH = h0
        var curM = m0
        for (i in 0 until totalPeriods) {
            val startStr = "%02d:%02d".format(curH, curM)
            curM += periodMins[i]
            curH += curM / 60
            curM %= 60
            val endStr = "%02d:%02d".format(curH, curM)
            rows.add(TimeSlotRow(i + 1, startStr, endStr))
            if (i < transMins.size) {
                curM += transMins[i]
                curH += curM / 60
                curM %= 60
            }
        }
        return rows
    }

    private fun parseStart(): Pair<Int, Int> {
        val parts = startTime.split(":")
        return if (parts.size == 2) parts[0].toInt() to parts[1].toInt() else 8 to 0
    }
}

@Serializable
data class BreakOption(
    val minutes: Int,
    val isLong: Boolean = false,
    val label: String? = null,
) {
    fun displayLabel(index: Int): String {
        if (!label.isNullOrBlank()) return label
        val prefix = if (isLong) "大课间" else "小课间"
        return "$prefix $minutes 分钟"
    }
}

@Serializable
data class DurationOption(
    val minutes: Int,
    val isLong: Boolean = false,
    val label: String? = null,
) {
    fun displayLabel(index: Int): String {
        if (!label.isNullOrBlank()) return label
        val prefix = if (isLong) "长课时" else "短课时"
        return "$prefix $minutes 分钟"
    }
}

fun remapDurationAssignmentsAfterDeletion(
    assignments: List<Int?>,
    deletedIndex: Int,
): List<Int?> = assignments.map { value ->
    when {
        value == deletedIndex -> null
        value != null && value > deletedIndex -> value - 1
        else -> value
    }
}