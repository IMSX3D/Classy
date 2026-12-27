package com.imsx3d.classy.ui.screen.schedule

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.imsx3d.classy.R
import com.imsx3d.classy.data.undo.UndoManager
import com.imsx3d.classy.data.undo.UndoSnapshot
import com.imsx3d.classy.ui.component.GlasenseSnackbarHost
import kotlinx.coroutines.CancellationException

// The editor channel also carries unrelated edits, including edits made on other tables.
internal class OccurrenceFeedback(
    val text: String, target: OccurrenceDeletion, receipt: UndoSnapshot?,
) {
    private val tableId = target.table.id
    val anchor = receipt?.takeIf { target.original in it.courses }

    fun canUndo(state: ScheduleState, current: UndoSnapshot?): Boolean =
        !state.loading && state.selectedTableId == tableId && anchor != null && current === anchor
}

@Composable
internal fun OccurrenceFeedbackHost(
    notice: OccurrenceFeedback, modifier: Modifier, readState: () -> ScheduleState,
    restore: suspend (UndoSnapshot) -> Boolean, onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val snack = remember(notice) { SnackbarHostState() }
    LaunchedEffect(notice) {
        val action = if (notice.canUndo(readState(), UndoManager.peek())) context.getString(R.string.editor_undo) else null
        val result = snack.showSnackbar(notice.text, actionLabel = action, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) {
            val restored = try {
                notice.anchor != null && notice.canUndo(readState(), UndoManager.peek()) && restore(notice.anchor)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            snack.showSnackbar(context.getString(if (restored) R.string.editor_undone else R.string.editor_undo_unavailable))
        }
        onFinished()
    }
    GlasenseSnackbarHost(snack, modifier)
}
