package com.imsx3d.classy.diagnostics

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyButton
import com.imsx3d.classy.ui.classy.ClassyButtonStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class CrashNotice(val visible: Boolean, val dismiss: () -> Unit)
private val LocalCrashNotice = staticCompositionLocalOf<CrashNotice?> { null }

@Composable
fun DiagnosticsRoot(content: @Composable () -> Unit) {
    var visible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if(withContext(Dispatchers.IO) { Diagnostics.consumeCrashNotice() }) visible=true }
    LaunchedEffect(visible) { if(visible) { delay(10_000);visible=false } }
    CompositionLocalProvider(LocalCrashNotice provides CrashNotice(visible) { visible=false }) { content() }
}

@Composable
fun diagnosticCrashNoticeVisible(): Boolean =
    LocalCrashNotice.current?.visible == true && com.imsx3d.classy.ui.component.LocalMainTabVisible.current

@Composable
fun DiagnosticCrashNoticeSlot(modifier: Modifier = Modifier) {
    val notice=LocalCrashNotice.current ?: return
    if(!notice.visible || !com.imsx3d.classy.ui.component.LocalMainTabVisible.current) return
    val context=LocalContext.current
    Surface(modifier.fillMaxWidth(),
        shape=com.imsx3d.classy.ui.classy.ClassyShapes.rounded(16.dp),
        color=MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.diag_crash_notice),style=MaterialTheme.typography.bodyMedium,
                color=MaterialTheme.colorScheme.onSurface)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                ClassyButton(stringResource(R.string.diag_send_developer),{
                    notice.dismiss();DiagnosticsActivity.open(context,DiagnosticProblem.CRASH)
                },style=ClassyButtonStyle.Text)
                ClassyButton(stringResource(R.string.diag_dismiss),notice.dismiss,style=ClassyButtonStyle.Text)
            }
        }
    }
}
