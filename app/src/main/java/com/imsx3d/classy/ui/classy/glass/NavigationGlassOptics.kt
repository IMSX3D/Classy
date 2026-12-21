package com.imsx3d.classy.ui.classy.glass

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

enum class NavigationGlassOptics {
    Original, SofterSource, CompactRefraction, ProcessedSurface;

    fun surface(spec: GlassSpec): GlassSpec = when (this) {
        Original -> spec
        SofterSource -> spec.copy(blur = maxOf(spec.blur, 8.dp))
        CompactRefraction -> spec.copy(
            refractionHeight = minOf(spec.refractionHeight, 6.dp),
            refractionAmount = minOf(spec.refractionAmount, 8.dp),
        )
        ProcessedSurface -> spec.copy(blur = maxOf(spec.blur, 16.dp))
    }
}

val LocalNavigationGlassOptics = staticCompositionLocalOf { NavigationGlassOptics.ProcessedSurface }

enum class DropletProbe { All, NoLens, NoHighlight, NoShadow, NoSampling, ClampedBlur, PaddedBlur }
val LocalDropletProbe = staticCompositionLocalOf { DropletProbe.All }
