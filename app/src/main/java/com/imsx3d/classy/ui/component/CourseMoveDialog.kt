package com.imsx3d.classy.ui.component

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.theme.SleepyTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.*
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.data.repository.CourseMoveConflictException
import com.imsx3d.classy.util.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class CourseMoveRequest(
    val source: CourseEntity,
    val sourceWeek: Int,
    val displayWeek: Int,
    val target: GridSelection,
    val table: TimeTableEntity,
    val transfers: List<HolidayTransferEntry>
)

@Composable
fun CourseMoveDialog(request: CourseMoveRequest, onDismiss: () -> Unit) {
    var weekText by rememberSaveable(request.source.id,request.sourceWeek,request.target) {mutableStateOf(request.displayWeek.toString())}
    var day by rememberSaveable(request.source.id,request.sourceWeek,request.target) {mutableIntStateOf(request.target.day)}
    var startText by rememberSaveable(request.source.id,request.sourceWeek,request.target) {mutableStateOf(request.target.startNode.toString())}
    var endText by rememberSaveable(request.source.id,request.sourceWeek,request.target) {mutableStateOf(request.target.endNode.toString())}
    var scope by rememberSaveable(request.source.id,request.sourceWeek,request.target) {mutableStateOf(CourseMoveScope.THIS_WEEK)}
    var conflicts by rememberSaveable {mutableStateOf<List<String>>(emptyList())}
    val context=LocalContext.current
    val days=context.resources.getStringArray(R.array.day_names).toList()
    fun fingerprint()="$weekText:$day:$startText:$endText:${scope.name}"
    val state=rememberClassyOverlayState(fingerprint(),initiallyOpen=true)
    fun changed(action: () -> Unit) {action();conflicts=emptyList();state.edit(fingerprint())}
    val valid=weekText.toIntOrNull()?.let {it in 1..request.table.maxWeek}==true &&
        startText.toIntOrNull()!=null && endText.toIntOrNull()?.let {it >= (startText.toIntOrNull() ?: Int.MAX_VALUE)}==true
    suspend fun move(force: Boolean) {
        val date=DateUtils.dateOfWeek(request.table.startDate,weekText.toInt(),day)
        val teaching=requireNotNull(CourseDateResolver.teachingDate(date,request.transfers)) {context.getString(R.string.move_transferred)}
        val before=com.imsx3d.classy.data.undo.UndoManager.peek()
        SleepyApp.get().repository.moveCourseMeeting(request.source,request.sourceWeek,
            DateUtils.currentWeek(request.table.startDate,teaching),GridSelection(teaching.dayOfWeek.value,startText.toInt(),endText.toInt()),
            scope,request.table,request.transfers,force)
        com.imsx3d.classy.ui.screen.edit.CourseEditorFeedback.publish(context.getString(R.string.editor_moved),before)
    }
    ClassySheet.Form(state,stringResource(R.string.move_title),saveEnabled=valid,
        failureMessage=stringResource(R.string.move_failed),onSave={
            try {
                move(false)
            } catch(e: CourseMoveConflictException) {conflicts=e.details;throw e}
        },onClosed=onDismiss) {
        Text(request.source.courseName,style=ClassyType.headline,color=ClassyTheme.colors.contentPrimary)
        Text(stringResource(R.string.move_original,request.sourceWeek,days[request.source.day-1],request.source.startNode,
            request.source.startNode+request.source.step-1),style=ClassyType.callout,color=ClassyTheme.colors.contentSecondary)
        TextField(weekText,{value ->changed {weekText=value}},label={Text(stringResource(R.string.move_week,request.table.maxWeek))},
            shape=SleepyTheme.fieldShape,colors=SleepyTheme.fieldColors(),singleLine=true,enabled=!state.busy,
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        val columns=if(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=400)7 else 4
        (1..7).toList().chunked(columns).forEach {weekdays -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)) {
            weekdays.forEach { value ->
                val label = java.time.DayOfWeek.of(value).getDisplayName(java.time.format.TextStyle.NARROW,
                    context.resources.configuration.locales[0])
                CompactScheduleChoice(label, day == value, Role.RadioButton, onClick = { changed { day = value } },
                    modifier = Modifier.weight(1f), description = days[value - 1], enabled = !state.busy)
            }
            repeat(columns-weekdays.size) {Spacer(Modifier.weight(1f))}
        } }
        TextField(startText,{value ->changed {startText=value}},Modifier.fillMaxWidth(),label={Text(stringResource(R.string.move_start))},
            shape=SleepyTheme.fieldShape,colors=SleepyTheme.fieldColors(),singleLine=true,enabled=!state.busy,
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        TextField(endText,{value ->changed {endText=value}},Modifier.fillMaxWidth(),label={Text(stringResource(R.string.move_end))},
            shape=SleepyTheme.fieldShape,colors=SleepyTheme.fieldColors(),singleLine=true,enabled=!state.busy,
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        if(request.source.ownTime || request.source.isIrregularTime) Text(stringResource(R.string.course_move_custom_hint))
        CourseMoveScope.entries.forEach {option ->
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).classyU13RowClick(!state.busy,Role.RadioButton,scope==option) {
                changed {scope=option}
            },verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(scope==option,onClick=null,enabled=!state.busy)
                Text(stringResource(if(option==CourseMoveScope.THIS_WEEK)R.string.move_this_week else R.string.move_future))
            }
        }
        Text(stringResource(R.string.course_move_undo_hint),style=ClassyType.callout,color=ClassyTheme.colors.contentSecondary)
    }
    if(conflicts.isNotEmpty()) {
        val confirm=rememberClassyOverlayState(initiallyOpen=true)
        ClassyDialog(confirm,stringResource(R.string.move_conflicts),stringResource(R.string.move_force),
            onConfirm={
                state.beginConfirm()
                try {move(true);state.succeeded()}
                catch(error: Exception) {state.failed(context.getString(R.string.move_failed));throw error}
            },onClosed={conflicts=emptyList()}) {
            conflicts.take(3).forEach {Text(it,style=ClassyType.body,color=ClassyTheme.colors.contentPrimary)}
            if(conflicts.size>3) Text(stringResource(R.string.more_unexpanded,conflicts.size-3))
        }
    }
}
