package com.imsx3d.classy.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UniqueTableNameTest {

    private val tableNames = listOf("春季课表", "考试周", "作息表2")
    private val periodNames = listOf("默认作息", "作息表")

    @Test
    fun taken_when_name_in_course_tables() {
        assertTrue(TimeTableUtils.isTableNameTaken("春季课表", tableNames, periodNames))
    }

    @Test
    fun taken_when_name_in_period_tables() {
        assertTrue(TimeTableUtils.isTableNameTaken("默认作息", tableNames, periodNames))
    }

    @Test
    fun not_taken_when_name_absent_from_both() {
        assertFalse(TimeTableUtils.isTableNameTaken("全新名字", tableNames, periodNames))
    }

    @Test
    fun exclude_self_row_by_id() {
        assertFalse(
            TimeTableUtils.isTableNameTaken(
                "春季课表", tableNames, periodNames,
                excludeCourseTableId = 7L, courseTableNamesById = mapOf(7L to "春季课表")
            )
        )
    }

    @Test
    fun exclude_self_period_table_by_id() {
        assertFalse(
            TimeTableUtils.isTableNameTaken(
                "作息表", tableNames, periodNames,
                excludePeriodTableId = 3L, periodTableNamesById = mapOf(3L to "作息表")
            )
        )
    }

    @Test
    fun exclusion_only_skips_named_row_not_others() {
        assertTrue(
            TimeTableUtils.isTableNameTaken(
                "春季课表", tableNames, periodNames,
                excludeCourseTableId = 99L, courseTableNamesById = mapOf(99L to "别的表")
            )
        )
    }

    @Test
    fun suggest_returns_original_when_free() {
        assertEquals("新表", TimeTableUtils.suggestUniqueName("新表", tableNames, periodNames))
    }

    @Test
    fun suggest_appends_2_when_base_taken() {
        assertEquals("作息表3", TimeTableUtils.suggestUniqueName("作息表", tableNames, periodNames))
    }

    @Test
    fun suggest_appends_2_when_only_base_taken() {
        assertEquals("默认作息2", TimeTableUtils.suggestUniqueName("默认作息", tableNames, periodNames))
    }

    @Test
    fun suggest_increments_until_free() {
        assertEquals("作息表3", TimeTableUtils.suggestUniqueName("作息表", tableNames, periodNames))
    }

    @Test
    fun suggest_blank_falls_back_to_default() {
        assertEquals("作息表2", TimeTableUtils.suggestUniqueName("", listOf("作息表"), periodNames, defaultName = "作息表"))
    }

    @Test
    fun suggest_avoids_both_paren_and_plain_variants() {
        val t = listOf("作息表", "作息表2", "作息表(2)")
        assertEquals("作息表3", TimeTableUtils.suggestUniqueName("作息表", t, emptyList()))
    }
}
