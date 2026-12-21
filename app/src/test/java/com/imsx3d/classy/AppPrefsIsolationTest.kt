package com.imsx3d.classy

import com.imsx3d.classy.util.AppPrefs
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPrefsIsolationTest {

    @Test
    fun widget_and_course_colorless_keys_are_different_literals() {
        assertNotEquals(
            "B 键必须与 A 键字面量不同(零互读前置条件)",
            AppPrefs.KEY_WIDGET_COLORLESS,
            AppPrefs.KEY_COURSE_COLORLESS
        )
    }

    @Test
    fun course_colorless_key_value_is_exact_string() {
        assertTrue(
            "B 键字面量必须固定为 course_colorless(便于跨版本稳定)",
            AppPrefs.KEY_COURSE_COLORLESS == "course_colorless"
        )
    }

    @Test
    fun widget_colorless_key_value_is_unchanged() {
        assertTrue(
            "A 键字面量必须保持 widget_colorless",
            AppPrefs.KEY_WIDGET_COLORLESS == "widget_colorless"
        )
    }

    @Test
    fun both_keys_reachable_statically() {
        val a: String = AppPrefs.KEY_WIDGET_COLORLESS
        val b: String = AppPrefs.KEY_COURSE_COLORLESS
        assertTrue(a.isNotEmpty())
        assertTrue(b.isNotEmpty())
        assertFalse("纯 JVM 编译断言占位:保证非空且不可合并", a == b)
    }

    @Test
    fun conflict_default_top_key_value_is_unchanged() {
        assertTrue(
            "KEY_CONFLICT_DEFAULT_TOP 必须保持 conflict_default_top",
            AppPrefs.KEY_CONFLICT_DEFAULT_TOP == "conflict_default_top"
        )
    }
}