package com.imsx3d.classy.diagnostics

import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.core.content.FileProvider
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyButton
import com.imsx3d.classy.ui.classy.ClassyButtonStyle
import com.imsx3d.classy.ui.classy.ClassyDialog
import com.imsx3d.classy.ui.classy.rememberClassyOverlayState
import com.imsx3d.classy.ui.component.*
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.util.AppIdentity
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.io.File

class DiagnosticsActivity : ComponentActivity() {
    companion object {
        fun open(context: Context, problem: DiagnosticProblem = DiagnosticProblem.OTHER, token: String? = null, newSchool: Boolean = false) {
            context.startActivity(Intent(context, DiagnosticsActivity::class.java).putExtra("problem",problem.name)
                .putExtra("capture",token).putExtra("newSchool",newSchool))
        }
    }
    private val night = mutableIntStateOf(Configuration.UI_MODE_NIGHT_UNDEFINED)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapDefault(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.imsx3d.classy.ui.nav.TaskActivityTransitions.install(this)
        night.intValue=resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        enableEdgeToEdge()
        setContent {
            val dark=AppPrefs.isDarkMode(this,night.intValue==Configuration.UI_MODE_NIGHT_YES)
            SleepyThemeProvider(darkTheme=dark,themeKey=AppPrefs.getThemeKey(this)) {
                DiagnosticsScreen(runCatching { DiagnosticProblem.valueOf(intent.getStringExtra("problem").orEmpty()) }.getOrDefault(DiagnosticProblem.OTHER),
                    intent.getStringExtra("capture"),intent.getBooleanExtra("newSchool",false),::finish)
            }
        }
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig);night.intValue=newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
    }
    override fun onDestroy() {
        if(isFinishing) intent.getStringExtra("capture")?.let(DiagnosticImportBridge::remove)
        super.onDestroy()
    }
    override fun finish() { super.finish();com.imsx3d.classy.ui.nav.TaskActivityTransitions.afterFinish(this) }
}

@Composable
fun DiagnosticsScreen(initial: DiagnosticProblem, captureToken: String?, newSchool: Boolean, onBack: () -> Unit) {
    val context=LocalContext.current
    val palette = rememberDefaultUiPalette(forScheduleDisplay = true)
    val defaultUi = palette != null
    val scope=rememberCoroutineScope()
    var kind by rememberSaveable { mutableStateOf(initial.name) }
    var note by rememberSaveable { mutableStateOf("") }
    var images by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var capturePath by rememberSaveable { mutableStateOf<String?>(null) }
    var captureAttempt by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var previewEntries by remember { mutableStateOf<Map<String, ByteArray>?>(null) }
    var captureBusy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    var checkedDatabase by remember { mutableStateOf(false) }
    var baseEntries by remember { mutableStateOf<Map<String,ByteArray>?>(null) }
    var environment by remember { mutableStateOf<Pair<DiagnosticLogSnapshot,String>?>(null) }
    var encodedImages by remember { mutableStateOf<Map<String,ByteArray>>(emptyMap()) }
    var importBytes by remember { mutableStateOf<ByteArray?>(null) }
    var preparedKind by remember { mutableStateOf<String?>(null) }
    val waitingForCapture = kind == DiagnosticProblem.IMPORT.name && capturePath == null &&
        DiagnosticImportBridge.available(captureToken) && !failure
    val prepared = remember(baseEntries, note, kind, preparedKind, waitingForCapture, captureBusy, images, encodedImages, capturePath, importBytes) {
        baseEntries?.takeIf {
            preparedKind == kind && !waitingForCapture && !captureBusy && images.all(encodedImages::containsKey) &&
                (kind != DiagnosticProblem.IMPORT.name || capturePath == null || importBytes != null)
        }?.let { DiagnosticPackage.withNote(it, note) }
    }
    val instructions=stringResource(R.string.diag_instructions,AppIdentity.FEEDBACK_QQ_GROUP)
    val problemTitles=listOf(R.string.diag_import,R.string.diag_reminder,R.string.diag_widget,R.string.diag_display,R.string.diag_crash,R.string.diag_data,R.string.diag_other)
    fun copy(number: String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("QQ",number))
        Toast.makeText(context,context.getString(R.string.diag_group_copied),Toast.LENGTH_SHORT).show()
    }
    val discard=rememberClassyOverlayState()
    var exitAfterDiscard by remember { mutableStateOf(false) }
    fun requestBack() {
        if(!busy && !captureBusy && !exitAfterDiscard) {
            if(note.isNotBlank() || images.isNotEmpty()) discard.open() else onBack()
        }
    }
    val backCallback=rememberDiagnosticBackCallback(busy || captureBusy || exitAfterDiscard || note.isNotBlank() || images.isNotEmpty()) { requestBack() }
    fun updateBackProtection() {
        backCallback.isEnabled=busy || captureBusy || exitAfterDiscard || note.isNotBlank() || images.isNotEmpty()
    }
    fun exportPackage() {
        if(prepared==null || busy || captureBusy || preparedKind != kind || images.any { it !in encodedImages }) return
        val exportEntries = prepared ?: return
        busy=true;failure=false;updateBackProtection()
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
                    dir.listFiles().orEmpty().filter {
                        System.currentTimeMillis() - it.lastModified() > 86400000 && it.absolutePath != capturePath
                    }.forEach { it.delete() }
                    val output = File.createTempFile("Classy-feedback-", ".zip", dir)
                    try {
                        output.writeBytes(DiagnosticPackage.zip(exportEntries))
                        output
                    } catch (error: Exception) {
                        output.delete()
                        throw error
                    }
                }
                val uri=FileProvider.getUriForFile(context,"${context.packageName}.fileprovider",file)
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/zip")
                    .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .apply { clipData=ClipData.newRawUri("logs",uri) },context.getString(R.string.diag_share)))
            } catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch(_: Exception) { failure=true }
            finally { busy=false;updateBackProtection() }
        }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(3)) { uris ->
        images=ArrayList((images+uris.map { it.toString() }).distinct().take(3))
        updateBackProtection()
    }
    LaunchedEffect(kind,captureToken,captureAttempt) {
        if(kind==DiagnosticProblem.IMPORT.name && capturePath==null && DiagnosticImportBridge.available(captureToken)) {
            captureBusy=true;failure=false;updateBackProtection()
            try {
                val bytes=DiagnosticImportBridge.capture(requireNotNull(captureToken))
                if(bytes!=null) capturePath=withContext(Dispatchers.IO) {
                    File(context.cacheDir,"diagnostics").apply { mkdirs() }.let { dir ->
                        File.createTempFile("capture-",".zip",dir).apply { writeBytes(bytes) }.absolutePath
                    }
                } else failure=true
            } catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch(_: Exception) { failure=true }
            finally { captureBusy=false;updateBackProtection() }
        }
    }
    LaunchedEffect(captureAttempt) {
        try {
            environment=withContext(Dispatchers.IO) {
                if(!checkedDatabase) { Diagnostics.checkDatabase();checkedDatabase=true }
                Diagnostics.logSnapshot() to DiagnosticEnvironment.snapshot(context)
            }
        } catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch(_: Exception) { failure=true }
    }
    LaunchedEffect(images.toList(),captureAttempt) {
        val selectedImages=images.toList()
        try {
            val previous=encodedImages
            encodedImages=withContext(Dispatchers.IO) { selectedImages.associateWith { source ->
                previous[source] ?: run {
                    val uri=android.net.Uri.parse(source)
                    val bounds=android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds=true }
                    context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it,null,bounds) }
                    require(bounds.outWidth>0 && bounds.outHeight>0)
                    val options=android.graphics.BitmapFactory.Options().apply {
                        var sample=1;while(bounds.outWidth/sample>2048 || bounds.outHeight/sample>2048) sample*=2;inSampleSize=sample
                    }
                    val bitmap=requireNotNull(context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it,null,options) })
                    java.io.ByteArrayOutputStream().also { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,it);bitmap.recycle() }.toByteArray()
                }
            } }
        } catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch(_: Exception) { failure=true }
    }
    LaunchedEffect(capturePath,captureAttempt) {
        val path=capturePath
        try {
            importBytes=withContext(Dispatchers.IO) { path?.let { File(it).readBytes() } }
        } catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch(_: Exception) { failure=true }
    }
    LaunchedEffect(environment,kind,encodedImages,images.toList(),importBytes,instructions,captureBusy) {
        baseEntries=null
        val source=environment ?: return@LaunchedEffect
        if(captureBusy || images.any { it !in encodedImages }) return@LaunchedEffect
        if(kind==DiagnosticProblem.IMPORT.name && capturePath!=null && importBytes==null) return@LaunchedEffect
        baseEntries=DiagnosticPackage.entries(source.first,source.second,"",
            if(kind==DiagnosticProblem.IMPORT.name) importBytes else null,images.map { encodedImages.getValue(it) },instructions,skippedLineText={ context.getString(R.string.diag_corrupt_lines,it) })
        preparedKind = kind
    }
    ClassyScrollingPage(title=stringResource(R.string.diag_title),onBack={ requestBack()},
        containerColor = palette?.surfaces?.base ?: MaterialTheme.colorScheme.background,
        defaultAppearanceContent = defaultUi, verticalSpacing=12.dp,bottomCTA={
            ClassyButton(stringResource(if(busy) R.string.diag_preparing else R.string.diag_share),
                onClick=::exportPackage,modifier=Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp),
                enabled=prepared!=null && !busy && !captureBusy)
        }) {
        item {
            SectionHeader(stringResource(R.string.diag_problem), topSpacing = 0.dp)
            SettingsGroupCard {
                Column(Modifier.selectableGroup()) {
                    DiagnosticProblem.entries.forEachIndexed { index, problem ->
                        if (index > 0) SettingsRowDivider()
                        val selectedProblem = kind == problem.name
                        SettingsGroupRow(title = stringResource(problemTitles[index]),
                            onClick = if (busy || captureBusy) null else { { if (!busy && !captureBusy) kind = problem.name } },
                            modifier = Modifier.semantics { selected = selectedProblem; role = Role.RadioButton },
                            trailing = {
                                if (!defaultUi) RadioButton(selectedProblem, onClick = null, enabled = !busy && !captureBusy)
                                else if (selectedProblem) Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            })
                    }
                }
            }
        }
        item {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                SectionHeader(stringResource(R.string.diag_note),topSpacing=0.dp)
                Column(
                    Modifier.fillMaxWidth().then(if (defaultUi) Modifier else
                        Modifier.settingsCard(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp)),
                    verticalArrangement=Arrangement.spacedBy(8.dp)
                ) {
                    val host = palette?.surfaces?.base ?: MaterialTheme.colorScheme.surfaceContainer
                    androidx.compose.runtime.CompositionLocalProvider(com.imsx3d.classy.ui.theme.LocalFieldHost provides host) {
                        TextField(value=note,onValueChange={ if(it.length<=4000) note=it;updateBackProtection() },enabled=!busy,
                            placeholder={ Text(stringResource(R.string.diag_note_hint)) },modifier=Modifier.fillMaxWidth(),minLines=3,
                            shape=com.imsx3d.classy.ui.theme.SleepyTheme.fieldShape,
                            colors=com.imsx3d.classy.ui.theme.SleepyTheme.fieldColors())
                    }
                    ClassyButton(stringResource(R.string.diag_attach,images.size),{ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },style=ClassyButtonStyle.Secondary,enabled=!busy && images.size<3)
                    if(images.isNotEmpty()) ClassyButton(stringResource(R.string.diag_remove_images),{ images=arrayListOf();updateBackProtection() },style=ClassyButtonStyle.Text,enabled=!busy)
                }
            }
        }
        item {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                SectionHeader(stringResource(R.string.diag_contents),topSpacing=0.dp)
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    val progress = if (captureBusy) DiagnosticImportBridge.progress(captureToken) else null
                    if (progress != null) {
                        Text(stringResource(progress.stage.labelRes))
                        Text(stringResource(R.string.jw_diag_progress_step,progress.stepsDone+1,progress.totalCount))
                        com.imsx3d.classy.ui.component.GlasenseProgressBar(progress = progress.percent/100f,modifier=Modifier.fillMaxWidth())
                        Text(stringResource(R.string.jw_diag_progress_percent,progress.percent))
                    }
                    if (progress == null && (captureBusy || prepared == null && !failure)) {
                        Text(stringResource(R.string.diag_preparing), style = MaterialTheme.typography.bodyMedium)
                    }
                    prepared?.let { entries ->
                        ClassyButton(stringResource(R.string.diag_preview_contents), {
                            previewEntries = entries
                        }, style = ClassyButtonStyle.Secondary, enabled = !busy)
                        val rows = diagnosticContentRows(context, entries)
                        SettingsGroupCard {
                            rows.forEachIndexed { index, (name, size) ->
                                if (index > 0) SettingsRowDivider()
                                SettingsGroupRow(title = stringResource(R.string.diag_file_size, name, size),
                                    titleStyle = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if(kind==DiagnosticProblem.IMPORT.name && !waitingForCapture && !captureBusy && capturePath==null) {
                        Text(stringResource(R.string.diag_no_capture), style = MaterialTheme.typography.bodyMedium)
                    }
                    if(failure) {
                        Text(stringResource(R.string.diag_failed),color=MaterialTheme.colorScheme.error,
                            modifier = Modifier)
                        ClassyButton(stringResource(R.string.diag_retry),{
                            if (!busy && !captureBusy && failure) { failure=false;captureAttempt++ }
                        },style=ClassyButtonStyle.Secondary, enabled = !busy && !captureBusy)
                    }
                    val includesTeachingPages = kind == DiagnosticProblem.IMPORT.name &&
                        (waitingForCapture || captureBusy || capturePath != null)
                    Text(stringResource(if(includesTeachingPages) R.string.diag_privacy_import else R.string.diag_privacy),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    ClassyButton(stringResource(R.string.diag_private_report), {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(AppIdentity.REPO_URL + "/security/advisories/new")))
                        }.onFailure { failure = true }
                    }, style = ClassyButtonStyle.Text)
                    Text(stringResource(R.string.diag_private_report_detail), style = MaterialTheme.typography.bodySmall)
                    ClassyButton(stringResource(R.string.diag_send_group,AppIdentity.FEEDBACK_QQ_GROUP),{copy(AppIdentity.FEEDBACK_QQ_GROUP)},style=ClassyButtonStyle.Text)
                }
            }
        }
    }
    previewEntries?.let { entries ->
        DiagnosticPreview(entries, onClose = { previewEntries = null })
    }
    ClassyDialog(discard,title=stringResource(R.string.diag_discard_title),
        confirmLabel=stringResource(R.string.diag_discard),onConfirm={ exitAfterDiscard=true },
        onClosed={ if(exitAfterDiscard) onBack();exitAfterDiscard=false },
        body=stringResource(R.string.diag_discard_body),cancelLabel=stringResource(R.string.diag_keep_editing))
}

@Composable
private fun rememberDiagnosticBackCallback(enabled: Boolean, onBack: () -> Unit): androidx.activity.OnBackPressedCallback {
    val currentBack by rememberUpdatedState(onBack)
    val callback=remember { object : androidx.activity.OnBackPressedCallback(enabled) {
        override fun handleOnBackPressed() { currentBack() }
    } }
    val dispatcher=checkNotNull(androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
    val lifecycleOwner=androidx.lifecycle.compose.LocalLifecycleOwner.current
    SideEffect { callback.isEnabled=enabled }
    DisposableEffect(dispatcher,lifecycleOwner,callback) {
        dispatcher.addCallback(lifecycleOwner,callback)
        onDispose { callback.remove() }
    }
    return callback
}

internal fun diagnosticContentRows(context: Context, entries: Map<String,ByteArray>): List<Pair<String,String>> {
    fun size(bytes: Long): String = if(bytes>=1024*1024) String.format(java.util.Locale.ROOT,"%.1f MB",bytes/1048576.0)
        else "${maxOf(1,(bytes+1023)/1024)} KB"
    return buildList {
        val logs=entries.filterKeys { it.startsWith("events/") }
        if(logs.isNotEmpty()) add(context.getString(R.string.diag_logs_label) to size(logs.values.sumOf { it.size.toLong() }))
        for((path,title) in listOf("environment.json" to R.string.diag_environment_label,"teaching-system.zip" to R.string.diag_import_label))
            entries[path]?.let { add(context.getString(title) to size(it.size.toLong())) }
        entries["说明.txt"]?.let { add(context.getString(R.string.diag_instructions_label) to size(it.size.toLong())) }
        entries["note.txt"]?.let { add(context.getString(R.string.diag_note_label) to size(it.size.toLong())) }
        val shots=entries.filterKeys { it.startsWith("screenshots/") }
        if(shots.isNotEmpty()) add(context.getString(R.string.diag_images_label,shots.size) to size(shots.values.sumOf { it.size.toLong() }))
    }
}
