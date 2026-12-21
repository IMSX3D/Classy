package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.SmartPeriodConfig
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.TimeTableUtils

@Composable
fun ImportRoutineField(
    rows: List<TimeTableUtils.TimeSlotRow>,
    onRowsChange: (List<TimeTableUtils.TimeSlotRow>) -> Unit,
    smartConfig: SmartPeriodConfig,
    onSmartConfigChange: (SmartPeriodConfig) -> Unit,
    periodTableOptions: List<PeriodTableOption>,
    selectedPeriodTableId: Long?,
    onSelectPeriodTable: (Long?) -> Unit,
    enabled: Boolean = true,
    usesDefaultRoutine: Boolean = false,
    usesCurrentRoutine: Boolean = false,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val selected = periodTableOptions.find { it.id == selectedPeriodTableId }
    val incomplete = (selectedPeriodTableId == null || selectedPeriodTableId <= 0) && rows.any { it.start.isBlank() || it.end.isBlank() }
    ClassyFormRow(label = stringResource(R.string.import_routine_title),
        value = selected?.takeIf { it.id > 0 }?.name ?: stringResource(R.string.period_table_nodes_count, rows.size),
        supporting = if (incomplete) stringResource(R.string.import_routine_incomplete) else stringResource(when {
            usesDefaultRoutine -> R.string.import_routine_default
            usesCurrentRoutine -> R.string.import_routine_current
            else -> R.string.import_routine_local
        }), enabled = enabled, onClick = { open = true })
    if (open) {
        val draftRows = rememberSaveable(saver = PeriodRowsSaver) {
            mutableStateListOf<TimeTableUtils.TimeSlotRow>().apply { addAll(rows) }
        }
        var draftConfig by rememberSaveable(stateSaver = SmartPeriodDraftSaver) { mutableStateOf(smartConfig) }
        var draftId by rememberSaveable { mutableStateOf(selectedPeriodTableId) }
        var discard by rememberSaveable { mutableStateOf(false) }
        val changed = draftRows.toList() != rows || draftConfig != smartConfig || draftId != selectedPeriodTableId
        val back = { if (changed) discard = true else open = false }
        ImportReviewPage(
            onDismissRequest = back,
            title = { Text(stringResource(R.string.import_routine_title)) },
            text = {
                TimeSlotEditor(
                    rows = draftRows.toList(),
                    onRowsChange = { draftRows.clear(); draftRows.addAll(it) },
                    smartConfig = draftConfig,
                    onSmartConfigChange = { draftConfig = it },
                    periodTableOptions = periodTableOptions,
                    selectedPeriodTableId = draftId,
                    onSelectPeriodTable = { draftId = it },
                    clearBindingOnEdit = true,
                    scrollPeriodTableList = false
                )
            },
            confirmButton = {
                DialogActionButtons(
                    confirmText = stringResource(R.string.ok),
                    onConfirm = {
                        onRowsChange(draftRows.toList())
                        onSmartConfigChange(draftConfig)
                        onSelectPeriodTable(draftId)
                        open = false
                    },
                    dismissText = stringResource(R.string.back), onDismiss = back
                )
            }
        )
        if (discard) DiscardChangesDialog(
            onKeepEditing = { discard = false },
            onDiscard = { discard = false; open = false }
        )
    }
}
