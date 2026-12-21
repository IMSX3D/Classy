package com.imsx3d.classy.ui.classy

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

internal object GooGeometry {
    data class Pill(val cx: Float, val cy: Float, val halfW: Float, val halfH: Float) {
        val radius: Float get() = min(halfW, halfH)
        val left: Float get() = cx - halfW
        val right: Float get() = cx + halfW
    }

    fun distance(p: Pill, x: Float, y: Float): Float {
        val r = p.radius
        val qx = abs(x - p.cx) - p.halfW + r
        val qy = abs(y - p.cy) - p.halfH + r
        return hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - r
    }

    fun smin(a: Float, b: Float, k: Float): Float {
        if (k <= 0f) return min(a, b)
        val h = (0.5f + 0.5f * (b - a) / k).coerceIn(0f, 1f)
        return b + (a - b) * h - k * h * (1f - h)
    }

    fun field(a: Pill, b: Pill, blend: Float, x: Float, y: Float): Float =
        smin(distance(a, x, y), distance(b, x, y), blend)

    fun flows(a: Pill, b: Pill, blend: Float): Boolean = blend > 0f && b.left - a.right < blend

    fun neck(a: Pill, b: Pill, blend: Float, step: Float = 0.5f): List<Pair<Float, Float>> {
        if (!flows(a, b, blend)) return emptyList()
        val from = a.right - a.radius
        val to = b.left + b.radius
        if (to <= from) return emptyList()
        val reach = max(a.halfH, b.halfH) + blend
        val top = ArrayList<Pair<Float, Float>>()
        val bottom = ArrayList<Pair<Float, Float>>()
        var x = from
        while (x <= to + 1e-4f) {
            val t = ((x - a.cx) / (b.cx - a.cx)).coerceIn(0f, 1f)
            val mid = a.cy + (b.cy - a.cy) * t
            if (field(a, b, blend, x, mid) < 0f) {
                top += x to edge(a, b, blend, x, mid, mid - reach)
                bottom += x to edge(a, b, blend, x, mid, mid + reach)
            }
            x += step
        }
        if (top.isEmpty()) return emptyList()
        return top + bottom.asReversed()
    }

    private fun edge(a: Pill, b: Pill, blend: Float, x: Float, inside: Float, outside: Float): Float {
        var lo = inside
        var hi = outside
        repeat(16) {
            val m = (lo + hi) / 2f
            if (field(a, b, blend, x, m) < 0f) lo = m else hi = m
        }
        return (lo + hi) / 2f
    }
}
