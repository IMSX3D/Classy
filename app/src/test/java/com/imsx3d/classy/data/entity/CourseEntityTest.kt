package com.imsx3d.classy.data.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseEntityTest {

    private fun c(startWeek: Int, endWeek: Int, type: Int) = CourseEntity(
        id = 0,
        groupId = "",
        tableId = 0,
        courseName = "test",
        day = 1,
        startNode = 1,
        step = 1,
        startWeek = startWeek,
        endWeek = endWeek,
        type = type,
        color = "#FF6750A4"
    )


    @Test
    fun type3_singleWeek_onlyThatWeek() {
        val course = c(6, 6, 3)
        assertTrue("第6周应该上", course.inWeek(6))
        assertFalse("第5周应该不上", course.inWeek(5))
        assertFalse("第7周应该不上", course.inWeek(7))
    }

    @Test
    fun type3_rangeInsideInWeek() {
        val course = c(4, 8, 3)
        for (w in 1..16) {
            val expected = w in 4..8
            assertEqualsSafe("第${w}周", expected, course.inWeek(w))
        }
    }


    @Test
    fun type0_weekly_anyWeekInRange() {
        val course = c(1, 16, 0)
        for (w in 1..16) assertTrue(course.inWeek(w))
        assertFalse(course.inWeek(0))
        assertFalse(course.inWeek(17))
    }

    @Test
    fun type1_oddWeeksOnly() {
        val course = c(1, 16, 1)
        for (w in 1..16) {
            assertEqualsSafe("第${w}周", w % 2 == 1, course.inWeek(w))
        }
    }

    @Test
    fun type2_evenWeeksOnly() {
        val course = c(1, 16, 2)
        for (w in 1..16) {
            assertEqualsSafe("第${w}周", w % 2 == 0, course.inWeek(w))
        }
    }

    @Test
    fun type4_fallsBackToEveryWeekInsideRange_legacySafety() {
        val course = c(6, 6, 4)
        assertTrue(course.inWeek(6))
    }

    @Test
    fun weekBeforeStart_returnsFalse() {
        val course = c(6, 10, 0)
        assertFalse(course.inWeek(5))
        assertFalse(course.inWeek(0))
    }

    @Test
    fun weekAfterEnd_returnsFalse() {
        val course = c(1, 8, 0)
        assertFalse(course.inWeek(9))
        assertFalse(course.inWeek(16))
    }

    private fun assertEqualsSafe(msg: String, expected: Boolean, actual: Boolean) {
        if (expected != actual) throw AssertionError("$msg: expected=$expected actual=$actual")
    }


    @Test
    fun colorMode_defaultIsGROUP() {
        val course = CourseEntity(
            id = 1, groupId = "g", tableId = 1, courseName = "x",
            day = 1, startNode = 1, step = 1,
            startWeek = 1, endWeek = 16,
            color = "#FF6750A4"
        )
        assertEquals(0, course.colorMode)
        assertEquals(CourseColorMode.GROUP, course.colorMode)
    }

    @Test
    fun colorMode_explicitCUSTOM_preserved() {
        val course = CourseEntity(
            id = 1, groupId = "g", tableId = 1, courseName = "x",
            day = 1, startNode = 1, step = 1,
            startWeek = 1, endWeek = 16,
            color = "#FF112233",
            colorMode = CourseColorMode.CUSTOM
        )
        assertEquals(2, course.colorMode)
        assertEquals("#FF112233", course.color)
    }

    @Test
    fun colorMode_AUTO_valueStoredAsInt() {
        val course = CourseEntity(
            id = 1, groupId = "g", tableId = 1, courseName = "x",
            day = 1, startNode = 1, step = 1,
            startWeek = 1, endWeek = 16,
            color = "",
            colorMode = CourseColorMode.AUTO
        )
        assertEquals(1, course.colorMode)
    }
}