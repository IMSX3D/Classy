package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IrregularScenarioTest {

    private fun rows(json: String) = TimeTableUtils.parseTimeSlotRows(json)
    private val base = TimeTableUtils.DEFAULT_TIME_JSON


    @Test
    fun scenario1_bothIrregularItems_courseAtEdgeNode_usesGlobalTime() {
        val jsonWithEdge = TimeTableUtils.insertEdgeNode(
            base, TimeTableUtils.EdgeClass.Before, "07:30", "08:00"
        )
        assertTrue(rows(jsonWithEdge).any { it.node == 0 })

        val course = CourseEntity(
            groupId = "g", tableId = 1L, courseName = "测试课",
            day = 1, startNode = 0, step = 1,
            startWeek = 1, endWeek = 16,
            color = "",
            ownTime = true, startTime = "10:00", endTime = "11:40"
        )

        val parts = TimeTableUtils.courseTimeParts(
            course.startNode, course.step, jsonWithEdge,
            course.ownTime, course.startTime, course.endTime
        )
        assertNotNull(parts)
        assertEquals("10:00", parts!!.first)
        assertEquals("11:40", parts.second)

        val normalized = course.normalizeNode(jsonWithEdge)
        assertEquals("10:00 应映射到节点 3", 3, normalized.startNode)
        assertEquals("10:00-11:40 跨 2 节", 2, normalized.step)
    }


    @Test
    fun scenario2a_onlyEdgeNode_courseAtEdgeNode_usesGlobalDefault() {
        val jsonWithEdge = TimeTableUtils.insertEdgeNode(
            base, TimeTableUtils.EdgeClass.Before, "07:30", "08:00"
        )
        val course = CourseEntity(
            groupId = "g", tableId = 1L, courseName = "测试课",
            day = 1, startNode = 0, step = 1,
            startWeek = 1, endWeek = 16,
            color = "",
            ownTime = true, startTime = "08:00", endTime = "09:40"
        )
        val parts = TimeTableUtils.courseTimeParts(
            course.startNode, course.step, jsonWithEdge,
            course.ownTime, course.startTime, course.endTime
        )
        assertEquals("08:00", parts!!.first)
        assertEquals("09:40", parts.second)
    }


    @Test
    fun scenario2b_onlyGlobalTime_noEdge_noConflict() {
        val course = CourseEntity(
            groupId = "g", tableId = 1L, courseName = "测试课",
            day = 1, startNode = 1, step = 2,
            startWeek = 1, endWeek = 16,
            color = "",
            ownTime = true, startTime = "10:00", endTime = "11:40"
        )
        val parts = TimeTableUtils.courseTimeParts(
            course.startNode, course.step, base,
            course.ownTime, course.startTime, course.endTime
        )
        assertEquals("10:00", parts!!.first)
        assertEquals("11:40", parts.second)
        assertTrue(TimeTableUtils.edgeNodesOf(base, TimeTableUtils.EdgeClass.Before).isEmpty())
        assertTrue(TimeTableUtils.edgeNodesOf(base, TimeTableUtils.EdgeClass.After).isEmpty())
    }


    @Test
    fun scenario3_normalAndIrregular_coexist_sameTable() {
        val normal = CourseEntity(
            groupId = "g1", tableId = 1L, courseName = "常规课",
            day = 1, startNode = 1, step = 2,
            startWeek = 1, endWeek = 16,
            color = "",
            ownTime = false, startTime = "", endTime = ""
        )
        val irregular = CourseEntity(
            groupId = "g2", tableId = 1L, courseName = "非常规课",
            day = 1, startNode = 1, step = 2,
            startWeek = 1, endWeek = 16,
            color = "",
            ownTime = true, startTime = "10:00", endTime = "11:40"
        )
        assertEquals(normal.tableId, irregular.tableId)

        val details = ConflictDetailReporter.draftConflictDetails(
            listOf(irregular), listOf(normal), arrayOf("一", "二", "三", "四", "五", "六", "日")
        )
        assertEquals(
            "ConflictDetailReporter 必须 normalizeNode 后再比较 (issue#23 Fix 3)",
            0, details.size
        )
    }


    @Test
    fun scenario4_irregularCourse_sameSchemaAsNormal() {
        val normal = CourseEntity(
            groupId = "g", tableId = 1L, courseName = "课",
            day = 1, startNode = 1, step = 2,
            startWeek = 1, endWeek = 16,
            color = "",
            ownTime = false, startTime = "", endTime = ""
        )
        val irregular = CourseEntity(
            groupId = "g", tableId = 1L, courseName = "课",
            day = 1, startNode = 1, step = 2,
            startWeek = 1, endWeek = 16,
            color = "",
            ownTime = true, startTime = "10:00", endTime = "11:40"
        )
        assertEquals(normal.javaClass, irregular.javaClass)
        assertEquals(normal.tableId, irregular.tableId)
        assertFalse(normal.ownTime)
        assertTrue(irregular.ownTime)
    }


    @Test
    fun scenario5_edgeNodeReclaim_worksInIsolation() {
        val jsonWithEdge = TimeTableUtils.insertEdgeNode(
            base, TimeTableUtils.EdgeClass.Before, "07:30", "08:00"
        )
        assertEquals(13, rows(jsonWithEdge).size)

        val reclaimed = TimeTableUtils.removeEdgeNodeIfUnused(jsonWithEdge, 0, emptySet())
        assertEquals("回收后回到 12 节", 12, rows(reclaimed).size)
        assertNull("第 0 节应被移除", rows(reclaimed).firstOrNull { it.node == 0 })

        val kept = TimeTableUtils.removeEdgeNodeIfUnused(jsonWithEdge, 0, setOf(0))
        assertEquals("有引用时不回收", jsonWithEdge, kept)
    }


    @Test
    fun scenario6_nPlusOne_reclaim_worksInIsolation() {
        val jsonWithAfter = TimeTableUtils.insertEdgeNode(
            base, TimeTableUtils.EdgeClass.After, "22:30", "23:15"
        )
        assertEquals(13, rows(jsonWithAfter).size)
        assertNotNull(rows(jsonWithAfter).firstOrNull { it.node == 13 })

        val reclaimed = TimeTableUtils.removeEdgeNodeIfUnused(jsonWithAfter, 13, emptySet())
        assertEquals("回收后回到 12 节", 12, rows(reclaimed).size)
        assertNull("第 13 节应被移除", rows(reclaimed).firstOrNull { it.node == 13 })
    }


    @Test
    fun irregularCourse_normalizeNode_remapsByTime() {
        val course = CourseEntity(
            groupId = "g", tableId = 1L, courseName = "课",
            day = 1, startNode = 0, step = 1,
            startWeek = 1, endWeek = 16,
            color = "",
            ownTime = true, startTime = "10:00", endTime = "11:40"
        )
        val normalized = course.normalizeNode(base)
        assertEquals(3, normalized.startNode)
        assertEquals(2, normalized.step)
    }


    @Test
    fun effective_overrideWins_onEdgeSlot() {
        val jsonWithEdge = TimeTableUtils.insertEdgeNode(
            base, TimeTableUtils.EdgeClass.Before, "07:30", "08:00"
        )
        val r = TimeTableUtils.effectiveCourseTime(
            isIrregularTime = true, startTime = "08:01", endTime = "08:26",
            startNode = 0, step = 1, timeJson = jsonWithEdge
        )
        assertEquals("08:01" to "08:26", r)
    }

    @Test
    fun effective_edgeSlotInheritsSlotDefault() {
        val jsonWithEdge = TimeTableUtils.insertEdgeNode(
            base, TimeTableUtils.EdgeClass.Before, "07:30", "08:00"
        )
        val r = TimeTableUtils.effectiveCourseTime(
            isIrregularTime = false, startTime = "", endTime = "",
            startNode = 0, step = 1, timeJson = jsonWithEdge
        )
        assertEquals("07:30" to "08:00", r)
    }

    @Test
    fun effective_standardNode_usesNodeRange() {
        val r = TimeTableUtils.effectiveCourseTime(
            isIrregularTime = false, startTime = "", endTime = "",
            startNode = 1, step = 2, timeJson = base
        )
        assertEquals("08:00" to "09:40", r)
    }

    @Test
    fun effective_standardNode_withOverride() {
        val r = TimeTableUtils.effectiveCourseTime(
            isIrregularTime = true, startTime = "10:00", endTime = "11:40",
            startNode = 1, step = 2, timeJson = base
        )
        assertEquals("10:00" to "11:40", r)
    }

    @Test
    fun effective_invalidTimes_null() {
        val r = TimeTableUtils.effectiveCourseTime(
            isIrregularTime = true, startTime = "garbage", endTime = "xx",
            startNode = 1, step = 2, timeJson = base
        )
        assertNull(r)
    }

    @Test
    fun effective_unknownNode_null() {
        assertNull(
            TimeTableUtils.effectiveCourseTime(
                isIrregularTime = false, startTime = "", endTime = "",
                startNode = 99, step = 1, timeJson = base
            )
        )
    }


    @Test
    fun conflictReporter_ownTimeDraft_normalizesBeforeOverlapCheck() {
        val existing = CourseEntity(
            groupId = "stored", tableId = 1L, courseName = "数据库课",
            day = 1, startNode = 3, step = 1,
            startWeek = 1, endWeek = 16,
            color = "", ownTime = false, startTime = "", endTime = ""
        )
        val draftByNode = CourseEntity(
            groupId = "draft", tableId = 1L, courseName = "测试课",
            day = 1, startNode = 1, step = 1,
            startWeek = 1, endWeek = 16,
            color = "",
            ownTime = true, startTime = "10:00", endTime = "11:40"
        )
        val normalized = draftByNode.normalizeNode(base)
        assertEquals(3, normalized.startNode)
        assertEquals(2, normalized.step)
        val details = ConflictDetailReporter.draftConflictDetails(
            listOf(draftByNode), listOf(existing),
            arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        )
        assertEquals("应报一条冲突(节点 3-4 与 3 相交)", 1, details.size)
    }

    @Test
    fun conflictReporter_ownTimeDraft_atEdgeNode_notReportedAsNormalOverlap() {
        val jsonWithEdge = TimeTableUtils.insertEdgeNode(
            base, TimeTableUtils.EdgeClass.Before, "07:30", "08:00"
        )
        val existing = CourseEntity(
            groupId = "stored", tableId = 1L, courseName = "早八课",
            day = 1, startNode = 1, step = 1,
            startWeek = 1, endWeek = 16,
            color = "", ownTime = false, startTime = "", endTime = ""
        )
        val draft = CourseEntity(
            groupId = "draft", tableId = 1L, courseName = "更早的课",
            day = 1, startNode = 0, step = 1,
            startWeek = 1, endWeek = 16,
            color = "",
            ownTime = false,
            startTime = "07:30", endTime = "08:00"
        )
        val details = ConflictDetailReporter.draftConflictDetails(
            listOf(draft), listOf(existing), arrayOf("周一")
        )
        assertEquals("第 0 节与第 1 节不相交, 不应报冲突", 0, details.size)
    }


    @Test
    fun fractional_withinOneNode() {
        val (s, e) = TimeTableUtils.timeToFractionalRows("08:01", "08:26", base)!!
        assertEquals(1f / 45f, s, 0.0001f)
        assertEquals(26f / 45f, e, 0.0001f)
    }

    @Test
    fun fractional_acrossNodes_continuous() {
        val (s, e) = TimeTableUtils.timeToFractionalRows("08:20", "10:20", base)!!
        assertEquals(20f / 45f, s, 0.0001f)
        assertEquals(2f + 20f / 45f, e, 0.0001f)
    }

    @Test
    fun fractional_gap_clampsToNextRowTop() {
        val (s, e) = TimeTableUtils.timeToFractionalRows("13:00", "14:20", base)!!
        assertEquals(4f, s, 0.0001f)
        assertEquals(4f + 20f / 45f, e, 0.0001f)
    }

    @Test
    fun fractional_outsideWindow_clampsToGridBounds() {
        val (s, e) = TimeTableUtils.timeToFractionalRows("07:00", "23:30", base)!!
        assertEquals(0f, s, 0.0001f)
        assertEquals(12f, e, 0.0001f)
    }

    @Test
    fun fractional_edgeSlots_countedAsRows() {
        val withEdges = TimeTableUtils.insertEdgeNode(
            TimeTableUtils.insertEdgeNode(
                base, TimeTableUtils.EdgeClass.Before, "07:30", "08:00"
            ), TimeTableUtils.EdgeClass.After, "21:30", "22:15"
        )
        val (s, e) = TimeTableUtils.timeToFractionalRows("07:40", "07:55", withEdges)!!
        assertEquals(10f / 30f, s, 0.0001f)
        assertEquals(25f / 30f, e, 0.0001f)
    }

    @Test
    fun fractional_unparseableOrNull() {
        assertNull(TimeTableUtils.timeToFractionalRows("xx", "08:26", base))
        assertNull(TimeTableUtils.timeToFractionalRows("09:00", "08:00", base))
    }

    @Test
    fun fractional_exactRowBoundaries() {
        val (s, e) = TimeTableUtils.timeToFractionalRows("08:00", "08:45", base)!!
        assertEquals(0f, s, 0.0001f)
        assertEquals(1f, e, 0.0001f)
    }

    @Test
    fun fractional_roundTrip_equalsClockWindowOverlap() {
        val slots = TimeTableUtils.timeSlotsFor(base)
        val cases = listOf(
            "08:01" to "08:26", "08:00" to "08:45", "08:20" to "10:20",
            "13:00" to "14:20", "19:30" to "21:35", "10:00" to "11:40",
            "07:00" to "23:30"
        )
        for ((st, et) in cases) {
            val (s, e) = TimeTableUtils.timeToFractionalRows(st, et, slots)!!
            assertTrue("$st 起点在网格内", s >= 0f)
            assertTrue("$et 终点在网格内", e <= slots.size.toFloat())
            assertTrue("$st-$et 顺序单调", s < e)
            var byRows = 0f
            var i = kotlin.math.floor(s).toInt()
            while (i < e) {
                val lo = maxOf(s, i.toFloat())
                val hi = minOf(e, (i + 1).toFloat())
                byRows += (hi - lo) * rowMinutes(slots[i])
                i++
            }
            val stT = java.time.LocalTime.parse(st)
            val etT = java.time.LocalTime.parse(et)
            var byWindows = 0L
            for (slot in slots) {
                val lo = maxOf(stT, slot.start)
                val hi = minOf(etT, slot.end)
                if (hi > lo) byWindows += java.time.temporal.ChronoUnit.MINUTES.between(lo, hi)
            }
            assertEquals(
                "$st-$et 比例折回分钟应等于时间窗交叠分钟",
                byWindows.toFloat(), byRows, 1.5f
            )
        }
    }

    private fun rowMinutes(slot: com.imsx3d.classy.ui.component.TimeSlot): Float =
        java.time.temporal.ChronoUnit.MINUTES.between(slot.start, slot.end).toFloat()


    @Test
    fun formatContract_edgeNodeRange_firstArgMustBeInt() {
        val fmt = "第 %1\$d 节 %2\$s – %3\$s"
        var threw: Exception? = null
        try {
            String.format(fmt, "第 0 节", "07:30", "08:00")
        } catch (e: Exception) {
            threw = e
        }
        assertTrue(
            "String 塞进 %d 必须抛 IllegalFormatConversionException",
            threw is java.util.IllegalFormatConversionException
        )
        assertEquals("正确形态: 首参 Int", "第 0 节 07:30 – 08:00", String.format(fmt, 0, "07:30", "08:00"))
    }
}
