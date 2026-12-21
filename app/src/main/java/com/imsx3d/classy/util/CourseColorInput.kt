package com.imsx3d.classy.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.util.hct.Hct

object CourseColorInput {
    fun parse(text: String): Int? {
        val hex = text.trim().removePrefix("#")
        if ((hex.length != 6 && hex.length != 8) || hex.any { it.digitToIntOrNull(16) == null }) return null
        val value = hex.toLongOrNull(16) ?: return null
        return (if (hex.length == 6) value or 0xFF000000L else value).toInt()
    }
    fun format(argb: Int) = "#%08X".format(java.util.Locale.ROOT,argb)
    fun contrast(argb: Int, whiteInk: Boolean) = CourseColorUtil.contrastRatio(
        if(whiteInk) Color.White else Color(CourseColorMath.Ink),Color(argb).copy(alpha=1f))

    fun repair(argb: Int, whiteInk: Boolean): Int {
        if (contrast(argb,whiteInk) >= 4.5f) return argb
        val source = Hct.fromInt(argb)
        var tone = CourseColorMath.readableTone(source.tone,whiteInk)
        repeat(80) {
            val repaired = Hct.from(source.hue,source.chroma,tone).toInt()
            if (contrast(repaired,whiteInk) >= 4.5f) return repaired
            tone = (tone + if(whiteInk) -.25 else .25).coerceIn(0.0,100.0)
        }
        return if(whiteInk) Color.Black.toArgb() else Color.White.toArgb()
    }
}
