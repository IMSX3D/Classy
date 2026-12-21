package com.imsx3d.classy.ui.screen.edit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.component.EditorActionState
import com.imsx3d.classy.ui.theme.noRippleClickable
import kotlinx.coroutines.flow.first

@Composable
internal fun CourseDeleteConfirmation(name: String, action: EditorActionState, onDismiss: () -> Unit,
    onConfirm: () -> Unit, week: Int? = null, onConfirmWeek: () -> Unit = {}) {
    val state = rememberClassyOverlayState(if (week == null) "all" else "week", initiallyOpen = true)
    val failure = stringResource(R.string.course_delete_failed)
    LaunchedEffect(action) {
        if (!action.busy && action.error != null && state.beginConfirm() != null) state.failed(failure)
        snapshotFlow { action.busy }.collect { busy ->
            if (busy && !state.busy && state.beginConfirm() != null) {
                snapshotFlow { action.busy }.first { !it }
                if (action.error == null) state.succeeded() else state.failed(failure)
            }
        }
    }
    ClassyDialog(state, title = stringResource(R.string.confirm_delete),
        titleContent = { modifier ->
            val focus = remember { FocusRequester() }
            ClassyOverlayTitle(stringResource(R.string.confirm_delete), modifier.focusRequester(focus).focusable())
            LaunchedEffect(focus) { focus.requestFocus() }
        },
        body = if (week == null) stringResource(R.string.delete_course_confirm, name)
            else stringResource(R.string.delete_course_week_consequences, name, week),
        confirmLabel = if (week != null && state.draft == "week") stringResource(R.string.delete_course_only_week, week)
            else stringResource(R.string.delete), destructive = true, failureMessage = failure,
        onClosed = onDismiss, onConfirm = { scope ->
            if (week != null && scope == "week") onConfirmWeek() else onConfirm()
            snapshotFlow { action.busy }.first { !it }
            check(action.error == null) { failure }
        }) {
        if (week != null) listOf("week" to stringResource(R.string.delete_course_only_week, week),
            "all" to stringResource(R.string.delete_course_all_weeks)).forEach { (scope, label) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = state.draft == scope, enabled = !state.busy, role = Role.RadioButton) { state.edit(scope) },
                verticalAlignment = Alignment.CenterVertically) {
                RadioButton(state.draft == scope, onClick = null, enabled = !state.busy)
                Text(label)
            }
        }
    }
}
