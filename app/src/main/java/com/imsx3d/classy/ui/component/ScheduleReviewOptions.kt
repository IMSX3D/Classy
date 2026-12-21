package com.imsx3d.classy.ui.component

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.hct.Hct
import com.imsx3d.classy.ui.classy.background.BackgroundContrast
import com.imsx3d.classy.ui.classy.background.BackgroundRaster
import com.imsx3d.classy.ui.classy.background.BackgroundRasterKey

internal enum class ConflictReview { Neutral, MainCourse, Bands }
internal enum class TodayHeaderReview { Current, Pale, DateDot, DateCapsule, MediumBlock, NeutralMarker }
internal val LocalConflictReview = staticCompositionLocalOf<ConflictReview?> { null }
internal val LocalTodayHeaderReview = staticCompositionLocalOf<TodayHeaderReview?> { null }
internal val LocalDebugTodayBand = staticCompositionLocalOf { false }

internal fun reviewSurfaceInk(surface: Color): Color =
    if (com.imsx3d.classy.ui.classy.background.BackgroundContrast.ratio(Color.Black.toArgb(),surface.toArgb()) >= 4.5f)
        Color.Black else Color.White

internal fun reviewHeaderInk(primary: Color, dark: Boolean, surfaces: IntArray): Color {
    fun passes(color: Int) = surfaces.all { BackgroundContrast.ratio(color,it) >= 4.6f }
    if (passes(primary.toArgb())) return primary
    val hct = Hct.fromInt(primary.toArgb())
    for (step in 1..100) {
        val tone = (hct.tone + if (dark) step else -step).coerceIn(0.0,100.0)
        val candidate = Hct.from(hct.hue,hct.chroma,tone).toInt()
        if (passes(candidate)) return Color(candidate)
    }
    return if (dark) Color.White else Color.Black
}

internal fun reviewHeaderSurfaces(raster: BackgroundRaster?, key: BackgroundRasterKey?,
    fallback: Color, overlay: Color): IntArray {
    val region = key?.geometry?.regions?.firstOrNull { it.name == "header" }
    if (raster == null || key == null || region == null) return intArrayOf(
        BackgroundContrast.over(overlay.toArgb(),overlay.alpha,fallback.toArgb()))
    var low = 0; var high = 0; var lowL = Float.POSITIVE_INFINITY; var highL = -1f
    val x0 = (region.x0*raster.mw).toInt().coerceIn(0,raster.mw-1)
    val x1 = (region.x1*raster.mw).toInt().coerceIn(x0+1,raster.mw)
    val y0 = (region.y0*raster.mh).toInt().coerceIn(0,raster.mh-1)
    val y1 = (region.y1*raster.mh).toInt().coerceIn(y0+1,raster.mh)
    for (y in y0 until y1) for (x in x0 until x1) {
        val veiled = BackgroundContrast.over(key.page,raster.appliedVeil,raster.measurement[y*raster.mw+x])
        val surface = BackgroundContrast.over(overlay.toArgb(),overlay.alpha,veiled)
        val l = BackgroundContrast.luminance(surface)
        if (l < lowL) { lowL=l;low=surface }
        if (l > highL) { highL=l;high=surface }
    }
    return intArrayOf(low,high)
}

internal fun reviewPrimaryCourse(ordered: List<CourseEntity>, active: (CourseEntity) -> Boolean): CourseEntity =
    ordered.firstOrNull(active) ?: ordered.first()

internal fun conflictBadgeColors(primary: Color, container: Color, surfaces: List<Color>): Pair<Color, Color> {
    val hct = Hct.fromInt(container.toArgb())
    val candidates = (0..100).sortedBy { kotlin.math.abs(it - hct.tone) }
    val fill = candidates.firstNotNullOfOrNull { tone ->
        Color(Hct.from(hct.hue, minOf(hct.chroma, 20.0), tone.toDouble()).toInt()).takeIf { color ->
            surfaces.all { BackgroundContrast.ratio(color.toArgb(),it.toArgb()) >= 3.1f }
        }
    } ?: container
    return fill to reviewHeaderInk(primary, reviewSurfaceInk(fill) == Color.White,
        intArrayOf(fill.toArgb()))
}

internal fun reviewMediumHeaderColors(container: Color, onContainer: Color, surfaces: IntArray): Pair<Color, Color> {
    val composite = BackgroundContrast.over(container.toArgb(), container.alpha, surfaces.first())
    val hct = Hct.fromInt(composite)
    val fill = (0..100).sortedBy { kotlin.math.abs(it - hct.tone) }.firstNotNullOfOrNull { tone ->
        Color(Hct.from(hct.hue, hct.chroma, tone.toDouble()).toInt()).takeIf { color ->
            surfaces.all { BackgroundContrast.ratio(color.toArgb(), it) >= 3.1f }
        }
    } ?: Color(composite)
    val ink = if (BackgroundContrast.ratio(fill.toArgb(), onContainer.toArgb()) >= 4.5f)
        onContainer else reviewSurfaceInk(fill)
    return fill to ink
}

internal fun reviewNeutralSurface(memberFills: List<Color>, dark: Boolean): Color = Color(Hct.from(0.0, 0.0,
    minOf(if (dark) 22.0 else 88.0, (memberFills.minOf { Hct.fromInt(it.toArgb()).tone } - 1.0).coerceAtLeast(0.0))).toInt())
