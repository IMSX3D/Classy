// Tone curve adapted by Classy from Nevodev/Pear-Wall, material.frag (Apache-2.0).
package com.imsx3d.classy.ui.classy.mesh

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

object MeshRender {
    val LightRoles = arrayOf(floatArrayOf(0.86f, 0.120f), floatArrayOf(0.78f, 0.170f), floatArrayOf(0.62f, 0.200f), floatArrayOf(0.84f, 0.165f))
    val DarkRoles = arrayOf(floatArrayOf(0.24f, 0.085f), floatArrayOf(0.34f, 0.135f), floatArrayOf(0.16f, 0.075f), floatArrayOf(0.66f, 0.185f))

    private val RoleHue = intArrayOf(0, 1, 0, 2)

    fun pixels(spec: MeshSpec, accentHue: Float, dark: Boolean, w: Int, h: Int, toneCurve: Boolean = false): IntArray {
        require(w >= 2 && h >= 2) { "size too small: ${w}x$h" }
        val p = spec.sanitized()
        val roles = if (dark) DarkRoles else LightRoles
        val offset = if (p.themed) accentHue else 0f
        val hues = p.huesFor(dark)
        val chroma = p.chromaFor(dark)
        val glow = p.glowFor(dark)
        val roleChroma = p.roleChroma
        val labs = Array(4) { i ->
            oklchToLab(roles[i][0], roles[i][1] * chroma * (roleChroma?.get(i) ?: 1f), offset + hues[RoleHue[i]])
        }
        val rows = p.layout.size
        val cols = p.layout[0].length
        val gl = FloatArray(rows * cols)
        val ga = FloatArray(rows * cols)
        val gb = FloatArray(rows * cols)
        for (r in 0 until rows) for (c in 0 until cols) {
            val lab = labs[p.layout[r][c] - '0']
            gl[r * cols + c] = lab[0]; ga[r * cols + c] = lab[1]; gb[r * cols + c] = lab[2]
        }
        val tau = (2 * PI).toFloat()
        val wx = FloatArray(4)
        val wy = FloatArray(4)
        val ca = cos(glow.angle)
        val sa2 = sin(glow.angle)
        val out = IntArray(w * h)
        val warp = p.warp
        for (y in 0 until h) {
            val v = y / (h - 1f)
            for (x in 0 until w) {
                val u = x / (w - 1f)
                val uu = u + warp.ax * sin(tau * (warp.fx * v + warp.phx)) +
                    warp.ax * 0.35f * sin(tau * (2.1f * warp.fx * v + 0.6f * u + warp.phx * 1.7f))
                val vv = v + warp.ay * sin(tau * (warp.fy * u + warp.phy)) +
                    warp.ay * 0.35f * sin(tau * (1.9f * warp.fy * u + 0.5f * v + warp.phy * 1.3f))
                val gx = uu.coerceIn(0f, 1f) * (cols - 1)
                val gy = vv.coerceIn(0f, 1f) * (rows - 1)
                val ix = floor(gx).toInt()
                val iy = floor(gy).toInt()
                bspline(gx - ix, wx)
                bspline(gy - iy, wy)
                var sl = 0f; var sa = 0f; var sb = 0f
                for (j in 0..3) {
                    val ry = (iy - 1 + j).coerceIn(0, rows - 1)
                    for (i in 0..3) {
                        val k = ry * cols + (ix - 1 + i).coerceIn(0, cols - 1)
                        val wgt = wx[i] * wy[j]
                        sl += wgt * gl[k]; sa += wgt * ga[k]; sb += wgt * gb[k]
                    }
                }
                val dx = u - glow.x
                val dy = (v - glow.y) * (h.toFloat() / w)
                val rx = (dx * ca + dy * sa2) / glow.stretch
                val ry = -dx * sa2 + dy * ca
                val g = glow.strength * exp(-(rx * rx + ry * ry) / (glow.radius * glow.radius))
                sl += g * (if (dark) 0.06f else 0.035f)
                val boost = 1f + g * (if (dark) 0.16f else 0.22f)
                val argb = labToArgb(sl, sa * boost, sb * boost)
                out[y * w + x] = if (toneCurve) toneCurve(argb, dark) else argb
            }
        }
        return out
    }

    internal fun toneCurve(argb: Int, dark: Boolean, strength: Float = 1f): Int {
        if (strength <= 0f) return argb
        val curved = fullToneCurve(argb, dark)
        if (strength >= 1f) return curved
        fun mix(shift: Int): Int {
            val a = (argb shr shift) and 0xFF
            val b = (curved shr shift) and 0xFF
            return (a + (b - a) * strength + 0.5f).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    private fun fullToneCurve(argb: Int, dark: Boolean): Int {
        var r = ((argb shr 16) and 0xFF) / 255f
        var g = ((argb shr 8) and 0xFF) / 255f
        var b = (argb and 0xFF) / 255f
        fun saturate(s: Float) {
            val l = 0.2126f * r + 0.7152f * g + 0.0722f * b
            r = l + (r - l) * s; g = l + (g - l) * s; b = l + (b - l) * s
        }
        saturate(1.4f)
        r = r.coerceIn(TONE_LOW, TONE_HIGH); g = g.coerceIn(TONE_LOW, TONE_HIGH); b = b.coerceIn(TONE_LOW, TONE_HIGH)
        saturate(0.7f)
        val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceAtLeast(0f)
        val sub = (if (dark) DARK_SCRIM else LIGHT_SCRIM) * luma.pow(1.25f)
        fun ch(v: Float) = ((v - sub).coerceAtLeast(0f).coerceIn(0.07f, 0.97f) * 255f + 0.5f).toInt()
        return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    private const val TONE_LOW = -0.752941f
    private const val TONE_HIGH = 1.25098f
    private const val DARK_SCRIM = 0.4f
    private const val LIGHT_SCRIM = 0.12f

    internal fun bspline(t: Float, out: FloatArray) {
        val t2 = t * t
        val t3 = t2 * t
        val it = 1f - t
        out[0] = it * it * it / 6f
        out[1] = (3f * t3 - 6f * t2 + 4f) / 6f
        out[2] = (-3f * t3 + 3f * t2 + 3f * t + 1f) / 6f
        out[3] = t3 / 6f
    }


    private fun oklabToLinear(l: Float, a: Float, b: Float): FloatArray {
        val l1 = l + 0.3963377774f * a + 0.2158037573f * b
        val m1 = l - 0.1055613458f * a - 0.0638541728f * b
        val s1 = l - 0.0894841775f * a - 1.2914855480f * b
        val ll = l1 * l1 * l1
        val mm = m1 * m1 * m1
        val ss = s1 * s1 * s1
        return floatArrayOf(
            4.0767416621f * ll - 3.3077115913f * mm + 0.2309699292f * ss,
            -1.2684380046f * ll + 2.6097574011f * mm - 0.3413193965f * ss,
            -0.0041960863f * ll - 0.7034186147f * mm + 1.7076147010f * ss
        )
    }

    internal fun oklchToLab(l: Float, c0: Float, hDeg: Float): FloatArray {
        val h = Math.toRadians(hDeg.toDouble()).toFloat()
        var c = c0
        repeat(40) {
            val a = c * cos(h)
            val b = c * sin(h)
            val rgb = oklabToLinear(l, a, b)
            if (rgb.all { it in -0.0005f..1.0005f }) return floatArrayOf(l, a, b)
            c *= 0.94f
        }
        return floatArrayOf(l, 0f, 0f)
    }

    private fun encode(x: Float): Int {
        val v = x.coerceIn(0f, 1f)
        val s = if (v <= 0.0031308f) 12.92f * v else 1.055f * v.pow(1f / 2.4f) - 0.055f
        return (s * 255f + 0.5f).toInt().coerceIn(0, 255)
    }

    internal fun labToArgb(l: Float, a: Float, b: Float): Int {
        val rgb = oklabToLinear(l, a, b)
        return (0xFF shl 24) or (encode(rgb[0]) shl 16) or (encode(rgb[1]) shl 8) or encode(rgb[2])
    }

    private fun decode(x: Float): Float = if (x <= 0.04045f) x / 12.92f else ((x + 0.055f) / 1.055f).pow(2.4f)

    fun oklchHue(r8: Float, g8: Float, b8: Float): Float {
        val r = decode(r8); val g = decode(g8); val b = decode(b8)
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        val a = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        val bb = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
        return normalizeHue(Math.toDegrees(atan2(bb, a).toDouble()).toFloat())
    }
}
