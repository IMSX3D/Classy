package com.imsx3d.classy.ui.classy.background

import kotlin.math.pow

internal data class InkRegion(val name: String, val x0: Float, val y0: Float, val x1: Float, val y1: Float)

internal object BackgroundContrast {
    val Header = InkRegion("顶栏", 0f, 0.03f, 1f, 0.15f)
    val Axis = InkRegion("节次轴", 0f, 0.15f, 0.125f, 0.92f)
    val Regions = listOf(Header, Axis)

    const val PRIMARY_ALPHA = 1f
    const val SECONDARY_ALPHA = .6f
    const val PRIMARY_MIN = 4.5f
    const val SECONDARY_MIN = 3f

    val LightPage = 0xFFF3F4F6.toInt()
    val DarkPage = 0xFF000000.toInt()
    fun pageFor(dark: Boolean): Int = if (dark) DarkPage else LightPage
    fun inkFor(dark: Boolean): Int = if (dark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()

    private val linearSrgb = FloatArray(256) { channel ->
        val v = channel / 255f
        if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    }

    fun luminance(argb: Int): Float {
        fun ch(shift: Int): Float = linearSrgb[(argb shr shift) and 0xFF]
        return 0.2126f * ch(16) + 0.7152f * ch(8) + 0.0722f * ch(0)
    }

    fun ratio(a: Int, b: Int): Float {
        val x = luminance(a)
        val y = luminance(b)
        return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
    }

    fun over(ink: Int, alpha: Float, bg: Int): Int {
        fun mix(shift: Int): Int {
            val i = (ink shr shift) and 0xFF
            val b = (bg shr shift) and 0xFF
            return (b + (i - b) * alpha + .5f).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    private inline fun forEachPixel(w: Int, h: Int, r: InkRegion, block: (Int) -> Unit) {
        val x0 = (r.x0 * w).toInt().coerceIn(0, w - 1)
        val x1 = (r.x1 * w).toInt().coerceIn(x0 + 1, w)
        val y0 = (r.y0 * h).toInt().coerceIn(0, h - 1)
        val y1 = (r.y1 * h).toInt().coerceIn(y0 + 1, h)
        for (y in y0 until y1) for (x in x0 until x1) block(y * w + x)
    }

    fun worst(pixels: IntArray, w: Int, h: Int, region: InkRegion, ink: Int, alpha: Float, percentile: Float = .05f): Float {
        val values = ArrayList<Float>()
        forEachPixel(w, h, region) { i -> val bg = pixels[i]; values += ratio(over(ink, alpha, bg), bg) }
        values.sort()
        return values[((values.size - 1) * percentile).toInt()]
    }

    fun plain(page: Int, dark: Boolean, alpha: Float): Float = ratio(over(inkFor(dark), alpha, page), page)

    data class Reading(val region: String, val primary: Float, val secondary: Float) {
        val ok get() = primary >= PRIMARY_MIN && secondary >= SECONDARY_MIN
    }

    fun read(pixels: IntArray, w: Int, h: Int, dark: Boolean, secondaryAlpha: Float,
             regions: List<InkRegion> = Regions, veil: Float = 0f,
             page: Int = pageFor(dark), ink: Int = inkFor(dark)): List<Reading> {
        val px = if (veil <= 0f) pixels else veiled(pixels, w, h, page, veil, regions)
        return regions.map { Reading(it.name, worst(px, w, h, it, ink, PRIMARY_ALPHA), worst(px, w, h, it, ink, secondaryAlpha)) }
    }

    fun passes(pixels: IntArray, w: Int, h: Int, dark: Boolean, secondaryAlpha: Float,
               veil: Float = 0f, regions: List<InkRegion> = Regions,
               page: Int = pageFor(dark), ink: Int = inkFor(dark)): Boolean =
        read(pixels, w, h, dark, secondaryAlpha, regions, veil, page, ink).all { it.ok }

    fun veiled(pixels: IntArray, w: Int, h: Int, page: Int, alpha: Float, regions: List<InkRegion> = Regions): IntArray {
        val out = pixels.copyOf()
        val covered = BooleanArray(out.size)
        val maskAlpha = (alpha * 255f + .5f).toInt().coerceIn(0, 255) / 255f
        for (r in regions) forEachPixel(w, h, r) { i ->
            if (!covered[i]) { out[i] = over(page, maskAlpha, pixels[i]); covered[i] = true }
        }
        return out
    }

    fun veilMask(w: Int, h: Int, rects: List<FloatArray>, feather: Float, alpha: Float, color: Int): IntArray {
        val out = IntArray(w * h)
        val rgb = color and 0xFFFFFF
        for (y in 0 until h) {
            val py = y + .5f
            for (x in 0 until w) {
                val px = x + .5f
                var m = 0f
                for (r in rects) {
                    val dx = maxOf(r[0] - px, 0f, px - r[2])
                    val dy = maxOf(r[1] - py, 0f, py - r[3])
                    val d = kotlin.math.sqrt(dx * dx + dy * dy)
                    val s = when {
                        d <= 0f -> 1f
                        feather <= 0f || d >= feather -> 0f
                        else -> { val t = 1f - d / feather; t * t * (3f - 2f * t) }
                    }
                    if (s > m) m = s
                }
                out[y * w + x] = ((alpha * m * 255f + .5f).toInt().coerceIn(0, 255) shl 24) or rgb
            }
        }
        return out
    }

    fun requiredVeil(pixels: IntArray, w: Int, h: Int, dark: Boolean, secondaryAlpha: Float,
                     regions: List<InkRegion> = Regions,
                     page: Int = pageFor(dark), ink: Int = inkFor(dark)): Float {
        var lo = 0; var hi = 100
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (passes(pixels, w, h, dark, secondaryAlpha, mid / 100f, regions, page, ink)) hi = mid else lo = mid + 1
        }
        return lo / 100f
    }
}
