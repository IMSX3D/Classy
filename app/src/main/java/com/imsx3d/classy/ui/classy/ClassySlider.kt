package com.imsx3d.classy.ui.classy

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.classy.glass.ClassyMaterial
import com.imsx3d.classy.ui.classy.glass.classyGlassSliderLens
import com.imsx3d.classy.ui.classy.glass.glassLayer
import com.imsx3d.classy.ui.classy.glass.rememberClassyGlass
import com.imsx3d.classy.ui.classy.glass.rememberGlassLayer
import com.imsx3d.classy.ui.theme.ClassyLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs

internal val LiquidAppleSliderActive = Color(0xFF006EFC)
internal val LiquidAppleSliderInactive = Color(0xFFD4D4D7)
internal val LiquidAppleSliderThumb = Color(0xFFFCFCFC)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClassySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
    steps: Int = 0,
    spectrum: List<Color>? = null,
) {
    UnifiedClassySlider(value, onValueChange, valueRange, modifier,
        onValueChangeFinished, enabled, steps, spectrum, clarityReference = false)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiquidGlassClaritySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    UnifiedClassySlider(value, onValueChange, valueRange, modifier,
        onValueChangeFinished, enabled, clarityReference = true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnifiedClassySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier,
    onValueChangeFinished: (() -> Unit)?,
    enabled: Boolean,
    steps: Int = 0,
    spectrum: List<Color>? = null,
    clarityReference: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val fallbackGlass = rememberClassyGlass(if (clarityReference) ClassyMaterial.Liquid else ClassyMaterial.Solid)
    val glass = if (clarityReference) fallbackGlass else LocalClassyGlass.current ?: fallbackGlass
    val active = if (clarityReference) LiquidAppleSliderActive else colors.primary
    val trackSource = rememberGlassLayer()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val directionAwareSpectrum = remember(spectrum, rtl) { if (rtl) spectrum?.asReversed() else spectrum }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val state = remember(valueRange, steps) {
        SliderState(value, steps, valueRange).apply {
            shouldAutoSnap = false
        }
    }
    SideEffect {
        if (state.value != value) state.value = value
    }
    val reduced = glass.reducedMotion || !android.animation.ValueAnimator.areAnimatorsEnabled()
    val held = enabled && (pressed || state.isDragging)
    val emphasis by animateFloatAsState(
        targetValue = if (held) 1f else 0f,
        animationSpec = if (reduced) snap() else ClassyMotion.press.spec(),
        label = "liquid clarity slider thumb",
    )
    var speed by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(held, reduced, state) {
        speed = 0f
        if (held && !reduced) {
            var previous = state.coercedValueAsFraction
            var lastChange = 0L
            snapshotFlow { state.coercedValueAsFraction }.collectLatest { fraction ->
                val now = android.os.SystemClock.uptimeMillis()
                if (lastChange != 0L) {
                    speed = (abs(fraction - previous) * 200f / (now - lastChange).coerceAtLeast(8)).coerceIn(0f, 1f)
                }
                previous = fraction
                lastChange = now
                delay(80)
                speed = 0f
            }
        }
    }
    val stretch by animateFloatAsState(
        targetValue = if (held && !reduced) speed else 0f,
        animationSpec = if (reduced) snap() else ClassyMotion.press.spec(),
        label = "liquid clarity slider stretch",
    )
    Slider(
        state = state,
        enabled = enabled,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().height(ClassyLayout.minimumTouchTarget),
        thumb = {
            Box(Modifier.width(48.dp).height(ClassyLayout.minimumTouchTarget), contentAlignment = Alignment.Center) {
                val canRefract = glass.material == ClassyMaterial.Liquid && spectrum == null
                val width = 36.dp + 12.dp * emphasis + 8.dp * stretch
                val height = 24.dp + 11.dp * emphasis - 5.dp * stretch
                if (canRefract && emphasis > .01f) {
                    Box(Modifier.requiredSize(width, height)
                        .classyGlassSliderLens(trackSource, { emphasis }, glass.dark))
                }
                val restingAlpha = if (canRefract) (1f - emphasis).coerceIn(0f, 1f) else 1f
                if (restingAlpha > .01f) {
                    val ink = if (!enabled) colors.surfaceVariant else if (clarityReference) LiquidAppleSliderThumb
                    else lerp(LiquidAppleSliderThumb, colors.primary, emphasis * .12f)
                    val shadow = androidx.compose.ui.graphics.DefaultShadowColor.copy(alpha = restingAlpha)
                    Box(Modifier.requiredSize(width, height)
                        .shadow(2.dp, ClassyShapes.capsule, clip = false, ambientColor = shadow, spotColor = shadow)
                        .graphicsLayer { alpha = restingAlpha }
                        .background(ink, ClassyShapes.capsule))
                    if (spectrum != null) Canvas(Modifier.requiredSize(width, height)) {
                        drawRoundRect(colors.onSurface.copy(alpha = .55f), cornerRadius = CornerRadius(size.height / 2f),
                            style = Stroke(1.dp.toPx()))
                    }
                }
            }
        },
        track = { slider ->
            Canvas(
                Modifier.fillMaxWidth().height(ClassyLayout.minimumTouchTarget)
                    .then(if (glass.material == ClassyMaterial.Liquid) Modifier.glassLayer(trackSource) else Modifier)
            ) {
                val height = (5.5.dp - 0.7.dp * stretch).toPx()
                val fraction = slider.coercedValueAsFraction
                val fillWidth = size.width * fraction
                val top = center.y - height / 2f
                val radius = CornerRadius(height / 2f)
                val inactive = if (glass.dark) LiquidAppleSliderInactive.copy(alpha = .38f)
                else LiquidAppleSliderInactive
                if (directionAwareSpectrum != null) {
                    drawRoundRect(Brush.horizontalGradient(directionAwareSpectrum), Offset(0f, top),
                        androidx.compose.ui.geometry.Size(size.width, height), radius, alpha = if (enabled) 1f else .42f)
                } else {
                drawRoundRect(inactive, Offset(0f, top), androidx.compose.ui.geometry.Size(size.width, height), radius)
                if (fillWidth > 0f) {
                    drawRoundRect(if (enabled) active else colors.outline,
                        Offset(if (rtl) size.width - fillWidth else 0f, top),
                        androidx.compose.ui.geometry.Size(fillWidth, height), radius)
                }
                if (steps > 0) for (index in 0..steps + 1) {
                    val fractionAtTick = index.toFloat() / (steps + 1)
                    val x = size.width * if (rtl) 1f - fractionAtTick else fractionAtTick
                    val inset = 2.dp.toPx().coerceAtMost(size.width / 2f)
                    drawCircle(if (fractionAtTick <= fraction && enabled) colors.onPrimary else colors.onSurfaceVariant,
                        radius = 1.25.dp.toPx(), center = Offset(x.coerceIn(inset, size.width - inset), center.y))
                }
                }
            }
        },
    )
}
