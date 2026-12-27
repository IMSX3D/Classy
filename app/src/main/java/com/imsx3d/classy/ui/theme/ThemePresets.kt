package com.imsx3d.classy.ui.theme

import androidx.annotation.StringRes
import com.imsx3d.classy.R

data class ThemePreset(
    val key: String,
    @StringRes val nameRes: Int,
    val light: WakeUpColorScheme,
    val dark: WakeUpColorScheme
)

object ThemePresets {
    const val KEY_DEFAULT = "default"
    const val KEY_SPRING = "spring"
    const val KEY_OCEAN = "ocean"
    const val KEY_PEACH = "peach"
    const val KEY_SLATE = "slate"
    const val KEY_SYSTEM = "system"
    const val KEY_CLASSIC = "classic"
    const val DEFAULT_KEY = KEY_CLASSIC
    const val CUSTOM_KEY_PREFIX = "custom:"

    private fun seeded(key: String, @StringRes name: Int, seed: Long) =
        ThemePreset(key,name,SeededPalette.derive(seed.toInt(),false),SeededPalette.derive(seed.toInt(),true))

    val Ocean = seeded(KEY_OCEAN, R.string.theme_name_ocean, 0xff007AFF)
    val Indigo = seeded("indigo", R.string.theme_name_indigo, 0xff5856D6)
    val Purple = seeded("purple", R.string.theme_name_purple, 0xffAF52DE)
    val Peach = seeded(KEY_PEACH, R.string.theme_name_peach, 0xffFF2D55)
    val Red = seeded("red", R.string.theme_name_red, 0xffFF3B30)
    val Orange = seeded("orange", R.string.theme_name_orange, 0xffFF9500)
    val Yellow = seeded("yellow", R.string.theme_name_yellow, 0xffFFCC00)
    val Spring = seeded(KEY_SPRING, R.string.theme_name_spring, 0xff34C759)
    val Teal = seeded("teal", R.string.theme_name_teal, 0xff00A39E)
    val Slate = seeded(KEY_SLATE, R.string.theme_name_slate, 0xff606064).let {
        it.copy(
            light = it.light.copy(primary = SurfaceLadder.neutral(20.0)),
            dark = it.dark.copy(
                primary = SurfaceLadder.neutral(60.0),
                onPrimary = SurfaceLadder.neutral(15.0),
            ),
        )
    }
    val Classic = ThemePreset(KEY_CLASSIC,R.string.theme_name_classic,
        DefaultUiPalette.create(false).themeScheme(false), DefaultUiPalette.create(true).themeScheme(true))
    val Default = ThemePreset(KEY_DEFAULT, R.string.theme_name_default, Classic.light, Classic.dark)
    val selectable = listOf(Classic, Ocean, Indigo, Purple, Peach, Red, Orange, Yellow, Spring, Teal, Slate)
    val all = selectable + Default

    fun requireBuiltin(source: AppearanceScheme.ThemeColor.Builtin): ThemePreset =
        requireNotNull(all.firstOrNull { it.key==source.key }) { "Unregistered builtin palette: ${source.key}" }

    internal fun selectedBuiltin(key: String, sdk: Int, hasCustom: Boolean): ThemePreset? = when {
        key == KEY_SYSTEM && sdk >= 31 -> null
        key.startsWith(CUSTOM_KEY_PREFIX) && hasCustom -> null
        else -> byKey(key)
    }

    fun byKey(key: String?): ThemePreset =
        selectable.firstOrNull { it.key==key } ?: Classic
}
