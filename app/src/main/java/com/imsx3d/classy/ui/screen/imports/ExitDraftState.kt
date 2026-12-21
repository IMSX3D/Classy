package com.imsx3d.classy.ui.screen.imports

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.DialogActionButtons
import com.imsx3d.classy.ui.theme.SleepyTheme

enum class ExitDraftChoice {
    Continue,
    KeepDraft,
    DeleteDraft,
}

data class ExitDraftState(
    val activeImport: Boolean = false,
    val confirmationVisible: Boolean = false,
)

sealed interface ExitDraftEvent {
    data object RequestExit : ExitDraftEvent
    data class Choose(val choice: ExitDraftChoice) : ExitDraftEvent
}

enum class ExitDraftOutcome {
    None,
    FinishDirectly,
    KeepDraft,
    DeleteDraft,
}

data class ExitDraftReduction(
    val state: ExitDraftState,
    val outcome: ExitDraftOutcome,
)

fun reduceExitDraftState(
    state: ExitDraftState,
    event: ExitDraftEvent,
): ExitDraftReduction = when (event) {
    ExitDraftEvent.RequestExit -> if (state.activeImport) {
        ExitDraftReduction(state.copy(confirmationVisible = true), ExitDraftOutcome.None)
    } else {
        ExitDraftReduction(state.copy(confirmationVisible = false), ExitDraftOutcome.FinishDirectly)
    }

    is ExitDraftEvent.Choose -> when (event.choice) {
        ExitDraftChoice.Continue ->
            ExitDraftReduction(state.copy(confirmationVisible = false), ExitDraftOutcome.None)
        ExitDraftChoice.KeepDraft ->
            ExitDraftReduction(state.copy(confirmationVisible = false), ExitDraftOutcome.KeepDraft)
        ExitDraftChoice.DeleteDraft ->
            ExitDraftReduction(state.copy(confirmationVisible = false), ExitDraftOutcome.DeleteDraft)
    }
}

@Composable
fun ExitDraftConfirmationDialog(
    onContinue: () -> Unit,
    onKeepDraft: suspend () -> Unit,
    onDeleteDraft: suspend () -> Unit,
    onFinished: () -> Unit = {},
) {
    val state = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
    com.imsx3d.classy.ui.classy.ClassyDialog(state,
        title = stringResource(R.string.jw_import_exit_title),
        body = stringResource(R.string.jw_import_exit_message),
        confirmLabel = stringResource(R.string.jw_import_exit_keep_draft),
        cancelLabel = stringResource(R.string.jw_import_exit_delete_draft),
        onConfirm = { onKeepDraft() }, onSecondary = { onDeleteDraft() }, secondaryDestructive = true,
        onClosedWithReason = { reason ->
            if (reason == com.imsx3d.classy.ui.classy.ClassyDialogCloseReason.Dismiss) onContinue()
            else onFinished()
        })
}
