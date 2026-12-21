package com.imsx3d.classy.ui.screen.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.theme.DefaultUiPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun StudioRecoveryScreen(app: SleepyApp) {
    val scope = rememberCoroutineScope()
    val failure by app.studioRecovery.failure.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var readOnly by remember { mutableStateOf(false) }
    if (readOnly) {
        StudioFaultTimetable(app, onBack = { readOnly = false })
        return
    }
    fun recover(cancel: Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            failed = runCatching { withContext(Dispatchers.IO) { app.retryStudioRecovery(cancel) } }.isFailure
            busy = false
        }
    }
    val palette = DefaultUiPalette.create(com.nevoit.glasense.theme.GlasenseTheme.darkTheme)
    Column(Modifier.fillMaxSize().background(palette.surfaces.base).safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.studio_recovery_title), style = ClassyType.headline, color = palette.text)
        Text(stringResource(R.string.studio_recovery_body), color = palette.text)
        if (failure == StudioRecoveryFailure.UntrustedRecord)
            Text(stringResource(R.string.studio_recovery_untrusted), color = palette.text)
        else if (failed) Text(stringResource(R.string.studio_recovery_failed), color = palette.text)
        if (busy) CircularProgressIndicator()
        Button(onClick = { recover(false) }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.studio_retry))
        }
        TextButton(onClick = { recover(true) }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.studio_cancel_completion))
        }
        TextButton(onClick = { readOnly = true }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.studio_fault_view))
        }
    }
}

@Composable
private fun StudioFaultTimetable(app: SleepyApp, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = DefaultUiPalette.create(com.nevoit.glasense.theme.GlasenseTheme.darkTheme)
    var snapshot by remember { mutableStateOf<Pair<List<TimeTableEntity>, List<CourseEntity>>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(retry) {
        failed = false
        try { snapshot = withContext(Dispatchers.IO) { app.repository.studioFailureSnapshot() } }
        catch (_: Exception) { failed = true }
    }
    LazyColumn(Modifier.fillMaxSize().background(palette.surfaces.base).safeDrawingPadding(),
        contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.studio_fault_back), color = palette.text)
            }
            Text(stringResource(R.string.studio_fault_title), style = ClassyType.headline, color = palette.text)
            Text(stringResource(R.string.studio_fault_body), color = palette.text)
        }
        if (failed) item {
            Text(stringResource(R.string.studio_fault_load_failed), color = palette.text)
            TextButton(onClick = { retry++ }) { Text(stringResource(R.string.studio_retry), color = palette.text) }
        }
        else if (snapshot == null) item { CircularProgressIndicator() }
        snapshot?.let { (tables, courses) ->
            tables.forEach { table ->
                item(key = "table-${table.id}") { Text(table.name, style = ClassyType.headline, color = palette.text) }
                val rows = courses.filter { it.tableId == table.id }.sortedWith(
                    compareBy<CourseEntity> { it.day }.thenBy { it.startNode }.thenBy { it.id })
                if (rows.isEmpty()) item(key = "empty-${table.id}") {
                    Text(stringResource(R.string.studio_fault_empty), color = palette.text)
                }
                items(rows, key = { it.id }) { row ->
                    Column(Modifier.fillMaxWidth().background(palette.surfaces.card).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(row.courseName, style = ClassyType.headline, color = palette.text)
                        Text(stringResource(R.string.studio_fault_course_time, row.day, row.nodeString(context),
                            row.startWeek, row.endWeek), color = palette.text)
                        listOf(row.room, row.teacher).filter(String::isNotBlank).forEach { value ->
                            Text(value, color = palette.text)
                        }
                    }
                }
            }
            if (tables.isEmpty()) item { Text(stringResource(R.string.studio_fault_empty), color = palette.text) }
        }
    }
}
