package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyHaptic
import com.imsx3d.classy.ui.classy.ClassyMotion
import com.imsx3d.classy.ui.classy.ClassySheetAction
import com.imsx3d.classy.ui.classy.ClassySheetActionGroup
import com.imsx3d.classy.ui.classy.rememberClassyHaptics
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context.CLIPBOARD_SERVICE
import android.net.Uri
import com.imsx3d.classy.BuildConfig
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import com.imsx3d.classy.ui.component.ImportReviewPage
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.data.entity.SmartPeriodConfig
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import com.imsx3d.classy.data.parser.ScheduleParser
import com.imsx3d.classy.ui.component.DatePickerField
import com.imsx3d.classy.ui.component.TimeSlotEditor
import com.imsx3d.classy.ui.component.resolveAutoPeriodConfig
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import com.imsx3d.classy.ui.component.GlasenseSnackbarHost
import com.imsx3d.classy.ui.theme.primaryFilledButtonColors
import com.imsx3d.classy.ui.component.settingsCard
import com.imsx3d.classy.ui.component.DialogActionButtons
import com.imsx3d.classy.ui.component.GlasenseButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportSheet(
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onJwImportRequested: () -> Unit,
    onImported: () -> Unit,
    drafts: List<ImportDraft> = emptyList(),
    onRestoreDraft: (String) -> Unit = {},
    onDeleteDraft: suspend (String) -> Unit = {},
    viewModel: ScheduleViewModel = viewModel(),
    repository: com.imsx3d.classy.data.repository.ScheduleRepository = SleepyApp.get().repository,
    onTaskCanvasVisibility: (Boolean) -> Unit = {},
    acceptsExternalSource: Boolean = true,
    onExternalCanvasPlaced: () -> Unit = {},
    onExternalCanvasEligibility: (Boolean) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val haptics = rememberClassyHaptics()
    val scope = rememberCoroutineScope()
    val cannotReadFileMessage = stringResource(R.string.cannot_read_file)
    val readFailedFormat = stringResource(R.string.read_failed)
    val defaultTableName = stringResource(R.string.default_table_name)

    var showTextEntry by rememberSaveable { mutableStateOf(false) }
    var scanRequested by rememberSaveable { mutableStateOf(false) }
    var scannedText by rememberSaveable { mutableStateOf<String?>(null) }
    var scanNotice by rememberSaveable { mutableStateOf<Int?>(null) }
    var pasteSelected by rememberSaveable { mutableStateOf(false) }
    var documentTaskStarted by rememberSaveable { mutableStateOf(false) }
    var returningToSource by rememberSaveable { mutableStateOf(false) }
    var returningFromPaste by rememberSaveable { mutableStateOf(false) }
    var returningFromDocument by rememberSaveable { mutableStateOf(false) }
    var returningFromExternalReview by remember { mutableStateOf(false) }
    var returningFromPasteReview by remember { mutableStateOf(false) }
    var documentPanelActive by rememberSaveable { mutableStateOf(false) }
    var pastePlaced by remember { mutableStateOf(false) }
    var documentDestinationOpened by remember { mutableStateOf(false) }
    var showFormats by rememberSaveable { mutableStateOf(false) }
    var inputText by rememberSaveable { mutableStateOf("") }
    var detailFormat by remember { mutableStateOf<ImportFormat?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var showParsingProgress by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading) {
        showParsingProgress = false
        if (isLoading) { kotlinx.coroutines.delay(1_000); showParsingProgress = true }
    }
    var errorMsg by rememberSaveable { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<ImportPreview?>(null) }
    var reviewToken by rememberSaveable { mutableStateOf<String?>(null) }
    var reviewInitialized by rememberSaveable { mutableStateOf(false) }
    var reviewError by rememberSaveable { mutableStateOf<String?>(null) }
    var reimporting by rememberSaveable { mutableStateOf(false) }
    val reimportProcess by rememberSaveable { mutableStateOf(android.os.Process.myPid()) }
    var pendingMode by rememberSaveable { mutableStateOf<ImportApplyMode?>(null) }
    var confirmedTableName by rememberSaveable { mutableStateOf("") }
    var confirmedStartDate by rememberSaveable { mutableStateOf("") }
    var confirmedTimeJson by rememberSaveable { mutableStateOf("") }
    var confirmedBindPeriodTableId by rememberSaveable { mutableStateOf<Long?>(null) }
    var purePeriodName by rememberSaveable { mutableStateOf("") }
    var purePeriodReady by rememberSaveable { mutableStateOf(false) }
    val allPeriodTables by viewModel.allPeriodTables.collectAsState(initial = emptyList())
    var closing by remember { mutableStateOf(false) }
    val externalToken = if (acceptsExternalSource) com.imsx3d.classy.MainActivity.pendingImportToken else null
    val externalText = if (acceptsExternalSource) com.imsx3d.classy.MainActivity.pendingImportText else null
    val hasExternalSource = externalToken != null || !externalText.isNullOrBlank()
    var inDocumentPicker by rememberSaveable { mutableStateOf(false) }
    var pendingDocumentUri by rememberSaveable { mutableStateOf<String?>(null) }
    val debugPrefs = remember(context) { context.getSharedPreferences("debug_import", Context.MODE_PRIVATE) }
    val debugSource = remember { if (BuildConfig.DEBUG && acceptsExternalSource) debugPrefs.getString("pending_text", null) else null }
    var waitForDebugSource by remember { mutableStateOf(!debugSource.isNullOrBlank()) }
    val sourcePanel = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen =
        !hasExternalSource && !waitForDebugSource && reviewToken == null && !showTextEntry && !inDocumentPicker &&
            !pasteSelected && pendingDocumentUri == null && errorMsg == null)
    var sourceMounted by remember { mutableStateOf(sourcePanel.isOpen && !documentPanelActive) }
    var sourceActionTaken by remember { mutableStateOf(false) }
    var incomingCheck by remember { mutableIntStateOf(0) }
    var activeExternalToken by rememberSaveable { mutableStateOf<String?>(null) }
    var activeLegacySource by remember { mutableStateOf(externalText.takeIf { reviewToken != null }) }
    var showDrafts by rememberSaveable { mutableStateOf(false) }
    val incomingTask = !showTextEntry && !pasteSelected && !showDrafts && !inDocumentPicker &&
        (hasExternalSource || waitForDebugSource)
    val taskAnchor = pasteSelected || showTextEntry || documentTaskStarted || incomingTask || reviewToken != null

    fun returnToSource() {
        if (!acceptsExternalSource || (com.imsx3d.classy.MainActivity.pendingImportToken == null &&
            com.imsx3d.classy.MainActivity.pendingImportText.isNullOrBlank() && !waitForDebugSource)) {
            returningToSource = taskAnchor
            documentTaskStarted = false
            documentDestinationOpened = false
            sourceMounted = true
            sourcePanel.open()
        } else {
            returningFromPaste = false
            incomingCheck++
        }
    }

    fun reportImportFailure(message: String, review: Boolean = false) {
        haptics.emit(ClassyHaptic.Failure)
        if (review) reviewError = message else errorMsg = message
    }

    suspend fun prepareReview(text: String, fromQr: Boolean = false): ImportPreview? {
        val result = buildImportPreview(text, state, context, fromQr) {
            reportImportFailure(if (fromQr) context.getString(R.string.import_qr_invalid) else it)
        }
        if (result != null) {
            val previous = reviewToken
            try {
                reviewToken = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.imsx3d.classy.util.ImportReviewStore.save(context, text)
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                reportImportFailure(context.getString(R.string.read_failed, e.localizedMessage.orEmpty()))
                return null
            }
            previous?.let { token -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.imsx3d.classy.util.ImportReviewStore.discard(context, token)
            } }
            reviewInitialized = false
        }
        return result
    }
    fun discardReview() {
        val token = reviewToken
        reviewToken = null
        reviewInitialized = false
        pendingMode = null
        reimporting = false
        preview = null
        purePeriodName = ""
        purePeriodReady = false
        if (token != null) kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            com.imsx3d.classy.util.ImportReviewStore.discard(context, token)
        }
    }
    LaunchedEffect(Unit) {
        startLastImportTracking(context, repository)
        if(reimporting && reimportProcess!=android.os.Process.myPid()) {
            discardReview();showTextEntry=false;returnToSource()
        } else if (pasteSelected && !sourceMounted) {
            showTextEntry = true
            pasteSelected = false
        } else if (reviewToken == null && !pasteSelected && !showTextEntry && !showDrafts && !inDocumentPicker &&
            pendingDocumentUri == null && errorMsg == null) {
            returnToSource()
        }
    }
    LaunchedEffect(reviewToken, state.loading, returningFromDocument) {
        val token = reviewToken ?: return@LaunchedEffect
        if (preview != null || state.loading || returningFromDocument) return@LaunchedEffect
        isLoading = true
        try {
            val source = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.imsx3d.classy.util.ImportReviewStore.read(context, token)
            }
            preview = buildImportPreview(source, state, context) { reportImportFailure(it) }
            if (preview == null) discardReview()
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) {
            discardReview()
            reportImportFailure(e.message ?: context.getString(R.string.cannot_read_file))
        }
        finally { isLoading = false }
    }

    fun clearExternalImport() {
        val token = activeExternalToken
        val legacy = activeLegacySource
        activeExternalToken = null
        activeLegacySource = null
        if (token != null && com.imsx3d.classy.MainActivity.pendingImportToken == token)
            com.imsx3d.classy.MainActivity.pendingImportToken = null
        if (legacy != null && com.imsx3d.classy.MainActivity.pendingImportText == legacy)
            com.imsx3d.classy.MainActivity.pendingImportText = null
        if (token != null) kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try { com.imsx3d.classy.util.PendingImportStore.discard(context.applicationContext, token) }
            catch (e: Exception) { android.util.Log.w("Classy", "Unable to remove completed import draft", e) }
        }
    }
    fun closeThen(action: () -> Unit) {
        if (closing) return
        closing = true
        onDismiss()
        action()
    }

    val importCompleted: () -> Unit = {
        if (!closing) haptics.emit(ClassyHaptic.Success)
        clearExternalImport()
        closeThen {
            discardReview()
            onImported()
        }
    }
    LaunchedEffect(externalToken, externalText, sourceMounted, showTextEntry, showDrafts, pasteSelected,
        inDocumentPicker, pendingDocumentUri, closing, state.loading, incomingCheck, returningFromDocument) {
        val canLoadIncoming = !showTextEntry && !pasteSelected && !showDrafts && !inDocumentPicker && !closing &&
            !returningFromDocument && pendingDocumentUri == null && reviewToken == null && preview == null &&
            errorMsg == null && !state.loading
        if ((!hasExternalSource && !waitForDebugSource) || !canLoadIncoming || isLoading) return@LaunchedEffect
        if (sourceMounted) {
            if (sourcePanel.isOpen) {
                sourcePanel.requestClose(com.imsx3d.classy.ui.classy.ClassyCloseSource.Cancel)
            }
            return@LaunchedEffect
        }
        activeExternalToken = externalToken
        activeLegacySource = externalText
        isLoading = true
        scope.launch {
            try {
                val text = if (externalToken != null) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.imsx3d.classy.util.PendingImportStore.read(context, externalToken)
                } else if (!externalText.isNullOrBlank()) externalText else debugSource.orEmpty()
                if (!hasExternalSource) debugPrefs.edit().remove("pending_text").apply()
                preview = prepareReview(text)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { reportImportFailure(e.message ?: cannotReadFileMessage) }
            finally {
                if (!hasExternalSource) waitForDebugSource = false
                isLoading = false
            }
        }
    }


    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        pendingDocumentUri = uri?.toString()
        documentTaskStarted = uri != null
        inDocumentPicker = false
        if (uri == null) returnToSource()
    }
    LaunchedEffect(pendingDocumentUri, state.loading) {
        val uri = pendingDocumentUri?.let(Uri::parse) ?: return@LaunchedEffect
        if (state.loading) return@LaunchedEffect
        isLoading = true
        try {
            val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    com.imsx3d.classy.util.BoundedImportReader.read(input)
                } ?: throw Exception(cannotReadFileMessage)
            }
            preview = prepareReview(text)
            pendingDocumentUri = null
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) {
            reportImportFailure(readFailedFormat.format(e.message))
            pendingDocumentUri = null
        } finally {
            isLoading = false
        }
    }

    val renderPurePeriod: @Composable () -> Unit = {
        preview?.takeIf { it.parseResult.courses.isEmpty() && it.parseResult.periodTable != null }?.let { currentPreview ->
            val pt = currentPreview.parseResult.periodTable!!
            androidx.compose.runtime.LaunchedEffect(currentPreview) {
                if (!purePeriodReady) {
                    val courseNames = viewModel.getAllTableNamesOnce()
                    val periodNames = viewModel.getAllPeriodTableNamesOnce()
                    purePeriodName = TimeTableUtils.suggestUniqueName(pt.name, courseNames, periodNames)
                    purePeriodReady = true
                }
            }
            if (!purePeriodReady) {
                ImportReviewPage(onDismissRequest = {}, title = { Text(stringResource(R.string.period_table_import_title)) },
                    text = { Text(stringResource(R.string.loading)) }, confirmButton = {}, busy = true)
                return@let
            }
            val naming = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(purePeriodName, initiallyOpen = true)
            var imported by rememberSaveable { mutableStateOf(false) }
            val candidate = naming.draft.trim()
            val nameTaken = candidate.isNotBlank() && TimeTableUtils.isTableNameTaken(candidate,
                state.tables.map { it.name }, allPeriodTables.map { it.name })
            com.imsx3d.classy.ui.classy.ClassyDialog(naming,
                title = stringResource(R.string.period_table_import_title),
                body = stringResource(R.string.period_table_import_body),
                confirmLabel = stringResource(R.string.period_table_import_confirm),
                confirmEnabled = candidate.isNotBlank() && !nameTaken,
                onConfirm = { draft ->
                    applyPurePeriodImport(draft.trim(), pt, onImported = { imported = true }, onError = { error(it) })
                }, onClosed = {
                    if (imported) importCompleted()
                    else { discardReview(); clearExternalImport(); if (!showTextEntry) returnToSource() }
                }) {
                TextField(value = naming.draft, onValueChange = { naming.edit(it); purePeriodName = it },
                    label = { Text(stringResource(R.string.period_table_name_label)) }, singleLine = true,
                    enabled = !naming.busy, isError = nameTaken,
                    supportingText = if (nameTaken) ({ Text(stringResource(R.string.period_table_name_taken)) }) else null,
                    modifier = Modifier.fillMaxWidth(), shape = SleepyTheme.fieldShape, colors = SleepyTheme.fieldColors())
            }
        }
    }

    fun initializeConfirmation(currentPreview: ImportPreview, mode: ImportApplyMode) {
        val existing = state.effectiveCurrentTable
        if (!reviewInitialized) {
            val sourceDate = currentPreview.parseResult.startDate.ifBlank {
                existing?.startDate ?: java.time.LocalDate.now().with(java.time.DayOfWeek.MONDAY).toString()
            }
            confirmedStartDate = runCatching { java.time.LocalDate.parse(sourceDate)
                .with(java.time.DayOfWeek.MONDAY).toString() }.getOrDefault(sourceDate)
            confirmedTableName = currentPreview.parseResult.tableName.ifBlank { existing?.name ?: defaultTableName }
            confirmedTimeJson = importConfirmationTimeJson(existing?.timeJson.orEmpty(),
                currentPreview.parseResult.timeJson, currentPreview.parseResult.nodesPerDay)
            confirmedBindPeriodTableId = null
            reviewError = null
            reviewInitialized = true
        }
        pendingMode = mode
    }

    val renderCourseReview: @Composable () -> Unit = {
        preview?.let { currentPreview ->
            val isPurePeriod = currentPreview.parseResult.courses.isEmpty() &&
                currentPreview.parseResult.periodTable != null
            if (isPurePeriod) {
                if (!showTextEntry) renderPurePeriod()
                return@let
            }
            if (state.tables.isEmpty()) {
                LaunchedEffect(currentPreview) {
                    if (pendingMode == null) initializeConfirmation(currentPreview, ImportApplyMode.ImportAsNew)
                }
            } else if (pendingMode == null) {
                if(reimporting) ReimportTask(currentPreview.targetTableId,
                    LastImport(currentPreview.parseResult.courses,currentPreview.parseResult.timeJson,
                        currentPreview.parseResult.nodesPerDay,currentPreview.parseResult.groupIdsAuthoritative),
                    onBack={reimporting=false},onImported=importCompleted,repo=repository,
                    warnings=currentPreview.parseResult.warnings+currentPreview.multiLocationWarnings,
                    droppedLines=currentPreview.parseResult.droppedLines)
                else if (showTextEntry) ReimportDestination(currentPreview.targetTableName,
                    onBack={discardReview();clearExternalImport()},
                    onNew={initializeConfirmation(currentPreview, ImportApplyMode.ImportAsNew)},onUpdate={reimporting=true})
            }
        }

        if (preview != null && pendingMode != null) {
            ImportConfirmDialog(
                busy = isLoading,
                summary = preview!!.parseResult,
                firstImport = state.tables.isEmpty(),
                revealSourceOnWindowExit = returningFromExternalReview || returningFromPasteReview,
                onWindowExitPrepared = if (returningFromPasteReview) ({
                    discardReview()
                    clearExternalImport()
                    returningFromPasteReview = false
                }) else null,
                submitError = reviewError,
                startDate = confirmedStartDate,
                tableName = confirmedTableName,
                timeJson = confirmedTimeJson,
                usesDefaultRoutine = preview!!.parseResult.timeJson.isBlank() && state.currentTable?.timeJson.isNullOrBlank(),
                usesCurrentRoutine = preview!!.parseResult.timeJson.isBlank() && !state.currentTable?.timeJson.isNullOrBlank(),
                showTableName = true,
                onTableNameChange = { confirmedTableName = it },
                onStartDateChange = { confirmedStartDate = it },
                onTimeJsonChange = { confirmedTimeJson = it },
                onDiscardDraft = { reviewInitialized = false },
                onDismiss = {
                    if (!isLoading && !returningFromExternalReview && !returningFromPasteReview) {
                        if (state.tables.isNotEmpty()) pendingMode = null
                        else if (showTextEntry) returningFromPasteReview = true
                        else if (hasExternalSource) {
                            returningFromExternalReview = true
                            sourceMounted = true
                            sourcePanel.open()
                        } else {
                            discardReview()
                            clearExternalImport()
                            if (!showTextEntry) returnToSource()
                        }
                    }
                },
                periodTableOptions = allPeriodTables.map {
                    com.imsx3d.classy.ui.component.PeriodTableOption(it.id, it.name, it.nodesPerDay)
                },
                selectedPeriodTableId = confirmedBindPeriodTableId,
                onSelectPeriodTable = { confirmedBindPeriodTableId = it },
                periodTableTimeJsonById = allPeriodTables.associate { it.id to it.timeJson },
                onConfirm = {
                    if (isLoading || returningFromExternalReview || returningFromPasteReview) return@ImportConfirmDialog
                    if(pendingMode==null)return@ImportConfirmDialog
                    val currentPreview = preview ?: return@ImportConfirmDialog
                    reviewError = null
                    isLoading = true
                    scope.launch {
                        isLoading = true
                        try {
                            applyImportPreview(
                                repo = repository,
                                preview = currentPreview,
                                confirmedStartDateRaw = confirmedStartDate,
                                confirmedTableName = confirmedTableName,
                                confirmedTimeJson = confirmedTimeJson,
                                context = context,
                                onImported = importCompleted,
                                onError = { msg -> reportImportFailure(msg, review = true) },
                                bindPeriodTableId = confirmedBindPeriodTableId
                            )
                        } finally {
                            isLoading = false
                        }
                    }
                }
            )
        }
    }

    val pasteVisible = pasteSelected || showTextEntry || returningFromPaste
    val pasteReady = showTextEntry && !sourceMounted && !returningFromPaste && !closing
    val pasteInteractive = pasteReady && scannedText == null && !scanRequested
    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (!showTextEntry || returningFromPaste || closing) return@rememberLauncherForActivityResult
        if (result.resultCode != android.app.Activity.RESULT_OK) {
            scanNotice = R.string.import_qr_cancelled
        } else {
            scannedText = scheduleQrText(result.data?.getStringExtra("SCAN_RESULT"),
                result.data?.getStringExtra("SCAN_RESULT_FORMAT"))
            if (scannedText == null) scanNotice = R.string.import_qr_invalid
        }
    }
    LaunchedEffect(pasteReady, scanRequested) {
        if (!pasteReady || !scanRequested) return@LaunchedEffect
        scanRequested = false
        try {
            scanner.launch(android.content.Intent("com.google.zxing.client.android.SCAN")
                .putExtra("SCAN_MODE", "QR_CODE_MODE"))
        } catch (_: android.content.ActivityNotFoundException) {
            scanNotice = R.string.import_qr_missing
        } catch (_: SecurityException) {
            scanNotice = R.string.import_qr_missing
        }
    }
    LaunchedEffect(scannedText, pasteReady, state.loading) {
        val text = scannedText ?: return@LaunchedEffect
        if (!pasteReady || state.loading) return@LaunchedEffect
        isLoading = true
        try {
            prepareReview(text, fromQr = true)?.let {
                inputText = text
                preview = it
            }
            scannedText = null
        } finally { isLoading = false }
    }
    val handingOffDocument = incomingTask && sourceMounted && !documentPanelActive
    val retainTaskCanvas = (taskAnchor && !handingOffDocument) || returningToSource
    val documentDestination = preview?.takeIf { !showTextEntry && state.tables.isNotEmpty() && pendingMode == null &&
        !reimporting && (it.parseResult.courses.isNotEmpty() || it.parseResult.periodTable == null) }
    val documentTitle = stringResource(R.string.reimport_destination)
    val documentActions = documentDestination?.let {
        ClassySheetActionGroup(documentTitle, listOf(
            ClassySheetAction("document-update", stringResource(R.string.reimport_update_named, it.targetTableName),
                stringResource(R.string.reimport_preview_hint)),
            ClassySheetAction("document-new", stringResource(R.string.reimport_as_new))))
    }
    val panelPresentation = updateTransition(documentPanelActive && !returningFromDocument, label = "import sheet content")
    val reducedMotion = com.imsx3d.classy.ui.classy.glass.LocalClassyGlass.current?.reducedMotion == true ||
        !android.animation.ValueAnimator.areAnimatorsEnabled()
    val releasePaste = returningFromPaste && !returningToSource
    val taskExit = remember { Animatable(0f) }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    SideEffect { onTaskCanvasVisibility(retainTaskCanvas || returningFromPaste || returningFromDocument) }
    LaunchedEffect(documentDestination, sourceMounted, documentPanelActive) {
        if (documentDestination != null && !sourceMounted && !documentPanelActive) {
            documentPanelActive = true
            sourcePanel.open()
        }
    }
    LaunchedEffect(pasteSelected, pastePlaced, sourceMounted) {
        if (pasteSelected && pastePlaced && sourceMounted) {
            sourcePanel.requestClose(com.imsx3d.classy.ui.classy.ClassyCloseSource.Cancel)
        }
    }
    LaunchedEffect(releasePaste, returningFromDocument) {
        if (!releasePaste && !returningFromDocument) {
            taskExit.snapTo(0f)
            return@LaunchedEffect
        }
        if (reducedMotion) taskExit.snapTo(1f)
        else taskExit.animateTo(1f, tween(ClassyMotion.fadeMillis))
        if (returningFromDocument) {
            snapshotFlow { !panelPresentation.currentState && !panelPresentation.isRunning }.first { it }
            discardReview()
            clearExternalImport()
            documentTaskStarted = false
            documentPanelActive = false
            documentDestinationOpened = false
            sourceMounted = true
            returningFromDocument = false
        } else returningFromPaste = false
    }

    val sourceBusy = isLoading || closing || pasteSelected || returningFromDocument || returningFromPaste ||
        (incomingTask && !documentPanelActive)
    com.imsx3d.classy.ui.classy.ClassyTaskDrawingLayer(active = true, onDismiss = {
        if (sourcePanel.isOpen && !sourceBusy) {
            if (documentPanelActive) returningFromDocument = true
            else sourcePanel.requestClose(com.imsx3d.classy.ui.classy.ClassyCloseSource.Back)
        }
    }) {
    val taskView = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        val sameWindow = (context as? com.imsx3d.classy.MainActivity)?.window?.decorView === taskView.rootView
        onExternalCanvasEligibility(sameWindow && sourceMounted && sourcePanel.isOpen && !sourceActionTaken &&
            !taskAnchor && errorMsg == null && !showDrafts && !inDocumentPicker)
    }
    Box(Modifier.fillMaxSize()) {
    com.imsx3d.classy.ui.classy.ClassySheet.Actions(sourcePanel,
        busy = sourceBusy,
        title = stringResource(R.string.import_title), actions = buildList {
            add(com.imsx3d.classy.ui.classy.ClassySheetAction("jw", stringResource(R.string.import_jw), stringResource(R.string.tc_import_jw_help), Icons.Outlined.School))
            add(com.imsx3d.classy.ui.classy.ClassySheetAction("paste", stringResource(R.string.import_paste), stringResource(R.string.tc_import_paste_help), Icons.Outlined.Description))
            add(ClassySheetAction("qr", stringResource(R.string.import_qr), stringResource(R.string.import_qr_help), Icons.Outlined.QrCodeScanner))
            add(com.imsx3d.classy.ui.classy.ClassySheetAction("file", stringResource(R.string.import_file), stringResource(R.string.tc_import_file_help), Icons.Outlined.FileUpload))
            if (drafts.isNotEmpty()) add(com.imsx3d.classy.ui.classy.ClassySheetAction("drafts", stringResource(R.string.tc_import_resume), icon = Icons.Outlined.Inventory2))
        }, onAction = { action ->
            sourceActionTaken = true
            when (action) {
                "document-new" -> documentDestination?.let { initializeConfirmation(it, ImportApplyMode.ImportAsNew) }
                "document-update" -> reimporting = true
                "jw" -> closeThen(onJwImportRequested)
                "paste", "qr" -> { showTextEntry = true; pasteSelected = false }
                "file" -> {
                    inDocumentPicker = true
                    try { filePicker.launch(arrayOf("application/json", "text/plain", "text/csv", "text/html", "*/*")) }
                    catch (_: android.content.ActivityNotFoundException) {
                        inDocumentPicker = false
                        reportImportFailure(cannotReadFileMessage)
                    }
                }
                "drafts" -> showDrafts = true
            }
        }, requestActionExit = {
            if (it == "paste" || it == "qr") {
                scanRequested = it == "qr"
                scanNotice = null
                errorMsg = null
                pastePlaced = false
                pasteSelected = true
                false
            } else true
        },
        alternate = documentActions,
        presentation = panelPresentation,
        inline = true,
        handoffOnExit = handingOffDocument,
        visible = !documentPanelActive || documentActions != null || returningFromDocument,
        onDismissRequest = {
            if (documentPanelActive) { returningFromDocument = true; true } else false
        },
        onOpened = {
            if (documentPanelActive) documentDestinationOpened = true
            else {
                if (returningFromExternalReview) {
                    discardReview()
                    clearExternalImport()
                    returningFromExternalReview = false
                }
                returningToSource = false
            }
        }, onClosed = {
            if (documentPanelActive) documentPanelActive = false
            else {
                sourceMounted = false
                if (!sourceActionTaken && !hasExternalSource && !waitForDebugSource) onDismiss()
            }
            sourceActionTaken = false
        })

    if (retainTaskCanvas || returningFromPaste || returningFromDocument) Box(Modifier.fillMaxSize().clipToBounds()) {
    Box(Modifier.fillMaxSize().graphicsLayer { translationX = size.width * direction * taskExit.value }
        .testTag("import-task-handoff")) {
    if (pasteVisible) {
        ImportReviewPage(
            onDismissRequest = { returningFromPaste = true; showTextEntry = false; returnToSource() },
            title = { Text(stringResource(R.string.import_paste), Modifier.testTag("import-paste-title")) },
            busy = isLoading || !pasteInteractive,
            backEnabled = (pasteInteractive || returningFromPaste) && !showFormats && preview == null,
            useWindow = false,
            onPlaced = { pastePlaced = true },
            showBusyIndicator = false,
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(scanNotice ?: R.string.tc_import_paste_help), style = com.imsx3d.classy.ui.classy.ClassyType.callout)
                TextButton(onClick = { showFormats = true }, enabled = !isLoading && pasteInteractive) {
                    Text(stringResource(R.string.import_supported_formats))
                }
                TextField(
                    value = inputText,
                    onValueChange = { if (pasteInteractive && !isLoading) { inputText = it; errorMsg = null; scanNotice = null } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp).testTag("import-paste-field"),
                    minLines = 6,
                    placeholder = { Text(stringResource(R.string.import_paste_hint)) },
                    enabled = !isLoading,
                    readOnly = !pasteInteractive,
                    shape = SleepyTheme.fieldShape,
                    colors = SleepyTheme.fieldColors()
                )
                errorMsg?.let { Text(it, Modifier.testTag("import-paste-error"), color = MaterialTheme.colorScheme.error,
                    style = com.imsx3d.classy.ui.classy.ClassyType.callout) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            isLoading = true
                            try {
                                prepareReview(inputText)
                                    ?.let { preview = it }
                            } finally { isLoading = false }
                        }
                    },
                    enabled = !isLoading && pasteInteractive && inputText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = primaryFilledButtonColors()
                ) { Text(stringResource(if (showParsingProgress) R.string.import_parsing else R.string.guide_next)) }
                if (showTextEntry) { renderPurePeriod(); renderCourseReview() }
            }
        )
    } else {
        val showLoading = !returningToSource && !returningFromDocument && !documentDestinationOpened && errorMsg == null
        ImportReviewPage(
            onDismissRequest = {}, busy = true, backEnabled = !sourceMounted && preview == null,
            useWindow = false, showBusyIndicator = false,
            onPlaced = { if (hasExternalSource && !sourceMounted) onExternalCanvasPlaced() },
            title = { Text(stringResource(R.string.import_confirm_title), Modifier.testTag("import-document-title")) },
            text = { if (showLoading) Text(stringResource(R.string.loading), Modifier.testTag("import-document-loading")) },
            confirmButton = {}
        )
    }
    }
    }

    if (showFormats) {
        ImportReviewPage(
            onDismissRequest = { showFormats = false },
            title = { Text(stringResource(R.string.import_supported_formats)) },
            text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .settingsCard(LocalDefaultUiPalette.current?.surfaces?.card ?: MaterialTheme.colorScheme.surfaceContainer)
            ) {
                FormatRow(
                    name = stringResource(R.string.format_wakeup_share),
                    desc = stringResource(R.string.format_wakeup_desc),
                    onDetail = { detailFormat = ImportFormat.WAKEUP_SHARE }
                )
                FormatRow(
                    name = stringResource(R.string.format_wakeup_json),
                    desc = stringResource(R.string.format_json_desc),
                    onDetail = { detailFormat = ImportFormat.WAKEUP_JSON }
                )
                FormatRow(
                    name = stringResource(R.string.format_ics),
                    desc = stringResource(R.string.format_ics_desc),
                    onDetail = { detailFormat = ImportFormat.ICS }
                )
                FormatRow(
                    name = stringResource(R.string.format_csv),
                    desc = stringResource(R.string.format_csv_desc),
                    onDetail = { detailFormat = ImportFormat.CSV }
                )
                FormatRow(
                    name = stringResource(R.string.format_html),
                    desc = stringResource(R.string.format_html_desc),
                    onDetail = { detailFormat = ImportFormat.HTML }
                )
                FormatRow(
                    name = stringResource(R.string.format_plain),
                    desc = stringResource(R.string.format_plain_desc),
                    onDetail = { detailFormat = ImportFormat.PLAIN }
                )
                FormatRow(
                    name = stringResource(R.string.format_sleepy_plain),
                    desc = stringResource(R.string.format_sleepy_plain_desc),
                    onDetail = { detailFormat = ImportFormat.PLAIN_LEGACY }
                )
            }

            }
        )
    }

    if (showDrafts) {
        ImportDraftSheet(
            drafts = drafts,
            onDismiss = { showDrafts = false; returnToSource() },
            onRestore = { id ->
                closeThen { onRestoreDraft(id) }
            },
            onDelete = onDeleteDraft
        )
    }

    detailFormat?.let { fmt ->
        FormatDetailDialog(format = fmt, onDismiss = { detailFormat = null })
    }

    if (errorMsg != null && !showTextEntry) {
        fun dismissError() { errorMsg = null; clearExternalImport(); returnToSource() }
        AlertDialog(
            onDismissRequest = { dismissError() },
            title = { Text(stringResource(R.string.jw_error_dialog_title)) },
            text = {
                Column {
                    Text(
                        text = errorMsg!!,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    )
                    Spacer(Modifier.height(8.dp))
                    DialogActionButtons(
                        confirmText = stringResource(R.string.jw_err_dismiss),
                        onConfirm = { dismissError() }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {}
        )
    }


    if (!showTextEntry && (!sourceMounted || returningFromExternalReview)) renderCourseReview()
    }
    }

}

@Composable
private fun ImportMethodRow(
    icon: ImageVector,
    label: String,
    supporting: String? = null,
    trailing: ImageVector? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SleepyTheme.shapes.medium)
            .noRippleClickable(onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(SleepyTheme.shapes.medium)
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = com.imsx3d.classy.ui.classy.ClassyType.body, color = colors.onSurface)
            supporting?.let { Text(it, style = com.imsx3d.classy.ui.classy.ClassyType.callout,
                color = colors.onSurfaceVariant) }
        }
        if (trailing != null) {
            Icon(
                imageVector = trailing,
                contentDescription = null,
                tint = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FormatRow(name: String, desc: String, onDetail: () -> Unit) {
    com.imsx3d.classy.ui.component.SettingsGroupRow(
        title = name,
        subtitle = desc,
        onClick = onDetail,
        trailing = {
            Icon(Icons.Outlined.ChevronRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    )
}

private enum class ImportFormat {
    WAKEUP_SHARE, WAKEUP_JSON, ICS, CSV, HTML, PLAIN, PLAIN_LEGACY
}

@Composable
private fun FormatDetailDialog(format: ImportFormat, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val aiPromptText = stringResource(R.string.ai_prompt_text)

    val titleRes = when (format) {
        ImportFormat.WAKEUP_SHARE -> R.string.format_wakeup_share
        ImportFormat.WAKEUP_JSON -> R.string.format_wakeup_json
        ImportFormat.ICS -> R.string.format_ics
        ImportFormat.CSV -> R.string.format_csv
        ImportFormat.HTML -> R.string.format_html
        ImportFormat.PLAIN -> R.string.format_plain
        ImportFormat.PLAIN_LEGACY -> R.string.format_sleepy_plain
    }
    val whenRes = when (format) {
        ImportFormat.WAKEUP_SHARE -> R.string.format_wakeup_share_when
        ImportFormat.WAKEUP_JSON -> R.string.format_wakeup_json_when
        ImportFormat.ICS -> R.string.format_ics_when
        ImportFormat.CSV -> R.string.format_csv_when
        ImportFormat.HTML -> R.string.format_html_when
        ImportFormat.PLAIN, ImportFormat.PLAIN_LEGACY -> R.string.format_plain_when
    }
    val specRes = when (format) {
        ImportFormat.WAKEUP_SHARE -> R.array.format_wakeup_share_spec
        ImportFormat.WAKEUP_JSON -> R.array.format_wakeup_json_spec
        ImportFormat.ICS -> R.array.format_ics_spec
        ImportFormat.CSV -> R.array.format_csv_spec
        ImportFormat.HTML -> R.array.format_html_spec
        ImportFormat.PLAIN, ImportFormat.PLAIN_LEGACY -> R.array.format_plain_spec
    }
    val exampleRes = when (format) {
        ImportFormat.WAKEUP_SHARE -> R.string.format_wakeup_share_example
        ImportFormat.WAKEUP_JSON -> R.string.format_wakeup_json_example
        ImportFormat.ICS -> R.string.format_ics_example
        ImportFormat.CSV -> R.string.format_csv_example
        ImportFormat.HTML -> R.string.format_html_example
        ImportFormat.PLAIN, ImportFormat.PLAIN_LEGACY -> R.string.format_plain_example
    }

    com.imsx3d.classy.ui.component.ImportReviewPage(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            val colors = MaterialTheme.colorScheme
            val sampleSurface = LocalDefaultUiPalette.current?.surfaces?.card ?: colors.surfaceContainer
            Column {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    ,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(whenRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.format_help_spec),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurface
                )
                stringArrayResource(specRes).forEach { item ->
                    Row {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.format_help_example),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurface
                )
                Text(
                    text = stringResource(exampleRes)
                        .replace("\\n", "\n")
                        .replace("\\t", "\t"),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = colors.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SleepyTheme.shapes.medium)
                        .background(sampleSurface)
                        .padding(12.dp)
                )
                if (format == ImportFormat.PLAIN) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SleepyTheme.shapes.large)
                            .background(colors.primaryContainer)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ai_prompt_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.ai_prompt_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.ai_prompt_text).replace("\\n", "\n"),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            color = colors.onPrimaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(SleepyTheme.shapes.medium)
                                .background(sampleSurface)
                                .padding(10.dp)
                        )
                        Button(
                            onClick = {
                                val cm = context.getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(
                                    ClipData.newPlainText(
                                        "prompt",
                                        aiPromptText
                                            .replace("\\n", "\n")
                                            .replace("\\t", "\t")
                                            .replace("&lt;", "<")
                                            .replace("&gt;", ">")
                                            .replace("&amp;", "&")
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(SleepyTheme.Buttons.regularHeight),
                            shape = SleepyTheme.Buttons.shape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.copy_prompt), color = colors.onPrimaryContainer)
                        }
                    }
                }
            }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.format_help_close)) }
        }
    )
}


private enum class ImportApplyMode { ImportAsNew }

private data class CourseConflict(
    val incoming: CourseEntity,
    val existing: CourseEntity
)

private data class ImportPreview(
    val targetTableId: Long,
    val targetTableName: String,
    val parseResult: ScheduleParser.ParseResult,
    val existingCourses: List<CourseEntity>,
    val conflicts: List<CourseConflict>,
    val multiLocationWarnings: List<String> = emptyList()
) {
    val incomingCount: Int get() = parseResult.courses.size
    val conflictCount: Int get() = conflicts.size
    val cleanCount: Int get() = incomingCount - conflictCount
}

@Composable
private fun ImportConfirmDialog(
    busy: Boolean,
    summary: ScheduleParser.ParseResult,
    firstImport: Boolean,
    revealSourceOnWindowExit: Boolean,
    onWindowExitPrepared: (() -> Unit)?,
    submitError: String?,
    startDate: String,
    tableName: String,
    timeJson: String,
    usesDefaultRoutine: Boolean = false,
    usesCurrentRoutine: Boolean = false,
    showTableName: Boolean,
    onTableNameChange: (String) -> Unit,
    onStartDateChange: (String) -> Unit,
    onTimeJsonChange: (String) -> Unit,
    onDiscardDraft: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    periodTableOptions: List<com.imsx3d.classy.ui.component.PeriodTableOption> = emptyList(),
    selectedPeriodTableId: Long? = null,
    onSelectPeriodTable: (Long?) -> Unit = {},
    periodTableTimeJsonById: Map<Long, String> = emptyMap()
) {
    val context = LocalContext.current
    val startDateRequiredMessage = stringResource(R.string.import_start_date_required)
    val startDateFormatMessage = stringResource(R.string.start_date_format)
    val slotTimeRequiredFormat = stringResource(R.string.slot_time_required)
    val slotTimeInvalidFormat = stringResource(R.string.slot_time_invalid)
    var rows by remember(timeJson) {
        mutableStateOf(TimeTableUtils.parseTimeSlotRows(timeJson))
    }
    var smartConfig by remember {
        mutableStateOf(
            resolveAutoPeriodConfig(rows.toList(), null)
                ?: SmartPeriodConfig(
                    totalPeriods = rows.size.coerceAtLeast(1),
                    startTime = rows.firstOrNull()?.start?.takeIf { it.isNotBlank() } ?: "08:00"
                )
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val baseline = androidx.compose.runtime.saveable.rememberSaveable {
        listOf(tableName, startDate, timeJson, selectedPeriodTableId.toString())
    }
    var showDiscard by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val back: () -> Unit = {
        if (!busy && onWindowExitPrepared == null) {
            if (baseline != listOf(tableName, startDate, timeJson, selectedPeriodTableId.toString())) showDiscard = true
            else onDismiss()
        }
    }
    com.imsx3d.classy.ui.component.ImportReviewPage(
        onDismissRequest = back,
        busy = busy,
        revealSourceOnWindowExit = revealSourceOnWindowExit,
        onWindowExitPrepared = onWindowExitPrepared,
        title = { Text(stringResource(if (firstImport) R.string.import_confirm else R.string.import_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                com.imsx3d.classy.ui.component.SettingsGroupCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val courseCount = summary.courses.distinctBy { it.courseName }.size
                        Text(pluralStringResource(R.plurals.import_course_count, courseCount, courseCount),
                            style = com.imsx3d.classy.ui.classy.ClassyType.emphasizedValue)
                        Text(summary.courses.map { it.courseName }.distinct().joinToString("、"),
                            style = com.imsx3d.classy.ui.classy.ClassyType.callout,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        if (summary.droppedLines.isNotEmpty()) {
                            var showDropped by rememberSaveable { mutableStateOf(false) }
                            TextButton(onClick = { showDropped = !showDropped },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
                                Text(stringResource(R.string.import_dropped_title, summary.droppedLines.size))
                            }
                            if (showDropped) Text(summary.droppedLines.joinToString("\n"), style = com.imsx3d.classy.ui.classy.ClassyType.callout)
                        }
                        summary.warnings.forEach { Text(it, style = com.imsx3d.classy.ui.classy.ClassyType.callout) }
                    }
                }
                com.imsx3d.classy.ui.component.SettingsGroupCard {
                if (showTableName) com.imsx3d.classy.ui.component.ClassyFormInput(
                    stringResource(R.string.import_table_name), tableName, onTableNameChange, enabled = !busy,
                    error = if (tableName.isBlank()) stringResource(R.string.tc_table_name_required) else null)
                val date = runCatching { java.time.LocalDate.parse(startDate) }.getOrNull()
                val week = date?.let { com.imsx3d.classy.util.DateUtils.currentWeek(it.toString()) }
                com.imsx3d.classy.ui.component.ClassyDateFormRow(
                    label = stringResource(R.string.import_week_start), value = startDate,
                    enabled = !busy, onValueChange = { errorMsg = null; onStartDateChange(it) },
                    supporting = if (week != null) stringResource(R.string.tc_import_current_week, week) else startDateFormatMessage,
                    error = if (date == null) startDateFormatMessage else null)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        ,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.imsx3d.classy.ui.component.ImportRoutineField(
                        rows = rows,
                        usesDefaultRoutine = usesDefaultRoutine,
                        usesCurrentRoutine = usesCurrentRoutine,
                        enabled = !busy,
                        onRowsChange = { newRows ->
                            errorMsg = null
                            rows = newRows
                            onTimeJsonChange(TimeTableUtils.buildTimeJsonFromRows(newRows))
                        },
                        smartConfig = smartConfig,
                        onSmartConfigChange = { smartConfig = it },
                        periodTableOptions = periodTableOptions,
                        selectedPeriodTableId = selectedPeriodTableId,
                        onSelectPeriodTable = { errorMsg = null; onSelectPeriodTable(it) }
                    )
                }
                }
            }
        },
        confirmButton = {
            com.imsx3d.classy.ui.component.DialogActionButtons(
                    confirmEnabled = !busy && (!showTableName || tableName.isNotBlank()) &&
                        runCatching { java.time.LocalDate.parse(startDate) }.isSuccess,
                    dismissEnabled = !busy,
                    confirmText = stringResource(if (submitError != null) R.string.tc_import_retry else if (firstImport) R.string.tc_import_submit else R.string.import_confirm),
                    onConfirm = {
                        if (busy) return@DialogActionButtons
                        if (startDate.isBlank()) {
                            errorMsg = startDateRequiredMessage
                            return@DialogActionButtons
                        }
                        val dateRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")
                        if (!dateRegex.matches(startDate)) {
                            errorMsg = startDateFormatMessage
                            return@DialogActionButtons
                        }
                        val effectiveRows = TimeTableUtils.effectiveRowsForConfirm(
                            manualRows = rows,
                            bindId = selectedPeriodTableId,
                            tables = periodTableTimeJsonById.map { it.key to it.value }
                        )
                        val emptyRows = effectiveRows.filter { it.start.isBlank() || it.end.isBlank() }
                        if (emptyRows.isNotEmpty()) {
                            errorMsg = slotTimeRequiredFormat.format(emptyRows.first().node)
                            return@DialogActionButtons
                        }
                        val timeRegex = Regex("""^\d{2}:\d{2}$""")
                        val invalidRows = effectiveRows.filter {
                            !timeRegex.matches(it.start) || !timeRegex.matches(it.end) ||
                            it.start >= it.end
                        }
                        if (invalidRows.isNotEmpty()) {
                            errorMsg = slotTimeInvalidFormat.format(invalidRows.first().node)
                            return@DialogActionButtons
                        }
                        errorMsg = null
                        onTimeJsonChange(TimeTableUtils.buildTimeJsonFromRows(effectiveRows))
                        onConfirm()
                    },
                    dismissText = null,
                    onDismiss = back
                )
    if (showDiscard) com.imsx3d.classy.ui.component.DiscardChangesDialog(
        onKeepEditing = { showDiscard = false },
        onDiscard = { showDiscard = false; onDiscardDraft(); onDismiss() }
    )
},
error = errorMsg ?: submitError
    )

}

private suspend fun buildImportPreview(
    text: String,
    state: com.imsx3d.classy.ui.screen.schedule.ScheduleState,
    context: android.content.Context,
    fromQr: Boolean = false,
    onError: (String) -> Unit
): ImportPreview? {
    if (text.isBlank()) {
        onError(context.getString(R.string.import_content_empty))
        return null
    }
    val tableId = state.selectedTableId ?: 0L
    if (text.toByteArray(Charsets.UTF_8).size > com.imsx3d.classy.util.BoundedImportReader.MAX_BYTES) {
        onError("导入内容过大，请选择不超过 2 MB 的课表文件")
        return null
    }
    val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        if (fromQr) parseScheduleQr(text, tableId) else ScheduleParser.parse(text, tableId)
    }
    return result.fold(
        onSuccess = { parseResult ->
            val repo = SleepyApp.get().repository
            val existingTable = if (tableId == 0L) null else repo.getTable(tableId)
            val existingCourses = if (tableId == 0L) emptyList() else repo.getCourses(tableId)
            val conflicts = if (tableId == 0L) emptyList() else parseResult.courses.mapNotNull { incoming ->
                existingCourses.firstOrNull { existing -> coursesConflict(incoming, existing) }
                    ?.let { CourseConflict(incoming = incoming, existing = it) }
            }
            val multiLocWarnings = mutableListOf<String>()
            parseResult.courses.groupBy { it.groupId }.forEach { (gid, cs) ->
                if (gid.isBlank()) return@forEach
                val distinctRooms = cs.map { it.room.trim() }.distinct().filter { it.isNotEmpty() }
                if (distinctRooms.size >= 2) {
                    multiLocWarnings += context.getString(
                        R.string.import_multi_location_warning_detail,
                        cs.first().courseName,
                        distinctRooms.size
                    )
                }
            }
            ImportPreview(
                targetTableId = tableId,
                targetTableName = existingTable?.name ?: context.getString(R.string.manage_current_table),
                parseResult = parseResult,
                existingCourses = existingCourses,
                conflicts = conflicts,
                multiLocationWarnings = multiLocWarnings
            )
        },
        onFailure = { failure ->
            if (failure is kotlinx.coroutines.CancellationException) throw failure
            val message = when ((failure as? ScheduleParser.UnsupportedFormatException)?.format) {
                ScheduleParser.UnsupportedFormat.NewerClassyVersion -> R.string.import_parse_newer_classy
                ScheduleParser.UnsupportedFormat.ExcelFrameset -> R.string.import_parse_excel_frameset
                null -> R.string.import_parse_failed
            }
            onError(context.getString(message))
            null
        }
    )
}

private suspend fun applyPurePeriodImport(
    name: String,
    parsed: ScheduleParser.ParsedPeriodTable,
    onImported: () -> Unit,
    onError: (String) -> Unit
) {
    val repo = SleepyApp.get().repository
    try {
        repo.atomicEdit {
        val courseNames = repo.getAllTables().map { it.name }
        val periodNames = repo.getAllPeriodTables().map { it.name }
        val unique = TimeTableUtils.suggestUniqueName(name, courseNames, periodNames)
        repo.insertPeriodTable(
            PeriodTableEntity(
                name = unique,
                nodesPerDay = parsed.nodesPerDay.coerceAtLeast(1),
                timeJson = parsed.timeJson
            )
        )
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        onError(e.message ?: "import failed")
        return
    }
    onImported()
}

private suspend fun applyImportPreview(
    repo: com.imsx3d.classy.data.repository.ScheduleRepository,
    preview: ImportPreview,
    confirmedStartDateRaw: String,
    confirmedTableName: String,
    confirmedTimeJson: String,
    context: android.content.Context,
    onImported: () -> Unit,
    onError: (String) -> Unit,
    bindPeriodTableId: Long? = null
) {
    val warnings=mutableListOf<String>()
    val reportWarning: (String) -> Unit={warnings.add(it)}
    try {
        val before=com.imsx3d.classy.data.undo.UndoManager.peek()
        LastImportCoordinator.commit(context,repo,null,LastImport(preview.parseResult.courses,
            preview.parseResult.timeJson,preview.parseResult.nodesPerDay,preview.parseResult.groupIdsAuthoritative)) {
            val confirmedStartDate=DateUtils.normalizeStartDate(confirmedStartDateRaw)

            val base = repo.getTable(preview.targetTableId)
            val importedPeriodTableId = bindPeriodTableId ?: preview.parseResult.periodTable?.let { pt ->
                val courseNames = repo.getAllTables().map { it.name }
                val periodNames = repo.getAllPeriodTables().map { it.name }
                repo.insertPeriodTable(
                    com.imsx3d.classy.data.entity.PeriodTableEntity(
                        name = TimeTableUtils.suggestUniqueName(pt.name, courseNames, periodNames),
                        nodesPerDay = pt.nodesPerDay,
                        timeJson = pt.timeJson
                    )
                )
            }
            val newTableId = repo.importAsNewTable(
                TimeTableEntity(
                    name = uniqueImportedTableName(confirmedTableName, repo.getAllTables().map { it.name }, context),
                    startDate = confirmedStartDate,
                    maxWeek = if (preview.parseResult.maxWeek > 0) preview.parseResult.maxWeek else base?.maxWeek ?: 20,
                    timeJson = confirmedTimeJson,
                    color = base?.color ?: "#FF6750A4",
                    isDefault = false,
                    periodTableId = importedPeriodTableId
                ),
                preview.parseResult.courses,
                keepGroups = preview.parseResult.groupIdsAuthoritative
            )
            val badDaysNew = com.imsx3d.classy.util.ConflictLayoutEngine
                .daysExceedingTwoLanes(preview.parseResult.courses)
            if (badDaysNew.isNotEmpty()) {
                reportWarning(context.getString(R.string.import_three_layers_kept, dayNames(badDaysNew, context)))
            }
            newTableId
        }
        ReimportFeedback.publish(context.getString(R.string.reimport_imported_new),before)
        warnings.forEach(onError)
        onImported()
    } catch(e: kotlinx.coroutines.CancellationException) {throw e}
    catch(e: Exception) {onError(context.getString(R.string.import_failed,e.message))}
}

private fun dayNames(days: Set<Int>, context: android.content.Context): String =
    days.sorted().joinToString(" / ") { com.imsx3d.classy.util.DateUtils.localizedDay(it, context) }

private fun coursesConflict(a: CourseEntity, b: CourseEntity): Boolean {
    if (a.day != b.day) return false
    if (a.endWeek < b.startWeek || b.endWeek < a.startWeek) return false
    val aStart = a.startNode
    val aEnd = a.startNode + a.step - 1
    val bStart = b.startNode
    val bEnd = b.startNode + b.step - 1
    return aStart <= bEnd && bStart <= aEnd
}

private fun uniqueImportedTableName(base: String, existingNames: List<String>, context: android.content.Context): String {
    val default = context.getString(R.string.default_table_name)
    val effective = base.ifBlank { default }
    if (effective !in existingNames) return effective.ifBlank { "${default}1" }
    var index = 2
    while ("${effective}$index" in existingNames || "${effective}($index)" in existingNames) index++
    return "${effective}$index"
}
