package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

@Stable
internal class ScheduleGridViewportState {
    var height by mutableIntStateOf(0)
        private set
    var expandedHeight by mutableIntStateOf(0)
        private set
    private var width = -1
    private var fitInvalidated = true

    private var targetIdentity: Any? = null
    private var targetWidth = -1

    fun expandedTargetFor(width: Int, identity: Any, height: Int, collapsed: Boolean) {
        if (collapsed || height <= 0) return
        val changed = targetWidth != width || targetIdentity != identity
        targetWidth = width
        targetIdentity = identity
        expandedHeight = if (changed) height else maxOf(expandedHeight, height)
    }

    fun expandedTarget(height: Int, collapsed: Boolean) {
        if (!collapsed && height > 0) expandedHeight = height
    }

    fun placement(height: Int) {
        this.height = height
    }

    fun header(width: Int, height: Int, collapsed: Boolean) {
        val widthChanged = this.width != width
        this.width = width
        placement(height)
        if (widthChanged) {
            fitInvalidated = true
        }
        if (!collapsed && height > 0) {
            expandedHeight = if (fitInvalidated) height else maxOf(expandedHeight, height)
            fitInvalidated = false
        }
    }
}

internal val LocalScheduleChromeObserver = staticCompositionLocalOf<((ScheduleChromeState?) -> Unit)?> { null }
internal val LocalGridConstraintObserver = staticCompositionLocalOf<(() -> Unit)?> { null }
internal val LocalScheduleGridViewportObserver = staticCompositionLocalOf<((ScheduleGridViewportState) -> Unit)?> { null }

internal val LocalScheduleGridViewport = staticCompositionLocalOf<ScheduleGridViewportState?> { null }

@Composable
internal fun ScheduleGridScrollTail() {
    val viewport = LocalScheduleGridViewport.current ?: return
    Spacer(Modifier.fillMaxWidth().layout { measurable, constraints ->
        val height = viewport.expandedHeight.coerceIn(constraints.minHeight, constraints.maxHeight)
        val child = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
        layout(child.width, height) { child.placeRelative(0, 0) }
    })
}
