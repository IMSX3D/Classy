package com.imsx3d.classy.ui.classy

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.imsx3d.classy.diagnostics.accentBounds
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.classy.glass.ClassyGlassState
import com.imsx3d.classy.ui.classy.glass.GlassMotion
import com.imsx3d.classy.ui.classy.glass.GlassThickness
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.classy.glass.classyGlass
import com.imsx3d.classy.ui.classy.glass.classyGlassLight
import com.imsx3d.classy.ui.classy.glass.glassContentColors
import com.imsx3d.classy.ui.classy.glass.rememberGlassLuminance
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val GlassButtonDiameter = 44.dp

@Composable
fun ClassyGlassButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    glass: ClassyGlassState? = LocalClassyGlass.current,
    separateTouchTarget: Boolean = false,
) {
    GlassPressable(ClassyShapes.capsule, GlassThickness.Small, onClick, glass,
        if (separateTouchTarget) modifier.size(ClassyLayout.minimumTouchTarget) else modifier.size(GlassButtonDiameter),
        contentDescription, separateTouchTarget = separateTouchTarget) { fg ->
        ClassyIcon(icon, tint = tint ?: fg.contentPrimary, size = 22.dp)
    }
}

@Composable
fun ClassyGlassCapsule(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color? = null,
    expandable: Boolean = true,
    glass: ClassyGlassState? = LocalClassyGlass.current,
    expanded: Boolean = false
) {
    GlassPressable(CapsuleShape, GlassThickness.Medium, onClick, glass, modifier.heightIn(min = 44.dp), null) { fg ->
        val color = color ?: fg.contentPrimary
        Row(
            Modifier.padding(start = 16.dp, end = if (expandable) 10.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ClassyText(text, style = ClassyType.calloutEmphasized, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (expandable) ClassyIcon(if (expanded) ClassyFacadeIcons.down.filled else ClassyFacadeIcons.down.outline,
                tint = color, size = 18.dp)
        }
    }
}

private val CapsuleShape = ClassyShapes.capsule

@Composable
fun ClassyGlassCapsuleContent(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 44.dp,
    accentTime: Boolean = false,
    accentId: String = "",
    content: @Composable (ClassyColors) -> Unit
) {
    GlassPressable(CapsuleShape, GlassThickness.Medium, onClick, LocalClassyGlass.current,
        modifier.heightIn(min = minHeight), null, accentTime, accentId, content = content)
}

@Composable
private fun GlassPressable(
    shape: Shape,
    thickness: GlassThickness,
    onClick: () -> Unit,
    glass: ClassyGlassState?,
    modifier: Modifier,
    description: String?,
    accentTime: Boolean = false,
    accentId: String = "",
    separateTouchTarget: Boolean = false,
    content: @Composable (ClassyColors) -> Unit
) {
    val headerReview = if (com.imsx3d.classy.ui.classy.glass.LocalClassyCompactShadow.current)
        LocalHeaderControlReview.current else HeaderControlReview.Current
    val luminance = rememberGlassLuminance(glass, thickness)
    val baseForeground = glassContentColors(luminance, glass)
    val scene = LocalSceneAccent.current
    val foreground = if (accentTime && scene != null) {
        val patches = luminance?.surfaceRegion(.5f, .5f, .45f, .4f).orEmpty()
        val surfaces = patches.ifEmpty { listOf(com.imsx3d.classy.ui.classy.glass.classyGlassSurfaceFill(thickness,glass)
            .compositeOver(ClassyTheme.colors.page)) }
        baseForeground.copy(contentPrimary = scene.color(AccentRole.Time,surfaces,name=accentId).color)
    } else baseForeground
    val motion = glass?.motion ?: GlassMotion()
    val reduced = glass?.reducedMotion ?: false
    val scope = rememberCoroutineScope()
    val press = remember { Animatable(0f, visibilityThreshold = 0.001f) }
    var touch by remember { mutableStateOf(Offset.Zero) }
    val pressSpec = spring(motion.pressDamping, motion.pressStiffness, 0.001f)
    val releaseSpec = spring(motion.releaseDamping, motion.releaseStiffness, 0.001f)
    val activation = Modifier
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
        .semantics {
            role = Role.Button
            if (description != null) contentDescription = description
        }
    Box(
        modifier
            .then(if(accentId.isNotEmpty()) Modifier.accentBounds(accentId) else Modifier)
            .pointerInput(reduced, separateTouchTarget) {
                if (reduced) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val diameter = GlassButtonDiameter.roundToPx()
                    val faceOrigin = if (separateTouchTarget) Offset(
                        ((size.width - diameter).coerceAtLeast(0) / 2f).roundToInt().toFloat(),
                        ((size.height - diameter).coerceAtLeast(0) / 2f).roundToInt().toFloat(),
                    ) else Offset.Zero
                    touch = down.position - faceOrigin
                    scope.launch { press.animateTo(1f, pressSpec) }
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.firstOrNull { it.id == down.id }?.let { touch = it.position - faceOrigin }
                    } while (event.changes.any { it.pressed })
                    scope.launch { press.animateTo(0f, releaseSpec) }
                }
            }
            .then(if (separateTouchTarget) activation.wrapContentSize().size(GlassButtonDiameter) else Modifier)
            .classyGlass(
                shape, thickness, glass,
                compactShadowOpacityScale = if (headerReview == HeaderControlReview.Boundary) 4f / 3f else 1f,
                blurScale = { if (glass?.material?.refracts == true) 0f else 1f - 0.7f * press.value.coerceIn(0f, 1f) },
                refractionScale = { 1f + 0.6f * press.value },
                luminance = luminance,
                evidenceId = accentId,
                layerBlock = {
                    val s = 1f + (motion.iconPressScale - 1f) * press.value
                    scaleX *= s
                    scaleY *= s
                }
            )
            .then(if (headerReview == HeaderControlReview.Boundary) Modifier.headerBoundary(shape) else Modifier)
            .classyGlassLight({ press.value }, { touch }, motion, enabled = !reduced)
            .then(if (separateTouchTarget) Modifier else activation),
        contentAlignment = Alignment.Center
    ) { content(foreground) }
}


fun Modifier.classyFadingEdges(
    state: androidx.compose.foundation.ScrollState,
    top: Dp = FADE_EDGE,
    bottom: Dp = FADE_EDGE
): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val t = if (state.canScrollBackward) top.toPx() else 0f
        val b = if (state.canScrollForward) bottom.toPx() else 0f
        if (t > 0f) drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = t),
            size = Size(size.width, t),
            blendMode = BlendMode.DstIn
        )
        if (b > 0f) drawRect(
            brush = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - b, endY = size.height),
            topLeft = Offset(0f, size.height - b),
            size = Size(size.width, b),
            blendMode = BlendMode.DstIn
        )
    }

val FADE_EDGE = 24.dp
