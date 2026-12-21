package com.imsx3d.classy.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.imsx3d.classy.util.hct.Hct

data class SurfaceLadder(val recessed: Color, val base: Color, val card: Color, val floating: Color) {
    fun applyTo(s: WakeUpColorScheme) = s.copy(
        background = base, surface = card, surfaceVariant = recessed,
        surfaceContainerLowest = recessed, surfaceContainerLow = base,
        surfaceContainer = card, surfaceContainerHigh = floating, surfaceContainerHighest = floating,
    )

    companion object {
        const val HUE = 235.0
        const val MAX_CHROMA = 3.0

        internal fun neutral(tone: Double): Color {
            var requested = MAX_CHROMA
            var hct = Hct.from(HUE, requested, tone)
            while (hct.chroma > MAX_CHROMA && requested > 0.0) {
                requested = (requested - .1).coerceAtLeast(0.0)
                hct = Hct.from(HUE, requested, tone)
            }
            return Color(hct.toInt())
        }
    }
}

internal val LocalSurfaceLadder = staticCompositionLocalOf<SurfaceLadder?> { null }
