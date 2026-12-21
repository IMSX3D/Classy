package com.imsx3d.classy.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.nevoit.glasense.theme.GlasenseTheme
import com.nevoit.glasense.theme.tokens.Gray200
import com.nevoit.glasense.theme.tokens.Gray800

@Composable
fun glasenseM3Scheme(
    g: com.nevoit.glasense.theme.GlasenseColors = GlasenseTheme.colors,
    dark: Boolean = GlasenseTheme.darkTheme,
): ColorScheme = LocalResolvedMaterialScheme.current ?: legacyGlasenseM3Scheme(g, dark)

internal fun legacyGlasenseM3Scheme(
    g: com.nevoit.glasense.theme.GlasenseColors,
    dark: Boolean,
): ColorScheme {
    val neutralSurface = if (dark) Gray800 else Gray200
    return if (dark) {
        darkColorScheme(
            primary = g.primary,
            onPrimary = g.onPrimary,
            primaryContainer = g.primary.copy(alpha = 0.16f),
            onPrimaryContainer = g.primary,
            secondary = g.primary,
            onSecondary = g.onPrimary,
            secondaryContainer = g.primary.copy(alpha = 0.14f),
            onSecondaryContainer = g.primary,
            tertiary = g.primary,
            onTertiary = g.onPrimary,
            tertiaryContainer = g.primary.copy(alpha = 0.14f),
            onTertiaryContainer = g.primary,
            outline = g.scrimBold,
            surfaceContainerLowest = g.pageBackground,
            surfaceTint = g.primary,
            inverseSurface = g.content,
            inverseOnSurface = g.pageBackground,
            inversePrimary = g.primary,
            background = g.pageBackground,
            onBackground = g.content,
            surface = g.cardBackground,
            onSurface = g.content,
            surfaceVariant = neutralSurface,
            onSurfaceVariant = g.contentVariant,
            surfaceContainer = g.cardBackground,
            surfaceContainerLow = g.cardBackground,
            surfaceContainerHigh = g.elevatedCardBackground,
            surfaceContainerHighest = g.elevatedCardBackground,
            outlineVariant = g.scrimBold,
            error = g.error,
            onError = g.onError
        )
    } else {
        lightColorScheme(
            primary = g.primary,
            onPrimary = g.onPrimary,
            primaryContainer = g.primary.copy(alpha = 0.16f),
            onPrimaryContainer = g.primary,
            secondary = g.primary,
            onSecondary = g.onPrimary,
            secondaryContainer = g.primary.copy(alpha = 0.14f),
            onSecondaryContainer = g.primary,
            tertiary = g.primary,
            onTertiary = g.onPrimary,
            tertiaryContainer = g.primary.copy(alpha = 0.14f),
            onTertiaryContainer = g.primary,
            outline = g.scrimBold,
            surfaceContainerLowest = g.pageBackground,
            surfaceTint = g.primary,
            inverseSurface = g.content,
            inverseOnSurface = g.pageBackground,
            inversePrimary = g.primary,
            background = g.pageBackground,
            onBackground = g.content,
            surface = g.cardBackground,
            onSurface = g.content,
            surfaceVariant = neutralSurface,
            onSurfaceVariant = g.contentVariant,
            surfaceContainer = g.cardBackground,
            surfaceContainerLow = g.cardBackground,
            surfaceContainerHigh = g.elevatedCardBackground,
            surfaceContainerHighest = g.elevatedCardBackground,
            outlineVariant = g.scrimBold,
            error = g.error,
            onError = g.onError
        )
    }
}
