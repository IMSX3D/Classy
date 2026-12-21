package com.imsx3d.classy.ui.classy

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Test

class EnlargedNavigationGeometryTest {
    @Test fun boundedPixelFitHasTwoDpClearanceAndDoesNotEnterHeldNeighbours() {
        val geometry = EnlargedNavigationGeometry
        for (densityValue in listOf(1f, 1.25f, 2f, 2.625f, 3f)) {
            for (pitch in listOf(62.dp, 80.dp, 90.dp)) for (font in listOf(1f, 1.3f)) {
                with(Density(densityValue, font)) {
                    val labels = listOf(32f, 48f, 50f / 3f).map {
                        IntSize((it * 10f / 9f * font / 1.3f * densityValue).roundToInt(),
                            (14f * font * densityValue).roundToInt())
                    }
                    val lens = checkNotNull(geometry.lens(pitch, labels, this))
                    val width = (lens.width.dp + geometry.seatPaintOutset * 2).roundToPx()
                    val height = (lens.height.dp + geometry.seatPaintOutset * 2).roundToPx()
                    val seat = pitch.roundToPx()
                    val span = labels.maxOf { it.width + (seat - it.width) % 2 }
                    assertTrue(width * geometry.pressScaleLimit / 2f + span / 2f + .5.dp.toPx() + .5f <= seat + .001f)
                    assertTrue(height <= geometry.shellHeight.roundToPx())
                    val resolved = ClassyTabBarLayout.floatingPixelInkShift(width, height, seat,
                        geometry.shellHeight.roundToPx() - geometry.seatCrossAxisPad.roundToPx() * 2,
                        geometry.iconSize.roundToPx(), labels, geometry.iconLabelGap.roundToPx(),
                        0f, lens.inkShift.dp.toPx(), 2.dp.toPx())
                    assertNotNull(resolved)
                    assertEquals(lens.inkShift.dp.toPx(), checkNotNull(resolved), .001f)
                }
            }
        }
    }

    @Test fun aLabelWithoutHorizontalClearanceRequestsAWiderLayout() {
        assertNull(EnlargedNavigationGeometry.lens(48.dp, listOf(IntSize(92, 36)), Density(2f, 1.3f)))
    }

    @Test fun fixedFeedbackAcceptsOnlyMeasuredInkWithTwoDpClearance() {
        with(Density(2f, 1.3f)) {
            val labels = listOf(IntSize(100, 36))
            assertTrue(EnlargedNavigationGeometry.fixedSeatFits(62.dp, labels, this))
            assertFalse(EnlargedNavigationGeometry.fixedSeatFits(62.dp, listOf(IntSize(124, 36)), this))
            assertFalse(EnlargedNavigationGeometry.fixedSeatFits(62.dp, listOf(IntSize(100, 60)), this))
            assertFalse(EnlargedNavigationGeometry.fixedSeatFits(62.dp, emptyList(), this))
        }
    }

    @Test fun fractionalDensityDoesNotTriggerLargeTextPaddingForShortLabels() {
        val geometry = EnlargedNavigationGeometry
        for (density in listOf(2.625f, 2.7f)) {
            val layout = geometry.measuredLayout(listOf(IntSize(56, 38)), Density(density))
            assertEquals(geometry.narrowSeatPitch, layout.minimumPitch)
            assertEquals(geometry.shellHeight, layout.shellHeight)
        }
    }

    @Test fun measuredHardFontGrowsBothBudgetsAndMakesFixedFeedbackLegal() {
        with(Density(2f, 2f)) {
            val labels = listOf(IntSize(360, 120), IntSize(80, 120))
            val layout = EnlargedNavigationGeometry.measuredLayout(labels, this)
            assertTrue(layout.minimumPitch > 62.dp)
            assertTrue(layout.shellHeight > 64.dp)
            assertFalse(EnlargedNavigationGeometry.fixedSeatFits(62.dp, labels, this))
            assertTrue(EnlargedNavigationGeometry.fixedSeatFits(layout.minimumPitch, labels, this, layout.shellHeight))
            assertNull(EnlargedNavigationGeometry.lens(62.dp, labels, this))
        }
    }

}
