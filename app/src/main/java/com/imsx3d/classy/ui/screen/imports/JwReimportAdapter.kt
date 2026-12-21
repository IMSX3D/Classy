package com.imsx3d.classy.ui.screen.imports

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.data.repository.ScheduleRepository

@Composable
fun JwReimportDestination(courses: List<CourseEntity>,schoolTimeJson: String,nodesPerDay: Int,
    targetTable: TimeTableEntity?,onBack: () -> Unit,onNewRequested: () -> Unit,onImported: () -> Unit,
    repo: ScheduleRepository=SleepyApp.get().repository,warnings: List<String> = emptyList()) {
    val context=LocalContext.current
    var update by rememberSaveable {mutableStateOf(false)}
    val process by rememberSaveable {mutableIntStateOf(android.os.Process.myPid())}
    LaunchedEffect(Unit) {
        startLastImportTracking(context,repo)
        if(process!=android.os.Process.myPid())onBack()
    }
    if(targetTable==null)LaunchedEffect(Unit) {onNewRequested()}
    else if(update)ReimportTask(targetTable.id,LastImport(courses,schoolTimeJson,nodesPerDay),
        onBack={update=false},onImported=onImported,repo=repo,warnings=warnings)
    else ReimportDestination(targetTable.name,onBack,onNewRequested,{update=true})
}

suspend fun commitJwImportWithBaseline(context: Context,courses: List<CourseEntity>,schoolTimeJson: String,nodesPerDay: Int,
    repo: ScheduleRepository=SleepyApp.get().repository,write: suspend () -> Long): Long {
    startLastImportTracking(context,repo)
    val before=com.imsx3d.classy.data.undo.UndoManager.peek()
    val id=LastImportCoordinator.commit(context,repo,null,LastImport(courses,schoolTimeJson,nodesPerDay),write)
    ReimportFeedback.publish(context.getString(com.imsx3d.classy.R.string.reimport_imported_new),before)
    return id
}
