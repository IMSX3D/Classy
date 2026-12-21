package com.imsx3d.classy.widget

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class FixedWindowWeekTest {

    private fun course(id: Long) = CourseEntity(
        id = id, groupId = "g$id", tableId = 1L, courseName = "课$id",
        day = 1, startNode = 1, step = 1,
        startWeek = 1, endWeek = 20, color = "blue",
        ownTime = true, isIrregularTime = true, startTime = "08:00", endTime = "09:40"
    )

    private fun day(dow: Int, n: Int) = DayData(
        LocalDate.now(), dow, (1..n).map { course((dow * 100 + it).toLong()) }, ""
    )


    @Test
    fun `weeklist column truncates with plus-N footer`() {
        val wins = WeekListWidgetReceiver.computeWeekListWindows(
            listOf(day(1, 5)), 110f, 0f
        )
        val w = wins.single()
        assertEquals(1, w.visible.size)
        assertTrue(w.footer)
        assertEquals(4, w.hiddenAheadCourses)
    }

    @Test
    fun `weeklist column without overflow has no footer`() {
        val w = WeekListWidgetReceiver.computeWeekListWindows(
            listOf(day(1, 2)), 110f, 0f
        ).single()
        assertEquals(2, w.visible.size)
        assertFalse(w.footer)
        assertEquals(0, w.hiddenAheadCourses)
    }

    @Test
    fun `weeklist footer drops when budget leaves zero rows`() {
        val w = WeekListWidgetReceiver.computeWeekListWindows(
            listOf(day(1, 5)), 110f, 16f
        ).single()
        assertEquals(1, w.visible.size)
        assertFalse("0 行回退: 不得纯页脚", w.footer)
        assertEquals(4, w.hiddenAheadCourses)
    }

    @Test
    fun `weeklist is head-only never all-done`() {
        val w = WeekListWidgetReceiver.computeWeekListWindows(
            listOf(day(1, 2)), 110f, 0f
        ).single()
        assertEquals(FixedWindowCore.Status.NONE, w.status)
        assertEquals(101L, w.visible.first().row.courses.first().id)
    }

    @Test
    fun `weeklist columns are independent`() {
        val wins = WeekListWidgetReceiver.computeWeekListWindows(
            listOf(day(1, 5), day(2, 1)), 110f, 0f
        )
        assertEquals(2, wins.size)
        assertTrue(wins[0].footer)
        assertFalse(wins[1].footer)
        assertEquals(1, wins[1].visible.size)
    }


    private val lineH = 12f

    private fun viewWindows(days: List<DayData>, hDp: Float, statusH: Float, lines: Int = 1) =
        WeekViewWidgetReceiver.computeWeekViewWindows(days, hDp, statusH, lineH) {
            lines * lineH + 3f
        }

    @Test
    fun `weekview column truncates with plus-N footer`() {
        val w = viewWindows(listOf(day(1, 5)), 110f, 0f).single()
        assertEquals(2, w.visible.size)
        assertTrue(w.footer)
        assertEquals(3, w.hiddenAheadCourses)
    }

    @Test
    fun `weekview measures wrapped two-line titles in budget`() {
        val w = viewWindows(listOf(day(1, 5)), 110f, 0f, lines = 2).single()
        assertEquals(1, w.visible.size)
        assertTrue(w.footer)
        assertEquals(4, w.hiddenAheadCourses)
    }

    @Test
    fun `weekview fits branch has no footer`() {
        val w = viewWindows(listOf(day(1, 3)), 110f, 0f).single()
        assertEquals(3, w.visible.size)
        assertFalse(w.footer)
    }


    private fun src(name: String): String =
        File("src/main/java/com/imsx3d/classy/widget/$name").readText()
}
