package com.imsx3d.classy.ui.screen.edit

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.undo.UndoManager
import com.imsx3d.classy.data.undo.UndoSnapshot
import com.imsx3d.classy.ui.component.GlasenseSnackbarHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow

internal object CourseEditorFeedback {
    data class Message(val text: String,val snapshot: UndoSnapshot?)
    val messages=Channel<Message>(Channel.CONFLATED)
    fun publish(text: String,before: UndoSnapshot?) {
        val after=UndoManager.peek()
        publishReceipt(text, after.takeIf { it !== before })
    }
    fun publishReceipt(text: String, receipt: UndoSnapshot?) {
        messages.trySend(Message(text, receipt))
    }
}

@Composable
fun CourseEditorFeedbackHost(modifier: Modifier=Modifier) {
    val context=LocalContext.current
    val snack=remember {SnackbarHostState()}
    LaunchedEffect(snack,context) {
        CourseEditorFeedback.messages.receiveAsFlow().collectLatest {message ->
            if(message.snapshot!=null && UndoManager.peek()!==message.snapshot)return@collectLatest
            val result=snack.showSnackbar(message.text,
                actionLabel=if(message.snapshot!=null)context.getString(R.string.editor_undo) else null,
                duration=SnackbarDuration.Long)
            if(result==SnackbarResult.ActionPerformed) {
                val restored=try {
                    message.snapshot != null && SleepyApp.get().repository.restoreLastSnapshot(message.snapshot)
                } catch(cancelled: CancellationException) {throw cancelled}
                catch(_: Exception) {false}
                snack.showSnackbar(context.getString(if(restored)R.string.editor_undone else R.string.editor_undo_unavailable))
            }
        }
    }
    GlasenseSnackbarHost(snack,modifier)
}
