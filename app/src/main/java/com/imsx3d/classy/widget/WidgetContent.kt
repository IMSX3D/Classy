package com.imsx3d.classy.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.theme.ThemePresets
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.WeekDisplayStatus
import com.nevoit.glasense.theme.GlasenseDarkPalette
import com.nevoit.glasense.theme.GlasenseLightPalette
import com.nevoit.glasense.theme.tokens.Gray200
import com.nevoit.glasense.theme.tokens.Gray800
import java.time.LocalDate


data class WidgetData(
    val date: LocalDate,
    val courses: List<CourseEntity>,
    val timeJson: String,
    val hasTable: Boolean,
    val isDark: Boolean = false,
    val themeKey: String = ThemePresets.DEFAULT_KEY,
    val semesterStatus: DateUtils.SemesterStatus = DateUtils.SemesterStatus.IN_RANGE,
    val isToday: Boolean = true,
    val weekDisplayStatus: WeekDisplayStatus = WeekDisplayStatus.NORMAL,
    val colorCourses: List<CourseEntity> = courses,
    val completedCount: Int = 0,
    val loadFailed: Boolean = false
) {
    val dateLabel: String get() = "${date.monthValue}/${date.dayOfMonth}"
}

data class WidgetScheme(
    val bg: Color,
    val surface: Color,
    val primary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val surfaceContainer: Color,
    val surfaceVariant: Color,
    val isDark: Boolean
)

internal fun resolveSchemePublic(context: Context, themeKey: String, isDark: Boolean): WidgetScheme {
    val resolved = com.imsx3d.classy.ui.theme.resolveTheme(context,themeKey,isDark)
    val source = resolved.source
    val action = com.imsx3d.classy.ui.theme.resolvePrimaryActionColors(source, isDark)
    val l = if (resolved.classic) com.imsx3d.classy.ui.theme.DefaultUiPalette.create(isDark).surfaces else null
    val g = if(isDark) GlasenseDarkPalette else GlasenseLightPalette
    return WidgetScheme(
        bg = l?.card ?: if (resolved.custom) source.background else g.cardBackground,
        surface = l?.card ?: if (resolved.custom) source.surface else g.cardBackground,
        primary = source.primary,
        primaryContainer = action.container,
        onPrimaryContainer = action.content,
        onSurface = if (l != null || resolved.custom) source.onSurface else g.content,
        onSurfaceVariant = if (l != null || resolved.custom) source.onSurfaceVariant else g.contentVariant,
        surfaceContainer = l?.floating ?: if (resolved.custom) source.surfaceContainer
            else if (isDark) g.elevatedCardBackground else g.pageBackground,
        surfaceVariant = l?.recessed ?: if (resolved.custom) source.surfaceVariant else if (isDark) Gray800 else Gray200,
        isDark = isDark
    )
}


data class DayData(
    val date: LocalDate,
    val dayOfWeek: Int,
    val courses: List<CourseEntity>,
    val timeJson: String,
    val completedCount: Int = 0
) {
    val dayLabel: String get() = DateUtils.shortDate(date)
}

data class WeekData(
    val days: List<DayData>,
    val hasTable: Boolean,
    val isDark: Boolean = false,
    val themeKey: String = ThemePresets.DEFAULT_KEY,
    val showDate: Boolean = false,
    val visibleDays: Set<Int> = (1..7).toSet(),
    val semesterStatus: DateUtils.SemesterStatus = DateUtils.SemesterStatus.IN_RANGE,
    val compactWindow: List<DayData> = emptyList(),
    val weekDisplayStatus: WeekDisplayStatus = WeekDisplayStatus.NORMAL,
    val colorCourses: List<CourseEntity> = days.flatMap { it.courses },
    val loadFailed: Boolean = false
)

data class TwoDayData(
    val days: List<DayData>,
    val hasTable: Boolean,
    val isDark: Boolean = false,
    val themeKey: String = ThemePresets.DEFAULT_KEY,
    val semesterStatus: DateUtils.SemesterStatus = DateUtils.SemesterStatus.IN_RANGE,
    val weekDisplayStatus: WeekDisplayStatus = WeekDisplayStatus.NORMAL,
    val colorCourses: List<CourseEntity> = days.flatMap { it.courses },
    val loadFailed: Boolean = false
)

internal fun WeekData.resolvedVisibleDays(context: android.content.Context): Set<Int> =
    com.imsx3d.classy.util.AppPrefs.getVisibleDays(context,
        days.filter { it.courses.isNotEmpty() }.map { it.dayOfWeek }.toSet())
