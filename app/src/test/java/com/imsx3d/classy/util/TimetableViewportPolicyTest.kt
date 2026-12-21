package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class TimetableViewportPolicyTest {
    @Test fun emptyRunsKeepKnownSinglePeriodsAndNeverFoldAnUnresolvedCourse() {
        val slots = TimeTableUtils.timeSlotsFor(TimeTableUtils.DEFAULT_TIME_JSON)
        val runs = TimetableViewportPolicy.emptyEveningRuns(slots, emptyList(), true)
        assertTrue(runs.isNotEmpty())
        assertTrue(runs.flatMap { it.toList() }.all { slots[it].start >= TimetableViewportPolicy.EVENING_START })
        assertEquals(emptyList<IntRange>(), TimetableViewportPolicy.emptyEveningRuns(slots, listOf(null), true))
        assertEquals(emptyList<IntRange>(), TimetableViewportPolicy.emptyEveningRuns(slots, emptyList(), false))
        val first = runs.first().first
        val lesson = ScheduleMoment.lesson(course(9, startNode = slots[first].nodeStart), timeJson)!!
        assertTrue(TimetableViewportPolicy.emptyEveningRuns(slots, listOf(lesson), true).none { first in it })
    }
    @org.junit.Test fun wideViewportStopsAtOneAndAHalfRegularRows() {
        val weights = List(8) { 1f } + List(4) { .55f }
        val row = TimetableViewportPolicy.wideRowHeightDp(1000f, weights, 1f)
        org.junit.Assert.assertEquals(TimetableViewportPolicy.FIXED_ROW_DP * 1.5f, row, .01f)
        org.junit.Assert.assertTrue(row * weights.sum() < 1000f)
        org.junit.Assert.assertEquals(row, TimetableViewportPolicy.wideRowHeightDp(1000f, listOf(1f, 1f), 1f), .01f)
    }


    private val timeJson = TimeTableUtils.DEFAULT_TIME_JSON
    private val slots = TimeTableUtils.timeSlotsFor(timeJson)

    private fun course(
        id: Long,
        day: Int = 1,
        startNode: Int = 1,
        step: Int = 1,
        ownTime: Boolean = false,
        startTime: String = "",
        endTime: String = ""
    ) = CourseEntity(
        id = id,
        groupId = "group-$id",
        tableId = 1L,
        courseName = "Course $id",
        day = day,
        startNode = startNode,
        step = step,
        startWeek = 1,
        endWeek = 16,
        color = "#FF6750A4",
        ownTime = ownTime,
        startTime = startTime,
        endTime = endTime
    )

    @Test
    fun empty_evening_compresses_but_daytime_and_unknown_times_do_not() {
        val night = slots.first { it.start >= TimetableViewportPolicy.EVENING_START }
        assertEquals(.55f, TimetableViewportPolicy.compressEveningWeight(1f, night, emptyList(), true), .001f)
        assertEquals(1f, TimetableViewportPolicy.compressEveningWeight(1f, night, listOf(null), true), .001f)
        assertEquals(1f, TimetableViewportPolicy.compressEveningWeight(1f, slots.first(), emptyList(), true), .001f)
        assertEquals(1f, TimetableViewportPolicy.compressEveningWeight(1f, night, emptyList(), false), .001f)
    }

    @Test
    fun an_own_time_course_overlapping_evening_retains_the_row() {
        val night = slots.first { it.start >= TimetableViewportPolicy.EVENING_START }
        val lesson = ScheduleMoment.lesson(course(1, ownTime = true,
            startTime = night.start.minusMinutes(10).toString(), endTime = night.start.plusMinutes(10).toString()), timeJson)
        assertTrue(lesson != null)
        assertEquals(1f, TimetableViewportPolicy.compressEveningWeight(1f, night, listOf(lesson), true), .001f)
        val touching = lesson!!.copy(end = night.start)
        assertEquals(.55f, TimetableViewportPolicy.compressEveningWeight(1f, night, listOf(touching), true), .001f)
    }

    @Test
    fun no_term_evening_course_hides_trailing_evening_slots() {
        val result = TimetableViewportPolicy.selectVisibleSlots(
            allCourses = listOf(course(id = 1, startNode = 1)),
            timeSlots = slots,
            visibleDays = (1..5).toSet(),
            timeJson = timeJson,
            autoHideEmptyEvening = true
        )

        assertEquals(8, result.slots.size)
        assertEquals(4, result.hiddenEveningCount)
        assertEquals(17, result.slots.last().end.hour)
    }

    @Test
    fun any_term_evening_course_keeps_all_evening_slots() {
        val result = TimetableViewportPolicy.selectVisibleSlots(
            allCourses = listOf(course(id = 1, startNode = 9)),
            timeSlots = slots,
            visibleDays = (1..5).toSet(),
            timeJson = timeJson,
            autoHideEmptyEvening = true
        )

        assertEquals(12, result.slots.size)
        assertEquals(0, result.hiddenEveningCount)
    }

    @Test
    fun custom_course_crossing_18_00_keeps_evening_slots() {
        val result = TimetableViewportPolicy.selectVisibleSlots(
            allCourses = listOf(
                course(
                    id = 1,
                    startNode = 8,
                    ownTime = true,
                    startTime = "17:30",
                    endTime = "18:20"
                )
            ),
            timeSlots = slots,
            visibleDays = (1..5).toSet(),
            timeJson = timeJson,
            autoHideEmptyEvening = true
        )

        assertEquals(12, result.slots.size)
    }

    @Test
    fun evening_course_on_hidden_weekend_does_not_affect_weekday_view() {
        val result = TimetableViewportPolicy.selectVisibleSlots(
            allCourses = listOf(course(id = 1, day = 6, startNode = 9)),
            timeSlots = slots,
            visibleDays = (1..5).toSet(),
            timeJson = timeJson,
            autoHideEmptyEvening = true
        )

        assertEquals(8, result.slots.size)
    }

    @Test
    fun unresolvable_course_keeps_full_table_as_safe_fallback() {
        val result = TimetableViewportPolicy.selectVisibleSlots(
            allCourses = listOf(course(id = 1, startNode = 99)),
            timeSlots = slots,
            visibleDays = (1..5).toSet(),
            timeJson = timeJson,
            autoHideEmptyEvening = true
        )

        assertEquals(12, result.slots.size)
    }

    @Test
    fun disabling_auto_hide_keeps_full_table() {
        val result = TimetableViewportPolicy.selectVisibleSlots(
            allCourses = emptyList(),
            timeSlots = slots,
            visibleDays = (1..5).toSet(),
            timeJson = timeJson,
            autoHideEmptyEvening = false
        )

        assertEquals(12, result.slots.size)
        assertEquals(0, result.hiddenEveningCount)
    }

    @Test
    fun fit_height_respects_weighted_slots_and_readability_bounds() {
        assertEquals(
            36f,
            TimetableViewportPolicy.fitRowHeightDp(
                availableGridHeightDp = 50f,
                slotWeights = listOf(1f, 1f, 0.5f),
                slotCount = 3,
                contentScale = 1f
            ),
            0.001f
        )
        assertEquals(
            56f,
            TimetableViewportPolicy.fitRowHeightDp(
                availableGridHeightDp = 300f,
                slotWeights = listOf(1f, 1f),
                slotCount = 2,
                contentScale = 1f
            ),
            0.001f
        )
    }

    @Test
    fun horizontal_span_does_not_lock_vertical_resize() {
        assertTrue(
            !TimetableViewportPolicy.locksVerticalResize(
                startVerticalSpan = 100f,
                currentVerticalSpan = 102f,
                startHorizontalSpan = 100f,
                currentHorizontalSpan = 140f
            )
        )
    }

    @Test
    fun vertical_span_locks_and_clamps_row_height() {
        assertTrue(
            TimetableViewportPolicy.locksVerticalResize(
                startVerticalSpan = 100f,
                currentVerticalSpan = 140f,
                startHorizontalSpan = 100f,
                currentHorizontalSpan = 102f
            )
        )
        assertEquals(
            96f,
            TimetableViewportPolicy.rowHeightFromVerticalSpan(
                startRowHeightDp = 56f,
                startVerticalSpan = 100f,
                currentVerticalSpan = 300f,
                minRowHeightDp = 36f,
                maxRowHeightDp = 96f
            ),
            0.001f
        )
        assertEquals(
            36f,
            TimetableViewportPolicy.rowHeightFromVerticalSpan(
                startRowHeightDp = 56f,
                startVerticalSpan = 100f,
                currentVerticalSpan = 10f,
                minRowHeightDp = 36f,
                maxRowHeightDp = 96f
            ),
            0.001f
        )
    }

    @Test
    fun parse_evening_start_falls_back_to_default_on_garbage() {
        assertEquals(
            TimetableViewportPolicy.EVENING_START,
            TimetableViewportPolicy.parseEveningStart("not-a-time")
        )
        assertEquals(
            TimetableViewportPolicy.EVENING_START,
            TimetableViewportPolicy.parseEveningStart(null)
        )
        assertEquals(
            LocalTime.of(19, 30),
            TimetableViewportPolicy.parseEveningStart("19:30")
        )
    }

    @Test
    fun custom_evening_start_beyond_last_slot_keeps_full_table() {
        val result = TimetableViewportPolicy.selectVisibleSlots(
            allCourses = listOf(course(id = 1, startNode = 9)),
            timeSlots = slots,
            visibleDays = (1..5).toSet(),
            timeJson = timeJson,
            autoHideEmptyEvening = true,
            eveningStart = LocalTime.of(23, 0)
        )

        assertEquals(12, result.slots.size)
        assertEquals(0, result.hiddenEveningCount)
    }

    @Test
    fun custom_time_course_reaching_default_evening_keeps_evening_slots() {
        val result = TimetableViewportPolicy.selectVisibleSlots(
            allCourses = listOf(
                course(
                    id = 1,
                    startNode = 8,
                    ownTime = true,
                    startTime = "16:30",
                    endTime = "18:10"
                )
            ),
            timeSlots = slots,
            visibleDays = (1..5).toSet(),
            timeJson = timeJson,
            autoHideEmptyEvening = true
        )

        assertEquals(12, result.slots.size)
    }

    @Test
    fun base_row_height_is_fixed_when_adaptive_disabled() {
        assertEquals(
            52f,
            TimetableViewportPolicy.baseRowHeightDp(adaptive = false, fitRowHeightDp = 40f, contentScale = 1f),
            0.001f
        )
        assertEquals(
            40f,
            TimetableViewportPolicy.baseRowHeightDp(adaptive = true, fitRowHeightDp = 40f, contentScale = 1f),
            0.001f
        )
    }

    @Test
    fun auto_proportion_uses_the_visible_card_width_and_preserves_manual_sizes() {
        val row = TimetableViewportPolicy.proportionedAutoRowHeightDp(true, 60f, 83f, 1f)
        assertEquals(1.75f, (row * 2f - 4f - 3f) / (83f - 3f), .001f)
        assertEquals(60f, TimetableViewportPolicy.proportionedAutoRowHeightDp(false, 60f, 83f, 1f), 0f)
        assertEquals(60f, TimetableViewportPolicy.proportionedAutoRowHeightDp(true, 60f, 35f, 1f), 0f)
        assertEquals(96f, TimetableViewportPolicy.proportionedAutoRowHeightDp(true, 60f, 300f, 1f), 0f)
    }

    @Test
    fun manual_row_height_scales_both_ways_within_bounds() {
        assertEquals(
            36f,
            TimetableViewportPolicy.manualRowHeightDp(
                baseRowHeightDp = 52f, verticalScale = 0.5f, minRowHeightDp = 36f, maxRowHeightDp = 96f
            ),
            0.001f
        )
        assertEquals(
            96f,
            TimetableViewportPolicy.manualRowHeightDp(
                baseRowHeightDp = 52f, verticalScale = 3f, minRowHeightDp = 36f, maxRowHeightDp = 96f
            ),
            0.001f
        )
        assertEquals(
            52f,
            TimetableViewportPolicy.manualRowHeightDp(
                baseRowHeightDp = 52f, verticalScale = 1f, minRowHeightDp = 36f, maxRowHeightDp = 96f
            ),
            0.001f
        )
    }
}
