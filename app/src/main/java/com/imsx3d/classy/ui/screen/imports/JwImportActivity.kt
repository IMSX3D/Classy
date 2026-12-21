package com.imsx3d.classy.ui.screen.imports

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.imsx3d.classy.ui.nav.layerPageTransform
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.SmartPeriodConfig
import com.imsx3d.classy.data.jw.JwCourse
import com.imsx3d.classy.data.jw.JwImportDraftPhase
import com.imsx3d.classy.data.jw.JwImportDraftPeriod
import com.imsx3d.classy.data.jw.JwImportDraftSnapshot
import com.imsx3d.classy.data.jw.JwImportDraftCodec
import com.imsx3d.classy.data.jw.JwImportViewModel
import com.imsx3d.classy.data.jw.JwParseDiagnostics
import com.imsx3d.classy.data.jw.JwProtocol
import com.imsx3d.classy.data.jw.JwCellGridParser
import com.imsx3d.classy.data.jw.JwSchoolInfo
import com.imsx3d.classy.data.jw.UcasDetailFetch
import com.imsx3d.classy.data.parser.ScheduleParser
import com.imsx3d.classy.ui.component.DatePickerField
import com.imsx3d.classy.ui.component.DialogActionButtons
import com.imsx3d.classy.ui.component.PeriodTableOption as TimeSlotEditorPeriodTableOption
import com.imsx3d.classy.ui.component.TimeSlotEditor
import com.imsx3d.classy.ui.component.resolveAutoPeriodConfig
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import android.webkit.WebView
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.LocaleHelper
import com.imsx3d.classy.util.TimeTableUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.rememberCoroutineScope
import com.imsx3d.classy.R
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import com.imsx3d.classy.ui.component.GlasenseSnackbarHost

class JwImportActivity : ComponentActivity() {

    companion object {
        const val EXTRA_REFRESH_TABLE_ID = "extra_refresh_table_id"
        const val EXTRA_DRAFT_ID = "extra_import_draft_id"
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapDefault(newBase))
    }

    // Read resources in onCreate after attachBaseContext, and track uiMode because this activity handles it without recreation.
    private val uiNightModeState: androidx.compose.runtime.MutableState<Int> =
        androidx.compose.runtime.mutableStateOf(Configuration.UI_MODE_NIGHT_UNDEFINED)

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        uiNightModeState.value = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.imsx3d.classy.ui.nav.TaskActivityTransitions.install(this)
        uiNightModeState.value =
            resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        enableEdgeToEdge()
        setContent {
            val systemDark = uiNightModeState.value == Configuration.UI_MODE_NIGHT_YES
            val dark = remember(systemDark) {
                AppPrefs.isDarkMode(this@JwImportActivity, systemDark)
            }
            val themeKey by AppPrefs.themeKeyFlow(this@JwImportActivity)
                .collectAsState(initial = AppPrefs.getThemeKey(this@JwImportActivity))
            SleepyThemeProvider(darkTheme = dark, themeKey = themeKey) {
                val defaultUiPalette = com.imsx3d.classy.ui.theme.rememberDefaultUiPalette()
                val parentScheme = androidx.compose.material3.MaterialTheme.colorScheme
                androidx.compose.material3.MaterialTheme(
                    colorScheme = defaultUiPalette?.settingsScheme(parentScheme) ?: parentScheme
                ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.imsx3d.classy.ui.theme.LocalDefaultUiPalette provides defaultUiPalette
                ) {
                val haptics = com.imsx3d.classy.ui.classy.rememberClassyHaptics()
                val jwViewModel: JwImportViewModel = viewModel()
                val scheduleViewModel: ScheduleViewModel = viewModel()
                val allPeriodTables by scheduleViewModel.allPeriodTables.collectAsState(initial = emptyList())
                val scope = rememberCoroutineScope()
                val draftRepository = SleepyApp.get().importDraftRepository
                val incomingDraftId = intent.getStringExtra(EXTRA_DRAFT_ID)
                var refreshTableId by rememberSaveable { mutableStateOf(intent.getLongExtra(EXTRA_REFRESH_TABLE_ID, 0L).takeIf { it > 0 }) }
                // Resolve the destination first to avoid briefly showing the wrong page for a restored draft or linked refresh.
                var initialDestinationReady by remember { mutableStateOf(incomingDraftId == null && refreshTableId == null) }
                val saveableStateHolder: SaveableStateHolder = rememberSaveableStateHolder()

                var selectedSchool by remember { mutableStateOf<JwSchoolInfo?>(null) }
                var stage by remember { mutableStateOf<Stage>(Stage.SelectSchool) }
                var errorMsg by remember { mutableStateOf<String?>(null) }
                val importActions = remember { com.imsx3d.classy.ui.component.EditorActionState(getString(R.string.editor_action_failed)) }
                var statusMsg by remember { mutableStateOf<String?>(null) }
                val statusSnackbarHostState = remember { SnackbarHostState() }
                var lastCaptureResult by remember { mutableStateOf<FrameCaptureResult?>(null) }
                var webViewForDump by remember { mutableStateOf<WebView?>(null) }
                var dumpProgress by remember { mutableStateOf<DiagDumpProgress?>(null) }
                LaunchedEffect(stage) { errorMsg = null }
                var importFinished by remember { mutableStateOf(false) }
                var exitDraftState by remember { mutableStateOf(ExitDraftState()) }
                var parsedCourses by remember { mutableStateOf<List<JwCourse>>(emptyList()) }
                var parsedSchool by remember { mutableStateOf<JwSchoolInfo?>(null) }
                var draftId by remember { mutableStateOf(incomingDraftId) }
                var configStartDate by remember { mutableStateOf("") }
                var configTimeJson by remember { mutableStateOf("") }
                var configRows by remember { mutableStateOf(emptyList<TimeTableUtils.TimeSlotRow>()) }
                var configSmartConfig by remember {
                    mutableStateOf(
                        TimeTableUtils.inferSmartPeriodConfig(configRows) ?: SmartPeriodConfig()
                    )
                }
                var configBindPeriodTableId by remember { mutableStateOf<Long?>(null) }
                // Keying this state by school would discard the restored custom name.
                var configTableName by remember { mutableStateOf("") }

                fun currentDraftSnapshot(): JwImportDraftSnapshot? {
                    val school = parsedSchool ?: selectedSchool ?: return null
                    if (parsedCourses.isEmpty()) return JwImportDraftSnapshot(
                        school = school, courses = emptyList(), periods = emptyList(),
                        phase = JwImportDraftPhase.WEBVIEW_LOGIN,
                        refreshTableId = refreshTableId,
                    )
                    return JwImportDraftSnapshot(
                        school = school,
                        courses = parsedCourses,
                        periods = configRows.map { JwImportDraftPeriod(it.node, it.start, it.end) },
                        termStartDate = configStartDate,
                        tableName = configTableName,
                        smartConfigJson = Json.encodeToString(configSmartConfig),
                        selectedPeriodTableId = configBindPeriodTableId,
                        refreshTableId = refreshTableId,
                    )
                }

                fun checkpointDraft() {
                    val id = draftId ?: return
                    val snapshot = currentDraftSnapshot() ?: return
                    scope.launch { draftRepository.update(id, snapshot) }
                }

                fun requestExit() {
                    if (importActions.busy || importFinished) return
                    val result = reduceExitDraftState(exitDraftState.copy(activeImport = parsedCourses.isNotEmpty()), ExitDraftEvent.RequestExit)
                    exitDraftState = result.state
                    if (result.outcome == ExitDraftOutcome.FinishDirectly) finish()
                }
                fun exportDiagnosticDump(school: JwSchoolInfo?, ready: kotlinx.coroutines.CompletableDeferred<ByteArray?>) {
                    val result = lastCaptureResult ?: run {
                        statusMsg = getString(R.string.jw_diag_export_failed, getString(R.string.jw_diag_no_capture))
                        ready.complete(null)
                        return
                    }
                    var stepsDone = 0
                    val exportSession = System.nanoTime()
                    fun logExport(result: String, code: Int) {
                        com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.IMPORT,
                            com.imsx3d.classy.diagnostics.DiagnosticField.STEP to "export",
                            com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to result,
                            com.imsx3d.classy.diagnostics.DiagnosticField.CODE to code,
                            com.imsx3d.classy.diagnostics.DiagnosticField.SESSION to exportSession)
                    }
                    fun entering(stage: DumpStage) {
                        dumpProgress = DiagDumpProgress(stage, stepsDone)
                        logExport("start",stage.ordinal)
                    }
                    fun leaveStage() { logExport("finish",dumpProgress?.stage?.ordinal ?: stepsDone);stepsDone++ }
                    entering(DumpStage.DomInventory)
                    val wv = webViewForDump
                    val ctx = this
                    scope.launch {
                        try {
                        suspend fun evalJs(js: String): String? = wv?.let { webView ->
                            withContext(Dispatchers.Main) {
                                withTimeoutOrNull(5_000L) { suspendCancellableCoroutine { cont ->
                                    webView.evaluateJavascript(js) { raw ->
                                        if (cont.isActive) cont.resumeWith(
                                            Result.success(
                                                if (raw.isNullOrEmpty() || raw == "null") null
                                                else runCatching {
                                                    org.json.JSONTokener(raw).nextValue().toString()
                                                }.getOrNull()
                                            )
                                        )
                                    }
                                } }
                            }
                        }
                        val inventoryJson = evalJs(DOM_INVENTORY_JS)
                        leaveStage()
                        entering(DumpStage.Storage)
                        val storageJson = evalJs(STORAGE_JS)
                        leaveStage()
                        entering(DumpStage.Links)
                        val linksJson = evalJs(LINKS_JS)
                        leaveStage()
                        entering(DumpStage.NetworkSnapshot)
                        val networkLiveSnapshot = wv?.let { webView ->
                            withContext(Dispatchers.Main) {
                                suspendCancellableCoroutine { cont ->
                                    webView.evaluateJavascript(DIAGNOSTIC_NETWORK_SNAPSHOT_JS) { raw ->
                                        if (cont.isActive) cont.resumeWith(Result.success(raw))
                                    }
                                }
                            }
                        }
                        leaveStage()
                        entering(DumpStage.NetworkReplay)
                        val networkReplayJson = wv?.let { webView ->
                            withContext(Dispatchers.Main) {
                                withTimeoutOrNull(30_000L) {
                                    suspendCancellableCoroutine { cont ->
                                        val bridge = DiagnosticReplayBridge { json ->
                                            webView.removeJavascriptInterface("__sleepyDiagBridge")
                                            if (cont.isActive) cont.resumeWith(Result.success(json))
                                        }
                                        webView.addJavascriptInterface(bridge, "__sleepyDiagBridge")
                                        webView.evaluateJavascript(DIAGNOSTIC_NETWORK_EXPORT_JS, null)
                                        // Cancellation may run off the main thread, while WebView cleanup must run on it.
                                        cont.invokeOnCancellation {
                                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                runCatching { webView.removeJavascriptInterface("__sleepyDiagBridge") }
                                            }
                                        }
                                    }
                                }.also { webView.removeJavascriptInterface("__sleepyDiagBridge") }
                            }
                        }
                        leaveStage()
                        entering(DumpStage.ResourceReplay)
                        // evaluateJavascript does not await Promises, so resource replay returns through a one-shot bridge.
                        val resourceReplayJson = wv?.let { webView ->
                            withContext(Dispatchers.Main) {
                                // The JS deadline cannot respond when the injected interface is unavailable.
                                withTimeoutOrNull(16_000L) {
                                    suspendCancellableCoroutine { cont ->
                                        val bridge = DiagnosticReplayBridge { json ->
                                            webView.removeJavascriptInterface("__sleepyDiagBridge")
                                            if (cont.isActive) cont.resumeWith(Result.success(json))
                                        }
                                        webView.addJavascriptInterface(bridge, "__sleepyDiagBridge")
                                        webView.evaluateJavascript(RESOURCE_REPLAY_JS, null)
                                        // Cancellation may run off the main thread, while WebView cleanup must run on it.
                                        cont.invokeOnCancellation {
                                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                runCatching { webView.removeJavascriptInterface("__sleepyDiagBridge") }
                                            }
                                        }
                                    }
                                }.also {
                                    webView.removeJavascriptInterface("__sleepyDiagBridge")
                                }
                            }
                        }
                        leaveStage()
                        entering(DumpStage.Cookies)
                        val cookiesFull: String? = wv?.let { webView ->
                            withContext(Dispatchers.Main) {
                                runCatching {
                                    android.webkit.CookieManager.getInstance()
                                        .getCookie(webView.url)?.takeIf { it.isNotEmpty() }
                                }.getOrNull()
                            }
                        }
                        leaveStage()
                        entering(DumpStage.ZipAssembly)
                        try {
                            val bytes = withContext(Dispatchers.IO) {
                                if (school == null) null else JwCaptureDump.buildZip(
                                    ctx, school, result, inventoryJson,
                                    cookiesFull, storageJson, linksJson, resourceReplayJson,
                                    networkReplayJson ?: networkLiveSnapshot
                                )
                            }
                            leaveStage()
                            entering(DumpStage.SaveShare)
                            ready.complete(bytes)
                            logExport(if(bytes==null) "failure" else "success",DumpStage.SaveShare.ordinal)
                        } catch (e: Exception) {
                            logExport(if(e is kotlinx.coroutines.CancellationException) "cancel" else "failure",stepsDone)
                            ready.completeExceptionally(e)
                        } finally { dumpProgress = null }

                        } catch (e: Exception) {
                            logExport(if(e is kotlinx.coroutines.CancellationException) "cancel" else "failure",stepsDone)
                            ready.completeExceptionally(e)
                            dumpProgress = null
                            if (e is kotlinx.coroutines.CancellationException) throw e
                        }
                    }
                }
                // Keep the confirmation composed until storage completes so failures can retry with the same draft.
                suspend fun commitExitChoice(choice: ExitDraftChoice) {
                    when (choice) {
                        ExitDraftChoice.KeepDraft -> currentDraftSnapshot()?.let { snapshot ->
                            val id = draftId
                            if (id == null) draftId = draftRepository.save(snapshot, sourceType = "jw", sourceUrl = snapshot.school.url)
                            else draftRepository.update(id, snapshot)
                        }
                        ExitDraftChoice.DeleteDraft -> draftId?.let { draftRepository.delete(it) }
                        ExitDraftChoice.Continue -> Unit
                    }
                }
                BackHandler(enabled = exitDraftState.activeImport && stage is Stage.SelectSchool) {
                    requestExit()
                }

                LaunchedEffect(Unit) {
                    try {
                    if (incomingDraftId == null && refreshTableId != null && selectedSchool == null) {
                        val table = SleepyApp.get().repository.getTable(refreshTableId!!)
                        val school = table?.jwSourceJson?.let(com.imsx3d.classy.data.jw.JwRefresh::decode)?.school
                        if (school != null && school.hasUrl) {
                            selectedSchool = school
                            exitDraftState = exitDraftState.copy(activeImport = true)
                            stage = Stage.WebViewLogin
                        }
                    }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { errorMsg = getString(R.string.jw_refresh_failed) }
                    finally { if (incomingDraftId == null) initialDestinationReady = true }
                }
                LaunchedEffect(incomingDraftId) {
                    val id = incomingDraftId ?: return@LaunchedEffect
                    try {
                    val snapshot = withContext(Dispatchers.IO) { draftRepository.get(id) }
                    if (snapshot == null) {
                        errorMsg = getString(R.string.import_drafts_empty)
                        return@LaunchedEffect
                    }
                    refreshTableId = snapshot.refreshTableId
                    draftId = id
                    parsedSchool = snapshot.school
                    selectedSchool = snapshot.school
                    if (snapshot.phase == JwImportDraftPhase.WEBVIEW_LOGIN) {
                        exitDraftState = exitDraftState.copy(activeImport = true)
                        stage = Stage.WebViewLogin
                        return@LaunchedEffect
                    }
                    parsedCourses = snapshot.courses
                    configStartDate = snapshot.termStartDate
                    configTableName = snapshot.tableName.ifBlank {
                        getString(R.string.jw_import_title, snapshot.school.name)
                    }
                    configRows = snapshot.periods.map {
                        TimeTableUtils.TimeSlotRow(it.node, it.start, it.end)
                    }
                    configTimeJson = TimeTableUtils.buildTimeJsonFromRows(configRows)
                    val restoredStored = snapshot.smartConfigJson.takeIf { it.isNotBlank() }
                        ?.let { runCatching { Json.decodeFromString<SmartPeriodConfig>(it) }.getOrNull() }
                    configSmartConfig = resolveAutoPeriodConfig(
                        configRows, restoredStored
                    ) ?: SmartPeriodConfig(
                        totalPeriods = configRows.size.coerceAtLeast(1),
                        startTime = configRows.firstOrNull()?.start?.takeIf { it.isNotBlank() } ?: "08:00"
                    )
                    configBindPeriodTableId = snapshot.selectedPeriodTableId
                    exitDraftState = exitDraftState.copy(activeImport = true)
                    stage = Stage.ConfigureConfirm
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { errorMsg = getString(R.string.editor_action_failed) }
                    finally { initialDestinationReady = true }
                }

                val pageDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
                val pageMotionEnabled = !com.imsx3d.classy.ui.classy.glass.rememberSystemReducedMotion()
                LaunchedEffect(importFinished) { if (importFinished) finish() }
                // Keep the committed form composed during closing until the activity finishes.
                if (!initialDestinationReady) {
                    androidx.compose.material3.Surface(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            androidx.compose.material3.CircularProgressIndicator()
                        }
                    }
                } else androidx.compose.animation.AnimatedContent(
                    targetState = stage,
                    transitionSpec = {
                        layerPageTransform(
                            entering = targetState.depth > initialState.depth,
                            logicalEndSign = pageDirection,
                            motionEnabled = pageMotionEnabled,
                        )
                    },
                    label = "jw-import-stage"
                ) { visibleStage ->
                com.imsx3d.classy.ui.nav.TransitionPage(MaterialTheme.colorScheme.background) {
                when {
                    visibleStage is Stage.ConfigureConfirm && refreshTableId != null && parsedCourses.isNotEmpty() && parsedSchool != null -> {
                        JwRefreshReviewPage(
                            tableId = refreshTableId!!,
                            school = parsedSchool!!,
                            incoming = jwViewModel.toCourseEntities(parsedCourses, refreshTableId!!, "#FF6750A4"),
                            onBack = { requestExit() },
                            onFinished = {
                                draftId?.let { id -> kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                                    runCatching { draftRepository.delete(id) }
                                } }
                                importFinished = true
                                exitDraftState = exitDraftState.copy(activeImport = false)
                            }
                        )
                    }
                    visibleStage is Stage.ConfigureConfirm && parsedCourses.isNotEmpty() -> {
                        val school = parsedSchool
                        if (school == null) {
                            stage = Stage.WebViewLogin
                            parsedCourses = emptyList()
                        } else saveableStateHolder.SaveableStateProvider("ConfigureConfirm") {
                        val colors = MaterialTheme.colorScheme
                        var confirmError by remember { mutableStateOf<String?>(null) }
                        com.imsx3d.classy.ui.component.ImportReviewPage(
                            useWindow = false,
                            busy = importActions.busy || importFinished,
                            onDismissRequest = { requestExit() },
                            title = {
                                Column {
                                    Text(getString(R.string.jw_config_title), color = colors.onSurface)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = pluralStringResource(R.plurals.import_course_count, parsedCourses.size, parsedCourses.size),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            },
                            text = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        ,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    DatePickerField(
                                        value = configStartDate,
                                        enabled = !importActions.busy && !importFinished,
                                        onValueChange = { configStartDate = it; checkpointDraft() },
                                        label = getString(R.string.import_week_start),
                                        modifier = Modifier.fillMaxWidth(),
                                        isError = confirmError != null && (configStartDate.isBlank() ||
                                            !Regex("""^\d{4}-\d{2}-\d{2}$""").matches(configStartDate))
                                    )
                                    TextField(
                                        value = configTableName,
                                        enabled = !importActions.busy && !importFinished,
                                        onValueChange = { configTableName = it; checkpointDraft() },
                                        label = { Text(getString(R.string.jw_table_name_label)) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = SleepyTheme.fieldShape,
                                        colors = SleepyTheme.fieldColors()
                                    )
                                    com.imsx3d.classy.ui.component.ImportRoutineField(
                                        rows = configRows,
                                        enabled = !importActions.busy && !importFinished,
                                        onRowsChange = { newRows ->
                                            configRows = newRows
                                            confirmError = null
                                            configTimeJson = TimeTableUtils.buildTimeJsonFromRows(newRows)
                                            checkpointDraft()
                                        },
                                        smartConfig = configSmartConfig,
                                        onSmartConfigChange = { configSmartConfig = it; checkpointDraft() },
                                        periodTableOptions = buildList {
                                            if (configRows.isNotEmpty()) {
                                                add(TimeSlotEditorPeriodTableOption(
                                                    -1L,
                                                    configTableName.ifBlank { getString(R.string.jw_import_title, school.name) },
                                                    configRows.size
                                                ))
                                            }
                                            addAll(allPeriodTables.map {
                                                TimeSlotEditorPeriodTableOption(it.id, it.name, it.nodesPerDay)
                                            })
                                        },
                                        selectedPeriodTableId = configBindPeriodTableId,
                                        onSelectPeriodTable = { configBindPeriodTableId = it; confirmError = null; checkpointDraft() }
                                    )
                                }
                            },
                            confirmButton = {
                                com.imsx3d.classy.ui.component.DialogActionButtons(
                                        confirmEnabled = !importActions.busy && !importFinished,
                                        dismissEnabled = !importActions.busy && !importFinished,
                                        confirmText = getString(R.string.jw_config_confirm),
                                        onConfirm = {
                                        if (importActions.busy || importFinished) return@DialogActionButtons
                                        if (configStartDate.isBlank() || !Regex("""^\d{4}-\d{2}-\d{2}$""").matches(configStartDate)) {
                                            confirmError = getString(R.string.start_date_format)
                                            return@DialogActionButtons
                                        }
                                        val effectiveRows = TimeTableUtils.effectiveRowsForConfirm(
                                            manualRows = configRows,
                                            bindId = configBindPeriodTableId,
                                            tables = allPeriodTables.map { it.id to it.timeJson }
                                        )
                                        val emptyRows = effectiveRows.filter { it.start.isBlank() || it.end.isBlank() }
                                        if (emptyRows.isNotEmpty()) {
                                            confirmError = getString(R.string.slot_time_required, emptyRows.first().node)
                                            return@DialogActionButtons
                                        }
                                        val invalidRows = effectiveRows.filter {
                                            !Regex("""^\d{2}:\d{2}$""").matches(it.start) || !Regex("""^\d{2}:\d{2}$""").matches(it.end) || it.start >= it.end
                                        }
                                        if (invalidRows.isNotEmpty()) {
                                            confirmError = getString(R.string.slot_time_invalid, invalidRows.first().node)
                                            return@DialogActionButtons
                                        }
                                        confirmError = null
                                        configTimeJson = TimeTableUtils.buildTimeJsonFromRows(effectiveRows)
                                        statusMsg = getString(R.string.import_parsing)
                                        importActions.launch(scope) {
                                            try {
                                                val maxNode = effectiveRows.maxOfOrNull { it.node } ?: 0
                                                val autoPeriodEntity =
                                                    if (configBindPeriodTableId == -1L && effectiveRows.isNotEmpty()) {
                                                        com.imsx3d.classy.data.entity.PeriodTableEntity(
                                                            name = configTableName.ifBlank {
                                                                getString(R.string.jw_import_title, school.name)
                                                            },
                                                            nodesPerDay = effectiveRows.size,
                                                            timeJson = configTimeJson
                                                        )
                                                    } else null
                                                val tableId = jwViewModel.importAsNewTable(
                                                    courses = parsedCourses,
                                                    tableName = configTableName.ifBlank {
                                                        getString(R.string.jw_import_title, school.name)
                                                    },
                                                    startDate = configStartDate,
                                                    timeJson = configTimeJson,
                                                    nodesPerDay = maxNode,
                                                    smartConfigJson = Json.encodeToString(configSmartConfig),
                                                    periodTable = autoPeriodEntity,
                                                    boundPeriodTableId = configBindPeriodTableId?.takeIf { it > 0 },
                                                    sourceSchool = school
                                                )
                                                Log.d("JwImport", "importAsNewTable tableId=$tableId courses=${parsedCourses.size}")
                                                statusMsg = resources.getQuantityString(R.plurals.jw_import_success, parsedCourses.size, parsedCourses.size)
                                                haptics.emit(com.imsx3d.classy.ui.classy.ClassyHaptic.Success)
                                                importFinished = true
                                                exitDraftState = exitDraftState.copy(activeImport = false)
                                                val completedDraftId = draftId
                                                if (completedDraftId != null) kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                                                    try { draftRepository.delete(completedDraftId) }
                                                    catch (_: Exception) { /* Committed import remains successful. */ }
                                                }
                                            } catch (e: kotlinx.coroutines.CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                Log.e("JwImport", "import failed", e)
                                                haptics.emit(com.imsx3d.classy.ui.classy.ClassyHaptic.Failure)
                                                confirmError = getString(R.string.editor_action_failed)
                                                statusMsg = null
                                            }
                                        }
                                        },
                                        dismissText = getString(R.string.back),
                                        onDismiss = { requestExit() }
                                    )
},
error = confirmError ?: importActions.error
                        )
                        }
                    }

                    visibleStage is Stage.SelectSchool -> {
                        saveableStateHolder.SaveableStateProvider("SelectSchool") {
                            SchoolSelectScreen(
                                customEntryName = getString(R.string.school_custom_entry),
                                onSchoolSelected = { school ->
                                    if (school.url.isBlank()) {
                                        errorMsg = getString(R.string.jw_no_url)
                                        return@SchoolSelectScreen
                                    }
                                    com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.IMPORT,
                                        com.imsx3d.classy.diagnostics.DiagnosticField.STEP to "start",
                                        com.imsx3d.classy.diagnostics.DiagnosticField.SCHOOL to (school.catalogNumber ?: "custom"))
                                    selectedSchool = school
                                    exitDraftState = exitDraftState.copy(activeImport = true)
                                    stage = Stage.WebViewLogin
                                },
                                onBack = { requestExit() }
                            )
                        }
                    }

                    visibleStage is Stage.WebViewLogin -> {
                        val school = selectedSchool
                        if (school == null) {
                            stage = Stage.SelectSchool
                        } else saveableStateHolder.SaveableStateProvider("WebViewLogin") {
                            JwWebViewLoginScreen(
                                school = school,
                                onHtmlCaptured = { html, sch, periods, termStartDate ->
                                    val rawType = sch.type
                                    val effectiveType = rawType?.takeIf { it.isNotBlank() }
                                        ?: jwViewModel.detectProtocol(html, sch.url.ifBlank { null })
                                    Log.d("JwImport", "onHtmlCaptured htmlLen=${html.length} rawType=$rawType effectiveType=$effectiveType periods=${periods.size} termStartDate=$termStartDate")
                                    statusMsg = getString(R.string.import_parsing)
                                    scope.launch {
                                        try {
                                            val htmlForParse = if (effectiveType == JwProtocol.TYPE_UCAS) {
                                                runCatching { UcasDetailFetch.enrich(html) }.getOrDefault(html)
                                            } else html
                                            val courses = jwViewModel.parseHtml(htmlForParse, effectiveType ?: "", sch)
                                            Log.d("JwImport", "parseHtml returned ${courses.size} courses")
                                            if (courses.isEmpty()) {
                                                val diag = try {
                                                    JwParseDiagnostics.classify(
                                                        html = html, url = "", school = sch,
                                                        parsersAttempted = jwViewModel.lastDiagAttempts
                                                    )
                                                } catch (e: Exception) { null }
                                                errorMsg = if (diag != null) {
                                                    DiagMapper.mapImpl(diag, sch, this@JwImportActivity)
                                                } else {
                                                    getString(R.string.jw_err_empty_semester)
                                                }
                                                statusMsg = null
                                                return@launch
                                            }
                                            parsedCourses = courses
                                            parsedSchool = sch
                                            configTableName = getString(R.string.jw_import_title, sch.name)
                                            exitDraftState = exitDraftState.copy(activeImport = true)
                                            val maxNode = courses.maxOf { maxOf(it.startNode, it.endNode) }
                                            val clocks = if (effectiveType == JwProtocol.TYPE_CELL_GRID) {
                                                withContext(Dispatchers.Default) { JwCellGridParser.periods(htmlForParse) } + periods
                                            } else periods
                                            val newRows = TimeTableUtils.importedPeriodRows(maxNode, clocks)
                                            configRows = newRows
                                            configStartDate = termStartDate
                                            configTimeJson = ""
                                            val inferredSmartConfig =
                                                TimeTableUtils.inferSmartPeriodConfig(newRows)
                                                    ?: SmartPeriodConfig(
                                                        totalPeriods = newRows.size.coerceAtLeast(1),
                                                        startTime = newRows.firstOrNull()?.start?.takeIf { it.isNotBlank() } ?: "08:00"
                                                    )
                                            configSmartConfig = inferredSmartConfig
                                            val snapshot = JwImportDraftSnapshot(
                                                school = sch,
                                                courses = courses,
                                                periods = newRows.map { JwImportDraftPeriod(it.node, it.start, it.end) },
                                                termStartDate = termStartDate,
                                                tableName = getString(R.string.jw_import_title, sch.name),
                                                smartConfigJson = Json.encodeToString(inferredSmartConfig),
                                                refreshTableId = refreshTableId,
                                            )
                                            draftId = withContext(Dispatchers.IO) {
                                                val existingId = draftId
                                                if (existingId != null) {
                                                    draftRepository.update(existingId, snapshot)
                                                    existingId
                                                } else draftRepository.save(snapshot, sourceType = "jw", sourceUrl = sch.url)
                                            }
                                            stage = Stage.ConfigureConfirm
                                            configBindPeriodTableId = -1L
                                            statusMsg = null
                                        } catch (e: kotlinx.coroutines.CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            Log.e("JwImport", "parseHtml failed", e)
                                            haptics.emit(com.imsx3d.classy.ui.classy.ClassyHaptic.Failure)
                                            errorMsg = getString(R.string.jw_parse_failed, e.message ?: "") + getString(R.string.jw_parse_failed_hint)
                                            statusMsg = null
                                        }
                                    }
                                },
                                onCaptureError = { result, hint ->
                                    haptics.emit(com.imsx3d.classy.ui.classy.ClassyHaptic.Failure)
                                    Log.w("JwImport", "capture failed status=${result.status} hint=$hint")
                                    errorMsg = when (result.status) {
                                        FrameCaptureStatus.CROSS_DOMAIN_IFRAME_BLOCKED -> getString(R.string.jw_err_cross_domain_iframe, hint)
                                        FrameCaptureStatus.CONTAINER_EMPTY_AFTER_DELAY -> getString(R.string.jw_err_container_empty_after_delay)
                                        FrameCaptureStatus.IFRAME_NAV_PENDING          -> getString(R.string.jw_err_iframe_nav_pending)
                                        FrameCaptureStatus.WRONG_PAGE ->
                                            hint.ifBlank { getString(R.string.jw_err_wrong_page) }
                                        FrameCaptureStatus.SESSION_EXPIRED             -> getString(R.string.jw_err_session_expired)
                                        else                                           -> getString(R.string.jw_parse_empty)
                                    }
                                    lastCaptureResult = result
                                    statusMsg = null
                                },
                                onBack = { requestExit() },
                                onWebViewReady = { wv -> webViewForDump = wv }
                            )
                        }
                    }
                }
                }
                }

                exitDraftState.takeIf { it.confirmationVisible }?.let {
                    ExitDraftConfirmationDialog(
                        onContinue = { exitDraftState = reduceExitDraftState(exitDraftState, ExitDraftEvent.Choose(ExitDraftChoice.Continue)).state },
                        onKeepDraft = { commitExitChoice(ExitDraftChoice.KeepDraft) },
                        onDeleteDraft = { commitExitChoice(ExitDraftChoice.DeleteDraft) },
                        onFinished = { finish() },
                    )
                }

                errorMsg?.let { msg ->
                    val dumpSchool = parsedSchool ?: selectedSchool
                    AlertDialog(
                        onDismissRequest = { errorMsg = null },
                        title = { Text(getString(R.string.jw_error_dialog_title)) },
                        text = {
                            Column {
                                Text(
                                    text = msg,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 320.dp)
                                        .verticalScroll(rememberScrollState()),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(20.dp))
                                if (dumpSchool?.sortKey?.isBlank() == true) {
                                    Text(getString(R.string.diag_new_school), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(12.dp))
                                }
                                DialogActionButtons(
                                    confirmText = getString(R.string.jw_err_dismiss),
                                    onConfirm = { errorMsg = null },
                                    thirdText = getString(R.string.diag_title),
                                    onThird = {
                                        val token = com.imsx3d.classy.diagnostics.DiagnosticImportBridge.register(progress = { dumpProgress }) {
                                            val ready = kotlinx.coroutines.CompletableDeferred<ByteArray?>()
                                            exportDiagnosticDump(dumpSchool, ready)
                                            ready.await()
                                        }
                                        com.imsx3d.classy.diagnostics.DiagnosticsActivity.open(this@JwImportActivity,
                                            com.imsx3d.classy.diagnostics.DiagnosticProblem.IMPORT, token,
                                            newSchool = dumpSchool?.sortKey?.isBlank() == true)
                                    },
                                )
                                dumpProgress?.let { progress ->
                                    val colors = MaterialTheme.colorScheme
                                    Spacer(Modifier.height(12.dp))
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = colors.surfaceContainerHigh
                                        ),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                text = getString(
                                                    R.string.jw_diag_progress_step,
                                                    progress.stepsDone + 1,
                                                    progress.totalCount
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.onSurfaceVariant
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = stringResource(progress.stage.labelRes),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.onSurface
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            com.imsx3d.classy.ui.component.GlasenseProgressBar(
                                                progress = progress.percent / 100f,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = getString(
                                                    R.string.jw_diag_progress_percent,
                                                    progress.percent
                                                ),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = {}
                    )
                }
                LaunchedEffect(statusMsg) {
                    val msg = statusMsg ?: return@LaunchedEffect
                    statusSnackbarHostState.currentSnackbarData?.dismiss()
                    statusSnackbarHostState.showSnackbar(msg)
                    statusMsg = null
                }
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    GlasenseSnackbarHost(
                        hostState = statusSnackbarHostState,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                }
            }
        }
        }
    }

    override fun finish() {
        super.finish()
        com.imsx3d.classy.ui.nav.TaskActivityTransitions.afterFinish(this)
    }

    private sealed class Stage(val depth: Int) {
        object SelectSchool : Stage(0)
        object WebViewLogin : Stage(1)
        object ConfigureConfirm : Stage(2)
    }
}

@androidx.annotation.VisibleForTesting
internal object DiagMapper {

    @JvmStatic
    fun mapForTest(diag: JwParseDiagnostics.Result, school: com.imsx3d.classy.data.jw.JwSchoolInfo): String =
        mapImpl(diag, school, context = null)

    fun mapImpl(
        diag: JwParseDiagnostics.Result,
        school: com.imsx3d.classy.data.jw.JwSchoolInfo,
        context: android.content.Context?
    ): String {
        val features = diag.matchedFeatures.take(5).joinToString("/").ifBlank { "none" }
        fun str(resId: Int, vararg args: Any): String =
            context?.getString(resId, *args)
                ?: when (resId) {
                    R.string.jw_diag_session_expired ->
                        "${school.name} 的会话已过期或未登录。请重新登录后停留到「个人课表」页再点抓取"
                    R.string.jw_diag_no_container ->
                        "${school.name} 的页面未找到课表容器。可能原因：①抓取时机过早课表未加载；②页面为图片课表或跨域 iframe；③教务系统已升级"
                    R.string.jw_diag_header_no_node ->
                        "${school.name} 的课表缺少逐节行头。可能为图片课表或组头合并"
                    R.string.jw_diag_image_cells ->
                        "${school.name} 的课表单元格为图片，无法识别。请改用文件导入或手动添加课程"
                    R.string.jw_diag_empty_semester ->
                        "${school.name} 的页面声明本学期暂无课程。请确认已选对学期"
                    R.string.jw_diag_wrong_protocol ->
                        "${school.name} 的学校标注协议与实际页面不一致。请反馈开发者"
                    R.string.jw_hint_campus_only ->
                        "该校教务系统仅校内可访问。若在校外，请先连接校园网或 VPN 后再试"
                    R.string.jw_hint_qz_unstable ->
                        "若强智教务长时间无法加载，多为会话被踢或校外网络限制，请重新登录或换网络"
                    else ->
                        "${school.name} 解析结果为空。诊断特征：$features"
                }
        val catResId = when (diag.category) {
            JwParseDiagnostics.Category.SESSION_EXPIRED -> R.string.jw_diag_session_expired
            JwParseDiagnostics.Category.NO_TABLE_CONTAINER -> R.string.jw_diag_no_container
            JwParseDiagnostics.Category.HEADER_NO_NODE -> R.string.jw_diag_header_no_node
            JwParseDiagnostics.Category.IMAGE_OR_EMPTY_CELLS -> R.string.jw_diag_image_cells
            JwParseDiagnostics.Category.EMPTY_SEMESTER -> R.string.jw_diag_empty_semester
            JwParseDiagnostics.Category.WRONG_PROTOCOL -> R.string.jw_diag_wrong_protocol
            JwParseDiagnostics.Category.UNKNOWN_EMPTY -> R.string.jw_diag_unknown_empty
        }
        val base = if (diag.category == JwParseDiagnostics.Category.UNKNOWN_EMPTY) {
            str(catResId, school.name, features)
        } else {
            str(catResId, school.name)
        }
        val schoolHint = when {
            school.url.contains("jwgl.lyu.edu.cn") ||
            school.url.contains("jwxt.lyu.edu.cn") ||
            school.url.contains("jwxt.neu.edu.cn") ||
            school.url.contains("newxk.urp.seu.edu.cn") ||
            school.url.contains("xsjw2018.jw.scut.edu.cn") ||
            school.url.contains("jxglstu.hfut.edu.cn") ||
            school.url.contains("zdbk.zju.edu.cn") ||
            school.url.contains("jw.ustc.edu.cn") ||
            school.url == "https://scu.edu.cn/" ||
            school.url.contains("jwms.bit.edu.cn") ||
            school.url.contains("jxzxehallapp.bit.edu.cn") ||
            school.url.contains("csujwc.its.csu.edu.cn") ||
            school.url.contains("jwxt.whut.edu.cn") ||
            school.url.contains("jwxt.scnu.edu.cn") ||
            school.url.contains("hdjw.hnu.edu.cn") ||
            school.url.contains("jw.ruc.edu.cn") ||
            school.url.contains("jw.dhu.edu.cn") ||
            school.url.contains("jw.ahu.edu.cn") ||
            school.url.contains("jwxt.cumtb.edu.cn") ||
            school.url.contains("jwxt.ybu.edu.cn") ||
            school.url.contains("jwgl.shzu.edu.cn") ||
            school.url.contains("eams.uestc.edu.cn") ||
            school.url.contains("eams.sufe.edu.cn") ||
            school.url.contains("jwglnew.hunnu.edu.cn") ||
            school.url.contains("aao-eas.nuaa.edu.cn") ||
            school.url.contains("jwgl.gzhmu.edu.cn") ->
                str(R.string.jw_hint_campus_only)
            school.type in setOf(
                com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ,
                com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ_CRAZY,
                com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ_BR,
                com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ_WITH_NODE,
                com.imsx3d.classy.data.jw.JwProtocol.TYPE_QZ_OLD
            ) -> str(R.string.jw_hint_qz_unstable)
            else -> ""
        }
        val hintPart = if (schoolHint.isNotBlank()) "\n\n$schoolHint" else ""
        return base + hintPart
    }
}
