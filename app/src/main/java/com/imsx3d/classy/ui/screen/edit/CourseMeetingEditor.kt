package com.imsx3d.classy.ui.screen.edit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.component.*
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.util.*
import java.time.LocalTime
import java.time.DayOfWeek
import java.time.format.TextStyle

internal fun copyMeetingDraft(b: MeetingBlockDraft, id: Int = b.id) = MeetingBlockDraft(id,
    days=mutableStateListOf<Int>().apply {addAll(b.days)},startNode=b.startNode,step=b.step,
    startTime=b.startTime,endTime=b.endTime,isIrregularNode=b.isIrregularNode,selectedEdgeNode=b.selectedEdgeNode,
    isIrregularTime=b.isIrregularTime,startWeek=b.startWeek,endWeek=b.endWeek,weekType=b.weekType,
    room=b.roomState,teacher=b.teacherState,note=b.noteState,color=b.colorState,colorMode=b.colorModeState,
    sourceIds=b.sourceIds).also {it.colorRenderVersion=b.colorRenderVersion;it.durationText=b.durationText}

internal fun meetingWeekRanges(weeks: Collection<Int>): List<IntRange> {
    val sorted=weeks.distinct().sorted();if(sorted.isEmpty()) return emptyList()
    val result=mutableListOf<IntRange>();var first=sorted.first();var last=first
    for(week in sorted.drop(1)) {if(week==last+1)last=week else {result+=first..last;first=week;last=week}}
    result+=first..last;return result
}

internal fun meetingHasValidTime(start: String,end: String): Boolean = runCatching {
    LocalTime.parse(start)<LocalTime.parse(end)
}.getOrDefault(false)

internal fun editorAllWeeks(blocks: List<MeetingBlockDraft>,first: Int,last: Int): List<MeetingBlockDraft> =
    blocks.map {copyMeetingDraft(it).also {b ->b.startWeek=first;b.endWeek=last}}.groupBy {b ->
        listOf(b.startNode,b.step,b.startTime,b.endTime,b.isIrregularNode,b.selectedEdgeNode,b.isIrregularTime,
            b.weekType,b.roomState,b.teacherState,b.noteState,b.colorState,b.colorModeState,b.colorRenderVersion)
    }.values.map {same ->copyMeetingDraft(same.first()).also {b ->
        b.days.clear();b.days.addAll(same.flatMap {it.days}.distinct().sorted())
    }}

internal data class EditorMeetingSummary(val days: List<Int>,val periods: IntRange,val customTime: Pair<String,String>?,
    val weeks: IntRange,val weekType: Int,val location: String)
internal fun editorMeetingSummary(b: MeetingBlockDraft)=EditorMeetingSummary(b.days.sorted(),
    if(b.isIrregularNode)b.selectedEdgeNode..b.selectedEdgeNode else b.startNode..(b.startNode+b.step-1),
    if(b.isIrregularTime)b.startTime to b.endTime else null,b.startWeek..b.endWeek,b.weekType,
    listOf(b.roomState,b.teacherState).filter {it.isNotBlank()}.joinToString(" · "))

internal fun newMeetingDraft(first: MeetingBlockDraft?,id: Int,maxWeeks: Int)=MeetingBlockDraft(id,mutableStateListOf(1),
    1,2,"08:00","09:40",startWeek=first?.startWeek ?: 1,endWeek=first?.endWeek ?: maxWeeks,
    weekType=first?.weekType ?: 0,room=first?.roomState.orEmpty(),teacher=first?.teacherState.orEmpty())

@Composable internal fun CourseMeetingEditor(input: MeetingBlockDraft,timeJson: String,maxWeeks: Int,canRemove: Boolean,
    onSave: (List<MeetingBlockDraft>,List<PendingEdgeInsert>,List<EdgeSlotEdit>) -> Unit,
    onDelete: () -> Unit,onDismiss: () -> Unit) {
    val copies=rememberSaveable(input.id,saver=MeetingBlocksSaver) {mutableStateListOf(copyMeetingDraft(input))}
    val b=copies.single()
    val inserts=rememberSaveable(input.id,saver=EdgeInsertsSaver) {mutableStateListOf<PendingEdgeInsert>()}
    val edits=rememberSaveable(input.id,saver=EdgeEditsSaver) {mutableStateListOf<EdgeSlotEdit>()}
    var custom by rememberSaveable(input.id) {mutableStateOf((b.startWeek..b.endWeek).toList())}
    var picker by rememberSaveable(input.id) {mutableStateOf("")}
    var pendingNode by rememberSaveable(input.id) {mutableStateOf<Int?>(null)}
    val replacingMeeting = picker == "period" || picker == "duration" || pendingNode != null
    var meetingParked by remember(input.id) { mutableStateOf(replacingMeeting) }
    var edgeStart by rememberSaveable(input.id) {mutableStateOf("07:00")}
    var edgeEnd by rememberSaveable(input.id) {mutableStateOf("07:40")}
    var remove by rememberSaveable(input.id) {mutableStateOf(false)}
    var timeActivated by rememberSaveable(input.id) {mutableStateOf(b.isIrregularTime)}
    var choosingRecurrence by remember(input.id) { mutableStateOf(false) }
    val context=LocalContext.current
    val state=rememberClassyOverlayState(initialDraft=courseDraftFingerprint("","",1,maxWeeks,copies,inserts,edits)+custom.joinToString(),initiallyOpen=true)
    fun changed(action: () -> Unit) {if (state.isOpen && !state.busy) {
        action();state.edit(courseDraftFingerprint("","",1,maxWeeks,copies,inserts,edits)+custom.joinToString())
    }}
    val json=edits.fold(inserts.fold(timeJson) {value,insert -> TimeTableUtils.insertEdgeNode(value,insert.edgeClass,insert.start,insert.end)}) {
        value,edit -> TimeTableUtils.updateEdgeNodeTimes(value,edit.node,edit.start,edit.end)
    }
    val maxStd=TimeTableUtils.maxStandardNode(json)
    val valid=b.days.isNotEmpty() && b.startWeek in 1..maxWeeks && b.endWeek in b.startWeek..maxWeeks &&
        (b.weekType!=3 || custom.isNotEmpty()) && (!b.isIrregularTime || meetingHasValidTime(b.startTime,b.endTime)) &&
        (if(b.isIrregularNode) TimeTableUtils.parseTimeSlotRows(json).any {it.node==b.selectedEdgeNode && it.edgeClass!=null}
        else b.startNode>=1 && b.step>=1 && b.startNode+b.step-1<=maxStd)
    val timeField=rememberClassyFieldState()
    ClassySheet.Form(state,stringResource(R.string.edit_meeting_title),saveEnabled=valid,visible=!replacingMeeting,onSave={
        val output=if(b.weekType==3) meetingWeekRanges(custom).map {range ->
            copyMeetingDraft(b).also {it.startWeek=range.first;it.endWeek=range.last}
        } else listOf(copyMeetingDraft(b))
        onSave(output,inserts.toList(),edits.toList())
    },onClosed={
        if (state.isOpen) meetingParked = true
        else { if (remove) onDelete(); onDismiss() }
    }) {
        Column(Modifier.fillMaxWidth().testTag("meeting-editor-${input.id}")) {
        val columns=if(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=400)7 else 4
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
        (1..7).toList().chunked(columns).forEach {weekdays -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)) {
            weekdays.forEach {day ->
                val name=DayOfWeek.of(day).getDisplayName(TextStyle.NARROW,context.resources.configuration.locales[0])
                CompactScheduleChoice(name, day in b.days, Role.Checkbox,
                    onClick = { changed { if (day in b.days) b.days.remove(day) else b.days.add(day) } },
                    modifier = Modifier.weight(1f).testTag("meeting-day-$day"),
                    description = DateUtils.localizedDay(day, context), enabled = !state.busy)
            }
            repeat(columns-weekdays.size) {Spacer(Modifier.weight(1f))}
        } }
        }
        }
        SettingsGroupRow(title=stringResource(R.string.edit_periods),subtitle=if(b.isIrregularNode)
            stringResource(R.string.edge_node_label,b.selectedEdgeNode) else
            stringResource(R.string.edit_period_range,b.startNode,b.startNode+b.step-1),onClick={
                if (state.isOpen && !state.busy && picker.isEmpty()) { meetingParked = false; picker = "period" }
            })
        Box(Modifier.fillMaxWidth().testTag("meeting-recurrence")) {
            SettingsChoiceRow(
                title = stringResource(R.string.course_recurrence),
                options = listOf(stringResource(R.string.week_every), stringResource(R.string.week_odd),
                    stringResource(R.string.week_even), stringResource(R.string.week_custom)),
                selectedKey = b.weekType,
                onSelect = { type -> changed { b.weekType = type } },
                expanded = choosingRecurrence,
                onExpandedChange = { choosingRecurrence = it },
                enabled = state.isOpen && !state.busy && !replacingMeeting,
            )
        }
        if(b.weekType==3) {
            CourseWeekSelection(maxWeeks, custom, enabled = state.isOpen && !state.busy) { weeks ->
                changed { custom = weeks }
            }
        } else SettingsGroupRow(title=stringResource(R.string.week_range),
            subtitle=stringResource(R.string.edit_week_range,b.startWeek,b.endWeek),onClick={
                if (state.isOpen && !state.busy && picker.isEmpty()) picker="weeks"
            })
        TextField(b.roomState,{value ->changed {b.roomState=value}},label={Text(stringResource(R.string.course_room))},
            modifier=Modifier.fillMaxWidth(),shape=SleepyTheme.fieldShape,colors=SleepyTheme.fieldColors())
        TextField(b.teacherState,{value ->changed {b.teacherState=value}},label={Text(stringResource(R.string.course_teacher))},
            modifier=Modifier.fillMaxWidth(),shape=SleepyTheme.fieldShape,colors=SleepyTheme.fieldColors())
        SettingsSwitchRow(title=stringResource(R.string.edit_custom_time),checked=b.isIrregularTime,
            onCheckedChange={value ->changed {
                if(value&&!timeActivated) {b.effectiveRange(json)?.let {b.startTime=it.first;b.endTime=it.second};timeActivated=true}
                b.isIrregularTime=value
            }})
        if(b.isIrregularTime) ClassySheet.Field(error=stringResource(R.string.irregular_time_order)
            .takeIf {timeField.touched && !meetingHasValidTime(b.startTime,b.endTime)}) {
            TimePickerField(b.startTime,{value ->timeField.edited();changed {b.startTime=value}},stringResource(R.string.edge_insert_start_label),Modifier.fillMaxWidth())
            TimePickerField(b.endTime,{value ->timeField.edited();changed {b.endTime=value}},stringResource(R.string.edge_insert_end_label),Modifier.fillMaxWidth())
        }
        if(canRemove) TextButton(onClick={
            if (picker.isEmpty() && state.requestClose(ClassyCloseSource.Cancel) == ClassyCloseResult.Closed) remove=true
        },modifier=Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.edit_delete_meeting),color=ClassyTheme.colors.errorContent)
        }
    }
    if(meetingParked && (picker=="period" || picker=="duration")) {
        key(picker) {
        val select=rememberClassyOverlayState(initiallyOpen=true)
        val candidates=TimeTableUtils.edgeCandidates(json)
        val options=if(picker=="period") (1..maxStd).map {ClassySheetOption("node-$it",stringResource(R.string.edit_period_number,it))}+
            candidates.map {ClassySheetOption("edge-${it.node}",if(it.edgeClass==TimeTableUtils.EdgeClass.Before)
                stringResource(R.string.edit_before_first) else stringResource(R.string.edit_after_last),
                if(it.exists) "${it.start}–${it.end}" else stringResource(R.string.irregular_node_new,it.node))}
        else (1..(maxStd-b.startNode+1)).map {ClassySheetOption("count-$it",stringResource(R.string.edit_period_count,it))}
        ClassySheet.List(select,stringResource(R.string.edit_select_period),options,onSelected={chosen ->
            val key=chosen.first()
            when {
                key.startsWith("node-") -> {changed {b.startNode=key.removePrefix("node-").toInt();b.isIrregularNode=false;b.step=1};picker="duration"}
                key.startsWith("count-") -> {changed {b.step=key.removePrefix("count-").toInt()};picker=""}
                else -> {
                    val candidate=candidates.first {it.node==key.removePrefix("edge-").toInt()}
                    if(candidate.exists) changed {b.isIrregularNode=true;b.selectedEdgeNode=candidate.node;b.step=1}
                    else {pendingNode=candidate.node;edgeStart=candidate.start.ifBlank {"07:00"};edgeEnd=candidate.end.ifBlank {"07:40"}}
                    picker=""
                }
            }
        },onClosed={if(select.draft.isBlank())picker=""})
        }
    }
    pendingNode?.takeIf { meetingParked }?.let {node ->
        val edge=rememberClassyOverlayState(initiallyOpen=true)
        ClassySheet.Form(edge,stringResource(R.string.irregular_slot_edit_title,node),saveEnabled=meetingHasValidTime(edgeStart,edgeEnd),
            onSave={
                val candidate=TimeTableUtils.edgeCandidates(json).first {it.node==node}
                changed {inserts.add(PendingEdgeInsert(candidate.edgeClass,node,edgeStart,edgeEnd,b.id));b.isIrregularNode=true;b.selectedEdgeNode=node;b.step=1}
            },onClosed={pendingNode=null}) {
            TimePickerField(edgeStart,{edgeStart=it;edge.edit(edgeStart+edgeEnd)},stringResource(R.string.edge_insert_start_label),Modifier.fillMaxWidth())
            TimePickerField(edgeEnd,{edgeEnd=it;edge.edit(edgeStart+edgeEnd)},stringResource(R.string.edge_insert_end_label),Modifier.fillMaxWidth())
        }
    }
    if(picker=="weeks") EditorWeekRange(b.startWeek,b.endWeek,maxWeeks,onConfirm={first,last ->changed {
        b.startWeek=first;b.endWeek=last;custom=(first..last).toList()
    }},onDismiss={picker=""})
}

@Composable internal fun EditorWeekRange(first: Int,last: Int,max: Int,onConfirm: (Int,Int) -> Unit,onDismiss: () -> Unit) {
    var a by rememberSaveable {mutableStateOf(first.toString())};var b by rememberSaveable {mutableStateOf(last.toString())}
    val state=rememberClassyOverlayState(initiallyOpen=true)
    val valid=a.toIntOrNull()?.let {it in 1..max && (b.toIntOrNull() ?: 0) in it..max}==true
    val field=rememberClassyFieldState()
    ClassyDialog(state,stringResource(R.string.week_range),stringResource(R.string.action_confirm),confirmEnabled=valid,
        onConfirm={onConfirm(a.toInt(),b.toInt())},onClosed=onDismiss) {
        ClassySheet.Field(error=stringResource(R.string.edit_week_invalid).takeIf {field.touched&&!valid}) {
        TextField(a,{a=it;field.edited();state.edit(a+":"+b)},label={Text(stringResource(R.string.start_week))},singleLine=true,
            shape=SleepyTheme.fieldShape,colors=SleepyTheme.fieldColors())
        TextField(b,{b=it;field.edited();state.edit(a+":"+b)},label={Text(stringResource(R.string.end_week))},singleLine=true,
            shape=SleepyTheme.fieldShape,colors=SleepyTheme.fieldColors())
        }
    }
}
