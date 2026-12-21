package com.imsx3d.classy.ui.classy

import android.view.View
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.WeakHashMap

private val sheetHosts = WeakHashMap<View, ClassyBottomSheetHost>()
private var lastSheetOrder = 0L

internal class ClassyBottomSheetHost {
    private data class Entry(val request: Any, val order: Long)

    private val requests = mutableStateListOf<Entry>()
    private var owner by mutableStateOf<Any?>(null)
    val occupied get() = requests.isNotEmpty()
    fun next(request: Any) = owner == null && requests.minByOrNull { it.order }?.request === request
    fun owns(request: Any) = owner === request
    fun claim(request: Any) { if (next(request)) owner = request }
    fun enqueue(request: Any, restoredOrder: Long?): Long {
        val order = restoredOrder ?: (lastSheetOrder + 1L)
        lastSheetOrder = maxOf(lastSheetOrder, order)
        requests.add(Entry(request, order))
        return order
    }
    fun release(request: Any) {
        requests.removeAll { it.request === request }
        if (owns(request)) owner = null
    }
}

internal val LocalClassyBottomSheetHost = androidx.compose.runtime.staticCompositionLocalOf<ClassyBottomSheetHost?> { null }

@Composable
internal fun classyBottomSheetHost(): ClassyBottomSheetHost {
    LocalClassyBottomSheetHost.current?.let { return it }
    val rootView = LocalView.current.rootView
    return remember(rootView) { sheetHosts.getOrPut(rootView) { ClassyBottomSheetHost() } }
}

@Composable
internal fun rememberClassyBottomSheetAdmission(host: ClassyBottomSheetHost, requested: Boolean): Boolean {
    val request = remember(host) { Any() }
    var order by rememberSaveable { mutableStateOf<Long?>(null) }
    DisposableEffect(host, request, requested) {
        order = if (requested) host.enqueue(request, order) else null
        onDispose { if (requested) host.release(request) }
    }
    if (requested && host.next(request)) SideEffect { host.claim(request) }
    return requested && host.owns(request)
}

@Stable
internal class ClassyFittedSheetDrag {
    var offset by mutableFloatStateOf(0f)
    var panelHeight = 0
    var hasPointer = false
    var pulling = false
    var rebound: Job? = null
}

@Composable
internal fun rememberClassyFittedSheetDrag() = remember { ClassyFittedSheetDrag() }

@Composable
internal fun ClassyFittedSheetDrag.surfaceModifier(
    progress: () -> Float,
    opacity: () -> Float,
    reduced: Boolean,
    clearance: Dp = ClassyU13Metrics.shadow,
): Modifier = Modifier.onSizeChanged { panelHeight = it.height }
    .graphicsLayer {
        val visible = progress().coerceIn(0f, 1f)
        alpha = opacity().coerceIn(0f, 1f)
        translationY = if (reduced) 0f else offset * visible + (size.height + clearance.toPx()) * (1f - visible)
    }.testTag("classy-bottom-sheet")

@Composable
internal fun ClassyFittedSheetDrag.pointerModifier(): Modifier = Modifier.pointerInput(this) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        hasPointer = true
        try {
            do { val event = awaitPointerEvent(PointerEventPass.Initial) } while (event.changes.any { it.pressed })
        } finally { hasPointer = false }
    }
}

@Composable
internal fun ClassyFittedSheetDrag.interactionModifiers(
    enabled: Boolean,
    reduced: Boolean,
    contentAtStart: () -> Boolean,
    onDismiss: () -> Boolean,
): Pair<Modifier, Modifier> {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val active by rememberUpdatedState(enabled)
    val noMotion by rememberUpdatedState(reduced)
    val atStart by rememberUpdatedState(contentAtStart)
    val dismiss by rememberUpdatedState(onDismiss)
    val thresholdFloor = with(density) { 40.dp.toPx() }
    val thresholdLimit = with(density) { 120.dp.toPx() }
    val minimumFlingTravel = with(density) { 8.dp.toPx() }
    val minimumFlingSpeed = with(density) { 700.dp.toPx() }
    fun move(delta: Float): Float {
        rebound?.cancel()
        val previous = offset
        offset = (offset + delta).coerceIn(0f, panelHeight.toFloat())
        return offset - previous
    }
    fun settle(velocity: Float) {
        pulling = false
        val distance = (panelHeight * .28f).coerceIn(thresholdFloor, thresholdLimit)
        if (active && (offset + velocity.coerceAtMost(0f) * .06f >= distance ||
                (offset >= minimumFlingTravel && velocity >= minimumFlingSpeed)) && dismiss()) return
        if (offset == 0f) return
        rebound?.cancel()
        if (noMotion) offset = 0f
        else rebound = scope.launch { animate(offset, 0f, animationSpec = ClassyMotion.sheet.spec()) { value, _ -> offset = value } }
    }
    val release by rememberUpdatedState<(Float) -> Unit> { settle(it) }
    val nested = remember(this) { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (active && hasPointer && source == NestedScrollSource.UserInput && pulling)
                Offset(0f, move(available.y)) else Offset.Zero

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (!active || !hasPointer || source != NestedScrollSource.UserInput || available.y <= 0f || !atStart()) return Offset.Zero
            pulling = true
            return Offset(0f, move(available.y))
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (!pulling) return Velocity.Zero
            release(available.y)
            return available
        }
    } }
    val handle = Modifier.testTag("classy-bottom-sheet-handle")
        .draggable(rememberDraggableState { if (active) move(it) }, Orientation.Vertical,
            enabled = enabled, onDragStopped = { release(it) })
    return handle to Modifier.nestedScroll(nested)
}
