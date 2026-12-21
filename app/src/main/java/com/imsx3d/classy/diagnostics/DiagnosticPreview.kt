package com.imsx3d.classy.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyButton
import com.imsx3d.classy.ui.classy.ClassyButtonStyle
import com.imsx3d.classy.ui.classy.ClassyDialog
import com.imsx3d.classy.ui.classy.rememberClassyOverlayState
import com.imsx3d.classy.ui.component.SettingsGroupRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun DiagnosticPreview(entries: Map<String, ByteArray>, onClose: () -> Unit) {
    val context = LocalContext.current
    val overlay = rememberClassyOverlayState()
    var archives by remember { mutableStateOf(listOf(entries)) }
    var selected by remember { mutableStateOf<String?>(null) }
    var failure by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    val current = archives.last()
    val bytes = selected?.let(current::get)
    val image = remember(bytes) {
        if (selected?.endsWith(".jpg") == true && bytes != null) {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } else null
    }
    val text = remember(bytes) { if (image == null && selected?.endsWith(".zip") != true) bytes?.toString(Charsets.UTF_8) else null }
    LaunchedEffect(Unit) { overlay.open() }
    LaunchedEffect(selected) {
        if (selected?.endsWith(".zip") == true && bytes != null) {
            loading = true
            try {
                val nested = withContext(Dispatchers.IO) { DiagnosticPackage.previewArchive(bytes) }
                archives = archives + listOf(nested)
                selected = null
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                selected = null
                failure = true
            } finally { loading = false }
        }
    }
    ClassyDialog(overlay, title = selected ?: stringResource(R.string.diag_preview_contents),
        confirmLabel = stringResource(R.string.diag_preview_close), onConfirm = {},
        cancelLabel = null, onClosed = onClose) {
        if (selected != null || archives.size > 1) {
            ClassyButton(stringResource(R.string.diag_preview_back), {
                if (selected != null) selected = null else archives = archives.dropLast(1)
                failure = false
            }, style = ClassyButtonStyle.Text, enabled = !loading)
        }
        if (failure) Text(stringResource(R.string.diag_failed))
        if (loading) Text(stringResource(R.string.diag_preparing))
        else if (bytes != null) {
            if (image != null) {
                Image(image, contentDescription = selected,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp))
            } else if (text != null) {
                ClassyButton(stringResource(R.string.diag_copy), {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText(selected, text))
                    android.widget.Toast.makeText(context, R.string.diag_copied, android.widget.Toast.LENGTH_SHORT).show()
                }, style = ClassyButtonStyle.Text)
                if (text.length > 100_000) Text(stringResource(R.string.diag_preview_truncated))
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                    item { SelectionContainer { Text(text.take(100_000)) } }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                items(current.keys.toList()) { path ->
                    SettingsGroupRow(title = path, onClick = { selected = path; failure = false })
                }
            }
        }
    }
}
