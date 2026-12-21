package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IrregularPrecisionTest {

    private companion object {
        const val PLACEHOLDER_MIN_WEIGHT = 0.36f
    }

    private val tj = """[{"node":1,"start":"08:00","end":"08:45"},
        {"node":2,"start":"08:55","end":"09:40"},{"node":3,"start":"09:50","end":"10:35"},
        {"node":4,"start":"10:45","end":"11:30"},{"node":5,"start":"11:40","end":"12:25"},
        {"node":6,"start":"14:00","end":"14:45"},{"node":7,"start":"14:55","end":"15:40"},
        {"node":8,"start":"16:00","end":"16:45"},{"node":9,"start":"17:05","end":"17:50"},
        {"node":10,"start":"18:00","end":"18:45"},{"node":11,"start":"18:55","end":"19:40"},
        {"node":12,"start":"19:50","end":"20:35"}]"""

    private fun c(day: Int, sn: Int, step: Int, own: Boolean, st: String, en: String) = CourseEntity(
        groupId = "g", tableId = 1L, courseName = "x", day = day, startNode = sn, step = step,
        startWeek = 1, endWeek = 16, color = "", ownTime = own, startTime = st, endTime = en,
        isIrregularTime = own
    )

    @Test
    fun realOverlap_1640to1650_vs_1600to1645_clusters() {
        val irr = c(1, 8, 1, true, "16:40", "16:50")
        val reg = c(1, 8, 1, false, "", "")
        val clusters = ConflictLayoutEngine.findClusters(listOf(reg, irr).map { it.normalizeNode(tj) }, tj)
        assertEquals("16:40-16:50 与 16:00-16:45 重叠 5 分钟, 应成簇 (真实冲突)", 1, clusters.size)
        assertEquals(2, clusters[0].courses.size)
    }

    @Test
    fun placeholderRowHeight_weightedByMinutes_notFullRow() {
        val irr = c(1, 8, 1, true, "16:40", "16:50")
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(irr), tj)
        val ph = plan.slots.filter { it.isPlaceholder }
        assertEquals(1, ph.size)
        val idx = plan.slots.indexOf(ph[0])
        val weight: Float? = plan.let { p -> p.slotWeights?.getOrNull(idx) }
        assertEquals(
            "占位行权重 = max(5/45, 0.36) = 0.36 — 可见下限, 且 < 1 不整行",
            maxOf(5f / 45f, TimeTableUtils.PLACEHOLDER_MIN_WEIGHT), weight!!, 0.001f
        )
    }

    @Test
    fun placeholderRowWeight_hasMinVisibleFloor_notInvisible() {
        val irr = c(1, 8, 1, true, "16:40", "16:50")
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(irr), tj)
        val ph = plan.slots.filter { it.isPlaceholder }
        assertEquals(1, ph.size)
        val idx = plan.slots.indexOf(ph[0])
        val weight: Float? = plan.let { p -> p.slotWeights?.getOrNull(idx) }
        assertEquals(PLACEHOLDER_MIN_WEIGHT, weight!!, 0.001f)
    }

    @Test
    fun placeholderFloor_keepsAxisConsistent_sumMatches() {
        val irr = c(1, 8, 1, true, "16:40", "16:50")
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(irr), tj)
        val ws = plan.slotWeights!!
        assertEquals(12f + TimeTableUtils.PLACEHOLDER_MIN_WEIGHT, ws.sum(), 0.001f)
        plan.slots.forEachIndexed { i, s ->
            if (s.isPlaceholder) {
                assert(ws[i] >= PLACEHOLDER_MIN_WEIGHT)
                assert(ws[i] < 1f)
            }
        }
    }

    @Test
    fun fracPosition_1640_mapsTo_40of45_insideNode8() {
        val irr = c(1, 8, 1, true, "16:40", "16:50")
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(irr), tj)
        val frac = TimeTableUtils.timeToFractionalRows("16:40", "16:50", plan.slots)
        assertNotNull(frac)
        assertEquals(7f + 40f / 45f, frac!!.first, 0.01f)
    }

    @Test
    fun dirtyOwnTimeCourse_doesNotMergeIntoPreviousTimeDomainCluster() {
        val morning = c(1, 1, 1, true, "08:20", "09:10")
        val blank = CourseEntity(
            groupId = "g2", tableId = 1L, courseName = "脏数据", day = 1,
            startNode = 3, step = 1, startWeek = 1, endWeek = 16, color = "",
            ownTime = true, startTime = "", endTime = "", isIrregularTime = true
        )
        val afternoon = c(1, 8, 1, true, "16:40", "16:50")
        val clusters = ConflictLayoutEngine.findClusters(
            listOf(morning, blank, afternoon).map { it.normalizeNode(tj) }, tj
        )
        clusters.forEach { cl ->
            val names = cl.courses.map { it.courseName }
            val bad = names.contains("x") && names.contains("脏数据") &&
                cl.courses.none { it.startTime == "16:40" }
            assertEquals("时间域课与脏 ownTime 课不得因混合域错位比较成簇: $names", false, bad)
        }
    }


    @Test
    fun placeholderTextFits_5minRow_belowThreshold_needsExpansion() {
        val fits = TimeTableUtils.placeholderTextFits(
            rowWeight = 0.36f, rowHeightDp = 52f, gapDp = 4f, requiredTextHeightDp = 19f
        )
        assertEquals("0.36 权重行放不下 19dp 文字 → 需灰置+可展开", false, fits)
    }

    @Test
    fun placeholderTextFits_longGapRow_aboveThreshold_showsText() {
        val fits = TimeTableUtils.placeholderTextFits(
            rowWeight = 0.8f, rowHeightDp = 52f, gapDp = 4f, requiredTextHeightDp = 19f
        )
        assertEquals("0.8 权重行放得下时间文字 → 正常显示不灰置", true, fits)
    }

    @Test
    fun placeholderTextFits_scalesWithRowHeight() {
        val small = TimeTableUtils.placeholderTextFits(
            rowWeight = 0.36f, rowHeightDp = 36f, gapDp = 4f, requiredTextHeightDp = 19f
        )
        val large = TimeTableUtils.placeholderTextFits(
            rowWeight = 0.36f, rowHeightDp = 96f, gapDp = 4f, requiredTextHeightDp = 19f
        )
        assertEquals("小行高放不下", false, small)
        assertEquals("大行高放得下", true, large)
    }

    @Test
    fun placeholderExpandedWeight_exactTextHeight_neverFullRow() {
        val w = TimeTableUtils.placeholderExpandedWeight(
            rowHeightDp = 52f, gapDp = 4f, requiredTextHeightDp = 19f
        )
        assertEquals((19f + 4f) / 52f, w, 0.001f)
        assertTrue("展开权重必须 < 1 不占满整行", w < 1f)
    }
}
