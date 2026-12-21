package com.imsx3d.classy.ui.classy.background

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import com.imsx3d.classy.ui.classy.glass.rememberPowerSaveMode
import com.imsx3d.classy.ui.classy.glass.rememberReduceTransparency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private class WeekFrostPlacement { var coordinates: LayoutCoordinates? = null }

@Composable
internal fun rememberWeekSelectionFrost(region: String, surface: Color, content: Color): SceneTextPaint? {
    val reduced = rememberReduceTransparency()
    val powerSave = rememberPowerSaveMode()
    val hardware = LocalView.current.isHardwareAccelerated
    val layout = LocalBackgroundLayout.current
    val raster = LocalBackgroundReading.current
    val root = layout?.bounds
    if (reduced || powerSave || !hardware || root == null || raster?.courseBacking == null) return null
    val image = raster.courseBacking
    val tint = surface.copy(alpha = .80f)
    val placement = remember(layout,region) { WeekFrostPlacement() }
    var area by remember(layout,region) { mutableStateOf<InkRegion?>(null) }
    val pixels = raster.coursePixels
    var minimum by remember(raster, surface, content) { mutableFloatStateOf(0f) }
    LaunchedEffect(raster, root, tint, content) {
        if (!ProductionTextDiagnostics.enabled) return@LaunchedEffect
        snapshotFlow { area }
            .distinctUntilChanged().collectLatest { area ->
                if (area != null) {
                    delay(80)
                    minimum = withContext(Dispatchers.Default) {
                        val x0 = (area.x0 * raster.mw).toInt().coerceIn(0, raster.mw - 1)
                        val x1 = (area.x1 * raster.mw).toInt().coerceIn(x0 + 1, raster.mw)
                        val y0 = (area.y0 * raster.mh).toInt().coerceIn(0, raster.mh - 1)
                        val y1 = (area.y1 * raster.mh).toInt().coerceIn(y0 + 1, raster.mh)
                        (y0 until y1).minOf { y -> (x0 until x1).minOf { x ->
                            BackgroundContrast.ratio(content.toArgb(), sceneTextCarrierOver(pixels[y * raster.mw + x], tint.toArgb()))
                        } }
                    }
                }
            }
    }
    val ink = when (LocalSceneTextEvidence.current) {
        "bare", "shadow" -> Color.Transparent
        "black" -> Color.Black
        "white" -> Color.White
        "faint" -> content.copy(alpha = 1f / 255f)
        else -> content
    }
    var positionModifier = Modifier.onPlaced {
        placement.coordinates = it
        if (ProductionTextDiagnostics.enabled && area == null) {
            layout.textArea(region,it.boundsInRoot())?.let { sweep -> area = sceneTextRegion(region,sweep,root) }
        }
    }
    if (ProductionTextDiagnostics.enabled) positionModifier = positionModifier.onGloballyPositioned {
        if (minimum > 0f) ProductionTextDiagnostics.units[region] = ProductionTextRecord(it.boundsInRoot(),
            SceneTextChoice(content.toArgb(), minimum, 0f), Shadow.None, tint.toArgb())
    }
    return SceneTextPaint(SceneInk(ink, Shadow.None), positionModifier
        .drawBehind {
            val position = placement.coordinates?.takeIf { it.isAttached }?.localToRoot(Offset.Zero)
            if (position == null) drawRect(surface) else {
                drawContext.canvas.save()
                drawContext.canvas.translate(root.left - position.x, root.top - position.y)
                drawImage(image, dstSize = IntSize(root.width.roundToInt(), root.height.roundToInt()),
                    filterQuality = FilterQuality.Low)
                drawContext.canvas.restore()
                drawRect(tint)
            }
        })
}
