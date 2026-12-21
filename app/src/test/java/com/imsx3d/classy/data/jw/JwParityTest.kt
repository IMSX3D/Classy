package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Test

class JwParityTest {

    @Test
    fun weekly_parity_zero_returns_range_untouched() {
        assertEquals(3 to 16, JwParity.adjustedRange(3, 16, 0))
        assertEquals(6 to 6, JwParity.adjustedRange(6, 6, 0))
    }

    @Test
    fun odd_parity_bumps_even_start_to_odd() {
        assertEquals(3 to 15, JwParity.adjustedRange(2, 15, 1))
        assertEquals(3 to 15, JwParity.adjustedRange(3, 15, 1))
    }

    @Test
    fun even_parity_bumps_odd_start_to_even() {
        assertEquals(2 to 16, JwParity.adjustedRange(1, 16, 2))
        assertEquals(2 to 16, JwParity.adjustedRange(2, 16, 2))
    }

    @Test
    fun single_week_range_with_mismatched_parity_does_not_invert() {
        assertEquals(7 to 7, JwParity.adjustedRange(6, 6, 1))
        assertEquals(6 to 6, JwParity.adjustedRange(5, 5, 2))
    }

    @Test
    fun discrete_week_series_with_parity_each_segment_stays_ordered() {
        val out = listOf(2, 4, 6, 8).map { JwParity.adjustedRange(it, it, 2) }
        assertEquals(listOf(2 to 2, 4 to 4, 6 to 6, 8 to 8), out)
    }
}
