package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClusterOwnTimeGeometryTest {

    private val tj = """[{"node":1,"start":"08:00","end":"08:45"},
        {"node":2,"start":"08:55","end":"09:40"},{"node":3,"start":"09:50","end":"10:35"},
        {"node":4,"start":"10:45","end":"11:30"},{"node":5,"start":"11:40","end":"12:25"},
        {"node":6,"start":"14:00","end":"14:45"},{"node":7,"start":"14:55","end":"15:40"},
        {"node":8,"start":"16:00","end":"16:45"},{"node":9,"start":"17:05","end":"17:50"},
        {"node":10,"start":"18:00","end":"18:45"},{"node":11,"start":"18:55","end":"19:40"},
        {"node":12,"start":"19:50","end":"20:35"}]"""

    private fun c(
        id: Long, day: Int, sn: Int, step: Int, own: Boolean, st: String, en: String
    ) = CourseEntity(
        id = id, groupId = "g", tableId = 1L, courseName = if (own) "B" else "REG",
        day = day, startNode = sn, step = step, startWeek = 1, endWeek = 16, color = "",
        ownTime = own, startTime = st, endTime = en, isIrregularTime = own
    )


    @Test
    fun detailSheet_path_rawRows_noFalseCluster_forDisjointTimes() {
        val morning = c(1L, 1, 1, 2, true, "08:20", "09:05")
        val b = c(2L, 1, 1, 2, true, "16:40", "16:50")
        val byTime = ConflictLayoutEngine.findClusters(listOf(morning, b), tj)
        assertTrue(
            "时间零交集的 ownTime 课对不得成簇 (详情页/今日页路径)",
            byTime.isEmpty()
        )
        val byNode = ConflictLayoutEngine.findClusters(listOf(morning, b))
        assertEquals("节点域对照: 同节点区间会成簇(旧路径误报本体)", 1, byNode.size)
    }

    @Test
    fun detailSheet_path_realOverlap_stillClusters() {
        val reg = c(1L, 1, 8, 1, false, "", "")
        val b = c(2L, 1, 8, 1, true, "16:40", "16:50")
        val clusters = ConflictLayoutEngine.findClusters(listOf(reg, b), tj)
        assertEquals("16:40-16:50 与 16:00-16:45 重叠 5 分钟 → 成簇", 1, clusters.size)
    }

    @Test
    fun clusterKey_timeDomain_matchesGridDomain_forOwnTimePair() {
        val reg = c(1L, 1, 8, 1, false, "", "")
        val b = c(2L, 1, 8, 1, true, "16:40", "16:50")
        val clusterTime = ConflictLayoutEngine.findClusters(listOf(reg, b), tj).single()
        val pruned = ConflictLayoutEngine.pruneConflictDefaultTop(
            mapOf(ConflictLayoutEngine.conflictClusterKey(clusterTime) to 2L),
            listOf(reg, b)
        )
        assertEquals("网格簇键必须被 prune 判活 (键域一致)", 1, pruned.size)
    }


    @Test
    fun ownTime_cluster_span_is_endMinusStart_notEnd() {
        val reg = c(1L, 1, 8, 1, false, "", "")
        val b = c(2L, 1, 8, 1, true, "16:40", "16:50")
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(reg, b), tj)
        val frac = TimeTableUtils.timeToFractionalRows("16:40", "16:50", plan.slots)
        assertNotNull(frac)
        val span = frac!!.second - frac.first
        assertEquals("B 的真实时长 ≈ 1.111 标准行 (45 分钟行内 40 分 + 占位 5 分钟)",
            1.111f, span, 0.01f)
        assertTrue("span 严禁等于 endFrac (旧 bug 本体)", span < 2f)
    }

    @Test
    fun weighted_axis_B_top_above_1645_line() {
        val reg = c(1L, 1, 8, 1, false, "", "")
        val b = c(2L, 1, 8, 1, true, "16:40", "16:50")
        val plan = TimeTableUtils.buildRenderSlotPlan(listOf(reg, b), tj)
        val ws = plan.slotWeights!!
        fun yOfRows(r: Float): Float {
            var acc = 0f
            val full = r.toInt().coerceAtMost(ws.size)
            for (i in 0 until full) acc += ws[i]
            if (full < ws.size && r > full) acc += ws[full] * (r - full)
            return acc
        }
        val frac = TimeTableUtils.timeToFractionalRows("16:40", "16:50", plan.slots)!!
        val idx8 = plan.slots.indexOfFirst { it.nodeStart == 8 && !it.isPlaceholder }
        val bTop = yOfRows(frac.first)
        val line1645 = yOfRows((idx8 + 1).toFloat())
        assertTrue(
            "B 顶端 ($bTop) 必须在 16:45 线 ($line1645) 之上",
            bTop < line1645
        )
        assertEquals("顶端 = 节8 行顶 + 40/45 行", 7f + 40f / 45f, frac.first, 0.001f)
    }

    @Test
    fun frac_rect_stack_bottom_card_bounded_to_weighted_own_interval() {
        val rowH = 58f
        val gapH = 4f
        val inset = 7f
        val minStartRow = 7f
        val startFrac = 7f + 40f / 45f
        val span = 9f - startFrac
        val r = com.imsx3d.classy.ui.component.conflictCardRectFrac(
            startRowFrac = startFrac,
            ownRowsFrac = span,
            isTop = false,
            form = ConflictVariant.STACK,
            colW = androidx.compose.ui.unit.Dp(100f),
            rowH = androidx.compose.ui.unit.Dp(rowH),
            gapH = androidx.compose.ui.unit.Dp(gapH),
            minStartRow = minStartRow,
            topInset = androidx.compose.ui.unit.Dp(inset)
        )
        val ownH = rowH * span - gapH
        val h = ownH - inset
        assertEquals("底卡高度 = 加权自身时长 - inset", androidx.compose.ui.unit.Dp(h), r.height)
        assertEquals(
            "底卡下缘贴自身加权区间底 (节9 行底 = 加权 2.0 行处)",
            androidx.compose.ui.unit.Dp(rowH * (9f - minStartRow) - gapH),
            r.y + r.height
        )
        assertTrue(
            "底卡下缘必须等于自身区间底 (锚定基准)",
            (r.y + r.height).value.toDouble()
                .isEqualTo(androidx.compose.ui.unit.Dp(rowH * (9f - minStartRow) - gapH).value.toDouble())
        )
    }

    private fun Double.isEqualTo(o: Double): Boolean = kotlin.math.abs(this - o) < 1e-6
}
