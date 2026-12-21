package com.imsx3d.classy.ui.classy.glass

import androidx.compose.runtime.staticCompositionLocalOf

internal enum class RenderIsolation(val key: String) {
    CourseBacking("course-backing"), HeaderGlass("header-glass"),
    SelectedDay("selected-day"), Navigation("navigation"), HeaderFade("header-fade"),
    NavigationRefraction("navigation-refraction"),
}

internal val LocalRenderIsolation = staticCompositionLocalOf { emptySet<RenderIsolation>() }
