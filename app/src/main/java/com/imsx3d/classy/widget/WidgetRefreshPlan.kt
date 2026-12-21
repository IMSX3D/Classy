package com.imsx3d.classy.widget

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

internal data class WidgetRefreshOccurrence(
    val start: LocalDateTime?, val end: LocalDateTime,
    val progress: Boolean = false, val resume: LocalDateTime? = null
)

internal object WidgetRefreshPlan {
    const val REQUEST_CODE = 0x5700_0001
    const val PROGRESS_REQUEST_CODE = 0x5700_0002
    const val FALLBACK_MINUTES = 15L

    fun nextBoundary(occurrences: List<WidgetRefreshOccurrence>, now: LocalDateTime): LocalDateTime {
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay()
        val candidates = occurrences.flatMap { row -> buildList {
            add(row.end)
            row.resume?.let { add(it) }
            if (row.progress && row.start != null) {
                add(row.start)
            }
        } }
        return (candidates + midnight).filter { it > now }.minOrNull() ?: midnight
    }

    fun nextProgress(occurrences: List<WidgetRefreshOccurrence>, now: LocalDateTime): LocalDateTime? {
        val minute = now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
        return minute.takeIf { tick -> tick < nextBoundary(occurrences, now) && occurrences.any { row ->
            row.progress && row.start != null && now >= row.start && tick < row.end
        } }
    }

    fun next(occurrences: List<WidgetRefreshOccurrence>, now: LocalDateTime): LocalDateTime =
        listOfNotNull(nextBoundary(occurrences, now), nextProgress(occurrences, now)).min()
}
