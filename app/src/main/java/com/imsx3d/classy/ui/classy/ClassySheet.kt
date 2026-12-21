package com.imsx3d.classy.ui.classy

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.glass.GlassThickness
import com.imsx3d.classy.ui.classy.glass.classyGlass
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class ClassySheetAction(val id: String, val label: String, val description: String? = null,
    val icon: ImageVector? = null, val destructive: Boolean = false)
data class ClassySheetOption(val id: String, val label: String, val description: String? = null)
data class ClassySheetActionGroup(val title: String, val actions: List<ClassySheetAction>)

object ClassySheet {
    @Composable
    internal fun ReadOnly(title: String, onClosed: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
        val state = rememberClassyOverlayState(initiallyOpen = true)
        LaunchedEffect(Unit) { if (!state.isOpen) onClosed() }
        Shell(state, title, onClosed = onClosed, header = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
                ClassyOverlayTitle(title, Modifier.weight(1f))
                ClassyHeaderIconButton(Icons.Outlined.Close, stringResource(R.string.action_close), enabled = state.isOpen) {
                    state.requestClose(ClassyCloseSource.Cancel)
                }
            }
        }, content = content)
    }

    @Composable
    fun <T : Any> Form(state: ClassyOverlayState<T>, title: String, onSave: suspend (T) -> Unit,
        onClosed: () -> Unit = {}, saveEnabled: Boolean = true, failureMessage: String = stringResource(R.string.u13_failed),
        visible: Boolean = true,
        content: @Composable ColumnScope.() -> Unit) {
        val scope = rememberCoroutineScope()
        val interrupted = stringResource(R.string.u13_interrupted)
        Shell(state, title, protectDraft = true, visible = visible, onClosed = onClosed, header = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
                ClassyOverlayTitle(title, Modifier.weight(1f))
                ClassyU13Button(when {
                    state.busy -> stringResource(R.string.u13_working)
                    state.operation == ClassyOperation.Failed -> stringResource(R.string.u13_retry)
                    else -> stringResource(R.string.u13_save)
                }, enabled = visible && !state.busy && state.isOpen && saveEnabled) {
                    val draft = state.beginConfirm(saveEnabled)
                    if (draft != null) scope.launch {
                        try { onSave(draft); state.succeeded() }
                        catch (e: CancellationException) { state.failed(interrupted); throw e }
                        catch (e: Exception) { android.util.Log.e("ClassyU13", "Form save failed", e); state.failed(failureMessage) }
                    }
                }
            }
            ClassyOverlayError(state)
        }, content = content)
    }

    @Composable
    fun Field(error: String? = null, touched: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
            content()
            if (touched && error != null) ClassyText(error,
                style = ClassyType.callout, color = ClassyTheme.colors.errorContent)
        }
    }

    @Composable
    fun Actions(state: ClassyOverlayState<String>, title: String, actions: List<ClassySheetAction>,
        onAction: (String) -> Unit, errorMessage: String? = null, busy: Boolean = false,
        requestActionExit: ((String) -> Boolean)? = null, onOpened: () -> Unit = {},
        alternate: ClassySheetActionGroup? = null, presentation: Transition<Boolean>? = null,
        onDismissRequest: (() -> Boolean)? = null, visible: Boolean = true,
        inline: Boolean = false, handoffOnExit: Boolean = false,
        onClosed: () -> Unit = {}) {
        require(actions.map { it.id }.distinct().size == actions.size)
        val showSeparators = (LocalDefaultUiPalette.current ?: rememberDefaultUiPalette()) != null
        var pending by rememberSaveable { mutableStateOf<String?>(null) }
        val useAlternate = presentation?.targetState == true
        val immediate = presentation != null &&
            (com.imsx3d.classy.ui.classy.glass.LocalClassyGlass.current?.reducedMotion == true ||
                !android.animation.ValueAnimator.areAnimatorsEnabled())
        val immediateAlternate = useAlternate.takeIf { immediate }
        val currentTitle = if (useAlternate) alternate?.title ?: title else title
        Shell(state, currentTitle, busy = busy, visible = visible, onOpened = onOpened,
            onDismissRequest = onDismissRequest, inline = inline, handoffOnExit = handoffOnExit, onClosed = {
            val action = pending; pending = null
            if (action != null) onAction(action)
            onClosed()
        }, header = {
            ActionGroupSlot(presentation, immediateAlternate) { useAlternate ->
                ClassyOverlayTitle(if (useAlternate) alternate?.title ?: title else title)
            }
        }) {
            ActionGroupSlot(presentation, immediateAlternate) { useAlternate ->
                errorMessage?.let { ClassyText(it, style = ClassyType.callout, color = ClassyTheme.colors.errorContent) }
                val shownActions = if (useAlternate) alternate?.actions ?: actions else actions
                val textInset = if (shownActions.any { it.icon != null }) 24.dp + ClassySpace.groupGap else 0.dp
                Column(Modifier.fillMaxWidth()) {
                    shownActions.sortedBy { it.destructive }.forEachIndexed { index, action ->
                        if (index > 0) {
                            Box(Modifier.fillMaxWidth().height(ClassySpace.groupGap), contentAlignment = Alignment.CenterStart) {
                                if (showSeparators && !action.destructive) {
                                    ClassyDivider(Modifier.padding(start = textInset))
                                }
                            }
                        }
                        if (action.destructive) Spacer(Modifier.height(ClassySpace.groupGap))
                        Row(Modifier.fillMaxWidth().heightIn(min = ClassyU13Metrics.toolbar)
                            .classyU13RowClick(state.isOpen && !state.busy && !busy && pending == null, Role.Button) {
                                if (pending == null && state.isOpen && !state.busy && !busy) {
                                    pending = action.id
                                    if (requestActionExit?.invoke(action.id) != false &&
                                        state.requestClose(ClassyCloseSource.Cancel) != ClassyCloseResult.Closed) pending = null
                                }
                            }.padding(vertical = ClassySpace.groupGap), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
                            action.icon?.let { Icon(it, null, tint = ClassyTheme.colors.contentSecondary) }
                            Column(Modifier.weight(1f)) {
                                ClassyText(action.label, color = if (action.destructive) ClassyTheme.colors.errorContent else ClassyTheme.colors.contentPrimary)
                                action.description?.let { ClassyText(it, style = ClassyType.callout, color = ClassyTheme.colors.contentSecondary) }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun ActionGroupSlot(presentation: Transition<Boolean>?, immediateAlternate: Boolean?,
        content: @Composable (Boolean) -> Unit) {
        if (presentation == null) {
            content(false)
            return
        }
        if (immediateAlternate != null) {
            Column(Modifier.fillMaxWidth().clipToBounds(), verticalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
                content(immediateAlternate)
            }
            return
        }
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
        presentation.AnimatedContent(modifier = Modifier.fillMaxWidth().clipToBounds(), transitionSpec = {
            if (targetState) EnterTransition.None togetherWith ExitTransition.None
            else slideInHorizontally(tween(ClassyMotion.fadeMillis)) { -direction * it } togetherWith
                slideOutHorizontally(tween(ClassyMotion.fadeMillis)) { direction * it }
        }) { useAlternate ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
                content(useAlternate)
            }
        }
    }

    @Composable
    fun List(state: ClassyOverlayState<String>, title: String, options: List<ClassySheetOption>, multiSelect: Boolean = false,
        onSelected: (Set<String>) -> Unit, onClosed: () -> Unit = {}) {
        require(options.all { it.id.isNotBlank() && '\n' !in it.id })
        require(options.map { it.id }.distinct().size == options.size)
        val selected = state.draft.split('\n').filter { it.isNotBlank() }.toSet()
        val list = rememberLazyListState(initialFirstVisibleItemIndex = (options.indexOfFirst { it.id in selected } - 2).coerceAtLeast(0))
        var pending by rememberSaveable { mutableStateOf(false) }
        Shell(state, title, protectDraft = multiSelect, internalScroll = false,
            contentAtStart = { !list.canScrollBackward }, onClosed = {
                if (pending) { pending = false; onSelected(state.draft.split('\n').filter { it.isNotBlank() }.toSet()) }
                onClosed()
            }, header = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ClassyOverlayTitle(title, Modifier.weight(1f))
                    if (multiSelect) ClassyU13Button(stringResource(R.string.u13_done), state.isOpen && !state.busy) {
                        pending = true; state.requestClose(ClassyCloseSource.Cancel)
                    }
                }
            }) {
            LazyColumn(Modifier.fillMaxWidth().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val edge = ClassyU13Metrics.headerEdgeExtension.toPx().coerceAtMost(size.height / 2)
                    if (list.canScrollBackward) drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = edge), blendMode = BlendMode.DstIn)
                    if (list.canScrollForward) drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - edge, endY = size.height), blendMode = BlendMode.DstIn)
                }, state = list) {
                items(options, key = { it.id }) { option ->
                    Row(Modifier.fillMaxWidth().heightIn(min = ClassyU13Metrics.toolbar)
                        .classyU13RowClick(state.isOpen && !state.busy,
                            if (multiSelect) Role.Checkbox else Role.RadioButton, option.id in selected) {
                            state.edit(if (multiSelect) (if (option.id in selected) selected - option.id else selected + option.id).joinToString("\n") else option.id)
                            if (!multiSelect) { pending = true; state.requestClose(ClassyCloseSource.Cancel) }
                        }.padding(vertical = ClassySpace.groupGap), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)) {
                        Column(Modifier.weight(1f)) {
                            ClassyText(option.label)
                            option.description?.let { ClassyText(it, style = ClassyType.callout, color = ClassyTheme.colors.contentSecondary) }
                        }
                        if (option.id in selected) Icon(Icons.Outlined.Check, null, tint = ClassyTheme.colors.contentPrimary)
                    }
                }
            }
        }
    }

    @Composable
    internal fun <T : Any> Shell(state: ClassyOverlayState<T>, title: String, protectDraft: Boolean = false,
        internalScroll: Boolean = true, contentAtStart: (() -> Boolean)? = null, busy: Boolean = false,
        visible: Boolean = true,
        onOpened: () -> Unit = {},
        inline: Boolean = false, handoffOnExit: Boolean = false,
        onDismissRequest: (() -> Boolean)? = null,
        onClosed: () -> Unit,
        header: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
        val canInteract = visible && state.isOpen && !state.busy && !busy
        val scroll = rememberScrollState()
        fun close(source: ClassyCloseSource): Boolean {
            if (!canInteract) return false
            if (onDismissRequest?.invoke() == true) return source != ClassyCloseSource.Drag
            return state.requestClose(source, protectDraft) == ClassyCloseResult.Closed
        }
        ClassyOverlayWindow(visible && state.isOpen, {
            close(ClassyCloseSource.Back)
        }, onClosed, bottomSheet = true, onOpened = onOpened, inline = inline, handoffOnExit = handoffOnExit) { progress, opacity, reduced ->
            Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().clipToBounds(), contentAlignment = Alignment.BottomCenter) {
                val drag = rememberClassyFittedSheetDrag()
                val (handleDrag, nestedDrag) = drag.interactionModifiers(canInteract, reduced,
                    contentAtStart = { contentAtStart?.invoke() ?: !scroll.canScrollBackward },
                    onDismiss = { close(ClassyCloseSource.Drag) })
                val inset = PaddingValues(horizontal = ClassyU13Metrics.panelInset, vertical = ClassySpace.sectionBottom)
                Column(Modifier.widthIn(max = ClassyLayout.readingWidth).fillMaxWidth()
                    .then(drag.surfaceModifier({ progress.value }, { opacity.value }, reduced))
                    .then(drag.pointerModifier())
                    .classyGlass(ClassyShapes.rounded(ClassyShapes.radiusSheet), GlassThickness.Large)
                    .then(if (canInteract) Modifier.semantics { dismiss { close(ClassyCloseSource.Back) } } else Modifier)) {
                    Box(Modifier.fillMaxWidth().height(ClassyU13Metrics.panelHandleHeight).then(handleDrag),
                        contentAlignment = Alignment.Center) {
                        Box(Modifier.size(ClassyU13Metrics.panelHandleWidth, ClassyU13Metrics.panelHandleStroke)
                            .clip(ClassyShapes.capsule).background(ClassyTheme.colors.contentTertiary))
                    }
                    Column(Modifier.fillMaxWidth().padding(inset), content = header)
                    Column(Modifier.fillMaxWidth().weight(1f, fill = false).then(nestedDrag)
                        .then(if (internalScroll) Modifier.classyFadingEdges(scroll).verticalScroll(scroll) else Modifier)
                        .padding(inset), verticalArrangement = Arrangement.spacedBy(ClassySpace.groupGap), content = content)
                }
            }
        }
        val discard = rememberClassyOverlayState()
        LaunchedEffect(state.asksDiscard) { if (state.asksDiscard) discard.open() }
        ClassyDialog(discard, stringResource(R.string.u13_discard_title), stringResource(R.string.u13_discard),
            onConfirm = { state.discard() }, destructive = true,
            onClosed = { if (!discard.isOpen) state.keepEditing() })
    }
}
