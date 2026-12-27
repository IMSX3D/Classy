package com.imsx3d.classy.ui.screen.edit

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.component.CompactScheduleChoice
import com.imsx3d.classy.ui.component.TimePickerField
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.util.TimeTableUtils

internal data class MeetingPeriod(val first: Int, val last: Int = first, val edge: Boolean = false) {
    fun applyTo(block: MeetingBlockDraft) {
        block.isIrregularNode = edge
        if (edge) block.selectedEdgeNode = first else block.startNode = first
        block.step = last - first + 1
    }

    companion object {
        fun from(block: MeetingBlockDraft) = if (block.isIrregularNode) {
            MeetingPeriod(block.selectedEdgeNode, edge = true)
        } else MeetingPeriod(block.startNode, block.startNode + block.step - 1)

        val saver = Saver<MeetingPeriod, IntArray>(
            save = { intArrayOf(it.first, it.last, if (it.edge) 1 else 0) },
            restore = { MeetingPeriod(it[0], it[1], it[2] == 1) },
        )
    }
}

@Composable
internal fun MeetingPeriodDialog(
    block: MeetingBlockDraft,
    maxStandard: Int,
    candidates: List<TimeTableUtils.EdgeCandidate>,
    onConfirm: (MeetingPeriod, PendingEdgeInsert?) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberClassyOverlayState(MeetingPeriod.from(block), MeetingPeriod.saver, initiallyOpen = true)
    // A restored dialog that was already closing will not replay its exit callback.
    LaunchedEffect(Unit) { if (!state.isOpen) onDismiss() }
    val period = state.draft
    val edge = candidates.firstOrNull { period.edge && it.node == period.first }
    var start by rememberSaveable { mutableStateOf("07:00") }
    var end by rememberSaveable { mutableStateOf("07:40") }
    val valid = if (period.edge) {
        edge != null && (edge.exists || meetingHasValidTime(start, end))
    } else {
        period.first in 1..maxStandard && period.last in period.first..maxStandard
    }
    val enabled = state.isOpen && !state.busy
    ClassyDialog(state, stringResource(R.string.edit_select_period), stringResource(R.string.action_confirm),
        pinActions = true, confirmEnabled = valid, onClosed = onDismiss,
        onConfirm = { selected ->
            val insert = candidates.firstOrNull { selected.edge && it.node == selected.first && !it.exists }?.let {
                PendingEdgeInsert(it.edgeClass, it.node, start, end, block.id)
            }
            onConfirm(selected, insert)
        }) {
        PeriodGrid(stringResource(R.string.start_label), maxStandard, period.first.takeUnless { period.edge }, enabled) {
            state.edit(MeetingPeriod(it))
        }
        if (!period.edge) {
            PeriodGrid(stringResource(R.string.end_label), maxStandard, period.last, enabled, period.first) {
                state.edit(period.copy(last = it))
            }
        }
        candidates.forEach { candidate ->
            val title = stringResource(if (candidate.edgeClass == TimeTableUtils.EdgeClass.Before)
                R.string.edit_before_first else R.string.edit_after_last)
            val detail = if (candidate.exists) "${candidate.start}–${candidate.end}"
                else stringResource(R.string.irregular_node_new, candidate.node)
            CompactScheduleChoice("$title · $detail", candidate == edge, Role.RadioButton,
                onClick = { state.edit(MeetingPeriod(candidate.node, edge = true)) },
                modifier = Modifier.fillMaxWidth(), enabled = enabled)
        }
        if (edge != null && !edge.exists) {
            TimePickerField(start, { start = it }, stringResource(R.string.edge_insert_start_label), Modifier.fillMaxWidth())
            TimePickerField(end, { end = it }, stringResource(R.string.edge_insert_end_label), Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PeriodGrid(
    label: String,
    max: Int,
    selected: Int?,
    enabled: Boolean,
    minimum: Int = 1,
    onPick: (Int) -> Unit,
) {
    Column {
        ClassyText(label, style = ClassyType.callout)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = (maxWidth / ClassyLayout.minimumTouchTarget).toInt().coerceIn(1, 6)
            Column {
                (1..max).chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { node ->
                            val name = stringResource(R.string.edit_period_number, node)
                            CompactScheduleChoice(node.toString(), selected == node, Role.RadioButton,
                                onClick = { onPick(node) }, modifier = Modifier.weight(1f),
                                description = "$label $name", enabled = enabled && node >= minimum)
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
