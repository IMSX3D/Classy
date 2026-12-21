package com.imsx3d.classy.ui.component

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates

class CourseDetailAnchors {
    internal val coordinates = mutableMapOf<Long, LayoutCoordinates>()
    var selectedBounds by mutableStateOf<Rect?>(null)
    fun select(id: Long) { selectedBounds = coordinates[id]?.takeIf { it.isAttached }?.boundsInWindow() }
}
val LocalCourseDetailAnchors = staticCompositionLocalOf<CourseDetailAnchors?> { null }
@Composable
fun CourseDetailAnchorProvider(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCourseDetailAnchors provides remember { CourseDetailAnchors() }, content = content)
}
@Composable
fun Modifier.courseDetailAnchor(id: Long): Modifier {
    val anchors = LocalCourseDetailAnchors.current
    DisposableEffect(anchors, id) { onDispose { anchors?.coordinates?.remove(id) } }
    return onPlaced { anchors?.coordinates?.set(id, it) }
}
