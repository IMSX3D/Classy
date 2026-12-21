package com.imsx3d.classy.ui.classy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.glass.ClassyMaterial
import com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice
import com.imsx3d.classy.ui.classy.glass.ClassyMaterialPolicy
import com.imsx3d.classy.ui.classy.glass.CompactLiquidNavigationPolicy
import kotlin.math.abs
import kotlin.math.roundToInt

class ClassyTabBarLayoutTest {
    @Test fun narrowCapsulesContainIconAndLabelCornersAtEverySupportedFontScale() {
        for (width in listOf(36f, 43f, 48f, 70f, 100f)) for (font in listOf(1f, 1.3f)) {
            val contentWidth = maxOf(28f, 22f * font) + 2f
            val contentHeight = 28f + 2f + 14f * font + 2f
            val height = ClassyTabBarLayout.capsuleHeight(width, contentWidth, contentHeight)
            val radius = minOf(width, height) / 2f
            val dx = maxOf(contentWidth/2 - (width/2 - radius), 0f)
            val dy = maxOf(contentHeight/2 - (height/2 - radius), 0f)
            assertTrue("$width/$font: rectangle leaves capsule", dx*dx+dy*dy <= radius*radius + .001f)
        }
    }

    @Test fun capsuleWidthFollowsSeatCountInsteadOfWindowWidth() {
        for (width in listOf(320f, 360f, 411f, 599f)) for (count in 2..5) {
            val seats = ClassyTabBarLayout.floating(46f, count, available(width))
            assertEquals(if (count == 5 && width == 320f) 56f else 62f, seats.seat, 0f)
            assertFits(46f, seats)
            val shell = seats.seat * count + ClassyTabBarSpec.pad.value * 2
            if (count == 3) assertEquals(194f, shell, 0f)
        }
    }

    @Test fun independentActionReservesTouchSpaceWithoutStretchingTheCapsule() {
        for (window in listOf(220f, 240f, 320f, 360f, 411f, 599f)) {
            val padding = ClassyTabBarLayout.outerPadding(window.dp, 3, hasAction = true).value
            val room = available(window, hasAction = true)
            val seats = ClassyTabBarLayout.floating(65f, 3, room)
            assertTrue(seats.seat >= 48f)
            assertFits(65f, seats)
            val shellEnd = padding + 2f + seats.seat * 3 + ClassyTabBarSpec.pad.value * 2
            val actionStart = window - padding - 48f
            val minimumGap = if (window >= 280f) ClassyTabBarSpec.actionGap.value - 2f else 0f
            assertTrue("$window dp gap=${actionStart - shellEnd}", actionStart - shellEnd >= minimumGap)
            if (window >= 320f) assertEquals(16f, padding, 0f)
            if (window >= 360f) assertEquals(81f, seats.seat, 0f)
        }
    }

    @Test fun oddPixelConstraintsKeepEndcapsSymmetricAndSeatsWithinAvailableSpace() {
        for (density in listOf(1f, 1.25f, 2.625f, 3f)) {
            val availablePx = 175
            val seats = ClassyTabBarLayout.floating(65f, 3, availablePx / density, density)
            assertEquals(58f, seats.seat * density, .001f)
            assertTrue(seats.seat * density * 3 <= availablePx)
        }
    }

    private fun cjkWidth(chars: Int, fontScale: Float): Float {
        val effective = minOf(fontScale, ClassyTabBarLayout.MAX_FONT_SCALE)
        return chars * 11f * effective
    }

    private fun available(screen: Float, hasAction: Boolean = false, count: Int = 3): Float {
        val padding = ClassyTabBarLayout.outerPadding(screen.dp, count, hasAction).value
        val actionSpace = if (hasAction) ClassyTabBarSpec.actionTarget.value + ClassyTabBarSpec.actionGap.value else 0f
        return screen - (padding + ClassyTabBarSpec.pad.value) * 2 - actionSpace
    }

    private fun assertFits(widest: Float, seats: ClassyTabBarLayout.Seats) {
        val drawn = widest * seats.labelScale
        assertTrue("标签 $drawn dp 放不进座位 ${seats.seat} dp", drawn <= seats.seat - ClassyTabBarLayout.LABEL_MIN_GAP + 0.01f)
    }

    @Test fun largeFontOnNarrowScreenNeverTruncates() {
        for (scale in listOf(1.3f, 1.5f, 2f)) for (screen in listOf(320f, 360f, 411f)) {
            val widest = cjkWidth(4, scale)
            val seats = ClassyTabBarLayout.floating(widest, 4, available(screen))
            assertTrue("座位总宽超出屏幕", seats.seat * 4 <= available(screen) + 0.01f)
            assertFits(widest, seats)
        }
    }

    @Test fun englishLongestLabelAlsoFits() {
        val widest = 8 * 11f * 0.6f * 1.3f
        val seats = ClassyTabBarLayout.floating(widest, 4, available(320f))
        assertFits(widest, seats)
    }

    @Test fun seatsAreEqualWidthAndAtLeastMinimumWhenRoomAllows() {
        val seats = ClassyTabBarLayout.floating(10f, 4, available(411f))
        assertEquals(ClassyTabBarLayout.MIN_SEAT, seats.seat, 0f)
    }

    @Test fun fitShrinksOnlyAsMuchAsNeeded() {
        assertEquals(1f, ClassyTabBarLayout.fit(40f, 60f), 0f)
        val k = ClassyTabBarLayout.fit(80f, 60f)
        assertEquals((60f - ClassyTabBarLayout.LABEL_MIN_GAP) / 80f, k, 0.0001f)
        assertTrue(ClassyTabBarLayout.fit(1000f, 60f) >= 0.5f)
    }

    @Test fun separateInkBoxesAvoidInflatingTheShellForSupportedLabels() {
        val cases = listOf(Triple(23f, 14f, 51f), Triple(30f, 19f, 56f),
            Triple(48f, 14f, 60f), Triple(62f, 19f, 64f))
        for ((label, height, maximumFitHeight) in cases) for (liquid in listOf(false, true)) {
            val seat = ClassyTabBarLayout.floating(label, 3, available(360f)).seat
            val lens = ClassyTabBarLayout.floatingLens(seat, 28f, label, height, 2f, 50f, compactLiquid = liquid)
            assertTrue("$label/$height liquid=$liquid grew to $lens", lens.height <= maximumFitHeight)
            assertInkFits(lens, 28f, label, height, 2f)
        }
    }

    private fun assertInkFits(lens: ClassyTabBarLayout.FloatingLens, icon: Float, label: Float, labelHeight: Float, gap: Float,
        labelOffset: Float = 0f, outset: Float = 0f) {
        val width = lens.width + outset * 2f
        val height = lens.height + outset * 2f
        val radius = minOf(width, height) / 2f
        val stack = icon + gap + labelHeight
        val iconTop = lens.inkShift - stack / 2f
        val labelBottom = lens.inkShift + stack / 2f + labelOffset
        for ((inkWidth, farY) in listOf(icon to maxOf(kotlin.math.abs(iconTop), kotlin.math.abs(iconTop + icon)),
            label to maxOf(kotlin.math.abs(labelBottom), kotlin.math.abs(labelBottom - labelHeight)))) {
            val dx = maxOf(inkWidth / 2f - (width / 2f - radius), 0f)
            val dy = maxOf(farY - (height / 2f - radius), 0f)
            assertTrue("Ink ${inkWidth}x$farY leaves selected capsule $lens", dx * dx + dy * dy <= radius * radius + .01f)
        }
    }

    @Test fun automaticAndDowngradedMaterialsNeverEnableTheRefractionPilot() {
        assertTrue(ClassyTabBarLayout.usesCompactLiquid(true, ClassyMaterial.Liquid, ClassyMaterial.Liquid))
        assertFalse(ClassyTabBarLayout.usesCompactLiquid(true, ClassyMaterial.Solid, ClassyMaterial.Solid))
        for (sdk in listOf(26, 31, 32, 33, 37)) for (hasBackground in listOf(false, true)) {
            val requested = ClassyMaterialChoice.Auto.requested(hasBackground)
            val effective = ClassyMaterialPolicy.resolve(requested, sdk, hardwareAccelerated = true, powerSave = false)
            assertFalse(ClassyTabBarLayout.usesCompactLiquid(true, requested, effective))
        }
        for (sdk in listOf(26, 31, 32)) {
            val requested = ClassyMaterial.Liquid
            val effective = ClassyMaterialPolicy.resolve(requested, sdk, hardwareAccelerated = true, powerSave = false)
            assertFalse(ClassyTabBarLayout.usesCompactLiquid(true, requested, effective))
        }
    }

    @Test fun compactNarrowPitchFloorsItsPixelBudgetAndKeepsTheNativeLabelScale() {
        val geometry = CompactNavigationGeometry
        with(Density(3f)) {
            val available = 470
            val pitch = geometry.seatPitch(available, 3, this)
            assertEquals(156, pitch.roundToPx())
            assertTrue(pitch.roundToPx() * 3 <= available)
            assertEquals(1f, geometry.labelScale(48f, pitch), .001f)
            assertEquals(144, geometry.shellHeightWithAction.roundToPx() - geometry.seatCrossAxisPad.roundToPx() * 2)
        }
    }

    @Test fun narrowPaintFitsMeasuredBilingualInkWithoutIntrudingOnAnAdjacentSeatWhileHeld() {
        val geometry = CompactNavigationGeometry
        val pitch = 56.dp
        with(Density(3f)) {
            val labels = listOf(IntSize(96, 42), IntSize(144, 42), IntSize(50, 42))
            val lens = checkNotNull(geometry.narrowLens(pitch, geometry.iconSize, geometry.iconLabelGap, labels, this))
            val width = (lens.width.dp + geometry.seatPaintOutset * 2).roundToPx()
            val height = (lens.height.dp + geometry.seatPaintOutset * 2).roundToPx()
            assertEquals(177, width)
            assertEquals(141, height)
            assertInkFits(lens.copy(inkShift = lens.inkShift - .5f / density), 22f, 48f, 14f, 2f, outset = 1f)
            val bar = Size(580f, 156f)
            val rest = Size(width.toFloat(), height.toFloat())
            val fullPress = NavigationPressBudget.Scale(geometry.pressScaleLimit, geometry.pressScaleLimit, 1f)
            for (direction in listOf(-1, 1)) for (selected in labels.indices) {
                val center = bar.width / 2 + direction * (selected - 1) * pitch.roundToPx()
                val scale = ClassyTabBarLayout.boundFloatingPress(fullPress, bar, rest, abs(center - bar.width / 2))
                assertEquals(geometry.pressScaleLimit, scale.x, 0f)
                assertTrue(width * scale.x / 2 + abs(center - bar.width / 2) < bar.width / 2)
                for (other in labels.indices.filter { it != selected }) {
                    val neighborCenter = bar.width / 2 + direction * (other - 1) * pitch.roundToPx()
                    assertTrue(abs(neighborCenter - center) - width * scale.x / 2 - labels[other].width / 2f >= 2f)
                }
            }
            val chinese = List(3) { IntSize(70, 51) }
            val centered = checkNotNull(geometry.narrowLens(pitch, geometry.iconSize, geometry.iconLabelGap, chinese, this))
            assertEquals(0f, centered.inkShift, 0f)
            assertInkFits(centered, 22f, 70f / 3f, 17f, 2f, outset = 1f)
        }
    }

    @Test fun narrowFitDoesNotReplaceNominalWideOrGenuinelyConstrainedGeometry() {
        val geometry = CompactNavigationGeometry
        val density = Density(3f)
        for (pitch in listOf(52.dp, 68.dp)) {
            assertNull(geometry.narrowLens(pitch, geometry.iconSize, geometry.iconLabelGap, listOf(IntSize(144, 42)), density))
        }
        assertNull(geometry.narrowLens(56.dp, geometry.iconSize, geometry.iconLabelGap, listOf(IntSize(167, 53)), density))
    }

    @Test fun twoPixelPartitionUsesExactCutsRatherThanHalfIndexRounding() {
        val geometry = CompactNavigationGeometry
        val seats = checkNotNull(geometry.remainderSeats(338, 3, 56.dp, geometry.shellPad, Density(2f)))
        assertEquals(listOf(112, 114, 112), (0..2).map(seats::width))
        assertEquals(listOf(12, 124, 238), (0..2).map(seats::start))
        assertEquals(362, seats.totalWidth)
        assertEquals(listOf(68f, 181f, 294f), (0..2).map { seats.center(it.toFloat()) })
        assertEquals(listOf(294f, 181f, 68f), (0..2).map { seats.physicalCenter(it.toFloat(), rtl = true) })
        val cuts = listOf(123.75f to 0, 124f to 1, 124.25f to 1, 124.5f to 1,
            237.5f to 1, 237.75f to 1, 238f to 2, 238.25f to 2)
        for (rtl in listOf(false, true)) for ((coordinate, expected) in cuts) {
            val physical = if (rtl) seats.totalWidth - coordinate else coordinate
            val logical = if (rtl) seats.totalWidth - physical else physical
            assertEquals(expected, seats.hit(logical))
            assertEquals(expected, seats.hit(seats.center(seats.position(logical))))
        }
        assertEquals(0, seats.hit(0f))
        assertEquals(2, seats.hit(seats.totalWidth.toFloat()))
        for (available in listOf(335, 336, 337, 339, 340, 410)) {
            assertNull(geometry.remainderSeats(available, 3, 56.dp, geometry.shellPad, Density(2f)))
        }
        assertNull(geometry.remainderSeats(506, 3, 56.dp, geometry.shellPad, Density(3f)))
        assertNull(geometry.remainderSeats(338, 4, 56.dp, geometry.shellPad, Density(2f)))
        assertNull(geometry.remainderSeats(410, 3, 68.dp, geometry.shellPad, Density(2f)))
    }

    @Test fun twoPixelPartitionFitsMeasuredEnglishInkAtFullPressWithoutWeakeningTheGuard() {
        val geometry = CompactNavigationGeometry
        with(Density(2f, 1.3f)) {
            val labels = listOf(IntSize(63, 28), IntSize(95, 28), IntSize(32, 28))
            val seats = checkNotNull(geometry.remainderSeats(338, 3, 56.dp, geometry.shellPad, this))
            assertNull(geometry.narrowLens(56.dp, geometry.iconSize, geometry.iconLabelGap, labels, this))
            val lens = checkNotNull(geometry.narrowLens(56.dp, geometry.iconSize, geometry.iconLabelGap, labels, this, seats))
            val width = (lens.width.dp + geometry.seatPaintOutset * 2).roundToPx()
            val height = (lens.height.dp + geometry.seatPaintOutset * 2).roundToPx()
            assertEquals(118, width)
            assertEquals(94, height)
            assertEquals(1f, geometry.labelScale(47.5f, 56.dp), 0f)
            assertTrue(seats.pitch - width * geometry.pressScaleLimit / 2f - 48f > 1.5f)
            val bar = Size(seats.totalWidth.toFloat(), 104f)
            val rest = Size(width.toFloat(), height.toFloat())
            val fullPress = NavigationPressBudget.Scale(geometry.pressScaleLimit, geometry.pressScaleLimit, 1f)
            for (rtl in listOf(false, true)) for (index in 0..2) {
                val center = seats.physicalCenter(index.toFloat(), rtl)
                val scale = ClassyTabBarLayout.boundFloatingPress(fullPress, bar, rest, abs(center - bar.width / 2))
                assertEquals(geometry.pressScaleLimit, scale.x, 0f)
                assertTrue(height * scale.y / 2f < 52f)
                assertTrue(center - (width - height) * scale.x / 2f > 52f)
                assertTrue(center + (width - height) * scale.x / 2f < seats.totalWidth - 52f)
            }
        }
    }

    @Test fun selectedGlyphScaleStaysWithinTheExpandedOuterCapsule() {
        for (width in listOf(194f, 260f, 300f, 360f)) for (fraction in listOf(0f, .25f, if (width == 194f) .32f else .33f)) {
            val bar = Size(width, 68f)
            val lens = Size(if (width == 194f) 58f else 72f, 52f)
            val requested = NavigationPressBudget.scale(1f, 0f, vertical = false, reduced = false)
            val offset = width * fraction
            val bounded = ClassyTabBarLayout.boundFloatingPress(requested, bar, lens, offset)
            val axes = NavigationPressBudget.barAxes(bounded.bar, bar.width, bar.height)
            val radius = lens.minDimension / 2f
            val horizontalExtent = (lens.width / 2f - radius) * bounded.x +
                radius * maxOf(bounded.x, bounded.y)
            assertTrue(offset + horizontalExtent <= bar.width * axes.x / 2f + .001f)
            assertTrue(radius * maxOf(bounded.x, bounded.y) <= bar.height * axes.y / 2f + .001f)
            assertTrue(bounded.x <= requested.x && bounded.y <= requested.y)
        }
    }
}
