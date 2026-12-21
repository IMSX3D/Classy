package com.imsx3d.classy.ui.classy.mesh

import android.graphics.Bitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

private const val RENDER_DIVISOR = 6f

fun Modifier.meshBackground(spec: MeshSpec, accent: Color, dark: Boolean, toneCurve: Boolean = false): Modifier = drawWithCache {
    val w = (size.width / RENDER_DIVISOR).roundToInt().coerceAtLeast(16)
    val h = (size.height / RENDER_DIVISOR).roundToInt().coerceAtLeast(16)
    val accentHue = MeshRender.oklchHue(accent.red, accent.green, accent.blue)
    val image = Bitmap.createBitmap(MeshRender.pixels(spec, accentHue, dark, w, h, toneCurve), w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    val grain = ShaderBrush(ImageShader(MeshGrain, TileMode.Repeated, TileMode.Repeated))
    onDrawBehind {
        drawImage(
            image,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            filterQuality = FilterQuality.High
        )
        drawRect(grain, alpha = if (dark) 0.05f else 0.035f)
    }
}

private val MeshGrain: ImageBitmap by lazy {
    val n = 128
    val r = java.util.Random(11)
    val px = IntArray(n * n) { val v = r.nextInt(256); (0xFF shl 24) or (v shl 16) or (v shl 8) or v }
    Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
}
