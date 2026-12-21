package com.imsx3d.classy.ui.component

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.ConflictVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictCardGeometryTest {

    private val colW = 100.dp
    private val rowH = 58.dp
    private val gapH = 4.dp

    private fun rect(
        startNode: Int, ownRows: Int, isTop: Boolean, form: ConflictVariant, minStart: Int = 1,
        topInset: Dp = STACK_OFFSET_DP.dp
    ) = conflictCardRect(startNode, ownRows, isTop, form, colW, rowH, gapH, minStart, topInset)

    private fun ownH(rows: Int): Dp = rowH * rows - gapH


    @Test
    fun stack_hidden_bottom_anchors_own_interval_not_cluster() {
        val r = rect(1, 2, isTop = false, form = ConflictVariant.STACK)
        assertEquals(8.dp, r.y)
        assertEquals(92.dp, r.width)
        assertEquals(104.dp, r.height)
        assertEquals(rowH * 2 - gapH, r.y + r.height)

        val d = conflictCardRect(
            1, 2, false, ConflictVariant.STACK, colW, rowH, gapH, 1,
            topInset = AppPrefs.CONFLICT_TOP_INSET_DEFAULT.dp
        )
        assertEquals(ownH(2) - (ownH(2) - AppPrefs.CONFLICT_TOP_INSET_DEFAULT.dp), d.y)
        assertEquals(rowH * 2 - gapH, d.y + d.height)
    }

    @Test
    fun stack_hidden_bottom_of_long_course_anchors_its_own_bottom() {
        val r = rect(1, 3, isTop = false, form = ConflictVariant.STACK, minStart = 1)
        assertEquals(170.dp, r.y + r.height)
        assertEquals(162.dp, r.height)
    }

    @Test
    fun stack_bottom_card_row_within_own_rows_only() {
        val r = rect(2, 1, isTop = false, form = ConflictVariant.STACK, minStart = 1)
        assertEquals(66.dp, r.y)
        assertEquals(46.dp, r.height)
        assertTrue(r.y >= rowH * (2 - 1))
        assertTrue(r.y + r.height <= rowH * 2 - gapH)
    }


    @Test
    fun stack_sizes_invariant_across_repeated_swaps() {
        val shortTop = rect(1, 2, isTop = true, form = ConflictVariant.STACK)
        val longBottomWhenShortTop = rect(1, 3, isTop = false, form = ConflictVariant.STACK)
        val longTop = rect(1, 3, isTop = true, form = ConflictVariant.STACK)
        val shortBottomWhenLongTop = rect(1, 2, isTop = false, form = ConflictVariant.STACK)

        assertEquals(shortTop.width, shortBottomWhenLongTop.width)
        assertEquals(shortTop.height, shortBottomWhenLongTop.height)
        assertEquals(longBottomWhenShortTop.width, longTop.width)
        assertEquals(longBottomWhenShortTop.height, longTop.height)

        val shortTopAgain = rect(1, 2, isTop = true, form = ConflictVariant.STACK)
        val longBottomAgain = rect(1, 3, isTop = false, form = ConflictVariant.STACK)
        assertEquals(shortTop, shortTopAgain)
        assertEquals(longBottomWhenShortTop, longBottomAgain)
    }

    @Test
    fun rail_narrow_top_follows_top_course_and_sizes_invariant() {
        val inset = AppPrefs.CONFLICT_TOP_INSET_DEFAULT.dp
        val shortAsTop = rect(1, 2, isTop = true, form = ConflictVariant.RAIL, topInset = inset)
        val longAsBottom = rect(1, 3, isTop = false, form = ConflictVariant.RAIL, topInset = inset)
        assertEquals(colW - inset, shortAsTop.width)
        assertEquals(112.dp, shortAsTop.height)

        val longAsTop = rect(1, 3, isTop = true, form = ConflictVariant.RAIL, topInset = inset)
        val shortAsBottom = rect(1, 2, isTop = false, form = ConflictVariant.RAIL, topInset = inset)
        assertEquals(colW - inset, longAsTop.width)
        assertEquals(170.dp, longAsTop.height)
        assertEquals(100.dp, shortAsBottom.width)
        assertEquals(112.dp, shortAsBottom.height)

        assertEquals(shortAsTop, rect(1, 2, isTop = true, form = ConflictVariant.RAIL, topInset = inset))
        assertEquals(longAsTop, rect(1, 3, isTop = true, form = ConflictVariant.RAIL, topInset = inset))

        val at16 = conflictCardRect(1, 2, true, ConflictVariant.RAIL, colW, rowH, gapH, 1, topInset = 16.dp)
        assertEquals(84.dp, at16.width)
    }

    @Test
    fun rail_exposed_edge_is_short_course_own_length() {
        val shortBottom = rect(1, 2, isTop = false, form = ConflictVariant.RAIL)
        assertEquals(rowH * 2 - gapH, shortBottom.height)
    }


    @Test
    fun stack_mark_anchored_own_interval_bottom_right() {
        val m = conflictMarkRect(
            1, 2, ConflictVariant.STACK, colW, rowH, gapH, minStart = 1, clusterH = rowH * 3 - gapH
        )
        assertEquals(36.dp, m.width)
        assertEquals(36.dp, m.height)
        assertEquals(rowH * 2 - gapH, m.y + m.height)
        assertEquals(colW, m.x + m.width)
    }

    @Test
    fun rail_mark_bounded_to_own_interval() {
        val m = conflictMarkRect(
            1, 2, ConflictVariant.RAIL, colW, rowH, gapH, minStart = 1, clusterH = rowH * 3 - gapH
        )
        assertEquals(36.dp, m.width)
        assertEquals(36.dp, m.height)
        assertEquals(rowH * 2 - gapH, m.y + m.height)
        assertEquals(colW, m.x + m.width)
    }

    @Test
    fun mark_never_exceeds_cluster_bottom() {
        val m = conflictMarkRect(
            2, 2, ConflictVariant.RAIL, colW, rowH, gapH, minStart = 1, clusterH = rowH * 3 - gapH
        )
        assertTrue(m.y + m.height <= rowH * 3 - gapH)
    }


    @Test
    fun form_survives_swap_when_no_hidden_course_remains() {
        assertEquals(ConflictVariant.RAIL, clusterForm("rail", null))
        assertEquals(ConflictVariant.STACK, clusterForm("stack", null))
        assertEquals(ConflictVariant.FOLD, clusterForm("fold", null, foldEligible = true))
        assertEquals(ConflictVariant.STACK, clusterForm("fold", null, foldEligible = false))
    }

    @Test
    fun form_prefers_engine_variant_when_hidden_exists() {
        assertEquals(ConflictVariant.FOLD, clusterForm("fold", ConflictVariant.FOLD))
        assertEquals(ConflictVariant.STACK, clusterForm("fold", ConflictVariant.STACK))
    }


    @Test
    fun conflictShowBadge_two_layers_never_shows_badge_even_with_hidden() {
        assertEquals(false, conflictShowBadge(layerCount = 2, hiddenCount = 1))
        assertEquals(true, conflictShowBadge(layerCount = 3, hiddenCount = 1))
        assertEquals(false, conflictShowBadge(layerCount = 3, hiddenCount = 0))
    }


    @Test
    fun stack_chain_group_member_when_lifted_anchors_top_left_and_shrinks() {
        val r = rect(1, 3, isTop = true, form = ConflictVariant.STACK)
        assertEquals(0.dp, r.x)
        assertEquals(0.dp, r.y)
        assertEquals(92.dp, r.width)
        assertEquals(162.dp, r.height)

        val r4 = rect(4, 3, isTop = true, form = ConflictVariant.STACK)
        assertEquals(0.dp, r4.x)
        assertEquals(174.dp, r4.y)
        assertEquals(92.dp, r4.width)
        assertEquals(162.dp, r4.height)
    }

    @Test
    fun stack_chain_group_member_when_at_bottom_anchors_bottom_right() {
        val r = rect(1, 3, isTop = false, form = ConflictVariant.STACK)
        assertEquals(8.dp, r.x)
        assertEquals(8.dp, r.y)
        assertEquals(92.dp, r.width)
        assertEquals(162.dp, r.height)
        assertEquals(rowH * 3 - gapH, r.y + r.height)
    }

    @Test
    fun rail_chain_group_member_top_is_narrow_bottom_is_full_width() {
        val inset = AppPrefs.CONFLICT_TOP_INSET_DEFAULT.dp
        val top = rect(1, 3, isTop = true, form = ConflictVariant.RAIL, topInset = inset)
        val bot = rect(1, 3, isTop = false, form = ConflictVariant.RAIL, topInset = inset)
        assertEquals(colW - inset, top.width)
        assertEquals(colW, bot.width)
        assertEquals(170.dp, top.height)
        assertEquals(170.dp, bot.height)
    }

    @Test
    fun fold_card_is_folded_decision_based_on_layer_only() {
        val topF = rect(1, 3, isTop = true, form = ConflictVariant.FOLD)
        val botF = rect(1, 3, isTop = false, form = ConflictVariant.FOLD)
        assertEquals(0.dp, topF.x)
        assertEquals(0.dp, topF.y)
        assertEquals(100.dp, topF.width)
        assertEquals(170.dp, topF.height)
        assertEquals(0.dp, botF.x)
        assertEquals(0.dp, botF.y)
        assertEquals(100.dp, botF.width)
        assertEquals(170.dp, botF.height)
    }


    @Test
    fun foldSwitchHitArea_follows_user_fold_size_setting() {
        val byDefault = foldSwitchHitArea(ConflictVariant.FOLD, 100f, 170f)
        assertEquals(36f, byDefault.first)
        assertEquals(36f, byDefault.second)
        val byLarge = foldSwitchHitArea(ConflictVariant.FOLD, 100f, 170f, foldSize = 28f)
        assertEquals(48f, byLarge.first)
        assertEquals(48f, byLarge.second)
        val bySmall = foldSwitchHitArea(ConflictVariant.FOLD, 100f, 170f, foldSize = 8f)
        assertEquals(28f, bySmall.first)
        val clamped = foldSwitchHitArea(ConflictVariant.FOLD, 30f, 170f, foldSize = 28f)
        assertEquals(30f, clamped.first)
        assertEquals(0f, foldSwitchHitArea(ConflictVariant.STACK, 100f, 170f, foldSize = 28f).first)
    }

    @Test
    fun foldSize_pref_and_range_constants_exist() {
        assertEquals(8f, AppPrefs.CONFLICT_FOLD_SIZE_RANGE.start)
        assertEquals(28f, AppPrefs.CONFLICT_FOLD_SIZE_RANGE.endInclusive)
        assertEquals(16f, AppPrefs.CONFLICT_FOLD_SIZE_DEFAULT)
    }
}
