package com.imsx3d.classy.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import com.imsx3d.classy.data.CustomTheme
import com.imsx3d.classy.data.CustomThemeStore

internal data class ResolvedTheme(
    val source: WakeUpColorScheme,
    val classic: Boolean,
    val custom: Boolean = false,
    val builtinPreset: Boolean = false,
)

internal fun resolveTheme(key: String?,dark: Boolean,sdk: Int,
    custom: (String)->CustomTheme?,dynamic: ()->WakeUpColorScheme): ResolvedTheme {
    if(key==ThemePresets.KEY_SYSTEM && sdk>=31) return ResolvedTheme(dynamic(),false)
    if(key?.startsWith(ThemePresets.CUSTOM_KEY_PREFIX)==true) {
        custom(key.removePrefix(ThemePresets.CUSTOM_KEY_PREFIX))?.let {
            return ResolvedTheme(CustomSchemeDeriver.derive(it,dark),false,custom = true)
        }
    }
    val preset=ThemePresets.byKey(key)
    return ResolvedTheme(if(dark)preset.dark else preset.light,preset.key==ThemePresets.KEY_CLASSIC,builtinPreset = true)
}

internal fun resolveTheme(context: Context,key: String?,dark: Boolean): ResolvedTheme =
    resolveTheme(key,dark,Build.VERSION.SDK_INT,
        { com.imsx3d.classy.ui.screen.studio.StudioPreferences.inlineTheme(context,it) ?: CustomThemeStore.getById(context,it) },
        {
            check(Build.VERSION.SDK_INT>=31)
            if(Build.VERSION.SDK_INT>=31)
                m3SchemeToWake(if(dark)dynamicDarkColorScheme(context) else dynamicLightColorScheme(context))
            else error("Dynamic palette is unavailable")
        })
