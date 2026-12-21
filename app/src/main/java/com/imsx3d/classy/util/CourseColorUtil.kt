package com.imsx3d.classy.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance as relativeLuminance
import androidx.core.graphics.ColorUtils
import com.imsx3d.classy.data.entity.CourseColorMode
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.theme.CoursePalette

object CourseColorUtil {

    fun softenedIndicator(accent: Color, surface: Color): Color =
        lerp(surface, accent, 0.68f)

    fun displayFill(source: Color, isDark: Boolean): Color {
        val max = maxOf(source.red, source.green, source.blue)
        val min = minOf(source.red, source.green, source.blue)
        val delta = max - min
        val lightness = (max + min) / 2f
        val saturation = if (delta == 0f) 0f else delta / (1f - kotlin.math.abs(2f * lightness - 1f))
        val hue = if (delta == 0f) 0f else {
            val sector = when (max) {
                source.red -> (source.green - source.blue) / delta
                source.green -> (source.blue - source.red) / delta + 2f
                else -> (source.red - source.green) / delta + 4f
            }
            (sector * 60f + 360f) % 360f
        }
        val displaySaturation = (saturation * if (isDark) .90f else .85f)
            .coerceAtMost(if (isDark) .52f else .58f)
        val displayLightness = if (isDark) .16f + lightness * .18f
            else .76f + lightness * .18f
        return hslToColor(hue, displaySaturation, displayLightness)
    }

    fun displayFill(source: Int, isDark: Boolean): Int = displayFill(Color(source), isDark).toArgb()

    fun contrastRatio(a: Color, b: Color): Float {
        val x = a.relativeLuminance()
        val y = b.relativeLuminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }


    private const val GOLDEN_ANGLE = 137.508f

    private const val SENTINEL_COLOR = "#FF6750A4"

    private const val S_LIGHT = 0.52f

    private const val S_DARK = 0.44f

    private const val L_LIGHT = 0.80f

    private const val L_DARK = 0.34f


    fun stableHue(groupId: String): Float =
        ((groupId.hashCode().toLong() * GOLDEN_ANGLE) % 360f + 360f) % 360f

    private val HUE_RING = floatArrayOf(
        145f, 170f, 195f, 220f, 245f, 270f, 300f, 325f, 350f
    )

    private val TONE_L_LIGHT = floatArrayOf(0.07f, 0f, -0.07f)
    private val TONE_S_LIGHT = floatArrayOf(-0.08f, 0f, 0.08f)

    private val TONE_L_DARK = floatArrayOf(0f, 0.09f, -0.06f)
    private val TONE_S_DARK = floatArrayOf(0f, 0.07f, -0.05f)

    private fun mix32(v: Int): Int {
        var h = v
        h = h xor (h ushr 16)
        h *= -0x7A143595
        h = h xor (h ushr 13)
        h *= -0x3D4D51CB
        h = h xor (h ushr 16)
        return h
    }

    private const val TONE_SALT = 0x9E3779B9L.toInt()

    private const val TONE_COUNT = 3

    private const val HUE_STRIDE = 4

    fun slotsFor(courses: List<CourseEntity>): Map<String, Int> {
        val map = LinkedHashMap<String, Int>()
        courses.sortedBy { it.id }.forEach { c ->
            val seed = colorSeed(c)
            if (!map.containsKey(seed)) map[seed] = map.size
        }
        return map
    }

    private fun hueIdxOf(slot: Int): Int = floorMod(slot * HUE_STRIDE, HUE_RING.size)

    private fun toneOf(slot: Int): Int = floorMod(slot % TONE_COUNT + slot / HUE_RING.size, TONE_COUNT)

    private fun slotFor(seed: String): Pair<Int, Int> {
        val h = seed.hashCode()
        return floorMod(mix32(h), HUE_RING.size) to floorMod(mix32(h xor TONE_SALT), TONE_COUNT)
    }

    private fun floorMod(a: Int, n: Int): Int = ((a % n) + n) % n

    internal fun paletteFor(seed: String, isDark: Boolean, slot: Int? = null): Triple<Float, Float, Float> {
        val (hueIdx, tone) = if (slot != null) hueIdxOf(slot) to toneOf(slot) else slotFor(seed)
        val hue = HUE_RING[hueIdx]
        val ds = if (isDark) TONE_S_DARK[tone] else TONE_S_LIGHT[tone]
        val dl = if (isDark) TONE_L_DARK[tone] else TONE_L_LIGHT[tone]
        val s = ((if (isDark) S_DARK else S_LIGHT) + ds).coerceIn(if (isDark) 0.42f else 0.45f, 0.88f)
        val l = ((if (isDark) L_DARK else L_LIGHT) + dl).coerceIn(0.24f, 0.90f)
        return Triple(hue, s, l)
    }

    fun colorSeed(row: CourseEntity): String {
        val key = row.courseName.trim().replace(Regex("\\s+"), " ").lowercase()
        return if (key.isNotEmpty()) key else row.groupId
    }

    private const val ACCENT_S_LIGHT = 0.62f
    private const val ACCENT_L_LIGHT = 0.46f
    private const val ACCENT_S_DARK = 0.58f
    private const val ACCENT_L_DARK = 0.62f

    private val ACCENT_TONE_L = floatArrayOf(-0.05f, 0f, 0.06f)

    internal fun accentFor(seed: String, isDark: Boolean, slot: Int? = null): Triple<Float, Float, Float> {
        val (hueIdx, tone) = if (slot != null) hueIdxOf(slot) to toneOf(slot) else slotFor(seed)
        val hue = HUE_RING[hueIdx]
        val l = (if (isDark) ACCENT_L_DARK else ACCENT_L_LIGHT) + ACCENT_TONE_L[tone]
        return Triple(hue, if (isDark) ACCENT_S_DARK else ACCENT_S_LIGHT, l.coerceIn(0.30f, 0.70f))
    }

    /**
     * 判定课程是否有用户自定义颜色：color 非空且非哨兵值。
     * 哨兵判定收敛到此单点，为后续铺路。
     *
     * TODO(Phase2): 哨兵值 #FF6750A4 与主题默认紫完全相同，用户主动选紫主题或导入指定此色
     *   会被误判为「未设置」→ 需改为 isCustomColor 布尔字段 + DB migration。
     */
    fun hasCustomColor(course: CourseEntity): Boolean =
        course.color.isNotBlank() && !course.color.equals(SENTINEL_COLOR, ignoreCase = true)

    fun hasCustomColorHex(hex: String): Boolean =
        hex.isNotBlank() && !hex.equals(SENTINEL_COLOR, ignoreCase = true)

    fun isPaletteDark(p: CoursePalette): Boolean {
        val c = p.primary
        val lum = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        return lum < 0.5f
    }


    /**
     * BT.601 加权亮度（0f~1f）— 纯函数，权重与人眼感光曲线一致（绿最敏感）。
     * 与 WeekGridWidgetProvider 原 isDarkOn 私有实现同一算法，收敛至此单点。
     */
    fun luminance(color: Int): Float {
        val r = (color shr 16 and 0xFF) / 255f
        val g = (color shr 8 and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    fun luminance(color: Color): Float =
        0.299f * color.red + 0.587f * color.green + 0.114f * color.blue

    fun textColorOn(bg: Color, isDark: Boolean, onSurface: Color): Color {
        if (contrastRatio(bg, onSurface) >= 4.5f) return onSurface.copy(alpha = 1f)
        return if (contrastRatio(bg, Color.Black) >= contrastRatio(bg, Color.White)) Color.Black else Color.White
    }

    fun textColorOn(bg: Int, isDark: Boolean, onSurface: Int): Int =
        textColorOn(Color(bg), isDark, Color(onSurface)).toArgb()


    fun hslToColor(h: Float, s: Float, l: Float): Color {
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when {
            h < 60f   -> Triple(c, x, 0f)
            h < 120f  -> Triple(x, c, 0f)
            h < 180f  -> Triple(0f, c, x)
            h < 240f  -> Triple(0f, x, c)
            h < 300f  -> Triple(x, 0f, c)
            else      -> Triple(c, 0f, x)
        }
        return Color(r + m, g + m, b + m)
    }

    fun hslToColorInt(h: Float, s: Float, l: Float): Int {
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when {
            h < 60f   -> Triple(c, x, 0f)
            h < 120f  -> Triple(x, c, 0f)
            h < 180f  -> Triple(0f, c, x)
            h < 240f  -> Triple(0f, x, c)
            h < 300f  -> Triple(x, 0f, c)
            else      -> Triple(c, 0f, x)
        }
        return (0xFF shl 24) or
            ((r + m).coerceIn(0f, 1f).times(255f).toInt() shl 16) or
            ((g + m).coerceIn(0f, 1f).times(255f).toInt() shl 8) or
            (b + m).coerceIn(0f, 1f).times(255f).toInt()
    }


    fun pickCourseColorCompose(
        course: CourseEntity,
        isDark: Boolean,
        neutralColor: Color,
        colorless: Boolean = false
    ): Color {
        if (hasCustomColor(course)) {
            runCatching { return Color(android.graphics.Color.parseColor(course.color)) }
        }
        if (colorless) return neutralColor
        val (hue, s, l) = paletteFor(course.groupId, isDark)
        return hslToColor(hue, s, l)
    }

    fun pickCourseColorInt(
        course: CourseEntity,
        isDark: Boolean,
        neutralColorInt: Int,
        colorless: Boolean = false
    ): Int {
        if (hasCustomColor(course)) {
            runCatching { return android.graphics.Color.parseColor(course.color) }
        }
        if (colorless) return neutralColorInt
        val (hue, s, l) = paletteFor(course.groupId, isDark)
        return hslToColorInt(hue, s, l)
    }

    // issue#22 同名课程多地点修复后,WeekGrid/WeekList/Widget/Todo 等渲染

    fun pickCourseColorComposeWithGroupRows(
        row: CourseEntity,
        groupRows: List<CourseEntity>,
        isDark: Boolean,
        neutralColor: Color,
        colorless: Boolean = false,
        slot: Int? = null
    ): Color {
        if (row.colorRenderVersion == "same-tone-v1" && isDark)
            return pickCourseColorComposeWithGroupRows(row,groupRows,false,neutralColor,colorless,slot)
        return when (row.colorMode) {
            CourseColorMode.CUSTOM -> runCatching {
                Color(android.graphics.Color.parseColor(row.color))
            }.getOrElse { neutralColor }
            CourseColorMode.AUTO -> {
                if (colorless) return neutralColor
                val hue = GoldenAngleColor.forRow(row, groupRows, groupSourceColorHex(groupRows))
                val (s, l) = GoldenAngleColor.hsl(hue, isDark)
                hslToColor(hue, s, l)
            }
            else -> {
                if (hasCustomColor(row)) {
                    runCatching { return Color(android.graphics.Color.parseColor(row.color)) }
                }
                if (colorless) return neutralColor
                val (hue, s, l) = paletteFor(colorSeed(row), isDark, slot)
                hslToColor(hue, s, l)
            }
        }
    }

    fun pickAccentComposeWithGroupRows(
        row: CourseEntity,
        groupRows: List<CourseEntity>,
        isDark: Boolean,
        neutralColor: Color,
        colorless: Boolean = false,
        slot: Int? = null
    ): Color {
        if (row.colorRenderVersion == "same-tone-v1" && isDark)
            return pickAccentComposeWithGroupRows(row,groupRows,false,neutralColor,colorless,slot)
        return when (row.colorMode) {
            CourseColorMode.CUSTOM -> runCatching {
                Color(android.graphics.Color.parseColor(row.color))
            }.getOrElse { neutralColor }
            CourseColorMode.AUTO -> {
                if (colorless) return neutralColor
                val hue = GoldenAngleColor.forRow(row, groupRows, groupSourceColorHex(groupRows))
                hslToColor(hue, if (isDark) ACCENT_S_DARK else ACCENT_S_LIGHT,
                    if (isDark) ACCENT_L_DARK else ACCENT_L_LIGHT)
            }
            else -> {
                if (hasCustomColor(row)) {
                    runCatching { return Color(android.graphics.Color.parseColor(row.color)) }
                }
                if (colorless) return neutralColor
                val (hue, sat, light) = accentFor(colorSeed(row), isDark, slot)
                hslToColor(hue, sat, light)
            }
        }
    }

    fun pickCourseColorIntWithGroupRows(
        row: CourseEntity,
        groupRows: List<CourseEntity>,
        isDark: Boolean,
        neutralColorInt: Int,
        colorless: Boolean = false
    ): Int {
        return when (row.colorMode) {
            CourseColorMode.CUSTOM -> runCatching {
                android.graphics.Color.parseColor(row.color)
            }.getOrElse { neutralColorInt }
            CourseColorMode.AUTO -> {
                if (colorless) return neutralColorInt
                val hue = GoldenAngleColor.forRow(row, groupRows, groupSourceColorHex(groupRows))
                val (s, l) = GoldenAngleColor.hsl(hue, isDark)
                hslToColorInt(hue, s, l)
            }
            else -> {
                if (hasCustomColor(row)) {
                    runCatching { return android.graphics.Color.parseColor(row.color) }
                }
                if (colorless) return neutralColorInt
                val (hue, s, l) = paletteFor(row.groupId, isDark)
                hslToColorInt(hue, s, l)
            }
        }
    }

    fun groupSourceColorHex(groupRows: List<CourseEntity>): String {
        val source = groupRows
            .filter { it.colorMode == CourseColorMode.GROUP }
            .minByOrNull { it.id }
            ?: groupRows.minByOrNull { it.id }
        return source?.color ?: ""
    }
}

object GoldenAngleColor {

    private const val GOLDEN_ANGLE_DEG = 137.508f
    private const val SATURATION_LIGHT = 0.55f
    private const val SATURATION_DARK = 0.40f
    private const val LIGHTNESS_LIGHT = 0.82f
    private const val LIGHTNESS_DARK = 0.28f

    fun forRow(row: CourseEntity, groupRows: List<CourseEntity>, groupSourceColorHex: String?): Float {
        val baseHue = parseHexHue(groupSourceColorHex)
        val sorted = groupRows.sortedBy { it.id }
        val idx = sorted.indexOfFirst { it.id == row.id }
        val safeIdx = if (idx < 0) 0 else idx
        return (((baseHue + safeIdx * GOLDEN_ANGLE_DEG) % 360f) + 360f) % 360f
    }

    fun hsl(hue: Float, isDark: Boolean): Pair<Float, Float> =
        (if (isDark) SATURATION_DARK else SATURATION_LIGHT) to
            (if (isDark) LIGHTNESS_DARK else LIGHTNESS_LIGHT)

    private fun parseHexHue(hex: String?): Float {
        if (hex.isNullOrBlank()) return 0f
        return runCatching {
            val argb = android.graphics.Color.parseColor(hex)
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(argb, hsl)
            hsl[0]
        }.getOrDefault(0f)
    }
}

val LocalCourseColorSlots = androidx.compose.runtime.compositionLocalOf<Map<String, Int>> { emptyMap() }
