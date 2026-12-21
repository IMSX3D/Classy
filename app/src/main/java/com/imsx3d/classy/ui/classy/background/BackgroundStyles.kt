package com.imsx3d.classy.ui.classy.background

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.imsx3d.classy.ui.classy.mesh.deriveDarkHue
import com.imsx3d.classy.util.hct.Hct
import com.imsx3d.classy.util.CourseAppearance
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal enum class BackgroundStyle(val key: String, val artSeedId: Int) {
    Memphis("memphis", 1), Paper("paper", 2), Blobs("blobs", 3), Contour("contour", 4),
    Retro("retro", 5), Halftone("halftone", 6), Bokeh("bokeh", 7)
}

internal data class StyleLook(val style: BackgroundStyle = BackgroundStyle.Memphis, val vivid: Float = .6f, val seed: Int = 1) {
    fun bounded() = copy(vivid = if (vivid.isFinite()) vivid.coerceIn(0f, 1f) else .6f, seed = seed.coerceIn(1, 3))

    @Suppress("UNUSED_PARAMETER")
    fun forSkin(skin: CourseAppearance): StyleLook = bounded()

}

internal data class QuietZone(val headerBottom: Float = .15f, val axisRight: Float = .07f,
                              val fade: Float = .04f, val compact: Boolean = false) {
    companion object {
        fun fromPixels(width: Int, height: Int, headerBottom: Float, axisRight: Float, density: Float): QuietZone {
            require(width > 0 && height > 0 && density.isFinite() && density > 0f)
            require(headerBottom.isFinite() && axisRight.isFinite())
            return QuietZone(headerBottom.coerceIn(0f, height.toFloat()) / height,
                axisRight.coerceIn(0f, width.toFloat()) / width, 24f * density / height, width / density < 600f)
        }
    }
}

internal class Zones(val w: Float, val h: Float, q: QuietZone) {
    val headerBottom = q.headerBottom * h
    val axisRight = q.axisRight * w
    val fade = q.fade * h
    val compact = q.compact

    val lowBand = h * .78f

    fun clear(x: Float, y: Float, r: Float, margin: Float = 0f): Boolean =
        y - r - margin >= headerBottom && x - r - margin >= axisRight

    fun calm(x: Float, y: Float): Float {
        val f = fade
        fun s(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
        return minOf(s((y - headerBottom) / f), s((x - axisRight) / f))
    }
}

internal data class Mark(val kind: Int, val x: Float, val y: Float, val r: Float, val angle: Float, val color: Int)

internal object StyleArt {
    const val LIGHT_MIN_TONE = 70.0
    const val DARK_MAX_TONE = 37.0

    const val DARK_OPEN_MAX_TONE = 48.0

    val Compositions = listOf(1, 2, 3)

    fun page(dark: Boolean): Color = hct(250.0, if (dark) 4.0 else 3.0, if (dark) 7.0 else 96.0)

    fun shade(hue: Double, level: Float, vivid: Float, dark: Boolean, open: Boolean = false): Color {
        val k = (level.coerceIn(0f, 1f) * (.35f + .65f * vivid.coerceIn(0f, 1f))).toDouble()
        val top = if (open) DARK_OPEN_MAX_TONE else DARK_MAX_TONE
        return if (dark) hct(hue, 6.0 + (if (open) 50.0 else 42.0) * k, 9.0 + (top - 9.0) * k)
        else hct(hue, 6.0 + 52.0 * k, 95.0 - (95.0 - LIGHT_MIN_TONE) * k)
    }

    fun render(look: StyleLook, dark: Boolean, w: Int, h: Int, quiet: QuietZone,
               skin: CourseAppearance = CourseAppearance.FILL): ImageBitmap {
        require(w > 0 && h > 0)
        val image = ImageBitmap(w, h)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat())) {
            paint(look.forSkin(skin), dark, Zones(w.toFloat(), h.toFloat(), quiet))
        }
        return image
    }

    fun pixels(look: StyleLook, dark: Boolean, w: Int, h: Int, quiet: QuietZone,
               skin: CourseAppearance = CourseAppearance.FILL): IntArray {
        val px = IntArray(w * h)
        render(look, dark, w, h, quiet, skin).readPixels(px, 0, 0, w, h)
        return px
    }

    fun memphisLayout(r: java.util.Random, w: Float, h: Float, z: Zones,
                      count: Int = if (z.compact) MEMPHIS_COMPACT_COUNT else MEMPHIS_COUNT): List<Mark> {
        val placed = ArrayList<Mark>()
        fun free(x: Float, y: Float, rad: Float) =
            placed.none { hypot(it.x - x, it.y - y) < it.r + rad + w * .03f }
        val semi = w * .2f
        placed += Mark(8, w, z.lowBand + (h - z.lowBand) * (.35f + .4f * r.nextFloat()), semi, 0f, r.nextInt(5))
        val gridR = MEMPHIS_GRID_STEP * w * 4 * .72f
        listOf(.35f to .9f, .55f to .88f, .2f to .86f).shuffled(r)
            .firstOrNull { (fx, fy) -> h * fy - gridR >= z.lowBand - h * .04f &&
                z.clear(w * fx, h * fy, gridR, w * .02f) && free(w * fx, h * fy, gridR) }
            ?.let { (fx, fy) -> placed += Mark(9, w * fx, h * fy, gridR, 0f, r.nextInt(5)) }
        var tries = 0
        while (placed.size < count + 2 && tries < 800) {
            tries++
            val kind = r.nextInt(4)
            val rad = when (kind) {
                0 -> w * (.012f + .022f * r.nextFloat())
                1, 2 -> w * .11f
                else -> w * (.03f + .03f * r.nextFloat())
            }
            val x = w * r.nextFloat()
            val y = h * r.nextFloat()
            if (y-rad < h*.10f || !z.clear(x, y, rad, w * .02f) || !free(x, y, rad)) continue
            placed += Mark(kind, x, y, rad, r.nextFloat() * 360f, r.nextInt(5))
        }
        return placed
    }

    private const val MEMPHIS_GRID_STEP = .04f
    const val MEMPHIS_COUNT = 14
    const val MEMPHIS_COMPACT_COUNT = 9

    fun blobHues(r: java.util.Random, dark: Boolean): DoubleArray {
        val base = BlobBases[r.nextInt(BlobBases.size)]
        return DoubleArray(BlobOffsets.size) { k ->
            val h = (base + BlobOffsets[k] + 360.0) % 360.0
            if (dark) deriveDarkHue(h.toFloat()).toDouble() else h
        }
    }

    private val BlobBases = doubleArrayOf(195.0, 225.0, 255.0, 285.0, 320.0, 350.0)
    private val BlobOffsets = doubleArrayOf(0.0, 25.0, -25.0, 12.0)

    private fun hct(h: Double, c: Double, t: Double) = Color(Hct.from(h, c, t).toInt())

    private fun DrawScope.paint(look: StyleLook, dark: Boolean, z: Zones) {
        drawRect(page(dark))
        val r = java.util.Random(look.seed * 7919L + look.style.artSeedId * 31L)
        val v = look.vivid
        when (look.style) {
            BackgroundStyle.Memphis -> memphis(r, v, dark, z)
            BackgroundStyle.Paper -> paper(r, v, dark)
            BackgroundStyle.Blobs -> blobs(r, v, dark)
            BackgroundStyle.Contour -> contour(r, v, dark, z)
            BackgroundStyle.Retro -> retro(r, v, dark)
            BackgroundStyle.Halftone -> halftone(r, v, dark, z)
            BackgroundStyle.Bokeh -> bokeh(r, v, dark, z)
        }
    }

    private fun DrawScope.calmOverlay(base: Color, z: Zones) {
        val w = size.width; val h = size.height
        val f = z.fade
        val clear = base.copy(alpha = 0f)
        drawRect(base, Offset.Zero, Size(w, z.headerBottom))
        drawRect(Brush.verticalGradient(listOf(base, clear), z.headerBottom, z.headerBottom + f),
            Offset(0f, z.headerBottom), Size(w, f))
        drawRect(base, Offset(0f, z.headerBottom), Size(z.axisRight, h - z.headerBottom))
        drawRect(Brush.horizontalGradient(listOf(base, clear), z.axisRight, z.axisRight + f),
            Offset(z.axisRight, z.headerBottom), Size(f, h - z.headerBottom))
    }

    private fun DrawScope.memphis(r: java.util.Random, v: Float, dark: Boolean, z: Zones) {
        val w = size.width
        val hues = doubleArrayOf(350.0, 95.0, 190.0, 300.0, 40.0)
        val line = Stroke(width = w * .009f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        for (m in memphisLayout(r, w, size.height, z)) {
            val c = shade(hues[m.color], if (m.kind >= 8) .7f else .85f, v, dark, open = true)
            val p = Offset(m.x, m.y)
            when (m.kind) {
                8 -> drawCircle(c, m.r, p)
                9 -> {
                    val step = w * MEMPHIS_GRID_STEP
                    val o = Offset(m.x - step * 2, m.y - step * 2)
                    for (i in 0 until 5) for (j in 0 until 5) drawCircle(c, w * .005f, Offset(o.x + i * step, o.y + j * step))
                }
                0 -> drawCircle(c, m.r, p)
                1 -> rotate(m.angle, p) {
                    val seg = w * .03f
                    val path = Path().apply {
                        moveTo(p.x - seg * 3, p.y)
                        for (k in 1..6) lineTo(p.x - seg * 3 + k * seg, p.y + if (k % 2 == 1) -w * .022f else 0f)
                    }
                    drawPath(path, c, style = line)
                }
                2 -> rotate(m.angle, p) {
                    val seg = w * .05f
                    val path = Path().apply {
                        var x = p.x - seg * 2
                        moveTo(x, p.y)
                        repeat(4) { k ->
                            val dy = if (k % 2 == 0) -w * .03f else w * .03f
                            quadraticTo(x + seg / 2f, p.y + dy, x + seg, p.y)
                            x += seg
                        }
                    }
                    drawPath(path, c, style = line)
                }
                else -> rotate(m.angle, p) {
                    val s = m.r
                    val path = Path().apply { moveTo(p.x, p.y - s); lineTo(p.x + s, p.y + s * .8f); lineTo(p.x - s, p.y + s * .8f); close() }
                    drawPath(path, c)
                }
            }
        }
    }

    private fun DrawScope.paper(r: java.util.Random, v: Float, dark: Boolean) {
        val w = size.width; val h = size.height
        val base = 180.0 + 80.0 * r.nextDouble()
        for (i in 0 until 4) {
            val y0 = h * (.22f + i * .19f)
            val amp = h * (.035f + .02f * r.nextFloat())
            val freq = .8f + .8f * r.nextFloat()
            val phase = r.nextFloat() * 6.283f
            val path = Path().apply {
                moveTo(0f, h); lineTo(0f, y0)
                val step = w / 48f
                var x = 0f
                while (x <= w + step) { lineTo(x, y0 + amp * sin(x / w * freq * 6.283f + phase)); x += step }
                lineTo(w, h); close()
            }
            val shadow = if (dark) .22f else .05f
            for (k in 3 downTo 1) translate(0f, -h * .0025f * k) { drawPath(path, Color.Black.copy(alpha = shadow / k)) }
            drawPath(path, shade(base + i * 12.0, .15f + i * .25f, v, dark))
        }
    }

    private fun DrawScope.blobs(r: java.util.Random, v: Float, dark: Boolean) {
        val w = size.width; val h = size.height
        val hues = blobHues(r, dark)
        val levels = floatArrayOf(.35f, .6f, .45f, .75f)
        val anchors = listOf(.1f to .3f, .92f to .2f, .15f to .9f, .9f to .82f).shuffled(r)
        anchors.mapIndexed { k, (fx, fy) ->
            Triple(Offset(w * (fx + (r.nextFloat() - .5f) * .12f), h * (fy + (r.nextFloat() - .5f) * .08f)),
                w * (.32f + .2f * r.nextFloat()), k)
        }.sortedByDescending { it.second }.forEach { (c, radius, k) ->
            val safe=c.copy(y=maxOf(c.y,h*.10f+radius*1.1f))
            drawPath(blob(safe, radius, r), shade(hues[k], levels[k], v, dark))
        }
    }

    private fun blob(c: Offset, radius: Float, r: java.util.Random): Path {
        val n = 8
        val pts = List(n) { i ->
            val a = i * 2.0 * PI / n
            val rr = radius * (.8f + .3f * r.nextFloat())
            Offset(c.x + (rr * cos(a)).toFloat(), c.y + (rr * sin(a)).toFloat())
        }
        fun mid(a: Offset, b: Offset) = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
        return Path().apply {
            val start = mid(pts[n - 1], pts[0])
            moveTo(start.x, start.y)
            for (i in 0 until n) {
                val m = mid(pts[i], pts[(i + 1) % n])
                quadraticTo(pts[i].x, pts[i].y, m.x, m.y)
            }
            close()
        }
    }

    private fun DrawScope.contour(r: java.util.Random, v: Float, dark: Boolean, z: Zones) {
        val w = size.width; val h = size.height
        val hue = 140.0 + 80.0 * r.nextDouble()
        val base = shade(hue, .1f, v, dark)
        drawRect(base)
        val stroke = Stroke(width = w * .0018f)
        val line = shade(hue, .7f, v, dark).copy(alpha = .55f)
        repeat(3) {
            val c = Offset(w * r.nextFloat(), maxOf(h * r.nextFloat(),h*.10f+w*.745f))
            val ph = r.nextFloat() * 6.283f
            for (k in 1..CONTOUR_RINGS) {
                val ring = w * .07f * k
                val path = Path()
                for (i in 0..96) {
                    val a = i / 96.0 * 2.0 * PI
                    val rr = ring * (1f + .12f * sin(3 * a + ph + k * .3).toFloat() + .06f * sin(5 * a - ph).toFloat())
                    val x = c.x + (rr * cos(a)).toFloat(); val y = c.y + (rr * sin(a)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, line, style = stroke)
            }
        }
        calmOverlay(base, z)
    }

    const val CONTOUR_RINGS = 9

    private fun DrawScope.retro(r: java.util.Random, v: Float, dark: Boolean) {
        val w = size.width; val h = size.height
        val origin = Offset(if (r.nextBoolean()) w * 1.02f else -w * .02f, h * 1.02f)
        val hues = if (dark) RetroDarkHues else RetroLightHues
        val levels = floatArrayOf(.25f, .45f, .6f, .75f, .9f, .5f)
        val outer = h * .76f
        val band = outer / 7.2f
        for (i in hues.indices) drawCircle(shade(hues[i], levels[i], v, dark), outer - i * band, origin)
    }

    val RetroLightHues = doubleArrayOf(70.0, 55.0, 40.0, 25.0, 12.0, 50.0)
    val RetroDarkHues = doubleArrayOf(15.0, 5.0, 355.0, 345.0, 335.0, 10.0)

    private fun DrawScope.halftone(r: java.util.Random, v: Float, dark: Boolean, z: Zones) {
        val w = size.width; val h = size.height
        val hue = 360.0 * r.nextDouble()
        drawRect(shade(hue, .06f, v, dark))
        val dot = shade(hue, .5f, v, dark, open = true)
        val corner = listOf(Offset(w, h), Offset(0f, h), Offset(w, z.headerBottom)).let { it[r.nextInt(it.size)] }
        val reach = hypot(w, h) * HALFTONE_REACH
        val step = w * .026f
        val cs = cos(PI / 4).toFloat(); val sn = sin(PI / 4).toFloat()
        val n = (hypot(w, h) / 2f / step).toInt() + 1
        for (i in -n..n) for (j in -n..n) {
            val x = w / 2f + (i * cs - j * sn) * step
            val y = h / 2f + (i * sn + j * cs) * step
            if (x < -step || x > w + step || y < -step || y > h + step) continue
            val density = halftoneDensity(hypot(x - corner.x, y - corner.y), reach)
            val rad = halftoneRadius(step, density * z.calm(x, y))
            if (rad > .4f && y-rad >= h*.10f) drawCircle(dot, rad, Offset(x, y))
        }
    }

    fun halftoneDensity(distance: Float, reach: Float): Float {
        val t = (1f - distance / reach).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun halftoneRadius(step: Float, density: Float): Float = step * HALFTONE_MAX_FILL / 2f * density.coerceIn(0f, 1f)

    const val HALFTONE_REACH = .55f
    const val HALFTONE_MAX_FILL = .62f

    private fun DrawScope.bokeh(r: java.util.Random, v: Float, dark: Boolean, z: Zones) {
        val w = size.width; val h = size.height
        val base = 360.0 * r.nextDouble()
        val hues = doubleArrayOf(base, base + 35.0, base - 40.0)
        drawRect(Brush.verticalGradient(listOf(page(dark), shade(hues[0], .35f, v, dark)), h*.10f, h),
            Offset(0f,h*.10f), Size(w,h*.90f))
        var placed = 0
        var tries = 0
        while (placed < 16 && tries < 400) {
            tries++
            val rad = w * (.04f + .1f * r.nextFloat())
            val c = Offset(w * r.nextFloat(), h * r.nextFloat())
            if (c.y-rad < h*.10f || !z.clear(c.x, c.y, rad)) continue
            val col = shade(hues[r.nextInt(hues.size)], .6f + .4f * r.nextFloat(), v, dark, open = true)
            drawCircle(Brush.radialGradient(0f to col.copy(alpha = .85f), .7f to col.copy(alpha = .6f),
                1f to col.copy(alpha = 0f), center = c, radius = rad), rad, c)
            placed++
        }
    }
}
