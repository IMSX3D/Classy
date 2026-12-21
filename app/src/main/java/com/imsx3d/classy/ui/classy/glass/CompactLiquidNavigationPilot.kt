package com.imsx3d.classy.ui.classy.glass

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.imsx3d.classy.ui.classy.CompactNavigationGeometry
import com.imsx3d.classy.ui.classy.ClassyTabBarStyle
import com.kyant.backdrop.Backdrop
import kotlin.math.ceil
import kotlin.math.floor

internal enum class CompactLiquidNavigationPilot { Photo, Neutral }

@Immutable
internal data class CompactLiquidNavigationDebug(
    val pilot: CompactLiquidNavigationPilot,
    val tint: Float,
    val noLens: Boolean,
)

internal val LocalDebugCompactLiquidNavigation = staticCompositionLocalOf<CompactLiquidNavigationDebug?> { null }
internal val LocalCompactLiquidPhotoCapture = compositionLocalOf<CompactLiquidPhotoCapture?> { null }
internal val LocalCompactPhotoFrame = compositionLocalOf<((Rect) -> CompactLiquidPhotoCapture.AppearanceFrame?)?> { null }

@Stable
internal class CompactLiquidPhotoCapture(val viewport: IntSize) {
    private var source by mutableStateOf<Source?>(null)
    private var frame by mutableStateOf<Frame?>(null)

    fun prepare(token: Any, surfaces: List<Color>, reference: CompactPhotoReference? = null) {
        if (source?.token !== token) frame = null
        source = Source(token, surfaces, reference)
    }

    fun publish(token: Any, backdrop: Backdrop, bounds: Rect) {
        if (source?.token === token) frame = if (bounds.isEmpty) null else Frame(token, backdrop, bounds)
    }

    fun clearFrame(token: Any) {
        if (frame?.token === token) frame = null
    }

    fun clear(token: Any) {
        clearFrame(token)
        if (source?.token === token) source = null
    }

    fun backdropFor(shell: Rect, guard: Float): Backdrop? = frame?.takeIf {
        CompactLiquidNavigationPolicy.covers(it.bounds, shell, guard)
    }?.backdrop

    fun sourceSurfaces(): List<Color>? = source?.surfaces

    fun referenceFor(shell: Rect): Color? = source?.reference?.at(shell)

    fun frameFor(shell: Rect, guard: Float): AppearanceFrame? {
        val current = source ?: return null
        val recorded = frame?.takeIf {
            it.token === current.token && CompactLiquidNavigationPolicy.covers(it.bounds, shell, guard)
        } ?: return null
        val reference = current.reference ?: return null
        val footprint = shell.inflate(guard)
        if (!reference.covers(footprint)) return null
        return AppearanceFrame(recorded.backdrop, current.surfaces, reference.isBright(footprint),
            checkNotNull(reference.at(shell)))
    }

    fun isPrepared(token: Any): Boolean = source?.token === token

    fun isPublished(token: Any): Boolean = source?.token === token && frame?.token === token

    data class AppearanceFrame(val backdrop: Backdrop, val surfaces: List<Color>, val bright: Boolean, val reference: Color)

    private data class Source(val token: Any, val surfaces: List<Color>, val reference: CompactPhotoReference?)
    private data class Frame(val token: Any, val backdrop: Backdrop, val bounds: Rect)
}

internal class CompactPhotoReference(
    private val pixels: IntArray,
    private val width: Int,
    private val height: Int,
    private val bounds: Rect,
) {
    fun covers(footprint: Rect): Boolean = width > 0 && height > 0 && pixels.size == width * height &&
        CompactLiquidNavigationPolicy.covers(bounds, footprint, 0f)

    fun isBright(footprint: Rect): Boolean {
        if (!covers(footprint)) return false
        val left = floor((footprint.left - bounds.left) * width / bounds.width).toInt().coerceIn(0, width - 1)
        val top = floor((footprint.top - bounds.top) * height / bounds.height).toInt().coerceIn(0, height - 1)
        val right = ceil((footprint.right - bounds.left) * width / bounds.width).toInt().coerceIn(left + 1, width)
        val bottom = ceil((footprint.bottom - bounds.top) * height / bounds.height).toInt().coerceIn(top + 1, height)
        for (row in top until bottom) for (column in left until right) {
            if (Color(pixels[row * width + column]).luminance() < .46f) return false
        }
        return true
    }

    fun at(shell: Rect): Color? {
        if (!covers(shell)) return null
        var red = 0
        var green = 0
        var blue = 0
        for (row in 0 until Rows) for (column in 0 until Columns) {
            val x = shell.left + (column + .5f) * shell.width / Columns
            val y = shell.top + (row + .5f) * shell.height / Rows
            val rasterX = ((x - bounds.left) * width / bounds.width).toInt().coerceIn(0, width - 1)
            val rasterY = ((y - bounds.top) * height / bounds.height).toInt().coerceIn(0, height - 1)
            val pixel = pixels[rasterY * width + rasterX]
            red += (pixel ushr 16) and 0xFF
            green += (pixel ushr 8) and 0xFF
            blue += pixel and 0xFF
        }
        val scale = 255f * Rows * Columns
        return Color(red / scale, green / scale, blue / scale)
    }

    private companion object {
        const val Rows = 3
        const val Columns = 5
    }
}

internal object CompactLiquidNavigationPolicy {
    const val DEFAULT_TINT = .5f
    val shellHeight get() = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.shellHeightWithAction
    val standaloneShellHeight get() = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.shellHeightWithoutAction
    val seatFitInset get() = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.seatFitInset
    val iconSize get() = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.iconSize
    val labelSize get() = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.labelSize
    val labelHeight get() = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.labelHeight
    val iconLabelGap get() = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.iconLabelGap
    val seatPaintOutset get() = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry.seatPaintOutset
    private val darkQuietSource = Color(0xFF1C1C1D)
    private val lightQuietSource = Color(0xFFECECEC)
    private val darkQuietClearShell = Color(0xFF27272A)
    private val darkQuietDefaultShell = Color(0xFF3A3A3D)
    private val darkQuietTintedShell = Color(0xFF2E2E2F)
    private val lightQuietShell = Color(0xFFE8E8EA)
    private val lightQuietTintedShell = Color(0xFFF5F5F6)
    private val lightSeat = Color(0xFFD8D8DE)
    private val darkSeat = Color(0xFF0E0E0F)
    private val photoBlue = Color(0xFF4BA0F8)
    private const val DarkLabelLightening = .32f
    const val DarkShellInkContrast = 4.60f
    const val DarkSeatLabelContrast = 4.57f
    const val DarkSeatIconContrast = 3.07f
    val endpointColors = listOf(Color.Black, Color.White)
    private const val TransmittedSeatLuminance = .124f
    private val transmittedLabelLift = liftForDarkSeat(DarkSeatLabelContrast)
    private val transmittedIconLift = liftForDarkSeat(DarkSeatIconContrast)

    fun liveShellSurfaces(coat: Color, alpha: Float): List<Color> =
        endpointColors.map { coat.copy(alpha = alpha).compositeOver(it) }

    fun idleTabInk(carrier: Color, sampledSurfaces: List<Color>? = null): Color =
        if (sampledSurfaces == null) GlassForegroundPolicy.primary(carrier)
        else GlassForegroundPolicy.primary(sampledSurfaces)

    fun seatPaintSize(fitted: DpSize) = DpSize(
        fitted.width + seatPaintOutset * 2, fitted.height + seatPaintOutset * 2,
    )

    fun labelOffset(shellHeight: Dp) = 0.dp

    fun requested(debug: Boolean, pilot: CompactLiquidNavigationPilot?, style: ClassyTabBarStyle): ClassyMaterial? =
        ClassyMaterial.Liquid.takeIf { debug && pilot != null && style == ClassyTabBarStyle.Floating }

    fun canCapture(pilot: CompactLiquidNavigationPilot?, requested: ClassyMaterial, effective: ClassyMaterial?,
        sourceEligible: Boolean, heightDp: Int, viewport: IntSize): Boolean =
        (pilot == CompactLiquidNavigationPilot.Photo || (pilot == null && requested == ClassyMaterial.Liquid)) &&
        effective == ClassyMaterial.Liquid && sourceEligible && heightDp > 300 && viewport.width > 0 && viewport.height > 0

    fun covers(photo: Rect, shell: Rect, guard: Float): Boolean = !shell.isEmpty && !photo.isEmpty &&
        photo.left <= shell.left - guard && photo.top <= shell.top - guard &&
        photo.right >= shell.right + guard && photo.bottom >= shell.bottom + guard

    fun normalizedTint(tint: Float): Float = if (tint.isFinite()) tint.coerceIn(0f, 1f) else DEFAULT_TINT

    fun tintForClarity(clarity: Float): Float = normalizedTint(1f - clarity)

    fun photoEnvelope(observed: Rect, width: Float, height: Float): Rect =
        Rect(observed.center.x - width / 2f, minOf(observed.top, observed.bottom - height),
            observed.center.x + width / 2f, observed.bottom)

    fun sourceSurfaces(matte: Color, visibility: Float, vignette: Float): List<Color> {
        if (matte.alpha < 1f || !visibility.isFinite() || !vignette.isFinite()) return endpointColors
        val overlay = matte.copy(alpha = 1f - visibility.coerceIn(0f, 1f))
        val edgeShade = endpointColors.first().copy(alpha = vignette.coerceIn(0f, 1f) * .6f)
        return listOf(edgeShade.compositeOver(overlay.compositeOver(endpointColors.first())),
            overlay.compositeOver(endpointColors.last()))
    }

    private fun contrastFloor(desired: Float, passes: (Float) -> Boolean): Float {
        if (passes(desired)) return desired
        var low = desired
        var high = 1f
        repeat(16) {
            val middle = (low + high) / 2f
            if (passes(middle)) high = middle else low = middle
        }
        return high
    }

    data class PhotoShell(val spec: GlassSpec, val color: Color, val surfaces: List<Color>, val sourceSpan: Float)

    private fun shellColor(dark: Boolean, fraction: Float, alpha: Float): Color {
        val source = if (dark) darkQuietSource else lightQuietSource
        val early = dark && fraction <= DEFAULT_TINT
        val start = when {
            early -> darkQuietClearShell
            dark -> darkQuietDefaultShell
            else -> lightQuietShell
        }
        val end = when {
            early -> darkQuietDefaultShell
            dark -> darkQuietTintedShell
            else -> lightQuietTintedShell
        }
        val local = when {
            early -> 2f * fraction
            dark -> 2f * fraction - 1f
            else -> fraction
        }
        val tone = if (dark) local * local * (3f - 2f * local) else local
        fun channel(clear: Float, tinted: Float, neutral: Float): Float =
            ((clear + (tinted - clear) * tone - neutral * (1f - alpha)) / alpha).coerceIn(0f, 1f)
        return Color(channel(start.red, end.red, source.red), channel(start.green, end.green, source.green),
            channel(start.blue, end.blue, source.blue))
    }

    fun darkPhotoLocalCoat(tint: Float): Color {
        val fraction = normalizedTint(tint)
        val alpha = .20f + (.69f - .20f) * fraction
        return shellColor(dark = true, fraction, alpha).copy(alpha = alpha)
    }

    fun opaquePhotoCarrier(shell: PhotoShell): Color =
        shell.color.copy(alpha = shell.spec.tintAlpha).compositeOver(darkQuietSource)

    fun photoShell(spec: GlassSpec, dark: Boolean, tint: Float, sourceSurfaces: List<Color>): PhotoShell {
        val idle = if (dark) endpointColors.last() else endpointColors.first()
        val fraction = normalizedTint(tint)
        val clear = contrastFloor(if (dark) .20f else .18f) { candidate ->
            val overlay = shellColor(dark, if (dark) DEFAULT_TINT else 0f, candidate).copy(alpha = candidate)
            sourceSurfaces.all { GlassForegroundPolicy.contrast(idle, overlay.compositeOver(it)) >= 4.8f }
        }
        val tinted = maxOf(clear + .10f, if (dark) .69f else .59f).coerceAtMost(1f)
        val alpha = clear + (tinted - clear) * fraction
        val color = shellColor(dark, fraction, alpha)
        val overlay = color.copy(alpha = alpha)
        return PhotoShell(spec.copy(
            blur = minOf(spec.blur, 2.dp),
            refractionHeight = minOf(spec.refractionHeight, 6.dp),
            refractionAmount = minOf(spec.refractionAmount, 8.dp),
            tintAlpha = alpha,
            dimAlpha = 0f,
            highlightWidth = .5.dp,
            highlightAlpha = if (dark) .10f else .08f,
            innerShadowRadius = 0.dp,
            innerShadowAlpha = 0f,
            whiteFogAlpha = 0f,
            vibrancy = false,
        ), color, sourceSurfaces.map { overlay.compositeOver(it) },
            sourceSurfaces.maxOf(Color::red) - sourceSurfaces.minOf(Color::red))
    }

    fun photoSeat(dark: Boolean, tint: Float, shellSurfaces: List<Color>): Color {
        val fraction = normalizedTint(tint)
        if (!dark) return lightSeat.copy(alpha = .23f + .16f * fraction)
        val standard = .17f + .21f * fraction
        val brightRoom = chromaticSeatRoom(shellSurfaces)
        val requested = standard + (.397f - standard) * brightRoom
        val tone = 1f - brightRoom
        val color = Color(darkSeat.red * tone, darkSeat.green * tone, darkSeat.blue * tone)
        val label = blueToward(endpointColors.last(), DarkLabelLightening + .01f * brightRoom)
        val alpha = contrastFloor(requested) { candidate ->
            val fill = color.copy(alpha = candidate)
            shellSurfaces.all { shell ->
                GlassForegroundPolicy.contrast(label, seatFeedback(label, fill, 1f).compositeOver(shell)) >= 4.68f
            }
        }
        return color.copy(alpha = alpha)
    }

    fun seatFeedback(ink: Color, seat: Color, press: Float): Color =
        ink.copy(alpha = .035f * press.coerceIn(0f, 1f)).compositeOver(seat)

    fun transmittedSeatInk(ink: Color, shell: PhotoShell, label: Boolean): Color {
        val sourceRoom = ((shell.sourceSpan - .24f) / .36f).coerceIn(0f, 1f)
        val room = sourceRoom * sourceRoom * (3f - 2f * sourceRoom)
        val limit = blueToward(endpointColors.last(), if (label) transmittedLabelLift else transmittedIconLift)
        return if (room == 0f || ink.luminance() >= limit.luminance()) ink else mixInk(ink, limit, room)
    }

    private fun liftForDarkSeat(contrast: Float): Float {
        val requiredLuminance = contrast * (TransmittedSeatLuminance + .05f) - .05f
        return contrastFloor(0f) { blueToward(endpointColors.last(), it).luminance() >= requiredLuminance }
    }

    private fun chromaticSeatRoom(surfaces: List<Color>): Float {
        val room = ((surfaces.maxOf(Color::luminance) - .05f) / .055f).coerceIn(0f, 1f)
        return room * room * (3f - 2f * room)
    }

    private fun blueToward(neutral: Color, amount: Float): Color = mixInk(photoBlue, neutral, amount)

    private fun mixInk(from: Color, toward: Color, amount: Float): Color = Color(
        from.red + (toward.red - from.red) * amount,
        from.green + (toward.green - from.green) * amount,
        from.blue + (toward.blue - from.blue) * amount,
    )

    fun photoSelectedInk(
        dark: Boolean,
        seat: Color,
        shellSurfaces: List<Color>,
        required: Float,
        feedbackInk: Color? = null,
    ): Color {
        val surfaces = shellSurfaces.map { seat.compositeOver(it) }
        val neutral = if (dark) endpointColors.last() else endpointColors.first()
        val brightRoom = if (dark) chromaticSeatRoom(shellSurfaces) else 0f
        val range = if (dark) DarkLabelLightening + .01f * brightRoom else 1f
        fun passes(ink: Color, minimum: Float): Boolean {
            val pressed = seatFeedback(feedbackInk ?: ink, seat, 1f)
            return surfaces.all { GlassForegroundPolicy.contrast(ink, it) >= minimum } &&
                shellSurfaces.all { GlassForegroundPolicy.contrast(ink, pressed.compositeOver(it)) >= minimum }
        }
        val limit = blueToward(neutral, range)
        val guard = required + .15f
        val minimum = when {
            passes(limit, guard) -> guard
            passes(limit, required) -> required
            else -> return GlassForegroundPolicy.primary(surfaces)
        }
        if (dark && feedbackInk == null) return limit
        val chromaticInkFloor = if (dark && feedbackInk != null) {
            val sharedSeatLimit = (feedbackInk.luminance() + .05f) / DarkSeatLabelContrast
            val requiredLuminance = (DarkSeatIconContrast + .05f) * sharedSeatLimit - .05f
            brightRoom * contrastFloor(0f) {
                blueToward(neutral, range * it).luminance() >= requiredLuminance
            }
        } else 0f
        return blueToward(neutral, range * contrastFloor(chromaticInkFloor) {
            passes(blueToward(neutral, range * it), minimum)
        })
    }
}
