package com.imsx3d.classy.ui.classy

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal fun Modifier.classyDockLight(
    progress: () -> Float,
    center: () -> Offset,
    spread: () -> Float,
    enabled: Boolean,
): Modifier = if (!enabled) this else drawWithContent {
    val glow = progress()
    if (glow > .001f) drawRect(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha=(.06f*glow*glow).coerceIn(0f,1f)),Color.Transparent),
            center(),(28.dp.toPx()*(1f+3f*spread())).coerceAtLeast(1f),
        ),blendMode=BlendMode.Plus,
    )
    drawContent()
}
