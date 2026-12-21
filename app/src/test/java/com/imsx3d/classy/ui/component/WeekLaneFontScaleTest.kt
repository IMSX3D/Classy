package com.imsx3d.classy.ui.component

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class WeekLaneFontScaleTest {

    @Test
    fun wide_lane_keeps_full_scale() {
        assertEquals(1f, weekLaneFontScale(150.dp))
        assertEquals(1f, weekLaneFontScale(300.dp))
    }

    @Test
    fun narrow_lane_scales_linearly() {
        assertEquals(100f / 150f, weekLaneFontScale(100.dp), 0.0001f)
    }

    @Test
    fun very_narrow_lane_floors_at_0_6() {
        assertEquals(0.6f, weekLaneFontScale(66.dp))
        assertEquals(0.6f, weekLaneFontScale(10.dp))
    }
}
