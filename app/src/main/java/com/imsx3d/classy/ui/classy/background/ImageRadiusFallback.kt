@file:Suppress("DEPRECATION")

package com.imsx3d.classy.ui.classy.background

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.renderscript.Allocation
import android.renderscript.Element
import android.renderscript.RenderScript
import android.renderscript.ScriptIntrinsicBlur
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal object ImageRadiusFallback {
    suspend fun render(context: Context, source: Bitmap, look: BackgroundLook,
                       width: Int, height: Int, density: Float): Bitmap = withContext(Dispatchers.Default) {
        require(width > 0 && height > 0 && density > 0f)
        val bounded = look.bounded()
        val radiusPx = 28f * bounded.blur * density
        val scale = minOf(1f, 1024f / maxOf(width, height), if (radiusPx > 0f) 25f / radiusPx else 1f)
        val w = (width * scale).roundToInt().coerceAtLeast(1)
        val h = (height * scale).roundToInt().coerceAtLeast(1)
        val radius = (radiusPx * minOf(w.toFloat() / width, h.toFloat() / height)).coerceAtMost(25f)
        val input = createBitmap(w, h)
        var returnedInput = false
        try {
            ensureActive()
            val crop = BackgroundLookMath.cropRect(source.width, source.height, width.toFloat(), height.toFloat(), bounded)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(BackgroundLookMath.colorMatrix(bounded))
            }
            val transform = Matrix().apply {
                setRectToRect(RectF(crop[0], crop[1], crop[0] + crop[2], crop[1] + crop[3]),
                    RectF(0f, 0f, w.toFloat(), h.toFloat()), Matrix.ScaleToFit.FILL)
            }
            Canvas(input).drawBitmap(source, transform, paint)
            if (radius <= 0f) {
                returnedInput = true
                return@withContext input
            }
            val rs = RenderScript.create(context.applicationContext)
            try {
                val from = Allocation.createFromBitmap(rs, input)
                try {
                    val to = Allocation.createTyped(rs, from.type)
                    try {
                        val blur = ScriptIntrinsicBlur.create(rs, Element.U8_4(rs))
                        try {
                            blur.setRadius(radius.coerceAtLeast(.001f))
                            blur.setInput(from)
                            blur.forEach(to)
                            val result = createBitmap(w, h)
                            try {
                                to.copyTo(result)
                                ensureActive()
                                return@withContext result
                            } catch (failure: Throwable) {
                                result.recycle()
                                throw failure
                            }
                        } finally { blur.destroy() }
                    } finally { to.destroy() }
                } finally { from.destroy() }
            } finally { rs.destroy() }
        } finally {
            if (!returnedInput) input.recycle()
        }
    }
}
