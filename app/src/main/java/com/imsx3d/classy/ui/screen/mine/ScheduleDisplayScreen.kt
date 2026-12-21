package com.imsx3d.classy.ui.screen.mine

import com.imsx3d.classy.ui.component.SettingsResetFeedback
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp


import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsChoiceRow
import com.imsx3d.classy.ui.component.SettingsDisclosureRow
import com.imsx3d.classy.ui.component.ScheduleDisplayExample
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.ClassyTimeValueDialog
import com.imsx3d.classy.ui.component.SectionHeader
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsTitledGroup
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.component.SettingsResetRow
import com.imsx3d.classy.ui.component.SettingsSliderRow
import com.imsx3d.classy.ui.component.SettingsSwitchRow
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.GridCourseInfo
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.PreferenceGroup
import com.imsx3d.classy.util.TimetableViewportPolicy
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun ScheduleDisplayScreen(onBack: () -> Unit, onOpenHoliday: () -> Unit = {}) {
    val palette = rememberDefaultUiPalette(forScheduleDisplay = true)
    if (palette == null) {
        ScheduleDisplayContent(onBack, onOpenHoliday)
    } else {
        val inherited = MaterialTheme.colorScheme
        val colors = remember(inherited, palette) { palette.scheduleDisplayScheme(inherited) }
        CompositionLocalProvider(LocalDefaultUiPalette provides palette) {
            MaterialTheme(colorScheme = colors) { ScheduleDisplayContent(onBack, onOpenHoliday) }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ScheduleDisplayContent(onBack: () -> Unit, onOpenHoliday: () -> Unit) {
    var resetVersion by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val defaultUi = LocalDefaultUiPalette.current != null
    var expandedChoice by remember { mutableStateOf<String?>(null) }
    var expandedExample by rememberSaveable { mutableStateOf<String?>(null) }

    var holidayGrey by remember(resetVersion) { mutableStateOf(AppPrefs.isHolidayGreyHoliday(context)) }
    var titleCentered by remember(resetVersion) { mutableStateOf(AppPrefs.isCourseTitleCentered(context)) }
    var style by remember(resetVersion) { mutableStateOf(AppPrefs.getHolidayStyle(context)) }
    var displayMode by remember(resetVersion) { mutableStateOf(AppPrefs.getDisplayMode(context)) }
    var gridSubInfo by remember(resetVersion) { mutableStateOf(AppPrefs.getGridSubInfo(context)) }
    var startView by remember(resetVersion) { mutableStateOf(AppPrefs.getStartView(context)) }
    var autoHideEmptyEvening by remember(resetVersion) { mutableStateOf(AppPrefs.isGridAutoHideEmptyEvening(context)) }
    var gridAdaptiveHeight by remember(resetVersion) { mutableStateOf(AppPrefs.isGridAdaptiveHeight(context)) }
    var eveningStart by remember(resetVersion) { mutableStateOf(AppPrefs.getGridEveningStart(context)) }

    var cornerRatio by remember(resetVersion) { mutableStateOf(AppPrefs.getGridCornerRatio(context)) }
    var gridScale by remember(resetVersion) { mutableStateOf(AppPrefs.getGridScale(context)) }
    var weekScale by remember(resetVersion) { mutableStateOf(AppPrefs.getWeekScale(context)) }
    var weekTwoColumn by remember(resetVersion) { mutableStateOf(AppPrefs.isWeekTwoColumn(context)) }
    var weekHideEmptyDays by remember(resetVersion) { mutableStateOf(AppPrefs.isWeekHideEmptyDays(context)) }
    var showDate by remember(resetVersion) { mutableStateOf(AppPrefs.isShowDate(context)) }
    var visibleDays by remember(resetVersion) { mutableStateOf(AppPrefs.getVisibleDays(context)) }
    var weekendModes by remember(resetVersion) { mutableStateOf(AppPrefs.getWeekendVisibility(context)) }

    @Composable
    fun Example(key: String, week: Boolean = false) {
        if (defaultUi) {
            SettingsRowDivider()
            SettingsDisclosureRow(stringResource(R.string.settings_sample_preview), expandedExample == key,
                { expandedExample = if (expandedExample == key) null else key }) {
                ScheduleDisplayExample(week, AppPrefs.getVisibleDays(context, (1..7).toSet()), showDate, displayMode,
                    gridAdaptiveHeight, gridScale, weekScale, weekTwoColumn)
            }
        }
    }

    val widgetScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    fun refreshWidgets() {
        widgetScope.launch { com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(context) }
    }

    fun reset(group: PreferenceGroup) {
        if (!SettingsResetFeedback.preferences(context, group) {
            AppPrefs.resetGroup(context, group)
        }) return
        resetVersion++
        refreshWidgets()
    }
    @Composable
    fun resetRow(group: PreferenceGroup, titleRes: Int) {
        SettingsResetRow(secondary = defaultUi, groupTitle = stringResource(titleRes)) { reset(group) }
    }
    @Composable
    fun Choice(key: String, title: String, options: List<String>, selectedKey: Int,
               onSelect: (Int) -> Unit, subtitle: String? = null, startGroupReset: Boolean = false) {
        val inlineReset = startGroupReset && defaultUi
        SettingsChoiceRow(
            title, options, selectedKey, { if (it != selectedKey) onSelect(it) }, subtitle, expandedChoice == key,
            onExpandedChange = { open ->
                if (open) expandedChoice = key
                else if (expandedChoice == key) expandedChoice = null
            },
            inlineActionLabel = stringResource(R.string.settings_restore_group).takeIf { inlineReset },
            inlineAction = if (inlineReset) { modifier ->
                SettingsResetRow(secondary = true, groupTitle = title, inline = true, modifier = modifier) {
                    reset(PreferenceGroup.Start)
                }
            } else null,
            fallbackAction = if (inlineReset) {
                { resetRow(PreferenceGroup.Start, R.string.settings_start_view) }
            } else null,
        )
    }
    @Composable
    fun VisibleDaysPreferences(includeInlineExplanation: Boolean) {
        SettingsSwitchRow(title = stringResource(R.string.settings_show_date),
            checked = showDate,
            onCheckedChange = { showDate = it; AppPrefs.setShowDate(context, it); refreshWidgets() })
        SettingsRowDivider()
        if (includeInlineExplanation) {
            Text(
                text = stringResource(R.string.settings_visible_days_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)
            )
        }
        (1..5).forEach { day ->
            val checked = day in visibleDays
            SettingsSwitchRow(
                title = DateUtils.localizedDay(day, context),
                checked = checked,
                onCheckedChange = { on ->
                    val next = if (on) visibleDays + day else visibleDays - day
                    if (next.any { it in 1..5 } || weekendModes.values.any { it == com.imsx3d.classy.util.WeekendVisibility.Always }) {
                        visibleDays = next
                        AppPrefs.setVisibleWeekdays(context, next)
                        refreshWidgets()
                    } else {
                        android.widget.Toast.makeText(context, R.string.select_at_least_one_day, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            )
            SettingsRowDivider()
        }
        (6..7).forEach { day ->
            val modes = com.imsx3d.classy.util.WeekendVisibility.entries
            Choice("weekend-$day",
                title = DateUtils.localizedDay(day, context),
                options = listOf(stringResource(R.string.weekend_always), stringResource(R.string.weekend_when_scheduled), stringResource(R.string.weekend_hidden)),
                selectedKey = modes.indexOf(weekendModes.getValue(day)),
                onSelect = { index ->
                    val next = weekendModes + (day to modes[index])
                    if (visibleDays.any { it in 1..5 } || next.values.any { it == com.imsx3d.classy.util.WeekendVisibility.Always }) {
                        weekendModes = next
                        AppPrefs.setWeekendVisibility(context, day, modes[index])
                        refreshWidgets()
                    } else {
                        android.widget.Toast.makeText(context, R.string.select_at_least_one_day, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            )
            if (day != 7) SettingsRowDivider()
        }
        Example("days")
        resetRow(PreferenceGroup.Days, R.string.settings_visible_days)
    }

    ClassyScrollingPage(
        title = stringResource(R.string.schedule_display_title),
        onBack = onBack,
        groupedSpacing = defaultUi,
    ) {

        item {
            SettingsGroupCard {
                Choice("start",
                    title = stringResource(R.string.settings_start_view),
                    subtitle = if (defaultUi) null else stringResource(R.string.display_start_hint),
                    options = listOf(
                            stringResource(R.string.settings_start_view_full),
                            stringResource(R.string.settings_start_view_cards)
                        ),
                    selectedKey = if (startView == "full") 0 else 1,
                    onSelect = { i ->
                            val v = if (i == 0) "full" else "cards"
                            startView = v; AppPrefs.setStartView(context, v)
                        },
                    startGroupReset = true,
                )
                if (!defaultUi) resetRow(PreferenceGroup.Start, R.string.settings_start_view)
            }
        }
        if (!defaultUi) item {
            SectionHeader(
                title = stringResource(R.string.display_grid_section),
                topSpacing = 0.dp
            )
        }
        if (!defaultUi) stickyHeader { com.imsx3d.classy.ui.component.StickyScheduleSettingsPreview(week = false) }
        item {
            SettingsTitledGroup(if (defaultUi) stringResource(R.string.display_grid_section) else null) {
                Choice("title",
                    title = stringResource(R.string.course_title_position),
                    options = listOf(stringResource(R.string.course_title_top), stringResource(R.string.course_title_center)),
                    selectedKey = if (titleCentered) 1 else 0,
                    onSelect = { titleCentered = it == 1; AppPrefs.setCourseTitleCentered(context, titleCentered) }
                )
                SettingsRowDivider()
                Choice("sub-info",
                    title = stringResource(R.string.settings_grid_sub_info),
                    subtitle = stringResource(R.string.grid_info_hint),
                    options = GridCourseInfo.entries.map { mode ->
                        stringResource(when (mode) {
                            GridCourseInfo.RoomFirst -> R.string.grid_room_first
                            GridCourseInfo.TeacherFirst -> R.string.grid_teacher_first
                            GridCourseInfo.RoomOnly -> R.string.grid_room_only
                            GridCourseInfo.TeacherOnly -> R.string.grid_teacher_only
                            GridCourseInfo.Hidden -> R.string.settings_grid_sub_none
                        })
                    },
                    selectedKey = GridCourseInfo.from(gridSubInfo).ordinal,
                    onSelect = { i ->
                        gridSubInfo = GridCourseInfo.entries[i].key
                        AppPrefs.setGridSubInfo(context, gridSubInfo)
                        refreshWidgets()
                    },
                )
                SettingsRowDivider()
            Choice("grid-size",
                title = stringResource(R.string.settings_grid_size),
                    subtitle = stringResource(R.string.settings_grid_adaptive_height_sub),
                options = listOf(stringResource(R.string.settings_grid_size_auto), stringResource(R.string.settings_grid_size_manual)),
                selectedKey = if (gridAdaptiveHeight) 0 else 1,
                onSelect = { gridAdaptiveHeight = it == 0; AppPrefs.setGridAdaptiveHeight(context, gridAdaptiveHeight) }
            )
            if (!gridAdaptiveHeight) {
            SettingsSliderRow(
                title = stringResource(R.string.settings_pill_scale),
                valueText = "${(gridScale * 100).roundToInt()}%",
                value = gridScale,
                onValueChange = { gridScale = it; AppPrefs.setGridScale(context, gridScale) },
                onValueChangeFinished = { AppPrefs.setGridScale(context, gridScale) },
                valueRange = 0.7f..1.3f
            )
            }
                SettingsSliderRow(title = stringResource(R.string.settings_pill_corner),
                    valueText = "${(cornerRatio * 100).roundToInt()}%", value = cornerRatio,
                    onValueChange = { cornerRatio = it; AppPrefs.setGridCornerRatio(context, cornerRatio) },
                    valueRange = 0f..2f)
                Example("grid")
                resetRow(PreferenceGroup.Grid, R.string.display_grid_section)
            }
        }
        if (!defaultUi) item { SectionHeader(stringResource(R.string.display_week_section)) }
        if (!defaultUi) stickyHeader { com.imsx3d.classy.ui.component.StickyScheduleSettingsPreview(week = true) }
        item {
            SettingsTitledGroup(if (defaultUi) stringResource(R.string.display_week_section) else null) {
                Choice("display-mode",
                    title = stringResource(R.string.settings_display_mode),
                    options = listOf(
                            stringResource(R.string.settings_display_node),
                            stringResource(R.string.settings_display_time)
                        ),
                    selectedKey = if (displayMode == "node") 0 else 1,
                    onSelect = { i ->
                            val v = if (i == 0) "node" else "time"
                            displayMode = v; AppPrefs.setDisplayMode(context, v); refreshWidgets()
                        },
                )
                SettingsRowDivider()
            SettingsSliderRow(
                title = stringResource(R.string.settings_pill_week_scale),
                valueText = "${(weekScale * 100).roundToInt()}%",
                value = weekScale,
                onValueChange = { weekScale = it; AppPrefs.setWeekScale(context, weekScale) },
                onValueChangeFinished = { AppPrefs.setWeekScale(context, weekScale) },
                valueRange = 0.7f..1.3f
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_week_two_column),
                checked = weekTwoColumn,
                onCheckedChange = { weekTwoColumn = it; AppPrefs.setWeekTwoColumn(context, it) }
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_week_hide_empty),
                subtitle = stringResource(if (defaultUi) R.string.u16_hidden_days_keep_courses else R.string.display_empty_hint),
                checked = weekHideEmptyDays,
                onCheckedChange = { weekHideEmptyDays = it; AppPrefs.setWeekHideEmptyDays(context, it) }
            )
                Example("week", week = true)
                resetRow(PreferenceGroup.Week, R.string.display_week_section)
            }
        }

        if (!defaultUi) item {
            SectionHeader(
                title = stringResource(R.string.settings_visible_days),
                topSpacing = 12.dp
            )
        }
        if (!defaultUi) stickyHeader { com.imsx3d.classy.ui.component.StickyScheduleSettingsPreview(week = false) }
        item {
            if (defaultUi) {
                Column {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics { heading() }) {
                        SectionHeader(
                            title = stringResource(R.string.settings_visible_days),
                            subtitle = stringResource(R.string.settings_visible_days_sub),
                            topSpacing = 0.dp,
                        )
                    }
                    SettingsGroupCard { VisibleDaysPreferences(includeInlineExplanation = false) }
                }
            } else {
                SettingsTitledGroup(null) {
                    VisibleDaysPreferences(includeInlineExplanation = true)
                }
            }
        }
        if (!defaultUi) stickyHeader { androidx.compose.foundation.layout.Spacer(Modifier.heightIn(min = 0.dp)) }
        if (!defaultUi) item { SectionHeader(stringResource(R.string.display_holiday_section)) }
        item {
            SettingsTitledGroup(if (defaultUi) stringResource(R.string.display_holiday_section) else null) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_holiday_holiday),
                    subtitle = stringResource(R.string.settings_holiday_holiday_sub),
                    checked = holidayGrey,
                    onCheckedChange = { holidayGrey = it; AppPrefs.setHolidayGreyHoliday(context, it); refreshWidgets() }
                )
                SettingsRowDivider()
                if (holidayGrey) {
                Choice("holiday-style",
                    title = stringResource(R.string.settings_holiday_style),
                    subtitle = stringResource(R.string.display_style_hint),
                    options = listOf(stringResource(R.string.settings_holiday_style_grey), stringResource(R.string.settings_holiday_style_strikethrough)),
                    selectedKey = if (style == "strikethrough") 1 else 0,
                    onSelect = { index ->
                        style = if (index == 1) "strikethrough" else "grey"
                        AppPrefs.setHolidayStyle(context, style)
                        refreshWidgets()
                    }
                )
                SettingsRowDivider()
                }
                SettingsGroupRow(
                    title = stringResource(R.string.settings_holiday_title),
                    subtitle = stringResource(R.string.settings_holiday_entry_sub),
                    onClick = onOpenHoliday,
                    trailing = {
                        Icon(
                            if (defaultUi) Icons.AutoMirrored.Outlined.KeyboardArrowRight else Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                )
                resetRow(PreferenceGroup.HolidayDisplay, R.string.display_holiday_section)
            }
        }
        if (!defaultUi) item {
            SectionHeader(
                title = stringResource(R.string.settings_lab),
                topSpacing = 12.dp
            )
        }
        if (!defaultUi) item {
            Text(
                text = stringResource(R.string.settings_lab_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        item {
            SettingsTitledGroup(if (defaultUi) stringResource(R.string.settings_lab) else null) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_grid_auto_hide_evening),
                    subtitle = stringResource(R.string.settings_grid_auto_hide_evening_sub),
                    checked = autoHideEmptyEvening,
                    onCheckedChange = {
                        autoHideEmptyEvening = it
                        AppPrefs.setGridAutoHideEmptyEvening(context, it)
                    }
                )
                if (autoHideEmptyEvening) {
                    SettingsRowDivider()
                    EveningStartRow(eveningStart, defaultUi) { value ->
                        eveningStart = value
                        AppPrefs.setGridEveningStart(context, value)
                    }
                }

                SettingsRowDivider()
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_grid_pinch_zoom),
                    subtitle = stringResource(R.string.grid_pinch_save_hint),
                    checked = AppPrefs.isGridPinchZoom(context),
                    onCheckedChange = { AppPrefs.setGridPinchZoom(context, it) }
                )
                resetRow(PreferenceGroup.GridLab, R.string.settings_lab)
            }
        }
    }
}

@Composable
internal fun EveningStartRow(value: String, defaultUi: Boolean, onConfirm: (String) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val time = remember(value) { TimetableViewportPolicy.parseEveningStart(value) }
    val format = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT) }
    SettingsTimeValueRow(
        label = stringResource(R.string.settings_grid_evening_start),
        time = time.format(format),
        defaultUi = defaultUi,
        onClick = { picking = true },
    )
    if (picking) ClassyTimeValueDialog(
        initial = time,
        onDismiss = { picking = false },
        onConfirm = { onConfirm(it.format(format)) },
    )
}
