package com.imsx3d.classy.ui.screen.mine

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.heightIn
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.SleepyApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.data.parser.ScheduleExporter
import com.imsx3d.classy.data.parser.SleepyNativeExporter
import com.imsx3d.classy.ui.component.SectionHeader
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SupportingText
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.imsx3d.classy.ui.component.GlasenseSnackbarHost
import com.imsx3d.classy.ui.component.settingsCard

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    onBack: () -> Unit,
    viewModel: ScheduleViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val periodTablesSnapshot by viewModel.periodTablesSnapshot.collectAsState()
    val allPeriodTables = periodTablesSnapshot.orEmpty()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val periodTablesTitle = stringResource(R.string.period_tables_title)
    val periodTableNodesCount = stringResource(R.string.period_table_nodes_count)
    val exportCourseCount = stringResource(R.string.export_course_count)
    val exportStartDate = stringResource(R.string.export_start_date)
    val defaultPalette = rememberDefaultUiPalette(forScheduleDisplay = true)
    val colors = MaterialTheme.colorScheme.let { inherited ->
        defaultPalette?.let {
            it.scheduleDisplayScheme(inherited).copy(
                background = it.surfaces.base,
                surface = it.surfaces.card,
                onSurface = it.text,
                onSurfaceVariant = it.secondaryText,
                outlineVariant = it.divider,
                surfaceContainer = it.surfaces.card
            )
        } ?: inherited
    }
    val snackbarHostState = remember { SnackbarHostState() }
    var exporting by remember { mutableStateOf(false) }
    fun launchExport(action: suspend () -> Unit) {
        if (exporting) return
        exporting = true
        scope.launch {
            try { action() } finally { exporting = false }
        }
    }
    val reportExport: suspend (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    var exportTableId by rememberSaveable { mutableStateOf<Long?>(null) }
    var exportPeriodTableId by rememberSaveable { mutableStateOf<Long?>(null) }
    val effectiveId = if (exportPeriodTableId != null) null else (exportTableId ?: state.selectedTableId)
    val table = state.tables.find { it.id == effectiveId }
    val selectedPeriodTable = allPeriodTables.find { it.id == exportPeriodTableId }
    val tables = state.tables

    var loadedCourses by remember(effectiveId) { mutableStateOf<List<CourseEntity>?>(null) }
    var loadFailed by remember(effectiveId) { mutableStateOf(false) }
    var loadAttempt by remember(effectiveId) { mutableStateOf(0) }
    LaunchedEffect(effectiveId, loadAttempt) {
        val id = effectiveId ?: return@LaunchedEffect
        loadFailed = false
        try {
            SleepyApp.get().repository.observeCourses(id).collect { loadedCourses = it }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadedCourses = null
            loadFailed = true
        }
    }
    val courses = loadedCourses.orEmpty()

    var showTablePicker by rememberSaveable { mutableStateOf(false) }

    ClassyScrollingPage(
        title = stringResource(R.string.export_title),
        onBack = onBack,
        verticalSpacing = 16.dp,
        headerSurface = defaultPalette?.navigationControlSurface,
        defaultAppearanceContent = defaultPalette != null,
        containerColor = defaultPalette?.surfaces?.base ?: colors.background,
        snackbarHost = { GlasenseSnackbarHost(snackbarHostState) }
    ) {
        if (periodTablesSnapshot == null || (state.loading && table == null && exportPeriodTableId == null)) {
            item { SupportingText(stringResource(R.string.loading)) }
            return@ClassyScrollingPage
        }
        if (table == null && selectedPeriodTable == null) {
            item {
                Column {
                        SupportingText(stringResource(R.string.export_no_table))
                        if (tables.isNotEmpty() || allPeriodTables.isNotEmpty()) {
                            androidx.compose.material3.TextButton(onClick = { showTablePicker = true }) {
                                Text(stringResource(R.string.export_pick_table))
                            }
                        }
                }
            }
            return@ClassyScrollingPage
        }

        item {
            SectionHeader(
                title = stringResource(R.string.export_section_source),
                topSpacing = 0.dp
            )
        }

        item {
            val sourceName = selectedPeriodTable?.name ?: table?.name.orEmpty()
            val sourceSummary = if (selectedPeriodTable != null) {
                periodTablesTitle + " · " + periodTableNodesCount.format(selectedPeriodTable.nodesPerDay)
            } else if (loadedCourses == null) {
                stringResource(if (loadFailed) R.string.export_source_load_failed else R.string.loading)
            } else {
                "${exportCourseCount.format(courses.size)} · ${exportStartDate.format(table?.startDate.orEmpty())}"
            }
            SettingsGroupCard {
                SettingsGroupRow(
                    title = sourceName,
                    subtitle = sourceSummary,
                    onClick = if (exporting) null else ({ showTablePicker = true }),
                    trailing = {
                        Icon(
                            imageVector = Icons.Outlined.ExpandMore,
                            contentDescription = stringResource(R.string.export_pick_table),
                            tint = colors.onSurfaceVariant,
                        )
                    },
                )
            }
        }

        if (exporting) item { SupportingText(stringResource(R.string.editor_working)) }

        if (selectedPeriodTable != null) {
            item {
                Column(Modifier.fillMaxWidth().settingsCard(colors.surfaceContainer)) {
                    ExportItem(
                        icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                        title = stringResource(R.string.period_table_share_native_title),
                        subtitle = stringResource(R.string.period_table_share_native_sub),
                        onClick = {
                            launchExport {
                                exportAndShare(
                                    ctx = ctx,
                                    fileName = "classy_${selectedPeriodTable.name}_${stamp()}.txt",
                                    mime = "text/plain",
                                    content = SleepyNativeExporter.exportPeriodTableShareText(selectedPeriodTable),
                                    displayName = selectedPeriodTable.name,
                                    onResult = reportExport
                                )
                            }
                        }
                    )
                    ExportRowDivider()
                    ExportItem(
                        icon = Icons.Outlined.Code,
                        title = stringResource(R.string.period_table_share_json_title),
                        subtitle = stringResource(R.string.period_table_share_json_sub),
                        onClick = {
                            launchExport {
                                exportAndShare(
                                    ctx = ctx,
                                    fileName = "classy_${selectedPeriodTable.name}_${stamp()}.json",
                                    mime = "application/json",
                                    content = SleepyNativeExporter.exportPeriodTableJson(selectedPeriodTable),
                                    displayName = selectedPeriodTable.name,
                                    onResult = reportExport
                                )
                            }
                        }
                    )
                }
            }
        } else if (table != null && loadedCourses == null) {
            item {
                if (loadFailed) androidx.compose.material3.TextButton(onClick = { loadAttempt++ }) {
                    Text(stringResource(R.string.holiday_data_retry))
                } else androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        } else if (table != null) {
        item {
            SectionHeader(
                title = stringResource(R.string.export_section_formats),
                topSpacing = 12.dp
            )
        }
        item {
            Column(Modifier.fillMaxWidth().settingsCard(colors.surfaceContainer)) {
                ExportItem(
                    icon = Icons.AutoMirrored.Outlined.InsertDriveFile,
                    title = stringResource(R.string.export_json_title),
                    subtitle = stringResource(R.string.export_json_subtitle),
                    onClick = {
                        launchExport {
                            exportAndShare(
                                ctx = ctx,
                                fileName = "classy_${table.name}_${stamp()}.json",
                                mime = "application/json",
                                content = ScheduleExporter.exportWakeUpJson(table, courses),
                                displayName = table.name,
                                onResult = reportExport
                            )
                        }
                    }
                )
                ExportRowDivider()
                ExportItem(
                    icon = Icons.AutoMirrored.Outlined.TextSnippet,
                    title = stringResource(R.string.export_share_title),
                    subtitle = stringResource(R.string.export_share_subtitle),
                    onClick = {
                        launchExport {
                            shareText(
                                ctx = ctx,
                                content = ScheduleExporter.exportWakeUpShareText(table, courses),
                                subject = table.name,
                                onResult = reportExport
                            )
                        }
                    }
                )
                ExportRowDivider()
                ExportItem(
                    icon = Icons.Outlined.CalendarMonth,
                    title = stringResource(R.string.export_ics_title),
                    subtitle = stringResource(R.string.export_ics_subtitle),
                    onClick = {
                        launchExport {
                            exportAndShare(
                                ctx = ctx,
                                fileName = "classy_${table.name}_${stamp()}.ics",
                                mime = "text/calendar",
                                content = ScheduleExporter.exportIcs(table, courses, com.imsx3d.classy.util.AppPrefs.getHolidayTransfers(ctx, table.id)),
                                displayName = table.name,
                                onResult = reportExport
                            )
                        }
                    }
                )
                ExportRowDivider()
                ExportItem(
                    icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                    title = stringResource(R.string.export_option_classy_title),
                    subtitle = stringResource(R.string.export_option_classy_subtitle),
                    onClick = {
                        launchExport {
                            exportAndShare(
                                ctx = ctx,
                                fileName = "classy_${table.name}_${stamp()}.txt",
                                mime = "text/plain",
                                content = SleepyNativeExporter.exportFile(
                                    table.name, table.startDate, table.maxWeek, table.nodesPerDay,
                                    table.timeJson, courses,
                                    periodTable = state.tables
                                        .firstOrNull { it.id == table.id }
                                        ?.periodTableId
                                        ?.let { boundId -> allPeriodTables.find { it.id == boundId } }
                                        ?.let {
                                            SleepyNativeExporter.PeriodTableExport(
                                                id = it.id, name = it.name,
                                                nodesPerDay = it.nodesPerDay, timeJson = it.timeJson
                                            )
                                        }
                                ),
                                displayName = table.name,
                                onResult = reportExport
                            )
                        }
                    }
                )
            }
        }
        }
    }

    if (showTablePicker) {
        val initial = exportPeriodTableId?.let { "period:$it" } ?: "table:$effectiveId"
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initial, initiallyOpen = true)
        val options = tables.map { table ->
            com.imsx3d.classy.ui.classy.ClassySheetOption("table:${table.id}", table.name,
                if (table.id == state.selectedTableId) stringResource(R.string.export_current_table_badge) else null)
        } + allPeriodTables.map { period ->
            com.imsx3d.classy.ui.classy.ClassySheetOption("period:${period.id}", period.name,
                stringResource(R.string.period_tables_title))
        }
        com.imsx3d.classy.ui.classy.ClassySheet.List(dialog,
            title = stringResource(R.string.export_pick_table), options = options,
            onSelected = { selected ->
                val value = selected.single()
                val id = value.substringAfter(':').toLong()
                if (value.startsWith("period:")) { exportPeriodTableId = id; exportTableId = null }
                else { exportTableId = id; exportPeriodTableId = null }
            }, onClosed = { showTablePicker = false })
    }
}

private val ExportRowInset = 16.dp
private val ExportIconSize = 24.dp

@Composable
private fun ExportItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val iconColor = LocalDefaultUiPalette.current?.secondaryText ?: MaterialTheme.colorScheme.onSurfaceVariant
    SettingsGroupRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 64.dp),
        horizontalPadding = ExportRowInset,
        leading = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(ExportIconSize),
                tint = iconColor,
            )
        },
    )
}

@Composable
private fun ExportRowDivider() {
    val foreground = LocalDefaultUiPalette.current?.secondaryText ?: MaterialTheme.colorScheme.onSurfaceVariant
    HorizontalDivider(
        modifier = Modifier.padding(start = ExportRowInset + ExportIconSize + 8.dp, end = ExportRowInset),
        thickness = 1.dp,
        color = foreground.copy(alpha = SleepyTheme.Alpha.hairline),
    )
}

internal fun stamp(): String =
    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

internal suspend fun exportAndShare(
    ctx: android.content.Context,
    fileName: String,
    mime: String,
    content: String,
    displayName: String,
    onResult: suspend (String) -> Unit
): Boolean =
    withContext(Dispatchers.IO) {
        val uri = withContext(Dispatchers.IO) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                writeToDownloads(ctx, fileName, mime, content)
            } else {
                writeToCacheViaFileProvider(ctx, fileName, content)
            }
        }
        if (uri == null) {
            withContext(Dispatchers.Main) {
                onResult(ctx.getString(R.string.export_failed))
            }
            return@withContext false
        }
        withContext(Dispatchers.Main) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, displayName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val opened = openShareChooser(ctx, send)
            val result = when {
                !opened && android.os.Build.VERSION.SDK_INT >= 29 -> ctx.getString(R.string.export_saved_share_failed, fileName)
                !opened -> ctx.getString(R.string.export_share_failed)
                android.os.Build.VERSION.SDK_INT >= 29 -> ctx.getString(R.string.export_saved_to, fileName)
                else -> null
            }
            result?.let { onResult(it) }
            opened
        }
    }

@androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.Q)
private fun writeToDownloads(
    ctx: android.content.Context,
    fileName: String,
    mime: String,
    content: String
): android.net.Uri? {
    val resolver = ctx.contentResolver
    var pendingUri: android.net.Uri? = null
    return try {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(android.provider.MediaStore.Downloads.MIME_TYPE, mime)
            put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/Classy")
            put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
        }
        val collection = android.provider.MediaStore.Downloads.getContentUri(
            android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY
        )
        val uri = resolver.insert(collection, values) ?: return null
        pendingUri = uri
        val output = resolver.openOutputStream(uri) ?: error("No export output stream")
        output.use { os -> os.write(content.toByteArray(Charsets.UTF_8)) }
        values.clear()
        values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
        check(resolver.update(uri, values, null, null) > 0) { "Export was not published" }
        uri
    } catch (e: Exception) {
        pendingUri?.let { uri -> runCatching { resolver.delete(uri, null, null) } }
        android.util.Log.e("ExportScreen", "writeToDownloads failed", e)
        null
    }
}

private fun writeToCacheViaFileProvider(
    ctx: android.content.Context,
    fileName: String,
    content: String
): android.net.Uri? {
    return try {
        val dir = java.io.File(ctx.cacheDir, "exports").apply { mkdirs() }
        val file = java.io.File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    } catch (e: Exception) {
        android.util.Log.e("ExportScreen", "writeToCacheViaFileProvider failed", e)
        null
    }
}

internal suspend fun shareText(
    ctx: android.content.Context,
    content: String,
    subject: String,
    onResult: suspend (String) -> Unit
): Boolean {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, content)
        putExtra(Intent.EXTRA_SUBJECT, subject)
    }
    return withContext(Dispatchers.Main) {
        val opened = openShareChooser(ctx, intent)
        if (!opened) onResult(ctx.getString(R.string.export_share_failed))
        opened
    }
}

private fun openShareChooser(ctx: android.content.Context, intent: Intent): Boolean = try {
    ctx.startActivity(Intent.createChooser(intent, ctx.getString(R.string.export_share_chooser)))
    true
} catch (_: android.content.ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
