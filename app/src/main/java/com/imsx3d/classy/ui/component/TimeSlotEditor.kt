package com.imsx3d.classy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassySpace
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.data.entity.SmartPeriodConfig
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.TimeTableUtils
import com.imsx3d.classy.util.TimeTableUtils.TimeSlotRow
import com.imsx3d.classy.ui.component.GlasenseIconButton
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

fun resolveAutoPeriodConfig(
    rows: List<TimeSlotRow>,
    stored: SmartPeriodConfig?
): SmartPeriodConfig? {
    val standard = rows.filter { it.edgeClass == null }.sortedBy { it.node }
    if (standard.isEmpty() || standard.first().node != 1 ||
        standard.map { it.node } != (1..standard.size).toList()
    ) {
        return TimeTableUtils.inferSmartPeriodConfig(standard, stored)
    }
    if (stored != null) {
        val derived = stored.derive()
        val matches = derived.size == standard.size && derived.withIndex().all { (i, d) ->
            d.node == standard[i].node && d.start == standard[i].start && d.end == standard[i].end
        }
        if (matches) return stored
    }
    return TimeTableUtils.inferSmartPeriodConfig(standard, stored)
}

fun mergeAutoRows(
    existingRows: List<TimeSlotRow>,
    derivedStandardRows: List<TimeSlotRow>
): List<TimeSlotRow> {
    var nextStandard = 0
    val merged = existingRows.mapNotNull { row ->
        if (row.edgeClass != null) {
            row
        } else {
            derivedStandardRows.getOrNull(nextStandard++)
        }
    }.toMutableList()
    if (nextStandard < derivedStandardRows.size) {
        merged += derivedStandardRows.drop(nextStandard)
    }
    return merged
}

fun decodeSmartPeriodConfig(json: String?): SmartPeriodConfig? =
    json?.takeIf { it.isNotBlank() }?.let { raw ->
        runCatching { Json.decodeFromString<SmartPeriodConfig>(raw) }.getOrNull()
    }

fun missingTimeAutoSeed(rows: List<TimeSlotRow>): SmartPeriodConfig? {
    val standard = rows.filter { it.edgeClass == null }.sortedBy { it.node }
    if (standard.isEmpty() || standard.size > 48 ||
        standard.map { it.node } != (1..standard.size).toList() ||
        standard.none { it.start.isBlank() || it.end.isBlank() }) return null
    val start = standard.first().start.takeIf {
        runCatching { com.imsx3d.classy.data.entity.RoutinePlan.minuteOfDay(it) }.isSuccess
    } ?: "08:00"
    return SmartPeriodConfig(startTime = start, totalPeriods = standard.size,
        breaks = listOf(com.imsx3d.classy.data.entity.BreakOption(10)),
        transitionAssignments = List(standard.size - 1) { 0 })
}

@Composable
fun TimeSlotEditor(
    rows: List<TimeSlotRow>,
    onRowsChange: (List<TimeSlotRow>) -> Unit,
    smartConfig: SmartPeriodConfig = SmartPeriodConfig(),
    onSmartConfigChange: (SmartPeriodConfig) -> Unit = {},
    modifier: Modifier = Modifier,
    periodTableOptions: List<PeriodTableOption> = emptyList(),
    selectedPeriodTableId: Long? = null,
    onSelectPeriodTable: (Long?) -> Unit = {},
    excludePeriodTableId: Long? = null,
    clearBindingOnEdit: Boolean = false,
    scrollPeriodTableList: Boolean = true,
    showManualCount: Boolean = true,
) {
    var mode by rememberSaveable {
        mutableStateOf(when {
            selectedPeriodTableId != null -> Mode.PeriodTable
            resolveAutoPeriodConfig(rows, smartConfig) == smartConfig -> Mode.Auto
            else -> Mode.Manual
        })
    }


    var modeError by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSeedJson by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingSeed = decodeSmartPeriodConfig(pendingSeedJson)
    var generatedNotice by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(mode, smartConfig) {
        if (mode == Mode.Auto) {
            onRowsChange(mergeAutoRows(rows, smartConfig.derive()))
        }
    }

    val invalidAutoMessage = stringResource(R.string.dialogs_seed_invalid)
    val switchToAuto = {
        val resolved = resolveAutoPeriodConfig(rows, smartConfig)
        if (resolved == null) {
            val seed = missingTimeAutoSeed(rows)
            if (seed != null) {
                pendingSeedJson = Json.encodeToString(seed)
                modeError = null
            } else {
                modeError = invalidAutoMessage
            }
        } else {
            modeError = null
            if (clearBindingOnEdit && (selectedPeriodTableId ?: 0L) > 0L) onSelectPeriodTable(null)
            onSmartConfigChange(resolved)
            mode = Mode.Auto
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(ClassySpace.sectionTop)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PeriodMethodChoice(
                current = mode,
                onChange = { next ->
                    if (clearBindingOnEdit && (selectedPeriodTableId ?: 0L) > 0L && next == Mode.Manual) onSelectPeriodTable(null)
                    if (next == Mode.Auto) switchToAuto() else mode = next
                },
                hasPeriodTableOption = periodTableOptions.any { it.id != excludePeriodTableId } || selectedPeriodTableId != null
            )
            modeError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = ClassyType.callout) }
            if (generatedNotice) Text(stringResource(R.string.routine_generated_hint),
                style = ClassyType.callout, color = MaterialTheme.colorScheme.primary)
            else if ((selectedPeriodTableId == null || selectedPeriodTableId <= 0) && rows.any { it.start.isBlank() || it.end.isBlank() }) {
                SupportingText(stringResource(R.string.routine_missing_hint))
            } else if (mode == Mode.Auto) {
                SupportingText(stringResource(R.string.routine_auto_hint))
            }
        }

        when (mode) {
            Mode.Manual -> ManualTimeSlotEditor(
                rows = rows,
                onRowsChange = onRowsChange,
                showCount = showManualCount,
            )
            Mode.Auto -> SmartPeriodEditor(
                config = smartConfig,
                onConfigChange = onSmartConfigChange
            )
            Mode.PeriodTable -> PeriodTableBindTab(
                options = periodTableOptions.filterNot { it.id == excludePeriodTableId },
                selectedId = selectedPeriodTableId,
                onSelect = onSelectPeriodTable,
                scrollList = scrollPeriodTableList
            )
        }
    }
    pendingSeed?.let { seed ->
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.dialogs_seed_title),
            body = androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.dialogs_seed_body, seed.totalPeriods, seed.startTime),
            confirmLabel = androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.dialogs_seed_confirm),
            onClosed = { pendingSeedJson = null }, onConfirm = {
                if (clearBindingOnEdit && (selectedPeriodTableId ?: 0L) > 0L) onSelectPeriodTable(null)
                onSmartConfigChange(seed)
                generatedNotice = true
                mode = Mode.Auto
            })
    }
}


enum class Mode { Manual, Auto, PeriodTable }

data class PeriodTableOption(val id: Long, val name: String, val nodesPerDay: Int)

@Composable
private fun PeriodMethodChoice(current: Mode, onChange: (Mode) -> Unit, hasPeriodTableOption: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    val modes = if (hasPeriodTableOption) Mode.entries else listOf(Mode.Manual, Mode.Auto)
    SettingsChoiceRow(
        title = stringResource(R.string.period_edit_method),
        options = modes.map {
            stringResource(
                when (it) {
                    Mode.Manual -> R.string.mode_manual
                    Mode.Auto -> R.string.mode_auto
                    Mode.PeriodTable -> R.string.period_tables_tab
                }
            )
        },
        selectedKey = modes.indexOf(current),
        onSelect = { index -> if (modes[index] != current) onChange(modes[index]) },
        expanded = expanded,
        onExpandedChange = { expanded = it },
    )
}

@Composable
private fun PeriodTableBindTab(
    options: List<PeriodTableOption>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
    scrollList: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (scrollList) Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()) else Modifier),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BindChoiceRow(
            title = stringResource(R.string.period_table_unbound),
            selected = selectedId == null,
            onClick = { onSelect(null) }
        )
        options.forEach { opt ->
            BindChoiceRow(
                title = opt.name,
                subtitle = stringResource(
                    if (opt.id == -1L) R.string.period_table_import_new_count else R.string.period_table_nodes_count,
                    opt.nodesPerDay
                ),
                selected = selectedId == opt.id,
                onClick = { onSelect(opt.id) }
            )
        }
    }
}

@Composable
private fun BindChoiceRow(title: String, selected: Boolean, onClick: () -> Unit, subtitle: String? = null) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SleepyTheme.shapes.medium)
            .background(colors.surface)
            .noRippleClickable(onClick)
            .semantics { this.selected = selected; role = Role.RadioButton }
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                Icons.Outlined.Check,
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Spacer(modifier = Modifier.width(26.dp))
        }
    }
}

@Composable
private fun ManualTimeSlotEditor(
    rows: List<TimeSlotRow>,
    onRowsChange: (List<TimeSlotRow>) -> Unit,
    showCount: Boolean,
) {
    val bottom = remember { BringIntoViewRequester() }
    var addedNode by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(rows.size, addedNode) {
        if (addedNode != null && rows.lastOrNull()?.node == addedNode) {
            bottom.bringIntoView()
            addedNode = null
        }
    }
    val group: @Composable () -> Unit = {
        SettingsGroupCard {
            rows.forEachIndexed { index, row ->
                if (index > 0) SettingsRowDivider()
                TimeSlotRowItem(
                    row = row,
                    previousEnd = rows.getOrNull(index - 1)?.end,
                    canDelete = rows.size > 1,
                    onStartChange = { newStart ->
                        onRowsChange(rows.map { if (it.node == row.node) it.copy(start = newStart) else it })
                    },
                    onEndChange = { newEnd ->
                        onRowsChange(rows.map { if (it.node == row.node) it.copy(end = newEnd) else it })
                    },
                    onDelete = {
                        onRowsChange(TimeTableUtils.removeAndRenumber(rows, row.node))
                    }
                )
            }
            if (rows.isNotEmpty()) SettingsRowDivider()
            Column(Modifier.bringIntoViewRequester(bottom)) {
                SettingsGroupRow(title = stringResource(R.string.add_period),
                    leading = { Icon(Icons.Outlined.Add, null, Modifier.size(20.dp)) },
                    onClick = {
                        val updated = TimeTableUtils.appendEmptyRow(rows)
                        addedNode = updated.last().node
                        onRowsChange(updated)
                    })
            }
        }
    }
    if (showCount) {
        SettingsSection(stringResource(R.string.n_periods, rows.size)) { group() }
    } else {
        group()
    }
}

@Composable
private fun TimeSlotRowItem(
    row: TimeSlotRow,
    previousEnd: String?,
    canDelete: Boolean,
    onStartChange: (String) -> Unit,
    onEndChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.course_node_format, row.node),
                modifier = Modifier.weight(1f),
                style = ClassyType.headline,
                color = colors.onSurface
            )
            if (canDelete) {
                GlasenseIconButton(
                    icon = Icons.Outlined.RemoveCircleOutline,
                    contentDescription = stringResource(R.string.delete_period),
                    onClick = onDelete,
                    tint = colors.onSurfaceVariant)
            }
        }
        AdaptiveTimeRangeFields(
            previousEnd = previousEnd,
            start = row.start,
            end = row.end,
            startLabel = stringResource(R.string.start_label),
            endLabel = stringResource(R.string.end_label),
            onStartChange = onStartChange,
            onEndChange = onEndChange,
            valueStyle = ClassyType.importantTime,
        )
    }
}
