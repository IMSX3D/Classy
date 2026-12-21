package com.imsx3d.classy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassySameWindowLayer
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.LocalClassyBottomSheetHost
import com.imsx3d.classy.ui.classy.classyBottomSheetHost
import com.imsx3d.classy.ui.classy.interactionModifiers
import com.imsx3d.classy.ui.classy.rememberClassyBottomSheetAdmission
import com.imsx3d.classy.ui.classy.rememberClassyFittedSheetDrag
import com.imsx3d.classy.ui.classy.surfaceModifier

internal interface CourseDetailWindowHost {
    @Composable fun Render(onDismiss: () -> Unit, content: @Composable () -> Unit)
}

internal val LocalCourseDetailWindowHost = staticCompositionLocalOf<CourseDetailWindowHost?> { null }

private object InlineCourseDetailHost : CourseDetailWindowHost {
    @Composable override fun Render(onDismiss: () -> Unit, content: @Composable () -> Unit) = content()
}

@Composable
internal fun CourseDetailCarrier(
    requested: Boolean,
    onDismiss: () -> Unit,
    prewarm: Boolean = false,
    prepareContent: Boolean = false,
    content: @Composable (active: Boolean) -> Unit,
) {
    val host = classyBottomSheetHost()
    var mounted by remember { mutableStateOf(false) }
    val admitted = rememberClassyBottomSheetAdmission(host, requested || mounted)
    val active = requested && admitted
    val body: @Composable () -> Unit = {
        if (active) {
            DisposableEffect(Unit) {
                mounted = true
                onDispose { mounted = false }
            }
        }
        CompositionLocalProvider(LocalClassyBottomSheetHost provides host) { content(active) }
    }
    if (LocalCourseDetailWindowHost.current != null) {
        if (active) body()
    } else {
        ClassySameWindowLayer(active, onDismiss, prewarm = prewarm, prepareContent = prepareContent) {
            CompositionLocalProvider(LocalCourseDetailWindowHost provides InlineCourseDetailHost) { body() }
        }
    }
}

@Composable
internal fun CourseDetailSurface(progress: Float, reduced: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val measurementHost = LocalCourseDetailWindowHost.current
    if (measurementHost != null) {
        measurementHost.Render(onDismiss) { CourseDetailPanel(progress, reduced, onDismiss, content) }
    } else {
        CourseDetailPanel(progress, reduced, onDismiss, content)
    }
}

@Composable
private fun CourseDetailPanel(progress: Float, reduced: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .32f * progress))
            .testTag("classy-bottom-sheet-scrim")
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss))
        Box(Modifier.fillMaxSize().safeDrawingPadding().clipToBounds(), contentAlignment = Alignment.BottomCenter) {
            val drag = rememberClassyFittedSheetDrag()
            SideEffect {
                if (progress <= 0f) {
                    drag.rebound?.cancel()
                    drag.rebound = null
                    drag.offset = 0f
                    drag.hasPointer = false
                    drag.pulling = false
                }
            }
            DisposableEffect(drag) { onDispose { drag.rebound?.cancel() } }
            val (handleDrag) = drag.interactionModifiers(progress >= 1f, reduced, { false }, { onDismiss(); true })
            val sheetElevation = 16.dp
            Surface(Modifier.widthIn(max = com.imsx3d.classy.ui.theme.ClassyLayout.readingWidth).fillMaxWidth()
                .then(drag.surfaceModifier({ progress }, { if (progress > 0f) 1f else 0f }, reduced, sheetElevation)),
                color = ClassyTheme.colors.elevated, contentColor = ClassyTheme.colors.contentPrimary,
                shape = ClassyShapes.rounded(24.dp), shadowElevation = sheetElevation) {
                Column {
                    Box(Modifier.fillMaxWidth().height(48.dp).then(handleDrag), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(36.dp, 4.dp).background(ClassyTheme.colors.contentTertiary, ClassyShapes.capsule))
                    }
                    content()
                }
            }
        }
    }
}
