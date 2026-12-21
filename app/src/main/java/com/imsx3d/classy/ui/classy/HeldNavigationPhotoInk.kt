package com.imsx3d.classy.ui.classy

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned

internal object HeldNavigationPhotoInk {
    val referenceBlue = Color(0xFF19AEFF)
    private val referenceLuminance = referenceBlue.luminance()

    fun minimumContrast(label: Boolean): Float = if (label) 4.5f else 3f

    fun maximumSurfaceLuminance(label: Boolean): Float =
        (referenceLuminance + .05f) / minimumContrast(label) - .05f
}

@Composable
internal fun BoxScope.HeldNavigationOpticalSurface(
    surface: HeldNavigationPhotoSurface?,
    active: () -> Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    if (surface == null) content()
    else Box(Modifier.matchParentSize().then(surface.capture(active)), content = content)
}

internal class HeldNavigationPhotoSurface {
    var coordinates: LayoutCoordinates? = null
        private set
    var layer: GraphicsLayer? = null
        private set

    fun capture(active: () -> Boolean): Modifier = Modifier
        .onGloballyPositioned { coordinates = it }
        .drawWithCache {
            val surface = obtainGraphicsLayer()
            onDrawWithContent {
                if (active()) {
                    surface.record { this@onDrawWithContent.drawContent() }
                    layer = surface
                    drawLayer(surface)
                } else {
                    layer = null
                    drawContent()
                }
            }
        }
}
