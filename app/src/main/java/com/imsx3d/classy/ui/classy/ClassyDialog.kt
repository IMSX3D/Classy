package com.imsx3d.classy.ui.classy

import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.flow.first

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.theme.primaryActionColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope

object ClassyU13Metrics {
    val dialogMaxWidth = 400.dp
    val dialogInset = 24.dp
    val dialogPadding = 24.dp
    val dialogFullInputHeight = 352.dp
    const val scrimAlpha = .32f
    val shadow = 4.dp
    val headerTop = ClassySpace.statusToTitle
    val backRow = ClassySpace.rowMin
    val backTitleGap = 8.dp
    val toolbar = 56.dp
    val collapseDistance = 64.dp
    const val dialogStartScale = .96f
    val headerActionsReserve = 128.dp
    val sheetLowHeight = 480.dp
    val sheetEnterOffset = 32.dp
    const val sheetContentFraction = .7f
    const val sheetExpandedFraction = .94f
    const val expandedFontScale = 1.3f
    val panelHandleHeight = 24.dp
    val panelHandleWidth = 36.dp
    val panelHandleStroke = 5.dp
    val panelInset = 20.dp
    const val buttonPressScale = .97f
    const val buttonPressDim = .08f
    const val disabledAlpha = .45f
    val headerEdgeExtension = 16.dp
}

internal fun classyDialogButtonsStack(cancelWidthPx: Int, confirmWidthPx: Int, paddingPx: Float, gapPx: Float, availablePx: Float) =
    2 * (maxOf(cancelWidthPx, confirmWidthPx) + paddingPx) + gapPx > availablePx

enum class ClassyDialogCloseReason { Confirm, Secondary, Dismiss }

internal val LocalClassyDialogCompactInput = staticCompositionLocalOf { false }

@Composable
fun <T : Any> ClassyDialog(
    state: ClassyOverlayState<T>,
    title: String,
    confirmLabel: String,
    onConfirm: suspend (T) -> Unit,
    modifier: Modifier = Modifier,
    body: String? = null,
    destructive: Boolean = false,
    cancelLabel: String? = stringResource(R.string.u13_cancel),
    onClosed: () -> Unit = {},
    failureMessage: String = stringResource(R.string.u13_failed),
    confirmEnabled: Boolean = true,
    onSecondary: (suspend (T) -> Unit)? = null,
    secondaryDestructive: Boolean = false,
    contentEdgeToEdge: Boolean = false,
    onClosedWithReason: (ClassyDialogCloseReason) -> Unit = {},
    closeOnConfirm: () -> Boolean = { true },
    showButtons: Boolean = true,
    dismissEnabled: Boolean = true,
    pinActions: Boolean = false,
    compactForIme: Boolean = false,
    titleAction: (@Composable () -> Unit)? = null,
    compactLayout: Boolean = false,
    pinTitleActionForIme: Boolean = false,
    titleContent: (@Composable (Modifier) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    var action by rememberSaveable { mutableStateOf(ClassyDialogCloseReason.Dismiss) }
    var completed by rememberSaveable { mutableStateOf(ClassyDialogCloseReason.Dismiss) }
    LaunchedEffect(state.isOpen) { if (state.isOpen) completed = ClassyDialogCloseReason.Dismiss }
    ClassyOverlayWindow(state.isOpen,
        onDismiss = { if (dismissEnabled) state.requestClose(ClassyCloseSource.Back) }, onClosed = {
            onClosedWithReason(completed)
            onClosed()
        }) { progress, opacity, reduced ->
        ClassyDialogViewport(compactForIme, compactLayout) { compactInput ->
            val verticalPadding = if (compactInput || compactLayout) 4.dp else ClassyU13Metrics.dialogPadding
            Surface(modifier.widthIn(max = ClassyU13Metrics.dialogMaxWidth).fillMaxWidth()
                .graphicsLayer { alpha = opacity.value; scaleX = if (reduced) 1f else ClassyU13Metrics.dialogStartScale + (1f - ClassyU13Metrics.dialogStartScale) * progress.value; scaleY = scaleX },
                color = ClassyTheme.colors.elevated, contentColor = ClassyTheme.colors.contentPrimary,
                shape = ClassyShapes.xl, shadowElevation = ClassyU13Metrics.shadow) {
                val inset = if (contentEdgeToEdge) ClassyU13Metrics.dialogPadding else 0.dp
                val sidePadding = if (contentEdgeToEdge) 0.dp else ClassyU13Metrics.dialogPadding
                val contentScroll = rememberScrollState()
                val sections = Arrangement.spacedBy(when {
                    compactInput || compactLayout -> 4.dp
                    titleContent != null -> ClassySpace.sectionBottom
                    else -> ClassySpace.cardInset
                })
                LaunchedEffect(compactInput) {
                    if (compactInput) {
                        contentScroll.scrollTo(0)
                    }
                }
                val dialogContent: @Composable ColumnScope.() -> Unit = {
                    if (!compactInput) {
                        if (titleAction == null) {
                            val placement = Modifier.padding(horizontal = inset)
                            if (titleContent != null) titleContent(placement) else ClassyOverlayTitle(title, placement)
                        } else Row(Modifier.fillMaxWidth().padding(horizontal = inset),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
                            val placement = Modifier.weight(1f)
                            if (titleContent != null) titleContent(placement) else ClassyOverlayTitle(title, placement)
                            titleAction()
                        }
                    }
                    if (body != null) ClassyText(body, Modifier.padding(horizontal = inset), style = ClassyType.body)
                    CompositionLocalProvider(com.imsx3d.classy.ui.theme.LocalFieldHost provides ClassyTheme.colors.elevated,
                        LocalClassyDialogCompactInput provides compactInput) {
                        content()
                    }
                    if (state.interrupted || state.error != null)
                        Column(Modifier.padding(horizontal = inset)) { ClassyOverlayError(state) }
                }
                val dialogActions: @Composable () -> Unit = {
                    val buttons: @Composable () -> Unit = {
                        ClassyDialogButtons(state, confirmLabel, cancelLabel, destructive, failureMessage,
                            confirmEnabled, onConfirm, onSecondary, secondaryDestructive, action,
                            onAction = { action = it }, onSucceeded = { completed = it }, closeOnConfirm = closeOnConfirm,
                            showButtons = showButtons, dismissEnabled = dismissEnabled)
                    }
                    Box(Modifier.padding(horizontal = inset)) {
                        if (compactInput && pinTitleActionForIme && titleAction != null) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
                                titleAction()
                                Box(Modifier.weight(1f)) { buttons() }
                            }
                        } else buttons()
                    }
                }
                if (pinActions && showButtons) {
                    Column(Modifier.padding(horizontal = sidePadding), verticalArrangement = sections) {
                        Column(Modifier.weight(1f, fill = false).verticalScroll(contentScroll)
                            .padding(top = verticalPadding), verticalArrangement = sections,
                            content = dialogContent)
                        Box(Modifier.padding(bottom = verticalPadding)) { dialogActions() }
                    }
                } else {
                    Column(Modifier.verticalScroll(contentScroll).padding(horizontal = sidePadding,
                        vertical = verticalPadding), verticalArrangement = sections) {
                        dialogContent()
                        dialogActions()
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassyDialogViewport(compactForIme: Boolean, compactLayout: Boolean, content: @Composable (Boolean) -> Unit) {
    val insets = Modifier.fillMaxSize().safeDrawingPadding().imePadding()
    if (!compactForIme) {
        Box(insets.padding(ClassyU13Metrics.dialogInset), contentAlignment = Alignment.Center) { content(false) }
    } else {
        BoxWithConstraints(insets.padding(horizontal = ClassyU13Metrics.dialogInset)) {
            val density = LocalDensity.current
            val compact = maxHeight < ClassyU13Metrics.dialogFullInputHeight * density.fontScale.coerceAtLeast(1f) &&
                WindowInsets.ime.getBottom(density) > 0
            val verticalInset = if (compact || compactLayout) 4.dp else ClassyU13Metrics.dialogInset
            Box(Modifier.fillMaxSize().padding(vertical = verticalInset), contentAlignment = Alignment.Center) {
                content(compact)
            }
        }
    }
}

@Composable
internal fun ClassyOverlayTitle(title: String, modifier: Modifier = Modifier) {
    ClassyText(title, modifier.semantics {
        heading()
    }, style = ClassyType.title, maxLines = 2)
}

@Composable
internal fun <T : Any> ClassyOverlayError(state: ClassyOverlayState<T>) {
    val message = if (state.interrupted) stringResource(R.string.u13_interrupted) else state.error
    if (message != null) ClassyText(message,
        color = ClassyTheme.colors.errorContent, style = ClassyType.callout)
}

@Composable
private fun <T : Any> ClassyDialogButtons(state: ClassyOverlayState<T>, label: String, cancel: String?, dangerous: Boolean, failure: String,
    confirmEnabled: Boolean, onConfirm: suspend (T) -> Unit, onSecondary: (suspend (T) -> Unit)?,
    secondaryDestructive: Boolean, action: ClassyDialogCloseReason,
    onAction: (ClassyDialogCloseReason) -> Unit, onSucceeded: (ClassyDialogCloseReason) -> Unit,
    closeOnConfirm: () -> Boolean, showButtons: Boolean, dismissEnabled: Boolean) {
    val scope = rememberCoroutineScope()
    val currentCloseOnConfirm by rememberUpdatedState(closeOnConfirm)
    val interrupted = stringResource(R.string.u13_interrupted)
    val secondaryActive = onSecondary != null && action == ClassyDialogCloseReason.Secondary
    val actualLabel = when { state.busy && !secondaryActive -> stringResource(R.string.u13_working)
        state.operation == ClassyOperation.Failed && !secondaryActive -> stringResource(R.string.u13_retry); else -> label }
    val secondaryLabel = when { state.busy && secondaryActive -> stringResource(R.string.u13_working)
        state.operation == ClassyOperation.Failed && secondaryActive -> stringResource(R.string.u13_retry); else -> cancel }
    fun submit(reason: ClassyDialogCloseReason, enabled: Boolean, operation: suspend (T) -> Unit) {
        val draft = state.beginConfirm(enabled) ?: return
        onAction(reason)
        scope.launch {
            try {
                operation(draft); onSucceeded(reason); state.succeeded()
                if (reason == ClassyDialogCloseReason.Confirm && !currentCloseOnConfirm()) {
                    state.open(state.draft)
                    onSucceeded(ClassyDialogCloseReason.Dismiss)
                }
            }
            catch (e: CancellationException) { state.failed(interrupted); throw e }
            catch (e: Exception) { android.util.Log.e("ClassyU13", "Confirmation failed", e); state.failed(failure) }
        }
    }
    if (!showButtons) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val measurer = rememberTextMeasurer()
        val stacked = cancel != null && classyDialogButtonsStack(
            measurer.measure(secondaryLabel ?: cancel, ClassyType.calloutEmphasized).size.width,
            measurer.measure(actualLabel, ClassyType.calloutEmphasized).size.width,
            with(density) { (ClassyU13Metrics.dialogPadding * 2).toPx() }, with(density) { ClassySpace.sectionBottom.toPx() }, with(density) { maxWidth.toPx() })
        val confirm: @Composable (Modifier) -> Unit = { m ->
            ClassyU13Button(actualLabel, state.isOpen && !state.busy && confirmEnabled, dangerous, m) {
                submit(ClassyDialogCloseReason.Confirm, confirmEnabled, onConfirm)
            }
        }
        val dismiss: @Composable (Modifier) -> Unit = { m ->
            if (secondaryLabel != null) {
                val enabled = state.isOpen && !state.busy && dismissEnabled
                val click = {
                    if (onSecondary != null) submit(ClassyDialogCloseReason.Secondary, true, onSecondary)
                    else { state.requestClose(ClassyCloseSource.Cancel); Unit }
                }
                if (onSecondary != null && secondaryDestructive) {
                    ClassyU13PressSurface(enabled, ClassyTheme.colors.neutralAction, m.heightIn(min = ClassySpace.rowMin), click) {
                        ClassyText(secondaryLabel, Modifier.padding(horizontal = ClassySpace.sectionTop, vertical = ClassySpace.groupGap),
                            style = ClassyType.calloutEmphasized,
                            color = ClassyTheme.colors.errorContent.copy(alpha = if (enabled) 1f else ClassyU13Metrics.disabledAlpha),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                } else ClassyU13Button(secondaryLabel, enabled, modifier = m, neutral = true, onClick = click)
            }
        }
        if (cancel == null) confirm(Modifier.fillMaxWidth())
        else if (stacked) Column(verticalArrangement = Arrangement.spacedBy(ClassySpace.sectionBottom)) {
            dismiss(Modifier.fillMaxWidth()); confirm(Modifier.fillMaxWidth())
        } else Row(horizontalArrangement = Arrangement.spacedBy(ClassySpace.sectionBottom)) {
            dismiss(Modifier.weight(1f)); confirm(Modifier.weight(1f))
        }
    }
}

@Composable
fun ClassyU13Button(label: String, enabled: Boolean = true, dangerous: Boolean = false,
    modifier: Modifier = Modifier, neutral: Boolean = false, onClick: () -> Unit) {
    val primary = primaryActionColors()
    val colors = ClassyTheme.colors
    val ink = ClassyTheme.colors.contentPrimary
    val neutralFill = colors.neutralAction
    val fill = when { !enabled -> neutralFill; dangerous -> colors.destructiveContainer; neutral -> neutralFill; else -> primary.container }
    val foreground = when { !enabled -> ClassyTheme.colors.contentTertiary; dangerous -> colors.onDestructiveContainer; neutral -> ink; else -> primary.content }
    ClassyU13PressSurface(enabled, fill, modifier.heightIn(min = ClassySpace.rowMin), onClick = onClick) {
        ClassyText(label, Modifier.padding(horizontal = ClassySpace.sectionTop, vertical = ClassySpace.groupGap),
            style = ClassyType.calloutEmphasized, color = foreground.copy(alpha = if (enabled) 1f else ClassyU13Metrics.disabledAlpha),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
internal fun ClassyU13PressSurface(enabled: Boolean, fill: Color, modifier: Modifier,
    onClick: () -> Unit, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = LocalClassyGlass.current?.reducedMotion == true || !android.animation.ValueAnimator.areAnimatorsEnabled()
    val strength = animateFloatAsState(if (enabled && pressed) 1f else 0f,
        if (reduced) snap() else ClassyMotion.press.spec(), label = "u13 press")
    Box(modifier.graphicsLayer {
        val scale = if (reduced) 1f else 1f - (1f - ClassyU13Metrics.buttonPressScale) * strength.value
        scaleX = scale; scaleY = scale
    }.clip(ClassyShapes.capsule).drawBehind {
        drawRect(lerp(fill, Color.Black, ClassyU13Metrics.buttonPressDim * strength.value))
    }
        .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) { content() }
}

internal fun Modifier.classyU13RowClick(enabled: Boolean, role: Role, selected: Boolean? = null,
    onClick: () -> Unit): Modifier = composed {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val shade = ClassyTheme.colors.contentPrimary.copy(alpha = ClassyU13Metrics.buttonPressDim)
    drawWithContent { drawContent(); if (enabled && pressed) drawRect(shade) }
        .clickable(interactions, indication = null, enabled = enabled, role = role, onClick = onClick)
        .semantics { if (selected != null) this.selected = selected }
}

@Composable
internal fun ClassyOverlayWindow(open: Boolean, onDismiss: () -> Unit,
    onClosed: () -> Unit, bottomSheet: Boolean = false,
    onOpened: () -> Unit = {},
    inline: Boolean = false,
    handoffOnExit: Boolean = false,
    content: @Composable (State<Float>, State<Float>, Boolean) -> Unit) {
    val reduced = LocalClassyGlass.current?.reducedMotion == true || !android.animation.ValueAnimator.areAnimatorsEnabled()
    var retained by remember { mutableStateOf(open && !bottomSheet) }
    var bodyMounted by remember { mutableStateOf(false) }
    var wasRequested by remember { mutableStateOf(open) }
    val progress = remember { Animatable(0f) }
    val opacity = remember { Animatable(0f) }
    val currentClosed by rememberUpdatedState(onClosed)
    val currentOpened by rememberUpdatedState(onOpened)
    val sheetHost = classyBottomSheetHost()
    val admitted = !bottomSheet || rememberClassyBottomSheetAdmission(sheetHost, open || retained || bodyMounted)
    LaunchedEffect(open, open && admitted) {
        if (open) {
            wasRequested = true
            if (!admitted) return@LaunchedEffect
            retained = true
        } else if (!retained) {
            if (bottomSheet && wasRequested) { wasRequested = false; currentClosed() }
            return@LaunchedEffect
        }
        val target = if (open) 1f else 0f
        val handoff = !open && handoffOnExit
        coroutineScope {
            launch { opacity.animateTo(if (handoff) minOf(opacity.value, ClassyMotion.documentHandoffOpacity) else target, tween(ClassyMotion.fadeMillis)) }
            launch { progress.animateTo(if (handoff) minOf(progress.value, ClassyMotion.documentHandoffProgress) else target,
                if (reduced) tween(ClassyMotion.fadeMillis) else ClassyMotion.lift.spec()) }
        }
        if (open) currentOpened()
        if (!open && retained) {
            retained = false
            if (bottomSheet && !handoff) snapshotFlow { !bodyMounted }.first { it }
            wasRequested = false
            currentClosed()
            if (handoff) { opacity.snapTo(0f); progress.snapTo(0f) }
        }
    }
    val active = admitted && (retained || open)
    val body: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().zIndex(if (inline) 1f else 0f)) {
            Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = ClassyU13Metrics.scrimAlpha * opacity.value)) }
                .then(if (bottomSheet) Modifier.testTag("classy-bottom-sheet-scrim") else Modifier)
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss))
            if (bottomSheet) {
                DisposableEffect(Unit) {
                    bodyMounted = true
                    onDispose { bodyMounted = false }
                }
            }
            CompositionLocalProvider(LocalClassyBottomSheetHost provides sheetHost) {
                content(progress.asState(), opacity.asState(), reduced)
            }
        }
    }
    if (inline) { if (active) body() }
    else ClassyTaskDrawingLayer(active, onDismiss, body)
}

@Composable
internal fun ClassyTaskDrawingLayer(active: Boolean, onDismiss: () -> Unit,
    content: @Composable () -> Unit) {
    ClassySameWindowLayer(active = active, onDismiss = onDismiss, content = content)
}
