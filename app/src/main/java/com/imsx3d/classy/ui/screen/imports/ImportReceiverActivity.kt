package com.imsx3d.classy.ui.screen.imports

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.imsx3d.classy.MainActivity
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyButton
import com.imsx3d.classy.ui.classy.ClassyButtonStyle
import com.imsx3d.classy.ui.classy.ClassySpace
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.BoundedImportReader
import com.imsx3d.classy.util.LocaleHelper
import com.imsx3d.classy.util.PendingImportStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

class ImportReceiverActivity : ComponentActivity() {

    private val error = mutableStateOf<Int?>(null)
    private val handoffToken = mutableStateOf<String?>(null)
    private var readJob: Job? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapDefault(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestWindowFeature(Window.FEATURE_NO_TITLE)
        onBackPressedDispatcher.addCallback(this) { finish() }
        val uri = externalScheduleUri(intent)
        val sharedText = externalScheduleText(intent)
        handoffToken.value = savedInstanceState?.getString(STATE_HANDOFF_TOKEN)
            ?.takeIf { it == PendingImportStore.active(this) }
        error.value = savedInstanceState?.getInt(STATE_ERROR)?.takeUnless { it == 0 }
            ?: if (intent?.action == Intent.ACTION_SEND_MULTIPLE) R.string.external_import_error_multiple
            else R.string.external_import_error_no_uri.takeIf { uri == null && sharedText == null }
        setContent {
            val systemDark = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            SleepyThemeProvider(darkTheme = AppPrefs.isDarkMode(this, systemDark), themeKey = AppPrefs.getThemeKey(this)) {
                Box(
                    Modifier.fillMaxSize().background(ClassyTheme.colors.page)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                    contentAlignment = Alignment.Center
                ) {
                    val failure = error.value
                    Column(
                        Modifier.widthIn(max = ClassyLayout.readingWidth)
                            .verticalScroll(rememberScrollState()).padding(ClassySpace.page),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)
                    ) {
                        Text(
                            stringResource(if (failure == null) R.string.external_import_reading else R.string.external_import_error_title),
                            Modifier,
                            color = ClassyTheme.colors.contentPrimary,
                            style = ClassyType.title,
                            textAlign = TextAlign.Center
                        )
                        if (failure != null) {
                            Text(stringResource(failure), color = ClassyTheme.colors.contentSecondary,
                                style = ClassyType.body, textAlign = TextAlign.Center)
                        }
                        if (failure != null && handoffToken.value == null && (uri != null || sharedText != null)) {
                            ClassyButton(stringResource(R.string.external_import_retry_read), onClick = {
                                error.value = null
                                recreate()
                            })
                        }
                        ClassyButton(stringResource(if (failure == null) R.string.cancel else R.string.ok),
                            onClick = ::finish,
                            enabled = handoffToken.value == null,
                            style = if (failure == null) ClassyButtonStyle.Secondary else ClassyButtonStyle.Primary)
                    }
                }
            }
        }

        if ((uri == null && sharedText == null) || error.value != null) return

        readJob = lifecycleScope.launch {
            var pendingToken: String? = null
            var forwarded = handoffToken.value != null
            try {
                val token = handoffToken.value ?: run {
                    val text = runInterruptible(Dispatchers.IO) {
                        if (uri != null) contentResolver.openInputStream(uri)?.use {
                            BoundedImportReader.read(it)
                        } else sharedText?.let { boundedSharedScheduleText(it) }
                    }
                    if (text == null) {
                        error.value = R.string.external_import_error_unreadable
                        return@launch
                    }
                    if (text.isBlank()) {
                        error.value = R.string.external_import_error_empty
                        return@launch
                    }

                    withContext(Dispatchers.IO) {
                        ensureActive()
                        PendingImportStore.save(this@ImportReceiverActivity, text).also { pendingToken = it }
                    }.also { saved ->
                        MainActivity.startedImportHost?.prepareExternalCanvas(saved)?.let { frame ->
                            forwarded = true
                            handoffToken.value = saved
                            frame.await()
                        }
                    }
                }
                val forward = Intent(this@ImportReceiverActivity, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_FROM_IMPORT_RECEIVER, true)
                    putExtra(EXTRA_IMPORT_TOKEN, token)
                }
                lifecycle.withResumed {
                    if (token == PendingImportStore.active(this@ImportReceiverActivity)) {
                        startActivity(forward)
                        forwarded = true
                    }
                }
                readJob = null
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                android.util.Log.e("Classy", "external import failed", e)
                handoffToken.value = null
                error.value = R.string.external_import_error_unreadable
            } finally {
                val orphan = pendingToken
                if (!forwarded && orphan != null) withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { PendingImportStore.discard(this@ImportReceiverActivity, orphan) }
                        .onFailure { android.util.Log.e("Classy", "external import draft cleanup failed", it) }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        error.value?.let { outState.putInt(STATE_ERROR, it) }
        handoffToken.value?.let { outState.putString(STATE_HANDOFF_TOKEN, it) }
    }

    override fun finish() {
        if (handoffToken.value != null && readJob != null) return
        readJob?.cancel()
        super.finish()
    }

    companion object {
        private const val STATE_ERROR = "receiver_error"
        private const val STATE_HANDOFF_TOKEN = "receiver_handoff_token"
        const val EXTRA_FROM_IMPORT_RECEIVER = "extra_from_import_receiver"
        const val EXTRA_IMPORT_TOKEN = "extra_import_token"
        const val EXTRA_IMPORT_TEXT = "extra_import_text"
    }
}
