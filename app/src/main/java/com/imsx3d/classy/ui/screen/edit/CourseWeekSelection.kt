package com.imsx3d.classy.ui.screen.edit

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.imsx3d.classy.ui.component.CompactScheduleChoice

internal fun draggedMeetingWeeks(original: Collection<Int>, anchor: Int, target: Int, maxWeeks: Int): List<Int> {
    require(anchor in 1..maxWeeks && target in 1..maxWeeks)
    val initial = original.filter { it in 1..maxWeeks }.toSet()
    val range = minOf(anchor, target)..maxOf(anchor, target)
    return (if (anchor in initial) initial - range.toSet() else initial + range).sorted()
}

private class WeekSelectionGesture {
    var coordinates: LayoutCoordinates? = null
    val cells = mutableMapOf<Int, LayoutCoordinates>()
    var original: List<Int>? = null
    var anchor: Int? = null

    fun hit(position: Offset): Int? {
        val parent = coordinates?.takeIf { it.isAttached } ?: return null
        return cells.entries.firstOrNull { (_, child) ->
            child.isAttached && parent.localBoundingBoxOf(child, clipBounds = false).contains(position)
        }?.key
    }

    fun clear() { original = null; anchor = null }
}

@Composable
internal fun CourseWeekSelection(
    maxWeeks: Int,
    selected: List<Int>,
    enabled: Boolean,
    onWeeksChange: (List<Int>) -> Unit,
) {
    val gesture = remember(maxWeeks) { WeekSelectionGesture() }
    val currentSelection = rememberUpdatedState(selected)
    val currentChange = rememberUpdatedState(onWeeksChange)
    DisposableEffect(gesture) {
        onDispose { gesture.clear(); gesture.cells.clear(); gesture.coordinates = null }
    }
    Column(Modifier.fillMaxWidth().testTag("meeting-week-selection")
        .onGloballyPositioned { gesture.coordinates = it }
        .pointerInput(gesture, enabled) {
            if (!enabled) return@pointerInput
            try {
                detectDragGesturesAfterLongPress(
                    onDragStart = { position ->
                        gesture.hit(position)?.let { week ->
                            gesture.original = currentSelection.value.toList()
                            gesture.anchor = week
                            currentChange.value(draggedMeetingWeeks(gesture.original.orEmpty(), week, week, maxWeeks))
                        }
                    },
                    onDrag = { change, _ ->
                        val anchor = gesture.anchor
                        val target = gesture.hit(change.position)
                        if (anchor != null) {
                            change.consume()
                            if (target != null) currentChange.value(draggedMeetingWeeks(
                                gesture.original.orEmpty(), anchor, target, maxWeeks))
                        }
                    },
                    onDragEnd = { gesture.clear() },
                    onDragCancel = {
                        gesture.original?.let { currentChange.value(it) }
                        gesture.clear()
                    },
                )
            } finally {
                gesture.original?.let { currentChange.value(it) }
                gesture.clear()
            }
        }) {
        (1..maxWeeks).chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { week ->
                    CompactScheduleChoice(week.toString(), week in selected, Role.Checkbox,
                        onClick = { onWeeksChange(if (week in selected) selected - week else (selected + week).sorted()) },
                        modifier = Modifier.weight(1f).testTag("meeting-week-$week")
                            .onGloballyPositioned { gesture.cells[week] = it },
                        enabled = enabled)
                }
                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
