package com.imsx3d.classy.ui.classy.background

import com.imsx3d.classy.data.BackgroundAdjustments
import kotlin.math.cos
import kotlin.math.hypot

internal data class BackgroundLook(
    val visibility: Float = .18f,
    val blur: Float = 0f,
    val saturation: Float = 1f,
    val horizontal: Float = .5f,
    val vertical: Float = .5f,
    val zoom: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val vignette: Float = 0f,
    val tintHue: Float = 30f,
    val tint: Float = 0f,
    val veil: Float = 0f,
) {
    fun bounded() = BackgroundLook(
        visibility.ok(.18f, 0f, 1f), blur.ok(0f, 0f, 1f), saturation.ok(1f, 0f, 1.5f),
        horizontal.ok(.5f, 0f, 1f), vertical.ok(.5f, 0f, 1f), zoom.ok(1f, 1f, MAX_ZOOM),
        brightness.ok(0f, -.4f, .4f), contrast.ok(1f, .5f, 1.5f), vignette.ok(0f, 0f, 1f),
        tintHue.ok(30f, 0f, 360f), tint.ok(0f, 0f, 1f), veil.ok(0f, 0f, .9f))

    companion object {
        const val MAX_ZOOM = 3f
        fun from(old: BackgroundAdjustments) = BackgroundLook(
            visibility = old.visibility, blur = old.softness, saturation = old.saturation,
            horizontal = old.horizontal, vertical = old.vertical).bounded()
    }
}

private fun Float.ok(fallback: Float, min: Float, max: Float) = if (isFinite()) coerceIn(min, max) else fallback

internal object BackgroundLookMath {
    private const val LR = .213f
    private const val LG = .715f
    private const val LB = .072f

    fun colorMatrix(look: BackgroundLook): FloatArray {
        val s = look.saturation
        val sat = floatArrayOf(
            LR * (1 - s) + s, LG * (1 - s), LB * (1 - s), 0f, 0f,
            LR * (1 - s), LG * (1 - s) + s, LB * (1 - s), 0f, 0f,
            LR * (1 - s), LG * (1 - s), LB * (1 - s) + s, 0f, 0f,
            0f, 0f, 0f, 1f, 0f)
        val c = look.contrast
        val offset = 128f * (1 - c) + look.brightness * 255f
        val bc = floatArrayOf(
            c, 0f, 0f, 0f, offset,
            0f, c, 0f, 0f, offset,
            0f, 0f, c, 0f, offset,
            0f, 0f, 0f, 1f, 0f)
        val tint = tintMatrix(look.tintHue, look.tint)
        return concat(tint, concat(bc, sat))
    }

    private fun tintMatrix(hue: Float, strength: Float): FloatArray {
        val rad = Math.toRadians(hue.toDouble())
        var r = (.5 + .5 * cos(rad)).toFloat()
        var g = (.5 + .5 * cos(rad - 2.0944)).toFloat()
        var b = (.5 + .5 * cos(rad + 2.0944)).toFloat()
        val l = LR * r + LG * g + LB * b
        r /= l; g /= l; b /= l
        val t = strength
        fun row(i: Int, k: Float) = FloatArray(5).also {
            it[0] = t * k * LR; it[1] = t * k * LG; it[2] = t * k * LB
            it[i] += 1 - t
        }
        return row(0, r) + row(1, g) + row(2, b) + floatArrayOf(0f, 0f, 0f, 1f, 0f)
    }

    fun concat(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(20)
        for (i in 0 until 4) {
            for (j in 0 until 4) {
                var sum = 0f
                for (k in 0 until 4) sum += a[i * 5 + k] * b[k * 5 + j]
                out[i * 5 + j] = sum
            }
            var off = a[i * 5 + 4]
            for (k in 0 until 4) off += a[i * 5 + k] * b[k * 5 + 4]
            out[i * 5 + 4] = off
        }
        return out
    }

    fun apply(m: FloatArray, argb: Int): Int {
        val r = ((argb shr 16) and 0xFF).toFloat()
        val g = ((argb shr 8) and 0xFF).toFloat()
        val b = (argb and 0xFF).toFloat()
        fun ch(i: Int) = (m[i * 5] * r + m[i * 5 + 1] * g + m[i * 5 + 2] * b + m[i * 5 + 3] * 255f + m[i * 5 + 4] + .5f)
            .toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(0) shl 16) or (ch(1) shl 8) or ch(2)
    }

    fun cropRect(sw: Int, sh: Int, dw: Float, dh: Float, look: BackgroundLook): FloatArray {
        val scale = maxOf(dw / sw, dh / sh) * look.zoom
        val vw = dw / scale
        val vh = dh / scale
        return floatArrayOf((sw - vw) * look.horizontal, (sh - vh) * look.vertical, vw, vh)
    }

    fun vignetteAlpha(look: BackgroundLook, u: Float, v: Float): Float {
        if (look.vignette <= 0f) return 0f
        val d = (hypot(u - .5f, v - .5f) / .7071f).coerceIn(0f, 1f)
        val t = ((d - .35f) / .65f).coerceIn(0f, 1f)
        return look.vignette * .6f * t * t * (3 - 2 * t)
    }

    fun composite(src: IntArray, sw: Int, sh: Int, look: BackgroundLook, w: Int, h: Int, surface: Int): IntArray {
        val m = colorMatrix(look)
        val crop = cropRect(sw, sh, w.toFloat(), h.toFloat(), look)
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val sx = (crop[0] + (x + .5f) / w * crop[2]).toInt().coerceIn(0, sw - 1)
            val sy = (crop[1] + (y + .5f) / h * crop[3]).toInt().coerceIn(0, sh - 1)
            var px = apply(m, src[sy * sw + sx])
            px = BackgroundContrast.over(surface, 1f - look.visibility, px)
            val vig = vignetteAlpha(look, (x + .5f) / w, (y + .5f) / h)
            if (vig > 0f) px = BackgroundContrast.over(0xFF000000.toInt(), vig, px)
            out[y * w + x] = px
        }
        return out
    }

}
