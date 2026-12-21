package com.imsx3d.classy.ui.component

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyDialog
import com.imsx3d.classy.ui.classy.rememberClassyOverlayState

@Composable
fun DiscardChangesDialog(onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
    val state = rememberClassyOverlayState(initiallyOpen = true)
    var discard by rememberSaveable { mutableStateOf(false) }
    ClassyDialog(state, title = stringResource(R.string.unsaved_title),
        body = stringResource(R.string.unsaved_body),
        confirmLabel = stringResource(R.string.unsaved_discard),
        cancelLabel = stringResource(R.string.unsaved_keep), destructive = true,
        onConfirm = { discard = true },
        onClosed = { if (discard) onDiscard() else onKeepEditing() })
}
