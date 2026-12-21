package com.imsx3d.classy.ui.screen.mine

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import com.imsx3d.classy.ui.classy.ClassyAnchoredMenu
import com.imsx3d.classy.ui.classy.ClassyHeaderIconButton
import com.imsx3d.classy.ui.classy.ClassyMenuAction
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import com.imsx3d.classy.ui.component.PeriodRowsSaver
import com.imsx3d.classy.ui.component.SmartPeriodDraftSaver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.data.entity.SmartPeriodConfig
import com.imsx3d.classy.ui.component.SettingsFamilyScaffold
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsTextFieldRow
import com.imsx3d.classy.ui.component.SupportingText
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.component.TimeSlotEditor
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.TimeTableUtils
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.imsx3d.classy.ui.component.sleepyExpandEnter
import com.imsx3d.classy.ui.theme.primaryFilledButtonColors
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import androidx.compose.animation.core.animateFloatAsState
import com.imsx3d.classy.ui.component.sleepyExpandExit
import com.imsx3d.classy.ui.component.sleepyIndicatorSpec
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.classy.ClassySpace
import androidx.compose.foundation.layout.Box

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PeriodTableEditScreen(
    periodTableId: Long,
    isNewUnsaved: Boolean = false,
    onBack: () -> Unit,
    isCurrent: () -> Boolean = { true },
    scheduleOpeningRequested: Boolean = false,
    onKeepEditing: () -> Unit = {},
    viewModel: ScheduleViewModel = viewModel()
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val validationErrorMessage = stringResource(R.string.edit_table_validation_error)
    val courseNodeFormat = stringResource(R.string.course_node_format)
    val deleteBlockedFormat = stringResource(R.string.period_table_delete_blocked)
    val periodTablesSnapshot by viewModel.periodTablesSnapshot.collectAsState()
    val periodTables = periodTablesSnapshot.orEmpty()
    val scheduleState by viewModel.state.collectAsState()
    val creating = rememberSaveable(periodTableId) { isNewUnsaved }
    val title = stringResource(if (creating) R.string.period_table_new else R.string.period_table_edit)
    val failureMessage = stringResource(R.string.editor_action_failed)
    val actions = remember(periodTableId) { com.imsx3d.classy.ui.component.EditorActionState(failureMessage) }
    var unsavedNew by rememberSaveable(periodTableId) { mutableStateOf(isNewUnsaved) }
    var previousScheduleNotice by remember(periodTableId) { mutableStateOf(false) }
    val showScheduleNotice = if (isCurrent()) scheduleOpeningRequested else previousScheduleNotice
    SideEffect { if (isCurrent()) previousScheduleNotice = scheduleOpeningRequested }

    var outgoingTable by remember(periodTableId) { mutableStateOf<PeriodTableEntity?>(null) }
    val loadedPeriodTable = periodTables.find { it.id == periodTableId }
    val periodTable = outgoingTable ?: loadedPeriodTable
    val discardNewAndBack: () -> Unit = {
        if (isCurrent() && !actions.busy) {
            if (!unsavedNew) onBack()
            else actions.launch(scope) {
                outgoingTable = periodTable
                try { viewModel.discardNewPeriodTable(periodTableId) }
                catch (failure: Exception) { outgoingTable = null; throw failure }
                unsavedNew = false
                onBack()
            }
        }
    }
    if (periodTable == null) {
        androidx.activity.compose.BackHandler(enabled = isCurrent() && (unsavedNew || actions.busy),
            onBack = discardNewAndBack)
        SettingsFamilyScaffold(
            title = title,
            onBack = discardNewAndBack,
            bottomCTA = if (showScheduleNotice) {
                { PeriodScheduleRequestNotice(isCurrent() && !actions.busy, onKeepEditing) }
            } else null,
        ) {
            actions.error?.let { message -> item { SupportingText(message) } }
            item {
                SupportingText(stringResource(
                    if (periodTablesSnapshot == null) R.string.loading else R.string.edit_table_not_found
                ))
            }
        }
        return
    }

    var name by rememberSaveable(periodTable.id) { mutableStateOf(periodTable.name) }
    var timeSlotsExpanded by rememberSaveable { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingPreview by rememberSaveable(stateSaver = PeriodPreviewSaver) { mutableStateOf<TimeTableUtils.PeriodTablePreview?>(null) }
    var pendingSave by rememberSaveable(stateSaver = PeriodEntitySaver) { mutableStateOf<PeriodTableEntity?>(null) }
    var showDeleteConfirm by rememberSaveable(periodTable.id) { mutableStateOf(false) }
    var confirmationBusy by rememberSaveable(periodTable.id) { mutableStateOf(false) }
    var deleteBlockedMsg by rememberSaveable(periodTable.id) { mutableStateOf<String?>(null) }
    var deleteBlockedCount by rememberSaveable(periodTable.id) { mutableStateOf(0) }
    var showCopyDialog by rememberSaveable(periodTable.id) { mutableStateOf(false) }
    var copyName by rememberSaveable(periodTable.id) { mutableStateOf("") }
    var showShareSheet by remember(periodTable.id) { mutableStateOf(false) }
    var showActions by remember(periodTable.id) { mutableStateOf(false) }

    val slotRows = rememberSaveable(periodTable.id, periodTable.updatedAt, periodTable.timeJson, saver = PeriodRowsSaver) {
        mutableStateListOf<TimeTableUtils.TimeSlotRow>().apply {
            addAll(TimeTableUtils.parseTimeSlotRows(periodTable.timeJson))
        }
    }
    val smartConfig = rememberSaveable(periodTable.id, periodTable.smartConfigJson, stateSaver = SmartPeriodDraftSaver) {
        val stored = com.imsx3d.classy.ui.component.decodeSmartPeriodConfig(periodTable.smartConfigJson)
        mutableStateOf(
            com.imsx3d.classy.ui.component.resolveAutoPeriodConfig(slotRows.toList(), stored)
                ?: SmartPeriodConfig(
                    totalPeriods = slotRows.size.coerceAtLeast(1),
                    startTime = slotRows.firstOrNull()?.start?.takeIf { it.isNotBlank() } ?: "08:00"
                )
        )
    }

    val draft = Json.encodeToString(listOf(name, TimeTableUtils.buildTimeJsonFromRows(slotRows.toList()), Json.encodeToString(smartConfig.value)))
    val originalDraft = rememberSaveable(periodTable.id) { draft }
    var showDiscard by rememberSaveable(periodTable.id) { mutableStateOf(false) }
    val handleBack: () -> Unit = {
        if (isCurrent() && !actions.busy && !confirmationBusy) {
            if (draft != originalDraft) showDiscard = true
            else discardNewAndBack()
        }
    }
    androidx.activity.compose.BackHandler(
        enabled = isCurrent() && (actions.busy || confirmationBusy || draft != originalDraft || unsavedNew),
        onBack = handleBack
    )
    if (showDiscard) com.imsx3d.classy.ui.component.DiscardChangesDialog(
        onKeepEditing = {
            showDiscard = false
            if (scheduleOpeningRequested) onKeepEditing()
        },
        onDiscard = {
            showDiscard = false
            discardNewAndBack()
        }
    )

    val defaultAppearance = rememberDefaultUiPalette(forScheduleDisplay = true) != null
    val canExport = !actions.busy && !confirmationBusy && draft == originalDraft && !unsavedNew && outgoingTable == null
    val copyTable: () -> Unit = {
        actions.launch(scope) {
            copyName = checkNotNull(viewModel.suggestPeriodTableCopyName(periodTable.id))
            showCopyDialog = true
        }
    }
    val saveButton: @Composable () -> Unit = {
        Button(
            colors = primaryFilledButtonColors(),
            enabled = !actions.busy && !confirmationBusy && !scheduleState.loading && outgoingTable == null,
            onClick = {
                if (scheduleState.loading) return@Button
                val valid = slotRows.isNotEmpty() &&
                    slotRows.all { it.start.matches(Regex("\\d{2}:\\d{2}")) && it.end.matches(Regex("\\d{2}:\\d{2}")) } &&
                    slotRows.all { it.start < it.end }
                if (!valid) {
                    error = validationErrorMessage
                    return@Button
                }
                error = null
                val smartConfigJson = try {
                    Json.encodeToString(smartConfig.value)
                } catch (e: Exception) {
                    ""
                }
                val newTimeJson = TimeTableUtils.buildTimeJsonFromRows(slotRows.toList())
                val updated = periodTable.copy(
                    name = name.ifBlank { periodTable.name },
                    timeJson = newTimeJson,
                    smartConfigJson = smartConfigJson,
                    nodesPerDay = slotRows.size.coerceAtLeast(1)
                )
                pendingSave = updated
                actions.launch(scope) {
                    val boundIds = scheduleState.tables
                        .filter { it.periodTableId == periodTable.id }
                        .map { it.id }
                        .toSet()
                    if (boundIds.isEmpty()) {
                        outgoingTable = periodTable
                        try { viewModel.awaitUpdatePeriodTableContent(updated) }
                        catch (failure: Exception) { outgoingTable = null; throw failure }
                        unsavedNew = false
                        onBack()
                        return@launch
                    }
                    val allCourses = viewModel.getAllCourses().filter { it.tableId in boundIds }
                    pendingPreview = TimeTableUtils.previewPeriodTableChange(periodTable.timeJson, newTimeJson, allCourses)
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
            Text(stringResource(R.string.period_table_save))
        }
    }
    SettingsFamilyScaffold(
        title = title,
        onBack = handleBack,
        itemGapOverride = ClassySpace.sectionTop,
        bottomCTA = if (defaultAppearance || showScheduleNotice) {
            {
                Column(Modifier.padding(horizontal = ClassyLayout.pagePadding, vertical = 8.dp)) {
                    if (showScheduleNotice) {
                        PeriodScheduleRequestNotice(isCurrent() && !actions.busy && !confirmationBusy, onKeepEditing)
                    }
                    if (defaultAppearance) {
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        if (actions.busy) SupportingText(stringResource(R.string.editor_working))
                        actions.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        saveButton()
                    }
                }
            }
        } else null,
        actions = {
            if (!creating) Box {
                ClassyHeaderIconButton(
                    Icons.Outlined.MoreHoriz, stringResource(R.string.period_table_actions, periodTable.name),
                    enabled = !actions.busy && !confirmationBusy && outgoingTable == null,
                    onClick = { showActions = true },
                )
                ClassyAnchoredMenu(
                    expanded = showActions && !actions.busy && !confirmationBusy && outgoingTable == null,
                    onDismissRequest = { showActions = false },
                ) {
                    ClassyMenuAction(stringResource(R.string.period_table_share_sheet_title),
                        icon = Icons.Outlined.Share, enabled = canExport,
                        onClick = { showActions = false; showShareSheet = true })
                    ClassyMenuAction(stringResource(R.string.period_table_copy),
                        icon = Icons.Outlined.ContentCopy, enabled = canExport,
                        onClick = { showActions = false; copyTable() })
                    if (!canExport) SupportingText(stringResource(R.string.editor_save_before_export),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
        }
    ) { defaultUi ->
        item {
            SettingsGroupCard {
                SettingsTextFieldRow(
                    value = name,
                    onValueChange = { name = it },
                    enabled = !actions.busy && !confirmationBusy,
                    label = stringResource(R.string.period_table_name_label),
                )
            }
        }

        item {
            val toggleLabel = stringResource(if (timeSlotsExpanded) R.string.collapse else R.string.expand)
            val arrowRotation by animateFloatAsState(
                targetValue = if (timeSlotsExpanded) 180f else 0f,
                animationSpec = sleepyIndicatorSpec(),
                label = "time-slots-arrow"
            )
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { role = Role.Button; onClick(label = toggleLabel, action = null) }
                        .noRippleClickable(feedbackShape = SleepyTheme.fieldShape) { timeSlotsExpanded = !timeSlotsExpanded }
                        .heightIn(min = ClassyLayout.minimumTouchTarget)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = stringResource(R.string.period_table_lesson_times),
                            style = ClassyType.title,
                            color = colors.onSurface
                        )
                        Text(
                            text = stringResource(R.string.n_periods, slotRows.size),
                            style = ClassyType.callout,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.rotate(arrowRotation)
                    )
                }

                AnimatedVisibility(
                    visible = timeSlotsExpanded,
                    enter = sleepyExpandEnter(),
                    exit = sleepyExpandExit()
                ) {
                    Column(Modifier.padding(top = 8.dp)) {
                        TimeSlotEditor(
                            rows = slotRows.toList(),
                            onRowsChange = { newRows ->
                                slotRows.clear()
                                slotRows.addAll(newRows)
                            },
                            smartConfig = smartConfig.value,
                            onSmartConfigChange = { smartConfig.value = it },
                            showManualCount = false,
                        )
                    }
                }
            }
        }

        if (!defaultUi) error?.let { msg ->
            item {
                Text(text = msg, color = colors.error, style = MaterialTheme.typography.bodyMedium)
            }
        }

        val boundTables = scheduleState.tables.filter { it.periodTableId == periodTable.id }
        if (boundTables.isNotEmpty()) {
            item {
                Text(stringResource(R.string.dialogs_period_usage, boundTables.joinToString("、") { it.name }),
                        style = ClassyType.callout, color = colors.onSurfaceVariant)
            }
        }

        if (!defaultUi && (actions.busy || actions.error != null)) item {
            if (actions.busy) com.imsx3d.classy.ui.component.SupportingText(stringResource(R.string.editor_working))
            actions.error?.let { Text(it, color = colors.error) }
        }

        if (!defaultUi) item { saveButton() }

        if (!creating) {
            item {
                if (defaultUi) {
                    TextButton(onClick = { showDeleteConfirm = true }, enabled = !actions.busy && !confirmationBusy) {
                        Text(stringResource(R.string.period_table_delete_confirm), color = if (actions.busy || confirmationBusy)
                            MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                    }
                } else {
                    Button(
                        onClick = { showDeleteConfirm = true },
                        enabled = !actions.busy && !confirmationBusy,
                        modifier = Modifier.fillMaxWidth().height(SleepyTheme.Buttons.regularHeight),
                        shape = SleepyTheme.Buttons.shape,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = colors.errorContainer
                        )
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, tint = colors.onErrorContainer)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.period_table_delete_confirm), color = colors.onErrorContainer)
                    }
                }
            }
        }

        if (!defaultUi) item { Spacer(modifier = Modifier.height(28.dp)) }
    }

    if (pendingPreview != null && pendingSave != null) {
        val preview = requireNotNull(pendingPreview)
        val toSave = requireNotNull(pendingSave)
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
        var saved by rememberSaveable { mutableStateOf(false) }
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.period_table_save_preview_title),
            confirmLabel = stringResource(R.string.period_table_preview_confirm),
            onConfirm = {
                confirmationBusy = true
                outgoingTable = periodTable
                try {
                    viewModel.awaitUpdatePeriodTableContent(toSave)
                    unsavedNew = false
                    saved = true
                } catch (failure: Exception) {
                    outgoingTable = null
                    throw failure
                } finally { confirmationBusy = false }
            },
            onClosed = { pendingPreview = null; pendingSave = null; if (saved) onBack() }) {
            Text(stringResource(R.string.period_table_preview_summary,
                scheduleState.tables.count { it.periodTableId == periodTable.id }, preview.changedCourses.size, preview.unchangedCount))
            Text(stringResource(R.string.dialogs_bound_tables, scheduleState.tables.filter { it.periodTableId == periodTable.id }
                .joinToString("、") { it.name }.ifEmpty { stringResource(R.string.dialogs_none) }), style = MaterialTheme.typography.bodySmall)
            preview.changedCourses.take(8).forEach { change ->
                val nodes = if (change.changedNodes.size == 1) courseNodeFormat.format(change.changedNodes.first().toString())
                    else "${change.changedNodes.first()}-${change.changedNodes.last()}"
                Text("${change.courseName}($nodes): ${change.oldTime ?: "?"} → ${change.newTime ?: "?"}", style = MaterialTheme.typography.bodySmall)
            }
            if (preview.changedCourses.size > 8) Text(stringResource(R.string.period_table_preview_more, preview.changedCourses.size - 8))
        }
    }

    if (showDeleteConfirm) {
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
        var deleted by rememberSaveable { mutableStateOf(false) }
        var blocked by rememberSaveable { mutableStateOf(false) }
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.period_table_delete_confirm),
            body = stringResource(R.string.period_table_delete_msg_body, periodTable.name),
            confirmLabel = stringResource(R.string.delete), destructive = true,
            onConfirm = {
                confirmationBusy = true
                outgoingTable = periodTable
                try {
                    deleted = viewModel.deletePeriodTable(periodTable.id)
                    if (!deleted) {
                        outgoingTable = null
                        deleteBlockedCount = com.imsx3d.classy.SleepyApp.get().repository.getAllTables()
                            .count { it.periodTableId == periodTable.id }
                        blocked = true
                    }
                } catch (failure: Exception) { outgoingTable = null; throw failure }
                finally { confirmationBusy = false }
            }, onClosed = {
                showDeleteConfirm = false
                if (deleted) onBack()
                else if (blocked) deleteBlockedMsg = deleteBlockedFormat.format(deleteBlockedCount)
            })
    }

    deleteBlockedMsg?.let { message ->
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.period_table_delete_confirm), body = message,
            confirmLabel = stringResource(R.string.ok), cancelLabel = null,
            onConfirm = {}, onClosed = { deleteBlockedMsg = null })
    }

    if (showShareSheet) com.imsx3d.classy.ui.component.PeriodTableShareSheet(periodTable,
        onDismiss = { showShareSheet = false })

    if (showCopyDialog) {
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(copyName, initiallyOpen = true)
        val candidate = dialog.draft.trim()
        val nameTaken = candidate.isNotBlank() && TimeTableUtils.isTableNameTaken(candidate,
            scheduleState.tables.map { it.name }, periodTables.map { it.name })
        var copied by rememberSaveable { mutableStateOf(false) }
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.period_table_copy_dialog_title),
            confirmLabel = stringResource(R.string.ok), confirmEnabled = candidate.isNotBlank() && !nameTaken,
            onConfirm = { draft ->
                confirmationBusy = true
                try { check(viewModel.copyPeriodTableAs(periodTable.id, draft.trim()) > 0); copied = true }
                finally { confirmationBusy = false }
            },
            onClosed = { showCopyDialog = false; if (copied) onBack() }) {
            androidx.compose.material3.TextField(value = dialog.draft, onValueChange = { dialog.edit(it) }, enabled = !dialog.busy,
                label = { Text(stringResource(R.string.period_table_name_label)) }, singleLine = true,
                isError = nameTaken, supportingText = if (nameTaken) { { Text(stringResource(R.string.period_table_name_taken)) } } else null,
                modifier = Modifier.fillMaxWidth(), shape = SleepyTheme.fieldShape, colors = SleepyTheme.fieldColors())
        }
    }
}

@Composable
private fun PeriodScheduleRequestNotice(enabled: Boolean, onKeepEditing: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        SupportingText(stringResource(R.string.period_table_schedule_request))
        TextButton(enabled = enabled, onClick = onKeepEditing,
            modifier = Modifier.heightIn(min = ClassyLayout.minimumTouchTarget)) {
            Text(stringResource(R.string.unsaved_keep))
        }
    }
}

private val PeriodEntitySaver = androidx.compose.runtime.saveable.Saver<PeriodTableEntity?, List<Any>>(
    save = { value -> value?.let { listOf(it.id, it.name, it.nodesPerDay, it.timeJson, it.smartConfigJson, it.createdAt, it.updatedAt) } ?: emptyList() },
    restore = { if (it.isEmpty()) null else PeriodTableEntity(it[0] as Long, it[1] as String, it[2] as Int,
        it[3] as String, it[4] as String, it[5] as Long, it[6] as Long) })

private val PeriodPreviewSaver = androidx.compose.runtime.saveable.Saver<TimeTableUtils.PeriodTablePreview?, List<Any>>(
    save = { value -> value?.let { preview -> listOf(preview.unchangedCount) + preview.changedCourses.flatMap {
        listOf(it.courseId, it.courseName, it.startNode, it.step, it.oldTime.orEmpty(), it.newTime.orEmpty(), it.changedNodes.joinToString(","))
    } } ?: emptyList() }, restore = { values ->
        if (values.isEmpty()) null else TimeTableUtils.PeriodTablePreview(values.drop(1).chunked(7).map {
            TimeTableUtils.CourseTimeChange(it[0] as Long, it[1] as String, it[2] as Int, it[3] as Int,
                (it[4] as String).ifEmpty { null }, (it[5] as String).ifEmpty { null },
                (it[6] as String).split(',').filter(String::isNotEmpty).map(String::toInt))
        }, values[0] as Int)
    })
