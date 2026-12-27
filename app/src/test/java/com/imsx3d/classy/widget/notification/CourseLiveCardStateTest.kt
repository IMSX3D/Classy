package com.imsx3d.classy.widget.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseLiveCardStateTest {
    @Test
    fun `progress follows OPPO window from zero to one hundred`() {
        assertEquals(0, progressPercent(1_000L, 11_000L, 1_000L))
        assertEquals(50, progressPercent(1_000L, 11_000L, 6_000L))
        assertEquals(100, progressPercent(1_000L, 11_000L, 11_000L))
    }

    @Test
    fun `progress clamps before and after window`() {
        assertEquals(0, progressPercent(1_000L, 11_000L, 0L))
        assertEquals(100, progressPercent(1_000L, 11_000L, 20_000L))
    }

    @Test
    fun `state exposes active lifecycle and shared detail text`() {
        val state = CourseLiveCardState(
            courseName = "高等数学",
            room = "A301",
            teacher = "张老师",
            startTime = "08:00",
            notifyEpoch = 1_000L,
            classEpoch = 11_000L,
            nowEpoch = 6_000L,
            updateSequence = 3
        )

        assertTrue(state.isActive)
        assertEquals(50, state.progress)
        assertEquals("高等数学", state.primaryText)
        assertEquals("08:00  ·  A301  ·  张老师", state.detailText)
    }

    @Test
    fun `state ends at class epoch`() {
        val state = CourseLiveCardState(
            courseName = "英语",
            room = "B202",
            teacher = "",
            startTime = "10:00",
            notifyEpoch = 1_000L,
            classEpoch = 11_000L,
            nowEpoch = 11_000L
        )

        assertFalse(state.isActive)
        assertEquals(100, state.progress)
        assertEquals("10:00  ·  B202", state.detailText)
    }

    @Test
    fun postClassDelayIsBoundedByLessonEnd() {
        assertEquals(14_000L, visibleUntilEpoch(10_000L, 30_000L, 4_000L))
        assertEquals(12_000L, visibleUntilEpoch(10_000L, 12_000L, 4_000L))
    }

    @Test
    fun missingEndTimeDisablesDelayedDisplay() {
        assertEquals(10_000L, visibleUntilEpoch(10_000L, 0L, 4_000L))
        assertEquals(10_000L, visibleUntilEpoch(10_000L, 9_000L, 4_000L))
    }

    @Test
    fun zeroOrNegativeDelayKeepsTheOriginalClassEnd() {
        assertEquals(10_000L, visibleUntilEpoch(10_000L, 30_000L, 0L))
        assertEquals(10_000L, visibleUntilEpoch(10_000L, 30_000L, -1L))
    }

    @Test
    fun delayAdditionSaturatesWhenEpochWouldOverflow() {
        assertEquals(Long.MAX_VALUE, visibleUntilEpoch(Long.MAX_VALUE - 2_000L, Long.MAX_VALUE, 5_000L))
    }

    @Test
    fun postClassStateKeepsRoomAndStopsCountdown() {
        val state = CourseLiveCardState(
            courseName = "英语", room = "B202", teacher = "", startTime = "10:00",
            notifyEpoch = 1_000L, classEpoch = 11_000L, nowEpoch = 12_000L,
            endEpoch = 20_000L, postClassDelayMillis = 5_000L
        )
        assertTrue(state.isPostClass)
        assertEquals(0, state.remainingMinutes)
    }

    @Test
    fun defaultStateRetainsTheExistingClassEnd() {
        val state = CourseLiveCardState(
            courseName = "数学", room = "A301", teacher = "", startTime = "08:00",
            notifyEpoch = 1_000L, classEpoch = 11_000L, nowEpoch = 10_999L,
            endEpoch = 20_000L
        )

        assertEquals(11_000L, visibleUntilEpoch(state.classEpoch, state.endEpoch, state.postClassDelayMillis))
        assertTrue(state.isActive)
        assertTrue(state.isBeforeClass)
        assertTrue(state.useBannerCountdown)
    }

    @Test
    fun retainedCardRedrawsAtStartAndExpiresSilentlyAtLessonEnd() {
        val before = CourseLiveCardState(
            "Math", "A301", "", "08:00", 1_000L, 11_000L, 10_999L,
            endEpoch = 14_000L, postClassDelayMillis = 10_000L
        )
        assertEquals(11_000L, before.nextTransition)
        assertTrue(before.canAlert)
        assertFalse(before.copy(updateSequence = 2).canAlert)
        assertFalse(before.useBannerCountdown)
        val started = before.copy(nowEpoch = before.classEpoch)
        assertTrue(started.isActive)
        assertFalse(started.useBannerCountdown)
        assertFalse(started.canAlert)
        assertEquals(100, started.progress)
        assertEquals(14_000L, started.nextTransition)
        assertFalse(started.copy(nowEpoch = started.endEpoch).isActive)
    }
}
