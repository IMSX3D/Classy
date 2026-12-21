package com.imsx3d.classy.ui.classy

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingNavigationSeatMapTest {
    private val geometry = CompactNavigationGeometry
    private val shell = Rect(0f, 0f, 362f, 104f)

    private fun remainder(): FloatingNavigationSeatMap =
        checkNotNull(geometry.remainderSeats(338, 3, 56.dp, geometry.shellPad, Density(2f, 1.3f))).map

    private fun anchor(slot: FloatingNavigationSeatMap.Span, center: Float, labelWidth: Float): Offset? =
        HeldNavigationInkScale.anchor(Rect(center - 22f, 33f, center + 22f, 57f),
            Rect(center - labelWidth / 2f, 61f, center + labelWidth / 2f, 73f),
            shell, slot.left.toFloat(), slot.right.toFloat())

    @Test fun distinctAssignedWidthsAlsoSetPhysicalInkBoundsAndCenters() {
        val seats = remainder()
        assertEquals(362, seats.width)
        assertEquals(113, seats.pitch)
        assertEquals(listOf(12, 124, 238), (0..2).map { seats.logical(it).left })
        assertEquals(listOf(112, 114, 112), (0..2).map { seats.logical(it).width })
        for (rtl in listOf(false, true)) for (index in 0..2) {
            val physical = seats.physical(index, rtl)
            assertEquals(if (rtl) shell.width.toInt() - seats.logical(index).right else seats.logical(index).left, physical.left)
            assertEquals(physical.center, seats.center(index.toFloat(), rtl, shell.width), 0f)
            val local = seats.coordinate(physical.center, rtl, shell.width)
            assertEquals(index, seats.hit(local))
            assertEquals(index.toFloat(), seats.position(local), 0f)
            assertEquals(index, seats.draggedSeat(local, seats.position(local)))
            assertEquals(index, seats.selectedSeat(seats.position(local)))
        }
        for (rtl in listOf(false, true)) for ((logical, touch, nearest) in listOf(
            Triple(123.75f, 0, 0), Triple(124f, 1, 0), Triple(124.25f, 1, 0),
            Triple(124.5f, 1, 1), Triple(124.75f, 1, 1),
            Triple(237.25f, 1, 1), Triple(237.5f, 1, 1), Triple(237.75f, 1, 2),
            Triple(238f, 2, 2), Triple(238.25f, 2, 2),
        )) {
            val physical = if (rtl) shell.width - logical else logical
            val local = seats.coordinate(physical, rtl, shell.width)
            assertEquals(touch, seats.hit(local))
            assertEquals(nearest, seats.draggedSeat(local, seats.position(local)))
            assertEquals(nearest, seats.selectedSeat(seats.position(local)))
        }
    }

    @Test fun bothDirectionsRejectOldEndGuardAndKeepNarrowInkSafe() {
        val seats = remainder()
        val legacy = FloatingNavigationSeatMap.equal(3, 112, 12)
        for (rtl in listOf(false, true)) for (index in 0..2) {
            val physical = seats.physical(index, rtl)
            val center = physical.center
            assertNull(anchor(physical, center, 95f))
            assertNotNull(anchor(physical, center, 88f))
            if (index == 1) {
                assertNotNull(anchor(physical, center, 89f))
                assertNull(anchor(legacy.physical(index, rtl), center, 89f))
            } else assertNull(anchor(physical, center, 89f))
            if (physical.left == 238) {
                val stale = legacy.physical(index, rtl)
                assertNull(anchor(stale, center, 88f))
                assertNull(anchor(physical, stale.center, 88f))
                assertNotNull(anchor(stale, stale.center, 88f))
            }
        }
    }

    @Test fun movedInkPhaseStillUsesLogicalOwnershipNotPhysicalOrderOrCuts() {
        val seats = remainder()
        val forward = (0..16).map { it / 8f }
        for (rtl in listOf(false, true)) {
            fun scales(position: Float): List<Float> {
                val physical = seats.center(position, rtl, shell.width)
                val logical = seats.position(seats.coordinate(physical, rtl, shell.width))
                return (0..2).map { HeldNavigationInkScale.scale(1f, logical, it, reduced = false) }
            }
            assertEquals(listOf(1f, 1f, 1f), scales(.5f))
            assertEquals(listOf(1f, 1f, 1f), scales(1.5f))
            assertEquals(forward.map(::scales).reversed(), forward.reversed().map(::scales))
            assertTrue(forward.all { scales(it).count { scale -> scale > 1f } <= 1 })
        }
    }

    @Test fun nominalPhoneDoesNotChangeEqualWidthOrRtlPhase() {
        val seats = FloatingNavigationSeatMap.equal(3, 204, 38)
        val wideShell = Rect(0f, 0f, 688f, 156f)
        assertEquals(688, seats.width)
        for (rtl in listOf(false, true)) for (index in 0..2) {
            val range = seats.physical(index, rtl)
            val center = seats.center(index.toFloat(), rtl, wideShell.width)
            assertEquals(38 + (if (rtl) 2 - index else index) * 204, range.left)
            assertEquals(range.center, center, 0f)
            val icon = Rect(center - 33f, 22f, center + 33f, 88f)
            val label = Rect(center - 29f, 94f, center + 29f, 134f)
            assertEquals(Offset(center, 78f), HeldNavigationInkScale.anchor(icon, label, wideShell,
                range.left.toFloat(), range.right.toFloat()))
        }
    }
}
