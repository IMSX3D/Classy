package com.imsx3d.classy.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.util.hct.Hct
import com.nevoit.glasense.theme.GlasenseTheme

data class PrimaryActionColors(val container: Color, val content: Color)

internal fun defaultActionColors(dark: Boolean): PrimaryActionColors = PrimaryActionColors(
    SurfaceLadder.neutral(if (dark) 89.0 else 20.0), SurfaceLadder.neutral(if (dark) 12.0 else 100.0))

fun resolvePrimaryActionColors(source: WakeUpColorScheme, dark: Boolean): PrimaryActionColors {
    val classic = if (dark) ThemePresets.Classic.dark else ThemePresets.Classic.light
    if (source == classic) return defaultActionColors(dark)
    val seed = Hct.fromInt(source.primary.toArgb())
    fun p(tone: Int): Color = Color(Hct.from(seed.hue, seed.chroma, tone.toDouble()).toInt())
    return PrimaryActionColors(p(if (dark) 30 else 40), p(if (dark) 82 else 100))
}

internal val LocalPrimaryActionColors = staticCompositionLocalOf<PrimaryActionColors?> { null }

@Composable
fun primaryActionColors(): PrimaryActionColors = LocalPrimaryActionColors.current
    ?: defaultActionColors(GlasenseTheme.darkTheme)
