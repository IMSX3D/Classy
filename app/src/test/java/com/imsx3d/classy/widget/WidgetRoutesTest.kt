package com.imsx3d.classy.widget

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WidgetRoutesTest {

    @Test
    fun `tap requestCode is the widget id`() {
        assertEquals(42, WidgetRoutes.tapRequestCode(42))
    }

    @Test
    fun `different widget instances get different pending intent request codes`() {
        assertNotEquals(
            WidgetRoutes.tapRequestCode(1),
            WidgetRoutes.tapRequestCode(2)
        )
    }

    @Test
    fun `tap flags launch or reuse the app task`() {
        val expected = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        assertEquals(expected, WidgetRoutes.TAP_FLAGS)
    }

    @Test
    fun `routing identity is stable across repeated lookups`() {
        assertEquals(
            WidgetRoutes.tapRequestCode(7),
            WidgetRoutes.tapRequestCode(7)
        )
    }
}