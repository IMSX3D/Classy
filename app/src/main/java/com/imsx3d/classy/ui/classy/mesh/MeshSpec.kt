package com.imsx3d.classy.ui.classy.mesh

import org.json.JSONArray
import org.json.JSONObject

data class MeshGlow(
    val x: Float,
    val y: Float,
    val radius: Float,
    val strength: Float,
    val stretch: Float = 1f,
    val angle: Float = 0f
)

data class MeshWarp(
    val ax: Float, val fx: Float, val phx: Float,
    val ay: Float, val fy: Float, val phy: Float
)

data class MeshSpec(
    val name: String,
    val hues: List<Float>,
    val layout: List<String>,
    val warp: MeshWarp,
    val chroma: Float = 1f,
    val glow: MeshGlow,
    val themed: Boolean = false,
    val darkHues: List<Float>? = null,
    val darkChroma: Float? = null,
    val darkGlow: MeshGlow? = null,
    val roleChroma: List<Float>? = null
) {
    fun huesFor(dark: Boolean): List<Float> =
        if (dark) darkHues ?: hues.map(::deriveDarkHue) else hues

    fun chromaFor(dark: Boolean): Float = if (dark) darkChroma ?: chroma else chroma

    fun glowFor(dark: Boolean): MeshGlow = if (dark) darkGlow ?: glow else glow

    fun sanitized(): MeshSpec {
        fun f(v: Float, lo: Float, hi: Float, fallback: Float) = if (v.isFinite()) v.coerceIn(lo, hi) else fallback
        fun hue(v: Float) = if (v.isFinite()) normalizeHue(v) else 0f
        fun hueList(l: List<Float>?): List<Float>? = l?.let { src -> List(3) { hue(src.getOrElse(it) { src.lastOrNull() ?: 0f }) } }
        fun glow(g: MeshGlow) = MeshGlow(
            f(g.x, 0f, 1f, 0.5f), f(g.y, 0f, 1f, 0.5f), f(g.radius, MIN_GLOW_RADIUS, MAX_GLOW_RADIUS, 0.35f),
            f(g.strength, 0f, MAX_GLOW_STRENGTH, 0.6f), f(g.stretch, 1f, MAX_GLOW_STRETCH, 1f),
            f(g.angle, -3.1416f, 3.1416f, 0f)
        )
        val layoutOk = layout.size in MIN_ROWS..MAX_ROWS &&
            layout.all { it.length == layout[0].length && it.length in MIN_COLS..MAX_COLS && it.all { c -> c in '0'..'3' } }
        return copy(
            name = name.take(24).ifBlank { "自定义" },
            hues = hueList(hues)!!,
            layout = if (layoutOk) layout else MeshPresets.DefaultLayout,
            warp = MeshWarp(
                f(warp.ax, 0f, MAX_WARP_AMPLITUDE, 0.08f), f(warp.fx, 0.3f, 2f, 0.8f), f(warp.phx, 0f, 1f, 0f),
                f(warp.ay, 0f, MAX_WARP_AMPLITUDE, 0.06f), f(warp.fy, 0.3f, 2f, 0.8f), f(warp.phy, 0f, 1f, 0f)
            ),
            chroma = f(chroma, MIN_CHROMA, MAX_CHROMA, 1f),
            glow = glow(glow),
            darkHues = hueList(darkHues),
            darkChroma = darkChroma?.let { f(it, MIN_CHROMA, MAX_CHROMA, 1f) },
            darkGlow = darkGlow?.let(::glow),
            roleChroma = roleChroma?.let { src -> List(4) { f(src.getOrElse(it) { 1f }, 0f, MAX_CHROMA, 1f) } }
        )
    }

    fun toJson(): String = JSONObject().apply {
        put("v", FORMAT_VERSION)
        put("name", name)
        put("hues", JSONArray(hues.map { it.toDouble() }))
        put("layout", JSONArray(layout))
        put("warp", JSONArray(listOf(warp.ax, warp.fx, warp.phx, warp.ay, warp.fy, warp.phy).map { it.toDouble() }))
        put("chroma", chroma.toDouble())
        put("glow", glow.toJson())
        put("themed", themed)
        darkHues?.let { put("darkHues", JSONArray(it.map { v -> v.toDouble() })) }
        darkChroma?.let { put("darkChroma", it.toDouble()) }
        darkGlow?.let { put("darkGlow", it.toJson()) }
        roleChroma?.let { put("roleChroma", JSONArray(it.map { v -> v.toDouble() })) }
    }.toString()

    companion object {
        const val FORMAT_VERSION = 1
        const val MIN_CHROMA = 0.2f
        const val MAX_CHROMA = 1.5f
        const val MIN_GLOW_RADIUS = 0.10f
        const val MAX_GLOW_RADIUS = 0.80f
        const val MAX_GLOW_STRENGTH = 1.2f
        const val MAX_GLOW_STRETCH = 3.5f
        const val MAX_WARP_AMPLITUDE = 0.20f
        const val MIN_ROWS = 3
        const val MAX_ROWS = 8
        const val MIN_COLS = 3
        const val MAX_COLS = 6

        fun fromJson(text: String?): MeshSpec? {
            if (text.isNullOrBlank()) return null
            return try {
                val o = JSONObject(text)
                if (o.optInt("v", -1) != FORMAT_VERSION) return null
                fun floats(a: JSONArray?): List<Float>? = a?.let { arr -> List(arr.length()) { arr.getDouble(it).toFloat() } }
                val hues = floats(o.optJSONArray("hues"))?.takeIf { it.isNotEmpty() } ?: return null
                val layoutArr = o.optJSONArray("layout") ?: return null
                val warp = floats(o.optJSONArray("warp"))?.takeIf { it.size == 6 } ?: return null
                MeshSpec(
                    name = o.optString("name", ""),
                    hues = hues,
                    layout = List(layoutArr.length()) { layoutArr.getString(it) },
                    warp = MeshWarp(warp[0], warp[1], warp[2], warp[3], warp[4], warp[5]),
                    chroma = o.optDouble("chroma", 1.0).toFloat(),
                    glow = glowFromJson(o.optJSONObject("glow")) ?: return null,
                    themed = o.optBoolean("themed", false),
                    darkHues = floats(o.optJSONArray("darkHues")),
                    darkChroma = if (o.has("darkChroma")) o.getDouble("darkChroma").toFloat() else null,
                    darkGlow = glowFromJson(o.optJSONObject("darkGlow")),
                    roleChroma = floats(o.optJSONArray("roleChroma"))
                ).sanitized()
            } catch (_: Exception) {
                null
            }
        }

        private fun glowFromJson(o: JSONObject?): MeshGlow? = o?.let {
            MeshGlow(
                it.getDouble("x").toFloat(), it.getDouble("y").toFloat(), it.getDouble("r").toFloat(),
                it.getDouble("s").toFloat(), it.optDouble("k", 1.0).toFloat(), it.optDouble("a", 0.0).toFloat()
            )
        }
    }
}

private fun MeshGlow.toJson() = JSONObject().apply {
    put("x", x.toDouble()); put("y", y.toDouble()); put("r", radius.toDouble())
    put("s", strength.toDouble()); put("k", stretch.toDouble()); put("a", angle.toDouble())
}

fun normalizeHue(h: Float): Float = ((h % 360f) + 360f) % 360f

fun deriveDarkHue(h: Float): Float {
    val n = normalizeHue(h)
    return if (n in WARM_FROM..WARM_TO) n - (n - CORAL) * 0.6f else n
}

private const val WARM_FROM = 20f
private const val WARM_TO = 110f
private const val CORAL = 5f
