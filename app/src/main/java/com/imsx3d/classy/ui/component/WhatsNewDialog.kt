package com.imsx3d.classy.ui.component

import android.util.AtomicFile
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.BuildConfig
import com.imsx3d.classy.R
import com.imsx3d.classy.util.ReleaseNotes
import com.imsx3d.classy.util.ReleaseNotesPolicy
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WhatsNewDialog(onManualClose: (() -> Unit)? = null) {
    val context = LocalContext.current.applicationContext
    val locale = LocalConfiguration.current.locales[0]
    var notes by remember { mutableStateOf<ReleaseNotes?>(null) }
    val marker = remember { AtomicFile(File(context.noBackupFilesDir, "release-notes-version")) }
    suspend fun acknowledge() = withContext(Dispatchers.IO) {
        val stream = marker.startWrite()
        try {
            stream.write(BuildConfig.VERSION_CODE.toString().toByteArray(Charsets.UTF_8))
            marker.finishWrite(stream)
        } catch (error: Exception) {
            marker.failWrite(stream)
            throw error
        }
    }
    LaunchedEffect(locale) {
        try {
            val pending = withContext(Dispatchers.IO) {
                val acknowledged = runCatching { marker.readFully().toString(Charsets.UTF_8).trim().toLongOrNull() }.getOrNull()
                @Suppress("DEPRECATION")
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                val updated = info.lastUpdateTime > info.firstInstallTime
                if (onManualClose != null || ReleaseNotesPolicy.shouldShow(BuildConfig.VERSION_CODE.toLong(), acknowledged, updated)) {
                    context.assets.open("release-notes.json").bufferedReader().use { ReleaseNotes.parse(it.readText(), locale) }
                } else {
                    if (acknowledged == null) acknowledge()
                    null
                }
            }
            notes = pending
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            onManualClose?.invoke()
            Log.e("WhatsNew", "Could not load release notes", error)
        }
    }
    notes?.let { release ->
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.whats_new_title, release.versionName),
            confirmLabel = stringResource(R.string.whats_new_done), cancelLabel = null,
            onConfirm = { if (onManualClose == null) acknowledge() },
            onClosed = { notes = null; onManualClose?.invoke() }) {
            release.items.forEach { item ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(item, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
