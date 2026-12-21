package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.ui.component.PaperIllustration
import com.imsx3d.classy.ui.component.PaperScene
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Transition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.component.GlasenseIconButton
import com.imsx3d.classy.ui.component.settingsCard
import com.imsx3d.classy.ui.nav.opaqueChildPageTransform
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette

data class ImportDraft(
    val id: String,
    val name: String,
    val details: String,
    val savedAt: String? = null
)

@Composable
internal fun Transition<Boolean>.ImportDraftTask(
    drafts: List<ImportDraft>,
    onDismiss: () -> Unit,
    onRestore: (String) -> Unit,
    onDelete: suspend (String) -> Unit,
) {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val motion = LocalClassyGlass.current?.reducedMotion != true &&
        android.animation.ValueAnimator.areAnimatorsEnabled()
    BackHandler(enabled = !targetState) {}
    Box(Modifier.fillMaxSize().zIndex(1f).pointerInput(Unit) {
        awaitPointerEventScope { while (true) awaitPointerEvent() }
    }) {
        AnimatedVisibility(
            visible = { it },
            enter = opaqueChildPageTransform(true, direction, motion).targetContentEnter,
            exit = opaqueChildPageTransform(false, direction, motion).initialContentExit,
        ) {
            ImportDraftSheet(drafts, onDismiss, onRestore, onDelete,
                useWindow = false, backEnabled = targetState)
        }
    }
}

@Composable
fun ImportDraftSheet(
    drafts: List<ImportDraft>,
    onDismiss: () -> Unit,
    onRestore: (String) -> Unit,
    onDelete: suspend (String) -> Unit,
    useWindow: Boolean = true,
    backEnabled: Boolean = true,
) {
    val deletion = com.imsx3d.classy.ui.classy.rememberClassyOverlayState()
    val defaultUi = rememberDefaultUiPalette(forScheduleDisplay = true) != null
    com.imsx3d.classy.ui.component.ImportReviewPage(
        onDismissRequest = { if (!deletion.busy) onDismiss() }, busy = deletion.busy, scrollContent = false,
        useWindow = useWindow, backEnabled = backEnabled,
        title = {
            Text(stringResource(R.string.import_drafts), style = if (defaultUi)
                com.imsx3d.classy.ui.classy.ClassyType.title else MaterialTheme.typography.titleLarge)
        },
        text = {
            if (drafts.isEmpty()) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
                PaperIllustration(PaperScene.Draft)
                Text(stringResource(R.string.import_drafts_empty), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            }
            else LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(drafts, key = { it.id }) { draft ->
                    ImportDraftRow(draft,
                        defaultUi = defaultUi,
                        enabled = !deletion.busy && backEnabled,
                        onRestore = { if (!deletion.busy) onRestore(draft.id) },
                        onDelete = { if (!deletion.busy) deletion.open(draft.id) })
                }
            }
        }, confirmButton = {})
    com.imsx3d.classy.ui.classy.ClassyDialog(deletion,
        title = stringResource(R.string.import_draft_delete),
        body = stringResource(R.string.import_draft_delete_confirm), destructive = true,
        confirmLabel = stringResource(R.string.import_draft_delete),
        failureMessage = stringResource(R.string.editor_action_failed),
        onConfirm = { id -> onDelete(id) })
}

@Composable
private fun ImportDraftRow(
    draft: ImportDraft,
    defaultUi: Boolean,
    enabled: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth()
            .settingsCard(colors.surfaceContainer)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (defaultUi) 2.dp else 0.dp)) {
            Text(text = draft.name, style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(text = draft.details, style = if (defaultUi) MaterialTheme.typography.bodySmall
                else MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                modifier = if (defaultUi) Modifier else Modifier.padding(top = 2.dp),
                maxLines = if (defaultUi) 2 else Int.MAX_VALUE,
                overflow = if (defaultUi) TextOverflow.Ellipsis else TextOverflow.Clip)
            draft.savedAt?.takeIf { it.isNotBlank() }?.let {
                Text(text = stringResource(R.string.import_draft_saved_at, it),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    modifier = if (defaultUi) Modifier else Modifier.padding(top = 4.dp),
                    maxLines = if (defaultUi) 2 else Int.MAX_VALUE,
                    overflow = if (defaultUi) TextOverflow.Ellipsis else TextOverflow.Clip)
            }
        }
        if (defaultUi) {
            val restoreLabel = stringResource(R.string.import_draft_restore)
            TextButton(onClick = onRestore, enabled = enabled, modifier = Modifier.semantics {
                role = Role.Button
                contentDescription = restoreLabel
            }) {
                Text(restoreLabel, maxLines = 1)
            }
        } else GlasenseIconButton(
            icon = Icons.Outlined.Restore,
            contentDescription = stringResource(R.string.import_draft_restore),
            onClick = onRestore,
            enabled = enabled,
            tint = colors.primary)
        GlasenseIconButton(
            icon = Icons.Outlined.DeleteOutline,
            contentDescription = stringResource(R.string.import_draft_delete),
            onClick = onDelete,
            enabled = enabled,
            tint = colors.error)
    }
}
