package com.imsx3d.classy.ui.classy.glass

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.theme.TOUCH_FEEDBACK_ALPHA
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.effects.effect
import kotlin.math.pow
import kotlin.math.roundToInt

internal class CompactPhotoAppearance private constructor(
    val shell: CompactLiquidNavigationPolicy.PhotoShell,
    private val tint: Float,
    private val bright: Boolean = false,
) {
    val idleInk = GlassForegroundPolicy.primary(shell.surfaces)

    fun opaqueCarrier(reference: Color? = null): CompactPhotoCarrier {
        val policy = CompactLiquidNavigationPolicy
        val fill = reference?.let { safeOpaqueFill(shellTransfer().apply(it)) } ?: policy.opaquePhotoCarrier(shell)
        val surfaces = listOf(fill)
        val seat = policy.photoSeat(WhiteInkOptics, tint, surfaces)
        val label = policy.photoSelectedInk(WhiteInkOptics, seat, surfaces, policy.DarkSeatLabelContrast)
        return CompactPhotoCarrier(fill, GlassForegroundPolicy.primary(surfaces), seat, label,
            policy.photoSelectedInk(WhiteInkOptics, seat, surfaces, policy.DarkSeatIconContrast, label))
    }

    private fun safeOpaqueFill(candidate: Color): Color {
        val (shade, highlight) = CompactLiquidNavigationPolicy.endpointColors
        fun passes(fill: Color): Boolean = listOf(shade, highlight).all { feedback ->
            val coat = feedback.copy(alpha = TOUCH_FEEDBACK_ALPHA)
            GlassForegroundPolicy.contrast(coat.compositeOver(idleInk), coat.compositeOver(fill)) >=
                CompactLiquidNavigationPolicy.DarkShellInkContrast
        }
        val opaque = candidate.copy(alpha = 1f)
        if (passes(opaque)) return opaque
        var low = 0f
        var high = 1f
        repeat(12) {
            val middle = (low + high) / 2f
            if (passes(shade.copy(alpha = middle).compositeOver(opaque))) high = middle else low = middle
        }
        return shade.copy(alpha = high).compositeOver(opaque)
    }

    fun shellTransfer() = CompactPhotoShellTransfer(shell, tint, idleInk)

    fun tabTransfer(): CompactPhotoChroma {
        val seat = if (bright) Color(0xFFB7B8C2).copy(alpha = .14f + .06f * tint)
            else CompactLiquidNavigationPolicy.photoSeat(WhiteInkOptics, tint, shell.surfaces)
        val label = CompactLiquidNavigationPolicy.photoSelectedInk(!bright, seat, shell.surfaces, 4.5f)
        val icon = CompactLiquidNavigationPolicy.photoSelectedInk(!bright, seat, shell.surfaces, 3f, label)
        return CompactPhotoChroma(shell, tint, idleInk, seat, label, icon)
    }

    companion object {
        private const val WhiteInkOptics = true

        fun resolve(spec: GlassSpec?, tint: Float, source: List<Color>?): CompactPhotoAppearance? {
            if (spec == null || source.isNullOrEmpty()) return null
            val shell = CompactLiquidNavigationPolicy.photoShell(spec, WhiteInkOptics, tint, source)
            return CompactPhotoAppearance(shell, tint)
        }

        fun resolveBright(spec: GlassSpec?, tint: Float, source: List<Color>?): CompactPhotoAppearance? {
            if (spec == null || source.isNullOrEmpty()) return null
            val shell = CompactLiquidNavigationPolicy.photoShell(spec, dark = false, tint, source)
            return CompactPhotoAppearance(shell, CompactLiquidNavigationPolicy.normalizedTint(tint), bright = true)
        }
    }
}

internal data class CompactPhotoCarrier(
    val fill: Color,
    val idleInk: Color,
    val seat: Color,
    val selectedLabel: Color,
    val selectedIcon: Color,
)

internal class CompactPhotoShellTransfer(
    shell: CompactLiquidNavigationPolicy.PhotoShell,
    tint: Float,
    idleInk: Color,
    private val seatGuard: SeatGuard? = null,
) {
    data class SeatGuard(val rest: Color, val pressed: Color, val limit: Float)

    val spec = shell.spec.copy(tintAlpha = 0f)
    private val overlay = shell.color.copy(alpha = shell.spec.tintAlpha)
    private val dark = idleInk == Color.White
    val usesDarkTransfer get() = dark
    private val shellLimit = maxSurfaceLuminance(idleInk, CompactLiquidNavigationPolicy.DarkShellInkContrast)
    private val tintFraction = CompactLiquidNavigationPolicy.normalizedTint(tint)
    private val strength = .33f - .23f * tintFraction
    private val localCoat = CompactLiquidNavigationPolicy.darkPhotoLocalCoat(tintFraction)
    private val coolTransmission = .75f - .30f * tintFraction
    private val warmGain = .19f - .10f * tintFraction
    private val warmLift = .081f - .052f * tintFraction
    private val coverageStart = if (dark) DarkMinimumCoverage else MinimumCoverage
    private var shader: RuntimeShader? = null

    fun applyTo(scope: BackdropEffectScope) {
        if (Build.VERSION.SDK_INT < 33) return
        val runtime = shader ?: RuntimeShader(ShellChromaShader).also {
            bind(it)
            shader = it
        }
        scope.effect(RenderEffect.createRuntimeShaderEffect(runtime, "content").asComposeRenderEffect())
    }

    @RequiresApi(33)
    fun bind(runtime: RuntimeShader) {
        runtime.setPremultipliedColor("coat", overlay)
        runtime.setPremultipliedColor("localCoat", localCoat)
        runtime.setFloatUniform("style", strength, ToneLift, if (dark) 1f else 0f)
        runtime.setFloatUniform("chromaRange", NeutralChroma, if (dark) DarkFullChroma else FullChroma, coverageStart)
        runtime.setFloatUniform("darkTransferStyle", coolTransmission, warmGain, warmLift)
        runtime.setFloatUniform("shellLimit", shellLimit)
    }

    fun apply(source: Color): Color {
        val coverage = smoothRamp(coverageStart, 1f, source.alpha)
        if (coverage <= 0f) return overlay.compositeOver(source)
        val low = minOf(source.red, source.green, source.blue)
        val extent = maxOf(source.red, source.green, source.blue) - low
        val chroma = smoothRamp(NeutralChroma, if (dark) DarkFullChroma else FullChroma, extent)
        if (chroma <= 0f) return overlay.compositeOver(source)
        val residual = (1f - overlay.alpha) * (1f - source.alpha)
        val outputAlpha = 1f - residual
        val rgb = PhotoRgb(source)
        val baseline = (rgb * source.alpha).under(overlay)
        if (!dark) {
            return liftedCoat(rgb, baseline, low, extent, outputAlpha, coverage * chroma).unpremultiplied(outputAlpha)
        }
        val local = rgb.under(localCoat).mix(darkTransfer(rgb, low, extent), chroma) * outputAlpha
        val worstUnderlay = PhotoRgb.gray(residual)
        val shellScale = contrastScale(local, worstUnderlay, shellLimit)
        val scale = seatGuard?.let { guard -> minOf(shellScale,
            contrastScale(local * (1f - guard.rest.alpha), worstUnderlay.under(guard.rest), guard.limit),
            contrastScale(local * (1f - guard.pressed.alpha), worstUnderlay.under(guard.pressed), guard.limit),
        ) } ?: shellScale
        return baseline.mix(local * scale, coverage * chroma).unpremultiplied(outputAlpha)
    }

    private fun liftedCoat(source: PhotoRgb, baseline: PhotoRgb, low: Float, extent: Float, alpha: Float,
        chromaticCoverage: Float): PhotoRgb {
        val gain = strength * chromaticCoverage
        fun increment(value: Float) = gain * (value - low + extent * ToneLift)
        val delta = PhotoRgb(increment(source.red), increment(source.green), increment(source.blue))
        fun room(base: Float, add: Float) = (alpha - base).coerceAtLeast(0f) / add.coerceAtLeast(.000001f)
        val gamut = minOf(1f, room(baseline.red, delta.red), room(baseline.green, delta.green), room(baseline.blue, delta.blue))
        return baseline + delta * gamut
    }

    private fun darkTransfer(source: PhotoRgb, low: Float, extent: Float): PhotoRgb {
        val light = source.luminance()
        val warmth = smoothRamp(0f, .88f, (source.red - source.blue) / extent.coerceAtLeast(.000001f))
        val warmthRoom = smoothRamp(.025f, .085f, light) * (1f - smoothRamp(.18f, .45f, light))
        val coolHighlight = smoothRamp(.095f, .22f, light)
        val saturatedShadow = smoothRamp(.33f, .56f, extent) * (1f - coolHighlight)
        val coolFloor = mix(low * (.965f - .10f * saturatedShadow), low, coolHighlight)
        val warmFloor = low + warmLift * warmthRoom
        val floor = mix(coolFloor, warmFloor, warmth).coerceAtMost(1f)
        val coolScale = mix(coolTransmission, 1f, coolHighlight) - .13f * saturatedShadow
        val span = minOf(mix(coolScale, 1f + warmGain * warmthRoom, warmth), (1f - floor) / extent.coerceAtLeast(.000001f))
        return PhotoRgb.gray(floor) + (source - PhotoRgb.gray(low)) * span
    }
}

internal class CompactPhotoChroma(
    shell: CompactLiquidNavigationPolicy.PhotoShell,
    tint: Float,
    idleInk: Color,
    private val seat: Color,
    labelInk: Color,
    iconInk: Color,
) {
    private val pressedSeat = CompactLiquidNavigationPolicy.seatFeedback(labelInk, seat, 1f)
    private val seatLimit = minOf(
        maxSurfaceLuminance(labelInk, CompactLiquidNavigationPolicy.DarkSeatLabelContrast),
        maxSurfaceLuminance(iconInk, CompactLiquidNavigationPolicy.DarkSeatIconContrast),
    )
    private val transfer = CompactPhotoShellTransfer(shell, tint, idleInk,
        CompactPhotoShellTransfer.SeatGuard(seat, pressedSeat, seatLimit))
    val spec get() = transfer.spec
    val selectedLabel = if (transfer.usesDarkTransfer) CompactLiquidNavigationPolicy.transmittedSeatInk(labelInk, shell, true) else labelInk
    val selectedIcon = if (transfer.usesDarkTransfer) CompactLiquidNavigationPolicy.transmittedSeatInk(iconInk, shell, false) else iconInk
    private val transmittedLimit = minOf(
        maxSurfaceLuminance(selectedLabel, CompactLiquidNavigationPolicy.DarkSeatLabelContrast),
        maxSurfaceLuminance(selectedIcon, CompactLiquidNavigationPolicy.DarkSeatIconContrast),
    )
    private val darkHeldNeutral = srgbChannel(transmittedLimit)
    private val seatTint = .10f * (CompactLiquidNavigationPolicy.normalizedTint(tint) - .5f)
    private var shader: PhotoShader? = null
    private var heldShader: PhotoShader? = null

    fun apply(source: Color) = transfer.apply(source)

    fun applySelected(source: Color, press: Float): Color {
        val wing = apply(source)
        if (!transfer.usesDarkTransfer) {
            val feedback = Color.White.copy(alpha = SelectedFeedback * press.coerceIn(0f, 1f))
            return feedback.compositeOver(seat.compositeOver(wing))
        }
        val premul = PhotoRgb(wing) * wing.alpha
        val residual = (1f - wing.alpha) * (1f - seat.alpha)
        val fallback = premul.under(seat)
        val coverage = smoothRamp(DarkMinimumCoverage, 1f, source.alpha)
        val rgb = PhotoRgb(wing)
        val extent = rgb.maxChannel() - rgb.minChannel()
        val transmission = coverage * smoothRamp(NeutralChroma, DarkFullChroma, extent) *
            smoothRamp(.22f, .30f, rgb.maxChannel())
        val warmth = smoothRamp(0f, .88f, (rgb.red - rgb.blue) / extent.coerceAtLeast(.000001f))
        val target = PhotoRgb(rgb.red * (.72f + .16f * warmth - seatTint),
            rgb.green * (.56f + .01f * warmth - seatTint), rgb.blue * (.85f - .21f * warmth - seatTint)) * (1f - residual)
        val worst = PhotoRgb.gray(residual)
        val held = SelectedFeedback
        val ink = PhotoRgb(selectedLabel)
        val scale = minOf(contrastScale(target, worst, transmittedLimit),
            contrastScale(target * (1f - held), ink * held + worst * (1f - held), transmittedLimit))
        val candidate = fallback.mix(target * scale, transmission)
        val feedback = held * press.coerceIn(0f, 1f)
        return (candidate * (1f - feedback) + ink * feedback).unpremultiplied(1f - residual * (1f - feedback))
    }

    fun applyHeld(source: Color, coat: Float): Color {
        val neutral = if (transfer.usesDarkTransfer) darkHeldNeutral else 1f
        return Color(neutral, neutral, neutral, coat.coerceIn(0f, 1f)).compositeOver(applySelected(source, 0f))
    }

    fun applyTo(scope: BackdropEffectScope, selectedBounds: Rect = Rect.Zero, press: Float = 0f,
        neutralSeatCoat: Float? = null, seatWeight: Float = 1f,
    ) {
        if (Build.VERSION.SDK_INT < 33) return
        val photoShader = if (neutralSeatCoat == null) shader ?: PhotoShader(false).also { shader = it }
            else heldShader ?: PhotoShader(true).also { heldShader = it }
        photoShader.apply(scope, selectedBounds, press, neutralSeatCoat, seatWeight)
    }

    @RequiresApi(33)
    private inner class PhotoShader(private val analyticSeat: Boolean) {
        private val runtime = RuntimeShader(if (analyticSeat) HeldSeatChromaShader else SeatChromaShader)
        private var maskSize: IntSize? = null

        init {
            transfer.bind(runtime)
            runtime.setPremultipliedColor("seatRest", seat)
            runtime.setPremultipliedColor("seatPress", pressedSeat)
            runtime.setFloatUniform("seatLimit", seatLimit)
            runtime.setFloatUniform("selectedInk", selectedLabel.red, selectedLabel.green, selectedLabel.blue)
            if (analyticSeat) runtime.setFloatUniform("darkHeldNeutral", darkHeldNeutral)
        }

        fun apply(scope: BackdropEffectScope, bounds: Rect, press: Float, neutralSeatCoat: Float?, seatWeight: Float) {
            val active = !bounds.isEmpty
            if (analyticSeat) {
                runtime.setFloatUniform("heldContour", bounds.center.x + scope.padding, bounds.center.y + scope.padding,
                    bounds.width / 2f, bounds.height / 2f)
                runtime.setFloatUniform("neutralSeatCoat", neutralSeatCoat ?: 0f)
                runtime.setFloatUniform("seatWeight", seatWeight)
            } else {
                val size = if (active) IntSize(bounds.width.roundToInt(), bounds.height.roundToInt()) else IntSize.Zero
                if (maskSize != size) {
                    maskSize = size
                    runtime.setInputShader("selectedMask", seatMask(size))
                }
            }
            runtime.setFloatUniform("selectedPlacement", bounds.left + scope.padding - MaskGutter,
                bounds.top + scope.padding - MaskGutter, if (active) 1f else 0f)
            runtime.setFloatUniform("selectedStyle", seatTint, transmittedLimit,
                SelectedFeedback * press.coerceIn(0f, 1f), SelectedFeedback)
            scope.effect(RenderEffect.createRuntimeShaderEffect(runtime, "content").asComposeRenderEffect())
        }

        private fun seatMask(size: IntSize): BitmapShader {
            val bitmap = Bitmap.createBitmap(size.width + 2 * MaskGutter,
                size.height + 2 * MaskGutter, Bitmap.Config.ALPHA_8)
            if (size != IntSize.Zero) {
                val outline = ClassyShapes.capsule.createOutline(size.toSize(), LayoutDirection.Ltr, MaskDensity)
                val canvas = Canvas(bitmap.asImageBitmap())
                canvas.translate(MaskGutter.toFloat(), MaskGutter.toFloat())
                canvas.drawPath(Path().apply { addOutline(outline) }, Paint().apply { isAntiAlias = true })
            }
            return BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                filterMode = BitmapShader.FILTER_MODE_LINEAR
            }
        }
    }
}

@RequiresApi(33)
private fun RuntimeShader.setPremultipliedColor(name: String, color: Color) = setFloatUniform(name,
    color.red * color.alpha, color.green * color.alpha, color.blue * color.alpha, color.alpha)

private data class PhotoRgb(val red: Float, val green: Float, val blue: Float) {
    constructor(color: Color) : this(color.red, color.green, color.blue)

    operator fun plus(other: PhotoRgb) = PhotoRgb(red + other.red, green + other.green, blue + other.blue)
    operator fun minus(other: PhotoRgb) = PhotoRgb(red - other.red, green - other.green, blue - other.blue)
    operator fun times(amount: Float) = PhotoRgb(red * amount, green * amount, blue * amount)
    fun mix(other: PhotoRgb, fraction: Float) = this + (other - this) * fraction
    fun under(fill: Color) = PhotoRgb(fill) * fill.alpha + this * (1f - fill.alpha)
    fun unpremultiplied(alpha: Float) = Color((red / alpha).coerceIn(0f, 1f), (green / alpha).coerceIn(0f, 1f),
        (blue / alpha).coerceIn(0f, 1f), alpha)
    fun minChannel() = minOf(red, green, blue)
    fun maxChannel() = maxOf(red, green, blue)
    fun luminance() = .2126f * linear(red) + .7152f * linear(green) + .0722f * linear(blue)
    fun luminanceSlope(direction: PhotoRgb) = .2126f * linearSlope(red) * direction.red +
        .7152f * linearSlope(green) * direction.green + .0722f * linearSlope(blue) * direction.blue

    companion object {
        fun gray(channel: Float) = PhotoRgb(channel, channel, channel)
    }
}

private fun mix(from: Float, to: Float, fraction: Float) = from + (to - from) * fraction

private fun maxSurfaceLuminance(ink: Color, contrast: Float) = (ink.luminance() + .05f) / contrast - .05f

private fun smoothRamp(start: Float, end: Float, value: Float): Float {
    val fraction = ((value - start) / (end - start)).coerceIn(0f, 1f)
    return fraction * fraction * (3f - 2f * fraction)
}

private fun linear(value: Float) = if (value < .04045f) value / 12.92f else ((value + .055f) / 1.055f).pow(2.4f)

private fun srgbChannel(luminance: Float): Float {
    val value = luminance.coerceIn(0f, 1f)
    return if (value < .0031308f) 12.92f * value else 1.055f * value.pow(1f / 2.4f) - .055f
}

private fun linearSlope(value: Float) = if (value < .04045f) 1f / 12.92f else (2.4f / 1.055f) * ((value + .055f) / 1.055f).pow(1.4f)

private fun contrastScale(direction: PhotoRgb, base: PhotoRgb, limit: Float): Float {
    val light = (base + direction).luminance()
    val width = limit * .04f
    val excess = light - limit
    if (excess <= -width) return 1f
    val target = if (excess >= width) limit else light - (excess + width) * (excess + width) / (4f * width)
    var scale = 1f
    repeat(2) {
        val color = base + direction * scale
        scale = (scale - (color.luminance() - target) /
            color.luminanceSlope(direction).coerceAtLeast(.000001f)).coerceIn(0f, scale)
    }
    val floor = base.luminance()
    val remaining = (base + direction * scale).luminance() - floor
    return scale * ((target - floor).coerceAtLeast(0f) / remaining.coerceAtLeast(.000001f)).coerceAtMost(1f)
}

private const val NeutralChroma = .05f
private const val FullChroma = .25f
private const val DarkFullChroma = .19f
private const val MinimumCoverage = .98f
private const val DarkMinimumCoverage = .975f
private const val ToneLift = .32f
private const val SelectedFeedback = .035f
private const val MaskGutter = 1
private val MaskDensity = Density(1f)

private const val PhotoShellShader = """
uniform shader content;
uniform float4 coat;
uniform float4 localCoat;
uniform float3 style;
uniform float3 chromaRange;
uniform float3 darkTransferStyle;
uniform float shellLimit;

float relativeLuminance(float3 rgb) {
    float3 linear = mix(rgb / 12.92, pow((rgb + 0.055) / 1.055, float3(2.4)), step(float3(0.04045), rgb));
    return dot(linear, float3(0.2126, 0.7152, 0.0722));
}

float luminanceSlope(float3 rgb, float3 direction) {
    float3 slope = mix(float3(1.0 / 12.92), (2.4 / 1.055) * pow((rgb + 0.055) / 1.055, float3(1.4)), step(float3(0.04045), rgb));
    return dot(slope * direction, float3(0.2126, 0.7152, 0.0722));
}

float3 blendFill(float4 fill, float3 base) {
    return fill.rgb + base * (1.0 - fill.a);
}

float contrastScale(float3 direction, float3 base, float limit) {
    float light = relativeLuminance(base + direction);
    float width = limit * 0.04;
    float excess = light - limit;
    if (excess <= -width) return 1.0;
    float target = excess >= width ? limit : light - (excess + width) * (excess + width) / (4.0 * width);
    float scale = 1.0;
    for (int iteration = 0; iteration < 2; iteration++) {
        float3 rgb = base + direction * scale;
        scale = clamp(scale - (relativeLuminance(rgb) - target) / max(luminanceSlope(rgb, direction), 0.000001), 0.0, scale);
    }
    float floorLight = relativeLuminance(base);
    float remaining = relativeLuminance(base + direction * scale) - floorLight;
    return scale * min(1.0, max(0.0, target - floorLight) / max(remaining, 0.000001));
}

float3 darkTransfer(float3 source, float low, float extent) {
    float light = relativeLuminance(source);
    float warmth = smoothstep(0.0, 0.88, (source.r - source.b) / max(extent, 0.000001));
    float warmthRoom = smoothstep(0.025, 0.085, light) * (1.0 - smoothstep(0.18, 0.45, light));
    float coolHighlight = smoothstep(0.095, 0.22, light);
    float saturatedShadow = smoothstep(0.33, 0.56, extent) * (1.0 - coolHighlight);
    float coolFloor = mix(low * (0.965 - 0.10 * saturatedShadow), low, coolHighlight);
    float warmFloor = low + darkTransferStyle.z * warmthRoom;
    float floorTone = min(1.0, mix(coolFloor, warmFloor, warmth));
    float coolScale = mix(darkTransferStyle.x, 1.0, coolHighlight) - 0.13 * saturatedShadow;
    float span = min(mix(coolScale, 1.0 + darkTransferStyle.y * warmthRoom, warmth),
        (1.0 - floorTone) / max(extent, 0.000001));
    return floorTone + (source - low) * span;
}

float3 liftedCoat(float3 source, float4 baseline, float low, float extent, float coverage) {
    float3 increment = style.x * coverage * (source - low + extent * style.y);
    float3 room = max(float3(0.0), baseline.a - baseline.rgb) / max(increment, float3(0.000001));
    float gamut = min(1.0, min(room.r, min(room.g, room.b)));
    return baseline.rgb + gamut * increment;
}
"""

private const val ShadePhotoShell = """
float4 shadeWing(float4 pixel) {
    float4 baseline = coat + pixel * (1.0 - coat.a);
    float coverage = smoothstep(chromaRange.z, 1.0, pixel.a);
    if (coverage <= 0.0) return baseline;
    float3 source = clamp(pixel.rgb / pixel.a, 0.0, 1.0);
    float low = min(source.r, min(source.g, source.b));
    float extent = max(source.r, max(source.g, source.b)) - low;
    float chroma = smoothstep(chromaRange.x, chromaRange.y, extent);
    if (chroma <= 0.0) return baseline;
    if (style.z < 0.5) {
        return float4(liftedCoat(source, baseline, low, extent, coverage * chroma), baseline.a);
    }
    float3 local = mix(blendFill(localCoat, source), darkTransfer(source, low, extent), chroma) * baseline.a;
    float3 worstUnderlay = float3(1.0 - baseline.a);
    float scale = guardShellScale(contrastScale(local, worstUnderlay, shellLimit), local, worstUnderlay);
    return float4(mix(baseline.rgb, local * scale, coverage * chroma), baseline.a);
}
"""

private const val ShellChromaShader = PhotoShellShader + """
float guardShellScale(float scale, float3 local, float3 worstUnderlay) {
    return scale;
}
""" + ShadePhotoShell + """
half4 main(float2 coord) {
    return half4(shadeWing(float4(content.eval(coord))));
}
"""

private const val SeatChromaShared = """
uniform float4 seatRest;
uniform float4 seatPress;
uniform float seatLimit;
uniform float3 selectedPlacement;
uniform float3 selectedInk;
uniform float4 selectedStyle;
""" + PhotoShellShader + """
float guardShellScale(float scale, float3 local, float3 worstUnderlay) {
    scale = min(scale, contrastScale(local * (1.0 - seatRest.a), blendFill(seatRest, worstUnderlay), seatLimit));
    return min(scale, contrastScale(local * (1.0 - seatPress.a), blendFill(seatPress, worstUnderlay), seatLimit));
}
""" + ShadePhotoShell + """

float4 transmitSeat(float4 wing, float coverage) {
    float residual = (1.0 - wing.a) * (1.0 - seatRest.a);
    float3 fallback = blendFill(seatRest, wing.rgb);
    if (style.z < 0.5) {
        float feedback = selectedStyle.z;
        return float4(mix(fallback, float3(1.0), feedback), 1.0 - residual * (1.0 - feedback));
    }
    float3 rgb = wing.rgb / max(wing.a, 0.000001);
    float high = max(rgb.r, max(rgb.g, rgb.b));
    float extent = high - min(rgb.r, min(rgb.g, rgb.b));
    float transmission = coverage * smoothstep(chromaRange.x, chromaRange.y, extent) * smoothstep(0.22, 0.30, high);
    float warmth = smoothstep(0.0, 0.88, (rgb.r - rgb.b) / max(extent, 0.000001));
    float3 gain = float3(0.72 + 0.16 * warmth, 0.56 + 0.01 * warmth, 0.85 - 0.21 * warmth) - selectedStyle.x;
    float3 target = rgb * gain * (1.0 - residual);
    float3 worst = float3(residual);
    float held = selectedStyle.w;
    float scale = min(contrastScale(target, worst, selectedStyle.y), contrastScale(target * (1.0 - held),
        selectedInk * held + worst * (1.0 - held), selectedStyle.y));
    float3 candidate = mix(fallback, target * scale, transmission);
    float feedback = selectedStyle.z;
    return float4(candidate * (1.0 - feedback) + selectedInk * feedback, 1.0 - residual * (1.0 - feedback));
}
"""

private const val SeatChromaShader = """
uniform shader selectedMask;""" + SeatChromaShared + """
half4 main(float2 coord) {
    float4 pixel = float4(content.eval(coord));
    float4 wing = shadeWing(pixel);
    if (selectedPlacement.z == 0.0) return half4(wing);
    float mask = selectedMask.eval(coord - selectedPlacement.xy).a;
    if (mask <= 0.0) return half4(wing);
    float coverage = smoothstep(chromaRange.z, 1.0, pixel.a);
    return half4(mix(wing, transmitSeat(wing, coverage), mask));
}
"""

private const val HeldSeatChromaShader = """
uniform float4 heldContour;
uniform float neutralSeatCoat;
uniform float seatWeight;
uniform float darkHeldNeutral;""" + SeatChromaShared + """
float contourCoverage(float2 coord) {
    float2 halfSize = heldContour.zw;
    float radius = min(halfSize.x, halfSize.y);
    float2 distanceToSegment = max(abs(coord - heldContour.xy) - (halfSize - radius), 0.0);
    return clamp(radius + 0.5 - length(distanceToSegment), 0.0, 1.0);
}

float4 lightenHeldSeat(float4 selected) {
    if (neutralSeatCoat <= 0.0) return selected;
    if (style.z < 0.5) return selected * (1.0 - neutralSeatCoat) + neutralSeatCoat;
    return mix(selected, float4(float3(darkHeldNeutral), 1.0), neutralSeatCoat);
}

half4 main(float2 coord) {
    float4 pixel = float4(content.eval(coord));
    float4 wing = shadeWing(pixel);
    if (selectedPlacement.z == 0.0) return half4(wing);
    float mask = contourCoverage(coord) * seatWeight;
    if (mask <= 0.0) return half4(wing);
    float coverage = smoothstep(chromaRange.z, 1.0, pixel.a);
    return half4(mix(wing, lightenHeldSeat(transmitSeat(wing, coverage)), mask));
}
"""
