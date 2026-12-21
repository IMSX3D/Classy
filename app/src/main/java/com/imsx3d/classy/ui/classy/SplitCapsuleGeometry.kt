package com.imsx3d.classy.ui.classy

internal object SplitCapsuleGeometry {
    data class Frame(val main: GooGeometry.Pill, val satellite: GooGeometry.Pill, val blend: Float)
    fun frame(mainWidth: Float, satelliteWidth: Float, height: Float, satelliteHeight: Float,
              gap: Float, density: Float, progress: Float): Frame {
        val p = progress.coerceIn(0f, 1.15f)
        val scale = .25f + .75f * p.coerceAtMost(1f)
        val from = mainWidth * .25f
        val to = mainWidth + gap + satelliteWidth / 2f
        return Frame(GooGeometry.Pill(mainWidth / 2f, height / 2f, mainWidth / 2f, height / 2f),
            GooGeometry.Pill(from + (to - from) * p, height / 2f,
                satelliteWidth * scale / 2f, satelliteHeight * scale / 2f),
            28f * density * (1f - p).coerceAtLeast(0f))
    }
}
