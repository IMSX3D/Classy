package com.imsx3d.classy.ui.classy.glass

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.ClassyTabBarStyle
import com.imsx3d.classy.ui.classy.photoNavigationShellShape
import com.kyant.backdrop.Backdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CompactLiquidNavigationPolicyTest {
    private val policy = CompactLiquidNavigationPolicy
    private val photo = CompactLiquidNavigationPilot.Photo
    private val floating = ClassyTabBarStyle.Floating
    private val viewport = IntSize(1080, 2160)

    @Test fun requestIsExplicitDebugOnlyAndNeverAppliesToRail() {
        assertNull(policy.requested(false, photo, floating))
        assertNull(policy.requested(true, null, floating))
        assertNull(policy.requested(true, photo, ClassyTabBarStyle.Vertical))
        assertEquals(ClassyMaterial.Liquid, policy.requested(true, photo, floating))
        assertEquals(ClassyMaterial.Liquid, policy.requested(true, CompactLiquidNavigationPilot.Neutral, floating))
        assertEquals(ClassyMaterial.Solid, ClassyMaterialChoice.Auto.requested(hasBackground = false))
        assertEquals(ClassyMaterial.Frosted, ClassyMaterialChoice.Auto.requested(hasBackground = true))
    }

    @Test fun onlySupportedEffectiveLiquidWithAnEligibleSourceCanReadAViewport() {
        val requested = requireNotNull(policy.requested(true, photo, floating))
        val supported = ClassyMaterialPolicy.resolve(requested, 36, hardwareAccelerated = true, powerSave = false)
        assertTrue(policy.canCapture(photo, ClassyMaterial.Liquid, supported, true, 301, viewport))
        assertFalse(policy.canCapture(photo, ClassyMaterial.Liquid, supported, false, 760, viewport))
        assertFalse(policy.canCapture(photo, ClassyMaterial.Liquid, supported, true, 300, viewport))
        assertFalse(policy.canCapture(photo, ClassyMaterial.Liquid, supported, true, 760, IntSize.Zero))
        assertFalse(policy.canCapture(CompactLiquidNavigationPilot.Neutral, ClassyMaterial.Liquid,
            supported, true, 760, viewport))
        for (fallback in listOf(
            ClassyMaterialPolicy.resolve(requested, 32, hardwareAccelerated = true, powerSave = false),
            ClassyMaterialPolicy.resolve(requested, 36, hardwareAccelerated = false, powerSave = false),
            ClassyMaterialPolicy.resolve(requested, 36, hardwareAccelerated = true, powerSave = true),
            ClassyMaterialPolicy.resolve(requested, 36, hardwareAccelerated = true, powerSave = false, reduceTransparency = true),
        )) assertFalse(policy.canCapture(photo, ClassyMaterial.Liquid, fallback, true, 760, viewport))
        assertTrue(policy.canCapture(null, ClassyMaterial.Liquid, supported, true, 760, viewport))
        assertFalse(policy.canCapture(null, ClassyMaterial.Frosted, supported, true, 760, viewport))
        assertFalse(policy.canCapture(null, ClassyMaterial.Solid, supported, true, 760, viewport))
    }

    @Test fun photoMetadataSurvivesCoverageLossButLateFramesCannotReviveAnOldEpoch() {
        val capture = CompactLiquidPhotoCapture(viewport)
        val previous = Any()
        val incoming = Any()
        val darkSurfaces = listOf(Color.Black)
        val lightSurfaces = listOf(Color.White)
        val backdrop = object : Backdrop {
            override val isCoordinatesDependent = true
            override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?,
                layerBlock: (GraphicsLayerScope.() -> Unit)?) = Unit
        }
        val bounds = Rect(0f, 0f, 1080f, 2160f)
        val shell = Rect(50f, 1900f, 1030f, 2110f)
        val clippedShell = Rect(50f, 1900f, 1030f, 2150f)
        val guard = 24f

        capture.publish(previous, backdrop, bounds)
        assertFalse(capture.isPrepared(previous))
        assertNull(capture.backdropFor(shell, guard))
        capture.prepare(previous, darkSurfaces)
        assertEquals(darkSurfaces, capture.sourceSurfaces())
        assertFalse(capture.isPublished(previous))
        assertNull(capture.backdropFor(shell, guard))

        capture.publish(previous, backdrop, bounds)
        assertTrue(capture.isPublished(previous))
        capture.prepare(previous, lightSurfaces)
        assertTrue(capture.isPublished(previous))
        assertEquals(lightSurfaces, capture.sourceSurfaces())
        capture.prepare(previous, darkSurfaces)
        assertSame(backdrop, capture.backdropFor(shell, guard))
        assertNull(capture.backdropFor(clippedShell, guard))
        capture.clearFrame(previous)
        assertTrue(capture.isPrepared(previous))
        assertFalse(capture.isPublished(previous))
        assertEquals(darkSurfaces, capture.sourceSurfaces())
        assertNull(capture.backdropFor(shell, guard))

        capture.prepare(incoming, lightSurfaces)
        capture.publish(previous, backdrop, bounds)
        capture.clear(previous)
        assertEquals(lightSurfaces, capture.sourceSurfaces())
        assertFalse(capture.isPublished(previous))
        assertFalse(capture.isPublished(incoming))
        assertNull(capture.backdropFor(shell, guard))
        capture.publish(incoming, backdrop, bounds)
        assertSame(backdrop, capture.backdropFor(shell, guard))
        capture.clear(incoming)
        capture.publish(incoming, backdrop, bounds)
        assertNull(capture.sourceSurfaces())
        assertNull(capture.backdropFor(shell, guard))
    }

    @Test fun preparedReferenceUsesLocalPhotoPixelsWithoutReusingAnOlderSource() {
        val capture = CompactLiquidPhotoCapture(viewport)
        val previous = Any()
        val replacementWaiting = Any()
        val replacement = Any()
        val bounds = Rect(20f, 100f, 420f, 600f)
        val bar = Rect(44f, 500f, 204f, 550f)
        val add = Rect(280f, 500f, 370f, 550f)
        val clipped = Rect(390f, 500f, 430f, 550f)
        val purple = Color(0xFF5247D2)
        val warm = Color(0xFFBD4928)
        val source = CompactPhotoReference(IntArray(16) { index ->
            (if (index % 4 < 2) purple else warm).toArgb()
        }, 4, 4, bounds)
        assertNull(capture.referenceFor(bar))
        capture.prepare(previous, policy.endpointColors, source)
        assertEquals(purple.toArgb(), capture.referenceFor(bar)?.toArgb())
        assertEquals(warm.toArgb(), capture.referenceFor(add)?.toArgb())
        assertNull(capture.referenceFor(clipped))
        assertNull(capture.referenceFor(Rect.Zero))
        assertNull(capture.backdropFor(bar, 0f))

        capture.prepare(replacementWaiting, policy.endpointColors)
        assertFalse(capture.isPrepared(previous))
        assertNull(capture.referenceFor(bar))
        capture.prepare(replacement, policy.endpointColors,
            CompactPhotoReference(IntArray(4) { warm.toArgb() }, 2, 2, bounds))
        capture.clear(previous)
        capture.clear(replacementWaiting)
        assertEquals(warm.toArgb(), capture.referenceFor(bar)?.toArgb())
        capture.clear(replacement)
        assertNull(capture.referenceFor(bar))
    }

    @Test fun appearanceWaitsForSameSourceFrameAndGuardedReferenceBeforeChoosingPolarity() {
        val capture = CompactLiquidPhotoCapture(viewport)
        val bounds = Rect(0f, 0f, 480f, 640f)
        val shell = Rect(80f, 500f, 360f, 550f)
        val guard = 24f
        val brightToken = Any()
        val pendingToken = Any()
        val darkToken = Any()
        val backdrop = object : Backdrop {
            override val isCoordinatesDependent = true
            override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?,
                layerBlock: (GraphicsLayerScope.() -> Unit)?) = Unit
        }
        fun reference(color: Color, placement: Rect = bounds) =
            CompactPhotoReference(IntArray(4) { color.toArgb() }, 2, 2, placement)
        val bright = Color(0xFFD9D8EF)
        val dark = Color(0xFF1F2345)
        val spec = ClassyGlassTokens.spec(ClassyMaterial.Liquid, GlassThickness.Medium, false, .5f)
        val neutral = Color(0xFFF2F2F4)
        fun idleInk(): Color {
            val appearance = capture.frameFor(shell, guard)?.let { frame ->
                if (frame.bright) CompactPhotoAppearance.resolveBright(spec, .5f, frame.surfaces)
                else CompactPhotoAppearance.resolve(spec, .5f, frame.surfaces)
            }
            return policy.idleTabInk(neutral, appearance?.shell?.surfaces)
        }

        capture.prepare(brightToken, policy.endpointColors, reference(bright))
        assertNull(capture.frameFor(shell, guard))
        assertEquals(Color.Black, idleInk())
        capture.publish(brightToken, backdrop, bounds)
        val brightFrame = checkNotNull(capture.frameFor(shell, guard))
        assertTrue(brightFrame.bright)
        assertSame(backdrop, brightFrame.backdrop)
        assertEquals(bright.toArgb(), brightFrame.reference.toArgb())
        assertEquals(Color.Black, idleInk())
        capture.clearFrame(brightToken)
        assertEquals(Color.Black, idleInk())

        capture.prepare(pendingToken, policy.endpointColors, reference(dark, shell))
        capture.publish(pendingToken, backdrop, bounds)
        assertNull(capture.frameFor(shell, guard))
        capture.prepare(darkToken, policy.endpointColors, reference(dark))
        capture.publish(brightToken, backdrop, bounds)
        assertNull(capture.frameFor(shell, guard))
        capture.publish(darkToken, backdrop, shell)
        assertNull(capture.frameFor(shell, guard))
        capture.publish(darkToken, backdrop, bounds)
        assertFalse(checkNotNull(capture.frameFor(shell, guard)).bright)
        assertEquals(Color.White, idleInk())
    }

    @Test fun sourceMustCoverTheEntireShellAndDisplacementGuard() {
        val source = Rect(0f, 0f, 1080f, 2160f)
        assertTrue(policy.covers(source, Rect(54f, 1840f, 930f, 2040f), 24f))
        assertFalse(policy.covers(source, Rect(54f, 1840f, 930f, 2140f), 24f))
        assertFalse(policy.covers(source, Rect(14f, 1840f, 890f, 2020f), 24f))
        assertFalse(policy.covers(Rect.Zero, Rect(54f, 1840f, 930f, 2040f), 24f))
        assertFalse(policy.covers(source, Rect.Zero, 24f))
    }

    @Test fun standalonePhotoRequiresCoverageOfTheTallerBottomAlignedCapsuleAtItsMeasuredWidth() {
        val observed = Rect(83f, 228f, 277f, 280f)
        val envelope = policy.photoEnvelope(observed, observed.width, 56f)
        assertEquals(Rect(83f, 224f, 277f, 280f), envelope)
        assertTrue(policy.covers(Rect(0f, 0f, 360f, 300f), envelope, 8f))
        assertFalse(policy.covers(Rect(0f, 218f, 360f, 300f), envelope, 8f))
    }

    @Test fun lightSelectedIconAndLabelTakeOnlyTheirRequiredSameHueReduction() {
        val base = ClassyGlassTokens.spec(ClassyMaterial.Liquid, GlassThickness.Medium, false)
        val sources = policy.sourceSurfaces(Color(0xFFF9F9FC), .18f, 0f)
        val reference = Color(0xFF4BA0F8)
        for (tint in listOf(0f, .17f, .5f, .63f, 1f)) {
            val shell = policy.photoShell(base, false, tint, sources).surfaces
            val seat = policy.photoSeat(false, tint, shell)
            val label = policy.photoSelectedInk(false, seat, shell, 4.5f)
            val icon = policy.photoSelectedInk(false, seat, shell, 3f, label)
            assertTrue(icon.red > label.red)
            for ((ink, required) in listOf(label to 4.5f, icon to 3f)) {
                val scale = ink.blue / reference.blue
                assertEquals(reference.red * scale, ink.red, 1f / 255f)
                assertEquals(reference.green * scale, ink.green, 1f / 255f)
                if (ink != reference) {
                    val brighterScale = (scale + .01f).coerceAtMost(1f)
                    val brighter = Color(reference.red * brighterScale, reference.green * brighterScale,
                        reference.blue * brighterScale)
                    val pressedSeat = policy.seatFeedback(if (ink == icon) label else brighter, seat, 1f)
                    assertTrue(shell.any { surface ->
                        GlassForegroundPolicy.contrast(brighter, seat.compositeOver(surface)) < required + .15f ||
                            GlassForegroundPolicy.contrast(brighter, pressedSeat.compositeOver(surface)) < required + .15f
                    })
                }
            }
        }
    }

    @Test fun idleAndSelectedInkStayLegibleOnComposedAtRestAndPressedColors() {
        for (dark in listOf(false, true)) {
            val base = ClassyGlassTokens.spec(ClassyMaterial.Liquid, GlassThickness.Medium, dark)
            val matte = if (dark) Color(0xFF17171A) else Color(0xFFF9F9FC)
            val sources = listOf(policy.endpointColors, policy.sourceSurfaces(matte, .18f, 0f),
                policy.sourceSurfaces(matte, .18f, 1f))
            for (source in sources) for (step in 0..100) {
                val tint = step / 100f
                val shell = policy.photoShell(base, dark, tint, source).surfaces
                val idle = GlassForegroundPolicy.primary(shell)
                val seat = policy.photoSeat(dark, tint, shell)
                val label = policy.photoSelectedInk(dark, seat, shell, 4.5f)
                val icon = policy.photoSelectedInk(dark, seat, shell, 3f, label)
                assertEquals(if (dark) Color.White else Color.Black, idle)
                if (dark) {
                    for (ink in listOf(label, icon)) {
                        assertBlueHue(ink)
                        assertTrue(ink.blue - ink.red >= .44f)
                    }
                    assertTrue(label.green >= icon.green)
                } else if (source == sources[1]) {
                    assertBlueHue(label)
                    assertBlueHue(icon)
                }
                assertTrue(seat.alpha < 1f)
                assertTrue(shell.all { GlassForegroundPolicy.contrast(idle, it) >= 4.75f })
                for (press in listOf(0f, .5f, 1f)) {
                    val pressedSeat = policy.seatFeedback(label, seat, press)
                    assertTrue(shell.all { GlassForegroundPolicy.contrast(label, pressedSeat.compositeOver(it)) >= 4.5f })
                    assertTrue(shell.all { GlassForegroundPolicy.contrast(icon, pressedSeat.compositeOver(it)) >= 3f })
                }
            }
        }
    }

    @Test fun photoChromaKeepsNeutralCoatingAndUncoveredEdgesUnchanged() {
        for (dark in listOf(false, true)) {
            for (step in 0..100) {
                val finish = finish(dark, step / 100f, policy.endpointColors)
                for (value in listOf(0f, .11f, .25f, .5f, .75f, .92f, 1f)) {
                    val neutral = Color(value, value, (value + .04f).coerceAtMost(1f))
                    assertEquals(finish.coat.compositeOver(neutral), finish.chroma.apply(neutral))
                }
                for (alpha in listOf(0f, .5f, .97f)) {
                    val edge = Color(0xFFEB993E).copy(alpha = alpha)
                    assertEquals(finish.coat.compositeOver(edge), finish.chroma.apply(edge))
                }
            }
        }
    }

    @Test fun nearOpaqueCoverageLiftsSmoothlyWithoutChangingAlphaOrLosingContrast() {
        val sources = listOf(Color(0xFFEB993E), Color(0xFF8756B6))
        for (dark in listOf(false, true)) {
            for (step in 0..100) {
                val finish = finish(dark, step / 100f, policy.endpointColors)
                for (source in sources) {
                    var previousLift = 0f
                    for (coverage in 249..255) {
                        val input = source.copy(alpha = coverage / 255f)
                        val baseline = finish.coat.compositeOver(input)
                        val output = finish.chroma.apply(input)
                        assertEquals("Coverage must not increase", baseline.alpha, output.alpha, 1f / 255f)
                        for (underlay in policy.endpointColors) {
                            val shell = output.compositeOver(underlay)
                            assertTrue(GlassForegroundPolicy.contrast(finish.idle, shell) >= 4.5f)
                            for (press in listOf(0f, .5f, 1f)) {
                                val seat = policy.seatFeedback(finish.label, finish.seat, press).compositeOver(shell)
                                assertTrue(GlassForegroundPolicy.contrast(finish.label, seat) >= 4.5f)
                                assertTrue(GlassForegroundPolicy.contrast(finish.icon, seat) >= 3f)
                            }
                        }
                        val lift = maxOf(output.red - baseline.red, output.green - baseline.green, output.blue - baseline.blue)
                        assertTrue("Coverage $coverage turned lift into a hard step: $previousLift -> $lift",
                            kotlin.math.abs(lift - previousLift) < .09f)
                        if (dark && step == 50 && coverage == 254)
                            assertTrue("Near-opaque input should still visibly grade: $lift", lift >= 6f / 255f)
                        previousLift = lift
                    }
                }
            }
        }
    }

    @Test fun darkWholeShellKeepsInkLegibleWithoutGlyphProtection() {
        val finish = finish(true, .5f, policy.endpointColors)
        for (source in listOf(Color(0xFFFFF9DD), Color(0xFFFBA158), Color(0xFFE1F9BD), Color(0xFFDCEAFF), Color.White)) {
            val surface = finish.chroma.apply(source)
            assertTrue("White ink on $surface", GlassForegroundPolicy.contrast(finish.idle, surface) >= 4.5f)
            for (press in listOf(0f, .5f, 1f)) {
                val seat = policy.seatFeedback(finish.label, finish.seat, press).compositeOver(surface)
                assertTrue("Blue label on $seat", GlassForegroundPolicy.contrast(finish.label, seat) >= 4.5f)
                assertTrue("Blue icon on $seat", GlassForegroundPolicy.contrast(finish.icon, seat) >= 3f)
            }
        }
    }

    @Test fun darkContrastCeilingPreservesAlphaAtTheCoverageShoulder() {
        val bright = Color(0xFFFF9527)
        val finish = finish(true, .5f, policy.endpointColors)
        var previous: Color? = null
        for (level in 244..255) {
            val source = bright.copy(alpha = level / 255f)
            val coated = finish.coat.compositeOver(source)
            val graded = finish.chroma.apply(source)
            assertEquals(coated.alpha, graded.alpha, 1f / 255f)
            if (level <= 248) assertEquals(coated, graded)
            previous?.let { before -> assertTrue("Coverage step $level: $before -> $graded", rgbDistance(before, graded) <= .09f) }
            val worstUnderlay = graded.compositeOver(Color.White)
            assertTrue(GlassForegroundPolicy.contrast(finish.idle, worstUnderlay) >= 4.5f)
            val pressed = policy.seatFeedback(finish.label, finish.seat, 1f).compositeOver(worstUnderlay)
            assertTrue(GlassForegroundPolicy.contrast(finish.label, pressed) >= 4.5f)
            previous = graded
        }
    }

    private fun rgbDistance(first: Color, second: Color) = maxOf(kotlin.math.abs(first.red - second.red),
        kotlin.math.abs(first.green - second.green), kotlin.math.abs(first.blue - second.blue))

    private fun hueShare(color: Color): Float {
        val channels = listOf(color.red, color.green, color.blue).sorted()
        return (channels[1] - channels[0]) / (channels[2] - channels[0])
    }

    private fun assertBlueHue(ink: Color) {
        assertTrue("Expected Arcade blue hue: $ink", ink.blue > ink.green && ink.green > ink.red)
        assertEquals(hueShare(Color(0xFF4BA0F8)), hueShare(ink), .012f)
    }

    @Test fun photoChromaRespectsInkAcrossTheRgbCubeAndTintRange() {
        val values = listOf(0, 43, 85, 128, 170, 212, 255)
        val grid = values.flatMap { red -> values.flatMap { green -> values.map { blue -> Color(red, green, blue) } } }
        for (dark in listOf(false, true)) {
            val matte = if (dark) Color(0xFF17171A) else Color(0xFFF9F9FC)
            for ((visibility, vignette) in listOf(1f to 0f, .18f to 0f, .18f to 1f)) {
                val input = policy.sourceSurfaces(matte, visibility, vignette)
                val coat = matte.copy(alpha = 1f - visibility)
                val source = grid.flatMap { pixel ->
                    val composed = coat.compositeOver(pixel)
                    if (vignette == 0f) listOf(composed) else listOf(composed, Color.Black.copy(alpha = .6f).compositeOver(composed))
                }
                var previous: List<Color>? = null
                var previousSelected: List<List<Color>>? = null
                var previousFills = emptyList<Color>()
                for (step in 0..100) {
                    val finish = finish(dark, step / 100f, input)
                    val fills = listOf(0f, .5f, 1f).map { policy.seatFeedback(finish.label, finish.seat, it) }
                    val graded = source.map(finish.chroma::apply)
                    previous?.forEachIndexed { index, prior ->
                        fun checkContinuity(before: Color, after: Color) {
                            val distance = maxOf(kotlin.math.abs(before.red - after.red),
                                kotlin.math.abs(before.green - after.green), kotlin.math.abs(before.blue - after.blue))
                            if (distance > 5.01f / 255f) {
                                throw AssertionError("dark=$dark visibility=$visibility vignette=$vignette tint=$step " +
                                    "source=${source[index]} before=$before after=$after delta=$distance")
                            }
                        }
                        checkContinuity(prior, graded[index])
                        for (pressIndex in fills.indices) {
                            checkContinuity(previousFills[pressIndex].compositeOver(prior), fills[pressIndex].compositeOver(graded[index]))
                        }
                    }
                    for (surface in graded) {
                        assertTrue(GlassForegroundPolicy.contrast(finish.idle, surface) >= 4.5f)
                        for (fill in fills) {
                            val selected = fill.compositeOver(surface)
                            assertTrue(GlassForegroundPolicy.contrast(finish.label, selected) >= 4.5f)
                            assertTrue(GlassForegroundPolicy.contrast(finish.icon, selected) >= 3f)
                        }
                    }
                    if (dark) {
                        val transmitted = source.map { pixel -> listOf(0f, .5f, 1f).map { press ->
                            val rendered = finish.chroma.applySelected(pixel, press)
                            assertTrue(GlassForegroundPolicy.contrast(finish.chroma.selectedLabel, rendered) >= 4.5f)
                            assertTrue(GlassForegroundPolicy.contrast(finish.chroma.selectedIcon, rendered) >= 3f)
                            rendered
                        } }
                        previousSelected?.forEachIndexed { index, states ->
                            for ((before, after) in states.zip(transmitted[index])) {
                                assertTrue("selected tint=$step source=${source[index]} $before -> $after",
                                    rgbDistance(before, after) <= 5.01f / 255f)
                            }
                        }
                        previousSelected = transmitted
                    }
                    previous = graded
                    previousFills = fills
                }
            }
        }
    }

    private data class Finish(val coat: Color, val idle: Color, val seat: Color, val label: Color, val icon: Color,
        val chroma: CompactPhotoChroma)

    private fun finish(dark: Boolean, tint: Float, source: List<Color>): Finish {
        val spec = ClassyGlassTokens.spec(ClassyMaterial.Liquid, GlassThickness.Medium, dark)
        val shell = policy.photoShell(spec, dark, tint, source)
        val idle = GlassForegroundPolicy.primary(shell.surfaces)
        val seat = policy.photoSeat(dark, tint, shell.surfaces)
        val label = policy.photoSelectedInk(dark, seat, shell.surfaces, 4.5f)
        val icon = policy.photoSelectedInk(dark, seat, shell.surfaces, 3f, label)
        return Finish(shell.color.copy(alpha = shell.spec.tintAlpha), idle, seat, label, icon,
            CompactPhotoChroma(shell, tint, idle, seat, label, icon))
    }
}
