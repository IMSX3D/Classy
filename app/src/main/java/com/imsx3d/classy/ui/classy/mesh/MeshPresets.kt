package com.imsx3d.classy.ui.classy.mesh

object MeshPresets {
    private val Diagonal = listOf("0013", "0113", "0110", "2210", "2200")
    private val Tide = listOf("1100", "0133", "0331", "1330", "2211")
    private val LowSun = listOf("2222", "2002", "0000", "0330", "1331")
    private val Serpent = listOf("3100", "1300", "0132", "0023", "0113")
    private val Curtain = listOf("0330", "1331", "0130", "1021", "0112")
    private val Drift = listOf("0013", "0133", "1330", "1301", "1100")
    private val Veil = listOf("3010", "0100", "0102", "1022", "0222")

    val DefaultLayout: List<String> = Diagonal

    val Theme = MeshSpec(
        "主题色", listOf(0f, 35f, 305f), Diagonal, MeshWarp(0.10f, 0.8f, 0.15f, 0.07f, 0.9f, 0.6f),
        glow = MeshGlow(0.88f, 0.14f, 0.38f, 0.9f), themed = true
    )

    val SeaSalt = MeshSpec(
        "海盐", listOf(200f, 225f, 160f), Tide, MeshWarp(0.09f, 1.0f, 0.7f, 0.08f, 0.6f, 0.2f),
        glow = MeshGlow(0.35f, 0.40f, 0.42f, 0.8f),
        darkHues = listOf(225f, 245f, 178f), darkGlow = MeshGlow(0.38f, 0.42f, 0.30f, 0.6f, 2.2f, 0.9f)
    )

    val Sunset = MeshSpec(
        "落日", listOf(30f, 0f, 75f), LowSun, MeshWarp(0.11f, 0.9f, 0.05f, 0.07f, 0.8f, 0.45f),
        chroma = 1.15f, glow = MeshGlow(0.42f, 0.78f, 0.5f, 1.0f),
        darkHues = listOf(355f, 330f, 15f), darkChroma = 1.0f, darkGlow = MeshGlow(0.45f, 0.80f, 0.30f, 0.7f, 2.6f, 0f)
    )

    val Lavender = MeshSpec(
        "薰衣草", listOf(305f, 345f, 265f), Serpent, MeshWarp(0.10f, 0.6f, 0.5f, 0.09f, 1.0f, 0.8f),
        glow = MeshGlow(0.12f, 0.16f, 0.4f, 0.9f), darkGlow = MeshGlow(0.14f, 0.18f, 0.28f, 0.6f, 2.0f, 0.7f)
    )

    val Aurora = MeshSpec(
        "极光", listOf(165f, 250f, 325f), Curtain, MeshWarp(0.07f, 1.3f, 0.35f, 0.05f, 0.9f, 0.1f),
        glow = MeshGlow(0.55f, 0.22f, 0.40f, 0.9f),
        darkHues = listOf(175f, 235f, 295f), darkChroma = 0.8f, darkGlow = MeshGlow(0.55f, 0.28f, 0.26f, 0.6f, 2.4f, 1.57f)
    )

    val Cream = MeshSpec(
        "奶油", listOf(85f, 50f, 10f), Drift, MeshWarp(0.08f, 0.7f, 0.4f, 0.07f, 0.9f, 0.15f),
        chroma = 0.9f, glow = MeshGlow(0.70f, 0.30f, 0.45f, 0.7f),
        darkHues = listOf(10f, 345f, 30f), darkChroma = 0.9f, darkGlow = MeshGlow(0.68f, 0.32f, 0.30f, 0.55f, 2.0f, 0.6f)
    )

    val Mist = MeshSpec(
        "灰雾", listOf(245f, 255f, 215f), Veil, MeshWarp(0.10f, 0.6f, 0.3f, 0.08f, 0.8f, 0.55f),
        chroma = 0.42f, glow = MeshGlow(0.30f, 0.30f, 0.50f, 0.6f),
        darkChroma = 0.55f, darkGlow = MeshGlow(0.30f, 0.32f, 0.34f, 0.5f, 1.8f, 0.8f)
    )

    private val Nightfall = listOf("1220", "2203", "2032", "0322", "3222")

    val Nocturne = MeshSpec(
        "夜幕", listOf(258f, 40f, 222f), Nightfall, MeshWarp(0.14f, 0.7f, 0.3f, 0.06f, 0.6f, 0.6f),
        chroma = 1.25f, glow = MeshGlow(0.50f, 0.50f, 0.20f, 1.0f, 3.5f, -1.14f),
        darkHues = listOf(258f, 40f, 222f), darkGlow = MeshGlow(0.50f, 0.50f, 0.16f, 1.0f, 3.5f, -1.14f)
    )

    private val Sweep = listOf("3000", "3100", "0110", "0011", "2001")

    val Dune = MeshSpec(
        "沙丘", listOf(80f, 15f, 264f), Sweep, MeshWarp(0.12f, 0.7f, 0.2f, 0.08f, 0.6f, 0.5f),
        chroma = 1.1f, glow = MeshGlow(0.45f, 0.50f, 0.22f, 0.9f, 3.0f, -0.9f),
        darkHues = listOf(40f, 355f, 250f), darkGlow = MeshGlow(0.45f, 0.50f, 0.20f, 0.6f, 3.0f, -0.9f),
        roleChroma = listOf(0.35f, 1.5f, 0.5f, 1.5f)
    )

    val Layouts: List<Pair<String, List<String>>> = listOf(
        "对角" to Diagonal, "潮汐" to Tide, "低日" to LowSun, "蜿蜒" to Serpent,
        "光幕" to Curtain, "漂移" to Drift, "轻纱" to Veil, "夜幕" to Nightfall, "斜扫" to Sweep
    )

    val all: List<MeshSpec> = listOf(Theme, SeaSalt, Sunset, Lavender, Aurora, Cream, Mist, Nocturne, Dune)
}
