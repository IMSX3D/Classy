package com.imsx3d.classy.ui.screen.mine

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyDialog
import com.imsx3d.classy.ui.classy.ClassyOverlayState
import com.imsx3d.classy.ui.classy.ClassyU13Button
import com.imsx3d.classy.ui.component.GlasenseProgressBar
import com.imsx3d.classy.util.MarkdownBlocks
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.util.isValidDownloadUrl

enum class UpdateFailureStage { Check, Download, Verification, Installer }

sealed class UpdateUiState {
    object Idle : UpdateUiState()
    object Checking : UpdateUiState()
    data class NoUpdate(val version: String) : UpdateUiState()
    data class UpdateAvailable(val version: String, val changelog: String, val url: String) : UpdateUiState()
    data class Downloading(val progress: Int, val version: String = "") : UpdateUiState()
    object Installing : UpdateUiState()
    class Failed(val stage: UpdateFailureStage, val version: String = "", val changelog: String = "", val url: String = "") : UpdateUiState()
}

@Composable
fun UpdateChangelogDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onDownload: (String, String, String) -> Unit,
    onCancelDownload: () -> Unit,
    onRetry: (String, String, String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val colors = MaterialTheme.colorScheme
    val current = rememberUpdatedState(state)
    val dialog = remember { ClassyOverlayState<String>("") }
    var lastPanel by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Checking) }
    var keepResult by remember { mutableStateOf(false) }
    val panel = when (state) {
        UpdateUiState.Idle, is UpdateUiState.NoUpdate -> lastPanel
        else -> state
    }
    SideEffect { lastPanel = panel }
    LaunchedEffect(state) {
        if (state is UpdateUiState.Checking || state is UpdateUiState.UpdateAvailable ||
            state is UpdateUiState.Downloading || state is UpdateUiState.Installing || state is UpdateUiState.Failed) {
            if (!dialog.isOpen) dialog.open()
        }
    }
    suspend fun awaitCompletion(): UpdateUiState = snapshotFlow { current.value }.first {
        it !is UpdateUiState.Downloading && it !is UpdateUiState.Checking
    }
    fun keepPanel(finished: UpdateUiState) = finished is UpdateUiState.UpdateAvailable ||
        finished is UpdateUiState.Installing || finished is UpdateUiState.Failed
    LaunchedEffect(dialog) {
        snapshotFlow { current.value }.collect { value ->
            if ((value is UpdateUiState.Checking || value is UpdateUiState.Downloading) && !dialog.busy) {
                if (!dialog.isOpen) dialog.open()
                if (dialog.beginConfirm() == null) return@collect
                val finished = awaitCompletion()
                dialog.succeeded()
                if (keepPanel(finished)) dialog.open()
            }
        }
    }
    val active = panel is UpdateUiState.Checking || panel is UpdateUiState.Downloading
    ClassyDialog(dialog,
        title = when (panel) {
            UpdateUiState.Installing -> stringResource(R.string.dialogs_installer_opened)
            is UpdateUiState.UpdateAvailable -> stringResource(R.string.update_found_title, panel.version)
            is UpdateUiState.Downloading -> if (panel.version.isNotBlank()) stringResource(R.string.update_found_title, panel.version)
                else stringResource(R.string.about_section_update)
            else -> stringResource(R.string.about_section_update)
        }, confirmLabel = when (panel) {
            UpdateUiState.Installing -> stringResource(R.string.action_close)
            is UpdateUiState.Failed -> stringResource(R.string.update_retry)
            is UpdateUiState.UpdateAvailable -> stringResource(
                if (isValidDownloadUrl(panel.url)) R.string.update_download else R.string.dialogs_view_release
            )
            else -> ""
        },
        cancelLabel = if (panel is UpdateUiState.Installing || active) null else stringResource(R.string.update_cancel),
        showButtons = !active,
        onClosed = onDismiss,
        closeOnConfirm = { !keepResult },
        onConfirm = {
            keepResult = false
            val before = current.value
            when (before) {
                is UpdateUiState.UpdateAvailable -> {
                    if (isValidDownloadUrl(before.url)) {
                        onDownload(before.version, before.changelog, before.url)
                        snapshotFlow { current.value }.first { it != before }
                        keepResult = keepPanel(awaitCompletion())
                    } else {
                        val release = "${com.imsx3d.classy.util.AppIdentity.REPO_URL}/releases"
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(release)))
                    }
                }
                is UpdateUiState.Failed -> {
                    onRetry(before.version, before.changelog, before.url)
                    snapshotFlow { current.value }.first { it != before }
                    keepResult = keepPanel(awaitCompletion())
                }
                else -> Unit
            }
        }) {
        when (panel) {
            UpdateUiState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.about_update_checking))
            }
            is UpdateUiState.Failed -> Text(stringResource(when (panel.stage) {
                UpdateFailureStage.Check -> R.string.update_check_error
                UpdateFailureStage.Download -> R.string.update_download_error
                UpdateFailureStage.Verification -> R.string.update_verification_error
                UpdateFailureStage.Installer -> R.string.update_installer_error
            }), color = colors.error)
            is UpdateUiState.Downloading -> {
                GlasenseProgressBar(panel.progress / 100f, Modifier.fillMaxWidth())
                Text(stringResource(R.string.update_downloading, panel.progress))
                ClassyU13Button(stringResource(R.string.dialogs_cancel_download), enabled = state == panel,
                    modifier = Modifier.fillMaxWidth(), neutral = true, onClick = onCancelDownload)
            }
            is UpdateUiState.UpdateAvailable -> {
                if (!isValidDownloadUrl(panel.url)) Text(stringResource(R.string.dialogs_update_not_ready), color = colors.onSurfaceVariant)
                if (panel.changelog.isNotBlank()) MarkdownChangelog(panel.changelog, colors.onSurface, colors.onSurfaceVariant)
            }
            else -> Unit
        }
    }
}

@Composable
private fun MarkdownChangelog(markdown: String, textColor: androidx.compose.ui.graphics.Color, accentColor: androidx.compose.ui.graphics.Color) {
    val body = MaterialTheme.typography.bodyMedium
    Column {
        for (block in MarkdownBlocks.parse(markdown)) {
            when (block) {
                is MarkdownBlocks.Block.Heading -> Text(
                    text = block.text,
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.labelLarge
                    }.copy(color = textColor),
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                )
                is MarkdownBlocks.Block.Bullet -> Column {
                    for (item in block.items) {
                        Row(modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 2.dp)) {
                            Text("•", style = body.copy(color = accentColor))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                inlineAnnotated(item, textColor),
                                style = body.copy(color = textColor),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                is MarkdownBlocks.Block.Paragraph -> Text(
                    text = inlineAnnotated(block.text, textColor),
                    style = body.copy(color = textColor),
                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                )
            }
        }
    }
}

internal fun inlineAnnotated(text: String, textColor: androidx.compose.ui.graphics.Color) =
    buildAnnotatedString {
        for (span in MarkdownBlocks.parseInline(text)) {
            when (span) {
                is MarkdownBlocks.Inline.Text -> append(span.text)
                is MarkdownBlocks.Inline.Bold -> {
                    val start = length
                    append(span.text)
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = textColor), start, length)
                }
                is MarkdownBlocks.Inline.Code -> {
                    val start = length
                    append(span.text)
                    addStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = textColor), start, length)
                }
                is MarkdownBlocks.Inline.Link -> {
                    val start = length
                    append(span.text)
                    addStyle(SpanStyle(fontWeight = ClassyType.calloutEmphasized.fontWeight, color = textColor), start, length)
                }
            }
        }
    }
