package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.component.TimeSlot
import java.time.LocalTime
import kotlin.math.abs

object TimetableViewportPolicy {
    const val DEFAULT_ROW_DP = 56f
    const val FIXED_ROW_DP = 52f
    const val MIN_ROW_DP = 36f
    const val MAX_ROW_DP = 96f

    const val ROW_GAP_DP = 4f
    const val VERTICAL_GESTURE_THRESHOLD_DP = 8f
    const val VERTICAL_DOMINANCE_RATIO = 1.25f
    fun wideRowHeightDp(availableHeight: Float, weights: List<Float>, scale: Float): Float =
        (availableHeight / weights.sum().coerceAtLeast(1f)).coerceIn(
            MIN_ROW_DP * scale.coerceIn(.7f, 1.3f), FIXED_ROW_DP * scale.coerceIn(.7f, 1.3f) * 1.5f)
    fun proportionedAutoRowHeightDp(adaptive: Boolean, baseRowHeight: Float,
        columnWidth: Float, contentScale: Float): Float {
        if (!adaptive) return baseRowHeight
        val scale = contentScale.coerceIn(.7f, 1.3f)
        val cardInset = 3f * scale
        val visibleWidth = (columnWidth - cardInset).coerceAtLeast(0f)
        val twoLessons = (visibleWidth * 1.75f + ROW_GAP_DP * scale + cardInset) / 2f
        val singleLesson = (16f + 13f + 8f + ROW_GAP_DP) * scale + cardInset
        val target = maxOf(singleLesson, twoLessons)
        return maxOf(baseRowHeight, target).coerceAtMost(maxOf(baseRowHeight, MAX_ROW_DP * scale))
    }

    val EVENING_START: LocalTime = LocalTime.of(18, 0)

    fun parseEveningStart(raw: String?): LocalTime =
        raw?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: EVENING_START

    data class VisibleSlots(
        val slots: List<TimeSlot>,
        val hiddenEveningCount: Int = 0
    )

    fun selectVisibleSlots(
        allCourses: List<CourseEntity>,
        timeSlots: List<TimeSlot>,
        visibleDays: Set<Int>,
        timeJson: String?,
        autoHideEmptyEvening: Boolean,
        eveningStart: LocalTime = EVENING_START
    ): VisibleSlots {
        if (!autoHideEmptyEvening || timeSlots.isEmpty()) return VisibleSlots(timeSlots)

        val firstEvening = timeSlots.indexOfFirst { it.start >= eveningStart }
        if (firstEvening < 0) return VisibleSlots(timeSlots)

        val relevantCourses = allCourses.filter { it.day in visibleDays }
        val hasUnknownCourse = relevantCourses.any {
            courseInterval(it, timeSlots, timeJson) == null
        }
        if (hasUnknownCourse) return VisibleSlots(timeSlots)

        val hasEveningCourse = relevantCourses.any { course ->
            val interval = courseInterval(course, timeSlots, timeJson) ?: return@any false
            interval.second > eveningStart
        }
        if (hasEveningCourse) return VisibleSlots(timeSlots)

        return VisibleSlots(
            slots = timeSlots.take(firstEvening),
            hiddenEveningCount = timeSlots.size - firstEvening
        )
    }

    fun compressEveningWeight(base: Float, slot: TimeSlot, lessons: List<ScheduleMoment.Lesson?>,
        enabled: Boolean, eveningStart: LocalTime = EVENING_START): Float =
        if (enabled && !slot.isPlaceholder && slot.start >= eveningStart &&
            lessons.none { it == null || it.start < slot.end && it.end > slot.start }) base * .55f else base

    fun emptyEveningRuns(slots: List<TimeSlot>, lessons: List<ScheduleMoment.Lesson?>,
        enabled: Boolean, eveningStart: LocalTime = EVENING_START): List<IntRange> {
        if (!enabled || lessons.any { it == null }) return emptyList()
        val runs = mutableListOf<IntRange>()
        var first = -1
        for (i in 0..slots.size) {
            val slot = slots.getOrNull(i)
            val empty = slot != null && !slot.isPlaceholder && slot.start >= eveningStart &&
                lessons.none { it != null && it.start < slot.end && it.end > slot.start }
            if (empty && first < 0) first = i
            if (!empty && first >= 0) { runs += first until i; first = -1 }
        }
        return runs
    }

    fun fitRowHeightDp(
        availableGridHeightDp: Float,
        slotWeights: List<Float>?,
        slotCount: Int,
        contentScale: Float
    ): Float {
        val safeScale = contentScale.coerceIn(0.7f, 1.3f)
        val minRow = MIN_ROW_DP * safeScale
        val defaultRow = DEFAULT_ROW_DP * safeScale
        val totalWeight = if (slotWeights.isNullOrEmpty()) {
            slotCount.coerceAtLeast(1).toFloat()
        } else {
            slotWeights.sum().coerceAtLeast(1f)
        }
        return (availableGridHeightDp / totalWeight)
            .coerceIn(minRow, defaultRow)
    }

    fun baseRowHeightDp(
        adaptive: Boolean,
        fitRowHeightDp: Float,
        contentScale: Float
    ): Float = if (adaptive) {
        fitRowHeightDp
    } else {
        FIXED_ROW_DP * contentScale.coerceIn(0.7f, 1.3f)
    }

    fun manualRowHeightDp(
        baseRowHeightDp: Float,
        verticalScale: Float,
        minRowHeightDp: Float,
        maxRowHeightDp: Float
    ): Float = (baseRowHeightDp * verticalScale).coerceIn(minRowHeightDp, maxRowHeightDp)

    fun locksVerticalResize(
        startVerticalSpan: Float,
        currentVerticalSpan: Float,
        startHorizontalSpan: Float,
        currentHorizontalSpan: Float,
        thresholdDp: Float = VERTICAL_GESTURE_THRESHOLD_DP,
        dominanceRatio: Float = VERTICAL_DOMINANCE_RATIO
    ): Boolean {
        val verticalDelta = abs(currentVerticalSpan - startVerticalSpan)
        val horizontalDelta = abs(currentHorizontalSpan - startHorizontalSpan)
        return verticalDelta >= thresholdDp &&
            verticalDelta >= horizontalDelta * dominanceRatio
    }

    fun rowHeightFromVerticalSpan(
        startRowHeightDp: Float,
        startVerticalSpan: Float,
        currentVerticalSpan: Float,
        minRowHeightDp: Float,
        maxRowHeightDp: Float
    ): Float {
        if (startVerticalSpan <= 0f) return startRowHeightDp.coerceIn(minRowHeightDp, maxRowHeightDp)
        val ratio = (currentVerticalSpan / startVerticalSpan).coerceAtLeast(0.1f)
        return (startRowHeightDp * ratio).coerceIn(minRowHeightDp, maxRowHeightDp)
    }

    private fun courseInterval(
        course: CourseEntity,
        timeSlots: List<TimeSlot>,
        timeJson: String?
    ): Pair<LocalTime, LocalTime>? {
        val mapped = timeJson?.let {
            TimeTableUtils.courseTimeParts(
                course.startNode,
                course.step,
                it,
                course.ownTime,
                course.startTime,
                course.endTime
            )
        }
        val parts = mapped ?: run {
            val endNode = course.startNode + course.step.coerceAtLeast(1) - 1
            val first = timeSlots.firstOrNull { slot -> slot.nodeStart == course.startNode }
            val last = timeSlots.firstOrNull { slot -> slot.nodeStart == endNode }
            if (first == null || last == null) return null
            first.displayStart to last.displayEnd
        }
        val start = runCatching { LocalTime.parse(parts.first) }.getOrNull() ?: return null
        val end = runCatching { LocalTime.parse(parts.second) }.getOrNull() ?: return null
        return if (end > start) start to end else null
    }
}
