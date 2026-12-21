package com.imsx3d.classy.ui.theme

import androidx.compose.ui.graphics.Color
import com.imsx3d.classy.util.hct.Hct

internal object SeededPalette {
    fun derive(argb: Int,dark: Boolean): WakeUpColorScheme {
        val seed=Hct.fromInt(argb)
        return deriveTonalScheme(dark) { group,tone ->
            val (h,c)=when(group) {
                "primary" -> seed.hue to seed.chroma
                "secondary" -> seed.hue to seed.chroma/3.0
                "tertiary" -> (seed.hue+60.0)%360.0 to seed.chroma/2.0
                "neutral" -> seed.hue to 4.0
                "neutralVariant" -> seed.hue to 8.0
                else -> error("Unknown tone group: $group")
            }
            Color(Hct.from(h,c,tone.toDouble()).toInt())
        }
    }
}

private fun deriveTonalScheme(dark: Boolean, color: (String,Int)->Color): WakeUpColorScheme {
        fun p(t: Double) = color("primary",t.toInt())
        fun s(t: Double) = color("secondary",t.toInt())
        fun t(tone: Double) = color("tertiary",tone.toInt())
        fun n(tone: Double) = color("neutral",tone.toInt())
        val template = if (dark) DarkScheme else LightScheme
        val on = if (dark) 20.0 else 100.0
        val container = if (dark) 30.0 else 90.0
        val onContainer = if (dark) 90.0 else 10.0
        return template.copy(
            background = n(if (dark) 10.0 else 99.0),
            surface = n(if (dark) 10.0 else 99.0),
            surfaceContainerLowest = n(if (dark) 0.0 else 100.0),
            surfaceContainerLow = n(if (dark) 10.0 else 95.0),
            surfaceContainer = n(if (dark) 10.0 else 95.0),
            surfaceContainerHigh = n(if (dark) 20.0 else 90.0),
            surfaceContainerHighest = n(if (dark) 30.0 else 90.0),
            surfaceVariant = color("neutralVariant",if (dark) 30 else 90),
            primary = p(if (dark) 82.0 else 40.0), onPrimary = p(on),
            primaryContainer = p(container), onPrimaryContainer = p(onContainer),
            secondary = s(if (dark) 80.0 else 40.0), onSecondary = s(on),
            secondaryContainer = s(container), onSecondaryContainer = s(onContainer),
            tertiary = t(if (dark) 80.0 else 40.0), onTertiary = t(on),
            tertiaryContainer = t(container), onTertiaryContainer = t(onContainer),
            onBackground = n(if (dark) 95.0 else 10.0), onSurface = n(if (dark) 95.0 else 10.0),
            onSurfaceVariant = n(if (dark) 80.0 else 40.0),
            outline = n(if (dark) 60.0 else 50.0), outlineVariant = n(if (dark) 30.0 else 80.0),
        )
}
