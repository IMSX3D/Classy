package com.imsx3d.classy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

@Composable
internal fun Modifier.courseCardSurface(skin: CourseCardSkin, shape: Shape,
    drawStripe: Boolean = true, shareBacking: () -> Boolean = { true }): Modifier {
    val frost = skin.frost
    val (position, coordinates) = rememberCourseFrostPosition(skin,null)
    val page = LocalCourseFrostPage.current
    val token = remember { Any() }
    val latestShare = rememberUpdatedState(shareBacking)
    val shared = remember { { latestShare.value() } }
    DisposableEffect(page, token) { onDispose { page?.cards?.remove(token) } }
    SideEffect {
        if (frost == null) page?.cards?.remove(token)
        else page?.cards?.set(token, CourseFrostPage.Card(position, frost, shape, shared))
    }
    return then(if (frost == null) Modifier.background(skin.fill) else coordinates)
        .drawBehind {
            val started=if(frost!=null && CourseFrostDiagnostics.profileDraw) System.nanoTime() else 0L
            if (frost != null) {
                val usePage = page != null && shared()
                if (!usePage) {
                val bounds=position.bounds
                drawContext.canvas.save()
                drawContext.canvas.translate(frost.root.left-(bounds?.left ?: frost.root.left),
                    frost.root.top-(bounds?.top ?: frost.root.top))
                drawImage(frost.image,dstSize=IntSize(frost.root.width.roundToInt(),frost.root.height.roundToInt()),
                    filterQuality=FilterQuality.Low)
                drawContext.canvas.restore()
                }
                drawRect(skin.fill.copy(alpha=frost.concentration.alpha),
                    blendMode = if(!usePage) BlendMode.SrcOver else BlendMode.Src)
                if(started!=0L && !usePage) {
                    CourseFrostDiagnostics.drawCalls.incrementAndGet()
                    CourseFrostDiagnostics.drawSubmissionNs.addAndGet(System.nanoTime()-started)
                }
            }
            skin.gradient?.let {
                val diagonal = 48.dp.toPx() / kotlin.math.sqrt(2f)
                drawRect(Brush.linearGradient(it, Offset.Zero, Offset(diagonal, diagonal)))
            }
            skin.topHighlight?.let {
                drawLine(Brush.horizontalGradient(listOf(it.copy(alpha = 0f), it, it.copy(alpha = 0f))),
                    Offset(0f, .5.dp.toPx()), Offset(size.width, .5.dp.toPx()), strokeWidth = 1.dp.toPx())
            }
            if (drawStripe) skin.stripe?.let {
                val inset = com.imsx3d.classy.util.GridTextPolicy.stripeInset(size.width / density).dp.toPx()
                drawRoundRect(it, Offset(inset, 7.dp.toPx()),
                    Size(3.dp.toPx(), (size.height - 14.dp.toPx()).coerceAtLeast(0f)), CornerRadius(2.dp.toPx()))
            }
        }
        .then(if (skin.outline != null) Modifier.border(.5.dp, skin.outline, shape) else Modifier)
}
