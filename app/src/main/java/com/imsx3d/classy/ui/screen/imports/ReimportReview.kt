package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.ui.component.PaperIllustration
import com.imsx3d.classy.ui.component.PaperScene
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.data.repository.ScheduleRepository
import com.imsx3d.classy.data.undo.UndoManager
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.component.GlasenseRadio
import com.imsx3d.classy.ui.component.GlasenseSnackbarHost
import com.imsx3d.classy.ui.component.ImportTaskAppearance
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.LocalFieldHost
import com.imsx3d.classy.ui.theme.selectedSurfaceColors
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.collectLatest

internal data class ReimportReview(val table: TimeTableEntity,val courses: List<CourseEntity>,val incoming: LastImport,
    val diff: ReimportDiff,val fingerprint: String)

internal suspend fun loadReimportReview(context: Context,repo: ScheduleRepository,tableId: Long,incoming: LastImport): ReimportReview {
    val previous=LastImportCoordinator.read(context,repo,tableId)
    return repo.readConsistently {
        val table=checkNotNull(repo.getTable(tableId)) {context.getString(R.string.reimport_table_missing)}
        val period=table.periodTableId?.let {id->repo.getAllPeriodTables().firstOrNull {it.id==id}}
        val rows=repo.getCourses(tableId)
        ReimportReview(table,rows,incoming,calculateReimportDiff(previous,rows,incoming,table.hydratedWith(period).timeJson),
            importTableFingerprint(repo,tableId))
    }
}

internal suspend fun applyReimport(context: Context,repo: ScheduleRepository,review: ReimportReview,choices: Map<String,Boolean>,routine: Boolean): Long =
    LastImportCoordinator.commit(context,repo,review.table.id,review.incoming) {
        check(importTableFingerprint(repo,review.table.id)==review.fingerprint) {context.getString(R.string.reimport_source_changed)}
        val projection=projectReimport(review.diff,selectedReimportRows(review.diff,choices,review.table.id),routine)
        val selected=projection.courses
        if(!sameReimportCourses(review.courses,selected)) {
            repo.replaceCoursesKeepingGroups(review.table.id,emptyList())
            repo.insertCoursesKeepingGroups(selected)
        }
        if(review.diff.routineChanged && routine) {
            val json=projection.timeJson
            repo.updateTable(review.table.copy(timeJson=json,nodesPerDay=TimeTableUtils.maxStandardNode(json),
                periodTableId=null,preBindSnapshotJson="",smartConfigJson=""))
        }
        review.table.id
    }

private class ImportSuccess(override val message: String, override val actionLabel: String?) : androidx.compose.material3.SnackbarVisuals {
    override val duration = SnackbarDuration.Long
    override val withDismissAction = false
}

internal object ReimportFeedback {
    data class Message(val text: String,val anchor: com.imsx3d.classy.data.undo.UndoSnapshot?, val changed: Boolean)
    val messages=Channel<Message>(Channel.CONFLATED)
    fun publish(text: String,before: com.imsx3d.classy.data.undo.UndoSnapshot?, changed: Boolean = true) {
        messages.trySend(Message(text,UndoManager.peek().takeIf {it!==before},changed))
    }
}

@Composable fun ReimportFeedbackHost(modifier: Modifier=Modifier) {
    val context=LocalContext.current;val snack=remember {SnackbarHostState()}
    LaunchedEffect(context) {startLastImportTracking(context,SleepyApp.get().repository)}
    LaunchedEffect(snack,context) {
        ReimportFeedback.messages.receiveAsFlow().collectLatest {message ->
            if(message.anchor!=null && message.anchor!==UndoManager.peek())return@collectLatest
            val action = if (message.anchor != null) context.getString(R.string.reimport_undo) else null
            val result = if (message.changed) snack.showSnackbar(ImportSuccess(message.text, action))
                else snack.showSnackbar(message.text, action, duration = SnackbarDuration.Long)
            if(result==SnackbarResult.ActionPerformed) {
                val done=try {
                    message.anchor===UndoManager.peek() && undoWithLastImportBaseline(context,SleepyApp.get().repository)
                } catch(e: CancellationException) {throw e} catch(_: Exception) {false}
                try {LastImportCoordinator.reconcile(context,SleepyApp.get().repository)}
                catch(e: CancellationException) {throw e}
                catch(e: Exception) {android.util.Log.w("LastImport","Baseline sync will retry on the next read",e)}
                snack.showSnackbar(context.getString(if(done)R.string.reimport_undone else R.string.reimport_cannot_undo))
            }
        }
    }
    GlasenseSnackbarHost(snack,modifier) { data, ink, page, accent ->
        if (data.visuals is ImportSuccess) {
            PaperIllustration(PaperScene.Imported, 56.dp, ink, page, accent)
            Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable internal fun ReimportDestination(tableName: String,onBack: () -> Unit,onNew: () -> Unit,onUpdate: () -> Unit,
    onOpened: () -> Unit = {}) {
    val panel=rememberClassyOverlayState(initiallyOpen=true)
    var chosen by remember {mutableStateOf(false)}
    ClassySheet.Actions(panel,stringResource(R.string.reimport_destination),listOf(
        ClassySheetAction("update",stringResource(R.string.reimport_update_named,tableName),stringResource(R.string.reimport_preview_hint)),
        ClassySheetAction("new",stringResource(R.string.reimport_as_new))),onAction={chosen=true;if(it=="update")onUpdate() else onNew()},
        onOpened=onOpened,onClosed={if(!chosen)onBack()})
}

@Composable internal fun ReimportTask(tableId: Long,incoming: LastImport,onBack: () -> Unit,onImported: () -> Unit,
    repo: ScheduleRepository=SleepyApp.get().repository,executeUpdate: suspend (suspend () -> Long) -> Long={it()},
    warnings: List<String> = emptyList(),droppedLines: List<String> = emptyList()) {
    val context=LocalContext.current
    val sourceFocus=LocalFocusManager.current
    val sourceKeyboard=LocalSoftwareKeyboardController.current
    var review by remember(tableId,incoming) {mutableStateOf<ReimportReview?>(null)}
    var error by remember {mutableStateOf<String?>(null)}
    var attempt by remember {mutableIntStateOf(0)}
    LaunchedEffect(tableId,incoming,attempt) {
        sourceFocus.clearFocus(force=true)
        sourceKeyboard?.hide()
        try {review=loadReimportReview(context,repo,tableId,incoming);error=null}
        catch(e: CancellationException) {throw e} catch(e: Exception) {error=e.localizedMessage ?: context.getString(R.string.u13_failed)}
    }
    val data=review
    if(data==null) {
        if(error!=null)ReimportTaskPage(onBack=onBack,enabled=false,onUpdate={}) {
            item {Column {
                ClassyText(error.orEmpty());TextButton(onClick={attempt++}) {ClassyText(stringResource(R.string.update_retry))}
            }}
        }
    } else if(data.diff.identical && warnings.isEmpty() && droppedLines.isEmpty()) {
        LaunchedEffect(data,attempt) {
            try {
                val before=UndoManager.peek()
                applyReimport(context,repo,data,emptyMap(),false)
                ReimportFeedback.publish(context.getString(R.string.reimport_identical),before,changed=false);onImported()
            } catch(e: CancellationException) {throw e} catch(e: Exception) {error=e.localizedMessage ?: context.getString(R.string.u13_failed)}
        }
        if(error!=null)ReimportTaskPage(onBack=onBack,enabled=false,onUpdate={}) {
            item {ClassyText(error.orEmpty());TextButton(onClick={attempt++}) {ClassyText(stringResource(R.string.update_retry))}}
        }
    } else ReimportReviewContent(data,onBack,onImported,repo,executeUpdate,warnings,droppedLines)
}

@Composable internal fun ReimportTaskPage(onBack: () -> Unit,enabled: Boolean,onUpdate: () -> Unit,busy: Boolean=false,
    snackbar: SnackbarHostState?=null,completed: Boolean=false,onCompleted: () -> Unit={},
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) = ImportTaskAppearance {
    val canvas = LocalDefaultUiPalette.current?.surfaces?.base ?: ClassyTheme.colors.page
    var open by remember {mutableStateOf(true)}
    val sourceView=LocalView.current
    val ownerWindow=remember(sourceView) {reimportOwnerWindow(sourceView)}
    DisposableEffect(ownerWindow) {
        val flag=android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        val hadFlag=ownerWindow?.attributes?.flags?.and(flag)==flag
        ownerWindow?.addFlags(flag)
        ownerWindow?.let {androidx.core.view.WindowCompat.getInsetsController(it,sourceView).hide(androidx.core.view.WindowInsetsCompat.Type.ime())}
        onDispose {if(!hadFlag)ownerWindow?.clearFlags(flag)}
    }
    LaunchedEffect(completed) {if(completed)open=false}
    fun back() {if(!busy)open=false}
    ClassyOverlayWindow(open,{back()},onClosed={if(completed)onCompleted() else onBack()}) {progress,opacity,reduced ->
        Box(Modifier.fillMaxSize().background(canvas).graphicsLayer {
            alpha=opacity.value;translationY=if(reduced)0f else (1f-progress.value)*ClassyU13Metrics.sheetEnterOffset.toPx()
        }.navigationBarsPadding(),contentAlignment=Alignment.TopCenter) {
            Box(Modifier.widthIn(max=720.dp).fillMaxSize()) {
                val top=WindowInsets.statusBars.asPaddingValues().calculateTopPadding()+ClassyU13Metrics.toolbar
                val list = androidx.compose.foundation.lazy.rememberLazyListState()
                LazyColumn(Modifier.fillMaxSize().testTag("reimport-list"),state=list,contentPadding=PaddingValues(start=16.dp,end=16.dp,top=top+16.dp,bottom=24.dp),
                    verticalArrangement=Arrangement.spacedBy(16.dp),content=content)
                ClassyPageHeader(stringResource(R.string.reimport_title),ClassyPageHeaderKind.Task,1f,onBack={back()},
                    canvasColor=canvas,scrolled={list.firstVisibleItemIndex>0 || list.firstVisibleItemScrollOffset>0},actions=listOf({
                    if(busy)CircularProgressIndicator(Modifier.size(24.dp),strokeWidth=2.dp)
                    else ClassyU13Button(stringResource(R.string.reimport_update),enabled=enabled,onClick=onUpdate)
                }))
                if(snackbar!=null)GlasenseSnackbarHost(snackbar,Modifier.align(Alignment.BottomCenter).padding(16.dp))
            }
        }
    }
}

private fun reimportOwnerWindow(view: android.view.View): android.view.Window? {
    val dialog=generateSequence(view) {it.parent as? android.view.View}.filterIsInstance<DialogWindowProvider>().firstOrNull()
    if(dialog!=null)return dialog.window
    var context=view.context
    while(context is android.content.ContextWrapper) {
        if(context is android.app.Activity)return context.window
        val next=context.baseContext;if(next===context)break;context=next
    }
    return null
}

@Composable private fun ReimportReviewContent(review: ReimportReview,onBack: () -> Unit,onImported: () -> Unit,
    repo: ScheduleRepository,executeUpdate: suspend (suspend () -> Long) -> Long,warnings: List<String>,droppedLines: List<String>) {
    val context=LocalContext.current;val scope=rememberCoroutineScope();val snack=remember {SnackbarHostState()}
    val diff=review.diff
    var chosen by rememberSaveable {mutableStateOf(ArrayList(diff.entries.filter {it.takeIncoming}.map {it.key}))}
    var routine by rememberSaveable {mutableStateOf(diff.takeRoutine)}
    var expanded by rememberSaveable {mutableStateOf(false)}
    var routineExpanded by rememberSaveable {mutableStateOf(false)}
    var busy by remember {mutableStateOf(false)}
    var completed by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf<String?>(null)}
    val choices=diff.entries.associate {it.key to (it.key in chosen)}
    val rows=selectedReimportRows(diff,choices,review.table.id)
    val projection=projectReimport(diff,rows,routine)
    val conflicts=reimportConflictCount(projection.courses,projection.timeJson)
    val routineChanges=routineChangeDescriptions(context,diff.currentTime,projectReimport(diff,rows,true).timeJson)
    fun update() {
        if(busy || !diff.hasChanges(choices,routine))return
        busy=true;error=null
        scope.launch {
            try {
                val before=UndoManager.peek()
                executeUpdate {applyReimport(context,repo,review,choices,routine)}
                ReimportFeedback.publish(context.getString(R.string.reimport_updated),before)
                completed=true
            } catch(e: CancellationException) {throw e}
            catch(e: Exception) {error=e.localizedMessage ?: context.getString(R.string.u13_failed)}
            finally {busy=false}
        }
    }
    LaunchedEffect(error) {error?.let {
        if(snack.showSnackbar(it,context.getString(R.string.update_retry),duration=SnackbarDuration.Indefinite)==SnackbarResult.ActionPerformed)update()
    }}
    ReimportTaskPage(onBack,diff.hasChanges(choices,routine)&&!busy,{update()},busy,snack,completed,onImported) {
        item {ClassyText(ReimportKind.entries.mapNotNull {kind ->diff.entries.count {it.kind==kind}.takeIf {it>0}?.let {
            context.getString(reimportCountResource(kind),it)
        }}.joinToString(" · "),modifier=Modifier.testTag("reimport-summary"))}
        if(diff.firstUpdate)item {ClassyText(stringResource(R.string.reimport_first_update),color=ClassyTheme.colors.contentSecondary)}
        if(droppedLines.isNotEmpty())item {SettingsGroupCard {Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            ClassyText(stringResource(R.string.import_dropped_title,droppedLines.size),color=ClassyTheme.colors.errorContent)
            ClassyText(stringResource(R.string.import_dropped_hint))
            droppedLines.forEach {ClassyText(it,color=ClassyTheme.colors.contentSecondary)}
        }}}
        if(warnings.isNotEmpty())item {Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {warnings.forEach {ClassyText(it,color=ClassyTheme.colors.contentSecondary)}}}
        listOf(ReimportKind.Changed,ReimportKind.Added,ReimportKind.Missing).forEach {kind ->
            val group=diff.entries.filter {it.kind==kind}
            if(group.isNotEmpty()) {
                item {ClassyText(stringResource(reimportGroupResource(kind)),style=ClassyType.headline)}
                items(group,key={it.key}) {entry ->
                    val selected=entry.key in chosen
                    ReimportCourseCard(entry,selected,!busy) {take ->
                        chosen=ArrayList(if(take)(chosen+entry.key).distinct() else chosen.filterNot {it==entry.key})
                    }
                }
            }
        }
        if(diff.routineChanged && routineChanges.isNotEmpty())item {SettingsGroupCard {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                ClassyText(stringResource(R.string.reimport_routine),style=ClassyType.headline)
                routineChanges.take(if(routineExpanded)Int.MAX_VALUE else 4).forEach {ReimportChangeLine(it)}
                if(routineChanges.size>4)TextButton(onClick={routineExpanded=!routineExpanded}) {
                    ClassyText(stringResource(if(routineExpanded)R.string.reimport_collapse else R.string.reimport_more))
                }
                if(review.table.periodTableId!=null)ClassyText(stringResource(R.string.reimport_unbind_routine),color=ClassyTheme.colors.contentSecondary)
            }
            SettingsRowDivider()
            ReimportChoice(routine,!busy,stringResource(R.string.reimport_use_school),stringResource(R.string.reimport_keep_mine)) {routine=it}
        }}
        val unchanged=diff.entries.filter {it.kind==ReimportKind.Unchanged}
        if(unchanged.isNotEmpty()) {
            item {TextButton(onClick={expanded=!expanded}) {ClassyText(stringResource(R.string.reimport_unchanged_count,unchanged.size)+(if(expanded)" ▾" else " ▸"))}}
            if(expanded)items(unchanged,key={it.key}) {entry ->SettingsGroupCard {Column(Modifier.padding(16.dp)) {
                ClassyText(entry.name)
                if(entry.userEdited)ClassyText(stringResource(if(entry.current.isEmpty())R.string.reimport_you_deleted else R.string.reimport_you_edited),color=ClassyTheme.colors.contentSecondary)
                ClassyText(reimportMeetingText(context,entry.current.ifEmpty {entry.incoming}),color=ClassyTheme.colors.contentSecondary)
            }}}
        }
        if(conflicts>0)item {ClassyText(stringResource(R.string.reimport_conflicts,conflicts),modifier=Modifier.testTag("reimport-conflicts"),color=ClassyTheme.colors.errorContent)}
    }
}

private fun reimportGroupResource(kind: ReimportKind)=when(kind) {
    ReimportKind.Changed->R.string.reimport_changed;ReimportKind.Added->R.string.reimport_added
    ReimportKind.Missing->R.string.reimport_missing;ReimportKind.Unchanged->R.string.reimport_unchanged
}
private fun reimportCountResource(kind: ReimportKind)=when(kind) {
    ReimportKind.Changed->R.string.reimport_changed_count;ReimportKind.Added->R.string.reimport_added_count
    ReimportKind.Missing->R.string.reimport_missing_count;ReimportKind.Unchanged->R.string.reimport_unchanged_count
}

@Composable private fun ReimportChoice(selected: Boolean,enabled: Boolean,yes: String,no: String,onSelect: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val selection = selectedSurfaceColors(LocalFieldHost.current ?: colors.surfaceContainer)
    Column(Modifier.fillMaxWidth().selectableGroup().testTag("reimport-choice")) {
        listOf(true to yes, false to no).forEachIndexed { index, (take, label) ->
            val chosen = selected == take
            if (index > 0) SettingsRowDivider()
            Row(
                Modifier.fillMaxWidth()
                    .background(if (chosen) selection.container else androidx.compose.ui.graphics.Color.Transparent)
                    .classyU13RowClick(enabled, Role.RadioButton, chosen) { if (!chosen) onSelect(take) }
                    .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlasenseRadio(chosen)
                ClassyText(label, color = if (chosen) selection.content else colors.onSurface)
            }
        }
    }
}

@Composable private fun ReimportCourseCard(entry: ReimportEntry,selected: Boolean,enabled: Boolean,onSelect: (Boolean) -> Unit) {
    val context=LocalContext.current;var expanded by rememberSaveable(entry.key) {mutableStateOf(false)}
    val yes=stringResource(if(entry.kind==ReimportKind.Missing)R.string.reimport_remove else R.string.reimport_use_school)
    val no=stringResource(if(entry.kind==ReimportKind.Missing)R.string.reimport_keep else R.string.reimport_keep_mine)
    val changes=changeDescriptions(context,entry.current,entry.incoming)
    SettingsGroupCard {
        Column(Modifier.fillMaxWidth().testTag("reimport-${entry.key}")) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ClassyText(entry.name,style=ClassyType.headline)
                if(entry.userEdited)ClassyText(stringResource(if(entry.current.isEmpty())R.string.reimport_you_deleted else R.string.reimport_you_edited),color=ClassyTheme.colors.contentSecondary)
                if(entry.kind==ReimportKind.Changed) {
                    changes.take(if(expanded)Int.MAX_VALUE else 4).forEach {ReimportChangeLine(it)}
                    if(changes.size>4)TextButton(onClick={expanded=!expanded}) {ClassyText(stringResource(if(expanded)R.string.reimport_collapse else R.string.reimport_more))}
                } else ClassyText(reimportMeetingText(context,entry.current.ifEmpty {entry.incoming}),color=ClassyTheme.colors.contentSecondary)
            }
            SettingsRowDivider()
            if(entry.kind==ReimportKind.Added) Row(Modifier.fillMaxWidth()
                .classyU13RowClick(enabled,Role.Checkbox,selected) {onSelect(!selected)}
                .heightIn(min=48.dp).padding(horizontal = 16.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Checkbox(selected,onCheckedChange=null,enabled=enabled);ClassyText(stringResource(R.string.reimport_include))
            } else ReimportChoice(selected,enabled,yes,no,onSelect)
        }
    }
}

internal fun reimportMeetingText(context: Context,rows: List<CourseEntity>): String=rows.map {c ->
    DateUtils.localizedDay(c.day,context)+" "+c.shortNodeString(context)+" · "+context.getString(R.string.reimport_weeks,c.startWeek,c.endWeek)+
        (if(c.type==1)" · "+context.getString(R.string.week_odd) else if(c.type==2)" · "+context.getString(R.string.week_even) else "")+
        listOf(c.room,c.teacher).filter {it.isNotBlank()}.takeIf {it.isNotEmpty()}?.joinToString(" · ",prefix=" · ").orEmpty()
}.distinct().joinToString("\n")

private data class ReimportChange(val label: String,val before: String,val after: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun ReimportChangeLine(change: ReimportChange) {
    if(change.label.isBlank())ClassyText(change.before,color=ClassyTheme.colors.contentSecondary)
    else FlowRow(Modifier.fillMaxWidth(),
        horizontalArrangement=Arrangement.spacedBy(4.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        ClassyText(change.label+"  "+change.before+" →",Modifier.alignByBaseline(),color=ClassyTheme.colors.contentSecondary)
        ClassyText(change.after,Modifier.alignByBaseline(),color=ClassyTheme.colors.contentSecondary)
    }
}
private fun routineChangeDescriptions(context: Context,before: String,after: String): List<ReimportChange> {
    val old=TimeTableUtils.parseTimeSlotRows(before).associateBy {it.node}
    val new=TimeTableUtils.parseTimeSlotRows(after).associateBy {it.node}
    fun clock(row: TimeTableUtils.TimeSlotRow?)=row?.let {it.start+"–"+it.end} ?: context.getString(R.string.reimport_none)
    return (old.keys+new.keys).sorted().mapNotNull {node ->
        val a=old[node];val b=new[node];if(a==b)null else {
            val label=when((b ?: a)?.edgeClass) {
                TimeTableUtils.EdgeClass.Before->context.getString(R.string.reimport_before_period)
                TimeTableUtils.EdgeClass.After->context.getString(R.string.reimport_after_period)
                else->context.getString(R.string.reimport_period_label,node)
            }
            ReimportChange(label,clock(a),clock(b))
        }
    }
}
private fun changeDescriptions(context: Context,current: List<CourseEntity>,incoming: List<CourseEntity>): List<ReimportChange> {
    fun values(rows: List<CourseEntity>,value: (CourseEntity)->String)=rows.map(value).distinct().sorted().joinToString(" / ").ifBlank {context.getString(R.string.reimport_none)}
    val fields=listOf<Pair<Int,(CourseEntity)->String>>(
        R.string.reimport_field_room to {it.room},R.string.reimport_field_teacher to {it.teacher},
        R.string.reimport_field_weeks to {context.getString(R.string.reimport_changed_weeks_value,it.startWeek,it.endWeek)+" / "+when(it.type) {1->context.getString(R.string.week_odd);2->context.getString(R.string.week_even);else->context.getString(R.string.week_every)}},
        R.string.reimport_field_time to {DateUtils.localizedDay(it.day,context)+" "+it.shortNodeString(context)},
        R.string.reimport_field_note to {it.note},R.string.reimport_field_alias to {it.alias},
        R.string.reimport_field_color to {if(it.colorMode!=com.imsx3d.classy.data.entity.CourseColorMode.AUTO &&
            com.imsx3d.classy.util.CourseColorUtil.hasCustomColorHex(it.color))context.getString(R.string.reimport_color_custom,it.color)
            else context.getString(R.string.reimport_color_auto)},R.string.reimport_field_credit to {it.credit.toString()})
    return fields.mapNotNull {(name,value) ->val a=values(current,value);val b=values(incoming,value)
        if(a==b)null else ReimportChange(context.getString(name),a,b)
    }.ifEmpty {
        val before=reimportMeetingText(context,current)
        val after=reimportMeetingText(context,incoming)
        if(before!=after)listOf(ReimportChange(context.getString(R.string.reimport_field_meetings),before,after))
        else listOf(ReimportChange("",context.getString(R.string.reimport_arrangement_changed),""))
    }
}
