package com.imsx3d.classy.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.glass.GlassForegroundPolicy
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.classy.glass.rememberSystemReducedMotion
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.SelectionStyle
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.theme.selectedSurfaceColors
import kotlin.math.roundToInt

private val SegmentTrackShape = ClassyShapes.rounded(SelectionStyle.CornerRadius + SelectionStyle.Inset)
private val SegmentLabelInset = 8.dp
private val SegmentContentInset = SegmentLabelInset + SelectionStyle.Inset

private data class SegmentMeasure(val seatPx: Int, val labelHeightPx: Int)

@Composable
private fun measureSegments(labels: List<String>, style: TextStyle): SegmentMeasure {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(labels, style, density, measurer) {
        val sizes = labels.map { measurer.measure(it, style, maxLines = 1, softWrap = false).size }
        with(density) {
            SegmentMeasure(
                seatPx = maxOf(ClassyLayout.minimumTouchTarget.roundToPx(),
                    (sizes.maxOfOrNull { it.width } ?: 0) + 2 * SegmentContentInset.roundToPx()),
                labelHeightPx = sizes.maxOfOrNull { it.height } ?: 0,
            )
        }
    }
}

@Composable
fun segmentedTabWidth(options: List<String>): Dp {
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    val measure = measureSegments(options, style)
    return with(LocalDensity.current) { (measure.seatPx * options.size).toDp() }
}

internal fun segmentBoundaryAt(index: Int, width: Int, count: Int): Int = index * width / count

@Composable
fun <T> SegmentedSwitcher(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    carrierColor: Color = MaterialTheme.colorScheme.surface,
    minimumHeight: Dp = ClassyLayout.minimumTouchTarget,
    available: (T) -> Boolean = { true },
) = SegmentedSwitcher(options, selected, onSelect, modifier, enabled, carrierColor, minimumHeight, available,
    framed = true, optionRole = Role.RadioButton)

@Composable
fun <T> ContentViewTabs(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    carrierColor: Color,
    modifier: Modifier = Modifier,
) {
    val width = segmentedTabWidth(options.map { it.second }).coerceAtLeast(96.dp * options.size)
    SegmentedSwitcher(options, selected, onSelect, modifier.width(width), true, carrierColor,
        ClassyLayout.minimumTouchTarget, { true }, framed = false, optionRole = Role.Tab)
}

@Composable
private fun <T> SegmentedSwitcher(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    carrierColor: Color,
    minimumHeight: Dp,
    available: (T) -> Boolean,
    framed: Boolean,
    optionRole: Role,
) {
    if (options.isEmpty()) return
    val theme = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    val trackColor = carrierColor.compositeOver(theme.surface)
    val selection = selectedSurfaceColors(trackColor)
    val thumbColor = selection.container
    val surfaces = listOf(trackColor, thumbColor)
    val primary = GlassForegroundPolicy.primary(surfaces)
    val secondary = GlassForegroundPolicy.secondary(primary, surfaces)
    val selectedInk = GlassForegroundPolicy.selected(selection.content, primary, surfaces)
    val selectedIndex = options.indexOfFirst { it.first == selected }
    val count = options.size
    val density = LocalDensity.current
    val measure = measureSegments(options.map { it.second }, style)
    val idealWidth = measure.seatPx * count
    val rowHeight = with(density) {
        maxOf(maxOf(minimumHeight, ClassyLayout.minimumTouchTarget).roundToPx(),
            measure.labelHeightPx + 2 * SegmentContentInset.roundToPx())
    }
    val frame = if (framed) {
        val outline = primary.copy(alpha = if (selection.isDark) .16f else .095f)
        Modifier.border(.75.dp, outline, SegmentTrackShape)
    } else Modifier
    val reduced = LocalClassyGlass.current?.reducedMotion ?: rememberSystemReducedMotion()
    val position = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex, count, reduced) {
        if (reduced || selectedIndex < 0 || position.value !in 0f..(count - 1).toFloat()) {
            position.snapTo(selectedIndex.toFloat())
        } else position.animateTo(selectedIndex.toFloat(), SleepyThumbSpring)
    }
    val policy = remember(measure.seatPx, count, rowHeight) { SegmentTrackMeasure(measure.seatPx, count, rowHeight) }
    Layout(
        modifier = modifier.then(frame).selectableGroup()
            .segmentThumb(thumbColor, count, idealWidth) { stacked ->
                if (stacked || reduced) selectedIndex.toFloat() else position.value
            },
        measurePolicy = policy,
        content = {
            options.forEachIndexed { index, (value, label) ->
                SegmentOption(label, index == selectedIndex, enabled && available(value), style, selectedInk, secondary, optionRole,
                    onClick = { onSelect(value) })
            }
        }
    )
}

private class SegmentTrackMeasure(seatWidth: Int, private val count: Int, private val rowHeight: Int) : MeasurePolicy {
    private val idealWidth = seatWidth * count
    private val minimumWidth = seatWidth

    private fun contentHeight(children: List<IntrinsicMeasurable>, width: Int): Int =
        if (width >= idealWidth) rowHeight
        else maxOf(rowHeight, children.maxOf { it.minIntrinsicHeight(width) }) * count

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = minimumWidth

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = idealWidth

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        contentHeight(measurables, width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        contentHeight(measurables, width)

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else maxOf(idealWidth, constraints.minWidth)
        val height = constraints.constrainHeight(contentHeight(measurables, width))
        val stacked = width < idealWidth
        val span = if (stacked) height else width
        val offsets = (0..count).map { segmentBoundaryAt(it, span, count) }
        val seats = measurables.mapIndexed { index, child ->
            val seat = offsets[index + 1] - offsets[index]
            child.measure(if (stacked) Constraints.fixed(width, seat) else Constraints.fixed(seat, height))
        }
        return layout(width, height) {
            seats.forEachIndexed { index, child ->
                child.placeRelative(if (stacked) 0 else offsets[index], if (stacked) offsets[index] else 0)
            }
        }
    }
}

private fun Modifier.segmentThumb(fill: Color, count: Int, idealWidth: Int, progress: (Boolean) -> Float): Modifier = drawWithCache {
    val inset = SelectionStyle.Inset.roundToPx().toFloat()
    val stacked = size.width.roundToInt() < idealWidth
    val span = (if (stacked) size.height else size.width).roundToInt()
    val edges = (0..count).map { segmentBoundaryAt(it, span, count) }
    onDrawBehind {
        val rawPosition = progress(stacked)
        if (rawPosition >= 0f) {
            val position = rawPosition.coerceAtMost((count - 1).toFloat())
            val start = position.toInt()
            val end = (start + 1).coerceAtMost(count - 1)
            val fraction = position - start
            val leading = edges[start] + (edges[end] - edges[start]) * fraction
            val trailing = edges[start + 1] + (edges[end + 1] - edges[start + 1]) * fraction
            val thumbWidth = if (stacked) size.width else trailing - leading
            val thumbHeight = if (stacked) trailing - leading else size.height
            val left = if (stacked) 0f else if (layoutDirection == LayoutDirection.Rtl) size.width - trailing else leading
            val top = if (stacked) leading else 0f
            val outline = SelectionStyle.Shape.createOutline(Size((thumbWidth - inset * 2).coerceAtLeast(0f),
                (thumbHeight - inset * 2).coerceAtLeast(0f)), layoutDirection, this)
            translate(left = left + inset, top = top + inset) { drawOutline(outline, fill) }
        }
    }
}

@Composable
private fun SegmentOption(
    label: String,
    active: Boolean,
    enabled: Boolean,
    style: TextStyle,
    selectedInk: Color,
    secondary: Color,
    optionRole: Role,
    onClick: () -> Unit,
) {
    val shape = SelectionStyle.Shape
    val inset = SelectionStyle.Inset
    Box((if (enabled) Modifier.noRippleClickable(feedbackShape = shape, feedbackInset = inset,
        onClick = onClick) else Modifier).semantics(mergeDescendants = true) {
        role = optionRole
        this.selected = active
        if (!enabled) disabled()
    }, contentAlignment = Alignment.Center) {
        Text(label, modifier = Modifier.padding(SegmentContentInset),
            style = if (active) style else style.copy(fontWeight = FontWeight.Normal),
            color = if (active) selectedInk else secondary,
            textAlign = TextAlign.Center)
    }
}
