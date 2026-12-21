package com.imsx3d.classy.ui.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Share
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.data.parser.ScheduleExporter
import com.imsx3d.classy.data.parser.SleepyNativeExporter
import com.imsx3d.classy.ui.classy.ClassySheet
import com.imsx3d.classy.ui.classy.ClassySheetAction
import com.imsx3d.classy.ui.classy.rememberClassyOverlayState
import com.imsx3d.classy.ui.screen.mine.exportAndShare
import com.imsx3d.classy.ui.screen.mine.shareText
import com.imsx3d.classy.ui.screen.mine.stamp
import com.imsx3d.classy.ui.theme.LocalSurfaceLadder
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import kotlinx.coroutines.launch

@Composable
fun ShareScheduleSheet(
    table: TimeTableEntity,
    courses: List<CourseEntity>,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val actions = listOf(
        com.imsx3d.classy.ui.classy.ClassySheetAction("json", stringResource(R.string.export_json_title), stringResource(R.string.export_json_subtitle), Icons.Outlined.Code),
        com.imsx3d.classy.ui.classy.ClassySheetAction("text", stringResource(R.string.export_share_title), stringResource(R.string.export_share_subtitle), Icons.Outlined.Share),
        com.imsx3d.classy.ui.classy.ClassySheetAction("ics", stringResource(R.string.export_ics_title), stringResource(R.string.export_ics_subtitle), Icons.Outlined.CalendarMonth),
        ClassySheetAction(
            "native",
            stringResource(R.string.export_option_classy_title),
            stringResource(R.string.share_timetable_classy_subtitle),
            Icons.AutoMirrored.Outlined.DriveFileMove,
        ),
    )
    ShareFormatSheet(stringResource(R.string.share_sheet_title), actions, onDismiss) { action, report ->
        when (action) {
            "json" -> exportAndShare(ctx, "classy_${table.name}_${stamp()}.json", "application/json",
                ScheduleExporter.exportWakeUpJson(table, courses), table.name, report)
            "text" -> shareText(ctx, ScheduleExporter.exportWakeUpShareText(table, courses), table.name, report)
            "ics" -> exportAndShare(ctx, "classy_${table.name}_${stamp()}.ics", "text/calendar",
                ScheduleExporter.exportIcs(table, courses, com.imsx3d.classy.util.AppPrefs.getHolidayTransfers(ctx, table.id)), table.name, report)
            "native" -> shareText(ctx, SleepyNativeExporter.exportShareText(table.name, table.startDate,
                table.maxWeek, table.nodesPerDay, table.timeJson, courses), table.name, report)
            else -> error("Unsupported share action: $action")
        }
    }
}

@Composable
internal fun ShareFormatSheet(
    title: String,
    actions: List<ClassySheetAction>,
    onDismiss: () -> Unit,
    onShare: suspend (String, suspend (String) -> Unit) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    val defaultPalette = rememberDefaultUiPalette(forScheduleDisplay = true)
    val state = rememberClassyOverlayState(initiallyOpen = true)
    val fallbackError = stringResource(R.string.export_share_failed)
    var sharing by remember { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { if (!state.isOpen && !sharing) onDismiss() }
    CompositionLocalProvider(LocalSurfaceLadder provides (defaultPalette?.surfaces ?: LocalSurfaceLadder.current)) {
        ClassySheet.Actions(state, title, actions, errorMessage = errorMessage,
            onAction = { action ->
                sharing = true
                scope.launch {
                    var result: String? = null
                    val opened = onShare(action) { result = it }
                    if (opened) onDismiss()
                    else {
                        errorMessage = result ?: fallbackError
                        state.open()
                        sharing = false
                    }
                }
            }, onClosed = { if (!sharing && !state.isOpen) onDismiss() })
    }
}
