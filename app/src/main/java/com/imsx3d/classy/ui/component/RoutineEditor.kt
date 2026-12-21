package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.imsx3d.classy.R
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.data.entity.*
import com.imsx3d.classy.ui.classy.ClassySpace
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.theme.SleepyTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartPeriodEditor(config: SmartPeriodConfig, onConfigChange: (SmartPeriodConfig) -> Unit,
    modifier: Modifier = Modifier) {
    val resetContext = androidx.compose.ui.platform.LocalContext.current
    var plan by remember { mutableStateOf(runCatching { RoutinePlan.from(config) }.getOrNull()) }
    var error by remember { mutableStateOf<String?>(null) }
    var special by rememberSaveable { mutableStateOf(false) }
    var templateConfirm by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun update(next: RoutinePlan) {
        runCatching { next.toConfig() }.fold(onSuccess = {
            plan = next
            error = null
            onConfigChange(it)
        }, onFailure = { error = it.message })
    }
    val current = plan
    if (current == null) {
        Column(modifier) {
            Text(androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.routine_special_hint))
            AdvancedSmartPeriodEditor(config, onConfigChange)
        }
        return
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ClassySpace.sectionTop)) {
        error?.let { Text(stringResource(R.string.dialogs_routine_failed, it), color = MaterialTheme.colorScheme.error) }
        SettingsSection(stringResource(R.string.routine_default_minutes)) {
            SettingsGroupCard {
                RoutineNumber(stringResource(R.string.dialogs_routine_minutes), current.minutes, inlineRow = true) {
                    update(current.copy(minutes = it))
                }
                SettingsRowDivider()
                RoutineNumber(stringResource(R.string.dialogs_routine_gap), current.gap, inlineRow = true) {
                    update(current.copy(gap = it))
                }
                SettingsRowDivider()
                SettingsGroupRow(title = stringResource(R.string.dialogs_routine_example), onClick = {
                    focus.clearFocus()
                    templateConfirm = true
                })
            }
        }
        SettingsSection(stringResource(R.string.dialogs_routine_sections), subtitle = stringResource(R.string.routine_sections_hint)) {
            SettingsGroupCard {
                current.sections.forEachIndexed { index, section ->
                    if (index > 0) SettingsRowDivider()
                    val firstNode = current.sections.take(index).sumOf { it.count } + 1
                    fun change(next: RoutineSection) = update(current.copy(sections = current.sections.toMutableList().also { it[index] = next }))
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.dialogs_routine_section, index + 1, firstNode, firstNode + section.count - 1),
                                modifier = Modifier.weight(1f).semantics { heading() }, style = ClassyType.headline)
                            if (current.sections.size > 1) IconButton(onClick = {
                                focus.clearFocus()
                                update(current.copy(sections = current.sections.filterIndexed { candidate, _ -> candidate != index }))
                            }) {
                                Icon(Icons.Outlined.Delete, stringResource(R.string.routine_remove_section, index + 1),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        AdaptiveEditorFields {
                            key(section.start) {
                                TimePickerField(value = section.start, onValueChange = { change(section.copy(start = it)) },
                                    label = stringResource(R.string.dialogs_start_time), modifier = Modifier.weight(1f),
                                    valueStyle = ClassyType.importantTime)
                            }
                            RoutineNumber(stringResource(R.string.dialogs_routine_count), section.count, Modifier.weight(1f)) {
                                change(section.copy(count = it, durations = section.durations.filterKeys { k -> k < it },
                                    gaps = section.gaps.filterKeys { k -> k < it - 1 }))
                            }
                        }
                    }
                }
                SettingsRowDivider()
                SettingsGroupRow(title = stringResource(R.string.dialogs_routine_add), onClick = {
                    focus.clearFocus()
                    val last = current.toConfig().derive().last().end
                    val start = (RoutinePlan.minuteOfDay(last) + 60).coerceAtMost(23 * 60)
                    update(current.copy(sections = current.sections + RoutineSection("%02d:%02d".format(start / 60, start % 60), 1)))
                })
            }
        }
        val exceptionCount = current.sections.sumOf { it.durations.size + it.gaps.size }
        SettingsGroupCard {
            SettingsDisclosureRow(
                title = stringResource(R.string.routine_special_adjustments),
                subtitle = stringResource(R.string.routine_adjustment_count, exceptionCount),
                expanded = special, onToggle = { focus.clearFocus(); special = !special },
            ) { interactive ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SupportingText(stringResource(R.string.routine_exceptions_hint))
                    if (exceptionCount > 0) TextButton(enabled = interactive, onClick = {
                        val regular = current.copy(sections = current.sections.map {
                            it.copy(durations = emptyMap(), gaps = emptyMap())
                        })
                        val result = checkedReset({ plan }, { update(regular) }) { it == regular && error == null }
                        SettingsResetFeedback.show(resetContext, result, draft = true)
                    }) { Text(stringResource(R.string.dialogs_routine_restore), style = ClassyType.callout) }
                    current.sections.forEachIndexed { sectionIndex, section ->
                        val first = current.sections.take(sectionIndex).sumOf { it.count } + 1
                        repeat(section.count) { position ->
                            fun change(next: RoutineSection) = update(current.copy(sections = current.sections.toMutableList().also { it[sectionIndex] = next }))
                            AdaptiveEditorFields {
                                RoutineNumber(stringResource(R.string.dialogs_routine_node_minutes, first + position),
                                    section.durations[position] ?: current.minutes, Modifier.weight(1f), enabled = interactive) {
                                    change(section.copy(durations = if (it == current.minutes) section.durations - position else section.durations + (position to it)))
                                }
                                if (position < section.count - 1) RoutineNumber(stringResource(R.string.dialogs_routine_node_gap),
                                    section.gaps[position] ?: current.gap, Modifier.weight(1f), enabled = interactive) {
                                    change(section.copy(gaps = if (it == current.gap) section.gaps - position else section.gaps + (position to it)))
                                }
                            }
                        }
                    }
                }
            }
        }
        val preview = current.toConfig().derive()
        SettingsSection(stringResource(R.string.dialogs_routine_preview, preview.size)) {
            SettingsGroupCard {
                current.sections.forEachIndexed { index, section ->
                    if (index > 0) SettingsRowDivider()
                    val offset = current.sections.take(index).sumOf { it.count }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.dialogs_routine_section_start, index + 1, section.start), style = ClassyType.headline)
                        preview.drop(offset).take(section.count).forEach { row ->
                            RoutinePreviewRow(row.node, row.start, row.end)
                        }
                    }
                }
            }
        }
    }
    if (templateConfirm) {
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.dialogs_routine_example_title),
            body = stringResource(R.string.dialogs_routine_example_body),
            confirmLabel = stringResource(R.string.dialogs_use_example),
            onClosed = { templateConfirm = false }, onConfirm = {
                update(RoutinePlan(45, 10, listOf(RoutineSection("08:00", 4), RoutineSection("14:00", 4), RoutineSection("19:00", 2))))
            })
    }
}

@Composable
private fun RoutinePreviewRow(node: Int, start: String, end: String) {
    val style = ClassyType.body
    val clockStyle = ClassyType.importantTime.copy(fontFamily = FontFamily.Monospace)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val clockWidth = with(density) {
        measurer.measure("00:00 – 00:00", clockStyle, softWrap = false).size.width.toDp()
    }
    val labelWidth = with(density) {
        measurer.measure(stringResource(R.string.dialogs_routine_node, 48), style, softWrap = false).size.width.toDp()
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= clockWidth + labelWidth + 12.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.dialogs_routine_node, node), modifier = Modifier.weight(1f), style = style)
                Spacer(Modifier.width(12.dp))
                Text("$start – $end", modifier = Modifier.width(clockWidth),
                    style = clockStyle, softWrap = false, textAlign = TextAlign.End)
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.dialogs_routine_node, node), style = style)
                Text("$start – $end", modifier = Modifier.fillMaxWidth(),
                    style = clockStyle, textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun RoutineNumber(
    label: String, value: Int, modifier: Modifier = Modifier, enabled: Boolean = true, inlineRow: Boolean = false,
    onCommit: (Int) -> Unit,
) {
    var text by remember { mutableStateOf(value.toString()) }
    var editing by remember { mutableStateOf(false) }
    val commit by rememberUpdatedState(onCommit)
    val focus = LocalFocusManager.current
    LaunchedEffect(value, editing) { if (!editing) text = value.toString() }
    val updateText: (String) -> Unit = { input ->
        if (input.length <= 3 && input.all(Char::isDigit)) {
            text = input
            input.toIntOrNull()?.let { number -> commit(number) }
        }
    }
    val fieldModifier = modifier.onFocusChanged {
        if (editing && !it.isFocused) text = value.toString()
        editing = it.isFocused
    }
    val keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done)
    val keyboardActions = KeyboardActions(onDone = { focus.clearFocus() })
    if (inlineRow) {
        SettingsTextFieldRow(text, updateText, label, fieldModifier, enabled, keyboardOptions, keyboardActions)
    } else {
        TextField(text, updateText, modifier = fieldModifier, label = { Text(label) }, singleLine = true,
            enabled = enabled, textStyle = ClassyType.body, shape = SleepyTheme.fieldShape,
            colors = SleepyTheme.fieldColors(), keyboardOptions = keyboardOptions, keyboardActions = keyboardActions)
    }
}
