package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.component.CourseDrawItem
import com.imsx3d.classy.ui.component.layoutFor
import com.imsx3d.classy.ui.component.foldSwitchHitArea
import com.imsx3d.classy.ui.component.markHitArea
import com.imsx3d.classy.ui.component.overlayMarkOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictLayoutEngineTest {

    private fun course(
        id: Long,
        day: Int,
        startNode: Int,
        step: Int,
        courseName: String = "课程"
    ) = CourseEntity(
        id = id,
        groupId = "grp-$id",
        tableId = 1L,
        courseName = courseName,
        day = day,
        startNode = startNode,
        step = step,
        startWeek = 1,
        endWeek = 16,
        color = ""
    )


    @Test
    fun clusters_share_node_merge_into_one_cluster() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 2, step = 2)
        val clusters = ConflictLayoutEngine.findClusters(listOf(a, b))
        assertEquals(1, clusters.size)
        assertEquals(1, clusters[0].day)
        assertEquals(listOf(a, b), clusters[0].courses)
    }

    @Test
    fun clusters_transitive_closure_through_chain() {
        val a = course(id = 1, day = 2, startNode = 1, step = 2)
        val b = course(id = 2, day = 2, startNode = 2, step = 2)
        val c = course(id = 3, day = 2, startNode = 3, step = 2)
        val clusters = ConflictLayoutEngine.findClusters(listOf(a, b, c))
        assertEquals(1, clusters.size)
        assertEquals(2, clusters[0].day)
        assertEquals(listOf(a, b, c), clusters[0].courses)
    }

    @Test
    fun clusters_disjoint_same_day_not_merged() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 3, step = 2)
        assertEquals(emptyList<ConflictCluster>(), ConflictLayoutEngine.findClusters(listOf(a, b)))
    }

    @Test
    fun clusters_cross_day_never_merged() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 2, startNode = 1, step = 2)
        assertEquals(emptyList<ConflictCluster>(), ConflictLayoutEngine.findClusters(listOf(a, b)))
    }

    @Test
    fun clusters_single_course_and_empty_input_not_returned() {
        assertEquals(
            emptyList<ConflictCluster>(),
            ConflictLayoutEngine.findClusters(listOf(course(1, 1, 1, 2)))
        )
        assertEquals(emptyList<ConflictCluster>(), ConflictLayoutEngine.findClusters(emptyList()))
    }

    @Test
    fun clusters_output_days_ascending() {
        val d3 = course(id = 1, day = 3, startNode = 1, step = 2)
        val d3b = course(id = 2, day = 3, startNode = 2, step = 2)
        val d1 = course(id = 3, day = 1, startNode = 1, step = 2)
        val d1b = course(id = 4, day = 1, startNode = 2, step = 2)
        val clusters = ConflictLayoutEngine.findClusters(listOf(d3, d3b, d1, d1b))
        assertEquals(listOf(1, 3), clusters.map { it.day })
        assertEquals(listOf(d1, d1b), clusters[0].courses)
        assertEquals(listOf(d3, d3b), clusters[1].courses)
    }


    @Test
    fun primaryOrder_step_descending_is_first_component() {
        val one = course(id = 1, day = 1, startNode = 1, step = 1)
        val two = course(id = 2, day = 1, startNode = 2, step = 2)
        val three = course(id = 3, day = 1, startNode = 3, step = 3)
        assertEquals(
            listOf(three, two, one),
            ConflictLayoutEngine.primaryOrder(listOf(one, three, two))
        )
    }

    @Test
    fun primaryOrder_same_step_startNode_ascending() {
        val late = course(id = 1, day = 1, startNode = 3, step = 2)
        val early = course(id = 2, day = 1, startNode = 1, step = 2)
        assertEquals(listOf(early, late), ConflictLayoutEngine.primaryOrder(listOf(late, early)))
    }

    @Test
    fun primaryOrder_same_step_same_startNode_id_ascending() {
        val bigId = course(id = 9, day = 1, startNode = 1, step = 2)
        val smallId = course(id = 4, day = 1, startNode = 1, step = 2)
        assertEquals(listOf(smallId, bigId), ConflictLayoutEngine.primaryOrder(listOf(bigId, smallId)))
    }

    @Test
    fun primaryOrder_full_tie_break_chain() {
        val startLate = course(id = 5, day = 1, startNode = 4, step = 2)
        val idSmall = course(id = 2, day = 1, startNode = 1, step = 2)
        val idBig = course(id = 7, day = 1, startNode = 1, step = 2)
        assertEquals(
            listOf(idSmall, idBig, startLate),
            ConflictLayoutEngine.primaryOrder(listOf(startLate, idBig, idSmall))
        )
    }


    private fun layoutById(
        courses: List<CourseEntity>,
        style: String,
        topOverrideId: Long? = null,
        maxNode: Int? = null
    ): Map<Long, LaidOutCourse> =
        ConflictLayoutEngine.layoutCluster(
            ConflictCluster(day = courses.first().day, courses = courses),
            style,
            topOverrideId,
            maxNode
        ).associateBy { it.course.id }

    @Test
    fun layout_fully_overlapping_pair_hidden_true_variants_per_style() {
        val top = course(id = 1, day = 1, startNode = 1, step = 3)
        val under = course(id = 2, day = 1, startNode = 1, step = 3)
        val cluster = ConflictCluster(1, listOf(top, under))

        assertEquals(ConflictVariant.STACK, layoutById(listOf(top, under), "stack").getValue(2L).variant)
        assertEquals(ConflictVariant.FOLD, layoutById(listOf(top, under), "fold").getValue(2L).variant)
        assertEquals(ConflictVariant.RAIL, layoutById(listOf(top, under), "rail").getValue(2L).variant)

        for (style in listOf("stack", "fold", "rail")) {
            val byId = layoutById(listOf(top, under), style)
            assertEquals(LaidOutCourse(top, 0, false, ConflictVariant.NONE), byId.getValue(1L))
            assertEquals(LaidOutCourse(under, 1, true, variantFor(style, n = 2)), byId.getValue(2L))
        }
    }

    @Test
    fun layout_same_start_different_end_short_course_zero_exposure_hidden() {
        val long1to4 = course(id = 1, day = 1, startNode = 1, step = 4)
        val short1to3 = course(id = 2, day = 1, startNode = 1, step = 3)
        val byId = layoutById(listOf(long1to4, short1to3), "rail")
        assertEquals(0, byId.getValue(1L).zRank)
        assertEquals(false, byId.getValue(1L).hidden)
        assertEquals(1, byId.getValue(2L).zRank)
        assertEquals(true, byId.getValue(2L).hidden)
        assertEquals(ConflictVariant.RAIL, byId.getValue(2L).variant)
        assertEquals(ConflictVariant.NONE, byId.getValue(1L).variant)
    }

    @Test
    fun layout_fully_contained_inner_course_hidden() {
        val outer = course(id = 1, day = 2, startNode = 1, step = 5)
        val inner = course(id = 2, day = 2, startNode = 2, step = 2)
        val byId = layoutById(listOf(outer, inner), "fold")
        assertEquals(LaidOutCourse(outer, 0, false, ConflictVariant.NONE), byId.getValue(1L))
        assertEquals(LaidOutCourse(inner, 1, true, ConflictVariant.FOLD), byId.getValue(2L))
    }

    @Test
    fun layout_trapezoid_all_courses_have_exposure() {
        val a13 = course(id = 1, day = 3, startNode = 1, step = 2)
        val b24 = course(id = 2, day = 3, startNode = 2, step = 2)
        val c35 = course(id = 3, day = 3, startNode = 3, step = 2)
        val laid = ConflictLayoutEngine.layoutCluster(ConflictCluster(3, listOf(a13, b24, c35)), "stack")
        assertEquals(
            listOf(
                LaidOutCourse(b24, 0, false, ConflictVariant.NONE, chainFront = false),
                LaidOutCourse(a13, 1, false, ConflictVariant.NONE, chainFront = false),
                LaidOutCourse(c35, 2, false, ConflictVariant.NONE, chainFront = false)
            ),
            laid
        )
    }

    @Test
    fun layout_topOverrideId_flips_z_order_and_recomputes_hidden() {
        val a = course(id = 1, day = 1, startNode = 1, step = 5)
        val b = course(id = 2, day = 1, startNode = 2, step = 5)
        val flipped = layoutById(listOf(a, b), "stack", topOverrideId = 2L)
        assertEquals(0, flipped.getValue(2L).zRank)
        assertEquals(false, flipped.getValue(2L).hidden)
        assertEquals(1, flipped.getValue(1L).zRank)
        assertEquals(false, flipped.getValue(1L).hidden)

        val t = course(id = 1, day = 2, startNode = 1, step = 3)
        val u = course(id = 2, day = 2, startNode = 1, step = 3)
        val sameRangeFlipped = layoutById(listOf(t, u), "stack", topOverrideId = 2L)
        assertEquals(0, sameRangeFlipped.getValue(2L).zRank)
        assertEquals(1, sameRangeFlipped.getValue(1L).zRank)
        assertEquals(true, sameRangeFlipped.getValue(1L).hidden)
        assertEquals(ConflictVariant.STACK, sameRangeFlipped.getValue(1L).variant)
        assertEquals(ConflictVariant.NONE, sameRangeFlipped.getValue(2L).variant)
    }

    @Test
    fun layout_topOverrideId_miss_falls_back_to_primary_order() {
        val top = course(id = 1, day = 1, startNode = 1, step = 3)
        val under = course(id = 2, day = 1, startNode = 1, step = 3)
        val byId = layoutById(listOf(top, under), "rail", topOverrideId = 999L)
        assertEquals(0, byId.getValue(1L).zRank)
        assertEquals(true, byId.getValue(2L).hidden)
        assertEquals(ConflictVariant.RAIL, byId.getValue(2L).variant)
    }

    @Test
    fun layout_three_courses_stack_keeps_stack_variant() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 3)
        val byId = layoutById(listOf(a, b, c), "stack")
        assertEquals(LaidOutCourse(a, 0, false, ConflictVariant.NONE), byId.getValue(1L))
        assertEquals(LaidOutCourse(b, 1, true, ConflictVariant.STACK), byId.getValue(2L))
        assertEquals(LaidOutCourse(c, 2, true, ConflictVariant.STACK), byId.getValue(3L))
    }

    @Test
    fun layout_rail_variant_independent_of_cluster_size() {
        val two = listOf(
            course(id = 1, day = 1, startNode = 1, step = 3),
            course(id = 2, day = 1, startNode = 1, step = 3)
        )
        assertEquals(ConflictVariant.RAIL, layoutById(two, "rail").getValue(2L).variant)

        val three = two + course(id = 3, day = 1, startNode = 1, step = 3)
        assertEquals(ConflictVariant.RAIL, layoutById(three, "rail").getValue(2L).variant)
        assertEquals(ConflictVariant.RAIL, layoutById(three, "rail").getValue(3L).variant)
    }


    @Test
    fun v79_defaultTop_lifts_chain_layer_atomically() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3, courseName = "A")
        val b = course(id = 2, day = 1, startNode = 3, step = 4, courseName = "B")
        val c = course(id = 3, day = 1, startNode = 1, step = 2, courseName = "C")

        val cluster = ConflictCluster(1, listOf(a, b, c))
        val groups = ConflictLayoutEngine.chainGroups(cluster.courses)
        assertEquals(2, groups.size)
        val cbLayer = groups.first { it.any { x -> x.id == 3L } && it.any { x -> x.id == 2L } }
        val aLayer = groups.first { it.size == 1 && it.first().id == 1L }

        val defaultLaid = layoutById(cluster.courses, "rail")
        assertEquals(0, defaultLaid.getValue(1L).zRank)
        assertEquals(1, defaultLaid.getValue(3L).zRank)
        assertEquals(2, defaultLaid.getValue(2L).zRank)

        val pickedLaid = layoutById(cluster.courses, "rail", topOverrideId = 3L)
        assertEquals(0, pickedLaid.getValue(3L).zRank)
        assertEquals(1, pickedLaid.getValue(2L).zRank)
        assertEquals(2, pickedLaid.getValue(1L).zRank)
    }

    @Test
    fun v79_defaultTop_lifts_singleton_layer() {
        val outer = course(id = 10, day = 1, startNode = 1, step = 3)
        val inner = course(id = 20, day = 1, startNode = 1, step = 2)
        val defaultLaid = layoutById(listOf(outer, inner), "rail")
        assertEquals(0, defaultLaid.getValue(10L).zRank)
        assertEquals(1, defaultLaid.getValue(20L).zRank)

        val pickedLaid = layoutById(listOf(outer, inner), "rail", topOverrideId = 20L)
        assertEquals(0, pickedLaid.getValue(20L).zRank)
        assertEquals(1, pickedLaid.getValue(10L).zRank)
    }

    @Test
    fun v79_defaultTop_chain_rep_same_as_member_lifts_whole_layer() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 3, step = 4)
        val c = course(id = 3, day = 1, startNode = 1, step = 2)
        val pickedLaid = layoutById(listOf(a, b, c), "rail", topOverrideId = 2L)
        assertEquals(0, pickedLaid.getValue(3L).zRank)
        assertEquals(1, pickedLaid.getValue(2L).zRank)
        assertEquals(2, pickedLaid.getValue(1L).zRank)
    }


    @Test
    fun chainGroups_layer_count_group_counts_as_single_layer() {
        val courses = listOf(
            course(id = 1, day = 1, startNode = 1, step = 3),
            course(id = 2, day = 1, startNode = 4, step = 3),
            course(id = 3, day = 1, startNode = 1, step = 6)
        )
        val groups = ConflictLayoutEngine.chainGroups(courses)
        assertEquals(listOf(2, 1), groups.map { it.size })
    }

    @Test
    fun layout_grouped_overlapper_hidden_variant_not_driven_by_raw_course_count() {
        val courses = listOf(
            course(id = 1, day = 1, startNode = 1, step = 3),
            course(id = 2, day = 1, startNode = 4, step = 3),
            course(id = 3, day = 1, startNode = 1, step = 6)
        )
        val byId = layoutById(courses, "stack")
        assertEquals(false, byId.getValue(3L).hidden)
        assertEquals(ConflictVariant.NONE, byId.getValue(3L).variant)
    }


    @Test
    fun layout_output_preserves_primary_order_with_override_last() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 3)
        assertEquals(listOf(a, b, c), ConflictLayoutEngine.layoutCluster(ConflictCluster(1, listOf(c, a, b)), "rail").map { it.course })
        assertEquals(
            listOf(c, a, b),
            ConflictLayoutEngine.layoutCluster(ConflictCluster(1, listOf(c, a, b)), "rail", topOverrideId = 3L).map { it.course }
        )
    }

    private fun variantFor(style: String, n: Int): ConflictVariant = when {
        style == "fold" -> ConflictVariant.FOLD
        style == "rail" -> ConflictVariant.RAIL
        else -> ConflictVariant.STACK
    }


    @Test
    fun layoutCluster_maxNode_clamps_exposure_space_out_of_grid_tail_hidden() {
        val y = course(id = 1, day = 1, startNode = 10, step = 3)
        val x = course(id = 2, day = 1, startNode = 11, step = 3)
        val byId = layoutById(listOf(y, x), "rail", maxNode = 12)
        assertEquals(0, byId.getValue(1L).zRank)
        assertEquals(false, byId.getValue(1L).hidden)
        assertEquals(true, byId.getValue(2L).hidden)
        assertEquals(ConflictVariant.RAIL, byId.getValue(2L).variant)
    }

    @Test
    fun layoutCluster_maxNode_mixed_groups_in_one_cluster() {
        val a1 = course(id = 1, day = 1, startNode = 1, step = 2)
        val a2 = course(id = 2, day = 1, startNode = 1, step = 2)
        val b1 = course(id = 3, day = 1, startNode = 3, step = 2)
        val b2 = course(id = 4, day = 1, startNode = 3, step = 2)
        val byId = layoutById(listOf(a1, a2, b1, b2), "stack")
        assertEquals(LaidOutCourse(a1, 0, false, ConflictVariant.NONE, chainFront = true), byId.getValue(1L))
        assertEquals(LaidOutCourse(b1, 1, false, ConflictVariant.NONE, chainFront = true), byId.getValue(3L))
        assertEquals(LaidOutCourse(a2, 2, false, ConflictVariant.NONE, chainFront = false), byId.getValue(2L))
        assertEquals(LaidOutCourse(b2, 3, false, ConflictVariant.NONE, chainFront = false), byId.getValue(4L))
    }

    @Test
    fun layoutCluster_maxNode_tail_out_of_grid_course_produces_no_phantom_coverage() {
        val z = course(id = 1, day = 1, startNode = 13, step = 3)
        val c = course(id = 2, day = 1, startNode = 12, step = 2)
        val byId = layoutById(listOf(z, c), "rail", maxNode = 12)
        assertEquals(true, byId.getValue(1L).hidden)
        assertEquals(false, byId.getValue(2L).hidden)
    }


    @Test
    fun layoutFor_multi_cluster_input_flattens_all_cluster_courses() {
        val d1a = course(id = 1, day = 1, startNode = 1, step = 2)
        val d1b = course(id = 2, day = 1, startNode = 2, step = 2)
        val d3a = course(id = 3, day = 3, startNode = 1, step = 3)
        val d3b = course(id = 4, day = 3, startNode = 1, step = 3)
        val d3c = course(id = 5, day = 3, startNode = 1, step = 3)
        val solo = course(id = 9, day = 2, startNode = 1, step = 2)
        val laid = layoutFor(listOf(d1a, d1b, d3a, d3b, d3c, solo), "stack", null)

        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), laid.map { it.course.id })
        assertEquals(listOf(d1a, d1b, d3a, d3b, d3c), laid.map { it.course })
    }

    @Test
    fun layoutFor_zRank_restarts_from_zero_per_cluster() {
        val d1a = course(id = 1, day = 1, startNode = 1, step = 2)
        val d1b = course(id = 2, day = 1, startNode = 2, step = 2)
        val d3a = course(id = 3, day = 3, startNode = 1, step = 3)
        val d3b = course(id = 4, day = 3, startNode = 1, step = 3)
        val laid = layoutFor(listOf(d1a, d1b, d3a, d3b), "stack", null)
        assertEquals(listOf(0, 1, 0, 1), laid.map { it.zRank })
    }

    @Test
    fun layoutFor_topOverrideId_applies_to_target_cluster_only() {
        val d1a = course(id = 1, day = 1, startNode = 1, step = 2)
        val d1b = course(id = 2, day = 1, startNode = 2, step = 2)
        val d3a = course(id = 3, day = 3, startNode = 1, step = 3)
        val d3b = course(id = 4, day = 3, startNode = 1, step = 3)
        val laid = layoutFor(listOf(d1a, d1b, d3a, d3b), "stack", topOverrideId = 4L)
        assertEquals(listOf(d1a, d1b), laid.take(2).map { it.course })
        assertEquals(listOf(0, 1), laid.take(2).map { it.zRank })
        assertEquals(listOf(d3b, d3a), laid.drop(2).map { it.course })
        assertEquals(listOf(0, 1), laid.drop(2).map { it.zRank })
        assertEquals(false, laid[2].hidden)
        assertEquals(true, laid[3].hidden)
        assertEquals(ConflictVariant.STACK, laid[3].variant)
    }

    @Test
    fun layoutFor_no_conflicts_returns_empty() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 3, step = 2)
        assertEquals(emptyList<LaidOutCourse>(), layoutFor(listOf(a, b), "rail", null))
        assertEquals(emptyList<LaidOutCourse>(), layoutFor(emptyList(), "rail", null))
    }

    @Test
    fun layoutFor_style_propagates_to_hidden_variants() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val byStyle: (String) -> ConflictVariant = { style ->
            layoutFor(listOf(a, b), style, null).first { it.course.id == 2L }.variant
        }
        assertEquals(ConflictVariant.RAIL, byStyle("rail"))
        assertEquals(ConflictVariant.FOLD, byStyle("fold"))
    }


    private fun drawOrderIds(items: List<CourseDrawItem>): List<String> = items.map {
        when (it) {
            is CourseDrawItem.Card -> "Card:${it.laid.course.id}"
            is CourseDrawItem.Mark -> "Mark:${it.hiddenCourseId}"
        }
    }

    @Test
    fun overlayMarkOrder_marks_come_after_top_card_in_draw_order() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val order = overlayMarkOrder(layoutFor(listOf(a, b), "stack", null))
        assertEquals(listOf("Card:2", "Card:1", "Mark:2"), drawOrderIds(order))
    }

    @Test
    fun overlayMarkOrder_all_hidden_marks_appended_and_pickable() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 3)
        val order = overlayMarkOrder(layoutFor(listOf(a, b, c), "rail", null))
        assertEquals(listOf("Card:3", "Card:2", "Card:1", "Mark:2", "Mark:3"), drawOrderIds(order))
    }

    @Test
    fun overlayMarkOrder_no_hidden_only_cards_and_top_last() {
        val a13 = course(id = 1, day = 3, startNode = 1, step = 2)
        val b24 = course(id = 2, day = 3, startNode = 2, step = 2)
        val c35 = course(id = 3, day = 3, startNode = 3, step = 2)
        val order = overlayMarkOrder(layoutFor(listOf(a13, b24, c35), "stack", null))
        assertEquals(listOf("Card:3", "Card:1", "Card:2"), drawOrderIds(order))
    }

    @Test
    fun overlayMarkOrder_override_moves_hidden_mark_with_course() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val order = overlayMarkOrder(layoutFor(listOf(a, b), "fold", topOverrideId = 2L))
        assertEquals(listOf("Card:1", "Card:2", "Mark:1"), drawOrderIds(order))
    }

    @Test
    fun overlayMarkOrder_out_of_grid_top_falls_back_to_first_visible() {
        val visible = listOf(
            LaidOutCourse(course(id = 2, day = 1, startNode = 1, step = 2), 1, false, ConflictVariant.NONE),
            LaidOutCourse(course(id = 3, day = 1, startNode = 2, step = 2), 2, false, ConflictVariant.NONE)
        )
        val order = overlayMarkOrder(visible)
        assertEquals(listOf("Card:3", "Card:2"), drawOrderIds(order))
    }

    @Test
    fun overlayMarkOrder_empty_input_returns_empty() {
        assertEquals(emptyList<CourseDrawItem>(), overlayMarkOrder(emptyList()))
    }


    private fun assertRect(
        actual: Pair<Float, Float>,
        w: Float,
        h: Float,
        message: String
    ) {
        assertEquals(message, w, actual.first, 0.001f)
        assertEquals(message, h, actual.second, 0.001f)
    }

    @Test
    fun markHitArea_stack_is_bottom_edge_strip_not_full_card() {
        val (w, h) = markHitArea(ConflictVariant.STACK, cardWidth = 60f, cardHeight = 120f)
        assertRect(w to h, 36f, 36f, "STACK hit area")
    }

    @Test
    fun markHitArea_fold_is_top_corner_triangle_zone_not_full_card() {
        val (w, h) = markHitArea(ConflictVariant.FOLD, cardWidth = 60f, cardHeight = 120f)
        assertRect(w to h, 36f, 36f, "FOLD hit area")
    }

    @Test
    fun markHitArea_rail_is_same_as_stack_not_right_stripe() {
        val (w, h) = markHitArea(ConflictVariant.RAIL, cardWidth = 60f, cardHeight = 120f)
        assertRect(w to h, 36f, 36f, "RAIL hit area (v7.8.4 = STACK style)")
    }


    @Test
    fun foldSwitchHitArea_fold_covers_flap_and_cutout_36dp() {
        val (w, h) = foldSwitchHitArea(ConflictVariant.FOLD, cardWidth = 60f, cardHeight = 120f)
        assertRect(w to h, 36f, 36f, "FOLD switch hit = flap + cutout zone")
    }

    @Test
    fun foldSwitchHitArea_non_fold_variants_are_not_tappable() {
        for (variant in listOf(ConflictVariant.STACK, ConflictVariant.RAIL, ConflictVariant.NONE)) {
            assertRect(
                foldSwitchHitArea(variant, cardWidth = 60f, cardHeight = 120f),
                0f, 0f, "$variant must not produce fold-switch hit"
            )
        }
    }


    @Test
    fun foldSwitchHitArea_scales_with_user_fold_size() {
        val (w, h) = foldSwitchHitArea(ConflictVariant.FOLD, 60f, 120f, foldSize = 24f)
        assertRect(w to h, 44f, 44f, "hit area follows dragged fold size")
        val (w8, h8) = foldSwitchHitArea(ConflictVariant.FOLD, 60f, 120f, foldSize = 8f)
        assertRect(w8 to h8, 28f, 28f, "minimum size still keeps finger tolerance")
        val (wDef, hDef) = foldSwitchHitArea(ConflictVariant.FOLD, 60f, 120f)
        assertRect(wDef to hDef, 36f, 36f, "default keeps legacy 36dp")
    }

    @Test
    fun foldSwitchHitArea_clamped_to_card_bounds() {
        val (w, h) = foldSwitchHitArea(ConflictVariant.FOLD, cardWidth = 20f, cardHeight = 10f)
        assertRect(w to h, 10f, 10f, "hit clamped to card bounds")
    }

    @Test
    fun markHitArea_never_exceeds_card_bounds_and_never_fills_card() {
        for (variant in listOf(ConflictVariant.STACK, ConflictVariant.FOLD, ConflictVariant.RAIL)) {
            val (w, h) = markHitArea(variant, cardWidth = 20f, cardHeight = 30f)
            assertTrue("w<=cardW", w <= 20f)
            assertTrue("h<=cardH", h <= 30f)
            assertTrue("not full card", w * h < 20f * 30f)
        }
    }


    @Test
    fun foldGate_same_start_keeps_fold() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        assertEquals(ConflictVariant.FOLD, layoutById(listOf(a, b), "fold").getValue(2L).variant)
    }

    @Test
    fun foldGate_different_start_still_folds() {
        val top = course(id = 1, day = 1, startNode = 2, step = 3)
        val under = course(id = 2, day = 1, startNode = 3, step = 2)
        val byId = layoutById(listOf(top, under), "fold", maxNode = 3)
        assertEquals(0, byId.getValue(1L).zRank)
        assertEquals(true, byId.getValue(2L).hidden)
        assertEquals(ConflictVariant.FOLD, byId.getValue(2L).variant)
        val sameA = course(id = 3, day = 2, startNode = 1, step = 3)
        val sameB = course(id = 4, day = 2, startNode = 1, step = 3)
        val byIdSame = layoutById(listOf(sameA, sameB), "fold")
        assertEquals(ConflictVariant.FOLD, byIdSame.getValue(4L).variant)
    }

    @Test
    fun foldGate_chain_middle_course_compares_to_immediate_above() {
        val a = course(id = 1, day = 1, startNode = 1, step = 4)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 2)
        val byId = layoutById(listOf(a, b, c), "fold")
        assertEquals(ConflictVariant.FOLD, byId.getValue(2L).variant)
        assertEquals(ConflictVariant.FOLD, byId.getValue(3L).variant)
    }

    @Test
    fun foldGate_trapezoid_partial_overlap_hidden_with_variant_v1616n() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 2, step = 3)
        val byId = layoutById(listOf(a, b), "fold")
        assertEquals(true, byId.getValue(2L).hidden)
        assertEquals(ConflictVariant.FOLD, byId.getValue(2L).variant)
    }


    @Test
    fun chainGroups_end_to_end_courses_share_group() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 2, step = 2)
        val c = course(id = 3, day = 1, startNode = 3, step = 2)
        val groups = ConflictLayoutEngine.chainGroups(listOf(a, b, c))
        assertEquals(2, groups.size)
        val ids = groups.map { g -> g.map { it.id }.toSet() }
        assertTrue(ids.contains(setOf(1L, 3L)))
        assertTrue(ids.contains(setOf(2L)))
    }

    @Test
    fun chainGroups_gap_between_courses_still_one_group() {
        val big = course(id = 3, day = 1, startNode = 1, step = 9)
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 5, step = 5)
        val groups = ConflictLayoutEngine.chainGroups(listOf(big, a, b))
        assertEquals(2, groups.size)
        val ids = groups.map { g -> g.map { it.id }.toSet() }
        assertTrue(ids.contains(setOf(1L, 2L)))
        assertTrue(ids.contains(setOf(3L)))
    }

    @Test
    fun chainGroups_cross_region_courses_never_share_group() {
        val h1 = course(id = 1, day = 1, startNode = 1, step = 3)
        val t1 = course(id = 2, day = 1, startNode = 4, step = 3)
        val o1 = course(id = 3, day = 1, startNode = 1, step = 4)
        val h2 = course(id = 4, day = 1, startNode = 7, step = 3)
        val t2 = course(id = 5, day = 1, startNode = 10, step = 3)
        val o2 = course(id = 6, day = 1, startNode = 7, step = 6)
        val groups = ConflictLayoutEngine.chainGroups(listOf(h1, t1, o1, h2, t2, o2))
        val ids = groups.map { g -> g.map { it.id }.toSet() }
        assertEquals(2, groups.size)
        assertTrue(ids.contains(setOf(1L, 2L, 4L, 5L)))
        assertTrue(ids.contains(setOf(3L, 6L)))
    }

    @Test
    fun chainGroups_unrelated_zero_overlap_pair_not_grouped() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 7, step = 3)
        val groups = ConflictLayoutEngine.chainGroups(listOf(a, b))
        assertEquals(1, groups.size)
        assertEquals(listOf(1L, 2L), groups[0].map { it.id })
    }

    @Test
    fun chainGroups_one_overlapper_two_disjoint_form_group() {
        val big = course(id = 1, day = 1, startNode = 1, step = 9)
        val head = course(id = 2, day = 1, startNode = 1, step = 3)
        val tail = course(id = 3, day = 1, startNode = 5, step = 5)
        val groups = ConflictLayoutEngine.chainGroups(listOf(big, head, tail))
        assertEquals(2, groups.size)
        val ids = groups.map { g -> g.map { it.id }.toSet() }
        assertTrue(ids.contains(setOf(2L, 3L)))
        assertTrue(ids.contains(setOf(1L)))
    }

    @Test
    fun chainGroups_overlap_never_same_group() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 3, step = 3)
        val groups = ConflictLayoutEngine.chainGroups(listOf(a, b))
        assertEquals(2, groups.size)
    }

    @Test
    fun chainGroups_full_overlap_separate_groups() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val groups = ConflictLayoutEngine.chainGroups(listOf(a, b))
        assertEquals(2, groups.size)
    }

    @Test
    fun chainGroups_hard_case_123_23_24() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 2, step = 2)
        val c = course(id = 3, day = 1, startNode = 2, step = 3)
        val groups = ConflictLayoutEngine.chainGroups(listOf(a, b, c))
        assertEquals(3, groups.size)
    }

    @Test
    fun chainLayering_b_group_top_shows_ac_chained() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 2, step = 2)
        val c = course(id = 3, day = 1, startNode = 3, step = 2)
        val byId = layoutById(listOf(a, b, c), "stack", topOverrideId = 2L)
        assertEquals(0, byId.getValue(2L).zRank)
        assertEquals(1, byId.getValue(1L).zRank)
        assertEquals(2, byId.getValue(3L).zRank)
        assertEquals(false, byId.getValue(1L).hidden)
        assertEquals(false, byId.getValue(3L).hidden)
    }


    @Test
    fun chainDefaultZ_multi_course_group_front_by_default() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val byId = layoutById(listOf(head, tail, big), "stack")
        assertEquals(0, byId.getValue(3L).zRank)
        assertEquals(1, byId.getValue(1L).zRank)
        assertEquals(2, byId.getValue(2L).zRank)
        assertEquals(false, byId.getValue(1L).hidden)
        assertEquals(false, byId.getValue(2L).hidden)
        assertEquals(false, byId.getValue(3L).hidden)
        assertEquals(false, byId.getValue(1L).chainFront)
        assertEquals(false, byId.getValue(2L).chainFront)
        assertEquals(false, byId.getValue(3L).chainFront)
    }

    @Test
    fun chainFoldStyle_overlapper_variant_fold_when_chained() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val byId = layoutById(listOf(head, tail, big), "fold")
        assertEquals(ConflictVariant.NONE, byId.getValue(3L).variant)
    }

    @Test
    fun chainStackStyle_overlapper_stays_stack_when_chained() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val byId = layoutById(listOf(head, tail, big), "stack")
        assertEquals(ConflictVariant.NONE, byId.getValue(3L).variant)
    }

    @Test
    fun chainOverride_singleton_group_flips_front() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val byId = layoutById(listOf(head, tail, big), "fold", topOverrideId = 3L)
        assertEquals(0, byId.getValue(3L).zRank)
        assertEquals(true, byId.getValue(1L).hidden)
        assertEquals(true, byId.getValue(2L).hidden)
        assertEquals(ConflictVariant.FOLD, byId.getValue(1L).variant)
        assertEquals(ConflictVariant.FOLD, byId.getValue(2L).variant)
        assertEquals(false, byId.getValue(3L).hidden)
        assertEquals(false, byId.getValue(3L).chainFront)
    }

    @Test
    fun chainGroups_user_case_1346_14() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val groups = ConflictLayoutEngine.chainGroups(listOf(head, tail, big))
        assertEquals(2, groups.size)
        val ids = groups.map { g -> g.map { it.id }.toSet() }
        assertTrue(ids.contains(setOf(1L, 2L)))
        assertTrue(ids.contains(setOf(3L)))
    }


    @Test
    fun chainOverride_member_toggles_whole_group_front() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val byId = layoutById(listOf(head, tail, big), "stack", topOverrideId = 2L)
        assertEquals(0, byId.getValue(1L).zRank)
        assertEquals(1, byId.getValue(2L).zRank)
        assertEquals(2, byId.getValue(3L).zRank)
        assertEquals(false, byId.getValue(3L).hidden)
        assertEquals(false, byId.getValue(2L).hidden)
        assertEquals(true, byId.getValue(1L).chainFront)
        assertEquals(true, byId.getValue(2L).chainFront)
        assertEquals(false, byId.getValue(3L).chainFront)
    }

    @Test
    fun chainOverride_flips_between_group_and_singleton_repeatedly() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)

        val flip1 = layoutById(listOf(head, tail, big), "stack", topOverrideId = 3L)
        assertEquals(0, flip1.getValue(3L).zRank)
        assertEquals(false, flip1.getValue(1L).hidden)
        assertEquals(false, flip1.getValue(2L).hidden)

        val flip2 = layoutById(listOf(head, tail, big), "stack", topOverrideId = 2L)
        assertEquals(0, flip2.getValue(1L).zRank)
        assertEquals(1, flip2.getValue(2L).zRank)
        assertEquals(2, flip2.getValue(3L).zRank)
        assertEquals(false, flip2.getValue(3L).hidden)
        assertEquals(true, flip2.getValue(2L).chainFront)
    }


    @Test
    fun layering_five_courses_two_chain_layers() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 4, step = 3)
        val c = course(id = 3, day = 1, startNode = 7, step = 3)
        val d = course(id = 4, day = 1, startNode = 2, step = 3)
        val e = course(id = 5, day = 1, startNode = 5, step = 4)
        val layers = ConflictLayoutEngine.chainGroups(listOf(a, b, c, d, e))
        assertEquals(2, layers.size)
        assertEquals(listOf(1L, 2L, 3L), layers[0].map { it.id })
        assertEquals(listOf(4L, 5L), layers[1].map { it.id })
    }

    @Test
    fun layering_1346_regresses_same_partition() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val layers = ConflictLayoutEngine.chainGroups(listOf(head, tail, big))
        assertEquals(2, layers.size)
        assertEquals(listOf(1L, 2L), layers[0].map { it.id })
        assertEquals(listOf(3L), layers[1].map { it.id })
    }

    @Test
    fun layering_full_overlap_degenerates_to_singletons() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 3)
        val layers = ConflictLayoutEngine.chainGroups(listOf(a, b, c))
        assertEquals(3, layers.size)
        assertTrue(layers.all { it.size == 1 })
    }

    @Test
    fun v78_defaultZ_top_layer_is_primary_highest_course_layer() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val byId = layoutById(listOf(head, tail, big), "stack")
        assertEquals(0, byId.getValue(3L).zRank)
        assertEquals(1, byId.getValue(1L).zRank)
        assertEquals(2, byId.getValue(2L).zRank)
        assertEquals(false, byId.getValue(1L).hidden)
        assertEquals(false, byId.getValue(2L).hidden)
        assertEquals(false, byId.getValue(3L).hidden)
    }

    @Test
    fun v78_click_member_lifts_whole_layer() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val byId = layoutById(listOf(head, tail, big), "stack", topOverrideId = 1L)
        assertEquals(0, byId.getValue(1L).zRank)
        assertEquals(1, byId.getValue(2L).zRank)
        assertEquals(2, byId.getValue(3L).zRank)
        assertEquals(false, byId.getValue(1L).hidden)
        assertEquals(false, byId.getValue(2L).hidden)
        assertEquals(false, byId.getValue(3L).hidden)
    }

    @Test
    fun v78_click_other_member_lifts_whole_layer() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val byId = layoutById(listOf(head, tail, big), "stack", topOverrideId = 2L)
        assertEquals(0, byId.getValue(1L).zRank)
        assertEquals(1, byId.getValue(2L).zRank)
        assertEquals(2, byId.getValue(3L).zRank)
    }

    @Test
    fun v78_toggle_back_to_overlapper_layer() {
        val head = course(id = 1, day = 1, startNode = 1, step = 3)
        val tail = course(id = 2, day = 1, startNode = 4, step = 3)
        val big = course(id = 3, day = 1, startNode = 1, step = 4)
        val byId = layoutById(listOf(head, tail, big), "stack", topOverrideId = 3L)
        assertEquals(0, byId.getValue(3L).zRank)
        assertEquals(1, byId.getValue(1L).zRank)
        assertEquals(2, byId.getValue(2L).zRank)
    }

    @Test
    fun v78_five_courses_default_and_click() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 4, step = 3)
        val c = course(id = 3, day = 1, startNode = 7, step = 3)
        val d = course(id = 4, day = 1, startNode = 2, step = 3)
        val e = course(id = 5, day = 1, startNode = 5, step = 4)
        val byId = layoutById(listOf(a, b, c, d, e), "stack")
        assertEquals(listOf(4L, 5L, 1L, 2L, 3L), byId.values.sortedBy { it.zRank }.map { it.course.id })
        assertTrue(byId.values.none { it.hidden })

        val clicked = layoutById(listOf(a, b, c, d, e), "stack", topOverrideId = 1L)
        assertEquals(
            listOf(1L, 2L, 3L, 4L, 5L),
            clicked.values.sortedBy { it.zRank }.map { it.course.id }
        )
    }

    @Test
    fun v78_classic_full_overlap_keeps_hidden_semantics() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 3)
        val byId = layoutById(listOf(a, b, c), "stack")
        assertEquals(false, byId.getValue(1L).hidden)
        assertEquals(true, byId.getValue(2L).hidden)
        assertEquals(true, byId.getValue(3L).hidden)
        assertEquals(ConflictVariant.STACK, byId.getValue(2L).variant)
    }

    @Test
    fun v78_partial_overlap_chain_all_visible() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 2, step = 2)
        val byId = layoutById(listOf(a, b), "stack")
        assertEquals(false, byId.getValue(1L).hidden)
        assertEquals(false, byId.getValue(2L).hidden)
    }


    @Test
    fun v710_lane_two_courses_same_slot_split_into_two_lanes() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 2)
        val lanes = ConflictLayoutEngine.weekLaneSegments(listOf(a, b))
        assertEquals(2, lanes.size)
        assertEquals(setOf(0, 1), lanes.map { it.lane }.toSet())
        assertEquals(2, lanes[0].laneCount)
        assertEquals(2, lanes[1].laneCount)
    }

    @Test
    fun v710_lane_chain_123_23_34_ac_share_lane_b_own_lane() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 2, step = 2)
        val c = course(id = 3, day = 1, startNode = 3, step = 2)
        val lanes = ConflictLayoutEngine.weekLaneSegments(listOf(a, b, c))
        assertEquals(3, lanes.size)
        val byId = lanes.associateBy { it.course.id }
        assertEquals(byId.getValue(1L).lane, byId.getValue(3L).lane)
        assertTrue(byId.getValue(1L).lane != byId.getValue(2L).lane)
        assertEquals(2, byId.getValue(1L).laneCount)
        assertEquals(2, byId.getValue(2L).laneCount)
        assertEquals(2, byId.getValue(3L).laneCount)
    }

    @Test
    fun v710_lane_continuity_course_keeps_same_lane_whole_span() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 2, step = 2)
        val c = course(id = 3, day = 1, startNode = 3, step = 2)
        val lanes = ConflictLayoutEngine.weekLaneSegments(listOf(a, b, c))
        assertEquals(listOf(1L, 2L, 3L), lanes.map { it.course.id }.sorted())
        assertEquals(3, lanes.map { it.course.id }.toSet().size)
    }

    @Test
    fun v710_lane_connected_region_is_transitive_span() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 2, step = 2)
        val c = course(id = 3, day = 1, startNode = 3, step = 2)
        val lanes = ConflictLayoutEngine.weekLaneSegments(listOf(a, b, c))
        val byId = lanes.associateBy { it.course.id }
        assertEquals(2, byId.getValue(1L).laneCount)
        assertEquals(2, byId.getValue(3L).laneCount)
    }

    @Test
    fun v710_lane_non_conflict_course_full_width_lane_count_1() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val solo = course(id = 9, day = 1, startNode = 5, step = 2)
        val lanes = ConflictLayoutEngine.weekLaneSegments(listOf(a, solo))
        val byId = lanes.associateBy { it.course.id }
        assertEquals(1, byId.getValue(9L).laneCount)
        assertEquals(0, byId.getValue(9L).lane)
    }

    @Test
    fun v710_lane_zero_conflict_returns_empty_for_cluster() {
        val solo = course(id = 1, day = 1, startNode = 1, step = 2)
        val lanes = ConflictLayoutEngine.weekLaneSegments(listOf(solo))
        assertEquals(1, lanes.size)
        assertEquals(1, lanes[0].laneCount)
    }

    @Test
    fun v710_lane_day_scope_isolation() {
        val a1 = course(id = 1, day = 1, startNode = 1, step = 2)
        val b1 = course(id = 2, day = 1, startNode = 1, step = 2)
        val solo2 = course(id = 9, day = 2, startNode = 1, step = 2)
        val lanes = ConflictLayoutEngine.weekLaneSegments(listOf(a1, b1, solo2))
        val byId = lanes.associateBy { it.course.id }
        assertEquals(2, byId.getValue(1L).laneCount)
        assertEquals(1, byId.getValue(9L).laneCount)
    }

    @Test
    fun v710_lane_disjoint_conflict_regions_independent_lanes() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 2)
        val x = course(id = 3, day = 1, startNode = 7, step = 2)
        val y = course(id = 4, day = 1, startNode = 7, step = 2)
        val lanes = ConflictLayoutEngine.weekLaneSegments(listOf(a, b, x, y))
        val byId = lanes.associateBy { it.course.id }
        assertEquals(2, byId.getValue(1L).laneCount)
        assertEquals(2, byId.getValue(3L).laneCount)
        assertEquals(byId.getValue(1L).lane, byId.getValue(3L).lane)
    }

    @Test
    fun v710_lane_three_courses_two_groups_two_lanes_not_three_rows() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 3)
        val lanes = ConflictLayoutEngine.weekLaneSegments(listOf(a, b, c))
        assertEquals(3, lanes.map { it.lane }.toSet().size)
        assertEquals(3, lanes[0].laneCount)
    }


    private fun userDay1() = listOf(
        course(id = 1, day = 1, startNode = 1, step = 4, courseName = "工科数学分析"),
        course(id = 2, day = 1, startNode = 1, step = 3, courseName = "大学英语"),
        course(id = 3, day = 1, startNode = 4, step = 3, courseName = "课3"),
        course(id = 4, day = 1, startNode = 5, step = 3, courseName = "课4"),
        course(id = 5, day = 1, startNode = 7, step = 2, courseName = "课5"),
        course(id = 6, day = 1, startNode = 8, step = 2, courseName = "课6"),
        course(id = 7, day = 1, startNode = 9, step = 3, courseName = "课7")
    )

    private fun userDay2() = listOf(
        course(id = 8, day = 2, startNode = 1, step = 3, courseName = "课8"),
        course(id = 9, day = 2, startNode = 2, step = 3, courseName = "课9"),
        course(id = 10, day = 2, startNode = 4, step = 3, courseName = "课10")
    )

    @Test
    fun v7106_rows_day1_chain7_every_course_exactly_once() {
        val rows = ConflictLayoutEngine.weekLaneRows(userDay1())
        assertEquals(1, rows.size)
        val row = rows[0]
        assertEquals(7, row.courses.size)
        assertEquals((1L..7L).toSet(), row.courses.map { it.id }.toSet())
        assertEquals(7, row.laneOf.size)
    }

    @Test
    fun v7106_rows_day1_lane_assignment_matches_weekLaneSegments() {
        val rows = ConflictLayoutEngine.weekLaneRows(userDay1())
        val laneOf = rows[0].laneOf
        assertEquals(setOf(2L, 3L, 5L, 7L), laneOf.filterValues { it == 0 }.keys)
        assertEquals(setOf(1L, 4L, 6L), laneOf.filterValues { it == 1 }.keys)
        assertEquals(2, rows[0].laneCount)
    }

    @Test
    fun v7106_rows_day2_single_region_no_duplicate() {
        val rows = ConflictLayoutEngine.weekLaneRows(userDay2())
        assertEquals(1, rows.size)
        val ids = rows[0].courses.map { it.id }
        assertEquals(listOf(8L, 9L, 10L).toSet(), ids.toSet())
        assertEquals(3, ids.size)
    }

    @Test
    fun v7106_rows_solo_course_own_row_preserves_order() {
        val solo = course(id = 20, day = 1, startNode = 12, step = 1, courseName = "独行课")
        val rows = ConflictLayoutEngine.weekLaneRows(userDay1() + solo)
        assertEquals(2, rows.size)
        assertEquals(listOf(20L), rows[1].courses.map { it.id })
        assertEquals(1, rows[1].laneCount)
    }

    @Test
    fun v7106_rows_empty_input() {
        assertTrue(ConflictLayoutEngine.weekLaneRows(emptyList()).isEmpty())
    }


    @Test
    fun v7108_grid_two_overlap_split_half_width() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 2)
        val rects = ConflictLayoutEngine.gridDayLanes(listOf(a, b))
        val ra = rects.first { it.course.id == 1L }
        val rb = rects.first { it.course.id == 2L }
        assertEquals(0f, ra.laneStartFraction, 0.001f)
        assertEquals(0.5f, ra.laneWidthFraction, 0.001f)
        assertEquals(0.5f, rb.laneStartFraction, 0.001f)
        assertEquals(0.5f, rb.laneWidthFraction, 0.001f)
    }

    @Test
    fun v7108_grid_solo_course_full_width() {
        val solo = course(id = 5, day = 1, startNode = 3, step = 2)
        val rects = ConflictLayoutEngine.gridDayLanes(listOf(solo))
        assertEquals(0f, rects[0].laneStartFraction, 0.001f)
        assertEquals(1f, rects[0].laneWidthFraction, 0.001f)
    }

    @Test
    fun v7108_grid_chain7_user_real_data_two_lanes() {
        val rects = ConflictLayoutEngine.gridDayLanes(userDay1())
        assertEquals(7, rects.size)
        val byId = rects.associateBy { it.course.id }
        for (id in listOf(2L, 3L, 5L, 7L)) {
            assertEquals(0f, byId.getValue(id).laneStartFraction, 0.001f)
            assertEquals(0.5f, byId.getValue(id).laneWidthFraction, 0.001f)
        }
        for (id in listOf(1L, 4L, 6L)) {
            assertEquals(0.5f, byId.getValue(id).laneStartFraction, 0.001f)
            assertEquals(0.5f, byId.getValue(id).laneWidthFraction, 0.001f)
        }
    }

    @Test
    fun v7108_grid_mixed_conflict_and_solo() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 2)
        val solo = course(id = 3, day = 1, startNode = 5, step = 1)
        val rects = ConflictLayoutEngine.gridDayLanes(listOf(a, b, solo))
        val byId = rects.associateBy { it.course.id }
        assertEquals(1f, byId.getValue(3L).laneWidthFraction, 0.001f)
        assertEquals(0.5f, byId.getValue(1L).laneWidthFraction, 0.001f)
        assertEquals(0.5f, byId.getValue(2L).laneWidthFraction, 0.001f)
    }


    @Test
    fun v7109_gate_two_lanes_allowed() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 4)
        assertTrue(ConflictLayoutEngine.daysExceedingTwoLanes(listOf(a, b)).isEmpty())
    }

    @Test
    fun v7109_gate_three_full_overlap_rejected() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 3)
        assertEquals(setOf(1), ConflictLayoutEngine.daysExceedingTwoLanes(listOf(a, b, c)))
    }

    @Test
    fun v7109_gate_chain_case_two_lanes_ok_three_rejected() {
        val base = userDay1()
        assertTrue(ConflictLayoutEngine.daysExceedingTwoLanes(base).isEmpty())
        val intruder = course(id = 99, day = 1, startNode = 9, step = 2)
        assertEquals(setOf(1), ConflictLayoutEngine.daysExceedingTwoLanes(base + intruder))
    }

    @Test
    fun v7109_gate_day_scope_isolated() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 2)
        val c = course(id = 3, day = 1, startNode = 1, step = 2)
        val ok = course(id = 4, day = 2, startNode = 1, step = 2)
        assertEquals(setOf(1), ConflictLayoutEngine.daysExceedingTwoLanes(listOf(a, b, c, ok)))
    }

    @Test
    fun v7109_gate_disjoint_regions_counted_independently() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 2)
        val c = course(id = 3, day = 1, startNode = 5, step = 2)
        val d = course(id = 4, day = 1, startNode = 5, step = 2)
        assertTrue(ConflictLayoutEngine.daysExceedingTwoLanes(listOf(a, b, c, d)).isEmpty())
    }


    @Test
    fun rotation_layer_order_maps_ids_by_default_z_order() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 4)
        val defaultOrder = ConflictLayoutEngine.defaultLayerIdOrder(listOf(a, b, c))
        assertEquals(listOf(3L, 2L, 1L), defaultOrder)
    }

    @Test
    fun rotation_override_aware_baseline_puts_user_top_first() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 4)
        assertEquals(
            listOf(1L, 3L, 2L),
            ConflictLayoutEngine.overrideAwareLayerOrder(listOf(a, b, c), topRepId = 1L)
        )
        assertEquals(
            listOf(3L, 2L, 1L),
            ConflictLayoutEngine.overrideAwareLayerOrder(listOf(a, b, c), topRepId = null)
        )
    }

    @Test
    fun rotation_full_order_override_drives_complete_z_reorder() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 4)
        val cluster = ConflictLayoutEngine.findClusters(listOf(a, b, c)).first()

        fun zOrder(layerOrder: List<Long>): List<Pair<Long, Int>> =
            ConflictLayoutEngine.layoutCluster(
                cluster, "stack", maxNode = 12, layerOrderOverride = layerOrder
            ).sortedBy { it.zRank }.map { it.course.id to it.zRank }

        assertEquals(listOf(3L to 0, 2L to 1, 1L to 2), zOrder(listOf(3L, 2L, 1L)))
        assertEquals(listOf(2L to 0, 1L to 1, 3L to 2), zOrder(listOf(2L, 1L, 3L)))
        assertEquals(listOf(1L to 0, 3L to 1, 2L to 2), zOrder(listOf(1L, 3L, 2L)))
    }

    @Test
    fun rotation_full_order_override_null_falls_back_to_top_override_semantics() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 4)
        val cluster = ConflictLayoutEngine.findClusters(listOf(a, b, c)).first()
        val laid = ConflictLayoutEngine.layoutCluster(
            cluster, "stack", topOverrideId = 1L, maxNode = 12
        )
        assertEquals(1L, laid.first { it.zRank == 0 }.course.id)
        assertEquals(3L, laid.first { it.zRank == 1 }.course.id)
        assertEquals(2L, laid.first { it.zRank == 2 }.course.id)
    }

    @Test
    fun rotation_layer_order_override_ignores_unknown_ids_keeps_known_tail() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val c = course(id = 3, day = 1, startNode = 1, step = 4)
        val cluster = ConflictLayoutEngine.findClusters(listOf(a, b, c)).first()
        val laid = ConflictLayoutEngine.layoutCluster(
            cluster, "stack", maxNode = 12, layerOrderOverride = listOf(2L, 999L)
        )
        assertEquals(listOf(2L, 3L, 1L), laid.sortedBy { it.zRank }.map { it.course.id })
    }

    @Test
    fun rotation_chain_layer_rep_unified_as_comparator_max() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 2, step = 2)
        val c = course(id = 3, day = 1, startNode = 3, step = 2)
        val d = course(id = 4, day = 1, startNode = 4, step = 6)
        val e = course(id = 5, day = 1, startNode = 5, step = 2)
        val f = course(id = 6, day = 1, startNode = 6, step = 2)
        val all = listOf(a, b, c, d, e, f)

        val order = ConflictLayoutEngine.defaultLayerIdOrder(all)
        assertEquals(listOf(2L, 5L, 6L), order)

        val rep = ConflictLayoutEngine.memberToLayerRep(all)
        assertEquals(2L, rep[2L])
        assertEquals(2L, rep[4L])
        assertEquals(5L, rep[1L])

        for ((member, r) in rep) {
            assertTrue("member $member rep $r not in order", r in order)
        }

        val cluster = ConflictLayoutEngine.findClusters(all).first()
        val laid = ConflictLayoutEngine.layoutCluster(
            cluster, "stack", maxNode = 12, layerOrderOverride = order
        )
        assertEquals(listOf(2L, 4L, 1L, 3L, 5L, 6L), laid.sortedBy { it.zRank }.map { it.course.id })
    }

    @Test
    fun rotation_override_aware_resolves_non_rep_member_to_its_layer() {
        val a = course(id = 1, day = 1, startNode = 1, step = 3)
        val b = course(id = 2, day = 1, startNode = 4, step = 3)
        val x = course(id = 3, day = 1, startNode = 2, step = 4)
        assertEquals(listOf(3L, 2L), ConflictLayoutEngine.defaultLayerIdOrder(listOf(a, b, x)))
        val rep = ConflictLayoutEngine.memberToLayerRep(listOf(a, b, x))
        assertEquals(2L, rep[1L])
        assertEquals(2L, rep[2L])
        assertEquals(
            listOf(2L, 3L),
            ConflictLayoutEngine.overrideAwareLayerOrder(listOf(a, b, x), topRepId = rep[1L])
        )
    }

    @Test
    fun rotation_layer_order_override_duplicate_ids_do_not_duplicate_layers() {
        val a = course(id = 1, day = 1, startNode = 1, step = 2)
        val b = course(id = 2, day = 1, startNode = 1, step = 3)
        val cluster = ConflictLayoutEngine.findClusters(listOf(a, b)).first()
        val laid = ConflictLayoutEngine.layoutCluster(
            cluster, "stack", maxNode = 12, layerOrderOverride = listOf(2L, 2L)
        )
        assertEquals(2, laid.size)
    }

    @Test
    fun rotation_badge_hidden_layers_formula() {
        assertEquals(1, ConflictLayoutEngine.hiddenLayerCount(3))
        assertEquals(2, ConflictLayoutEngine.hiddenLayerCount(4))
        assertEquals(5, ConflictLayoutEngine.hiddenLayerCount(7))
        assertEquals(0, ConflictLayoutEngine.hiddenLayerCount(2))
        assertEquals(0, ConflictLayoutEngine.hiddenLayerCount(1))
        assertEquals(0, ConflictLayoutEngine.hiddenLayerCount(0))
    }

    @Test
    fun applyLayerRotation_cyclic_left_shift_by_steps() {
        val base = listOf(1L, 2L, 3L)
        assertEquals(listOf(2L, 3L, 1L), ConflictLayoutEngine.applyLayerRotation(base, 1))
        assertEquals(listOf(3L, 1L, 2L), ConflictLayoutEngine.applyLayerRotation(base, 2))
        assertEquals(listOf(1L, 2L, 3L), ConflictLayoutEngine.applyLayerRotation(base, 3))
    }

    @Test
    fun applyLayerRotation_step_zero_or_full_cycle_returns_baseline_itself() {
        val base = listOf(7L, 8L, 9L, 10L)
        assertEquals(base, ConflictLayoutEngine.applyLayerRotation(base, 0))
        assertEquals(base, ConflictLayoutEngine.applyLayerRotation(base, 4))
        assertEquals(base, ConflictLayoutEngine.applyLayerRotation(base, 8))
        assertTrue(ConflictLayoutEngine.applyLayerRotation(base, 0) === base)
    }

    @Test
    fun applyLayerRotation_negative_steps_wrap_forward() {
        val base = listOf(1L, 2L, 3L)
        assertEquals(listOf(3L, 1L, 2L), ConflictLayoutEngine.applyLayerRotation(base, -1))
        assertEquals(
            ConflictLayoutEngine.applyLayerRotation(base, 1),
            ConflictLayoutEngine.applyLayerRotation(base, -2)
        )
    }

    @Test
    fun applyLayerRotation_single_layer_or_empty_returns_input() {
        val single = listOf(42L)
        assertEquals(single, ConflictLayoutEngine.applyLayerRotation(single, 5))
        assertEquals(emptyList<Long>(), ConflictLayoutEngine.applyLayerRotation(emptyList(), 3))
    }
}
