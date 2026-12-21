package com.imsx3d.classy.ui.classy

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal enum class HeaderControlReview { Current, Boundary }
internal val LocalHeaderControlReview = staticCompositionLocalOf { HeaderControlReview.Boundary }

internal fun Modifier.headerBoundary(shape: Shape): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val stroke = Stroke(.75.dp.toPx())
    val highlight = Brush.verticalGradient(listOf(Color.White.copy(alpha=.75f),Color.Transparent),
        endY=size.height*.45f)
    onDrawWithContent {
        drawContent()
        drawOutline(outline,Color.White.copy(alpha=.5f),style=stroke)
        drawOutline(outline,highlight,style=stroke)
    }
}
