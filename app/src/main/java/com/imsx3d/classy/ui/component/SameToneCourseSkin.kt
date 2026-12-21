package com.imsx3d.classy.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.util.*
import com.imsx3d.classy.util.hct.Hct

internal fun resolveSameToneCourseSkin(appearance: CourseAppearance, source: Color, dark: Boolean,
    completed: Boolean, holiday: Boolean, params: CourseColorParams, themeHue: Double,
    cardSurface: Color, neutralSurfaceOverride: Color?): CourseCardSkin {
    val p = params.normalized(dark)
    val original = Hct.fromInt(source.toArgb())
    val hue = when (p.preset) {
        CourseColorPreset.Mono -> themeHue
        CourseColorPreset.Theme -> CourseColorMath.towards(original.hue, themeHue, .6)
        else -> original.hue
    }
    val white = CourseColorMath.whiteInk(p.preset, dark)
    val ink = Color(CourseColorMath.inkFor(p.preset, dark))
    val projected = Hct.fromInt(CourseColorUtil.displayFill(source, dark).toArgb())
    val baselineTone = if (p.uniform) (if (dark) 25.0 else 90.0) else projected.tone
    val requested = (if (p.preset == CourseColorPreset.Vivid) {
        if (dark) 38.0 else 44.0
    } else baselineTone) - p.depth
    val tone = CourseColorMath.readableTone(requested, white)
    val chroma = (if (p.preset == CourseColorPreset.Vivid) 46.0 else original.chroma) * p.richness
    fun color(c: Double, t: Double) = Color(Hct.from(hue, c.coerceIn(0.0,120.0), t).toInt())
    val gray = if (dark) Color(.22f,.22f,.22f) else Color(.84f,.84f,.84f)
    val dim = when { completed -> .48f; holiday -> .24f; else -> 0f }
    val neutralTone = Color(Hct.from(0.0,0.0,tone).toInt())
    val stateTone = Hct.fromInt(lerp(neutralTone,gray,dim).toArgb()).tone
    val progressTone = Hct.fromInt(lerp(Color(Hct.from(0.0,0.0,stateTone).toInt()),gray,.18f).toArgb()).tone
    val neutral = appearance == CourseAppearance.BAR || appearance == CourseAppearance.NEUTRAL
    val glass = appearance == CourseAppearance.GLASS
    val gloss = if (glass) (if(dark) .10f else .22f) else 0f
    val neutralInk = if(dark) Color.White else Color(CourseColorMath.Ink)
    val foreground = if(neutral) neutralInk else ink
    val skinChroma = chroma * (if(appearance == CourseAppearance.VIVID) 1.4 else 1.0) * (1.0-dim)
    val surface = neutralSurfaceOverride ?: if(dark) Color(0xFF24252B) else cardSurface
    val fill = if(neutral) readableCourseSurface(lerp(surface,gray,dim),foreground,0f)
        else readableCourseSurface(color(skinChroma,if(dim==0f) tone else stateTone),foreground,gloss)
    val progress = if(neutral) readableCourseSurface(lerp(fill,gray,.18f),foreground,0f)
        else readableCourseSurface(color(skinChroma*.82,progressTone),foreground,gloss)
    val skin = CourseCardSkin(fill,progress,
        if(glass) listOf(Color.White.copy(alpha=gloss),Color.White.copy(alpha=0f)) else null,
        if(glass) Color.White.copy(alpha=if(dark) .25f else .55f) else null,
        if(glass) Color.White.copy(alpha=.38f) else null,
        if(appearance == CourseAppearance.BAR) CourseColorUtil.softenedIndicator(color(chroma,tone),fill) else null,
        foreground, kotlin.math.abs(requested-tone))
    return skin.copy(ink = readableCourseForeground(skin))
}
