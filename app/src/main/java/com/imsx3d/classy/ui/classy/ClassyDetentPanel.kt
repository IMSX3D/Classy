package com.imsx3d.classy.ui.classy

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.glass.GlassThickness
import com.imsx3d.classy.ui.classy.glass.classyGlass
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.CoroutineStart

val ClassyPanelCollapsed: Dp = 88.dp

private val PanelSpring = ClassyMotion.sheet.spec()

@Composable
fun ClassyDetentPanel(
    availableHeight: Dp,
    modifier: Modifier = Modifier,
    anchorTop: Boolean = false,
    collapsed: Dp = ClassyPanelCollapsed,
    fractions: List<Float> = listOf(0.4f, 0.7f),
    initialDetent: Int = 1,
    handleDescription: String = "",
    handleClickLabel: String = "",
    state: ClassyDetentPanelState? = null,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    canDismiss: Boolean = false,
    gesturesEnabled: Boolean = true,
    onDismissRequest: () -> Unit = {},
    contentHeightDetent: Boolean = false,
    contentScrollsInternally: Boolean = true,
    contentAtStart: (() -> Boolean)? = null,
    onScrollToItem: (suspend (Int) -> Unit)? = null,
    twoDetents: Boolean = false,
    glassSurface: Boolean = false,
    exiting: Boolean = false,
    onDismissAttempt: (() -> Boolean)? = null,
    innerPadding: PaddingValues? = null,
    solidSurfaceColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (solidSurfaceColor != null || panelUsesManagedContract(state != null, header != null, canDismiss, !gesturesEnabled, contentHeightDetent,
            !contentScrollsInternally, contentAtStart != null, onScrollToItem != null, twoDetents, glassSurface, exiting, onDismissAttempt != null, innerPadding != null)) {
        ManagedClassyDetentPanel(availableHeight, modifier, anchorTop, collapsed, fractions,
            state ?: rememberClassyDetentPanelState(initialDetent), header, canDismiss, gesturesEnabled,
            onDismissRequest, contentHeightDetent, contentScrollsInternally, contentAtStart, onScrollToItem,
            handleDescription, handleClickLabel, twoDetents, glassSurface, exiting, onDismissAttempt, innerPadding, solidSurfaceColor, content)
        return
    }
    val colors = ClassyTheme.colors
    val density = LocalDensity.current
    val detents = remember(availableHeight, density, collapsed, fractions) {
        with(density) {
            (listOf(collapsed.toPx()) + fractions.map { (availableHeight * it).toPx() }).toFloatArray()
        }
    }
    val panelHeight = remember { Animatable(detents[initialDetent.coerceIn(detents.indices)]) }
    val scope = rememberCoroutineScope()
    val reduced = com.imsx3d.classy.ui.classy.glass.LocalClassyGlass.current?.reducedMotion == true
    val haptics = rememberClassyHaptics()
    val rawHeight = remember { floatArrayOf(panelHeight.value) }
    val scroll = rememberScrollState()
    val gesture = remember { booleanArrayOf(false,false,false) }
    LaunchedEffect(detents) { panelHeight.snapTo(detents.minBy { abs(it - panelHeight.value) }) }
    val sign = if (anchorTop) 1f else -1f
    suspend fun settle(velocity: Float) {
        val target = settleDetent(panelHeight.value, velocity, detents)
        val acceptedVelocity = panelSettleVelocity(panelHeight.value,target,velocity)
        if(reduced) panelHeight.snapTo(target)
        else panelHeight.animateTo(target,ClassyMotion.sheet.spec(damping = panelDamping(panelHeight.value,target,acceptedVelocity)),acceptedVelocity)
        rawHeight[0]=target
        haptics.emit(ClassyHaptic.Snap)
    }
    val nested = remember(detents,reduced,anchorTop) { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if(source != NestedScrollSource.UserInput) return Offset.Zero
            val delta=available.y*sign
            val growing=delta>0f
            if(!panelConsumesScroll(growing,gesture[0],panelHeight.value>=detents.last(),gesture[1])) return Offset.Zero
            if(!growing) gesture[1]=true
            val used=if(growing && !gesture[1]) delta.coerceAtMost((detents.last()-panelHeight.value).coerceAtLeast(0f)) else delta
            rawHeight[0]+=used
            gesture[2]=true
            scope.launch(start=kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                panelHeight.snapTo(panelVisibleHeight(rawHeight[0],detents,reduced))
            }
            return Offset(0f,used/sign)
        }
        override suspend fun onPreFling(available: Velocity): Velocity {
            if(!gesture[2]) return Velocity.Zero
            gesture[2]=false
            if(panelHeight.value>=detents.last() && available.y*sign>0f) return Velocity.Zero
            settle(available.y*sign)
            return available
        }
    } }
    val defaultHandle = androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.panel_handle)
    val defaultClick = androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.panel_change_detent)
    val detentNames = androidx.compose.ui.res.stringArrayResource(com.imsx3d.classy.R.array.panel_detents)

    val handle: @Composable () -> Unit = {
        Box(
            Modifier
                .fillMaxWidth()
                .height(24.dp)
                .draggable(
                    state = rememberDraggableState { d ->
                        rawHeight[0] += d * sign
                        val visible = panelVisibleHeight(rawHeight[0],detents,reduced)
                        scope.launch { panelHeight.snapTo(visible) }
                    },
                    orientation = Orientation.Vertical,
                    onDragStarted = {
                        panelHeight.stop()
                        val boundary = panelHeight.value.coerceIn(detents.first(), detents.last())
                        rawHeight[0] = boundary + panelRubberBandInverse(panelHeight.value - boundary)
                    },
                    onDragStopped = { v ->
                        settle(v*sign)
                    }
                )
                .clickable(onClickLabel = handleClickLabel.ifBlank { defaultClick }) {
                    scope.launch {
                        val target = nextDetent(panelHeight.value, detents)
                        if (reduced) panelHeight.snapTo(target) else panelHeight.animateTo(target, PanelSpring)
                        haptics.emit(ClassyHaptic.Snap)
                    }
                }
                .semantics {
                    contentDescription = handleDescription.ifBlank { defaultHandle }
                    role=Role.Button
                    stateDescription=detentNames[detents.indices.minBy { abs(detents[it]-panelHeight.value) }.coerceAtMost(2)]
                },
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(36.dp, 5.dp).clip(ClassyShapes.capsule).background(colors.contentTertiary))
        }
    }

    Column(
        modifier
            .pointerInput(scroll,detents) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                    gesture[0]=scroll.value==0;gesture[1]=false;gesture[2]=false
                    val boundary=panelHeight.value.coerceIn(detents.first(),detents.last())
                    rawHeight[0]=boundary+panelRubberBandInverse(panelHeight.value-boundary)
                    do { val event=awaitPointerEvent(PointerEventPass.Initial) } while(event.changes.any { it.pressed })
                }
            }
            .layout { m, c ->
                val h = panelHeight.value.roundToInt().coerceIn(0, c.maxHeight)
                val p = m.measure(c.copy(minHeight = h, maxHeight = h))
                layout(p.width, h) { p.place(0, 0) }
            }
            .classyGlass(ClassyShapes.rounded(28.dp), GlassThickness.Large)
    ) {
        if (!anchorTop) handle()
        Column(
            Modifier
                .weight(1f)
                .padding(top = if (anchorTop) 12.dp else 0.dp)
                .classyFadingEdges(scroll)
                .nestedScroll(nested).verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
        if (anchorTop) handle()
    }
}

internal fun settleDetent(value: Float, velocity: Float, detents: FloatArray): Float {
    return detents.minBy { abs(it - (value + velocity * .099f)) }
}

internal fun panelRubberBand(value: Float): Float =
    kotlin.math.sign(value) * 100f * (1f - 1f / (abs(value) * .55f / 100f + 1f))

internal fun panelVisibleHeight(raw: Float, detents: FloatArray, reduced: Boolean): Float = when {
    reduced -> raw.coerceIn(detents.first(),detents.last())
    raw>detents.last() -> detents.last()+panelRubberBand(raw-detents.last())
    raw<detents.first() -> detents.first()-panelRubberBand(detents.first()-raw)
    else -> raw
}
internal fun panelConsumesScroll(growing: Boolean, startedAtTop: Boolean, atMaximum: Boolean, ownsDownward: Boolean): Boolean =
    ownsDownward || if(growing) !atMaximum else startedAtTop

internal fun panelRubberBandInverse(value: Float): Float =
    kotlin.math.sign(value) * (100f / (1f - abs(value).coerceAtMost(99.9f) / 100f) - 100f) / .55f

internal fun panelSettleVelocity(value: Float, target: Float, velocity: Float): Float {
    if ((target - value) * velocity <= 0f) return 0f
    val limit = .75f * kotlin.math.sqrt(ClassyMotion.sheet.stiffness) * abs(target - value)
    return velocity.coerceIn(-limit, limit)
}

internal fun panelDamping(value: Float, target: Float, velocity: Float): Float {
    val strength = abs(velocity) / (kotlin.math.sqrt(ClassyMotion.sheet.stiffness) * abs(target - value)).coerceAtLeast(1f)
    return 1f - .2f * (strength / .3f).coerceIn(0f, 1f)
}

internal fun nextDetent(value: Float, detents: FloatArray): Float {
    val i = detents.indices.minBy { abs(detents[it] - value) }
    return detents[(i + 1) % detents.size]
}

internal fun panelUsesManagedContract(vararg features: Boolean): Boolean = features.any { it }

@Stable
class ClassyDetentPanelState(initialDetent: Int = 1) {
    var detent by mutableIntStateOf(initialDetent.coerceIn(0, 2)); private set
    internal var hasMeasured = false
    internal var scrollRequest by mutableStateOf<Pair<Int, Int>?>(null)
    private var serial = 0
    fun moveTo(detent: Int) { this.detent = detent.coerceIn(0, 2) }
    fun expand() = moveTo(2)
    fun scrollToItem(index: Int) { require(index >= 0); scrollRequest = ++serial to index }
    companion object {
        val Saver = Saver<ClassyDetentPanelState, Int>(save = { it.detent },
            restore = { ClassyDetentPanelState(it).also { restored -> restored.hasMeasured = true } })
    }
}

@Composable
fun rememberClassyDetentPanelState(initialDetent: Int = 1) = rememberSaveable(saver = ClassyDetentPanelState.Saver) {
    ClassyDetentPanelState(initialDetent)
}

internal fun managedPanelDetents(available: Float, collapsed: Float, content: Float,
    fractions: List<Float>, useContent: Boolean): FloatArray {
    val full = available.coerceAtLeast(1f)
    val expanded = (full * fractions.last()).coerceIn(1f, full)
    val small = collapsed.coerceIn(1f, expanded)
    val middle = (if (useContent) minOf(content, full * ClassyU13Metrics.sheetContentFraction)
        else full * fractions.first()).coerceIn(small, expanded)
    return floatArrayOf(small, middle, expanded)
}

internal fun managedPanelTarget(height: Float, velocity: Float, detents: FloatArray,
    canDismiss: Boolean, enabled: Boolean, twoDetents: Boolean = false): Int? {
    if (!enabled) return null
    val indices = if (twoDetents) 1..2 else detents.indices
    val active = indices.map { detents[it] }.toFloatArray()
    val candidates = if (canDismiss) floatArrayOf(0f, *active) else active
    val target = settleDetent(height, velocity, candidates)
    return if (canDismiss && target == 0f) -1 else indices.minBy { abs(detents[it] - target) }
}

internal fun managedPanelInitialDetent(detent: Int, contentHeight: Boolean, fontScale: Float,
    naturalHeight: Float, available: Float): Int =
    if (detent == 1 && contentHeight && fontScale >= ClassyU13Metrics.expandedFontScale &&
        naturalHeight > available * ClassyU13Metrics.sheetContentFraction) 2 else detent

internal fun managedPanelCanDrag(enabled: Boolean, initialized: Boolean, userInput: Boolean,
    pointerDown: Boolean): Boolean = enabled && initialized && userInput && pointerDown

internal fun managedPanelNextDetent(current: Int, twoDetents: Boolean): Int =
    if (twoDetents) { if (current == 2) 1 else 2 } else (current + 1) % 3

internal data class ManagedPanelRelease(val target: Float, val detent: Int, val closing: Boolean)
internal fun managedPanelRelease(selected: Int?, retained: Int, stops: FloatArray, accepted: Boolean): ManagedPanelRelease =
    if (selected == -1 && accepted) ManagedPanelRelease(0f, retained, true)
    else { val destination = if (selected == null || selected == -1) retained else selected
        ManagedPanelRelease(stops[destination], destination, false) }

@Composable
private fun ManagedClassyDetentPanel(availableHeight: Dp, modifier: Modifier, anchorTop: Boolean,
    collapsed: Dp, fractions: List<Float>, state: ClassyDetentPanelState,
    header: (@Composable ColumnScope.() -> Unit)?, canDismiss: Boolean, gesturesEnabled: Boolean,
    onDismissRequest: () -> Unit, contentHeightDetent: Boolean, contentScrollsInternally: Boolean,
    contentAtStart: (() -> Boolean)?, onScrollToItem: (suspend (Int) -> Unit)?,
    handleDescription: String, handleClickLabel: String, twoDetents: Boolean, glassSurface: Boolean,
    exiting: Boolean, onDismissAttempt: (() -> Boolean)?, innerPadding: PaddingValues?, solidSurfaceColor: Color?,
    content: @Composable ColumnScope.() -> Unit) {
    require(fractions.size >= 2 && fractions.all { it > 0f && it <= 1f } && fractions.zipWithNext().all { it.first <= it.second })
    val density = LocalDensity.current
    val colors = ClassyTheme.colors
    val reduced = com.imsx3d.classy.ui.classy.glass.LocalClassyGlass.current?.reducedMotion == true
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val height = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }
    var stops by remember { mutableStateOf(listOf<Float>()) }
    var dragging by remember { mutableStateOf(false) }
    var exitInProgress by remember { mutableStateOf(false) }
    val raw = remember { floatArrayOf(0f) }
    val gesture = remember { booleanArrayOf(false, false, false) }
    val pointerDown = remember { booleanArrayOf(false) }
    val animation = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    val internalTarget = remember { intArrayOf(-1) }
    val measuredStops = remember { arrayOf(emptyList<Float>()) }
    val enabled by rememberUpdatedState(gesturesEnabled)
    val leaving by rememberUpdatedState(exiting)
    val dismissAllowed by rememberUpdatedState(canDismiss)
    val dismiss by rememberUpdatedState(onDismissRequest)
    val attempt by rememberUpdatedState(onDismissAttempt)
    val atStart by rememberUpdatedState(contentAtStart)
    val sign = if (anchorTop) 1f else -1f
    val haptics = rememberClassyHaptics()
    fun animate(target: Float, velocity: Float = 0f, snapHaptic: Boolean = false, closing: Boolean = false): kotlinx.coroutines.Job {
        animation[0]?.cancel()
        val speed = panelSettleVelocity(height.value, target, velocity)
        return scope.launch {
            if (closing) haptics.emit(ClassyHaptic.Snap)
            if (!(closing && reduced)) {
                if (reduced) height.snapTo(target) else height.animateTo(target,
                    ClassyMotion.sheet.spec(damping = panelDamping(height.value, target, speed)), speed)
                raw[0] = target
            }
            if (snapHaptic && !closing) haptics.emit(ClassyHaptic.Snap)
        }.also { animation[0] = it }
    }
    LaunchedEffect(stops, state.detent, gesturesEnabled, exiting) {
        if (stops.isEmpty() || leaving || exitInProgress) return@LaunchedEffect
        if (twoDetents && state.detent == 0) { state.moveTo(1); return@LaunchedEffect }
        val changed = measuredStops[0] != stops
        measuredStops[0] = stops
        val target = stops[state.detent]
        if (!initialized) { height.snapTo(target); raw[0] = target; initialized = true }
        else if (internalTarget[0] == state.detent && !changed && enabled) internalTarget[0] = -1
        else if (!dragging || !enabled || changed) {
            if (!enabled || changed) { dragging = false; gesture.fill(false) }
            animate(target)
        }
    }
    LaunchedEffect(state.scrollRequest, onScrollToItem) {
        val request = state.scrollRequest ?: return@LaunchedEffect
        if (onScrollToItem != null) { onScrollToItem(request.second); state.scrollRequest = null }
    }
    fun settle(velocity: Float): kotlinx.coroutines.Job {
        if (stops.isEmpty()) { dragging = false; return scope.launch {} }
        val detents = stops.toFloatArray()
        val selected = managedPanelTarget(height.value, velocity, detents, dismissAllowed, enabled, twoDetents)
        val accepted = selected == -1 && (attempt?.invoke() ?: run { dismiss(); true })
        val release = managedPanelRelease(selected, state.detent, detents, accepted)
        exitInProgress = release.closing
        dragging = false
        if (!release.closing && release.detent != state.detent) {
            internalTarget[0] = release.detent
            state.moveTo(release.detent)
        }
        return animate(release.target, velocity, snapHaptic = true, closing = release.closing)
    }
    val settleLatest by rememberUpdatedState<(Float) -> kotlinx.coroutines.Job> { settle(it) }
    fun startDrag() {
        animation[0]?.cancel()
        raw[0] = height.value; dragging = true
    }
    val nested = remember(stops, sign, reduced, twoDetents) { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (!managedPanelCanDrag(enabled && !leaving, initialized, source == NestedScrollSource.UserInput,
                    pointerDown[0]) || stops.isEmpty()) return Offset.Zero
            val delta = available.y * sign
            val growing = delta > 0f
            if (!panelConsumesScroll(growing, gesture[0], height.value >= stops.last(), gesture[1])) return Offset.Zero
            if (!dragging) startDrag()
            if (!growing) gesture[1] = true
            val used = if (growing && !gesture[1]) delta.coerceAtMost((stops.last() - height.value).coerceAtLeast(0f)) else delta
            raw[0] += used; gesture[2] = true
            val bounds = if (dismissAllowed) floatArrayOf(0f, *stops.toFloatArray()) else stops.toFloatArray()
            scope.launch(start = CoroutineStart.UNDISPATCHED) { height.snapTo(panelVisibleHeight(raw[0], bounds, reduced)) }
            return Offset(0f, used / sign)
        }
        override suspend fun onPreFling(available: Velocity): Velocity {
            if (!enabled || !gesture[2]) return Velocity.Zero
            gesture[2] = false
            settleLatest(available.y * sign).join()
            return available
        }
    } }
    val defaultHandle = androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.panel_handle)
    val defaultClick = androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.panel_change_detent)
    val names = androidx.compose.ui.res.stringArrayResource(com.imsx3d.classy.R.array.panel_detents)
    val contentName = androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.u13_content_detent)
    val shape = ClassyShapes.rounded(ClassyShapes.radiusSheet)
    val surface = if (glassSurface) Modifier.classyGlass(shape, GlassThickness.Large)
        else Modifier.shadow(ClassyU13Metrics.shadow, shape).clip(shape).background(solidSurfaceColor ?: colors.elevated)
    Layout(modifier = modifier.pointerInput(scroll, stops, gesturesEnabled) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            pointerDown[0] = true
            try {
                gesture[0] = atStart?.invoke() ?: (scroll.value == 0)
                gesture[1] = false; gesture[2] = false
                if (initialized && !dragging) raw[0] = height.value
                do { val event = awaitPointerEvent(PointerEventPass.Initial) } while (event.changes.any { it.pressed })
            } finally { pointerDown[0] = false }
        }
    }.then(surface), content = {
        Box(Modifier.fillMaxWidth().height(ClassyU13Metrics.panelHandleHeight)
            .draggable(rememberDraggableState { delta ->
                if (enabled && stops.isNotEmpty()) {
                    raw[0] += delta * sign
                    val bounds = if (dismissAllowed) floatArrayOf(0f, *stops.toFloatArray()) else stops.toFloatArray()
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { height.snapTo(panelVisibleHeight(raw[0], bounds, reduced)) }
                }
            }, Orientation.Vertical, enabled = gesturesEnabled, onDragStarted = { startDrag() },
                onDragStopped = { if (enabled) settleLatest(it * sign).join() })
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = gesturesEnabled,
                onClickLabel = handleClickLabel.ifBlank { defaultClick }) {
                state.moveTo(managedPanelNextDetent(state.detent, twoDetents))
            }.semantics { contentDescription = handleDescription.ifBlank { defaultHandle }; role = Role.Button
                stateDescription = if (twoDetents && state.detent != 2) contentName else names[state.detent.coerceAtMost(names.lastIndex)] },
            contentAlignment = Alignment.Center) {
            Box(Modifier.size(ClassyU13Metrics.panelHandleWidth, ClassyU13Metrics.panelHandleStroke)
                .clip(ClassyShapes.capsule).background(colors.contentTertiary))
        }
        Column(Modifier.fillMaxWidth().padding(innerPadding ?: PaddingValues(horizontal = ClassyU13Metrics.panelInset,
            vertical = ClassySpace.sectionBottom))) { header?.invoke(this) }
        val body = Modifier.nestedScroll(nested).then(if (contentScrollsInternally) Modifier.classyFadingEdges(scroll).verticalScroll(scroll) else Modifier)
        Column(body.padding(innerPadding ?: PaddingValues(horizontal = ClassyU13Metrics.panelInset, vertical = ClassySpace.sectionBottom)),
            verticalArrangement = Arrangement.spacedBy(ClassySpace.groupGap), content = content)
    }) { children, constraints ->
        val full = with(density) { availableHeight.toPx() }.roundToInt().coerceAtMost(constraints.maxHeight).coerceAtLeast(1)
        val width = constraints.maxWidth
        val handle = children[0].measure(Constraints.fixedWidth(width))
        val head = children[1].measure(Constraints(0, width, 0, (full - handle.height).coerceAtLeast(0)))
        val naturalBody = if (contentHeightDetent) children[2].minIntrinsicHeight(width) else 0
        val detents = managedPanelDetents(full.toFloat(), with(density) { collapsed.toPx() },
            (handle.height + head.height + naturalBody).toFloat(), fractions, contentHeightDetent)
        if (!state.hasMeasured) {
            state.hasMeasured = true
            state.moveTo(managedPanelInitialDetent(if (twoDetents) state.detent.coerceAtLeast(1) else state.detent,
                contentHeightDetent, density.fontScale, (handle.height + head.height + naturalBody).toFloat(), full.toFloat()))
        }
        val newStops = detents.toList()
        if (stops != newStops) stops = newStops
        val index = if (twoDetents) state.detent.coerceAtLeast(1) else state.detent
        val visible = (if (initialized) height.value else detents[index]).roundToInt().coerceIn(0, full)
        val bodyHeight = (visible - handle.height - head.height).coerceAtLeast(0)
        val body = children[2].measure(Constraints(width, width, bodyHeight, bodyHeight))
        layout(width, visible) {
            if (!anchorTop) { handle.place(0, 0); head.place(0, handle.height); body.place(0, handle.height + head.height) }
            else { head.place(0, 0); body.place(0, head.height); handle.place(0, head.height + bodyHeight) }
        }
    }
}
