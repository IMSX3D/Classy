package com.imsx3d.classy.ui.classy

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class ClassyDockPhysicsTest {
    private val p = ClassyDockPhysics

    @Test fun rubberBandSaturatesAndKeepsSign() {
        assertEquals(0f, p.rubberBand(0f, 13.6f), .00001f)
        val a = p.rubberBand(4f, 13.6f)
        val b = p.rubberBand(20f, 13.6f)
        assertTrue(a < b && b < 13.6f)
        assertEquals(-a, p.rubberBand(-4f, 13.6f), .00001f)
    }

    @Test fun flingMovesAtMostOneExtraItem() {
        assertEquals(2, p.flingTarget(1, 1f, 90f, 3))
        assertEquals(0, p.flingTarget(1, 1f, -90f, 3))
        assertEquals(1, p.flingTarget(1, 1f, .4f, 3))
        assertEquals(2, p.flingTarget(2, 2f, 90f, 3))
    }

    @Test fun settleNeedsLiftAndProximity() {
        assertTrue(p.canSettle(.98f, 1.02f, 1))
        assertFalse(p.canSettle(.9f, 1f, 1))
        assertFalse(p.canSettle(.99f, 1.2f, 1))
    }

    @Test fun jellyStretchesAndBrakesWithinAspectLimit() {
        assertEquals(0f, p.jelly(0f, 0f), .00001f)
        assertTrue(p.jelly(6f, 0f) > .1f)
        assertTrue(p.jelly(0f, 30f) < 0f)
        for (speed in listOf(0f, 1f, 6f, 100f)) for (brake in listOf(0f, 1f, 30f, 100f)) {
            val j = p.jelly(speed, brake)
            val ratio = (1f + j) / (1f - 1.4f * j)
            assertTrue(ratio <= 1.4001f && 1f / ratio <= 1.4001f)
        }
    }

    @Test fun lensFollowsWidenedSeatsAndSharesTheirCenter() {
        for (window in listOf(320f, 360f, 411f, 599f)) {
            val bar = window - 18f * 2 - 44f - 10f
            val seat = (bar - p.PAD * 2) / 3
            val lens = p.lensWidth(seat)
            assertTrue(lens >= p.MIN_LENS && lens >= seat + 8f)
            for (i in 0..2) {
                assertEquals(p.PAD + (i + .5f) * seat, p.lensStart(i.toFloat(),seat,p.PAD,lens) + lens/2, .0001f)
            }
        }
    }

    @Test fun everyPartOfEveryWidenedSeatTapsItsOwnIndex() {
        for (window in listOf(320f,360f,411f,599f)) {
            val seat = (window - 18f * 2 - 44f - 10f - p.PAD * 2) / 3
            for (i in 0..2) for (part in listOf(.01f,.25f,.5f,.75f,.99f)) {
                assertEquals(i,p.tapIndex(p.PAD+(i+part)*seat,p.PAD,seat,3))
            }
            assertEquals(0,p.tapIndex(-8f,p.PAD,seat,3))
            assertEquals(2,p.tapIndex(p.PAD+seat*3+8,p.PAD,seat,3))
        }
    }

    @Test fun fastTapReleasesToDownSeatBeforeLensArrives() {
        assertEquals(2,p.releaseTarget(2,false,2,.01f,0f,3))
        assertEquals(0,p.releaseTarget(0,false,0,1.99f,0f,3))
    }

    @Test fun draggedReleaseChoosesNearestCenterRegardlessOfVelocity() {
        assertEquals(1, p.releaseTarget(0, true, 1, .51f, -500f, 3))
        assertEquals(2, p.releaseTarget(0, true, 2, 1.51f, 500f, 3))
        assertEquals(0, p.releaseTarget(0, true, 2, .1f, 500f, 3))
    }

    @Test fun equalDistanceReleaseKeepsLastAdjacentDirection() {
        assertEquals(0, p.releaseTarget(0, true, 0, .5f, 500f, 3))
        assertEquals(1, p.releaseTarget(0, true, 1, .5f, -500f, 3))
        assertEquals(1, p.releaseTarget(2, true, 1, 1.5f, 500f, 3))
        assertEquals(2, p.releaseTarget(2, true, 2, 1.5f, -500f, 3))
        assertEquals(1, p.releaseTarget(1, true, 2, .5f, 0f, 3))
        assertEquals(0, p.releaseTarget(2, true, 2, .5f, 0f, 3))
    }

    @Test fun releasePositionWinsOverLaggingLensPosition() {
        assertEquals(2, p.releaseTarget(0, true, 2, 1.8f, 0f, 3))
        assertEquals(0, p.releaseTarget(2, true, 0, .2f, 0f, 3))
    }

    @Test fun compactTouchTracksTheWholeCapsuleButNotItsTransparentCorners() {
        val shell = Rect(8f, 7f, 248f, 69f)
        assertTrue(p.capsuleContains(shell, Offset(9f, 38f)))
        assertTrue(p.capsuleContains(shell, Offset(247f, 38f)))
        assertTrue(p.capsuleContains(shell, Offset(128f, 8f)))
        assertFalse(p.capsuleContains(shell, Offset(9f, 8f)))
        assertFalse(p.capsuleContains(shell, Offset(247f, 68f)))
        assertFalse(p.capsuleContains(shell, Offset(128f, 70f)))
    }

    @Test fun horizontalDragKeepsBothEndCapsWithTouchSlopForVerticalJitter() {
        val shell = Rect(8f, 7f, 248f, 69f)
        for (point in listOf(Offset(-40f, 4f), Offset(300f, 72f))) {
            assertFalse(p.capsuleContains(shell, point))
            assertTrue(p.withinHorizontalDragBand(shell, point.y, touchSlop = 4f))
        }
        assertFalse(p.withinHorizontalDragBand(shell, 2f, touchSlop = 4f))
        assertFalse(p.withinHorizontalDragBand(shell, 73f, touchSlop = 4f))
    }

    @Test fun releaseSelectsTheOvershotEndEvenWhenTheTrackerPointsBack() {
        assertEquals(0, p.releaseTarget(2, true, 1, -.3f, 500f, 3))
        assertEquals(2, p.releaseTarget(0, true, 1, 2.3f, -500f, 3))
    }

    @Test fun horizontalSettleCarriesOnlyBoundedSpeedTowardTheTarget() {
        assertEquals(0f, p.horizontalSettleVelocity(.7f, 1, -500f), 0f)
        assertEquals(0f, p.horizontalSettleVelocity(1.3f, 1, 500f), 0f)
        assertEquals(3f, p.horizontalSettleVelocity(.7f, 1, 500f), 0f)
        assertEquals(-3f, p.horizontalSettleVelocity(1.3f, 1, -500f), 0f)
        assertEquals(0f, p.horizontalSettleVelocity(.99f, 1, 500f), 0f)
    }

    @Test fun horizontalEndpointsHaveNoElasticTravel() {
        for (x in listOf(.001f, .1f, 1f, 1000f)) {
            assertEquals(0f, p.horizontalPosition(-x,3),0f)
            assertEquals(2f, p.horizontalPosition(2f+x,3),0f)
        }
        assertEquals(1.25f,p.horizontalPosition(1.25f,3),0f)
    }

    @Test fun dragPastLastItemNeverJumpsToFirst() {
        for (raw in listOf(2.01f,2.3f,3f,100f)) {
            val v = p.dragPosition(raw,3)
            assertTrue(v > 2f && v <= 2.35f)
            assertEquals(2,p.hoverIndex(v,3))
        }
        assertTrue(p.dragPosition(-.3f,3) in -.35f..0f)
        assertEquals(1.4f,p.dragPosition(1.4f,3),.00001f)
    }

    @Test fun hoverClampsBothEnds() {
        assertEquals(0,p.hoverIndex(-.3f,3))
        assertEquals(2,p.hoverIndex(2.34f,3))
        assertEquals(1,p.hoverIndex(.6f,3))
    }
}
