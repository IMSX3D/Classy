package com.imsx3d.classy.ui.component

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyDialog
import com.imsx3d.classy.ui.classy.ClassyU13Button
import com.imsx3d.classy.ui.classy.ClassyCloseSource
import com.imsx3d.classy.ui.classy.rememberClassyOverlayState

@Composable
internal fun ScheduleUsageDialog(onDismiss: () -> Unit, onAddCourse: (() -> Unit)? = null) {
    val state = rememberClassyOverlayState(initiallyOpen = true)
    var addCourse by rememberSaveable { mutableStateOf(false) }
    ClassyDialog(state, title = stringResource(R.string.schedule_usage_title),
        body = stringResource(R.string.schedule_usage_body),
        confirmLabel = stringResource(R.string.schedule_usage_done), cancelLabel = null,
        onConfirm = {}, onClosed = { onDismiss(); if (addCourse) onAddCourse?.invoke() }) {
        if (onAddCourse != null) ClassyU13Button(stringResource(R.string.schedule_add_course), neutral = true) {
            addCourse = true
            state.requestClose(ClassyCloseSource.Cancel)
        }
    }
}
