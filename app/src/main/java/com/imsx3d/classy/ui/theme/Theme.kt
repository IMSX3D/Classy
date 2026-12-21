package com.imsx3d.classy.ui.theme

import com.imsx3d.classy.ui.classy.ClassyShapes
import android.os.Build
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.classy.classyGlasenseColors
import com.imsx3d.classy.util.AppPrefs

data class WakeUpColorScheme(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,

    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,

    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,

    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,

    val outline: Color,
    val outlineVariant: Color,
    val scrim: Color,

    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color
)


internal fun wakeToM3Scheme(wc: WakeUpColorScheme, dark: Boolean): androidx.compose.material3.ColorScheme =
    if (dark) {
        darkColorScheme(
            primary = wc.primary, onPrimary = wc.onPrimary, primaryContainer = wc.primaryContainer, onPrimaryContainer = wc.onPrimaryContainer,
            secondary = wc.secondary, onSecondary = wc.onSecondary, secondaryContainer = wc.secondaryContainer, onSecondaryContainer = wc.onSecondaryContainer,
            tertiary = wc.tertiary, onTertiary = wc.onTertiary, tertiaryContainer = wc.tertiaryContainer, onTertiaryContainer = wc.onTertiaryContainer,
            background = wc.background, onBackground = wc.onBackground, surface = wc.surface, onSurface = wc.onSurface,
            surfaceVariant = wc.surfaceVariant, onSurfaceVariant = wc.onSurfaceVariant,
            surfaceContainerLowest = wc.surfaceContainerLowest, surfaceContainerLow = wc.surfaceContainerLow,
            surfaceContainer = wc.surfaceContainer, surfaceContainerHigh = wc.surfaceContainerHigh, surfaceContainerHighest = wc.surfaceContainerHighest,
            outline = wc.outline, outlineVariant = wc.outlineVariant, scrim = wc.scrim,
            error = wc.error, onError = wc.onError, errorContainer = wc.errorContainer, onErrorContainer = wc.onErrorContainer
        )
    } else {
        lightColorScheme(
            primary = wc.primary, onPrimary = wc.onPrimary, primaryContainer = wc.primaryContainer, onPrimaryContainer = wc.onPrimaryContainer,
            secondary = wc.secondary, onSecondary = wc.onSecondary, secondaryContainer = wc.secondaryContainer, onSecondaryContainer = wc.onSecondaryContainer,
            tertiary = wc.tertiary, onTertiary = wc.onTertiary, tertiaryContainer = wc.tertiaryContainer, onTertiaryContainer = wc.onTertiaryContainer,
            background = wc.background, onBackground = wc.onBackground, surface = wc.surface, onSurface = wc.onSurface,
            surfaceVariant = wc.surfaceVariant, onSurfaceVariant = wc.onSurfaceVariant,
            surfaceContainerLowest = wc.surfaceContainerLowest, surfaceContainerLow = wc.surfaceContainerLow,
            surfaceContainer = wc.surfaceContainer, surfaceContainerHigh = wc.surfaceContainerHigh, surfaceContainerHighest = wc.surfaceContainerHighest,
            outline = wc.outline, outlineVariant = wc.outlineVariant, scrim = wc.scrim,
            error = wc.error, onError = wc.onError, errorContainer = wc.errorContainer, onErrorContainer = wc.onErrorContainer
        )
    }

internal fun m3SchemeToWake(s: androidx.compose.material3.ColorScheme): WakeUpColorScheme =
    WakeUpColorScheme(
        primary = s.primary, onPrimary = s.onPrimary, primaryContainer = s.primaryContainer, onPrimaryContainer = s.onPrimaryContainer,
        secondary = s.secondary, onSecondary = s.onSecondary, secondaryContainer = s.secondaryContainer, onSecondaryContainer = s.onSecondaryContainer,
        tertiary = s.tertiary, onTertiary = s.onTertiary, tertiaryContainer = s.tertiaryContainer, onTertiaryContainer = s.onTertiaryContainer,
        background = s.background, onBackground = s.onBackground, surface = s.surface, onSurface = s.onSurface,
        surfaceVariant = s.surfaceVariant, onSurfaceVariant = s.onSurfaceVariant,
        surfaceContainerLowest = s.surfaceContainerLowest, surfaceContainerLow = s.surfaceContainerLow,
        surfaceContainer = s.surfaceContainer, surfaceContainerHigh = s.surfaceContainerHigh, surfaceContainerHighest = s.surfaceContainerHighest,
        outline = s.outline, outlineVariant = s.outlineVariant, scrim = s.scrim,
        error = s.error, onError = s.onError, errorContainer = s.errorContainer, onErrorContainer = s.onErrorContainer
    )

val LightScheme = DefaultUiPalette.create(false).themeScheme(false)
val DarkScheme = DefaultUiPalette.create(true).themeScheme(true)

data class CoursePalette(
    val primary: Color
)

val LightCoursePalette = CoursePalette(
    primary = LightScheme.primaryContainer
)

val DarkCoursePalette = CoursePalette(
    primary = DarkScheme.primaryContainer
)

val LocalCoursePalette = staticCompositionLocalOf { LightCoursePalette }

val SleepyTypography: Typography get() = ClassyType.material

val SleepyShapes = Shapes(
    extraSmall = ClassyShapes.material(4.dp),
    small = ClassyShapes.material(8.dp),
    medium = ClassyShapes.material(12.dp),
    large = ClassyShapes.material(16.dp),
    extraLarge = ClassyShapes.material(28.dp)
)

object SleepyTheme {

    val palette: CoursePalette
        @Composable
        @ReadOnlyComposable
        get() = LocalCoursePalette.current

    val shapes: Shapes
        @Composable
        @ReadOnlyComposable
        get() = SleepyShapes

    val typography: Typography
        @Composable
        @ReadOnlyComposable
        get() = ClassyType.material

    object Alpha {
        const val highContent = 0.8f

        const val hairline = 0.3f

        const val tinted = 0.12f

        const val inactive = 0.6f
    }

    val fieldShape: CornerBasedShape
        get() = SleepyShapes.large

    object Buttons {
        val regularHeight = 48.dp
        val ctaHeight = 56.dp
        val shape: CornerBasedShape
            get() = SleepyShapes.large
    }

    @Composable
    fun fieldColors(search: Boolean = false, enabledProxy: Boolean = false, inlineRow: Boolean = false): TextFieldColors {
        val c = MaterialTheme.colorScheme
        val defaultPalette = LocalDefaultUiPalette.current
        val host = LocalFieldHost.current ?: defaultPalette?.surfaces?.base ?: c.background
        val dark = com.nevoit.glasense.theme.GlasenseTheme.darkTheme
        val defaultUi = defaultPalette != null
        val fill = androidx.compose.runtime.remember(host, dark, search, defaultUi, inlineRow, enabledProxy) {
            if (inlineRow) FieldSurface(host, host) else fieldSurface(host, dark, search, defaultUi, pickerProxy = enabledProxy)
        }
        val container = if (inlineRow) Color.Transparent else fill.resting
        val text = fieldInk(c.onSurface, c.onSurfaceVariant, fill.resting)
        val secondary = fieldInk(c.onSurfaceVariant, text, fill.resting)
        val cursor = fieldInk(c.primary, text, fill.resting, host)
        val error = fieldInk(c.error, com.imsx3d.classy.ui.classy.ClassyTheme.colors.errorContent, fill.resting, host)
        val disabledText = if (enabledProxy) text else text.copy(alpha = .58f).compositeOver(fill.disabled)
        val disabledLabel = if (enabledProxy) secondary else secondary.copy(alpha = .58f).compositeOver(fill.disabled)
        return TextFieldDefaults.colors(
            focusedTextColor = text,
            unfocusedTextColor = text,
            errorTextColor = text,
            disabledTextColor = disabledText,
            focusedLabelColor = secondary,
            unfocusedLabelColor = secondary,
            errorLabelColor = error,
            disabledLabelColor = disabledLabel,
            focusedPlaceholderColor = secondary,
            unfocusedPlaceholderColor = secondary,
            errorPlaceholderColor = secondary,
            disabledPlaceholderColor = disabledLabel,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
            cursorColor = cursor,
            errorCursorColor = error,
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            disabledContainerColor = if (inlineRow || enabledProxy) container else fill.disabled,
            errorContainerColor = container,
            focusedSupportingTextColor = secondary,
            unfocusedSupportingTextColor = secondary,
            errorSupportingTextColor = error,
            focusedTrailingIconColor = secondary,
            unfocusedTrailingIconColor = secondary,
            disabledTrailingIconColor = disabledLabel,
            focusedLeadingIconColor = secondary,
            unfocusedLeadingIconColor = secondary,
            disabledLeadingIconColor = disabledLabel
        )
    }
}

internal val LocalThemeSchemePreview = staticCompositionLocalOf<WakeUpColorScheme?> { null }
internal val LocalCustomPreview = staticCompositionLocalOf { false }
internal val LocalHasCustomTheme = staticCompositionLocalOf { false }

@Composable
fun SleepyThemeProvider(
    darkTheme: Boolean = false,
    themeKey: String = ThemePresets.DEFAULT_KEY,
    customThemeVersion: String = "",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val resolved = androidx.compose.runtime.remember(context,themeKey,darkTheme,customThemeVersion) {
        resolveTheme(context,themeKey,darkTheme)
    }
    val preview = LocalThemeSchemePreview.current
    val wc = preview ?: resolved.source
    val palette = if (darkTheme) DarkCoursePalette else LightCoursePalette
    val customColors = if (preview != null) LocalCustomPreview.current else resolved.custom
    val builtinPreset = if (preview != null) {
        ThemePresets.all.any { it.light == preview || it.dark == preview }
    } else resolved.builtinPreset
    val ladder = androidx.compose.runtime.remember(darkTheme, customColors, builtinPreset) {
        if (customColors || !builtinPreset) null else DefaultUiPalette.create(darkTheme).surfaces
    }
    val bridge = androidx.compose.runtime.remember(wc, darkTheme, ladder, customColors) {
        bridgeAppearanceTheme(wc, darkTheme, ladder, customColors)
    }
    val glColors = bridge.glasense
    val m3Scheme = bridge.material

    val inheritedDensity = androidx.compose.ui.platform.LocalDensity.current
    val fontSize = com.imsx3d.classy.util.AppPrefs.getAppFontSize(context)
    val textDensity = if (fontSize.custom) androidx.compose.ui.unit.Density(inheritedDensity.density, fontSize.scale)
        else inheritedDensity
    CompositionLocalProvider(LocalCoursePalette provides palette,
        LocalHasCustomTheme provides (resolved.custom && preview == null),
        LocalPrimaryActionColors provides androidx.compose.runtime.remember(wc, darkTheme) {
            resolvePrimaryActionColors(wc, darkTheme)
        },
        LocalSurfaceLadder provides ladder,
        LocalResolvedMaterialScheme provides m3Scheme,
        androidx.compose.material3.LocalTonalElevationEnabled provides (ladder == null),
        androidx.compose.ui.platform.LocalDensity provides textDensity) {
      com.nevoit.glasense.theme.GlasenseTheme(
          darkTheme = darkTheme,
          colors = glColors,
          specs = com.imsx3d.classy.ui.classy.ClassyShapes.glasenseSpecs,
          type = com.imsx3d.classy.ui.classy.ClassyType.glasense
      ) {
        val activity = context as? androidx.activity.ComponentActivity
        if (activity != null) {
            androidx.compose.runtime.DisposableEffect(darkTheme) {
                val lightScrim = android.graphics.Color.argb(0, 0, 0, 0)
                val style = androidx.activity.SystemBarStyle.auto(lightScrim, lightScrim) {
                    darkTheme
                }
                activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
        }
        MaterialExpressiveTheme(
            colorScheme = m3Scheme,
            motionScheme = MotionScheme.expressive(),
            shapes = SleepyShapes,
            typography = ClassyType.material,
            content = content,
        )
      }
    }
}
