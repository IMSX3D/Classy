package com.imsx3d.classy.ui.classy.glass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.imsx3d.classy.util.CourseColorUtil

object GlassForegroundPolicy {
    private const val SAMPLED_TEXT_TARGET = 4.75f
    fun contrast(ink: Color, surface: Color): Float =
        CourseColorUtil.contrastRatio(ink.compositeOver(surface), surface)

    fun primary(surface: Color): Color =
        if (contrast(Color.Black, surface) >= contrast(Color.White, surface)) Color.Black else Color.White

    fun secondary(primary: Color, surface: Color): Color =
        listOf(.6f, .8f, 1f).map { primary.copy(alpha = it) }
            .firstOrNull { contrast(it, surface) >= 4.5f } ?: primary

    fun selected(accent: Color, primary: Color, surface: Color): Color =
        if (contrast(accent, surface) >= 4.5f) accent else primary

    private fun lowest(ink: Color, surfaces: List<Color>): Float = surfaces.minOf { contrast(ink, it) }

    fun primary(surfaces: List<Color>): Color =
        if (lowest(Color.Black, surfaces) >= lowest(Color.White, surfaces)) Color.Black else Color.White

    fun secondary(primary: Color, surfaces: List<Color>): Color =
        listOf(.6f, .8f, 1f).map { primary.copy(alpha = it) }
            .firstOrNull { lowest(it, surfaces) >= SAMPLED_TEXT_TARGET } ?: primary

    fun selected(accent: Color, primary: Color, surfaces: List<Color>): Color =
        if (lowest(accent, surfaces) >= SAMPLED_TEXT_TARGET) accent else primary
}
