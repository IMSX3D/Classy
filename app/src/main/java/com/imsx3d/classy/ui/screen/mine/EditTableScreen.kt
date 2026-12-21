package com.imsx3d.classy.ui.screen.mine

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import com.imsx3d.classy.ui.component.PeriodRowsSaver
import com.imsx3d.classy.ui.component.SmartPeriodDraftSaver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyDialog
import com.imsx3d.classy.ui.classy.ClassyOverlayState
import com.imsx3d.classy.ui.component.EditorActionState
import com.imsx3d.classy.data.entity.SmartPeriodConfig
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.component.SettingsFamilyScaffold
import com.imsx3d.classy.ui.component.SectionHeader
import com.imsx3d.classy.ui.component.SupportingText
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.component.SettingsTextFieldRow
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import com.imsx3d.classy.ui.component.DatePickerField
import com.imsx3d.classy.ui.component.ClassyDateValueDialog
import com.imsx3d.classy.ui.component.PickerInitialValues
import com.imsx3d.classy.ui.component.PeriodTableOption as TimeSlotEditorPeriodTableOption
import com.imsx3d.classy.ui.component.TimeSlotEditor
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CancellationException
import com.imsx3d.classy.ui.component.sleepyExpandEnter
import com.imsx3d.classy.ui.theme.primaryFilledButtonColors
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.ui.theme.ClassyLayout
import androidx.compose.animation.core.animateFloatAsState
import com.imsx3d.classy.ui.component.sleepyExpandExit
import com.imsx3d.classy.ui.component.sleepyIndicatorSpec
import com.imsx3d.classy.ui.component.settingsCard
import java.time.Instant
import java.time.ZoneOffset


@Composable
internal fun PrepareTableEditor(viewModel: ScheduleViewModel) {
    LaunchedEffect(viewModel) { viewModel.periodTablesSnapshot.collect {} }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun EditTableScreen(
    tableId: Long? = null,
    pendingNewTableId: Long? = null,
    onBack: () -> Unit,
    onDiscardPending: suspend () -> Unit = {},
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
    viewModel: ScheduleViewModel = viewModel(),
    isCurrent: () -> Boolean = { true },
    onSaveCommitted: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val periodTablesSnapshot by viewModel.periodTablesSnapshot.collectAsState()
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val validationErrorMessage = stringResource(R.string.edit_table_validation_error)

    var outgoing by remember(tableId) {
        mutableStateOf<Pair<com.imsx3d.classy.data.entity.TimeTableEntity, List<com.imsx3d.classy.data.entity.PeriodTableEntity>>?>(null)
    }
    val table = outgoing?.first ?: (if (tableId != null) state.tables.find { it.id == tableId } else state.currentTable)
    val periods = outgoing?.second ?: periodTablesSnapshot
    val allPeriodTables = periods.orEmpty()
    val missingBinding = table?.periodTableId?.let { id -> allPeriodTables.none { it.id == id } } == true
    val failureMessage = stringResource(R.string.editor_action_failed)
    val actions = remember(tableId) { EditorActionState(failureMessage) }
    var confirmationBusy by remember(tableId) { mutableStateOf(false) }
    var leaving by remember(tableId) { mutableStateOf(false) }
    var showDiscard by rememberSaveable(tableId) { mutableStateOf(false) }
    var discardFailed by rememberSaveable(tableId) { mutableStateOf(false) }
    val discardPending: suspend () -> Unit = {
        confirmationBusy = true
        if (table != null && periods != null && !missingBinding) outgoing = table to allPeriodTables
        try {
            onDiscardPending()
            leaving = true
        } catch (failure: Exception) {
            outgoing = null
            throw failure
        } finally {
            confirmationBusy = false
        }
    }
    val leaveClean: () -> Unit = {
        if (isCurrent() && !leaving && !actions.busy && !confirmationBusy && !showDiscard) {
            if (pendingNewTableId == null) onBack()
            else actions.launch(scope) {
                try {
                    discardPending()
                    onBack()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    discardFailed = true
                    showDiscard = true
                }
            }
        }
    }

    if (showDiscard && (pendingNewTableId != null || leaving)) {
        val dialog = rememberSaveable(saver = ClassyOverlayState.Saver) {
            ClassyOverlayState(initiallyOpen = true).apply {
                if (discardFailed) {
                    beginConfirm()
                    failed(failureMessage)
                }
            }
        }
        ClassyDialog(
            state = dialog,
            title = stringResource(R.string.unsaved_title),
            body = stringResource(R.string.unsaved_body),
            confirmLabel = stringResource(R.string.unsaved_discard),
            cancelLabel = stringResource(R.string.unsaved_keep),
            destructive = true,
            failureMessage = failureMessage,
            onConfirm = { discardPending() },
            onClosed = {
                showDiscard = false
                discardFailed = false
                if (leaving) onBack()
            },
        )
    }

    if (periods == null || table == null || missingBinding) {
        androidx.activity.compose.BackHandler(
            enabled = isCurrent() && !showDiscard && (pendingNewTableId != null || actions.busy || confirmationBusy || leaving),
            onBack = leaveClean,
        )
        SettingsFamilyScaffold(
            title = stringResource(R.string.edit_table_title),
            onBack = leaveClean,
        ) {
            item {
                SupportingText(stringResource(
                    if (periods == null || (table == null && state.loading)) R.string.loading
                    else R.string.edit_table_not_found
                ))
            }
            if (actions.busy) item { SupportingText(stringResource(R.string.editor_working)) }
        }
        return
    }

    val wasPendingNew = rememberSaveable(table.id) { pendingNewTableId != null }
    var name by rememberSaveable(table.id) { mutableStateOf(table.name) }
    var startDate by rememberSaveable(table.id) { mutableStateOf(table.startDate) }
    var maxWeekText by rememberSaveable(table.id) { mutableStateOf(table.maxWeek.toString()) }
    var timeSlotsExpanded by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var dateError by rememberSaveable(table.id) { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable(table.id) { mutableStateOf(false) }
    var pendingBind by rememberSaveable(table.id, table.periodTableId) { mutableStateOf<Long?>(table.periodTableId) }
    var pendingRebind by rememberSaveable { mutableStateOf<Long?>(null) }

    val effectivePeriodTable = allPeriodTables.find { it.id == pendingBind }
    val timeJson = effectivePeriodTable?.timeJson ?: table.timeJson
    val slotRows = rememberSaveable(table.id, effectivePeriodTable?.id, timeJson, saver = PeriodRowsSaver) {
        mutableStateListOf<TimeTableUtils.TimeSlotRow>().apply {
            addAll(TimeTableUtils.parseTimeSlotRows(timeJson))
        }
    }
    val smartConfig = rememberSaveable(table.id, effectivePeriodTable?.id, timeJson, stateSaver = SmartPeriodDraftSaver) {
        val stored = com.imsx3d.classy.ui.component.decodeSmartPeriodConfig(
            effectivePeriodTable?.smartConfigJson ?: table.smartConfigJson
        )
        mutableStateOf(
            com.imsx3d.classy.ui.component.resolveAutoPeriodConfig(slotRows.toList(), stored)
                ?: SmartPeriodConfig(
                    totalPeriods = slotRows.size.coerceAtLeast(1),
                    startTime = slotRows.firstOrNull()?.start?.takeIf { it.isNotBlank() } ?: "08:00"
                )
        )
    }

    val draft = Json.encodeToString(listOf(name, startDate, maxWeekText, pendingBind.toString(), TimeTableUtils.buildTimeJsonFromRows(slotRows.toList()), Json.encodeToString(smartConfig.value)))
    val sourceReady = pendingBind == null || effectivePeriodTable != null
    val originalDraft = rememberSaveable(table.id) { draft }

    val handleBack: () -> Unit = {
        if (isCurrent() && !leaving && !actions.busy && !confirmationBusy && !showDiscard) {
            if (draft != originalDraft) showDiscard = true
            else leaveClean()
        }
    }
    androidx.activity.compose.BackHandler(
        enabled = isCurrent() && !showDiscard && (actions.busy || confirmationBusy || leaving || draft != originalDraft || pendingNewTableId != null),
        onBack = handleBack
    )
    if (showDiscard && pendingNewTableId == null && !leaving) com.imsx3d.classy.ui.component.DiscardChangesDialog(
        onKeepEditing = { showDiscard = false },
        onDiscard = {
            showDiscard = false
            if (isCurrent()) onBack()
        }
    )

    val defaultAppearance = rememberDefaultUiPalette(forScheduleDisplay = true) != null
    val fieldsEnabled = !actions.busy && !confirmationBusy && outgoing == null
    val updateDate: (String) -> Unit = {
        startDate = it
        dateError = false
    }
    val updateWeekCount: (String) -> Unit = { maxWeekText = it.filter(Char::isDigit) }
    val saveButton: @Composable () -> Unit = {
        Button(
            colors = primaryFilledButtonColors(),
            enabled = !actions.busy && !confirmationBusy && outgoing == null && sourceReady,
            onClick = {
                val maxWeek = maxWeekText.toIntOrNull() ?: 20
                val dateValid = startDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))
                val slotsValid = slotRows.all { it.start.matches(Regex("\\d{2}:\\d{2}")) && it.end.matches(Regex("\\d{2}:\\d{2}")) } &&
                    slotRows.all { it.start < it.end }
                dateError = !dateValid
                if (!dateValid || !slotsValid) {
                    error = validationErrorMessage.takeIf { !defaultAppearance || !slotsValid }
                    return@Button
                }
                error = null
                val smartConfigJson = try {
                    Json.encodeToString(smartConfig.value)
                } catch (e: Exception) {
                    ""
                }
                val newTimeJson = TimeTableUtils.buildTimeJsonFromRows(slotRows.toList())
                val updated = table.copy(
                    name = name.ifBlank { table.name },
                    startDate = DateUtils.normalizeStartDate(startDate),
                    maxWeek = maxWeek,
                    timeJson = newTimeJson,
                    smartConfigJson = smartConfigJson,
                    nodesPerDay = slotRows.size.coerceAtLeast(1)
                )
                val bindChanged = pendingBind != table.periodTableId
                if (bindChanged && pendingBind != null) {
                    pendingRebind = pendingBind
                    return@Button
                }
                actions.launch(scope) {
                    outgoing = table to allPeriodTables
                    try { viewModel.saveTableEditor(updated, pendingBind) }
                    catch (failure: Exception) { outgoing = null; throw failure }
                    onSaveCommitted()
                    onSaved()
                }
            },
            modifier = Modifier.fillMaxWidth().then(
                if (defaultAppearance) Modifier.heightIn(min = SleepyTheme.Buttons.ctaHeight)
                else Modifier.height(SleepyTheme.Buttons.ctaHeight)
            ),
            shape = SleepyTheme.Buttons.shape
        ) {
            if (!defaultAppearance) {
                Icon(Icons.Outlined.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(R.string.edit_table_save))
        }
    }
    SettingsFamilyScaffold(
        title = stringResource(R.string.edit_table_title),
        onBack = handleBack,
        verticalSpacing = 14.dp,
        bottomCTA = if (defaultAppearance) {{
            Column(Modifier.padding(horizontal = ClassyLayout.pagePadding, vertical = 8.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (actions.busy) SupportingText(stringResource(R.string.editor_working))
                actions.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                saveButton()
            }
        }} else null,
    ) { defaultUi ->
        if (!defaultUi) item { Spacer(modifier = Modifier.height(2.dp)) }

        item {
            val title = stringResource(R.string.edit_table_basic_info)
            if (defaultUi) Column {
                SectionHeader(title, topSpacing = 0.dp)
                EditTableBasicInfo(name, { name = it }, startDate, updateDate, maxWeekText, updateWeekCount,
                    enabled = fieldsEnabled, dateError = dateError)
            } else CardSection(title, "") {
                val fieldColors = SleepyTheme.fieldColors()
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextField(
                        value = name,
                        onValueChange = { name = it },
                        enabled = fieldsEnabled,
                        label = { Text(stringResource(R.string.edit_table_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = SleepyTheme.fieldShape,
                        colors = fieldColors
                    )
                    DatePickerField(
                        value = startDate,
                        onValueChange = updateDate,
                        label = stringResource(R.string.edit_table_start_date),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = fieldsEnabled,
                        isError = dateError
                    )
                    TextField(
                        value = maxWeekText,
                        onValueChange = updateWeekCount,
                        enabled = fieldsEnabled,
                        label = { Text(stringResource(R.string.edit_table_max_week)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = SleepyTheme.fieldShape,
                        colors = fieldColors
                    )
                }
            }
        }


        item {
            if (!sourceReady) {
                SupportingText(stringResource(R.string.edit_table_not_found))
                return@item
            }
            val arrowRotation by animateFloatAsState(
                targetValue = if (timeSlotsExpanded) 180f else 0f,
                animationSpec = sleepyIndicatorSpec(),
                label = "time-slots-arrow"
            )
            val toggle = { timeSlotsExpanded = !timeSlotsExpanded }
            val toggleLabel = stringResource(if (timeSlotsExpanded) R.string.collapse else R.string.expand)
            val slotTitle = stringResource(R.string.edit_table_time_slots)
            val slotCount = stringResource(R.string.n_periods, slotRows.size)
            val body: @Composable () -> Unit = {
                if (defaultUi) {
                    SettingsGroupRow(title = slotTitle, subtitle = slotCount, onClick = toggle,
                        modifier = Modifier.semantics { role = Role.Button; onClick(label = toggleLabel, action = null) },
                        trailing = {
                            Icon(Icons.Outlined.ExpandMore, null, Modifier.size(20.dp).rotate(arrowRotation),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        })
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().noRippleClickable(onClick = toggle).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(slotTitle, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                            Text("$slotCount · $toggleLabel", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        Icon(Icons.Outlined.ExpandMore, null, Modifier.rotate(arrowRotation), tint = colors.onSurfaceVariant)
                    }
                }

                AnimatedVisibility(
                    visible = timeSlotsExpanded,
                    enter = sleepyExpandEnter(),
                    exit = sleepyExpandExit()
                ) {
                    Column {
                        if (defaultUi) SettingsRowDivider()
                        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp,
                            top = if (defaultUi) 8.dp else 0.dp)) {
                            TimeSlotEditor(
                                rows = slotRows.toList(),
                                onRowsChange = { newRows ->
                                    slotRows.clear()
                                    slotRows.addAll(newRows)
                                },
                                smartConfig = smartConfig.value,
                                onSmartConfigChange = { smartConfig.value = it },
                                periodTableOptions = allPeriodTables.map {
                                    TimeSlotEditorPeriodTableOption(it.id, it.name, it.nodesPerDay)
                                },
                                selectedPeriodTableId = pendingBind,
                                onSelectPeriodTable = { pendingBind = it }
                            )
                        }
                    }
                }
            }
            if (defaultUi) SettingsGroupCard { body() }
            else Column(Modifier.fillMaxWidth().settingsCard(colors.surfaceContainer)) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.imsx3d.classy.ui.theme.LocalFieldHost provides colors.surfaceContainer
                ) { body() }
            }
        }

        if (!defaultUi) error?.let { msg ->
            item {
                Text(text = msg, color = colors.error, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (!defaultUi && (actions.busy || actions.error != null)) item {
            if (actions.busy) com.imsx3d.classy.ui.component.SupportingText(stringResource(R.string.editor_working))
            actions.error?.let { Text(it, color = colors.error) }
        }

        if (!defaultUi) item { saveButton() }

        if (!wasPendingNew) {
            item {
                if (defaultUi) {
                    TextButton(onClick = { showDeleteConfirm = true }, enabled = !actions.busy && !confirmationBusy) {
                        Text(stringResource(R.string.edit_table_delete), color = if (actions.busy || confirmationBusy)
                            MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                    }
                } else {
                Button(
                    onClick = { showDeleteConfirm = true },
                    enabled = !actions.busy && !confirmationBusy,
                    modifier = Modifier.fillMaxWidth().height(SleepyTheme.Buttons.regularHeight),
                    shape = SleepyTheme.Buttons.shape,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.errorContainer)
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, tint = colors.onErrorContainer)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.edit_table_delete), color = colors.onErrorContainer)
                }
                }
            }
        }

        if (!defaultUi) item { Spacer(modifier = Modifier.height(28.dp)) }
    }

    if (showDeleteConfirm) {
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
        var deleted by rememberSaveable { mutableStateOf(false) }
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.edit_table_delete_confirm), destructive = true,
            body = state.courses.count { it.tableId == table.id }.takeIf {
                !state.loading && state.selectedTableId == table.id && it > 0
            }?.let {
                stringResource(R.string.edit_table_delete_msg_count, table.name, it)
            } ?: stringResource(R.string.edit_table_delete_msg, table.name),
            confirmLabel = stringResource(R.string.delete), failureMessage = failureMessage,
            onConfirm = {
                confirmationBusy = true
                outgoing = table to allPeriodTables
                try { viewModel.awaitDeleteTable(table.id); deleted = true }
                catch (failure: Exception) { outgoing = null; throw failure }
                finally { confirmationBusy = false }
            }, onClosed = { showDeleteConfirm = false; if (deleted) onDeleted() })
    }

    if (pendingRebind != null) {
        val targetId = pendingRebind
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
        var saved by rememberSaveable { mutableStateOf(false) }
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.period_table_bind_preview_title),
            body = stringResource(R.string.period_table_bind_preview_body),
            confirmLabel = stringResource(R.string.period_table_preview_confirm), failureMessage = failureMessage,
            onConfirm = {
                check(targetId != null && allPeriodTables.any { it.id == targetId })
                confirmationBusy = true
                outgoing = table to allPeriodTables
                try { viewModel.saveTableEditor(table.copy(name = name.ifBlank { table.name },
                    startDate = DateUtils.normalizeStartDate(startDate), maxWeek = maxWeekText.toIntOrNull() ?: 20), targetId) }
                catch (failure: Exception) { outgoing = null; throw failure }
                finally { confirmationBusy = false }
                onSaveCommitted()
                saved = true
            }, onClosed = { pendingRebind = null; if (saved) onSaved() })
    }
}

@Composable
internal fun EditTableBasicInfo(
    name: String, onNameChange: (String) -> Unit,
    startDate: String, onDateChange: (String) -> Unit,
    weeks: String, onWeeksChange: (String) -> Unit,
    enabled: Boolean, dateError: Boolean,
) {
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    SettingsGroupCard {
        SettingsTextFieldRow(name, onNameChange, stringResource(R.string.edit_table_name),
            Modifier.testTag("table-basic-name"), enabled, KeyboardOptions(imeAction = ImeAction.Next))
        SettingsRowDivider()
        SettingsTextFieldRow(startDate, onDateChange, stringResource(R.string.edit_table_start_date),
            Modifier.testTag("table-basic-date"), enabled, KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
            error = if (dateError) stringResource(R.string.start_date_format) else null,
            trailingIcon = {
                IconButton(onClick = { showCalendar = true }, enabled = enabled,
                    modifier = Modifier.size(ClassyLayout.minimumTouchTarget).testTag("table-basic-calendar")) {
                    Icon(Icons.Outlined.CalendarMonth, stringResource(R.string.select_date))
                }
            })
        SettingsRowDivider()
        SettingsTextFieldRow(weeks, onWeeksChange, stringResource(R.string.edit_table_max_week),
            Modifier.testTag("table-basic-weeks"), enabled, KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done))
    }
    if (showCalendar) ClassyDateValueDialog(
        initialMillis = PickerInitialValues.dateMillis(startDate), yearRange = PickerInitialValues.dateYears,
        onDismiss = { showCalendar = false },
        onConfirm = { millis -> onDateChange(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
    )
}

@Composable
private fun CardSection(title: String, subtitle: String, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, SleepyTheme.shapes.extraLarge)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        androidx.compose.runtime.CompositionLocalProvider(
            com.imsx3d.classy.ui.theme.LocalFieldHost provides colors.surfaceContainer
        ) { content() }
    }
}
