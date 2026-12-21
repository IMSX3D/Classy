package com.imsx3d.classy.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekRangeOverlapTest {

    @Test
    fun disjointWeeklyRanges_noOverlap() {
        assertFalse(weekRangesOverlap(1, 5, 0, 6, 10, 0))
    }

    @Test
    fun overlappingWeeklyRanges_overlap() {
        assertTrue(weekRangesOverlap(1, 5, 0, 3, 8, 0))
    }

    @Test
    fun oddVsEven_disjoint() {
        assertFalse(weekRangesOverlap(1, 5, 1, 2, 8, 2))
    }

    @Test
    fun oddVsOdd_overlap() {
        assertTrue(weekRangesOverlap(1, 5, 1, 3, 8, 1))
    }

    @Test
    fun weeklyVsOdd_overlap() {
        assertTrue(weekRangesOverlap(1, 5, 0, 3, 8, 1))
    }

    @Test
    fun weeklyVsEven_overlap() {
        assertTrue(weekRangesOverlap(2, 6, 0, 1, 5, 2))
    }

    @Test
    fun evenVsOdd_disjointRanges() {
        assertFalse(weekRangesOverlap(1, 5, 2, 6, 10, 1))
    }

    @Test
    fun singleWeekBoundary_overlap() {
        assertTrue(weekRangesOverlap(5, 5, 0, 5, 10, 0))
    }
}
