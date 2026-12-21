package com.imsx3d.classy.ui.screen.mine

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.DatePickerField
import com.imsx3d.classy.ui.component.PickerInitialValues
import com.imsx3d.classy.ui.component.SectionHeader
import com.imsx3d.classy.ui.component.SettingsChoiceRow
import com.imsx3d.classy.ui.component.SettingsDisclosureRow
import com.imsx3d.classy.ui.component.SettingsFamilyScaffold
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupFold
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.classy.ClassyExposedAnchoredMenu
import com.imsx3d.classy.ui.classy.ClassyMenuAction
import com.imsx3d.classy.ui.classy.ClassyMenuGroupDivider
import com.imsx3d.classy.ui.component.SettingsNoteRow
import com.imsx3d.classy.ui.component.SettingsRowSegmented
import com.imsx3d.classy.ui.component.SettingsSwitchRow
import com.imsx3d.classy.ui.component.settingsCard
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.HolidayEntry
import com.imsx3d.classy.util.HolidayManager
import com.imsx3d.classy.util.HolidayRange
import com.imsx3d.classy.util.HolidayRangeOps
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.imsx3d.classy.ui.component.GlasenseIconButton
import java.time.LocalDate
import com.imsx3d.classy.ui.component.GlasenseButton

private sealed interface HolidayUiState {
    data object Loading : HolidayUiState
    data object Failed : HolidayUiState
    data object Empty : HolidayUiState
    data class Loaded(val entries: List<HolidayEntry>) : HolidayUiState
}

private data class EditingTarget(val range: HolidayRange, val isNew: Boolean)

private const val MIN_YEAR = 2005
private const val MAX_YEAR = 2049

private fun getHolidayTransfers(context: android.content.Context, tableId: Long) =
    AppPrefs.getHolidayTransfers(context, tableId)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HolidaySettingsScreen(
    onBack: () -> Unit,
    tableId: Long? = null,
    viewModel: com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var year by rememberSaveable { mutableStateOf(LocalDate.now().year) }
    var helpExpanded by rememberSaveable { mutableStateOf(false) }
    var state by remember { mutableStateOf<HolidayUiState>(HolidayUiState.Loading) }
    var loadJob by remember { mutableStateOf<Job?>(null) }
    var overrides by remember { mutableStateOf(AppPrefs.getHolidayRanges(context)) }
    var editing by rememberSaveable(stateSaver = HolidayEditingSaver) { mutableStateOf<EditingTarget?>(null) }
    var activeTableId by rememberSaveable(tableId) { mutableStateOf(tableId) }
    var transfers by remember(activeTableId) {
        mutableStateOf(activeTableId?.let { getHolidayTransfers(context, it) } ?: emptyList())
    }
    val vmState by viewModel.state.collectAsState()
    val dayNames = remember { context.resources.getStringArray(com.imsx3d.classy.R.array.day_names) }

    fun reload() { overrides = AppPrefs.getHolidayRanges(context) }

    fun saveTransfer(sourceDate: LocalDate, targetDate: LocalDate?, segmentId: String) {
        val id = activeTableId ?: return
        AppPrefs.updateHolidayTransfer(context, id, sourceDate, targetDate, segmentId)
        transfers = AppPrefs.getHolidayTransfers(context, id)
        run {
            viewModel.refreshTransfer()
            val app = context.applicationContext
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                try { com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(app) } catch (_: Throwable) {}
                try {
                    (app as? com.imsx3d.classy.SleepyApp)?.notificationScheduler?.scheduleAll()
                } catch (_: Throwable) {}
            }
        }
    }

    fun saveRange(range: HolidayRange) {
        val next = overrides.filter { it.id != range.id }.toMutableList()
        next.add(range)
        AppPrefs.setHolidayRanges(context, next)
        reload()
    }

    fun deleteRange(range: HolidayRange) {
        val known = overrides.any { it.id == range.id }
        val next = overrides.filter { it.id != range.id }.toMutableList()
        if (!known) {
            next.add(
                HolidayRange(
                    HolidayRangeOps.newId(), range.name, range.startDate, range.endDate,
                    HolidayRangeOps.REMOVED, networkKeyOf(range.type, range.startDate)
                )
            )
        }
        AppPrefs.setHolidayRanges(context, next)
        reload()
    }

    fun restoreRange(range: HolidayRange) {
        AppPrefs.setHolidayRanges(context, overrides.filter { it.id != range.id })
        reload()
    }

    fun load(targetYear: Int, force: Boolean = false) {
        loadJob?.cancel()
        loadJob = scope.launch {
            state = HolidayUiState.Loading
            val entries = if (force) {
                HolidayManager.refreshYearEntries(context, targetYear)
            } else {
                HolidayManager.getYearEntries(context, targetYear)
            }
            overrides = AppPrefs.getHolidayRanges(context)
            state = when {
                entries.isEmpty() && HolidayManager.isYearFetchFailed(targetYear) -> HolidayUiState.Failed
                else -> HolidayUiState.Loaded(entries)
            }
        }
    }

    LaunchedEffect(year) { load(year) }

    SettingsFamilyScaffold(
        title = stringResource(R.string.holiday_page_title),
        onBack = onBack
    ) { defaultUi ->
        item {
            SettingsGroupCard {
            val colors = MaterialTheme.colorScheme
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlasenseIconButton(
                    icon = Icons.Outlined.ChevronLeft,
                    contentDescription = stringResource(R.string.holiday_year_prev),
                    onClick = { year-- },
                    enabled = year > MIN_YEAR)
                Text(
                    text = year.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                GlasenseIconButton(
                    icon = Icons.Outlined.ChevronRight,
                    contentDescription = stringResource(R.string.holiday_year_next),
                    onClick = { year++ },
                    enabled = year < MAX_YEAR)
            }
            }
        }

        item {
            SectionHeader(stringResource(R.string.holiday_makeup_title))
        }

        item {
            SettingsGroupCard {
                SettingsNoteRow(
                    text = stringResource(if (tableId == null) R.string.holiday_makeup_no_table
                        else R.string.holiday_makeup_subtitle),
                    topPadding = 12.dp
                )
                if (activeTableId != null && vmState.tables.isNotEmpty()) {
                    SettingsRowDivider()
                    HolidayTimetableScope(
                        tables = vmState.tables,
                        activeTableId = activeTableId,
                        onSelect = { activeTableId = it },
                    )
                }
                if (defaultUi && tableId != null) {
                    SettingsRowDivider()
                    SettingsDisclosureRow(
                        title = stringResource(R.string.holiday_transfer_help_title),
                        expanded = helpExpanded,
                        onToggle = { helpExpanded = !helpExpanded }
                    ) {
                        SettingsNoteRow(stringResource(R.string.holiday_transfer_help), topPadding = 12.dp)
                    }
                } else if (!defaultUi) {
                    SettingsGroupFold(
                        title = stringResource(R.string.holiday_transfer_help_title),
                        expanded = helpExpanded,
                        onToggle = { helpExpanded = !helpExpanded }
                    ) {
                        com.imsx3d.classy.ui.component.SupportingText(stringResource(R.string.holiday_transfer_help))
                    }
                }
            }
        }

        val loaded = state as? HolidayUiState.Loaded
        if (loaded != null) {
            val merged = HolidayRangeOps.mergeSegments(loaded.entries, overrides)
            val userRangeIds = overrides.map { it.id }.toSet()
            val holidaySegments = merged.active.filter { it.type == HolidayManager.TYPE_PUBLIC_HOLIDAY }
            val workdaySegments = merged.active.filter { it.type == HolidayManager.TYPE_TRANSFER_WORKDAY }

            if (holidaySegments.isNotEmpty()) {
                holidaySegments.forEach { seg ->
                    item(key = "holiday:${seg.id}") {
                        HolidayTransferCard(
                            segment = seg,
                            transfers = transfers,
                            canSetTransfer = activeTableId != null,
                            defaultUi = defaultUi,
                            workdayDates = workdaySegments
                                .flatMap { s -> generateSequence(s.startDate) { if (it < s.endDate) it.plusDays(1) else null } }
                                .distinct()
                                .sorted(),
                            dayNames = dayNames,
                            onPick = { source, target -> saveTransfer(source, target, seg.id) },
                            onEditSegment = { editing = resolveEditTarget(seg, userRangeIds) }
                        )
                    }
                }
                val yearDates = holidaySegments
                    .flatMap { s -> generateSequence(s.startDate) { if (it < s.endDate) it.plusDays(1) else null } }
                    .toSet()
                val orphanEntries = transfers.filter { it.sourceDate !in yearDates }.sortedBy { it.sourceDate }
                if (orphanEntries.isNotEmpty()) {
                    item {
                        HolidayOrphanCard(
                            entries = orphanEntries,
                            dayNames = dayNames,
                            onClear = { source -> saveTransfer(source, null, "orphan") }
                        )
                    }
                }
            }
            if (merged.removed.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.holiday_removed_section)) }
                item {
                    HolidayRemovedCard(
                        segments = merged.removed,
                        onRestore = { restoreRange(it) }
                    )
                }
            }
            item {
                GlasenseButton(
                    text = stringResource(R.string.holiday_add_entry),
                    onClick = {
                        editing = EditingTarget(
                            HolidayRange(
                                id = HolidayRangeOps.newId(),
                                name = "",
                                startDate = LocalDate.of(year, 1, 1),
                                endDate = LocalDate.of(year, 1, 1),
                                type = HolidayManager.TYPE_PUBLIC_HOLIDAY,
                                sourceKey = null
                            ),
                            isNew = true
                        )
                    }
                )
            }
        }
        item {
            SettingsGroupCard {
            val colors = MaterialTheme.colorScheme
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.holiday_source_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    when (state) {
                        HolidayUiState.Loading -> com.imsx3d.classy.ui.component.GlasenseSpinner(
                            modifier = Modifier.padding(2.dp)
                        )
                        else -> GlasenseIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.holiday_data_refresh),
                            onClick = { load(year, force = true) },
                            tint = colors.onSurfaceVariant
                        )
                    }
                }
                if (state is HolidayUiState.Failed) {
                    Text(
                        stringResource(R.string.holiday_data_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                    )
                } else if (state is HolidayUiState.Empty ||
                    (state as? HolidayUiState.Loaded)?.entries?.isEmpty() == true) {
                    Text(
                        stringResource(R.string.holiday_data_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                    )
                }
            }
            }
        }


    }

    editing?.let { t ->
        HolidayRangeEditDialog(
            target = t.range,
            isNew = t.isNew,
            onDismiss = { editing = null },
            onSave = { range ->
                saveRange(range)
            },
            onDelete = { range ->
                deleteRange(range)
            }
        )
    }
}

@Composable
internal fun HolidayTimetableScope(
    tables: List<com.imsx3d.classy.data.entity.TimeTableEntity>,
    activeTableId: Long?,
    onSelect: (Long) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val title = stringResource(R.string.holiday_makeup_timetable)
    val activeIndex = tables.indexOfFirst { it.id == activeTableId }
    if (tables.size == 1 && activeIndex == 0) {
        SettingsGroupRow(title = title, subtitle = tables.single().name)
    } else if (tables.isNotEmpty()) {
        SettingsChoiceRow(
            title = title,
            options = tables.map { it.name },
            selectedKey = activeIndex,
            expanded = expanded,
            onExpandedChange = { expanded = it },
            onSelect = { onSelect(tables[it].id) },
        )
    }
}

private fun networkKeyOf(type: String, date: LocalDate) =
    "${if (type == HolidayManager.TYPE_TRANSFER_WORKDAY) "workday" else "holiday"}:$date"

private fun resolveEditTarget(segment: HolidayRange, userRangeIds: Set<String>): EditingTarget =
    if (segment.id in userRangeIds) {
        EditingTarget(segment, isNew = false)
    } else {
        EditingTarget(
            segment.copy(sourceKey = networkKeyOf(segment.type, segment.startDate)),
            isNew = false
        )
    }

private fun segmentDateLabel(seg: HolidayRange): String =
    if (seg.startDate == seg.endDate) {
        DateUtils.shortDateSlash(seg.startDate)
    } else {
        "${DateUtils.shortDateSlash(seg.startDate)} – ${DateUtils.shortDateSlash(seg.endDate)}"
    }


@Composable
private fun HolidayTransferCard(
    segment: HolidayRange,
    transfers: List<com.imsx3d.classy.util.HolidayTransferEntry>,
    canSetTransfer: Boolean,
    defaultUi: Boolean,
    workdayDates: List<LocalDate>,
    dayNames: Array<String>,
    onPick: (LocalDate, LocalDate?) -> Unit,
    onEditSegment: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val title = segment.name.ifBlank { DateUtils.shortDateSlash(segment.startDate) }
    val subtitle = segmentDateLabel(segment)
    val dates = remember(segment) {
        generateSequence(segment.startDate) { if (it < segment.endDate) it.plusDays(1) else null }
            .toList()
    }
    var expanded by rememberSaveable(segment.id) { mutableStateOf(false) }
    val mappedCount = dates.count { date -> transfers.any { it.sourceDate == date } }
    SettingsGroupCard {
        SettingsGroupRow(
            title = title,
            subtitle = subtitle,
            onClick = if (defaultUi) null else ({ expanded = !expanded }),
            trailing = {
                GlasenseIconButton(
                    icon = Icons.Outlined.Edit,
                    contentDescription = stringResource(R.string.holiday_transfer_edit_segment),
                    onClick = onEditSegment,
                    tint = colors.onSurfaceVariant
                )
            }
        )
        val details: @Composable (Boolean) -> Unit = { interactive ->
            Text(stringResource(R.string.holiday_transfer_columns),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            dates.forEach { date ->
                androidx.compose.runtime.key(date) {
                    HolidayTransferRow(
                        date = date,
                        targetDate = transfers.lastOrNull { it.sourceDate == date }?.targetDate,
                        workdayDates = workdayDates,
                        dayNames = dayNames,
                        interactive = interactive,
                        onPick = { picked -> onPick(date, picked) }
                    )
                }
            }
        }
        if (defaultUi && canSetTransfer && dates.isNotEmpty()) {
            SettingsRowDivider()
            SettingsDisclosureRow(
                stringResource(R.string.holiday_transfer_summary, mappedCount),
                expanded,
                onToggle = { expanded = !expanded }
            ) { interactive ->
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { details(interactive) }
            }
        } else if (!defaultUi) {
            SettingsGroupFold(
                title = if (canSetTransfer) stringResource(R.string.holiday_transfer_summary, mappedCount)
                    else stringResource(R.string.holiday_makeup_no_table),
                expanded = expanded,
                onToggle = { expanded = !expanded },
            ) { if (canSetTransfer) details(expanded) }
        }
    }
}

@Composable
private fun HolidayOrphanCard(
    entries: List<com.imsx3d.classy.util.HolidayTransferEntry>,
    dayNames: Array<String>,
    onClear: (LocalDate) -> Unit
) {
    SettingsGroupCard {
        HolidayOrphanRows(entries, dayNames, onClear)
    }
}

@Composable
private fun HolidayOrphanRows(
    entries: List<com.imsx3d.classy.util.HolidayTransferEntry>,
    dayNames: Array<String>,
    onClear: (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.holiday_transfer_orphan_title),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.holiday_transfer_orphan_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
        entries.forEach { entry ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${DateUtils.shortDateSlash(entry.sourceDate)} → ${DateUtils.shortDateSlash(entry.targetDate)}" +
                        " (${dayNames[entry.targetDate.dayOfWeek.value - 1]})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onClear(entry.sourceDate) },
                    modifier = Modifier.height(SleepyTheme.Buttons.regularHeight),
                    shape = SleepyTheme.Buttons.shape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer
                    )
                ) { Text(stringResource(R.string.holiday_transfer_clear)) }
            }
        }
    }
}

@Composable
internal fun HolidayTransferRow(
    date: LocalDate,
    targetDate: LocalDate?,
    workdayDates: List<LocalDate>,
    dayNames: Array<String>,
    interactive: Boolean = true,
    onPick: (LocalDate?) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val leftLabel = remember(date, dayNames) {
        "${DateUtils.shortDateSlash(date)} (${dayNames[date.dayOfWeek.value - 1]})"
    }
    val unsetLabel = stringResource(R.string.holiday_transfer_not_set)
    val rightLabel = remember(targetDate, dayNames, unsetLabel) {
        if (targetDate == null) unsetLabel
        else "${DateUtils.shortDateSlash(targetDate)} (${dayNames[targetDate.dayOfWeek.value - 1]})"
    }
    val pickOtherLabel = stringResource(R.string.holiday_transfer_pick_other)
    val noMappingLabel = stringResource(R.string.holiday_makeup_unset)
    var menuOpen by remember(date) { mutableStateOf(false) }
    var showDatePicker by rememberSaveable(date) { mutableStateOf(false) }
    LaunchedEffect(interactive) {
        if (!interactive) {
            menuOpen = false
            showDatePicker = false
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = leftLabel,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        val targetColor = if (targetDate == null) colors.surfaceContainerHighest else colors.primaryContainer
        val targetContentColor = if (targetDate == null) colors.onSurfaceVariant else colors.onPrimaryContainer
        ExposedDropdownMenuBox(
            expanded = interactive && menuOpen,
            onExpandedChange = { if (interactive) menuOpen = it },
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = interactive)
                    .fillMaxWidth()
                    .clip(SleepyTheme.shapes.medium)
                    .background(targetColor)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = rightLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = targetContentColor,
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides targetContentColor
                ) {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = interactive && menuOpen)
                }
            }
            ClassyExposedAnchoredMenu(
                expanded = interactive && menuOpen,
                onDismissRequest = { menuOpen = false },
                shape = SleepyTheme.shapes.medium,
                containerColor = targetColor,
            ) {
                workdayDates.forEach { wd ->
                    ClassyMenuAction(
                        "${DateUtils.shortDateSlash(wd)} (${dayNames[wd.dayOfWeek.value - 1]})",
                        contentColor = targetContentColor,
                        onClick = { onPick(wd); menuOpen = false }
                    )
                }
                if (workdayDates.isNotEmpty()) ClassyMenuGroupDivider()
                ClassyMenuAction(
                    noMappingLabel,
                    contentColor = targetContentColor,
                    onClick = { onPick(null); menuOpen = false }
                )
                ClassyMenuAction(
                    pickOtherLabel,
                    contentColor = targetContentColor,
                    onClick = { menuOpen = false; showDatePicker = true }
                )
            }
        }
    }
    if (interactive && showDatePicker) com.imsx3d.classy.ui.component.ClassyDateValueDialog(
        initialMillis = targetDate?.toString()?.let(PickerInitialValues::dateMillis),
        onDismiss = { showDatePicker = false },
        onConfirm = { millis -> onPick(java.time.Instant.ofEpochMilli(millis)
            .atZone(java.time.ZoneOffset.UTC).toLocalDate()) })
}

@Composable
private fun HolidayRemovedCard(
    segments: List<HolidayRange>,
    onRestore: (HolidayRange) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    if (com.imsx3d.classy.ui.theme.LocalDefaultUiPalette.current != null) {
        SettingsGroupCard {
            segments.forEachIndexed { index, segment ->
                val dateLabel = segmentDateLabel(segment)
                SettingsGroupRow(
                    title = segment.name.ifBlank { dateLabel },
                    subtitle = dateLabel.takeIf { segment.name.isNotBlank() },
                    trailing = {
                        TextButton(onClick = { onRestore(segment) }) {
                            Text(stringResource(R.string.holiday_restore))
                        }
                    },
                )
                if (index != segments.lastIndex) SettingsRowDivider()
            }
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth().settingsCard(colors.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        segments.forEachIndexed { index, segment ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = segment.name.ifBlank { DateUtils.shortDateSlash(segment.startDate) },
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(segmentDateLabel(segment), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = { onRestore(segment) },
                    modifier = Modifier.height(SleepyTheme.Buttons.regularHeight),
                    shape = SleepyTheme.Buttons.shape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer
                    )
                ) { Text(stringResource(R.string.holiday_restore)) }
            }
            if (index != segments.lastIndex) HorizontalDivider(color = colors.outlineVariant.copy(alpha = SleepyTheme.Alpha.hairline))
        }
    }
}

@Composable
internal fun HolidayRangeEditDialog(
    target: HolidayRange,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (HolidayRange) -> Unit,
    onDelete: (HolidayRange) -> Unit
) {
    val initial = HolidayRangeDraft(target.name, target.startDate.toString(), target.endDate.toString(), target.type)
    val state = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initial, HolidayDraftSaver, initiallyOpen = true)
    val draft = state.draft
    val start = runCatching { LocalDate.parse(draft.start) }.getOrNull()
    val end = runCatching { LocalDate.parse(draft.end) }.getOrNull()
    val valid = start != null && end != null && !end.isBefore(start)
    val startField = com.imsx3d.classy.ui.classy.rememberClassyFieldState()
    val endField = com.imsx3d.classy.ui.classy.rememberClassyFieldState()
    val deletion = com.imsx3d.classy.ui.classy.rememberClassyOverlayState()
    var deleted by rememberSaveable { mutableStateOf(false) }
    var choosingType by remember(target.id) { mutableStateOf(false) }
    com.imsx3d.classy.ui.classy.ClassySheet.Form(state,
        title = stringResource(if (isNew) R.string.holiday_add_title else R.string.holiday_edit_title),
        saveEnabled = valid, onClosed = onDismiss,
        onSave = { value -> onSave(HolidayRange(target.id, value.name.trim(), LocalDate.parse(value.start),
            LocalDate.parse(value.end), value.type, target.sourceKey)) }) {
        com.imsx3d.classy.ui.classy.ClassySheet.Field(
            error = if (start == null) stringResource(R.string.holiday_date_invalid) else null, touched = startField.touched) {
            DatePickerField(draft.start, { startField.edited(); state.edit(draft.copy(start = it)) },
                stringResource(R.string.holiday_name_label_date), Modifier.fillMaxWidth(), enabled = !state.busy)
        }
        com.imsx3d.classy.ui.classy.ClassySheet.Field(
            error = if (!valid) stringResource(R.string.holiday_date_invalid) else null, touched = endField.touched) {
            DatePickerField(draft.end, { endField.edited(); state.edit(draft.copy(end = it)) },
                stringResource(R.string.holiday_name_label_end), Modifier.fillMaxWidth(), enabled = !state.busy)
        }
        TextField(draft.name, { state.edit(draft.copy(name = it)) }, enabled = !state.busy,
            label = { Text(stringResource(R.string.holiday_name_label)) }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), shape = SleepyTheme.fieldShape, colors = SleepyTheme.fieldColors())
        val types = listOf(HolidayManager.TYPE_PUBLIC_HOLIDAY, HolidayManager.TYPE_TRANSFER_WORKDAY)
        SettingsChoiceRow(
            title = stringResource(R.string.holiday_rule_type),
            options = listOf(stringResource(R.string.holiday_type_holiday), stringResource(R.string.holiday_type_workday)),
            selectedKey = types.indexOf(draft.type),
            onSelect = { state.edit(draft.copy(type = types[it])) },
            expanded = choosingType,
            onExpandedChange = { choosingType = it },
            enabled = state.isOpen && !state.busy,
        )
        if (!isNew) com.imsx3d.classy.ui.classy.ClassyU13Button(stringResource(R.string.holiday_delete_range),
            enabled = !state.busy, dangerous = true, modifier = Modifier.fillMaxWidth()) { deletion.open() }
    }
    com.imsx3d.classy.ui.classy.ClassyDialog(deletion,
        title = stringResource(R.string.holiday_delete_range), confirmLabel = stringResource(R.string.delete), destructive = true,
        onConfirm = { onDelete(target); deleted = true }, onClosed = { if (deleted) state.discard() })
}

private data class HolidayRangeDraft(val name: String, val start: String, val end: String, val type: String)
private val HolidayDraftSaver = androidx.compose.runtime.saveable.Saver<HolidayRangeDraft, List<String>>(
    save = { listOf(it.name, it.start, it.end, it.type) },
    restore = { HolidayRangeDraft(it[0], it[1], it[2], it[3]) })
private val HolidayEditingSaver = androidx.compose.runtime.saveable.Saver<EditingTarget?, List<String>>(
    save = { value -> value?.let { listOf(it.range.id, it.range.name, it.range.startDate.toString(), it.range.endDate.toString(),
        it.range.type, it.range.sourceKey.orEmpty(), it.isNew.toString()) } ?: emptyList() },
    restore = { if (it.isEmpty()) null else EditingTarget(HolidayRange(it[0], it[1], LocalDate.parse(it[2]), LocalDate.parse(it[3]),
        it[4], it[5].ifEmpty { null }), it[6].toBoolean()) })
