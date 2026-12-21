package com.imsx3d.classy.ui.screen.edit

import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.component.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.layout.onPlaced
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.ColorPickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.component.SettingsSwitchRow
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.component.SegmentedSwitcher
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.selectedSurfaceColors
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.ConflictDetailReporter
import com.imsx3d.classy.util.CourseColorUtil
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import com.imsx3d.classy.util.weekRangesOverlap
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.time.LocalTime
import com.imsx3d.classy.ui.theme.primaryFilledButtonColors
import com.imsx3d.classy.ui.component.sleepyExpandExit
import com.imsx3d.classy.ui.component.sleepyExpandEnter
import com.imsx3d.classy.ui.component.sleepyIndicatorSpec
import com.imsx3d.classy.ui.component.GlasenseIconButton
import com.imsx3d.classy.ui.component.settingsCard
import com.imsx3d.classy.ui.component.GlasenseButton
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette

internal data class PendingEdgeInsert(
    val edgeClass: TimeTableUtils.EdgeClass,
    val node: Int = 0,
    val start: String,
    val end: String,
    val ownerBlockId: Int = 0
)

internal data class EdgeSlotEdit(
    val node: Int,
    val start: String,
    val end: String
)

private data class NewSlotTarget(
    val block: MeetingBlockDraft,
    val candidate: TimeTableUtils.EdgeCandidate
)

internal data class SlotEditTarget(
    val node: Int,
    val start: String,
    val end: String
)

internal class MeetingBlockDraft(
    val id: Int,
    val days: androidx.compose.runtime.snapshots.SnapshotStateList<Int>,
    startNode: Int,
    step: Int,
    startTime: String,
    endTime: String,
    isIrregularNode: Boolean = false,
    selectedEdgeNode: Int = 0,
    isIrregularTime: Boolean = false,
    startWeek: Int = 1,
    endWeek: Int = 16,
    weekType: Int = 0,
    room: String = "",
    teacher: String = "",
    note: String = "",
    color: String = "",
    colorMode: Int = com.imsx3d.classy.data.entity.CourseColorMode.GROUP,
    val sourceIds: List<Long> = emptyList(),
) {
    var startNode by mutableStateOf(startNode)
    var step by mutableStateOf(step)
    var startTime by mutableStateOf(startTime)
    var endTime by mutableStateOf(endTime)
    var durationText by mutableStateOf("")
    var startWeek by mutableStateOf(startWeek)
    var endWeek by mutableStateOf(endWeek)
    var weekType by mutableStateOf(weekType)
    var roomState by mutableStateOf(room)
    var teacherState by mutableStateOf(teacher)
    var noteState by mutableStateOf(note)
    var colorState by mutableStateOf(color)
    var colorModeState by mutableStateOf(colorMode)
    var colorRenderVersion by mutableStateOf("same-tone-v1")
    var isIrregularNode by mutableStateOf(isIrregularNode)
    var selectedEdgeNode by mutableIntStateOf(selectedEdgeNode)
    var isIrregularTime by mutableStateOf(isIrregularTime)
    var irregularOptionsExpanded by mutableStateOf(isIrregularNode || isIrregularTime)
    var clamped by mutableStateOf(false)

    fun effectiveRange(timeJson: String): Pair<String, String>? =
        TimeTableUtils.effectiveCourseTime(
            isIrregularTime = isIrregularTime,
            startTime = startTime,
            endTime = endTime,
            startNode = if (isIrregularNode) selectedEdgeNode else startNode,
            step = if (isIrregularNode) 1 else step,
            timeJson = timeJson
        )
}

private data class ValidationIssue(
    val blockId: Int?,
    val message: String
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AddCourseScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    editingCourse: CourseEntity? = null,
    prefill: com.imsx3d.classy.util.CourseGridPrefill? = null,
    occurrenceWeek: Int? = null,
    viewModel: ScheduleViewModel = viewModel(),
    loadGroupCourses: suspend (Long, String) -> List<CourseEntity> = { tableId, groupId ->
        SleepyApp.get().repository.getGroupCourses(tableId, groupId)
    },
    executeSave: suspend (suspend () -> Unit) -> Unit = { write -> write() }
) {
    val state by viewModel.state.collectAsState()
    val detailRequest = LocalCourseEditHandoff.current?.pending?.takeIf { it.courseId == editingCourse?.id }
    val enteredFromDetail = rememberSaveable(editingCourse?.id) { detailRequest != null }
    val handoffContent = if (detailRequest == null) Modifier else Modifier.onPlaced {
        if (it.size.width > 0 && it.size.height > 0) detailRequest.contentPlaced.complete(Unit)
    }
    val periodTablesSnapshot by viewModel.periodTablesSnapshot.collectAsState()
    val periodTables = periodTablesSnapshot.orEmpty()
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val validPrefill = prefill?.takeIf { editingCourse == null }
    LaunchedEffect(validPrefill?.tableId) {
        if (validPrefill != null && state.selectedTableId != validPrefill.tableId) viewModel.selectTable(validPrefill.tableId)
    }
    val fieldShape = SleepyTheme.fieldShape

    val pendingEdgeInserts = rememberSaveable(editingCourse?.id, saver = EdgeInsertsSaver) {
        mutableStateListOf<PendingEdgeInsert>()
    }
    val pendingEdgeEdits = rememberSaveable(editingCourse?.id, saver = EdgeEditsSaver) {
        mutableStateListOf<EdgeSlotEdit>()
    }

    val sourceTable = when {
        validPrefill != null -> state.tables.find { it.id == validPrefill.tableId }
        editingCourse != null -> state.tables.find { it.id == editingCourse.tableId }
        else -> state.currentTable
    }
    val hydratedSourceTable = sourceTable?.hydratedWith(
        periodTables.find { it.id == sourceTable.periodTableId }
    )
    val prefillReady = validPrefill == null || hydratedSourceTable?.id == validPrefill.tableId
    val editingSourceReady = editingCourse == null || hydratedSourceTable?.id == editingCourse.tableId
    val periodTableSourceMissing = sourceTable?.periodTableId != null &&
        periodTablesSnapshot != null && periodTables.none { it.id == sourceTable.periodTableId }
    val creatingFirstTable = editingCourse == null && validPrefill == null && !state.loading &&
        state.tables.isEmpty() && state.selectedTableId == null
    val sourceReady = (sourceTable != null || creatingFirstTable) && prefillReady && editingSourceReady &&
        (sourceTable?.periodTableId == null || periodTables.any { it.id == sourceTable.periodTableId })
    val hydratedSourceReady = sourceTable?.periodTableId == null ||
        periodTables.any { it.id == sourceTable.periodTableId }
    val effectiveTimeJson = run {
        val base = if (hydratedSourceReady) hydratedSourceTable?.timeJson ?: TimeTableUtils.DEFAULT_TIME_JSON
        else TimeTableUtils.DEFAULT_TIME_JSON
        val withInserts = pendingEdgeInserts.fold(base) { json, insert ->
            TimeTableUtils.insertEdgeNode(json, insert.edgeClass, insert.start, insert.end)
        }
        pendingEdgeEdits.fold(withInserts) { json, edit ->
            TimeTableUtils.updateEdgeNodeTimes(json, edit.node, edit.start, edit.end)
        }
    }
    val maxStd = remember(effectiveTimeJson) { TimeTableUtils.maxStandardNode(effectiveTimeJson) }

    var courseName by rememberSaveable(editingCourse?.id) { mutableStateOf(editingCourse?.courseName ?: "") }
    var courseAlias by rememberSaveable(editingCourse?.id) { mutableStateOf(editingCourse?.alias ?: "") }
    var startWeek by rememberSaveable(editingCourse?.id) { mutableIntStateOf(editingCourse?.startWeek ?: 1) }
    var endWeek by rememberSaveable(editingCourse?.id) { mutableIntStateOf(editingCourse?.endWeek ?: validPrefill?.maxWeek ?: 16) }
    var nextBlockId by rememberSaveable(editingCourse?.id) { mutableIntStateOf(2) }
    var validationIssues by remember { mutableStateOf<List<ValidationIssue>>(emptyList()) }
    var edgePickTarget by remember { mutableStateOf<MeetingBlockDraft?>(null) }
    var newSlotTarget by remember { mutableStateOf<NewSlotTarget?>(null) }
    var slotEditTarget by remember { mutableStateOf<SlotEditTarget?>(null) }
    var pendingConflictDetails by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var showGroupColorPicker by rememberSaveable { mutableStateOf(false) }
    var groupSourceColorHex by rememberSaveable { mutableStateOf("") }
    var pendingGroupColorHex by rememberSaveable { mutableStateOf<String?>(null) }

    val colorSession = rememberSaveable { java.util.UUID.randomUUID().toString() }

    val meetingBlocks = rememberSaveable(editingCourse?.id, saver = MeetingBlocksSaver) {
        mutableStateListOf(initialMeetingBlock(editingCourse).also { block ->
            validPrefill?.let {
                block.days.clear()
                block.days.add(it.day)
                block.startNode = it.startNode
                block.step = it.step
                block.endWeek = it.maxWeek
                block.isIrregularNode = it.isIrregularNode
                block.selectedEdgeNode = if (block.isIrregularNode) it.startNode else 0
            }
        })
    }

    var blocksLoaded by rememberSaveable(editingCourse?.id) { mutableStateOf(false) }
    fun draftFingerprint() = courseDraftFingerprint(courseName, courseAlias, startWeek, endWeek,
        meetingBlocks, pendingEdgeInserts, pendingEdgeEdits) +
        "|$groupSourceColorHex"
    var originalDraft by rememberSaveable(editingCourse?.id) { mutableStateOf(draftFingerprint()) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }

    var loadFailed by remember(editingCourse?.id) { mutableStateOf(false) }
    var missingEditTarget by remember(editingCourse?.id) { mutableStateOf(false) }
    var loadAttempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(editingCourse?.id, state.selectedTableId, loadAttempt, sourceReady) {
        if (blocksLoaded || !sourceReady) return@LaunchedEffect
        val eg = editingCourse
        if (eg != null && eg.groupId.isNotBlank()) {
            val tid = eg.tableId
            loadFailed = false
            val groupCourses = try {
                loadGroupCourses(tid, eg.groupId).also { rows ->
                    if (rows.none { it.id == eg.id && it.tableId == tid }) {
                        missingEditTarget = true
                        return@LaunchedEffect
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                loadFailed = true
                return@LaunchedEffect
            }
            if (groupCourses.isNotEmpty()) {
                groupSourceColorHex = CourseColorUtil.groupSourceColorHex(groupCourses)
                val slots = groupSlotsForEdit(groupCourses)
                meetingBlocks.clear()
                var bid = 1
                val edgeNodes = TimeTableUtils.parseTimeSlotRows(
                    requireNotNull(hydratedSourceTable).timeJson
                ).filter { it.edgeClass != null }.map { it.node }.toSet()
                for (courses in slots) {
                    val first = courses.first()
                    val isEdge = first.startNode in edgeNodes
                    meetingBlocks.add(MeetingBlockDraft(
                        id = bid++,
                        sourceIds = courses.map { it.id },
                        days = androidx.compose.runtime.mutableStateListOf<Int>().apply {
                            addAll(courses.map { it.day }.distinct().sorted())
                        },
                        startNode = first.startNode,
                        step = first.step,
                        startTime = first.startTime.ifBlank { "08:00" },
                        endTime = first.endTime.ifBlank { "09:40" },
                        isIrregularNode = isEdge,
                        selectedEdgeNode = if (isEdge) first.startNode else 0,
                        isIrregularTime = first.ownTime,
                        startWeek = first.startWeek,
                        endWeek = first.endWeek,
                        weekType = first.type,
                        room = first.room,
                        teacher = first.teacher,
                        note = first.note,
                        color = first.color,
                        colorMode = first.colorMode
                    ).also { it.colorRenderVersion = first.colorRenderVersion })
                    val b = meetingBlocks.last()
                    if (b.isIrregularTime) {
                        b.durationText = minutesBetween(b.startTime, b.endTime)?.toString() ?: ""
                    }
                }
            }
        }
        nextBlockId = (meetingBlocks.maxOfOrNull { it.id } ?: 0) + 1
        if (editingCourse != null) originalDraft = courseDraftFingerprint(
            editingCourse.courseName, editingCourse.alias, editingCourse.startWeek, editingCourse.endWeek,
            meetingBlocks, emptyList(), emptyList()) + "|$groupSourceColorHex"
        blocksLoaded = true
    }

    val operations: CourseEditorOperations = androidx.lifecycle.viewmodel.compose.viewModel(key = "course-write-$colorSession")
    val creationGroupId = rememberSaveable { java.util.UUID.randomUUID().toString() }
    val deletion = operations.deletion
    var showDeleteConfirm by rememberSaveable(editingCourse?.id) { mutableStateOf(false) }
    val saving = operations.save.busy
    var localSaveError by remember { mutableStateOf<String?>(null) }
    val saveError = localSaveError ?: operations.save.error?.let { stringResource(R.string.editor_action_failed) }
    val completed = operations.result
    LaunchedEffect(completed?.first, showDeleteConfirm) {
        completed?.let { (id, details) ->
            if (showDeleteConfirm && details.isEmpty()) return@let
            if (details.isEmpty()) {
                showDeleteConfirm = false
                onSaved()
            } else pendingConflictDetails = details
            operations.consume(id)
        }
    }
    LaunchedEffect(creationGroupId) {
        if (editingCourse == null && !operations.save.busy && operations.result == null) {
            try {
                if (SleepyApp.get().repository.findCreatedCourseTable(creationGroupId) != null)
                    operations.recoverCommittedCreation()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
        }
    }
    fun requestBack() {
        if (saving || deletion.busy) return
        if (draftFingerprint() != originalDraft) showDiscardConfirm = true else onBack()
    }
    androidx.activity.compose.BackHandler(enabled = saving || deletion.busy || draftFingerprint() != originalDraft) { requestBack() }
    val canSave = !operations.finished && !saving && !deletion.busy && blocksLoaded && sourceReady && courseName.isNotBlank() && meetingBlocks.isNotEmpty()

    val dayNames = context.resources.getStringArray(R.array.day_names)
    val conflictTemplate = stringResource(R.string.conflict_detail_line)

    fun performSave(forceAfterConflict: Boolean) {
        if (saving || deletion.busy) return
        if (!sourceReady) {
            localSaveError = context.getString(R.string.course_source_unavailable)
            return
        }
        val issues = validateCourseDraft(
            courseName = courseName,
            blocks = meetingBlocks,
            startWeek = startWeek,
            endWeek = endWeek,
            timeJson = effectiveTimeJson,
            context = context
        )
        validationIssues = issues
        if (issues.isNotEmpty()) return

        val draftTableId = editingCourse?.tableId ?: validPrefill?.tableId ?: state.selectedTableId
        if (!creatingFirstTable && (draftTableId == null || sourceTable?.id != draftTableId)) {
            localSaveError = context.getString(R.string.course_source_unavailable)
            return
        }
        val drafts = meetingBlocks.flatMap { block ->
            block.days.sorted().map { day ->
                buildCourseEntity(
                    tableId = draftTableId ?: 0L,
                    groupId = "",
                    courseName = courseName.trim(),
                    block = block,
                    day = day,
                    alias = courseAlias.trim(),
                    timeJson = effectiveTimeJson
                ).let { course ->
                    if (editingCourse == null && course.colorMode == com.imsx3d.classy.data.entity.CourseColorMode.GROUP && groupSourceColorHex.isNotBlank())
                        course.copy(color = groupSourceColorHex) else course
                }
            }
        }
        val inserts = pendingEdgeInserts.toList()
        val edits = pendingEdgeEdits.toList()
        val appContext = context.applicationContext
        operations.save {
            val repo = SleepyApp.get().repository
            if (forceAfterConflict) {
                val originalTable = draftTableId?.let { id -> repo.getAllTables().firstOrNull { it.id == id } }
                val originalStillExists = draftTableId == null && creatingFirstTable || originalTable != null
                val originalBindingReady = originalTable?.periodTableId == null ||
                    originalTable?.periodTableId?.let { id -> repo.getAllPeriodTables().any { it.id == id } } == true
                val originalCourseReady = editingCourse?.let { target ->
                    if (target.groupId.isBlank()) repo.getCourses(target.tableId).any { it.id == target.id }
                    else repo.getGroupCourses(target.tableId, target.groupId).any {
                        it.id == target.id && it.tableId == target.tableId
                    }
                } ?: true
                check(originalStillExists && originalBindingReady && originalCourseReady) {
                    context.getString(R.string.course_source_unavailable)
                }
            }
            if (!forceAfterConflict && draftTableId != null) {
                val existing = repo.getCourses(draftTableId)
                    .filter { it.groupId != (editingCourse?.groupId ?: creationGroupId) }
                val details = ConflictDetailReporter.draftConflictDetails(
                    drafts, existing, dayNames, effectiveTimeJson
                ).map { ConflictDetailReporter.formatDetail(it, conflictTemplate) }
                if (details.isNotEmpty()) {
                    return@save details
                }
            }
            val names = repo.getAllTables().map { it.name }.toSet()
            var index = names.size + 1
            var name = appContext.getString(R.string.default_table_with_num, index)
            while (name in names) { index++; name = appContext.getString(R.string.default_table_with_num, index) }
            val undoBefore=com.imsx3d.classy.data.undo.UndoManager.peek()
            executeSave { repo.saveCourseDrafts(
                selectedTableId = draftTableId,
                drafts = drafts,
                editingGroupId = editingCourse?.groupId,
                newTable = com.imsx3d.classy.data.entity.TimeTableEntity(
                    name = name,
                    startDate = java.time.LocalDate.now().with(java.time.DayOfWeek.MONDAY).minusWeeks(1).toString(),
                    isDefault = true
                ),
                creationGroupId = creationGroupId,
                updateTimeJson = { json ->
                    val inserted = inserts.fold(json) { value, insert ->
                        TimeTableUtils.insertEdgeNode(value, insert.edgeClass, insert.start, insert.end)
                    }
                    edits.fold(inserted) { value, edit ->
                        TimeTableUtils.updateEdgeNodeTimes(value, edit.node, edit.start, edit.end)
                    }
                }
            ) }
            CourseEditorFeedback.publish(appContext.getString(R.string.editor_saved),undoBefore)
            emptyList()
        }
    }

    if (showDeleteConfirm && editingCourse != null) {
        CourseDeleteConfirmation(editingCourse.courseName, deletion,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                operations.delete {
                    val undoBefore=com.imsx3d.classy.data.undo.UndoManager.peek()
                    SleepyApp.get().repository.deleteCourseFromEditor(editingCourse)
                    CourseEditorFeedback.publish(context.getString(R.string.editor_deleted,editingCourse.courseName),undoBefore)
                }
            },
            week = occurrenceWeek?.takeIf { editingCourse.inWeek(it) &&
                (com.imsx3d.classy.util.courseSpansMultipleWeeks(editingCourse) ||
                    editingCourse.groupId.isNotBlank()) },
            onConfirmWeek = {
                val week = requireNotNull(occurrenceWeek)
                operations.delete {
                    val undoBefore=com.imsx3d.classy.data.undo.UndoManager.peek()
                    SleepyApp.get().repository.deleteCourseWeek(editingCourse, week)
                    CourseEditorFeedback.publish(context.getString(R.string.editor_deleted_week,editingCourse.courseName,week),undoBefore)
                }
            })
    }

    val snack=remember {SnackbarHostState()}
    LaunchedEffect(saveError) {
        saveError?.let {message ->
            if(snack.showSnackbar(message,context.getString(R.string.update_retry),
                duration=androidx.compose.material3.SnackbarDuration.Indefinite)==SnackbarResult.ActionPerformed) {
                localSaveError=null;operations.save.clearError();performSave(false)
            }
        }
    }
    if(pendingConflictDetails.isNotEmpty()) {
        val conflict=rememberClassyOverlayState(initiallyOpen=true)
        var accept by remember {mutableStateOf(false)}
        ClassyDialog(conflict,stringResource(R.string.conflict_detail_title),stringResource(R.string.conflict_detail_save_anyway),
            cancelLabel=stringResource(R.string.conflict_detail_go_back),onConfirm={accept=true},onClosed={
                pendingConflictDetails=emptyList();if(accept)performSave(true)
            }) {
            pendingConflictDetails.take(3).forEach {Text(it,style=ClassyType.body,color=ClassyTheme.colors.contentPrimary)}
            if(pendingConflictDetails.size>3) Text(stringResource(R.string.more_unexpanded,pendingConflictDetails.size-3),
                style=ClassyType.callout,color=ClassyTheme.colors.contentSecondary)
        }
    }
    val colorList=rememberClassyOverlayState()
    if(showGroupColorPicker) {
        ColorPickerDialog(initialHex=groupSourceColorHex.ifBlank {"#FF6750A4"},coursePreview=true,
            onConfirm={pendingGroupColorHex=it;showGroupColorPicker=false},onDismiss={showGroupColorPicker=false})
    }
    CourseEditorColorSheet(colorList,courseName) {selected ->
        if(selected=="more")showGroupColorPicker=true else pendingGroupColorHex=selected
    }
    pendingGroupColorHex?.let {hex ->
        fun applyDraftColor() {
            meetingBlocks.forEach {block ->
                block.colorModeState=if(hex=="auto")com.imsx3d.classy.data.entity.CourseColorMode.GROUP else com.imsx3d.classy.data.entity.CourseColorMode.CUSTOM
                block.colorState=if(hex=="auto")"" else hex
            }
            groupSourceColorHex=if(hex=="auto")"" else hex
        }
        if(meetingBlocks.sumOf {it.days.size}<=1) LaunchedEffect(hex) {applyDraftColor();pendingGroupColorHex=null}
        else {
            val confirm=rememberClassyOverlayState(initiallyOpen=true)
            ClassyDialog(confirm,stringResource(R.string.group_color_confirm_title),stringResource(R.string.edit_change_color),
                body=stringResource(R.string.edit_color_all_times),onConfirm={applyDraftColor()},onClosed={pendingGroupColorHex=null})
        }
    }
    var meetingId by rememberSaveable {mutableStateOf<Int?>(null)}
    var addingMeeting by rememberSaveable {mutableStateOf(false)}
    val activeMeeting=rememberSaveable(saver=MeetingBlocksSaver) {mutableStateListOf<MeetingBlockDraft>()}
    var allWeeks by rememberSaveable {mutableStateOf(false)}
    fun editMeeting(block: MeetingBlockDraft,new: Boolean=false) {
        if(saving || deletion.busy)return
        activeMeeting.clear();activeMeeting.add(copyMeetingDraft(block));meetingId=block.id;addingMeeting=new
    }
    if(meetingId!=null && activeMeeting.isNotEmpty()) key(meetingId) {
        CourseMeetingEditor(activeMeeting.single(),effectiveTimeJson,sourceTable?.maxWeek ?: 16,
            canRemove=!addingMeeting && meetingBlocks.size>1,
            onSave={updated,inserts,edits ->
                val index=meetingBlocks.indexOfFirst {it.id==meetingId}.takeIf {it>=0} ?: meetingBlocks.size
                if(!addingMeeting)meetingBlocks.removeAll {it.id==meetingId}
                updated.forEachIndexed {offset,block ->
                    meetingBlocks.add(index+offset,copyMeetingDraft(block,if(offset==0)block.id else nextBlockId++))
                }
                pendingEdgeInserts.addAll(inserts)
                pendingEdgeInserts.removeAll {insert ->insert.ownerBlockId==meetingId && meetingBlocks.none {
                    it.isIrregularNode && it.selectedEdgeNode==insert.node
                }}
                edits.forEach {edit ->pendingEdgeEdits.removeAll {it.node==edit.node};pendingEdgeEdits.add(edit)}
            },onDelete={
                meetingBlocks.removeAll {it.id==meetingId}
                pendingEdgeInserts.removeAll {insert ->insert.ownerBlockId==meetingId && meetingBlocks.none {
                    it.isIrregularNode && it.selectedEdgeNode==insert.node
                }}
            },onDismiss={meetingId=null})
    }
    if(allWeeks) EditorWeekRange(startWeek,endWeek,sourceTable?.maxWeek ?: 16,onConfirm={first,last ->
        startWeek=first;endWeek=last
        val updated=editorAllWeeks(meetingBlocks,first,last);meetingBlocks.clear();meetingBlocks.addAll(updated)
    },onDismiss={allWeeks=false})
    if (showDiscardConfirm) {
        val discard=rememberClassyOverlayState(initiallyOpen=true)
        var action by remember {mutableStateOf("")}
        ClassyDialog(discard,stringResource(R.string.u13_discard_title),stringResource(R.string.u13_save),
            confirmEnabled=canSave,onConfirm={action="save"},cancelLabel=stringResource(R.string.unsaved_discard),
            onSecondary={action="discard"},secondaryDestructive=true,onClosed={
                showDiscardConfirm=false
                when(action) {"save" ->performSave(false);"discard" ->onBack()}
            })
    }

    val title=stringResource(if(editingCourse!=null)R.string.edit_course else R.string.edit_add_course_title)
    val defaultAppearance = rememberDefaultUiPalette(forScheduleDisplay = true) != null
    if (!sourceReady || (editingCourse != null && !blocksLoaded)) {
        CourseEditorScreen(title,{requestBack()},{},false,false, defaultAppearance = defaultAppearance, showSave = false) {
            item {if (editingCourse != null && loadFailed) Column(handoffContent) {
                Text(stringResource(R.string.course_load_failed),style=ClassyType.body,color=ClassyTheme.colors.contentPrimary)
                TextButton(onClick={loadFailed=false;loadAttempt++}) {Text(stringResource(R.string.update_retry))}
            } else if (missingEditTarget) Column(handoffContent) {
                Text(stringResource(R.string.course_source_unavailable),style=ClassyType.body,color=ClassyTheme.colors.contentPrimary)
                TextButton(onClick={requestBack()}) {Text(stringResource(R.string.back))}
            } else if (!sourceReady && !state.loading && (sourceTable == null || periodTableSourceMissing)) Column(handoffContent) {
                Text(stringResource(R.string.course_source_unavailable),style=ClassyType.body,color=ClassyTheme.colors.contentPrimary)
                TextButton(onClick={requestBack()}) {Text(stringResource(R.string.back))}
            } else if (enteredFromDetail) {
                SupportingText(stringResource(R.string.loading), handoffContent)
            } else Column(Modifier.fillMaxWidth().semantics {contentDescription=context.getString(R.string.loading)},
                verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
                    repeat(2) {
                        Box(Modifier.fillMaxWidth().height(56.dp).clip(fieldShape).background(ClassyTheme.colors.fill))
                    }
                }
                repeat(2) {Box(Modifier.fillMaxWidth().height(72.dp).clip(ClassyShapes.card).background(ClassyTheme.colors.fill))}
            }}
        };return
    }
    val targetBlock=findTargetBlockIndex(meetingBlocks,editingCourse)
    val editListState = androidx.compose.foundation.lazy.rememberLazyListState(
        initialFirstVisibleItemIndex = courseEditorInitialListIndex(targetBlock),
    )
    val nameField=rememberClassyFieldState()
    val editorContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        item("identity") {
            Column(handoffContent) {
                SettingsGroupCard {
                    val nameError = nameField.touched && courseName.isBlank()
                    TextField(courseName,{courseName=it.take(40);nameField.edited()},enabled=!saving&&!deletion.busy,label={Text(stringResource(R.string.course_name_required))},
                        isError = nameError,
                        supportingText = if (nameError) {{ Text(stringResource(R.string.edit_name_required)) }} else null,
                        singleLine=true,modifier=Modifier.fillMaxWidth().testTag("editor-name"),shape=fieldShape,colors=SleepyTheme.fieldColors(inlineRow = true))
                    SettingsRowDivider()
                    TextField(courseAlias,{courseAlias=it.take(20)},enabled=!saving&&!deletion.busy,label={Text(stringResource(R.string.course_alias))},singleLine=true,
                        modifier=Modifier.fillMaxWidth(),shape=fieldShape,colors=SleepyTheme.fieldColors(inlineRow = true))
                }
            }
        }
        item("meetings-title") {Text(stringResource(R.string.edit_meetings),style=ClassyType.headline,color=ClassyTheme.colors.contentPrimary)}
        itemsIndexed(meetingBlocks,key={_,block ->block.id}) {_,block ->
            SettingsGroupCard {
                Row(Modifier.fillMaxWidth().heightIn(min=48.dp).then(handoffContent).testTag("editor-meeting-${block.id}")
                    .classyU13RowClick(!saving&&!deletion.busy,androidx.compose.ui.semantics.Role.Button) {editMeeting(block)}
                    .padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(meetingSummary(block,context),style=ClassyType.body,color=ClassyTheme.colors.contentPrimary)
                        val location=editorMeetingSummary(block).location
                        if(location.isNotEmpty()) Text(location,style=ClassyType.callout,color=ClassyTheme.colors.contentSecondary,
                            maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Outlined.ChevronRight,null,tint=ClassyTheme.colors.contentSecondary)
                }
            }
        }
        item("meeting-actions") {
            TextButton(enabled=!saving&&!deletion.busy,onClick={
                val first=meetingBlocks.firstOrNull()
                val block=newMeetingDraft(first,nextBlockId++,sourceTable?.maxWeek ?: 16)
                editMeeting(block,true)
            }) {Text(stringResource(R.string.edit_add_meeting))}
            if(meetingBlocks.size>1) TextButton(enabled=!saving&&!deletion.busy,onClick={allWeeks=true}) {Text(stringResource(R.string.edit_all_weeks))}
        }
        item("color") {
            val choices=meetingBlocks.map {block ->when(block.colorModeState) {
                com.imsx3d.classy.data.entity.CourseColorMode.CUSTOM ->"custom:${block.colorState}"
                com.imsx3d.classy.data.entity.CourseColorMode.AUTO ->"auto"
                else ->if(CourseColorUtil.hasCustomColorHex(groupSourceColorHex))"custom:$groupSourceColorHex" else "auto"
            }}.distinct()
            val hex=choices.singleOrNull()?.takeIf {it.startsWith("custom:")}?.removePrefix("custom:")
            SettingsGroupCard {SettingsGroupRow(title=stringResource(R.string.course_color),
                subtitle=stringResource(when {choices.size>1 ->R.string.edit_mixed_colors;hex!=null ->R.string.edit_custom_color;else ->R.string.edit_color_auto_short}),
                onClick={if(!saving&&!deletion.busy)colorList.open()},leading={GroupColorSwatch(hex.orEmpty(),hex!=null)})}
        }
        item("note") {
            TextField(meetingBlocks.firstOrNull()?.noteState.orEmpty(),{value ->meetingBlocks.forEach {it.noteState=value.take(200)}},
                enabled=!saving&&!deletion.busy,label={Text(stringResource(R.string.course_note))},modifier=Modifier.fillMaxWidth(),minLines=2,maxLines=5,shape=fieldShape,colors=SleepyTheme.fieldColors(inlineRow = true))
        }
            if(editingCourse!=null) item("delete") {TextButton(onClick={showDeleteConfirm=true},enabled=!saving&&!deletion.busy) {
            Text(stringResource(R.string.delete_course),color=ClassyTheme.colors.errorContent)
        } }
    }
    CourseEditorScreen(
        title = title,
        onBack = { requestBack() },
        onSave = { performSave(false) },
        saveEnabled = canSave && validateCourseDraft(courseName,meetingBlocks,startWeek,endWeek,effectiveTimeJson,context).isEmpty(),
        busy = saving || deletion.busy,
        defaultAppearance = defaultAppearance,
        list = editListState,
        snackbar = snack,
        content = editorContent,
    )
}




@Composable
private fun CourseEditorScreen(
    title: String,
    onBack: () -> Unit,
    onSave: () -> Unit,
    saveEnabled: Boolean,
    busy: Boolean,
    defaultAppearance: Boolean,
    showSave: Boolean = true,
    list: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    snackbar: SnackbarHostState? = null,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    if (!defaultAppearance) {
        CourseEditorPage(title, onBack, onSave, saveEnabled, busy, showSave, list, snackbar, content)
        return
    }
    SettingsFamilyScaffold(
        title = title,
        onBack = onBack,
        listState = list,
        bottomCTA = if (showSave) {{
            Column(Modifier.padding(horizontal = ClassyLayout.pagePadding, vertical = 8.dp)) {
                snackbar?.let { androidx.compose.material3.SnackbarHost(it) }
                if (busy) SupportingText(stringResource(R.string.editor_working))
                Button(
                    onClick = onSave,
                    enabled = saveEnabled && !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = SleepyTheme.Buttons.ctaHeight),
                    shape = SleepyTheme.Buttons.shape,
                    colors = primaryFilledButtonColors(),
                ) { Text(stringResource(R.string.u13_save)) }
            }
        }} else null,
    ) { content() }
}

internal fun groupSlotsForEdit(courses: List<CourseEntity>): List<List<CourseEntity>> =
    courses.groupBy { c ->
        "${c.ownTime}|${c.startNode}|${c.step}|${c.startTime}|${c.endTime}|${c.startWeek}|${c.endWeek}|${c.type}|${c.room}|${c.teacher}|${c.colorMode}|${c.color}|${c.colorRenderVersion}"
    }.values.toList()

internal fun findTargetBlockIndex(blocks: List<MeetingBlockDraft>, course: CourseEntity?): Int =
    if (course == null) -1 else blocks.indexOfFirst { course.id in it.sourceIds }

internal fun courseEditorInitialListIndex(targetBlock: Int): Int = if (targetBlock > 0) targetBlock + 2 else 0

private fun initialMeetingBlock(course: CourseEntity?): MeetingBlockDraft {
    if (course == null) {
        return MeetingBlockDraft(
            id = 1,
            days = androidx.compose.runtime.mutableStateListOf(1),
            startNode = 1,
            step = 2,
            startTime = "08:00",
            endTime = "09:40"
        )
    }
    val days = androidx.compose.runtime.mutableStateListOf(course.day)
    return MeetingBlockDraft(
        id = 1,
        days = days,
        sourceIds = listOf(course.id),
        startNode = course.startNode,
        step = course.step,
        startTime = course.startTime.ifBlank { "08:00" },
        endTime = course.endTime.ifBlank { "09:40" },
        isIrregularTime = course.ownTime,
        startWeek = course.startWeek,
        endWeek = course.endWeek,
        weekType = course.type,
        room = course.room,
        teacher = course.teacher,
        note = course.note,
        color = course.color,
        colorMode = course.colorMode
    ).also { it.colorRenderVersion = course.colorRenderVersion }
}

internal fun buildCourseEntity(
    tableId: Long,
    groupId: String,
    courseName: String,
    block: MeetingBlockDraft,
    day: Int,
    alias: String = "",
    timeJson: String = ""
): CourseEntity {
    val finalColor = when (block.colorModeState) {
        com.imsx3d.classy.data.entity.CourseColorMode.CUSTOM ->
            block.colorState.ifBlank { "#FF6750A4" }
        com.imsx3d.classy.data.entity.CourseColorMode.AUTO -> ""
        else -> block.colorState.ifBlank { "#FF6750A4" }
    }
    val rawStartNode = if (block.isIrregularNode) block.selectedEdgeNode else block.startNode
    val rawStep = if (block.isIrregularNode) 1 else block.step
    val (finalNode, finalStep) = if (block.isIrregularTime && !block.isIrregularNode && timeJson.isNotBlank()) {
        TimeTableUtils.timeToNode(block.startTime.trim(), block.endTime.trim(), timeJson)
            ?: (rawStartNode to rawStep)
    } else {
        rawStartNode to rawStep
    }
    return CourseEntity(
        groupId = groupId,
        tableId = tableId,
        courseName = courseName,
        alias = alias.trim(),
        teacher = block.teacherState.trim(),
        room = block.roomState.trim(),
        note = block.noteState.trim(),
        day = day,
        startNode = finalNode,
        step = finalStep,
        startWeek = block.startWeek,
        endWeek = block.endWeek,
        type = block.weekType,
        color = finalColor,
        colorMode = block.colorModeState,
        colorRenderVersion = block.colorRenderVersion,
        isIrregularNode = block.isIrregularNode,
        isIrregularTime = block.isIrregularTime,
        ownTime = block.isIrregularTime,
        startTime = if (block.isIrregularTime) block.startTime.trim() else "",
        endTime = if (block.isIrregularTime) block.endTime.trim() else ""
    )
}

private fun validateCourseDraft(
    courseName: String,
    blocks: List<MeetingBlockDraft>,
    startWeek: Int,
    endWeek: Int,
    timeJson: String,
    context: android.content.Context
): List<ValidationIssue> {
    val issues = mutableListOf<ValidationIssue>()
    if (courseName.isBlank()) issues += ValidationIssue(null, context.getString(R.string.course_name_empty))
    if (startWeek <= 0 || endWeek <= 0) issues += ValidationIssue(null, context.getString(R.string.week_must_be_positive))
    val rows = TimeTableUtils.parseTimeSlotRows(timeJson)
    val maxStd = TimeTableUtils.maxStandardNode(timeJson)

    blocks.forEachIndexed { index, block ->
        if (block.days.isEmpty()) {
            issues += ValidationIssue(block.id, context.getString(R.string.slot_at_least_one_day, index + 1))
        }
        if (block.startWeek > block.endWeek) issues += ValidationIssue(block.id, context.getString(R.string.slot_week_order, index + 1))
        if (block.isIrregularNode) {
            val row = rows.firstOrNull { it.node == block.selectedEdgeNode && it.edgeClass != null }
            if (row == null) {
                issues += ValidationIssue(block.id, context.getString(R.string.irregular_node_required, index + 1))
            }
        } else {
            if (block.startNode < 1) issues += ValidationIssue(
                block.id,
                context.getString(R.string.slot_start_node_positive, index + 1)
            )
            if (block.step <= 0) issues += ValidationIssue(block.id, context.getString(R.string.slot_step_positive, index + 1))
            val endNode = block.startNode + block.step - 1
            if (endNode > maxStd) {
                issues += ValidationIssue(
                    block.id,
                    context.getString(R.string.slot_step_exceeds_max, index + 1, block.startNode, endNode, maxStd)
                )
            }
        }
        if (block.isIrregularTime) {
            val start = parseHm(block.startTime)
            val end = parseHm(block.endTime)
            if (start == null || end == null) {
                issues += ValidationIssue(block.id, context.getString(R.string.irregular_time_format))
            } else if (!start.isBefore(end)) {
                issues += ValidationIssue(block.id, context.getString(R.string.irregular_time_order))
            }
        }
    }

    for (i in blocks.indices) {
        for (j in i + 1 until blocks.size) {
            val first = blocks[i]
            val second = blocks[j]
            val overlapDays = first.days.intersect(second.days)
            if (overlapDays.isEmpty()) continue
            val firstRange = blockRangeMinutes(first, timeJson)
            val secondRange = blockRangeMinutes(second, timeJson)
            if (firstRange == null || secondRange == null) continue
            if (firstRange.first < secondRange.second && secondRange.first < firstRange.second) {
                if (!weekRangesOverlap(
                        first.startWeek, first.endWeek, first.weekType,
                        second.startWeek, second.endWeek, second.weekType
                    )
                ) continue
                val dayText = overlapDays.sorted().joinToString(" / ") { DateUtils.localizedDay(it, context) }
                issues += ValidationIssue(
                    second.id,
                    context.getString(R.string.slot_time_overlap, i + 1, j + 1, dayText)
                )
            }
        }
    }
    return issues
}

private fun blockRangeMinutes(block: MeetingBlockDraft, timeJson: String): Pair<Int, Int>? {
    val range = block.effectiveRange(timeJson) ?: return null
    val start = parseHm(range.first) ?: return null
    val end = parseHm(range.second) ?: return null
    return start.hour * 60 + start.minute to end.hour * 60 + end.minute
}

private fun parseHm(value: String): LocalTime? = try {
    LocalTime.parse(value.trim())
} catch (_: Exception) {
    null
}

private fun minutesBetween(start: String, end: String): Int? {
    val s = parseHm(start) ?: return null
    val e = parseHm(end) ?: return null
    return (e.hour * 60 + e.minute) - (s.hour * 60 + s.minute)
}

internal fun irregularOptionsSummary(
    isIrregularNode: Boolean,
    isIrregularTime: Boolean,
    startTime: String,
    endTime: String,
    nodeSwitchLabel: String,
    edgeNodeLabel: String,
    timeSwitchLabel: String
): String {
    val parts = mutableListOf<String>()
    if (isIrregularNode) {
        parts += listOf(nodeSwitchLabel, edgeNodeLabel).joinToString(" · ")
    }
    if (isIrregularTime) {
        parts += if (startTime.isNotBlank() && endTime.isNotBlank()) {
            listOf(timeSwitchLabel, "$startTime–$endTime").joinToString(" · ")
        } else {
            timeSwitchLabel
        }
    }
    return parts.joinToString(" / ")
}

@Composable
private fun GroupColorSwatch(hex: String,explicit: Boolean=false) {
    val hasCustom = explicit || CourseColorUtil.hasCustomColorHex(hex)
    val swatchColor: Color = if (hasCustom) {
        runCatching { Color(android.graphics.Color.parseColor(hex)) }
            .getOrDefault(MaterialTheme.colorScheme.surfaceVariant)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(com.imsx3d.classy.ui.classy.ClassyShapes.capsule)
            .background(swatchColor)
    )
}


internal fun meetingSummary(block: MeetingBlockDraft,context: android.content.Context): String {
    val summary=editorMeetingSummary(block)
    val days=summary.days.joinToString("、") {DateUtils.localizedDay(it,context)}
    val periods=summary.customTime?.let {"${it.first}–${it.second}"} ?: if(block.isIrregularNode)
        context.getString(if(block.selectedEdgeNode<=0)R.string.edit_before_first else R.string.edit_after_last) else
        context.getString(R.string.edit_period_range,summary.periods.first,summary.periods.last)
    val weeks=context.getString(R.string.edit_week_range,summary.weeks.first,summary.weeks.last)+when(summary.weekType) {
        1 -> " · "+context.getString(R.string.week_odd);2 -> " · "+context.getString(R.string.week_even);else -> ""
    }
    return "$days $periods · $weeks"
}
