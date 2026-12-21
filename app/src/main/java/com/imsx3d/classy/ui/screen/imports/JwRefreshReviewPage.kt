package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.data.jw.coherentSelection
import com.imsx3d.classy.data.jw.weekChanges
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.jw.*
import com.imsx3d.classy.ui.component.ImportReviewPage
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SupportingText
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import kotlinx.coroutines.launch

@Composable
internal fun JwRefreshReviewPage(tableId: Long, school: JwSchoolInfo, incoming: List<CourseEntity>,
                                 onBack: () -> Unit, onFinished: () -> Unit,
                                 repository: com.imsx3d.classy.data.repository.ScheduleRepository = SleepyApp.get().repository) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptics = com.imsx3d.classy.ui.classy.rememberClassyHaptics()
    val scope = rememberCoroutineScope()
    var plan by remember(tableId, incoming) { mutableStateOf<JwRefreshPlan?>(null) }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var confirmedStart by rememberSaveable(tableId, incoming) { mutableStateOf<String?>(null) }
    var selectedAdds by rememberSaveable(tableId, incoming) { mutableStateOf<List<String>?>(null) }
    var selectedRemovals by rememberSaveable(tableId, incoming) { mutableStateOf<List<Long>?>(null) }
    val addKeys = selectedAdds?.toSet() ?: plan?.additions?.filter { it.defaultSelected }?.map { it.key }?.toSet().orEmpty()
    val removeIds = selectedRemovals?.toSet() ?: plan?.removals?.filter { it.safe }?.map { it.course.id }?.toSet().orEmpty()
    val consistent = plan?.coherentSelection(addKeys, removeIds) == true
    val termConfirmed = plan != null && confirmedStart == plan?.table?.startDate
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(tableId, incoming, retry) {
        error = false
        try { plan = repository.prepareJwRefresh(tableId, incoming, school) }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) {
            android.util.Log.e("JwRefresh", "prepareJwRefresh failed table=$tableId", e)
            error = true
        }
    }
    ImportReviewPage(useWindow = false, scrollContent = false, busy = busy, onDismissRequest = onBack,
        title = { Text(stringResource(R.string.schedule_refresh_school)) },
        text = {
            val p = plan
            if (p == null) {
                if (!error) CircularProgressIndicator()
            } else LazyColumn(Modifier.fillMaxSize()) {
                item {
                Text(p.table.name, style = MaterialTheme.typography.titleMedium)
                SupportingText(stringResource(R.string.jw_refresh_review_source, JwProtocol.sourceDisplayName(p.school)))
                SupportingText(stringResource(R.string.jw_refresh_preserve))
                if (p.firstLink) SupportingText(stringResource(R.string.jw_refresh_first))
                SupportingText(stringResource(R.string.jw_refresh_diff_note))
                remember(p) { p.weekChanges() }.forEach { change ->
                    val course = change.course
                    val summary = listOfNotNull(
                        change.added.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.jw_weeks_added, it.joinToString(", ")) },
                        change.removed.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.jw_weeks_removed, it.joinToString(", ")) }
                    ).joinToString(" · ").ifEmpty { stringResource(R.string.jw_weeks_same) }
                    SupportingText(stringResource(R.string.jw_week_summary, course.courseName,
                        DateUtils.localizedDay(course.day, stringArrayResource(R.array.day_names)), course.startNode, summary))
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.jw_refresh_counts, addKeys.size, removeIds.size))
                }
                items(p.additions, key = { "add-${it.key}" }) { add ->
                    val checked = add.key in addKeys
                    SettingsGroupRow(stringResource(R.string.jw_refresh_add, add.course.courseName),
                        subtitle = arrangement(add.course, p.effectiveTable.timeJson),
                        onClick = if (busy) null else ({ selectedAdds = (if (checked) addKeys - add.key else addKeys + add.key).toList() }),
                        modifier = Modifier.semantics { role = Role.Checkbox; toggleableState = ToggleableState(checked) },
                        trailing = { Checkbox(checked, null, enabled = !busy) })
                }
                items(p.removals, key = { "remove-${it.course.id}" }) { remove ->
                    val checked = remove.course.id in removeIds
                    SettingsGroupRow(stringResource(R.string.jw_refresh_remove, remove.course.courseName),
                        subtitle = arrangement(remove.course, p.effectiveTable.timeJson) + if (!remove.safe) "\n" + stringResource(R.string.jw_refresh_local) else "",
                        onClick = if (busy) null else ({ selectedRemovals = (if (checked) removeIds - remove.course.id else removeIds + remove.course.id).toList() }),
                        modifier = Modifier.semantics { role = Role.Checkbox; toggleableState = ToggleableState(checked) },
                        trailing = { Checkbox(checked, null, enabled = !busy) })
                }
                item {
                if (p.additions.isEmpty() && p.removals.isEmpty()) SupportingText(stringResource(R.string.jw_refresh_no_changes))
                SettingsGroupRow(stringResource(R.string.jw_refresh_review_confirm_term, p.table.name, p.table.startDate),
                    onClick = if (busy) null else ({ confirmedStart = if (termConfirmed) null else p.table.startDate }),
                    modifier = Modifier.semantics { role = Role.Checkbox; toggleableState = ToggleableState(termConfirmed) },
                    trailing = { Checkbox(termConfirmed, null, enabled = !busy) })
                }
            }
        },
        error = if (error) stringResource(R.string.jw_refresh_failed) else null,
        confirmButton = {
            if (plan != null && !consistent) SupportingText(stringResource(R.string.jw_partial_replacement))
            if (error) TextButton(onClick = { plan = null; selectedAdds = null; selectedRemovals = null; confirmedStart = null; retry++ }, enabled = !busy) { Text(stringResource(R.string.update_retry)) }
            Button(onClick = {
                val snapshot = plan ?: return@Button
                if (busy) return@Button
                busy = true
                scope.launch {
                    try {
                        repository.applyJwRefresh(snapshot, addKeys, removeIds)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (failure: Exception) {
                        android.util.Log.w("JwRefresh", "Apply failed: ${failure.javaClass.simpleName}")
                        error = true
                        busy = false
                        haptics.emit(com.imsx3d.classy.ui.classy.ClassyHaptic.Failure)
                        return@launch
                    }
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                        runCatching {
                            haptics.emit(com.imsx3d.classy.ui.classy.ClassyHaptic.Success)
                            android.widget.Toast.makeText(context.applicationContext, R.string.jw_refresh_done,
                                android.widget.Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            android.util.Log.w("JwRefresh", "Success feedback unavailable: ${it.javaClass.simpleName}")
                        }
                        onFinished()
                    }
                }
            }, enabled = plan != null && termConfirmed && consistent && !busy && !error, modifier = Modifier.fillMaxWidth(),
                colors = com.imsx3d.classy.ui.theme.primaryFilledButtonColors()) {
                Text(stringResource(R.string.jw_refresh_apply))
            }
        })
}

@Composable
private fun arrangement(course: CourseEntity, timeJson: String): String {
    val day = DateUtils.localizedDay(course.day, stringArrayResource(R.array.day_names))
    val endNode = course.startNode + course.step - 1
    val periods = if (course.startNode == endNode) {
        stringResource(R.string.edge_node_label, course.startNode)
    } else {
        stringResource(R.string.jw_refresh_review_periods, course.startNode, endNode)
    }
    val time = TimeTableUtils.effectiveCourseTime(
        course.ownTime || course.isIrregularTime,
        course.startTime, course.endTime, course.startNode, course.step, timeJson
    )?.let { (start, end) -> "$start–$end" }
    val weeks = if (course.startWeek == course.endWeek) {
        stringResource(R.string.jw_refresh_review_week, course.startWeek)
    } else {
        stringResource(R.string.edit_week_range, course.startWeek, course.endWeek)
    }
    val recurrence = stringResource(when (course.type) {
        1 -> R.string.week_odd
        2 -> R.string.week_even
        3 -> R.string.week_custom
        else -> R.string.week_every
    })
    val room = course.room.trim().takeIf { it.isNotEmpty() }
        ?.let { stringResource(R.string.jw_refresh_review_location, it) }
    val teacher = course.teacher.trim().takeIf { it.isNotEmpty() }
        ?.let { stringResource(R.string.jw_refresh_review_teacher, it) }

    return listOfNotNull(day.takeIf { it.isNotEmpty() }, periods, time, weeks, recurrence, room, teacher)
        .joinToString(" · ")
}
