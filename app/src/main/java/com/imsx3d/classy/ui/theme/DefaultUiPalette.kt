package com.imsx3d.classy.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.imsx3d.classy.data.ScheduleBackgroundStore
import com.imsx3d.classy.ui.classy.background.LocalBackgroundDraft
import com.imsx3d.classy.ui.classy.background.LocalScheduleScenePreview
import com.imsx3d.classy.ui.classy.background.ScheduleBackgroundPreferences
import com.imsx3d.classy.ui.classy.SceneAccentStyle
import com.imsx3d.classy.ui.classy.background.BackgroundMode
import com.imsx3d.classy.ui.classy.glass.ClassyMaterial
import com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.screen.studio.StudioBackground
import com.imsx3d.classy.ui.screen.studio.StudioJson
import com.imsx3d.classy.ui.screen.studio.StudioPreferences
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.hct.Hct
import com.nevoit.glasense.theme.GlasenseTheme

internal data class DefaultUiPalette(
    val surfaces: SurfaceLadder,
    val text: Color,
    val secondaryText: Color,
    val divider: Color,
    val groupOutline: Color,
    val navigationControlSurface: Color,
    val navigationControlOutline: Color,
    val navigationControlActive: Color,
    val selection: Color,
    val timeAccent: Color,
    val unfilledTrack: Color,
    val gridDaySelection: Color,
) {
    fun themeScheme(dark: Boolean): WakeUpColorScheme {
        val accent = SurfaceLadder.neutral(if (dark) 78.0 else 38.0)
        val onAccent = defaultActionColors(dark).content
        val accentContainer = SurfaceLadder.neutral(if (dark) 27.0 else 92.0)
        val onAccentContainer = SurfaceLadder.neutral(if (dark) 89.0 else 23.0)
        return WakeUpColorScheme(
            primary = accent, onPrimary = onAccent,
            primaryContainer = accentContainer, onPrimaryContainer = onAccentContainer,
            secondary = accent, onSecondary = onAccent,
            secondaryContainer = accentContainer, onSecondaryContainer = onAccentContainer,
            tertiary = accent, onTertiary = onAccent,
            tertiaryContainer = accentContainer, onTertiaryContainer = onAccentContainer,
            background = surfaces.base, onBackground = text,
            surface = surfaces.card, onSurface = text,
            surfaceVariant = surfaces.recessed, onSurfaceVariant = secondaryText,
            surfaceContainerLowest = surfaces.recessed, surfaceContainerLow = surfaces.base,
            surfaceContainer = surfaces.card, surfaceContainerHigh = surfaces.floating,
            surfaceContainerHighest = surfaces.floating,
            scrim = Color.Black,
            error = Color(if (dark) 0xFFF2B8B5 else 0xFFB3261E),
            onError = Color(if (dark) 0xFF601410 else 0xFFFFFFFF),
            errorContainer = Color(if (dark) 0xFF8C1D18 else 0xFFF9DEDC),
            onErrorContainer = Color(if (dark) 0xFFF9DEDC else 0xFF410E0B),
            outline = groupOutline, outlineVariant = divider,
        )
    }

    fun settingsScheme(inherited: ColorScheme): ColorScheme = inherited.copy(
        background = surfaces.base,
        onBackground = text,
        onSurface = text,
        onSurfaceVariant = secondaryText,
        outlineVariant = divider,
    )

    fun scheduleDisplayScheme(inherited: ColorScheme): ColorScheme = settingsScheme(inherited).copy(
        primary = text,
        outline = unfilledTrack,
        secondaryContainer = selection,
        onSecondaryContainer = text,
    )

    fun appearanceSettingsScheme(inherited: ColorScheme): ColorScheme = settingsScheme(inherited).copy(
        surface = surfaces.card,
        surfaceContainerLowest = surfaces.card,
        surfaceContainerLow = surfaces.card,
        surfaceContainer = surfaces.card,
        surfaceContainerHigh = surfaces.card,
        surfaceContainerHighest = surfaces.card,
    )

    companion object {
        private fun canvas(dark: Boolean): Color = SurfaceLadder.neutral(if (dark) 3.0 else 99.0)

        fun forScheduleDisplay(dark: Boolean): DefaultUiPalette = create(dark).copy(
            surfaces = SurfaceLadder(
                recessed = SurfaceLadder.neutral(if (dark) 12.0 else 94.0),
                base = canvas(dark),
                card = SurfaceLadder.neutral(if (dark) 22.0 else 100.0),
                floating = SurfaceLadder.neutral(if (dark) 27.0 else 100.0),
            ),
            secondaryText = SurfaceLadder.neutral(if (dark) 81.0 else 40.0),
            divider = SurfaceLadder.neutral(if (dark) 30.0 else 93.0),
            groupOutline = SurfaceLadder.neutral(if (dark) 34.0 else 90.0),
            selection = SurfaceLadder.neutral(if (dark) 34.0 else 93.0),
            unfilledTrack = SurfaceLadder.neutral(if (dark) 54.0 else 58.0),
        )

        fun create(dark: Boolean): DefaultUiPalette = DefaultUiPalette(
            surfaces = SurfaceLadder(
                recessed = SurfaceLadder.neutral(if (dark) 4.0 else 94.0),
                base = canvas(dark),
                card = SurfaceLadder.neutral(if (dark) 17.0 else 100.0),
                floating = SurfaceLadder.neutral(if (dark) 21.0 else 100.0),
            ),
            text = SurfaceLadder.neutral(if (dark) 94.0 else 12.0),
            secondaryText = SurfaceLadder.neutral(if (dark) 72.0 else 40.0),
            divider = SurfaceLadder.neutral(if (dark) 24.0 else 86.0),
            groupOutline = SurfaceLadder.neutral(if (dark) 27.0 else 89.0),
            navigationControlSurface = SurfaceLadder.neutral(if (dark) 4.5 else 100.0),
            navigationControlOutline = SurfaceLadder.neutral(if (dark) 14.0 else 93.0),
            navigationControlActive = SurfaceLadder.neutral(if (dark) 17.0 else 94.0),
            selection = SurfaceLadder.neutral(if (dark) 22.0 else 88.0),
            timeAccent = Color(Hct.from(235.0, 48.0, if (dark) 78.0 else 38.0).toInt()),
            unfilledTrack = SurfaceLadder.neutral(if (dark) 26.0 else 84.0),
            gridDaySelection = SurfaceLadder.neutral(if (dark) 10.0 else 98.0),
        )
    }
}

internal val LocalDefaultUiPalette = staticCompositionLocalOf<DefaultUiPalette?> { null }

internal val LocalDefaultLightNavigationPalette = staticCompositionLocalOf<DefaultUiPalette?> { null }

@Composable
internal fun DefaultUiPalette?.lightNavigationPalette(): DefaultUiPalette? =
    takeUnless { GlasenseTheme.darkTheme || LocalClassyGlass.current?.highContrast == true }

@Composable
internal fun mineGroupPalette(): DefaultUiPalette? =
    if (LocalDefaultUiPalette.current != null && !GlasenseTheme.darkTheme) {
        remember { DefaultUiPalette.forScheduleDisplay(dark = false) }
    } else null

private val pageAppearanceKeys = setOf(AppPrefs.KEY_THEME, AppPrefs.KEY_SCENE_ACCENT, StudioPreferences.BACKGROUND)

private val navigationAppearanceKeys = pageAppearanceKeys + setOf(
    AppPrefs.KEY_DOCK_MATERIAL, AppPrefs.KEY_LIQUID_GLASS,
    AppPrefs.KEY_DOCK_CLARITY, AppPrefs.KEY_DOCK_THEME_TINT, AppPrefs.KEY_FROSTED_FINISH,
    StudioPreferences.SESSION,
)

internal fun isDefaultUiScene(
    values: Map<String, *>,
    hasBackgroundPreferences: Boolean,
    hasSavedImage: Boolean,
): Boolean {
    if (hasBackgroundPreferences || hasSavedImage) return false
    if (AppPrefs.KEY_THEME in values && values[AppPrefs.KEY_THEME] !in
        setOf(ThemePresets.KEY_CLASSIC, ThemePresets.KEY_DEFAULT)) return false
    if (AppPrefs.KEY_SCENE_ACCENT in values && values[AppPrefs.KEY_SCENE_ACCENT] != SceneAccentStyle.Mixed.key) return false
    if (StudioPreferences.BACKGROUND !in values) return true
    val raw = values[StudioPreferences.BACKGROUND] as? String ?: return false
    return runCatching { StudioJson.format.decodeFromString<StudioBackground>(raw) }.getOrNull()
        ?.withoutDecorativeMode()?.let { it.mode == BackgroundMode.None.key && it.params.localRef == null } == true
}

internal fun isDefaultNavigationUiScene(
    values: Map<String, *>,
    hasBackgroundPreferences: Boolean,
    hasSavedImage: Boolean,
    requested: ClassyMaterial?,
    allowLegacyNeutralScene: Boolean,
): Boolean {
    if (requested != null && requested != ClassyMaterial.Solid) return false
    if (!isDefaultUiScene(values, hasBackgroundPreferences, hasSavedImage)) return false
    if (StudioPreferences.SESSION !in values) {
        if (navigationAppearanceKeys.none { it in values }) return true
        if (!allowLegacyNeutralScene) return false
    }
    return AppPrefs.KEY_LIQUID_GLASS !in values && values[AppPrefs.KEY_DOCK_MATERIAL] == ClassyMaterialChoice.Auto.key &&
        values[AppPrefs.KEY_SCENE_ACCENT] == SceneAccentStyle.Mixed.key && StudioPreferences.BACKGROUND in values
}

@Composable
internal fun rememberDefaultUiPalette(forScheduleDisplay: Boolean = false): DefaultUiPalette? =
    rememberEligibleUiPalette(forScheduleDisplay, navigation = false)

@Composable
internal fun rememberDefaultNavigationUiPalette(): DefaultUiPalette? =
    rememberEligibleUiPalette(forScheduleDisplay = false, navigation = true)

@Composable
private fun rememberEligibleUiPalette(forScheduleDisplay: Boolean, navigation: Boolean): DefaultUiPalette? {
    if (LocalResolvedMaterialScheme.current == null || LocalSurfaceLadder.current == null ||
        LocalThemeSchemePreview.current != null ||
        LocalBackgroundDraft.current != null || LocalScheduleScenePreview.current != null
    ) return null

    val requested = if (navigation) LocalClassyGlass.current?.requested else null
    val context = LocalContext.current
    val prefs = remember(context) { StudioPreferences.prefs(context) }
    val background = remember(context) {
        context.getSharedPreferences(ScheduleBackgroundPreferences.FILE, Context.MODE_PRIVATE)
    }
    val imageRevision by ScheduleBackgroundStore.revision.collectAsState()
    var prefsRevision by remember(context) { mutableIntStateOf(0) }
    val appearanceKeys = if (navigation) navigationAppearanceKeys else pageAppearanceKeys
    DisposableEffect(prefs, background, appearanceKeys) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { source, key ->
            if (source == background || key == null || key in appearanceKeys) prefsRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        background.registerOnSharedPreferenceChangeListener(listener)
        prefsRevision++
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            background.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    val dark = GlasenseTheme.darkTheme
    val eligible = remember(context, prefsRevision, imageRevision, dark, requested, navigation) {
        val values = prefs.all
        val hasBackgroundPreferences = background.all.isNotEmpty()
        val hasSavedImage = runCatching { StudioPreferences.activeImage(context) != null }.getOrElse { return@remember false }
        if (navigation) isDefaultNavigationUiScene(values, hasBackgroundPreferences, hasSavedImage,
            requested, allowLegacyNeutralScene = !dark)
        else isDefaultUiScene(values, hasBackgroundPreferences, hasSavedImage)
    }
    return if (eligible) remember(dark, forScheduleDisplay) {
        if (forScheduleDisplay) DefaultUiPalette.forScheduleDisplay(dark) else DefaultUiPalette.create(dark)
    } else null
}
