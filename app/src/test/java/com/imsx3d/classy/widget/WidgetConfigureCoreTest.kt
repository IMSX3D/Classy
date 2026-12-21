package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetConfigureCoreTest {

    @Test
    fun `first add has no entry so decision is first-add`() {
        assertTrue(WidgetConfigureCore.isFirstAdd(existingBinding = null))
    }

    @Test
    fun `sentinel entry means the widget exists so decision is editor`() {
        assertFalse(
            "sentinel must count as already added - otherwise the long-press " +
                "edit route would re-auto-finish instead of opening the editor",
            WidgetConfigureCore.isFirstAdd(WidgetConfigureCore.FIRST_ADD_BINDING)
        )
    }

    @Test
    fun `real binding means the widget exists so decision is editor`() {
        assertFalse(WidgetConfigureCore.isFirstAdd(7L))
    }

    @Test
    fun `sentinel value is the stable 0L contract`() {
        assertEquals(0L, WidgetConfigureCore.FIRST_ADD_BINDING)
    }

    @Test
    fun `sentinel never leaks into the editor as an explicit binding`() {
        assertNull(WidgetEditCore.displayBinding(WidgetConfigureCore.FIRST_ADD_BINDING))
    }
}
