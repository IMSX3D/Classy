package com.imsx3d.classy.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.util.hct.Hct
import kotlin.math.abs

enum class CourseColorPreset { Soft, Vivid, Mono, Theme }

data class CourseColorParams(
    val preset: CourseColorPreset = CourseColorPreset.Soft,
    val depth: Float = 0f,
    val richness: Float = 1f,
    val uniform: Boolean = false
) {
    val isFactory get() = preset == CourseColorPreset.Soft && depth == 0f && richness == 1f && !uniform
    val isPreset get() = depth == 0f && richness == 1f && !uniform

    fun forStorage() = copy(depth = (if (depth.isFinite()) depth else 0f).coerceIn(-14f, 26f),
        richness = (if (richness.isFinite()) richness else 1f).coerceIn(0f, 2.5f))

    fun normalized(dark: Boolean) = copy(
        depth = (if (depth.isFinite()) depth else 0f).coerceIn(CourseColorMath.depthRange(dark, preset)),
        richness = (if (richness.isFinite()) richness else 1f).coerceIn(0f, 2.5f)
    )

    companion object {
        fun fromStored(preset: String?, depth: Float?, richness: Float?, uniform: Boolean?) = CourseColorParams(
            CourseColorPreset.entries.firstOrNull { it.name == preset } ?: CourseColorPreset.Soft,
            depth ?: 0f, richness ?: 1f, uniform ?: false)
    }
}

object CourseColorMath {
    const val WHITE_MAX_TONE = 49.5
    const val INK_MIN_TONE = 55.5
    val White = 0xFFFFFFFF.toInt()
    val Ink = 0xFF1C1C1E.toInt()
    private const val LIGHT_BASE = 85.5
    private const val DARK_BASE = 28.5

    fun depthRange(dark: Boolean, preset: CourseColorPreset): ClosedFloatingPointRange<Float> = when {
        preset == CourseColorPreset.Vivid -> -8f..14f
        dark -> -14f..14f
        else -> -6f..26f
    }

    fun whiteInk(preset: CourseColorPreset, dark: Boolean) = dark || preset == CourseColorPreset.Vivid
    fun inkFor(preset: CourseColorPreset, dark: Boolean): Int = if (whiteInk(preset, dark)) White else Ink
    fun readableTone(tone: Double, whiteInk: Boolean) =
        if (whiteInk) tone.coerceIn(8.0, WHITE_MAX_TONE) else tone.coerceIn(INK_MIN_TONE, 97.0)

    data class Detail(val argb: Int, val requestedTone: Double, val safeTone: Double) {
        val clamped get() = abs(safeTone - requestedTone)
    }

    fun fill(source: Color, slot: Int, dark: Boolean, params: CourseColorParams, themeHue: Double): Int =
        detail(source, slot, dark, params, themeHue).argb

    fun detail(source: Color, slot: Int, dark: Boolean, params: CourseColorParams, themeHue: Double): Detail {
        val p = params.normalized(dark)
        val legacy = CourseColorUtil.displayFill(source, dark).toArgb()
        val base = Hct.fromInt(legacy)
        if (p.isFactory) return Detail(legacy, base.tone, base.tone)
        val original = Hct.fromInt(source.toArgb())
        val hue = if (themeHue.isFinite()) ((themeHue % 360) + 360) % 360 else original.hue
        val (h, c, t) = when (p.preset) {
            CourseColorPreset.Soft -> Triple(base.hue, base.chroma, if (p.uniform) baseTone(dark) else base.tone)
            CourseColorPreset.Vivid -> Triple(original.hue, 46.0, if (dark) 38.0 else 44.0)
            CourseColorPreset.Mono -> Triple(hue, base.chroma * .9, monoTone(slot, dark))
            CourseColorPreset.Theme -> Triple(towards(base.hue, hue, .6), base.chroma,
                if (p.uniform) baseTone(dark) else base.tone)
        }
        val shifted = t - p.depth
        val safe = readableTone(shifted, whiteInk(p.preset, dark))
        val resolved = Hct.from(h, (c * p.richness).coerceIn(0.0, 120.0), safe)
        val argb = if (p.preset == CourseColorPreset.Mono && p.richness > 0f)
            quantizedMono(resolved, h, safe, whiteInk(p.preset, dark)) else resolved.toInt()
        return Detail(argb, shifted, safe)
    }

    private fun quantizedMono(initial: Hct, hue: Double, tone: Double, white: Boolean): Int {
        fun hueError(value: Double) = abs(((value - hue + 540.0) % 360.0) - 180.0)
        var best = initial.toInt()
        var error = hueError(initial.hue)
        if (error <= 2.0) return best
        val red = (best ushr 16) and 255
        val green = (best ushr 8) and 255
        val blue = best and 255
        for (dr in -1..1) for (dg in -1..1) for (db in -1..1) {
            val r = red + dr
            val g = green + dg
            val b = blue + db
            if (r !in 0..255 || g !in 0..255 || b !in 0..255) continue
            val argb = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            val candidate = Hct.fromInt(argb)
            if (abs(candidate.tone - tone) > .2 ||
                abs(candidate.chroma - initial.chroma) > 1.0 ||
                readableTone(candidate.tone, white) != candidate.tone) continue
            val nextError = hueError(candidate.hue)
            if (nextError < error) {
                best = argb
                error = nextError
            }
        }
        return best
    }

    private fun baseTone(dark: Boolean) = if (dark) DARK_BASE else LIGHT_BASE
    private fun monoTone(slot: Int, dark: Boolean): Double = baseTone(dark) +
        floatArrayOf(0f, 1f, -1f)[Math.floorMod(slot, 3)] * (if (dark) 6.0 else 5.0)

    fun towards(h: Double, target: Double, k: Double): Double {
        var d = (target - h) % 360
        if (d > 180) d -= 360
        if (d < -180) d += 360
        return ((h + d * k) % 360 + 360) % 360
    }

    fun contrast(fill: Int, preset: CourseColorPreset, dark: Boolean): Float =
        CourseColorUtil.contrastRatio(Color(inkFor(preset, dark)), Color(fill))

    fun deltaE(a: Color, b: Color): Double {
        fun lab(c: Color): DoubleArray {
            fun linear(x: Float): Double = if (x <= .04045f) x / 12.92 else
                Math.pow((x + .055) / 1.055, 2.4)
            val r = linear(c.red); val g = linear(c.green); val b = linear(c.blue)
            val l = Math.cbrt(.4122214708*r + .5363325363*g + .0514459929*b)
            val m = Math.cbrt(.2119034982*r + .6806995451*g + .1073969566*b)
            val s = Math.cbrt(.0883024619*r + .2817188376*g + .6299787005*b)
            return doubleArrayOf(.2104542553*l + .793617785*m - .0040720468*s,
                1.9779984951*l - 2.428592205*m + .4505937099*s,
                .0259040371*l + .7827717662*m - .808675766*s)
        }
        val x = lab(a); val y = lab(b)
        return kotlin.math.sqrt(x.indices.sumOf { (x[it] - y[it]) * (x[it] - y[it]) }) * 100
    }
}
