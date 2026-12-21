package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TodayOverflowGeometryTest {

    private fun widgetSource(name: String): File {
        var dir: File? = File(".").absoluteFile
        while (dir != null) {
            val f = File(dir, "app/src/main/java/com/imsx3d/classy/widget/$name")
            if (f.exists()) return f
            dir = dir.parentFile
        }
        error("$name not found")
    }

    @Test
    fun `row span geometry drops no course rows`() {
        val courses = (1..8).map { i ->
            com.imsx3d.classy.data.entity.CourseEntity(
                id = i.toLong(), groupId = "g$i", tableId = 1L,
                courseName = "课$i", day = i % 7 + 1, startNode = i * 2, step = 1,
                startWeek = 1, endWeek = 20, color = "blue"
            )
        }
        val geo = TodayRowGeometry.rowSpans(courses, headerSpace = true)
        val contentH = TodayRowGeometry.contentHeightDp(courses, headerSpace = true)
        assertEquals("8 门课 = 8 行 (无冲突不并栏)", 8, geo.size)
        for (span in geo) {
            assertTrue("行 ${span.rowIndex} 顶不得为负", span.topDp >= 0f)
            assertTrue(
                "行 ${span.rowIndex} 底 ${span.bottomDp} 超出内容高 $contentH (会被可见过滤丢弃)",
                span.bottomDp <= contentH + 0.01f
            )
        }
        assertEquals("内容高 = 末行底 + 底 pad", geo.last().bottomDp + 14f, contentH, 0.01f)
    }

    @Test
    fun `conflict lane row spans taller than single row`() {
        val courses = listOf(
            com.imsx3d.classy.data.entity.CourseEntity(
                id = 1L, groupId = "a", tableId = 1L, courseName = "甲",
                day = 1, startNode = 1, step = 2, startWeek = 1, endWeek = 20, color = "blue"
            ),
            com.imsx3d.classy.data.entity.CourseEntity(
                id = 2L, groupId = "b", tableId = 1L, courseName = "乙",
                day = 1, startNode = 2, step = 3, startWeek = 1, endWeek = 20, color = "green"
            ),
            com.imsx3d.classy.data.entity.CourseEntity(
                id = 3L, groupId = "c", tableId = 1L, courseName = "丙",
                day = 1, startNode = 4, step = 2, startWeek = 1, endWeek = 20, color = "red"
            )
        )
        val geo = TodayRowGeometry.rowSpans(courses, headerSpace = false)
        assertEquals("链式区域并一渲染行", 1, geo.size)
        assertEquals("冲突行高 = 2*30+3 (maxStack 镜像语义)", 63f, geo[0].bottomDp - geo[0].topDp, 0.01f)
        val noHeaderH = TodayRowGeometry.contentHeightDp(courses, headerSpace = false)
        assertEquals("带头内容高 = 30 起点 + 行 63 + 底 pad 14 (末行后无 gap)", 30f + 63f + 14f, noHeaderH, 0.01f)
        val headerH = TodayRowGeometry.contentHeightDp(courses, headerSpace = true)
        assertEquals("去头内容高 = 10 起点 + 行 63 + 底 pad 14 (末行后无 gap)", 10f + 63f + 14f, headerH, 0.01f)
    }


    @Test
    fun `getViewAt and getCount snapshot strips and never throw on binder thread`() {
        val svc = widgetSource("ScrollStripService.kt").readText()
        val viewAt = svc.substringAfter("override fun getViewAt").substringBefore("override fun getLoadingView")
        assertTrue(
            "getViewAt 必须先取局部 snapshot (禁裸读可变 var strips)",
            viewAt.contains("val snapshot = strips") || viewAt.contains("val snapshot = this.strips")
        )
        assertTrue(
            "getViewAt 必须越界判空回退 (binder 线程禁 throw)",
            Regex("position >= snapshot\\.size").containsMatchIn(viewAt)
        )
        val count = svc.substringAfter("override fun getCount").substringBefore("override fun getViewAt")
        assertTrue(
            "getCount 必须同 pattern snapshot (与 getViewAt 同源, 禁裸 strips.size)",
            count.contains("val snapshot = strips") || count.contains("val snapshot = this.strips")
        )
    }

    @Test
    fun `onDataSetChanged wraps binder entry in try catch with safe fallback`() {
        val svc = widgetSource("ScrollStripService.kt").readText()
        val body = svc.substringAfter("override fun onDataSetChanged")
        assertTrue("onDataSetChanged 必须 try/catch 包体 (binder 线程防御边界)", body.contains("try"))
        assertTrue(
            "失败路径必须有安全回退页 (strips = emptyList) 而非留旧值裸奔",
            Regex("catch \\([^)]*Throwable").containsMatchIn(body)
        )
    }

    @Test
    fun `generation gate is two-stage around single full-content render`() {
        val svc = widgetSource("ScrollStripService.kt").readText()
        val body = svc.substringAfter("fun onDataSetChangedInner")
            .substringBefore("override fun getCount")
        assertFalse(
            "v11 不再有 for span in spans 逐行子项渲染 (回归整图单 child)",
            body.contains("for (span in spans)")
        )
        assertTrue(
            "v11 整图渲染保留两道 isStale 闸 (读尺寸前 + commit 前)",
            Regex("WidgetResizeCore\\.isStale[^)]*\\)").findAll(body).count() >= 2
        )
    }

    private val tj37 = """[{"node":1,"start":"08:00","end":"08:45"},{"node":2,"start":"08:55","end":"09:40"},{"node":3,"start":"09:50","end":"10:35"}]"""

    private fun ownCourse(id: Long, st: String, en: String) =
        com.imsx3d.classy.data.entity.CourseEntity(
            id = id, groupId = "g", tableId = 1L, courseName = "课$id", day = 1,
            startNode = 1, step = 2, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = st, endTime = en, isIrregularTime = true
        )

    @Test
    fun `row spans cluster in time domain when timeJson present`() {
        val a = ownCourse(1L, "08:20", "09:45")
        val b = ownCourse(2L, "16:40", "16:50")
        val withTime = TodayRowGeometry.rowSpans(listOf(a, b), headerSpace = false, timeJson = tj37)
        assertEquals("时间域: 零交集 → 两行独立", 2, withTime.size)
        assertTrue("时间域: 不得出现分栏", withTime.all { it.row.laneCount == 1 })
        val byNode = TodayRowGeometry.rowSpans(listOf(a, b), headerSpace = false)
        assertEquals("节点域对照: 同占位节点 → 假冲突 1 行", 1, byNode.size)
        assertEquals(2, byNode.single().row.laneCount)
    }
}
