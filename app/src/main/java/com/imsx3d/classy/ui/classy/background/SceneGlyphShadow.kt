package com.imsx3d.classy.ui.classy.background

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import kotlin.math.ceil

@Composable
internal fun Modifier.sceneGlyphShadow(icon: ImageVector, shadow: Shadow?): Modifier {
    if (shadow == null || shadow.color.alpha == 0f || shadow == Shadow.None) return this
    val painter = rememberVectorPainter(icon)
    return drawWithCache {
        val bitmap = Bitmap.createBitmap(ceil(size.width).toInt().coerceAtLeast(1),
            ceil(size.height).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(this, layoutDirection, Canvas(bitmap.asImageBitmap()), size) {
            with(painter) { draw(size, colorFilter = ColorFilter.tint(Color.White)) }
        }
        val offsets = IntArray(2)
        val mask = bitmap.extractAlpha(Paint().apply {
            if (shadow.blurRadius > 0f) maskFilter = BlurMaskFilter(shadow.blurRadius, BlurMaskFilter.Blur.NORMAL)
        }, offsets)
        bitmap.recycle()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = shadow.color.toArgb() }
        onDrawWithContent {
            drawIntoCanvas { it.nativeCanvas.drawBitmap(mask,
                offsets[0] + shadow.offset.x, offsets[1] + shadow.offset.y, paint) }
            drawContent()
        }
    }
}
