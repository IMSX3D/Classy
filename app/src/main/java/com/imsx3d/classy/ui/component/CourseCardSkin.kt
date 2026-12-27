package com.imsx3d.classy.ui.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.util.CourseColorMath
import com.imsx3d.classy.util.CourseColorParams
import com.imsx3d.classy.util.CourseColorPreset
import com.imsx3d.classy.util.hct.Hct
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.CourseAppearance
import com.imsx3d.classy.util.CourseColorUtil

internal val LocalCourseContrastPreview = androidx.compose.runtime.compositionLocalOf<Float?> { null }
internal val LocalCourseColorPreview = androidx.compose.runtime.compositionLocalOf<CourseColorParams?> { null }
internal val LocalCoursePreviewHue = androidx.compose.runtime.compositionLocalOf<Double?> { null }

@Immutable
internal data class CourseCardSkin(
    val fill: Color,
    val progressFill: Color,
    val gradient: List<Color>?,
    val topHighlight: Color?,
    val outline: Color?,
    val stripe: Color?,
    val ink: Color,
    val correctionAmount: Double = 0.0,
    val frost: CourseFrost? = null
) {
    val corrected get() = correctionAmount > .001
}

internal fun resolveVersionedCourseCardSkin(version: String, appearance: CourseAppearance,
    source: Color, dark: Boolean, completed: Boolean, holiday: Boolean,
    params: CourseColorParams = CourseColorParams(), slot: Int = 0, themeHue: Double = 0.0,
    accentSource: Color = source,
    cardSurface: Color = com.imsx3d.classy.ui.classy.classyGlasenseColors(dark).cardBackground,
    neutralSurfaceOverride: Color? = null): CourseCardSkin =
    if (version == com.imsx3d.classy.data.entity.CourseColorRenderVersion.SAME_TONE_V1)
        resolveSameToneCourseSkin(appearance, source, dark, completed, holiday, params,
            themeHue, cardSurface, neutralSurfaceOverride)
    else resolveCourseCardSkin(appearance, source, dark, completed, holiday, params, slot,
        themeHue, accentSource, cardSurface, neutralSurfaceOverride)

internal fun readableCourseForeground(skin: CourseCardSkin): Color {
    val surfaces = listOf(skin.fill, skin.progressFill) + skin.gradient.orEmpty().flatMap { gloss ->
        listOf(gloss.compositeOver(skin.fill), gloss.compositeOver(skin.progressFill))
    }
    val whiteAllowed = surfaces.all { CourseColorUtil.contrastRatio(Color.White, it) >= 4.5f }
    if ((skin.ink != Color.White || whiteAllowed) &&
        surfaces.all { CourseColorUtil.contrastRatio(skin.ink, it) >= 4.5f }) return skin.ink
    val candidates = listOf(Color(CourseColorMath.Ink), Color.Black) +
        if (whiteAllowed) listOf(Color.White) else emptyList()
    return candidates.maxBy { ink -> surfaces.minOf { CourseColorUtil.contrastRatio(ink, it) } }
}

internal fun resolveCourseCardSkin(appearance: CourseAppearance, source: Color, dark: Boolean,
    completed: Boolean, holiday: Boolean, params: CourseColorParams = CourseColorParams(),
    slot: Int = 0, themeHue: Double = 0.0, accentSource: Color = source,
    cardSurface: Color = com.imsx3d.classy.ui.classy.classyGlasenseColors(dark).cardBackground,
    neutralSurfaceOverride: Color? = null): CourseCardSkin {
    val neutral = appearance == CourseAppearance.BAR || appearance == CourseAppearance.NEUTRAL
    val detail = if (appearance == CourseAppearance.NEUTRAL) null else CourseColorMath.detail(source, slot, dark, params, themeHue)
    val transformed = detail?.let { Color(it.argb) } ?: source
    val factoryFill = CourseColorUtil.displayFill(source, dark)
    val ink = if (neutral) { if (dark) Color.White else Color(CourseColorMath.Ink) }
        else Color(CourseColorMath.inkFor(params.preset, dark))
    val glass = appearance == CourseAppearance.GLASS
    val gloss = if (glass) (if (dark) .10f else .22f) else 0f
    val baseline = when (appearance) {
        CourseAppearance.BAR, CourseAppearance.NEUTRAL -> neutralSurfaceOverride
            ?: if (dark) Color(0xFF24252B) else cardSurface
        CourseAppearance.FILL -> factoryFill
        CourseAppearance.VIVID -> fitCourseInk(accentSource, dark)
        CourseAppearance.GLASS -> glassCourseFill(accentSource, dark)
    }
    var base = when (appearance) {
        CourseAppearance.BAR, CourseAppearance.NEUTRAL -> baseline
        CourseAppearance.FILL -> transformed
        else -> relativeCourseTransform(baseline, factoryFill, transformed, params.isFactory)
    }
    var ruleCorrection = 0.0
    if (appearance == CourseAppearance.VIVID) {
        val hct = Hct.fromInt(base.toArgb())
        val floor = if (params.preset == CourseColorPreset.Soft && params.richness > 0f)
            Hct.fromInt(baseline.toArgb()).chroma * .7 else 0.0
        val fill = readableCourseSurface(transformed, Color(CourseColorMath.inkFor(params.preset, dark)), 0f)
        val minimumTone = Hct.fromInt(fill.toArgb()).tone + 8.0
        val tone = if (dark) minOf(maxOf(hct.tone, minimumTone), CourseColorMath.WHITE_MAX_TONE) else hct.tone
        if (tone != hct.tone || hct.chroma < floor) {
            base = Color(Hct.from(hct.hue, maxOf(hct.chroma, floor), tone).toInt())
            ruleCorrection = maxOf(kotlin.math.abs(tone - hct.tone), maxOf(0.0, floor - hct.chroma))
        }
        if (dark && minimumTone > CourseColorMath.WHITE_MAX_TONE)
            ruleCorrection = maxOf(ruleCorrection, minimumTone - CourseColorMath.WHITE_MAX_TONE)
    }
    val gray = if (dark) Color(.22f, .22f, .22f) else Color(.84f, .84f, .84f)
    val dim = when { completed -> .48f; holiday -> .24f; else -> 0f }
    val readableBase = if (appearance == CourseAppearance.VIVID && params.richness > 0f &&
        Hct.fromInt(source.toArgb()).chroma >= 8) {
        val reference = readableCourseSurface(transformed, Color(CourseColorMath.inkFor(params.preset, dark)), 0f)
        val readable = readableCourseSurface(base, ink, gloss)
        val separated = separateCourseSurface(readable, reference, ink, dark,
            if (params.isFactory) 6.0 else 3.0,
            if (params.preset == CourseColorPreset.Soft) Hct.fromInt(baseline.toArgb()).chroma * .7 else 0.0)
        ruleCorrection = maxOf(ruleCorrection, CourseColorMath.deltaE(readable, separated))
        separated
    } else readableCourseSurface(base, ink, gloss)
    val mixed = lerp(readableBase, gray, dim)
    val progressed = lerp(mixed, gray, .18f)
    val fill = readableCourseSurface(mixed, ink, gloss)
    val progressFill = readableCourseSurface(progressed, ink, gloss)
    val correction = maxOf(detail?.clamped ?: 0.0, ruleCorrection,
        toneDistance(base, readableBase), toneDistance(mixed, fill), toneDistance(progressed, progressFill))
    val skin = CourseCardSkin(fill = fill, progressFill = progressFill,
        gradient = if (glass) listOf(Color.White.copy(alpha = gloss),
            Color.White.copy(alpha = 0f)) else null,
        topHighlight = if (glass) Color.White.copy(alpha = if (dark) .25f else .55f) else null,
        outline = if (glass) Color.White.copy(alpha = .38f) else null,
        stripe = if (appearance == CourseAppearance.BAR) CourseColorUtil.softenedIndicator(transformed, fill) else null,
        ink = ink, correctionAmount = correction)
    return skin.copy(ink = readableCourseForeground(skin))
}

private fun relativeCourseTransform(baseline: Color, fillBase: Color, fillResult: Color, factory: Boolean): Color {
    if (factory) return baseline
    val own = Hct.fromInt(baseline.toArgb())
    val before = Hct.fromInt(fillBase.toArgb())
    val after = Hct.fromInt(fillResult.toArgb())
    val ratio = if (before.chroma > .001) after.chroma / before.chroma else 0.0
    return Color(Hct.from(own.hue + after.hue - before.hue,
        (own.chroma * ratio).coerceIn(0.0, 120.0),
        (own.tone + after.tone - before.tone).coerceIn(0.0, 100.0)).toInt())
}

private fun toneDistance(a: Color, b: Color) = kotlin.math.abs(Hct.fromInt(a.toArgb()).tone - Hct.fromInt(b.toArgb()).tone)

internal fun readableCourseSurface(source: Color, ink: Color, gloss: Float): Color {
    var fill = source.copy(alpha = 1f)
    val target = if (ink == Color.White) Color.Black else Color.White
    repeat(80) {
        val worst = if (ink == Color.White) Color.White.copy(alpha = gloss).compositeOver(fill) else fill
        if (CourseColorUtil.contrastRatio(ink, worst) >= 4.5f) return fill
        fill = lerp(fill, target, .02f)
    }
    return target
}

private fun separateCourseSurface(surface: Color, fill: Color, ink: Color, dark: Boolean,
    minimum: Double, chromaFloor: Double): Color {
    val hct = Hct.fromInt(surface.toArgb())
    if (CourseColorMath.deltaE(surface, fill) >= minimum && hct.chroma + .5 >= chromaFloor) return surface
    val low = if (dark) minOf(Hct.fromInt(fill.toArgb()).tone + 8, CourseColorMath.WHITE_MAX_TONE)
        else if (ink == Color.White) 8.0 else CourseColorMath.INK_MIN_TONE
    val high = if (ink == Color.White) CourseColorMath.WHITE_MAX_TONE else 97.0
    var best: Color? = null
    var distance = Double.POSITIVE_INFINITY
    fun consider(tone: Double, chroma: Double) {
        val candidate = Color(Hct.from(hct.hue, chroma, tone).toInt())
        if (Hct.fromInt(candidate.toArgb()).chroma + .5 < chromaFloor ||
            CourseColorUtil.contrastRatio(ink,candidate) < 4.5f ||
            CourseColorMath.deltaE(candidate,fill) < minimum) return
        val change = CourseColorMath.deltaE(surface,candidate)
        if (change < distance) { distance = change; best = candidate }
    }
    for (c in 0..120) if (c >= chromaFloor) consider(hct.tone.coerceIn(low,high),c.toDouble())
    if (best == null) for (step in 0..180) {
        val tone = low + step * .5
        if (tone > high) break
        for (c in 0..120 step 2) if (c >= chromaFloor) consider(tone,c.toDouble())
    }
    return best ?: surface
}

internal fun courseCardSurfaceColor(skin: CourseCardSkin, progressed: Boolean, gloss: Float): Color {
    val base = if (progressed) skin.progressFill else skin.fill
    val light = skin.gradient?.first() ?: return base
    return light.copy(alpha = light.alpha * gloss.coerceIn(0f, 1f)).compositeOver(base)
}

internal fun courseCardSource(course: CourseEntity, groupRows: List<CourseEntity>,
    appearance: CourseAppearance, dark: Boolean, slot: Int?): Color {
    val neutral = if (dark) Color(0xFF24252B) else Color(0xFFF0F2F6)
    return CourseColorUtil.pickCourseColorComposeWithGroupRows(course, groupRows, dark, neutral, false, slot)
}

// Apply only to in-app cards, after either render version has resolved its original palette.
internal fun CourseCardSkin.withCourseContrast(appearance: CourseAppearance, dark: Boolean, amount: Float): CourseCardSkin {
    if (amount == 0f || appearance == CourseAppearance.NEUTRAL) return this
    // Scale distance from the theme's neutral endpoint. Retain some color at the low end.
    fun adjust(color: Color, anchor: Color): Color {
        val scale = 1f + amount * .75f
        fun channel(value: Float, base: Float) = (base + (value - base) * scale).coerceIn(0f, 1f)
        return Color(channel(color.red, anchor.red), channel(color.green, anchor.green),
            channel(color.blue, anchor.blue), color.alpha)
    }
    if (appearance == CourseAppearance.BAR) return copy(stripe = stripe?.let { adjust(it, fill) })
    val anchor = if (dark) Color.Black else Color.White
    val gloss = gradient?.firstOrNull()?.alpha ?: 0f
    fun surface(color: Color) = readableCourseSurface(adjust(color, anchor), ink, gloss)
    val adjusted = copy(fill = surface(fill), progressFill = surface(progressFill))
    return adjusted.copy(ink = readableCourseForeground(adjusted))
}

@androidx.compose.runtime.Composable
internal fun rememberCourseCardSkin(appearance: CourseAppearance, source: Color, course: CourseEntity,
    dark: Boolean, completed: Boolean, holiday: Boolean,
    groupRows: List<CourseEntity> = listOf(course)): CourseCardSkin {
    val context = androidx.compose.ui.platform.LocalContext.current
    val params = LocalCourseColorPreview.current ?: com.imsx3d.classy.util.AppPrefs.getCourseColorParams(context)
    val allocatedSlot = com.imsx3d.classy.util.LocalCourseColorSlots.current[CourseColorUtil.colorSeed(course)]
    val slot = allocatedSlot ?: CourseColorUtil.colorSeed(course).hashCode()
    val accent = com.imsx3d.classy.ui.classy.ClassyTheme.colors.accent
    val card = com.imsx3d.classy.ui.classy.ClassyTheme.colors.card
    val neutralSurface = com.imsx3d.classy.ui.theme.LocalSurfaceLadder.current?.card
    val hue = LocalCoursePreviewHue.current ?: androidx.compose.runtime.remember(accent) { Hct.fromInt(accent.toArgb()).hue }
    val emphasis = CourseColorUtil.pickAccentComposeWithGroupRows(course, groupRows, dark, source, false, allocatedSlot)
    val skin = androidx.compose.runtime.remember(course.colorRenderVersion, appearance, source, emphasis, dark, completed, holiday, params, slot, hue, card, neutralSurface) {
        resolveVersionedCourseCardSkin(course.colorRenderVersion, appearance, source, dark, completed, holiday, params, slot, hue, emphasis, card, neutralSurface)
    }
    val contrast = LocalCourseContrastPreview.current ?: com.imsx3d.classy.util.AppPrefs.getCourseContrast(context)
    val adjusted = androidx.compose.runtime.remember(skin, appearance, dark, contrast) {
        skin.withCourseContrast(appearance, dark, contrast)
    }
    return frostCourseSkin(adjusted, course.id)
}

internal fun glassCourseFill(source: Color, dark: Boolean): Color {
    val vivid = fitCourseInk(source, dark)
    if (!dark) return lerp(vivid, CourseColorUtil.displayFill(source, false), .45f)
    val max = maxOf(vivid.red, vivid.green, vivid.blue)
    val min = minOf(vivid.red, vivid.green, vivid.blue)
    val delta = max - min
    val lightness = (max + min) / 2f
    val saturation = if (delta == 0f) 0f else delta / (1f - kotlin.math.abs(2f * lightness - 1f))
    val hue = if (delta == 0f) 0f else ((when (max) {
        vivid.red -> (vivid.green - vivid.blue) / delta
        vivid.green -> (vivid.blue - vivid.red) / delta + 2f
        else -> (vivid.red - vivid.green) / delta + 4f
    }) * 60f + 360f) % 360f
    var fill = CourseColorUtil.hslToColor(hue, saturation * .70f, (lightness + .035f).coerceAtMost(1f))
    repeat(80) {
        if (CourseColorUtil.contrastRatio(Color.White, Color.White.copy(alpha = .10f).compositeOver(fill)) >= 4.55f)
            return fill
        fill = lerp(fill, Color.Black, .02f)
    }
    return Color.Black
}


internal fun fitCourseInk(source: Color, dark: Boolean): Color {
    val ink = if (dark) Color.White else Color(0xFF1C1C1E)
    var color = source.copy(alpha = 1f)
    val target = if (dark) Color.Black else Color.White
    repeat(80) {
        val worst = color.copy(alpha = .96f).compositeOver(if (dark) Color.White else Color.Black)
        if (CourseColorUtil.contrastRatio(ink, worst) >= 5.2f) return color
        color = lerp(color, target, .05f)
    }
    return target
}
