package com.imsx3d.classy.ui.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Star
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.data.parser.SleepyNativeExporter
import com.imsx3d.classy.ui.screen.mine.shareText

@Composable
fun PeriodTableShareSheet(
    periodTable: PeriodTableEntity,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val actions = listOf(
        com.imsx3d.classy.ui.classy.ClassySheetAction("native", stringResource(R.string.period_table_share_native_title), stringResource(R.string.period_table_share_native_sub), Icons.Outlined.Star),
        com.imsx3d.classy.ui.classy.ClassySheetAction("json", stringResource(R.string.period_table_share_json_title), stringResource(R.string.period_table_share_json_sub), Icons.Outlined.Code))
    ShareFormatSheet(stringResource(R.string.period_table_share_sheet_title), actions, onDismiss) { action, report ->
        shareText(ctx, if (action == "native") SleepyNativeExporter.exportPeriodTableShareText(periodTable)
            else SleepyNativeExporter.exportPeriodTableJson(periodTable), periodTable.name, report)
    }
}
