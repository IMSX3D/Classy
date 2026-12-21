package com.imsx3d.classy.ui.classy.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.runtimeShaderEffect

@Composable
fun ClassyGlassContent(
    glass: ClassyGlassState?,
    edgeHeight: Dp,
    modifier: Modifier = Modifier,
    pageColor: Color = ClassyTheme.colors.page,
    blur: Boolean = false,
    retainPlacement: Boolean = false,
    content: @Composable () -> Unit
) {
    com.imsx3d.classy.util.NavigationTrace.begin("ClassyGlassContent.compose")
    val backdrop = glass?.backdrop
    val noEdge = edgeHeight <= 0.dp
    if (backdrop == null || noEdge || !blur || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        val retained = if(retainPlacement) modifier.graphicsLayer { } else modifier
        val traced = if (com.imsx3d.classy.util.NavigationTrace.enabled) retained.then(Modifier.navigationDrawTrace()) else retained
        val outer = if (backdrop != null) traced.layerBackdrop(backdrop) else traced
        Box(outer.background(pageColor)) {
            content()
            if (!noEdge) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(edgeHeight).fadeEdge(pageColor))
        }
        com.imsx3d.classy.util.NavigationTrace.end()
        return
    }
    val raw = rememberLayerBackdrop()
    Box(modifier.layerBackdrop(backdrop).background(pageColor)) {
        Box(Modifier.matchParentSize().layerBackdrop(raw).background(pageColor)) { content() }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(edgeHeight)
                .blurEdge(raw, pageColor)
        )
    }
    com.imsx3d.classy.util.NavigationTrace.end()
}

private fun Modifier.navigationDrawTrace(): Modifier = this.then(
    Modifier.drawWithContent {
        com.imsx3d.classy.util.NavigationTrace.section("ClassyGlassContent.sourceDraw") { drawContent() }
    }
)

val SCROLL_EDGE_BLUR = 12.dp

val SCROLL_EDGE_RAMP = 24.dp

const val SCROLL_EDGE_TINT = 0.40f

private const val EdgeShader = """
uniform shader content;
uniform float ramp;
layout(color) uniform half4 tint;
uniform float tintAlpha;

half4 main(float2 coord) {
    float a = smoothstep(0.0, ramp, coord.y);
    half4 c = content.eval(coord);
    return mix(c, tint, tintAlpha) * a;
}"""

private fun Modifier.blurEdge(raw: LayerBackdrop, tint: Color): Modifier =
    this.drawPlainBackdrop(
        backdrop = raw,
        shape = { RectangleShape },
        effects = {
            blur(SCROLL_EDGE_BLUR.toPx())
            runtimeShaderEffect("ClassyScrollEdge", EdgeShader, "content") {
                setFloatUniform("ramp", SCROLL_EDGE_RAMP.toPx())
                setColorUniform("tint", tint)
                setFloatUniform("tintAlpha", SCROLL_EDGE_TINT)
            }
        }
    )

private fun Modifier.fadeEdge(color: Color): Modifier =
    this.background(Brush.verticalGradient(listOf(color.copy(alpha = 0f), color.copy(alpha = SCROLL_EDGE_TINT))))
