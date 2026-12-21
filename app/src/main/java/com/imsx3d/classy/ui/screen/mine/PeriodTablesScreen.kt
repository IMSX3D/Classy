package com.imsx3d.classy.ui.screen.mine

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ContentCopy
import com.imsx3d.classy.ui.classy.ClassyAnchoredMenu
import com.imsx3d.classy.ui.classy.ClassyHeaderIconButton
import com.imsx3d.classy.ui.classy.ClassyMenuAction
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.ui.component.SettingsFamilyScaffold
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.util.TimeTableUtils

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PeriodTablesScreen(
    onBack: () -> Unit,
    onOpenEdit: (Long) -> Unit,
    onCreateNew: (Long) -> Unit = onOpenEdit,
    viewModel: ScheduleViewModel = viewModel(),
    newDraftId: Long? = null,
) {
    val colors = MaterialTheme.colorScheme
    val failureMessage = stringResource(R.string.editor_action_failed)
    val actions = remember { com.imsx3d.classy.ui.component.EditorActionState(failureMessage) }
    androidx.activity.compose.BackHandler(enabled = actions.busy) { }
    val scope = rememberCoroutineScope()
    val newPeriodTableName = stringResource(R.string.period_table_new)
    val periodTablesSnapshot by viewModel.periodTablesSnapshot.collectAsState()
    var rowsBeforeInsert by remember { mutableStateOf<List<PeriodTableEntity>?>(null) }
    val periodTables = rowsBeforeInsert ?: periodTablesSnapshot.orEmpty().filterNot { it.id == newDraftId }
    val tables by viewModel.state.collectAsState()

    var copyTargetId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    var copyName by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var menuTargetId by remember { mutableStateOf<Long?>(null) }

    SettingsFamilyScaffold(
        title = stringResource(R.string.period_tables_title),
        onBack = { if (!actions.busy) onBack() },
        actions = {
            ClassyHeaderIconButton(
                icon = Icons.Outlined.Add,
                label = stringResource(R.string.period_table_new),
                enabled = !actions.busy,
                onClick = {
                    actions.launch(scope) {
                        rowsBeforeInsert = periodTables
                        try {
                            val newId = viewModel.insertPeriodTable(name = newPeriodTableName)
                            check(newId > 0)
                            onCreateNew(newId)
                        } finally {
                            rowsBeforeInsert = null
                        }
                    }
                },
            )
        }
    ) { _ ->
        if (actions.busy || actions.error != null) item {
            if (actions.busy) com.imsx3d.classy.ui.component.SupportingText(stringResource(R.string.editor_working))
            actions.error?.let { Text(it, color = colors.error) }
        }
        if (periodTables.isEmpty()) {
            item {
                Text(stringResource(if (periodTablesSnapshot == null) R.string.loading else R.string.period_tables_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            item {
                SettingsGroupCard {
                    periodTables.forEachIndexed { index, pt ->
                        if (index > 0) SettingsRowDivider()
                        SettingsGroupRow(
                            title = pt.name,
                            subtitle = if (tables.loading) null else stringResource(
                                R.string.period_table_bound_count, pt.boundCount(tables.tables)),
                            onClick = if (actions.busy) null else ({ onOpenEdit(pt.id) }),
                            trailing = {
                                Box {
                                    IconButton(onClick = { menuTargetId = pt.id }, enabled = !actions.busy) {
                                        Icon(Icons.Outlined.MoreHoriz, stringResource(R.string.period_table_actions, pt.name))
                                    }
                                    ClassyAnchoredMenu(
                                        expanded = menuTargetId == pt.id && !actions.busy,
                                        onDismissRequest = { menuTargetId = null },
                                    ) {
                                        ClassyMenuAction(stringResource(R.string.period_table_copy), icon = Icons.Outlined.ContentCopy, onClick = {
                                            menuTargetId = null
                                            actions.launch(scope) {
                                                copyName = checkNotNull(viewModel.suggestPeriodTableCopyName(pt.id))
                                                copyTargetId = pt.id
                                            }
                                        })
                                    }
                                }
                                Icon(
                                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    periodTables.firstOrNull { it.id == copyTargetId }?.let { target ->
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(copyName, initiallyOpen = true)
        val candidate = dialog.draft.trim()
        val nameTaken = candidate.isNotBlank() && TimeTableUtils.isTableNameTaken(candidate,
            tables.tables.map { it.name }, periodTables.map { it.name })
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.period_table_copy_dialog_title),
            confirmLabel = stringResource(R.string.ok), failureMessage = failureMessage,
            confirmEnabled = candidate.isNotBlank() && !nameTaken,
            onClosed = { copyTargetId = null }, onConfirm = { draft ->
                check(viewModel.copyPeriodTableAs(target.id, draft.trim()) > 0)
            }) {
            TextField(value = dialog.draft, onValueChange = { dialog.edit(it) }, enabled = !dialog.busy,
                label = { Text(stringResource(R.string.period_table_name_label)) }, singleLine = true,
                isError = nameTaken, supportingText = if (nameTaken) {
                    { Text(stringResource(R.string.period_table_name_taken)) }
                } else null, modifier = Modifier.fillMaxWidth(), shape = SleepyTheme.fieldShape,
                colors = SleepyTheme.fieldColors())
        }
    }
}

private fun PeriodTableEntity.boundCount(tables: List<com.imsx3d.classy.data.entity.TimeTableEntity>): Int =
    tables.count { it.periodTableId == id }
