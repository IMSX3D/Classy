package com.imsx3d.classy.ui.theme

import com.imsx3d.classy.ui.classy.ClassyShapes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp

object SelectionStyle {
    val CornerRadius = 12.dp
    val Shape = ClassyShapes.rounded(CornerRadius)
    val Inset = 4.dp
}

internal fun raisedSelectionOverlay(dark: Boolean): Color =
    (if (dark) Color.White else Color.Black).copy(alpha = if (dark) .14f else .08f)

internal fun raisedSelectionSurface(carrier: Color, dark: Boolean): Color =
    raisedSelectionOverlay(dark).compositeOver(carrier)

internal fun raisedSelectionContent(preferred: Color, surface: Color): Color =
    com.imsx3d.classy.ui.classy.glass.GlassForegroundPolicy.selected(preferred,
        com.imsx3d.classy.ui.classy.glass.GlassForegroundPolicy.primary(surface), listOf(surface))
