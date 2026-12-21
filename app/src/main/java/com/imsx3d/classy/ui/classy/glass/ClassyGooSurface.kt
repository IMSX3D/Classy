// Refraction algorithm reference: Kyant0/AndroidLiquidGlass (backdrop) (Apache-2.0).
package com.imsx3d.classy.ui.classy.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.imsx3d.classy.ui.classy.GooGeometry
import com.imsx3d.classy.ui.classy.SplitCapsuleGeometry
import com.kyant.backdrop.effects.runtimeShaderEffect

@Composable
internal fun Modifier.classyGooSurface(
    cache: GooOutlineCache,
    progress: () -> Float,
    luminance: GlassLuminance?,
): Modifier {
    val glass = LocalClassyGlass.current
    val spec = glass?.spec(GlassThickness.Medium)
    val shader = remember { if (Build.VERSION.SDK_INT >= 33) RuntimeShader(GooField + GooHighlight) else null }
    return classyGlass(cache.shape(0f), GlassThickness.Medium, glass, luminance = luminance,
        shapeProvider = { cache.shape(progress()) }, highlightScale = { 0f },
        refractionEffect = {
            if (Build.VERSION.SDK_INT >= 33 && spec != null) {
                val f = cache.frame(size, progress(), layoutDirection)
                runtimeShaderEffect("ClassyGooRefraction", GooField + GooRefraction, "content") {
                    setFloatUniform("a", f.main.cx, f.main.cy, f.main.halfW, f.main.halfH)
                    setFloatUniform("b", f.satellite.cx, f.satellite.cy, f.satellite.halfW, f.satellite.halfH)
                    setFloatUniform("k", f.blend)
                    setFloatUniform("offset", -padding, -padding)
                    setFloatUniform("height", spec.refractionHeight.toPx())
                    setFloatUniform("amount", spec.refractionAmount.toPx())
                }
            }
        }).drawWithContent {
        drawContent()
        val alpha = spec?.highlightAlpha ?: 0f
        if (alpha > 0f && spec != null && glass?.material?.samples == true) {
            val f = cache.frame(size, progress(), layoutDirection)
            if (Build.VERSION.SDK_INT >= 33 && shader != null) {
                shader.setFloatUniform("a", f.main.cx, f.main.cy, f.main.halfW, f.main.halfH)
                shader.setFloatUniform("b", f.satellite.cx, f.satellite.cy, f.satellite.halfW, f.satellite.halfH)
                shader.setFloatUniform("k", f.blend)
                shader.setFloatUniform("width", spec.highlightWidth.toPx())
                shader.setFloatUniform("alpha", alpha)
                drawRect(ShaderBrush(shader), blendMode = BlendMode.Plus)
            } else {
                drawOutline(cache.shape(progress()).createOutline(size, layoutDirection, this),
                    Color.White.copy(alpha = alpha * .5f), style = Stroke(spec.highlightWidth.toPx()), blendMode = BlendMode.Plus)
            }
        }
    }
}

internal class GooOutlineCache(private val mainWidth: Float, private val satelliteWidth: Float,
    private val satelliteHeight: Float, private val gap: Float, private val density: Float) {
    private val shapes = arrayOfNulls<Shape>(590)
    fun frame(size: Size, p: Float, direction: LayoutDirection): SplitCapsuleGeometry.Frame {
        val f = SplitCapsuleGeometry.frame(mainWidth, satelliteWidth, size.height, satelliteHeight, gap, density, p)
        return if (direction == LayoutDirection.Ltr) f else f.copy(
            main = f.main.copy(cx = size.width - f.main.cx), satellite = f.satellite.copy(cx = size.width - f.satellite.cx))
    }
    fun shape(p: Float): Shape {
        val index = (p.coerceIn(0f, 1.15f) * 512).toInt()
        return shapes[index] ?: object : Shape {
            var key: Pair<Size, LayoutDirection>? = null
            var outline: Outline? = null
            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
                val next = size to layoutDirection
                if (key == next) return checkNotNull(outline)
                val f = frame(size, index / 512f, LayoutDirection.Ltr)
                fun pill(p: GooGeometry.Pill) = Path().apply {
                    addRoundRect(RoundRect(p.left, p.cy - p.halfH, p.right, p.cy + p.halfH, CornerRadius(p.radius)))
                }
                var path = Path.combine(PathOperation.Union, pill(f.main), pill(f.satellite))
                val neck = GooGeometry.neck(f.main, f.satellite, f.blend, .5f * this@GooOutlineCache.density)
                if (neck.size >= 3) {
                    val bridge = Path().apply {
                        moveTo(neck[0].first, neck[0].second)
                        neck.drop(1).forEach { lineTo(it.first, it.second) }; close()
                    }
                    path = Path.combine(PathOperation.Union, path, bridge)
                }
                if (layoutDirection == LayoutDirection.Rtl) path.transform(Matrix().apply { translate(size.width, 0f); scale(-1f, 1f) })
                key = next
                return Outline.Generic(path).also { outline = it }
            }
        }.also { shapes[index] = it }
    }
}

private const val GooField = """
uniform float4 a;
uniform float4 b;
uniform float k;
float pill(float2 p, float4 q) {
    float r = min(q.z, q.w);
    float2 d = abs(p - q.xy) - q.zw + r;
    return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - r;
}
float field(float2 p) {
    float x = pill(p, a), y = pill(p, b);
    if (k <= 0.0) return min(x, y);
    float h = clamp(0.5 + 0.5 * (y-x)/k, 0.0, 1.0);
    return mix(y, x, h) - k*h*(1.0-h);
}
float2 normal(float2 p) {
    float2 v = float2(field(p+float2(0.5,0))-field(p-float2(0.5,0)),
                      field(p+float2(0,0.5))-field(p-float2(0,0.5)));
    return v / max(length(v), 0.0001);
}
"""

private const val GooRefraction = """
uniform shader content;
uniform float2 offset;
uniform float height;
uniform float amount;
half4 main(float2 coord) {
    float2 p = coord + offset;
    float sd = field(p);
    float t = clamp(1.0 + min(sd,0.0)/max(height,0.001),0.0,1.0);
    float shift = (1.0-sqrt(max(0.0,1.0-t*t)))*amount;
    return content.eval(coord - shift*normal(p)) * half(clamp(0.5-sd,0.0,1.0));
}
"""

private const val GooHighlight = """
uniform float width;
uniform float alpha;
half4 main(float2 p) {
    float d = field(p);
    float coverage = clamp(0.5-d,0.0,1.0) * clamp(d+width+0.5,0.0,1.0);
    float light = abs(dot(normal(p),float2(0.70710678,0.70710678)));
    float opacity = coverage*alpha*0.5*light;
    return half4(opacity,opacity,opacity,opacity);
}
"""
