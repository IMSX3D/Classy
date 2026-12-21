package com.imsx3d.classy.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.util.hct.Hct
import com.imsx3d.classy.data.CustomTheme
import kotlin.math.abs
import kotlin.math.roundToInt

object CustomSchemeDeriver {

    private const val SURFACE_CHROMA_MAX = 48.0

    fun derive(theme: CustomTheme, isDark: Boolean): WakeUpColorScheme {
        val template = if (isDark) DarkScheme else LightScheme
        val primaryRoles = SeededPalette.derive((parseHex(theme.primary) ?: template.primary).toArgb(), isDark)
        val secondaryRoles = SeededPalette.derive((parseHex(theme.secondary) ?: template.secondary).toArgb(), isDark)
        val tertiaryRoles = SeededPalette.derive((parseHex(theme.tertiary) ?: template.tertiary).toArgb(), isDark)
        val surfaceHue = normalizeHue(theme.surfaceHue)
        val surfaceChroma = (theme.surfaceChroma.coerceIn(0.0, SURFACE_CHROMA_MAX)).toFloat() / 100f

        val derivedPrimary = parseHex(theme.primary)?.let {
            val seed = Hct.fromInt(it.toArgb())
            val tone = if (isDark) seed.tone.coerceIn(76.0, 90.0) else seed.tone.coerceIn(26.0, 44.0)
            Color(Hct.from(seed.hue, seed.chroma, tone).toInt())
        } ?: template.primary
        val derivedSecondary = secondaryRoles.primary
        val derivedTertiary = tertiaryRoles.primary

        return WakeUpColorScheme(
            primary = derivedPrimary,
            onPrimary = if (isDark) Color.Black else Color.White,
            primaryContainer = primaryRoles.primaryContainer,
            onPrimaryContainer = primaryRoles.onPrimaryContainer,

            secondary = derivedSecondary,
            onSecondary = adaptOn(derivedSecondary),
            secondaryContainer = secondaryRoles.primaryContainer,
            onSecondaryContainer = secondaryRoles.onPrimaryContainer,

            tertiary = derivedTertiary,
            onTertiary = adaptOn(derivedTertiary),
            tertiaryContainer = tertiaryRoles.primaryContainer,
            onTertiaryContainer = tertiaryRoles.onPrimaryContainer,

            background = deriveSurface(template.background, surfaceHue, surfaceChroma),
            onBackground = deriveSurface(template.onBackground, surfaceHue, surfaceChroma),
            surface = deriveSurface(template.surface, surfaceHue, surfaceChroma),
            onSurface = deriveSurface(template.onSurface, surfaceHue, surfaceChroma),
            surfaceVariant = deriveSurface(template.surfaceVariant, surfaceHue, surfaceChroma),
            onSurfaceVariant = deriveSurface(template.onSurfaceVariant, surfaceHue, surfaceChroma),
            surfaceContainerLowest = deriveSurface(template.surfaceContainerLowest, surfaceHue, surfaceChroma),
            surfaceContainerLow = deriveSurface(template.surfaceContainerLow, surfaceHue, surfaceChroma),
            surfaceContainer = deriveSurface(template.surfaceContainer, surfaceHue, surfaceChroma),
            surfaceContainerHigh = deriveSurface(template.surfaceContainerHigh, surfaceHue, surfaceChroma),
            surfaceContainerHighest = deriveSurface(template.surfaceContainerHighest, surfaceHue, surfaceChroma),

            outline = deriveSurface(template.outline, surfaceHue, surfaceChroma),
            outlineVariant = deriveSurface(template.outlineVariant, surfaceHue, surfaceChroma),
            scrim = template.scrim,

            error = template.error,
            onError = template.onError,
            errorContainer = template.errorContainer,
            onErrorContainer = template.onErrorContainer
        )
    }


    private fun deriveSurface(templateColor: Color, surfaceHue: Float, surfaceChroma: Float): Color {
        val (_, _, v) = rgbToHsv(templateColor.red, templateColor.green, templateColor.blue)
        return hsvToColor(surfaceHue, surfaceChroma, v)
    }

    private fun adaptOn(derivedBase: Color): Color =
        if (derivedBase.luminance() < 0.5f) Color.White else Color.Black


    fun parseHex(hex: String): Color? {
        val s = hex.trim()
        if (s.length != 7 && s.length != 9) return null
        if (!s.startsWith("#")) return null
        val body = s.substring(1)
        return try {
            val value = body.toLong(16)
            val argb = if (body.length == 6) (0xFF000000L or value) else value
            Color(argb.toInt())
        } catch (_: NumberFormatException) {
            null
        }
    }


    fun rgbToHsv(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val max = maxOf(r, g, b).coerceIn(0f, 1f)
        val min = minOf(r, g, b).coerceIn(0f, 1f)
        val d = max - min
        val s = if (max <= 0f) 0f else d / max
        if (d < 1e-6f) return Triple(0f, s, max)
        val h = when (max) {
            r -> 60f * (((g - b) / d) % 6f)
            g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }
        return Triple(if (h < 0) h + 360f else h, s.coerceIn(0f, 1f), max)
    }

    fun hsvToColor(h: Float, s: Float, v: Float): Color {
        val hh = normalizeHue(h.toDouble()).toFloat()
        val ss = s.coerceIn(0f, 1f)
        val vv = v.coerceIn(0f, 1f)
        val c = vv * ss
        val x = c * (1f - abs((hh / 60f) % 2f - 1f))
        val m = vv - c
        val (r1, g1, b1) = when {
            hh < 60f -> Triple(c, x, 0f)
            hh < 120f -> Triple(x, c, 0f)
            hh < 180f -> Triple(0f, c, x)
            hh < 240f -> Triple(0f, x, c)
            hh < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            ((r1 + m) * 255f).roundToInt().coerceIn(0, 255),
            ((g1 + m) * 255f).roundToInt().coerceIn(0, 255),
            ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        )
    }

    fun normalizeHue(h: Double): Float {
        if (h.isNaN() || h.isInfinite()) return 0f
        val m = h % 360.0
        return (if (m < 0) m + 360.0 else m).toFloat()
    }

    fun hueOf(c: Color): Float? {
        val (h, s, _) = rgbToHsv(c.red, c.green, c.blue)
        return if (s < 1e-4f) null else h
    }

    private fun Color.luminance(): Float = 0.299f * red + 0.587f * green + 0.114f * blue
}
