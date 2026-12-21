package com.imsx3d.classy.ui.component

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

internal val LocalCourseFrostPage = staticCompositionLocalOf<CourseFrostPage?> { null }

internal class CourseFrostPage {
    data class Card(val position: CourseFrostPosition, val frost: CourseFrost, val shape: Shape, val shared: () -> Boolean)
    val cards = mutableStateMapOf<Any, Card>()
    var bounds by mutableStateOf<Rect?>(null)
}

internal fun Modifier.courseFrostPage(page: CourseFrostPage): Modifier =
    graphicsLayer {
        compositingStrategy = if (page.cards.isEmpty()) CompositingStrategy.Auto else CompositingStrategy.Offscreen
    }.onGloballyPositioned { page.bounds = it.boundsInRoot() }.drawWithContent {
        drawContent()
        val bounds = page.bounds ?: return@drawWithContent
        val cards = page.cards.values.toList()
        val first = cards.firstOrNull() ?: return@drawWithContent
        val path = Path()
        for (card in cards) {
            if (!card.shared()) continue
            val rect = card.position.bounds ?: continue
            val outline = card.shape.createOutline(rect.size, layoutDirection, this)
            path.addPath(Path().apply { addOutline(outline) }, Offset(rect.left-bounds.left, rect.top-bounds.top))
        }
        clipPath(path) {
            drawContext.canvas.save()
            drawContext.canvas.translate(first.frost.root.left-bounds.left, first.frost.root.top-bounds.top)
            drawImage(first.frost.image,
                dstSize=IntSize(first.frost.root.width.roundToInt(),first.frost.root.height.roundToInt()),
                filterQuality=FilterQuality.Low, blendMode=BlendMode.DstOver)
            drawContext.canvas.restore()
        }
        if (CourseFrostDiagnostics.profileDraw) CourseFrostDiagnostics.pageDrawCalls.incrementAndGet()
    }
