package com.imsx3d.classy.ui.classy

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.unit.dp

internal fun Modifier.compactNavigationRim(
    dark: Boolean,
    bounds: (() -> Rect)? = null,
    lightGlass: Boolean = false,
) = drawWithCache {
    val shell = bounds?.invoke() ?: Rect(Offset.Zero, size)
    if (Build.VERSION.SDK_INT < 33 || shell.width < shell.height || shell.isEmpty) {
        return@drawWithCache onDrawWithContent { drawContent() }
    }
    val shader = navigationRimShader(shell, 1.dp.toPx(), dark, lightGlass)
    val rim = ShaderBrush(shader)
    onDrawWithContent {
        drawContent()
        drawRect(rim, topLeft = shell.topLeft, size = shell.size)
    }
}

@RequiresApi(33)
private fun navigationRimShader(shell: Rect, pixelsPerDp: Float, dark: Boolean, lightGlass: Boolean) =
    RuntimeShader(NavigationRimShader).apply {
        setFloatUniform("center", shell.center.x, shell.center.y)
        setFloatUniform("radius", shell.height / 2f)
        setFloatUniform("flatHalfLength", (shell.width - shell.height) / 2f)
        setFloatUniform("pixelsPerDp", pixelsPerDp)
        setFloatUniform("strength", if (dark) .23f else .66f, if (dark) .19f else .44f)
        setFloatUniform("lightGlass", if (lightGlass) 1f else 0f)
    }

private const val NavigationRimShader = """
uniform float2 center;
uniform float radius;
uniform float flatHalfLength;
uniform float pixelsPerDp;
uniform float2 strength;
uniform float lightGlass;

float lobe(float2 normal, float2 direction) {
    float facing = max(dot(normal, direction), 0.0);
    float squared = facing * facing;
    return squared * squared;
}

half4 main(float2 coord) {
    float2 point = coord - center;
    float2 radial = point - float2(clamp(point.x, -flatHalfLength, flatHalfLength), 0.0);
    float distanceToAxis = length(radial);
    float depth = (radius - distanceToAxis) / pixelsPerDp;
    if (depth <= 0.0 || depth >= 3.6 || (lightGlass <= 0.0 && depth >= 1.40)) return half4(0.0);
    float2 normal = radial / max(distanceToAxis, 0.0001);
    float rollIn = smoothstep(0.0, 0.27, depth);
    float upper = lobe(normal, float2(-0.10, -0.9950)) * (1.0 - smoothstep(0.34, 1.15, depth));
    float lower = lobe(normal, float2(0.08, 0.9968)) * (1.0 - smoothstep(0.45, 1.40, depth));
    float white = rollIn * dot(strength, float2(upper, lower));
    if (lightGlass <= 0.0) return half4(half(white));
    float glint = lobe(normal, float2(-0.64, -0.768)) + lobe(normal, float2(0.64, 0.768));
    float opposing = lobe(normal, float2(0.76, -0.65)) + lobe(normal, float2(-0.76, 0.65));
    float shoulder = smoothstep(0.30, 0.95, depth) * (1.0 - smoothstep(0.95, 3.6, depth));
    float edge = 1.0 - smoothstep(0.25, 1.1, depth);
    float shade = rollIn * (shoulder * (0.043 + 0.052 * glint) + edge * (0.023 + 0.11 * opposing));
    float sweep = smoothstep(-0.75, 0.75, point.x / max(flatHalfLength, 1.0) * normal.y);
    float reflection = smoothstep(1.25, 1.95, depth) * (1.0 - smoothstep(1.95, 3.45, depth));
    white += (1.0 - white) * rollIn * clamp(glint * edge * 0.65 + reflection * sweep * 0.38, 0.0, 1.0);
    float opacity = white + shade * (1.0 - white);
    return half4(half3(white + (opacity - white) * float3(0.12, 0.18, 0.28)), half(opacity));
}
"""
