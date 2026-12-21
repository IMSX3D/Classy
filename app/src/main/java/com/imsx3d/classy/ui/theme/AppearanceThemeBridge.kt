package com.imsx3d.classy.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import com.imsx3d.classy.ui.classy.classyGlasenseColors
import com.nevoit.glasense.theme.GlasenseColors

internal data class AppearanceThemeBridge(val glasense: GlasenseColors, val material: ColorScheme)

internal fun bridgeAppearanceTheme(source: WakeUpColorScheme, dark: Boolean, ladder: SurfaceLadder?, custom: Boolean = false): AppearanceThemeBridge {
    val old = classyGlasenseColors(dark).copy(primary = source.primary, activeTrack = source.primary)
    if (custom) {
        val colors = old.copy(
            onPrimary = source.onPrimary, background = source.background, pageBackground = source.background,
            cardBackground = source.surfaceContainerLowest, elevatedPageBackground = source.surfaceContainer,
            elevatedCardBackground = source.surfaceContainerHigh, content = source.onSurface,
            contentVariant = source.onSurfaceVariant,
        )
        return AppearanceThemeBridge(colors, wakeToM3Scheme(source, dark))
    }
    if (ladder == null) return AppearanceThemeBridge(old, legacyGlasenseM3Scheme(old, dark))
    val s = ladder.applyTo(source)
    val g = old.copy(
        background = ladder.base, pageBackground = ladder.base, cardBackground = ladder.card,
        elevatedPageBackground = ladder.floating, elevatedCardBackground = ladder.floating,
        content = s.onSurface, contentVariant = s.onSurfaceVariant, onPrimary = s.onPrimary,
        inactiveTrack = ladder.recessed, activeThumb = ladder.floating, inactiveThumb = ladder.floating,
        segmentedControlBackground = ladder.recessed, onSegmentedControlBackground = s.onSurfaceVariant,
        segmentedControlIndicator = ladder.card, onSegmentedControlIndicator = s.onSurface,
    )
    return AppearanceThemeBridge(g, wakeToM3Scheme(s, dark).copy(
        surfaceDim = ladder.base, surfaceBright = ladder.floating,
        inverseSurface = s.onSurface, inverseOnSurface = ladder.base, inversePrimary = s.primary,
        primaryFixed = s.primaryContainer, primaryFixedDim = s.primary,
        onPrimaryFixed = s.onPrimaryContainer, onPrimaryFixedVariant = s.onPrimary,
        secondaryFixed = s.secondaryContainer, secondaryFixedDim = s.secondary,
        onSecondaryFixed = s.onSecondaryContainer, onSecondaryFixedVariant = s.onSecondary,
        tertiaryFixed = s.tertiaryContainer, tertiaryFixedDim = s.tertiary,
        onTertiaryFixed = s.onTertiaryContainer, onTertiaryFixedVariant = s.onTertiary,
    ))
}

internal val LocalResolvedMaterialScheme = staticCompositionLocalOf<ColorScheme?> { null }
