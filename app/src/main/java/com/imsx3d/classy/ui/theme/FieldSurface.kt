package com.imsx3d.classy.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.util.CourseColorUtil
import com.imsx3d.classy.util.hct.Hct

internal data class FieldSurface(val resting: Color, val disabled: Color)

internal val LocalFieldHost = staticCompositionLocalOf<Color?> { null }

internal fun fieldSurface(
    host: Color, dark: Boolean, search: Boolean = false, defaultUi: Boolean = false, pickerProxy: Boolean = false,
): FieldSurface {
    val source = Hct.fromInt(host.toArgb())
    val direction = if (dark) 1 else -1
    val softEditable = defaultUi && !dark && !search && !pickerProxy
    val distance = when {
        search && defaultUi && !dark -> 3.0
        search -> 5.0
        softEditable -> 2.0
        else -> 3.5
    }
    fun adjusted(delta: Double): Color = Color(Hct.from(source.hue, minOf(source.chroma, SurfaceLadder.MAX_CHROMA),
        (source.tone + direction * delta).coerceIn(0.0, 100.0)).toInt())
    return FieldSurface(adjusted(distance), adjusted(if (softEditable) 1.0 else 1.5))
}

internal fun fieldInk(preferred: Color, alternative: Color, surface: Color, alternateSurface: Color = surface): Color {
    fun contrast(color: Color) = minOf(CourseColorUtil.contrastRatio(color.compositeOver(surface), surface),
        CourseColorUtil.contrastRatio(color.compositeOver(alternateSurface), alternateSurface))
    return when {
        contrast(preferred) >= 4.5f -> preferred
        contrast(alternative) >= 4.5f -> alternative
        else -> listOf(Color.Black, Color.White).maxBy(::contrast)
    }
}
