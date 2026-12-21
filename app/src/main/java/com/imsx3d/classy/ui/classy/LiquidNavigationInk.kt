package com.imsx3d.classy.ui.classy

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

internal object LiquidNavigationInk {
    val band = 16.dp
    val bend = 1.25.dp
    val shoulderBend = 2.75.dp
    val gutter = 10.dp
    const val RuntimeBandScale = 1.5f
    const val RuntimeBendScale = 2f
    const val MaxLayerPixels = 65_536L
}

@RequiresApi(33)
internal class LiquidNavigationInkEffect(selected: Color) {
    private val runtime = RuntimeShader(LiquidNavigationInkShader).apply {
        setColorUniform("selectedInk", selected.toArgb())
        setColorUniform("photoBlue", HeldNavigationPhotoInk.referenceBlue.toArgb())
    }

    fun effect(
        contour: Rect,
        fit: HeldNavigationInkFit,
        gutter: Offset,
        band: Float,
        press: Float,
        surfaceTileX: Float = 0f,
        glyphWidth: Float = 0f,
        label: Boolean = false,
    ): androidx.compose.ui.graphics.RenderEffect {
        val center = contour.center + gutter
        val anchor = fit.anchor + gutter
        runtime.setFloatUniform("lens", center.x, center.y, contour.width / 2f, contour.height / 2f)
        runtime.setFloatUniform("anchor", anchor.x, anchor.y)
        runtime.setFloatUniform("optics", band, (1f - 1f / fit.scale) * press * 1.8f, fit.bend * press)
        runtime.setFloatUniform("extraShoulderBend", (fit.shoulderBend - fit.bend) * press)
        runtime.setFloatUniform("photoSample", surfaceTileX, glyphWidth,
            HeldNavigationPhotoInk.minimumContrast(label), HeldNavigationPhotoInk.maximumSurfaceLuminance(label))
        return RenderEffect.createRuntimeShaderEffect(runtime, "ink").asComposeRenderEffect()
    }
}

private const val LiquidNavigationInkShader = """
uniform shader ink;
layout(color) uniform half4 selectedInk;
layout(color) uniform half4 photoBlue;
uniform float4 lens;
uniform float2 anchor;
uniform float3 optics;
uniform float extraShoulderBend;
uniform float4 photoSample;

float luminance(float3 rgb) {
    float3 linear = mix(rgb / 12.92, pow((rgb + 0.055) / 1.055, float3(2.4)), step(float3(0.04045), rgb));
    return dot(linear, float3(0.2126, 0.7152, 0.0722));
}

half3 photoSelectedInk(float2 point) {
    half4 surface = ink.eval(point + float2(photoSample.x, 0.0));
    // Reject incomplete optical samples. Bound even sub-quantization transparency
    // against both black and white before evaluating the destination pixel.
    if (surface.a < 0.998) return selectedInk.rgb;
    float3 darkest = clamp(float3(surface.rgb), 0.0, 1.0);
    float minimum = luminance(darkest);
    float maximum = luminance(clamp(darkest + (1.0 - float(surface.a)), 0.0, 1.0));
    float selected = luminance(float3(selectedInk.rgb));
    float closest = clamp(selected, minimum, maximum);
    float contrast = (max(selected, closest) + 0.05) / (min(selected, closest) + 0.05);
    float whiteContrast = 1.05 / (maximum + 0.05);
    float blackContrast = (minimum + 0.05) / 0.05;
    half3 fallback = contrast >= photoSample.z ? selectedInk.rgb :
        (whiteContrast >= blackContrast ? half3(1.0) : half3(0.0));
    // Allow a small luminance margin at the seam and through 8-bit output rounding.
    half tint = half(1.0 - smoothstep(photoSample.w - 0.01, photoSample.w - 0.002, maximum));
    half3 color = mix(fallback, photoBlue.rgb, tint);
    float tinted = luminance(float3(color));
    float nearSurface = clamp(tinted, minimum, maximum);
    float tintedContrast = (max(tinted, nearSurface) + 0.05) / (min(tinted, nearSurface) + 0.05);
    return tintedContrast >= photoSample.z ? color : fallback;
}

half4 main(float2 point) {
    if (photoSample.x > 0.0 && point.x >= photoSample.y) return half4(0.0);
    float radius = min(lens.z, lens.w);
    float2 axis = lens.zw - radius;
    float2 delta = point - lens.xy;
    float2 normal = delta - clamp(delta, -axis, axis);
    float lengthToAxis = length(normal);
    float depth = radius - lengthToAxis;
    float interior = smoothstep(0.0, optics.x, depth);
    float rim = 4.0 * interior * (1.0 - interior);
    float2 direction = normal / max(lengthToAxis, 0.0001);
    float bend = optics.z + extraShoulderBend * direction.x * direction.x;
    float2 sourcePoint = point - (point - anchor) * optics.y * interior
        - direction * bend * rim;
    if (photoSample.x > 0.0 && sourcePoint.x >= photoSample.y) return half4(0.0);
    half4 glyph = ink.eval(sourcePoint);
    half coverage = half(smoothstep(-0.5, 0.5, depth));
    half3 selected = photoSample.x > 0.0 && coverage > 0.0 && glyph.a > 0.0
        ? photoSelectedInk(point) : selectedInk.rgb;
    return half4(mix(glyph.rgb, selected * glyph.a, coverage), glyph.a);
}
"""
