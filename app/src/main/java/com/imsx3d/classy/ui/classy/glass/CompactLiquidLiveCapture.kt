package com.imsx3d.classy.ui.classy.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import kotlin.math.ceil
import kotlin.math.floor

internal val LocalCompactLiquidLiveCapture = staticCompositionLocalOf<CompactLiquidLiveCapture?> { null }

@Stable
internal class CompactLiquidLiveCapture : Backdrop {
    private var source by mutableStateOf<Placement?>(null)
    private var target by mutableStateOf(Rect.Zero)
    private var frame by mutableStateOf<Frame?>(null)

    override val isCoordinatesDependent = true

    fun placeTarget(coordinates: LayoutCoordinates) {
        target = coordinates.boundsInWindow(clipBounds = false)
    }

    fun placeSource(coordinates: LayoutCoordinates) {
        source = Placement(coordinates, coordinates.boundsInWindow(clipBounds = false))
    }

    fun region(guard: Float): IntRect? {
        val coordinates = source?.coordinates?.takeIf { it.isAttached } ?: return null
        if (target.isEmpty) return null
        val bounds = target.inflate(guard)
        val start = coordinates.windowToLocal(bounds.topLeft)
        val end = coordinates.windowToLocal(bounds.bottomRight)
        val region = IntRect(floor(start.x).toInt(), floor(start.y).toInt(),
            ceil(end.x).toInt(), ceil(end.y).toInt())
        // The lens can sit closer to a gesture edge than the sampling guard.
        return region.intersect(IntRect(0, 0, coordinates.size.width, coordinates.size.height))
            .takeUnless { it.isEmpty }
    }

    fun publish(layer: GraphicsLayer, region: IntRect?) {
        frame = region?.let { Frame(layer, it, target, source?.bounds) }
    }

    fun clear(layer: GraphicsLayer) {
        if (frame?.layer === layer) frame = null
        source = null
    }

    fun ready(): Boolean = frame?.target == target && frame?.sourceBounds == source?.bounds &&
        source?.coordinates?.isAttached == true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val current = frame?.takeIf { ready() } ?: return
        val placement = source?.coordinates ?: return
        val consumer = coordinates?.takeIf { it.isAttached } ?: return
        val origin = consumer.localPositionOf(placement, Offset(current.region.left.toFloat(), current.region.top.toFloat()))
        translate(origin.x, origin.y) { drawLayer(current.layer) }
    }

    private data class Placement(val coordinates: LayoutCoordinates, val bounds: Rect)
    private data class Frame(val layer: GraphicsLayer, val region: IntRect, val target: Rect, val sourceBounds: Rect?)
}

@Composable
internal fun Modifier.compactLiquidLiveSource(capture: CompactLiquidLiveCapture?): Modifier {
    if (capture == null) return this
    val layer = rememberGraphicsLayer()
    DisposableEffect(capture, layer) { onDispose { capture.clear(layer) } }
    return this.onGloballyPositioned(capture::placeSource).drawWithContent {
        drawContent()
        val guard = 13.dp.toPx()
        val region = capture.region(guard)
        if (region != null && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
            layer.record(size = IntSize(region.width, region.height)) {
                clipRect(right = region.width.toFloat(), bottom = region.height.toFloat()) {
                    translate(-region.left.toFloat(), -region.top.toFloat()) {
                        this@drawWithContent.drawContent()
                    }
                }
            }
            capture.publish(layer, region)
        } else capture.publish(layer, null)
    }.graphicsLayer { }
}

internal fun DrawScope.drawCompactNavigationContact(
    source: CompactLiquidLiveCapture,
    coordinates: LayoutCoordinates,
    path: Path,
    center: Offset,
    seatEdge: Float,
    actionEdge: Float,
    strength: Float,
    dark: Boolean,
) {
    if (!drawContext.canvas.nativeCanvas.isHardwareAccelerated || !source.ready()) return
    val bounds = path.getBounds()
    val tint = if (dark) Color.White else Color.Black
    val clear = tint.copy(alpha = 0f)
    val shoulderMask = Brush.linearGradient(
        0f to clear, .32f to tint, .68f to tint, 1f to clear,
        start = Offset(seatEdge, center.y), end = Offset(actionEdge, center.y),
    )
    drawIntoCanvas { canvas ->
        canvas.saveLayer(bounds.inflate(1f), Paint())
        clipPath(path) {
            scale(1f, 1f + .18f * strength, center) {
                val draw = this
                with(source) { draw.drawBackdrop(draw, coordinates, null) }
            }
            drawPath(path, tint.copy(alpha = (if (dark) .045f else .035f) * strength))
        }
        drawRect(shoulderMask, bounds.topLeft, bounds.size, blendMode = BlendMode.DstIn)
        canvas.restore()
    }
}
