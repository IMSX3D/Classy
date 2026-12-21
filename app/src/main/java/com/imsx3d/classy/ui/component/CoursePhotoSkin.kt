package com.imsx3d.classy.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.ui.classy.background.BackgroundContrast
import com.imsx3d.classy.util.CourseColorMath

internal fun preparePhotoCourseSkin(skin: CourseCardSkin): CourseCardSkin {
    val ink = skin.ink.toArgb()
    val white = Color.White.toArgb()
    val black = Color.Black.toArgb()
    fun endpointMinimum(color: Color): Float = minOf(
        BackgroundContrast.ratio(ink, BackgroundContrast.over(color.toArgb(), .99f, black)),
        BackgroundContrast.ratio(ink, BackgroundContrast.over(color.toArgb(), .99f, white)))
    fun fit(source: Color): Color {
        var color = source.copy(alpha = 1f)
        if (endpointMinimum(color) >= 4.6f) return color
        val target = if (endpointMinimum(Color.White) > endpointMinimum(Color.Black)) Color.White else Color.Black
        repeat(80) {
            color = lerp(color, target, .02f)
            if (endpointMinimum(color) >= 4.6f) return color
        }
        return target
    }
    val fill = fit(skin.fill)
    val progress = fit(skin.progressFill)
    return skin.copy(fill = fill, progressFill = progress, gradient = null,
        topHighlight = null, outline = null,
        correctionAmount = maxOf(skin.correctionAmount,
            CourseColorMath.deltaE(skin.fill, fill), CourseColorMath.deltaE(skin.progressFill, progress)))
}
