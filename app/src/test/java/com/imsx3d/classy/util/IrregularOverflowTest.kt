package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IrregularOverflowTest {

    private val base = TimeTableUtils.DEFAULT_TIME_JSON

    private fun morningOverflow(id: Long, day: Int = 1) = CourseEntity(
        id = id, groupId = "g$id", tableId = 1L, courseName = "上午溢出课",
        day = day, startNode = 1, step = 1,
        startWeek = 1, endWeek = 16, color = "",
        ownTime = true, startTime = "10:30", endTime = "12:30"
    )

    private fun afternoon(id: Long, day: Int = 1) = CourseEntity(
        id = id, groupId = "g$id", tableId = 1L, courseName = "下午课",
        day = day, startNode = 5, step = 2,
        startWeek = 1, endWeek = 16, color = "",
        ownTime = true, startTime = "14:00", endTime = "16:00"
    )

    @Test
    fun normalizeNode_gapOverflow_notAbsorbedIntoAfternoon() {
        val normalized = morningOverflow(1).normalizeNode(base)
        assertTrue(
            "反算节点范围不得跨过午间空隙(end 节点必须 <= 4), 实际=${normalized.startNode}..${normalized.startNode + normalized.step - 1}",
            normalized.startNode + normalized.step - 1 <= 4
        )
        assertTrue("step 不得为非正", normalized.step >= 1)
    }

    @Test
    fun normalizeNode_continuousOverlap_unchanged() {
        val c = CourseEntity(
            id = 1, groupId = "g1", tableId = 1L, courseName = "课",
            day = 1, startNode = 1, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "10:00", endTime = "11:40"
        )
        val n = c.normalizeNode(base)
        assertEquals(3, n.startNode)
        assertEquals(2, n.step)
    }

    @Test
    fun endToEnd_userScenario_noFalseConflict() {
        val loaded = listOf(morningOverflow(1), afternoon(2))
            .map { it.normalizeNode(base) }
        val clusters = ConflictLayoutEngine.findClusters(loaded)
        assertTrue(
            "用户场景: 10:30~12:30 与 14:00~16:00 真实时间不重叠, 绝不冲突",
            clusters.isEmpty()
        )
        assertFalse(loaded.isEmpty())
    }


    @Test
    fun placeholder_gapOverflow_synthSlotCreated() {
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(morningOverflow(1)), base)
        val ph = plan.slots.filter { it.isPlaceholder }
        assertEquals("应合成 1 个占位节次", 1, ph.size)
        assertEquals("11:40", ph[0].displayStart)
        assertEquals("12:30", ph[0].displayEnd)
        assertEquals("原 12 节一个不少", 13, plan.slots.size)
        assertEquals("节 4 结束不变", "11:40", plan.slots[3].displayEnd)
        assertEquals("节 5 开始不变(占位行插入后顺移)", "14:00", plan.slots[5].displayStart)
        assertEquals("占位节次排在节 4 之后", 4, plan.slots.indexOf(ph[0]))
    }

    @Test
    fun placeholder_greedy_takesLongestOverflow() {
        val a = CourseEntity(
            id = 1, groupId = "g1", tableId = 1L, courseName = "A",
            day = 1, startNode = 1, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "10:30", endTime = "12:30"
        )
        val b = CourseEntity(
            id = 2, groupId = "g2", tableId = 1L, courseName = "B",
            day = 2, startNode = 1, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "11:00", endTime = "13:30"
        )
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(a, b), base)
        val ph = plan.slots.filter { it.isPlaceholder }
        assertEquals("两门课跨同一空隙 → 只合 1 个占位节次", 1, ph.size)
        assertEquals("11:40", ph[0].displayStart)
        assertEquals("贪心取最长溢出", "13:30", ph[0].displayEnd)
    }

    @Test
    fun placeholder_multipleGaps_separateSlots() {
        val noon = CourseEntity(
            id = 1, groupId = "g1", tableId = 1L, courseName = "午间",
            day = 1, startNode = 1, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "10:30", endTime = "12:30"
        )
        val evening = CourseEntity(
            id = 2, groupId = "g2", tableId = 1L, courseName = "傍晚",
            day = 1, startNode = 1, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "17:00", endTime = "18:30"
        )
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(noon, evening), base)
        val ph = plan.slots.filter { it.isPlaceholder }
        assertEquals("午休 + 傍晚两个空隙各合 1 个占位", 2, ph.size)
        assertTrue(ph.any { it.displayStart == "11:40" && it.displayEnd == "12:30" })
        assertTrue(ph.any { it.displayStart == "17:40" && it.displayEnd == "18:30" })
    }

    @Test
    fun placeholder_noOverflow_zeroPlaceholder_identity() {
        val planRegular = TimeTableUtils.buildRenderSlotPlan(
            listOf(CourseEntity(
                id = 1, groupId = "g1", tableId = 1L, courseName = "常规课",
                day = 1, startNode = 1, step = 2, startWeek = 1, endWeek = 16, color = ""
            )),
            base
        )
        assertEquals(12, planRegular.slots.size)
        assertTrue(planRegular.slots.none { it.isPlaceholder })

        val inNode = CourseEntity(
            id = 9, groupId = "g9", tableId = 1L, courseName = "节内",
            day = 1, startNode = 1, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "08:10", endTime = "08:30"
        )
        val plan2 = TimeTableUtils.buildRenderSlotPlan(listOf(inNode), base)
        assertEquals(12, plan2.slots.size)
        assertTrue(plan2.slots.none { it.isPlaceholder })
    }

    @Test
    fun placeholder_neverTouchesTimeJson() {
        val before = base
        TimeTableUtils.buildRenderSlotPlan(listOf(morningOverflow(1), afternoon(2)), base)
        assertEquals("timeJson 必须原样(渲染期合成物)", before, base)
    }


    @Test
    fun fractional_afterPlanSchedule_realMinuteRatio() {
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(morningOverflow(1)), base)
        val frac = TimeTableUtils.timeToFractionalRows("10:30", "12:30", plan.slots)!!
        assertEquals(2f + 30f / 45f, frac.first, 0.0001f)
        assertEquals(5f, frac.second, 0.0001f)
        assertTrue("绝不越过占位节次进 14:00 行", frac.second <= 5f)
    }


    @Test
    fun clusters_ownTimeRealTimeOverlap_required() {
        val clusters = ConflictLayoutEngine.findClusters(
            listOf(morningOverflow(1), afternoon(2)), timeJson = base
        )
        assertTrue("真实时间不重叠的课绝不成簇", clusters.isEmpty())
    }

    @Test
    fun clusters_trueTimeOverlap_stillClusters() {
        val a = CourseEntity(
            id = 1, groupId = "g1", tableId = 1L, courseName = "A",
            day = 1, startNode = 1, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "10:30", endTime = "12:30"
        )
        val b = CourseEntity(
            id = 2, groupId = "g2", tableId = 1L, courseName = "B",
            day = 1, startNode = 1, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "12:00", endTime = "13:00"
        )
        val clusters = ConflictLayoutEngine.findClusters(listOf(a, b), timeJson = base)
        assertEquals("12:00~13:00 与 10:30~12:30 真实重叠 → 成簇", 1, clusters.size)
        assertEquals(2, clusters[0].courses.size)
    }

    @Test
    fun clusters_ownTimeVsRegular_usesRealNodeTimes() {
        val reg34 = CourseEntity(
            id = 2, groupId = "g2", tableId = 1L, courseName = "常规课",
            day = 1, startNode = 3, step = 2, startWeek = 1, endWeek = 16, color = ""
        )
        val reg56 = CourseEntity(
            id = 2, groupId = "g2", tableId = 1L, courseName = "常规课",
            day = 1, startNode = 5, step = 2, startWeek = 1, endWeek = 16, color = ""
        )
        val clusters1 = ConflictLayoutEngine.findClusters(
            listOf(morningOverflow(1), reg34), timeJson = base
        )
        assertEquals("10:30~12:30 ∩ 10:00~11:40 = 重叠 → 成簇", 1, clusters1.size)
        val clusters2 = ConflictLayoutEngine.findClusters(
            listOf(morningOverflow(1), reg56), timeJson = base
        )
        assertTrue(
            "10:30~12:30 与 14:00~15:40 节点反算假相交, 真实不重叠 → 绝不成簇",
            clusters2.isEmpty()
        )
    }

    @Test
    fun conflictReporter_minuteOverlap_semantics() {
        val dayNames = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        val r1 = ConflictDetailReporter.draftConflictDetails(
            listOf(morningOverflow(100)), listOf(afternoon(1)), dayNames, base
        )
        assertTrue("真实时间不重叠绝不能报冲突", r1.isEmpty())

        val r2 = ConflictDetailReporter.draftConflictDetails(
            listOf(morningOverflow(100)),
            listOf(CourseEntity(
                id = 1, groupId = "g1", tableId = 1L, courseName = "常规课",
                day = 1, startNode = 3, step = 2, startWeek = 1, endWeek = 16, color = ""
            )),
            dayNames, base
        )
        assertEquals("与节 3-4(10:00~11:40)真实交叠 → 报", 1, r2.size)
    }


    @Test
    fun clusterCard_ownTime_fractionalPlacement() {
        val a = CourseEntity(
            id = 1, groupId = "g1", tableId = 1L, courseName = "A",
            day = 1, startNode = 1, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "10:30", endTime = "12:30"
        )
        val b = CourseEntity(
            id = 2, groupId = "g2", tableId = 1L, courseName = "B",
            day = 1, startNode = 1, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "12:00", endTime = "13:00"
        )
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(a, b), base)
        val fracA = TimeTableUtils.timeToFractionalRows("10:30", "12:30", plan.slots)!!
        val fracB = TimeTableUtils.timeToFractionalRows("12:00", "13:00", plan.slots)!!
        assertTrue(
            "真实重叠在比例坐标上必须体现: B 起(${fracB.first}) < A 止(${fracA.second})",
            fracB.first < fracA.second
        )
        assertTrue("12:00 必须落在 11:40 之后的占位行, 行坐标应 > 3", fracB.first > 3f)
    }
}
