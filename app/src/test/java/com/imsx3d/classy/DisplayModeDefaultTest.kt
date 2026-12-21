package com.imsx3d.classy

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayModeDefaultTest {

    @Test
    fun `display_mode key literal is stable`() {
        assertEquals(
            "KEY_DISPLAY_MODE 字面量必须固定为 display_mode (跨版本稳定, 老用户已存值可读)",
            "display_mode", com.imsx3d.classy.util.AppPrefs.KEY_DISPLAY_MODE
        )
    }
}
