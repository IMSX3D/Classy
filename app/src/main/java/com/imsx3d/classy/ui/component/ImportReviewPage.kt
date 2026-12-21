package com.imsx3d.classy.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.doOnPreDraw
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyCenteredHeader
import com.imsx3d.classy.ui.classy.ClassyNavigationBack
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.LocalFieldHost
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette

@Composable
internal fun ImportTaskAppearance(content: @Composable () -> Unit) {
    val palette = rememberDefaultUiPalette(forScheduleDisplay = true)
    val inherited = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalDefaultUiPalette provides palette) {
        MaterialTheme(colorScheme = palette?.settingsScheme(inherited) ?: inherited, content = content)
    }
}

@Composable
fun ImportReviewPage(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: (@Composable () -> Unit)? = null,
    error: String? = null,
    busy: Boolean = false,
    useWindow: Boolean = true,
    scrollContent: Boolean = true,
    showBusyIndicator: Boolean = busy,
    backEnabled: Boolean = true,
    onPlaced: (() -> Unit)? = null,
    revealSourceOnWindowExit: Boolean = false,
    onWindowExitPrepared: (() -> Unit)? = null,
) = ImportTaskAppearance {
    val container = MaterialTheme.colorScheme.background
    val body: @Composable () -> Unit = {
        BackHandler(enabled = backEnabled) { if (!busy) onDismissRequest() }
        Surface(Modifier.fillMaxSize().testTag("import-task-canvas").onGloballyPositioned {
            if (it.size.width > 0 && it.size.height > 0) onPlaced?.invoke()
        }, color = container) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally) {
                ClassyCenteredHeader(Modifier.widthIn(max = ClassyLayout.readingWidth).fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                    leading = { ClassyNavigationBack(onDismissRequest, enabled = !busy && backEnabled) },
                    trailing = {}) {
                    ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center)) { title() }
                }
                Column(Modifier.weight(1f).widthIn(max = ClassyLayout.readingWidth)
                    .fillMaxWidth().then(if (scrollContent) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(16.dp)) {
                    CompositionLocalProvider(LocalFieldHost provides container) { text() }
                }
                if (confirmButton != null || (busy && showBusyIndicator) || error != null) {
                    Column(Modifier.widthIn(max = ClassyLayout.readingWidth).fillMaxWidth()
                        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (busy && showBusyIndicator) SupportingText(stringResource(R.string.editor_working))
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium) }
                        confirmButton?.invoke()
                    }
                }
            }
        }
    }
    if (useWindow) Dialog(
        onDismissRequest = { if (!busy) onDismissRequest() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
            dismissOnBackPress = !busy, dismissOnClickOutside = false)
    ) {
        val view = androidx.compose.ui.platform.LocalView.current
        val lightSurface = container.luminance() > 0.5f
        val finishExit by rememberUpdatedState(onWindowExitPrepared)
        androidx.compose.runtime.SideEffect {
            (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
                ?.let { window ->
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    window.setDimAmount(0f)
                    window.setWindowAnimations(if (revealSourceOnWindowExit) R.style.ClassyImportSourceRevealAnimation
                        else R.style.ClassyFullScreenTaskAnimation)
                    androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = lightSurface
                        isAppearanceLightNavigationBars = lightSurface
                    }
                }
        }
        if (onWindowExitPrepared != null) DisposableEffect(view) {
            val finish = Runnable { finishExit?.invoke() }
            val ready = view.doOnPreDraw { view.post(finish) }
            view.invalidate()
            onDispose {
                ready.removeListener()
                view.removeCallbacks(finish)
            }
        }
        body()
    } else body()
}
