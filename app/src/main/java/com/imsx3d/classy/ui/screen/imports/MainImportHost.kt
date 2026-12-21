package com.imsx3d.classy.ui.screen.imports

import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.updateTransition
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import com.imsx3d.classy.MainActivity
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.jw.JwImportDraftCodec
import com.imsx3d.classy.ui.classy.classyBottomSheetHost
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel

@Composable
fun MainImportHost(
    viewModel: ScheduleViewModel,
    showDrafts: Boolean,
    onDismissDrafts: () -> Unit,
    onTaskCanvasVisibility: (Boolean) -> Unit,
    onExternalCanvasPlaced: () -> Unit,
) {
    var showImportSheet by rememberSaveable { mutableStateOf(false) }
    val hasBottomSheet = classyBottomSheetHost().occupied
    val autoOnce = MainActivity.autoShowImportOnceState.value
    val pendingText = MainActivity.pendingImportText
    val pendingToken = MainActivity.pendingImportToken
    val activity = LocalActivity.current as? MainActivity
    DisposableEffect(activity) {
        onDispose {
            activity?.externalCanvasCanPrepare = false
            activity?.finishPreparingExternalCanvas()
        }
    }
    if (!showImportSheet) SideEffect { activity?.externalCanvasCanPrepare = !hasBottomSheet && !showDrafts }
    LaunchedEffect(autoOnce, pendingText, pendingToken, hasBottomSheet, showImportSheet) {
        if ((showImportSheet || !hasBottomSheet) && (autoOnce || pendingText != null || pendingToken != null)) {
            onDismissDrafts()
            showImportSheet = true
            MainActivity.autoShowImportOnceState.value = false
        }
    }
    ImportHost(
        viewModel = viewModel,
        showSources = showImportSheet || (!hasBottomSheet && (pendingText != null || pendingToken != null)),
        onDismissSources = { showImportSheet = false },
        showDrafts = showDrafts,
        onDismissDrafts = onDismissDrafts,
        onTaskCanvasVisibility = onTaskCanvasVisibility,
        acceptsExternalSource = true,
        onExternalCanvasPlaced = {
            activity?.externalCanvasPlaced()
            onExternalCanvasPlaced()
        },
        onExternalCanvasEligibility = { activity?.externalCanvasCanPrepare = it && !showDrafts },
    )
}

@Composable
internal fun GuideImportHost(
    viewModel: ScheduleViewModel,
    onDismiss: () -> Unit,
    onTaskCanvasVisibility: (Boolean) -> Unit,
) = ImportHost(
    viewModel = viewModel,
    showSources = true,
    onDismissSources = onDismiss,
    showDrafts = false,
    onDismissDrafts = {},
    onTaskCanvasVisibility = onTaskCanvasVisibility,
    acceptsExternalSource = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportHost(
    viewModel: ScheduleViewModel,
    showSources: Boolean,
    onDismissSources: () -> Unit,
    showDrafts: Boolean,
    onDismissDrafts: () -> Unit,
    onTaskCanvasVisibility: (Boolean) -> Unit,
    acceptsExternalSource: Boolean,
    onExternalCanvasPlaced: () -> Unit = {},
    onExternalCanvasEligibility: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val repository = SleepyApp.get().importDraftRepository
    val entities by repository.observeAll().collectAsState(initial = emptyList())
    val snapshots = remember(entities) {
        entities.mapNotNull { entity ->
            val snapshot = JwImportDraftCodec.fromJson(entity.payloadJson) ?: return@mapNotNull null
            entity.id to snapshot
        }
    }
    val drafts = snapshots.map { (id, snapshot) ->
        val courseCount = snapshot.courses.size
        ImportDraft(id, snapshot.tableName.ifBlank { snapshot.school.name },
            pluralStringResource(R.plurals.import_course_count, courseCount, courseCount))
    }
    val onRestoreDraft: (String) -> Unit = { id ->
        onDismissDrafts()
        context.startActivity(Intent(context, JwImportActivity::class.java)
            .putExtra(JwImportActivity.EXTRA_DRAFT_ID, id))
    }
    val onDeleteDraft: suspend (String) -> Unit = { repository.delete(it) }
    val draftsTransition = updateTransition(showDrafts, label = "import drafts")
    val draftCanvasVisible = draftsTransition.currentState || draftsTransition.targetState || draftsTransition.isRunning
    if (showSources) {
        ImportSheet(
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            onDismiss = onDismissSources,
            onJwImportRequested = {
                onDismissSources()
                context.startActivity(Intent(context, JwImportActivity::class.java))
            },
            onImported = { },
            drafts = drafts,
            onRestoreDraft = onRestoreDraft,
            onDeleteDraft = onDeleteDraft,
            viewModel = viewModel,
            onTaskCanvasVisibility = { onTaskCanvasVisibility(it || draftCanvasVisible) },
            acceptsExternalSource = acceptsExternalSource,
            onExternalCanvasPlaced = onExternalCanvasPlaced,
            onExternalCanvasEligibility = onExternalCanvasEligibility,
        )
    } else SideEffect { onTaskCanvasVisibility(draftCanvasVisible) }
    if (draftCanvasVisible) draftsTransition.ImportDraftTask(
        drafts, onDismissDrafts, onRestoreDraft, onDeleteDraft,
    )
}
