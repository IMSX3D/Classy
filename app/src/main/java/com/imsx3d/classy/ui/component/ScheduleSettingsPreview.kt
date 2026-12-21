package com.imsx3d.classy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.util.*
import java.time.LocalDate

@Composable
fun ScheduleSettingsPreview(week: Boolean) {
    val context = LocalContext.current
    val label = stringResource(R.string.settings_sample_preview)
    val name = stringResource(R.string.theme_editor_preview_card_title)
    val room = stringResource(R.string.theme_editor_preview_card_room)
    val courses = remember(name, room) {
        (1..7).map { day -> CourseEntity(id = -day.toLong(), groupId = "preview-$day", tableId = -1,
            courseName = name, room = room, day = day, startNode = 1, step = 2,
            startWeek = 1, endWeek = 20, color = "#6750A4") }
    }
    val times = TimeTableUtils.DEFAULT_TIME_JSON
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SupportingText(label)
        Box(Modifier.fillMaxWidth().height(200.dp).clip(ClassyShapes.xl)
            .background(androidx.compose.material3.MaterialTheme.colorScheme.background)
            .clearAndSetSemantics { contentDescription = label }) {
            CompositionLocalProvider(LocalCourseClockOverride provides java.time.LocalDateTime.of(2026, 10, 26, 7, 30)) {
            val days = AppPrefs.getVisibleDays(context)
            if (week) FullWeekView(courses, visibleDays = days,
                displayMode = AppPrefs.getDisplayMode(context), timeJson = times,
                todayDate = java.time.LocalDate.of(2026, 10, 26), startDate = "2026-10-26", onCourseClick = {}, userInputEnabled = false)
            else CardsGridView(courses, timeSlots = TimeTableUtils.timeSlotsFor(times), visibleDays = days,
                showDate = AppPrefs.isShowDate(context), startDate = "2026-10-26", today = -1,
                todayDate = java.time.LocalDate.of(2026, 10, 26), onCourseClick = {}, timeJson = times,
                rowHeightScale = AppPrefs.getGridRowScale(context), userInputEnabled = false)
            }
        }
    }
}

@Composable
fun StickyScheduleSettingsPreview(week: Boolean) {
    Box(Modifier.fillMaxWidth().background(androidx.compose.material3.MaterialTheme.colorScheme.background)
        .windowInsetsPadding(WindowInsets.statusBars).padding(bottom = 8.dp)) {
        ScheduleSettingsPreview(week)
    }
}

internal fun scheduleExampleDays(enabled: Set<Int>, columns: Int): List<Int> {
    val days = enabled.filter { it in 1..7 }.sorted()
    return if (columns >= days.size) days else days.take(columns.coerceIn(0, 2))
}

@Composable
internal fun ScheduleDisplayExample(
    week: Boolean,
    visibleDays: Set<Int>,
    showDate: Boolean,
    displayMode: String,
    adaptiveHeight: Boolean,
    gridScale: Float,
    weekScale: Float,
    twoColumns: Boolean,
) {
    val enabled = visibleDays.filter { it in 1..7 }.sorted()
    if (enabled.isEmpty()) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val date = remember { LocalDate.of(2026, 10, 26) }
    val times = remember {
        TimeTableUtils.buildTimeJsonFromRows(TimeTableUtils.parseTimeSlotRows(TimeTableUtils.DEFAULT_TIME_JSON).take(2))
    }
    val name = stringResource(R.string.theme_editor_preview_card_title)
    val room = stringResource(R.string.theme_editor_preview_card_room)
    val rowScale = AppPrefs.getGridRowScale(context)
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
        val fontScale = density.fontScale
        val weekContentScale = weekScale * if (maxWidth >= 600.dp) 1.15f else 1f
        val previewScale = if (week) weekContentScale else gridScale
        val labels = enabled.map { DateUtils.localizedDay(it, context) } + listOf("00-00", room) + name.split(' ')
        val labelWidth = with(density) {
            labels.maxOf { measurer.measure(it, ClassyType.footnoteEmphasized, softWrap = false).size.width }.toDp()
        }
        val datePadding = if (showDate) 24.dp * fontScale else 12.dp * fontScale
        val minimumColumn = maxOf(60.dp, labelWidth * previewScale + 20.dp * previewScale)
        val columns = if (week) {
            when {
                maxWidth < 190.dp * weekContentScale * fontScale + labelWidth -> 0
                twoColumns && maxWidth >= 600.dp -> 2
                else -> 1
            }
        } else ((maxWidth - maxOf(64.dp, 58.dp * fontScale) * gridScale) / minimumColumn).toInt()
        val fitted = scheduleExampleDays(visibleDays, columns)
        val shown = fitted.ifEmpty { enabled.take(1) }
        val baseHeight = if (adaptiveHeight) TimetableViewportPolicy.DEFAULT_ROW_DP else TimetableViewportPolicy.FIXED_ROW_DP
        val rowHeight = (baseHeight * rowScale).coerceIn(TimetableViewportPolicy.MIN_ROW_DP, TimetableViewportPolicy.MAX_ROW_DP)
        val height = if (week) 84.dp + (56.dp + 60.dp * fontScale) * weekContentScale
        else (maxOf(rowHeight.dp, 36.dp * fontScale) * 2 + datePadding + 36.dp) * gridScale

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (fitted.isEmpty()) {
                SupportingText(stringResource(R.string.u16_example_course, DateUtils.localizedDay(shown.first(), context)))
                Text(name, style = ClassyType.headline, color = colors.onSurface)
                Text(room, style = ClassyType.callout, color = colors.onSurfaceVariant)
            } else {
                if (shown.size < enabled.size) SupportingText(
                    stringResource(R.string.u16_example_partial, shown.size, enabled.size))
                if (!week) SupportingText(stringResource(R.string.u16_example_periods))
                val courses = remember(name, room, shown) {
                    shown.map { day -> CourseEntity(id = -day.toLong(), groupId = "preview-$day", tableId = -1,
                        courseName = name, room = room, day = day, startNode = 1, step = 2,
                        startWeek = 1, endWeek = 20, color = "#6750A4") }
                }
                Box(Modifier.fillMaxWidth().height(height).settingsCard(colors.background, ClassyShapes.md)
                    .clearAndSetSemantics { hideFromAccessibility() }) {
                    CompositionLocalProvider(LocalCourseClockOverride provides date.atTime(7, 30)) {
                        if (week) FullWeekView(courses, visibleDays = shown.toSet(), displayMode = displayMode,
                            timeJson = times, todayDate = date, startDate = date.toString(), onCourseClick = {}, userInputEnabled = false)
                        else CardsGridView(courses, timeSlots = TimeTableUtils.timeSlotsFor(times), visibleDays = shown.toSet(),
                            showDate = showDate, startDate = date.toString(), today = -1, todayDate = date,
                            onCourseClick = {}, timeJson = times, rowHeightScale = rowScale, userInputEnabled = false)
                    }
                    Box(Modifier.matchParentSize().pointerInput(Unit) {
                        awaitPointerEventScope { while (true) awaitPointerEvent() }
                    })
                }
            }
        }
    }
}
