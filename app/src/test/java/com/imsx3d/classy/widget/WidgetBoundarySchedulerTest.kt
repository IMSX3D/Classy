package com.imsx3d.classy.widget

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WidgetBoundarySchedulerTest {
    @Test fun `single alarm visits the end then midnight`() {
        val end = java.time.LocalTime.of(10, 0)
        fun next(at: String) = WidgetBoundaryScheduler.nextRefreshAt(listOf(end), java.time.LocalDateTime.parse(at))
        assertEquals(java.time.LocalDateTime.parse("2026-11-03T10:00"), next("2026-11-03T09:59"))
        assertEquals(java.time.LocalDateTime.parse("2026-11-04T00:00"), next("2026-11-03T10:00"))
    }

    @Test fun `a late lesson end re-arms midnight`() {
        assertEquals(java.time.LocalDateTime.parse("2026-11-04T00:00"), WidgetBoundaryScheduler.nextRefreshAt(
            listOf(java.time.LocalTime.of(23, 55)), java.time.LocalDateTime.parse("2026-11-03T23:56")))
    }


    @Test
    fun `no boundaries yields null`() {
        assertNull(WidgetBoundaryScheduler.nextBoundaryMin(emptyList(), 540))
    }

    @Test
    fun `picks earliest future boundary at the lesson end`() {
        assertEquals(600, WidgetBoundaryScheduler.nextBoundaryMin(listOf(700, 600), 550))
    }

    @Test
    fun `boundary at now is already stale - strictly future only`() {
        assertEquals(700, WidgetBoundaryScheduler.nextBoundaryMin(listOf(600, 700), 600))
    }

    @Test
    fun `all boundaries past yields null`() {
        assertNull(WidgetBoundaryScheduler.nextBoundaryMin(listOf(480, 600), 1300))
    }


    private fun course(
        id: Long,
        startNode: Int,
        step: Int,
        start: String,
        end: String
    ) = CourseEntity(
        id = id, groupId = "g$id", tableId = 1L, courseName = "课$id",
        day = 1, startNode = startNode, step = step,
        startWeek = 1, endWeek = 20, color = "blue",
        ownTime = true, isIrregularTime = true, startTime = start, endTime = end
    )

    @Test
    fun `sequential classes yield each row end minute`() {
        val mins = WidgetBoundaryScheduler.rowEndMins(
            listOf(
                course(1, startNode = 1, step = 2, start = "08:00", end = "09:40"),
                course(2, startNode = 3, step = 2, start = "10:00", end = "11:40")
            ),
            null
        )
        assertEquals(listOf(580, 700), mins.sorted())
    }

    @Test
    fun `overlapping classes retain both end boundaries`() {
        val mins = WidgetBoundaryScheduler.rowEndMins(
            listOf(
                course(1, startNode = 1, step = 2, start = "08:00", end = "09:40"),
                course(2, startNode = 2, step = 2, start = "08:45", end = "10:25")
            ),
            null
        )
        assertEquals(listOf(580, 625), mins)
    }

    @Test
    fun `unparseable course excluded from boundaries`() {
        val mins = WidgetBoundaryScheduler.rowEndMins(
            listOf(
                course(1, startNode = 1, step = 1, start = "", end = ""),
                course(2, startNode = 3, step = 1, start = "10:00", end = "10:50")
            ),
            null
        )
        assertEquals(listOf(650), mins)
    }


    private fun source(rel: String): String {
        var dir: File? = File(".").absoluteFile
        while (dir != null) {
            val f = File(dir, rel)
            if (f.isFile) return f.readText()
            dir = dir.parentFile
        }
        error("source not found: $rel")
    }

    @Test
    fun `notifyDataChanged re-arms boundary chain`() {
        val s = source("app/src/main/java/com/imsx3d/classy/widget/WidgetUpdater.kt")
        assertTrue("WidgetUpdater 必须调用 armNext", s.contains("WidgetBoundaryScheduler.armNext"))
    }

    @Test
    fun `boot receiver re-arms unconditionally`() {
        val s = source(
            "app/src/main/java/com/imsx3d/classy/widget/notification/CourseNotificationScheduler.kt"
        )
        val boot = s.substringAfter("class BootReceiver")
        assertTrue("BootReceiver refreshes widgets and re-arms through WidgetUpdater", boot.contains("WidgetUpdater.notifyDataChanged"))
    }

    @Test
    fun `boundary receiver registered in manifest`() {
        val m = source("app/src/main/AndroidManifest.xml")
        assertTrue(m.contains(".widget.WidgetBoundaryReceiver"))
    }
}
