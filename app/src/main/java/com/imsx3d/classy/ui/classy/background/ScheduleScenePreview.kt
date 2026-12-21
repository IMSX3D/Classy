package com.imsx3d.classy.ui.classy.background

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import com.imsx3d.classy.ui.component.CourseCardSkin

internal interface ScheduleScenePreview {
    suspend fun prepare(key: BackgroundRasterKey): BackgroundRaster
    @Composable fun card(id: Long, slot: Int, skin: CourseCardSkin, progress: Float?): SceneCoursePaint?
    @Composable fun ink(region: String, bounds: Rect?): SceneInk?
}

internal data class SceneCoursePaint(val surface: Modifier, val ink: Color)
internal data class SceneInk(val color: Color, val shadow: Shadow)
internal val LocalScheduleScenePreview = staticCompositionLocalOf<ScheduleScenePreview?> { null }

internal data class SceneTextPaint(val ink: SceneInk?, val boundsModifier: Modifier)

@Composable
internal fun rememberSceneText(region: String, carrier: Color = Color.Transparent): SceneTextPaint? {
    if (carrier.alpha > 0f) return rememberProductionSceneText(region, carrier)
    val scene = LocalScheduleScenePreview.current ?: return rememberProductionSceneText(region, carrier)
    val reporting = LocalBackgroundLayoutReporting.current
    if (!reporting()) return null
    var bounds by remember(scene, region) { mutableStateOf<Rect?>(null) }
    val ink = scene.ink(region, bounds)
    val modifier = remember(scene, region, reporting) {
        Modifier.onGloballyPositioned { if (reporting()) bounds = it.boundsInRoot() }
    }
    return SceneTextPaint(ink, modifier)
}

internal fun sceneTextRegion(name: String, bounds: Rect, root: Rect): InkRegion? {
    if (root.width <= 0 || root.height <= 0) return null
    val visible = bounds.intersect(root)
    if (visible.width <= 0 || visible.height <= 0) return null
    return InkRegion(name, (visible.left-root.left)/root.width, (visible.top-root.top)/root.height,
        (visible.right-root.left)/root.width, (visible.bottom-root.top)/root.height)
}
