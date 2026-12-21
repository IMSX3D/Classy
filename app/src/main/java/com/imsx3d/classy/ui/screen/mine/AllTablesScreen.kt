package com.imsx3d.classy.ui.screen.mine

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import com.imsx3d.classy.ui.classy.ClassyAnchoredMenu
import com.imsx3d.classy.ui.classy.ClassyHeaderIconButton
import com.imsx3d.classy.ui.classy.ClassyMenuAction
import com.imsx3d.classy.ui.classy.ClassyMenuGroupDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.component.EditorActionState
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.screen.schedule.ScheduleState
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AllTablesScreen(
    onBack: () -> Unit,
    onCreateNewTable: suspend () -> Unit,
    onOpenEditTable: (Long) -> Unit,
    viewModel: ScheduleViewModel,
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    val duplicateFailureMessage = stringResource(R.string.all_tables_duplicate_failed)
    val createFailureMessage = stringResource(R.string.all_tables_create_failed)
    val actions = remember(duplicateFailureMessage) { EditorActionState(duplicateFailureMessage) }
    val creation = remember(createFailureMessage) { EditorActionState(createFailureMessage) }
    var duplicateTarget by remember { mutableStateOf<Long?>(null) }
    val isBusy = { actions.busy || creation.busy }

    BackHandler(enabled = isBusy()) { }

    val palette = rememberDefaultUiPalette(forScheduleDisplay = true)
    val inherited = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalDefaultUiPalette provides palette) {
        MaterialTheme(colorScheme = palette?.scheduleDisplayScheme(inherited) ?: inherited) {
            AllTablesContent(
                state = state,
                busy = isBusy(),
                error = actions.error ?: creation.error,
                onRetry = duplicateTarget?.takeIf { target -> state.tables.any { it.id == target } },
                onBack = { if (!isBusy()) onBack() },
                onCreate = {
                    if (!isBusy()) {
                        actions.clearError()
                        duplicateTarget = null
                        creation.launch(scope, onCreateNewTable)
                    }
                },
                onSelect = { if (!isBusy()) viewModel.selectTable(it) },
                onEdit = { if (!isBusy()) onOpenEditTable(it) },
                onDuplicate = { tableId ->
                    if (!isBusy()) {
                        creation.clearError()
                        duplicateTarget = tableId
                        actions.launch(scope) { viewModel.awaitDuplicateTable(tableId) }
                    }
                },
            )
        }
    }
}

@Composable
internal fun AllTablesContent(
    state: ScheduleState,
    busy: Boolean,
    error: String?,
    onRetry: Long?,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onSelect: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onDuplicate: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var menuTableId by remember { mutableStateOf<Long?>(null) }
    val currentLabel = stringResource(R.string.all_tables_current)
    val subtitleStyle = LocalTextStyle.current.merge(ClassyType.callout)
    val emptySubtitleLineHeight = with(LocalDensity.current) {
        rememberTextMeasurer().measure(currentLabel, subtitleStyle, maxLines = 1).size.height.toDp()
    }

    ClassyScrollingPage(
        title = stringResource(R.string.all_tables),
        onBack = onBack,
        verticalSpacing = 0.dp,
        actions = {
            ClassyHeaderIconButton(Icons.Outlined.Add, stringResource(R.string.all_tables_new), enabled = !busy, onClick = onCreate)
        },
    ) {
        item(key = "top") {
            Column(Modifier.padding(top = 16.dp, bottom = if (busy || error != null) 12.dp else 0.dp)) {
                if (busy) {
                    Text(stringResource(R.string.editor_working), Modifier, style = ClassyType.callout)
                } else if (error != null) {
                    Text(error, Modifier, color = colors.error, style = ClassyType.callout)
                    if (onRetry != null) {
                        TextButton(onClick = { onDuplicate(onRetry) }) { Text(stringResource(R.string.all_tables_retry)) }
                    }
                }
                if (state.tables.isEmpty()) {
                    if (state.loading) CircularProgressIndicator()
                    else Text(stringResource(R.string.schedule_empty), color = colors.onSurfaceVariant, style = ClassyType.body)
                }
            }
        }
        itemsIndexed(state.tables, key = { _, table -> table.id }) { index, table ->
            val first = index == 0
            val last = index == state.tables.lastIndex
            val isCurrent = table.id == state.selectedTableId
            val currentWeek = state.currentWeekForDisplay(table)
            val startDate = state.startDateForDisplay(table)
            val subtitle = when {
                currentWeek != null -> stringResource(R.string.current_table_week, currentWeek)
                isCurrent && startDate != null -> stringResource(R.string.all_tables_current_start_date, startDate)
                isCurrent -> currentLabel
                startDate != null -> stringResource(R.string.table_start_date, startDate)
                else -> ""
            }

            Column(Modifier.fillMaxWidth().tableGroupSegment(first, last)) {
                Box(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .semantics {
                                selected = isCurrent
                                role = Role.RadioButton
                                if (busy) disabled()
                            }
                            .then(if (busy) Modifier else Modifier.noRippleClickable {
                                if (!isCurrent) onSelect(table.id)
                            })
                            .padding(start = 12.dp, end = 52.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                            if (isCurrent) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Column(Modifier.weight(1f).padding(start = 6.dp, end = 8.dp)) {
                            Text(table.name, color = colors.onSurface, style = ClassyType.body)
                            if (subtitle.isEmpty()) {
                                Spacer(Modifier.height(emptySubtitleLineHeight))
                            } else {
                                Text(subtitle, color = colors.onSurfaceVariant, style = subtitleStyle)
                            }
                        }
                    }
                    TableActionsMenu(
                        table = table,
                        enabled = !busy,
                        expanded = !busy && menuTableId == table.id,
                        onOpen = { menuTableId = table.id },
                        onClose = { if (menuTableId == table.id) menuTableId = null },
                        onEdit = { onEdit(table.id) },
                        onDuplicate = { onDuplicate(table.id) },
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
                    )
                }
                if (!last) SettingsRowDivider()
            }
        }
    }
}

@Composable
private fun Modifier.tableGroupSegment(first: Boolean, last: Boolean): Modifier {
    val palette = LocalDefaultUiPalette.current
    val shape = remember(first, last) {
        ClassyShapes.material(24.dp).copy(
            topStart = CornerSize(if (first) 24.dp else 0.dp),
            topEnd = CornerSize(if (first) 24.dp else 0.dp),
            bottomEnd = CornerSize(if (last) 24.dp else 0.dp),
            bottomStart = CornerSize(if (last) 24.dp else 0.dp),
        )
    }
    val surface = palette?.surfaces?.card ?: MaterialTheme.colorScheme.surfaceContainer
    return clip(shape).background(surface).then(if (palette == null) Modifier else Modifier.drawWithCache {
        val extensionAbove = if (first) 0f else 24.dp.toPx()
        val extensionBelow = if (last) 0f else 24.dp.toPx()
        val outline = ClassyShapes.xl.createOutline(
            Size(size.width, size.height + extensionAbove + extensionBelow), layoutDirection, this,
        )
        onDrawWithContent {
            drawContent()
            clipRect {
                translate(top = -extensionAbove) {
                    drawOutline(outline, palette.groupOutline, style = Stroke(1.dp.toPx()))
                }
            }
        }
    })
}

@Composable
private fun TableActionsMenu(
    table: TimeTableEntity,
    enabled: Boolean,
    expanded: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var editRequest by remember { mutableStateOf<(() -> Unit)?>(null) }
    editRequest?.let { request -> LaunchedEffect(request) { request() } }
    Box(modifier) {
        TableIconAction(Icons.Outlined.MoreHoriz, stringResource(R.string.all_tables_actions, table.name), enabled,
            onClick = { editRequest = null; onOpen() })
        if (editRequest == null) ClassyAnchoredMenu(
            expanded = expanded,
            onDismissRequest = onClose,
        ) {
            ClassyMenuAction(
                stringResource(R.string.edit_table_title), icon = Icons.Outlined.Edit,
                onClick = {
                    if (editRequest == null) {
                        onClose()
                        editRequest = onEdit
                    }
                },
                enabled = enabled,
            )
            ClassyMenuAction(
                stringResource(R.string.all_tables_duplicate), icon = Icons.Outlined.ContentCopy,
                onClick = { onClose(); onDuplicate() },
                enabled = enabled,
            )
            if (table.createdAt > 0) {
                val addedAt = remember(table.createdAt) {
                    Instant.ofEpochMilli(table.createdAt).atZone(ZoneId.systemDefault()).format(AddedTimeFormat)
                }
                ClassyMenuGroupDivider()
                Text(
                    stringResource(R.string.table_created_at, addedAt),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = colors.onSurfaceVariant,
                    style = ClassyType.footnote,
                )
            }
        }
    }
}

@Composable
private fun TableIconAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val touch = ClassyLayout.minimumTouchTarget
    val visual = 32.dp
    val shape = ClassyShapes.capsule
    Box(
        Modifier.size(touch).semantics { role = Role.Button; if (!enabled) disabled() }
            .then(if (enabled) Modifier.noRippleClickable(
                feedbackShape = shape,
                feedbackHeight = visual,
                feedbackWidth = visual,
                feedbackTop = (touch - visual) / 2,
                onClick = onClick,
            ) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val ink = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(icon, label, Modifier.size(20.dp), tint = if (enabled) ink else ink.copy(alpha = .38f))
    }
}

private val AddedTimeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
