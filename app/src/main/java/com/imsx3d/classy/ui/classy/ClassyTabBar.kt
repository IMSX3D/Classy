package com.imsx3d.classy.ui.classy

import androidx.compose.ui.draw.drawWithContent

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.imsx3d.classy.ui.classy.glass.ClassyGlassState
import com.imsx3d.classy.ui.classy.glass.ClassyMaterial
import com.imsx3d.classy.ui.classy.glass.CompactLiquidNavigationPolicy
import com.imsx3d.classy.ui.classy.glass.CompactPhotoAppearance
import com.imsx3d.classy.ui.classy.glass.drawCompactNavigationContact
import com.imsx3d.classy.ui.classy.glass.rememberGlassCombined
import com.imsx3d.classy.ui.classy.glass.rememberGlassPageBackdrop
import com.imsx3d.classy.ui.classy.glass.GlassForegroundPolicy
import com.imsx3d.classy.ui.classy.glass.GlassMotion
import com.imsx3d.classy.ui.classy.glass.GlassThickness
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.classy.glass.classyGlass
import com.imsx3d.classy.ui.classy.glass.classyGlassDroplet
import com.imsx3d.classy.ui.classy.glass.classyGlassSurfaceFill
import com.imsx3d.classy.ui.classy.glass.classyGlassSurfaceColor
import com.imsx3d.classy.ui.classy.glass.classyNavigationExteriorLens
import com.imsx3d.classy.ui.classy.glass.glassLayer
import com.imsx3d.classy.ui.classy.glass.rememberGlassLayer
import com.imsx3d.classy.ui.classy.glass.LocalCompactLiquidLiveCapture
import com.imsx3d.classy.ui.classy.glass.LocalCompactPhotoFrame
import com.imsx3d.classy.ui.classy.glass.rememberSystemReducedMotion
import com.imsx3d.classy.ui.classy.glass.navigationCapsuleLens
import com.imsx3d.classy.ui.classy.glass.navigationHeldPrism
import com.imsx3d.classy.ui.classy.glass.navigationHeldPhotoCenter
import androidx.compose.ui.graphics.luminance
import com.imsx3d.classy.ui.classy.glass.GlassSpec
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import com.imsx3d.classy.ui.component.traceMeasure
import com.imsx3d.classy.ui.theme.LocalDefaultLightNavigationPalette

@Immutable
data class ClassyTabItem(
    val icon: ImageVector,
    val label: String,
    val badge: Boolean = false,
    val selectedIcon: ImageVector = icon,
    val railIcon: ImageVector = icon,
    val railSelectedIcon: ImageVector = selectedIcon,
)

enum class ClassyTabBarStyle { Floating, Vertical, WideFloating }

internal val CompactLiquidNavigationAxis = HorizontalAlignmentLine { first, second -> minOf(first, second) }

object ClassyTabBarSpec {
    val floatingMargin = 16.dp
    val floatingLift = 12.dp
    val thickness = ClassyDockPhysics.HEIGHT.dp
    val railSeat = 60.dp
    val railMinWidth = 72.dp
    val pad = ClassyDockPhysics.PAD.dp
    val floatingOccupied = EnlargedNavigationGeometry.shellHeight + floatingLift
    val outerMargin = 18.dp
    val actionGap = EnlargedNavigationGeometry.actionGap
    val actionLayoutGap = 10.dp
    val actionHitInset = 2.dp
    val actionTarget = 48.dp
    val tailClearance = 8.dp
}

@Stable
class ClassyTabBarState {
    internal val position = Animatable(0f, visibilityThreshold = 0.001f)
    internal val collapse = Animatable(0f)
    internal var collapseInitialized = false
    internal var expandedMainPx = 0f
    internal var expandedCrossPx = 0f
    internal var expandedCompactSurfaceHeight by mutableStateOf(0.dp)
    internal var compactActionCoordinates by mutableStateOf<LayoutCoordinates?>(null)

    var placed by mutableStateOf(false)
        private set

    var targetIndex by mutableIntStateOf(-1)
        private set

    internal var appeared = false

    val value: Float get() = position.value
    val velocity: Float get() = position.velocity

    suspend fun moveTo(
        index: Int,
        animate: Boolean,
        spec: AnimationSpec<Float> = DefaultPositionSpec,
        initialVelocity: Float = position.velocity
    ) {
        targetIndex = index
        if (!animate || !placed) {
            position.snapTo(index.toFloat())
            placed = true
        } else {
            position.animateTo(index.toFloat(), spec, initialVelocity)
        }
    }

    internal suspend fun dragTo(value: Float, reduced: Boolean) {
        if (reduced) position.snapTo(value) else position.animateTo(value, ClassyMotion.follow.spec())
    }
}

private val DefaultPositionSpec = ClassyMotion.travel.spec()
internal data class NavigationInkBounds(val icon: Rect, val label: Rect, val text: TextLayoutResult)
internal val LocalNavigationInkObserver =
    androidx.compose.runtime.staticCompositionLocalOf<((Int, NavigationInkBounds) -> Unit)?> { null }
internal val LocalNavigationMeasuredPad = androidx.compose.runtime.staticCompositionLocalOf { 4.dp }
internal val LocalNavigationMinimumPitch = androidx.compose.runtime.staticCompositionLocalOf { 62.dp }
internal val LocalNavigationMeasuredShell = androidx.compose.runtime.staticCompositionLocalOf { 64.dp }
internal val LocalNavigationForceFixedFeedback = androidx.compose.runtime.staticCompositionLocalOf { false }
internal val LocalNavigationFallbackObserver = androidx.compose.runtime.staticCompositionLocalOf<((Boolean) -> Unit)?> { null }
internal val LocalNavigationHostManaged = androidx.compose.runtime.staticCompositionLocalOf { false }
internal val LocalNavigationTapOnly = androidx.compose.runtime.staticCompositionLocalOf { false }
internal val LocalCompactNavigationWidthBudget = androidx.compose.runtime.staticCompositionLocalOf { false }

internal object ClassyTabBarLayout {
    const val MIN_SEAT = 62f
    const val MIN_TOUCH_SEAT = 48f
    const val LABEL_PAD = 12f
    const val FLOATING_LABEL_PAD = 16f
    const val LABEL_MIN_GAP = 8f
    const val MAX_FONT_SCALE = 1.3f
    const val FLOATING_LENS_CROSS_INSET = 2f
    const val FOLDED_LENS = 44f

    data class Seats(val seat: Float, val labelScale: Float)

    fun fontCap(fontScale: Float): Float = if (fontScale <= MAX_FONT_SCALE) 1f else MAX_FONT_SCALE / fontScale

    fun floating(widestLabel: Float, count: Int, available: Float, density: Float = 1f): Seats {
        val natural = maxOf(MIN_SEAT, widestLabel + FLOATING_LABEL_PAD)
        val seatLimit = available.coerceAtLeast(0f) / count.coerceAtLeast(1)
        val seat = minOf((natural * density).roundToInt(), kotlin.math.floor(seatLimit * density + .001f).toInt()) / density
        return Seats(seat, fit(widestLabel, seat))
    }

    fun outerPadding(available: Dp, count: Int, hasAction: Boolean): Dp {
        val actionSpace = if (hasAction) ClassyTabBarSpec.actionTarget + ClassyTabBarSpec.actionGap else 0.dp
        val minimum = MIN_TOUCH_SEAT.dp * count + ClassyTabBarSpec.pad * 2 + actionSpace
        val preferred = if (hasAction) ClassyTabBarSpec.outerMargin - ClassyTabBarSpec.actionHitInset
            else ClassyTabBarSpec.floatingMargin
        return ((available - minimum) / 2).coerceIn(0.dp, preferred)
    }

    fun fit(widestLabel: Float, seat: Float, gap: Float = LABEL_MIN_GAP): Float {
        val room = seat - gap
        return if (widestLabel <= 0f || widestLabel <= room) 1f else (room / widestLabel).coerceIn(0.5f, 1f)
    }

    fun capsuleHeight(width: Float, contentWidth: Float, contentHeight: Float): Float {
        val w = width.coerceAtLeast(contentWidth + .01f)
        val delta = w - contentWidth
        if (delta >= contentHeight) return contentHeight
        val horizontal = (delta * delta + contentHeight * contentHeight) / (2 * delta)
        return if (horizontal <= w) horizontal else maxOf(w,
            contentHeight + w - kotlin.math.sqrt(w * w - contentWidth * contentWidth))
    }

    data class FloatingLens(val width: Float, val height: Float, val inkShift: Float)

    fun floatingInkShift(width: Float, height: Float, icon: Float, labelWidth: Float, labelHeight: Float,
        gap: Float, labelOffset: Float): Float? {
        val stack = icon + gap + labelHeight
        val iconTop = -stack / 2f
        val labelBottom = stack / 2f + labelOffset
        if (maxOf(icon, labelWidth) > width) return null
        fun reach(inkWidth: Float): Float {
            val radius = minOf(width, height) / 2f
            val distance = (inkWidth / 2f - (width / 2f - radius)).coerceAtLeast(0f)
            return height / 2f - radius + kotlin.math.sqrt((radius * radius - distance * distance).coerceAtLeast(0f))
        }
        val iconReach = reach(icon)
        val labelReach = reach(labelWidth)
        val minimum = maxOf(-iconReach - iconTop, -labelReach - (labelBottom - labelHeight))
        val maximum = minOf(iconReach - (iconTop + icon), labelReach - labelBottom)
        return if (minimum <= maximum) 0f.coerceIn(minimum, maximum) else null
    }

    fun floatingPixelInkShift(paintWidth: Int, paintHeight: Int, seatWidth: Int, seatHeight: Int,
        icon: Int, labels: List<IntSize>, gap: Int, labelOffset: Float, preferredShift: Float,
        edgeInset: Float): Float? {
        if (labels.isEmpty()) return null
        val labelHeight = labels.maxOf { it.height }
        val stack = icon + gap + labelHeight
        fun centeredSpan(width: Int) = (width + (seatWidth - width) % 2).toFloat()
        val iconSpan = centeredSpan(icon)
        val labelSpan = labels.maxOf { centeredSpan(it.width) }
        if (maxOf(iconSpan, labelSpan) + edgeInset * 2f > paintWidth) return null
        val stackCenter = ((seatHeight - stack) / 2f).roundToInt() + stack / 2f - seatHeight / 2f
        val paintCenter = ((seatHeight - paintHeight) / 2f).roundToInt() + paintHeight / 2f - seatHeight / 2f
        val iconTop = stackCenter - stack / 2f
        val labelBottom = stackCenter + stack / 2f + labelOffset
        fun reach(span: Float): Float {
            val radius = minOf(paintWidth, paintHeight) / 2f
            val distance = (span / 2f - (paintWidth / 2f - radius)).coerceAtLeast(0f)
            return paintHeight / 2f - radius + kotlin.math.sqrt((radius * radius - distance * distance).coerceAtLeast(0f))
        }
        val iconReach = reach(iconSpan)
        val labelReach = reach(labelSpan)
        val minimum = maxOf(
            paintCenter - iconReach - iconTop,
            paintCenter - labelReach - (labelBottom - labelHeight),
            -paintHeight / 2f + edgeInset - minOf(iconTop, labelBottom - labelHeight),
        )
        val maximum = minOf(
            paintCenter + iconReach - (iconTop + icon),
            paintCenter + labelReach - labelBottom,
            paintHeight / 2f - edgeInset - maxOf(iconTop + icon, labelBottom),
        )
        return if (minimum <= maximum) preferredShift.coerceIn(minimum, maximum) else null
    }

    fun floatingLens(seat: Float, icon: Float, labelWidth: Float, labelHeight: Float, gap: Float,
        availableHeight: Float, compactLiquid: Boolean = false, labelOffset: Float = 0f, paintOutset: Float = 0f,
        preferredWidth: Float? = null): FloatingLens {
        fun shift(width: Float, height: Float) = floatingInkShift(width + paintOutset * 2f,
            height + paintOutset * 2f, icon, labelWidth, labelHeight, gap, labelOffset)

        val baseWidth = maxOf(1f, preferredWidth ?: (seat - if (compactLiquid) FLOATING_LENS_CROSS_INSET * 2f else 8f))
        shift(baseWidth, availableHeight)?.let { return FloatingLens(baseWidth, availableHeight, it) }
        val width = if (compactLiquid) baseWidth else (seat - 2f).coerceAtLeast(baseWidth)
        shift(width, availableHeight)?.let { return FloatingLens(width, availableHeight, it) }
        var lower = availableHeight
        var upper = maxOf(lower, icon + gap + labelHeight + width + kotlin.math.abs(labelOffset) * 2f)
        if (shift(width, upper) == null) return FloatingLens(width, availableHeight, 0f)
        repeat(12) {
            val middle = (lower + upper) / 2f
            if (shift(width, middle) == null) lower = middle else upper = middle
        }
        return FloatingLens(width, upper, checkNotNull(shift(width, upper)))
    }

    fun usesCompactLiquid(floating: Boolean, requested: ClassyMaterial?, effective: ClassyMaterial?): Boolean =
        floating && requested == ClassyMaterial.Liquid && effective == ClassyMaterial.Liquid

    fun compactRefraction(press: Float): Float = 0.86f + 0.14f * press.coerceIn(0f, 1f)

    fun boundFloatingPress(scale: NavigationPressBudget.Scale, bar: Size, lens: Size,
        distanceFromCenter: Float): NavigationPressBudget.Scale {
        val outerRadius = bar.height * scale.bar / 2f
        val outerStem = (bar.width - bar.height) / 2f
        val radius = lens.minDimension / 2f
        val lensStem = maxOf(0f, lens.width / 2f - radius)
        val lensCap = outerRadius / (radius + maxOf(0f, lens.height / 2f - radius))
        val endCap = (outerStem + outerRadius - distanceFromCenter) / (lensStem + radius)
        val growth = minOf(maxOf(scale.x, scale.y), lensCap, endCap).coerceAtLeast(1f)
        return scale.copy(x = growth, y = growth)
    }
}

@Composable
fun ClassyTabBar(
    items: List<ClassyTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    style: ClassyTabBarStyle = ClassyTabBarStyle.Floating,
    state: ClassyTabBarState = remember { ClassyTabBarState() },
    glass: ClassyGlassState? = LocalClassyGlass.current,
    collapsed: Boolean = false,
    onExpand: () -> Unit = {},
    reserveOuterPadding: Boolean = true,
    collapseRequested: (() -> Boolean)? = null,
    fullFloatingInk: Boolean = false,
    compactPhoto: ((Rect) -> Backdrop?)? = null,
    compactLiquidTint: Float = CompactLiquidNavigationPolicy.DEFAULT_TINT,
    compactPhotoShellHeight: Dp = CompactLiquidNavigationPolicy.shellHeight,
    compactHasAction: Boolean = false,
    compactLiquidNoLens: Boolean = false,
    compactPhotoSourceSurfaces: (() -> List<Color>?)? = null,
    compactPhotoReference: ((Rect) -> Color?)? = null,
    debugR66HeldInk: Boolean = false,
    debugR67HeldInkScale: Boolean = false,
) {
    com.imsx3d.classy.util.NavigationTrace.observer?.invoke("ClassyTabBar.compose")
    val visualModifier = if (com.imsx3d.classy.ui.classy.glass.RenderIsolation.Navigation in
        com.imsx3d.classy.ui.classy.glass.LocalRenderIsolation.current)
        modifier.then(Modifier.drawWithContent { }) else modifier
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val cap = if (fullFloatingInk) 1f else ClassyTabBarLayout.fontCap(density.fontScale)
    val base = ClassyType.caption.copy(
        fontWeight = if (style == ClassyTabBarStyle.Floating) FontWeight.Normal else FontWeight.SemiBold,
    )
    val capped = base.copy(fontSize = base.fontSize * cap, lineHeight = base.lineHeight * cap)
    val labels = items.map { it.label }
    val widest = remember(labels, capped, density) {
        labels.maxOfOrNull { label ->
            with(density) { measurer.measure(label, capped, maxLines = 1, softWrap = false).size.width.toDp().value }
        } ?: 0f
    }
    val n = items.size.coerceAtLeast(1)
    fun scaled(k: Float): TextStyle =
        if (k >= 1f) capped else capped.copy(fontSize = capped.fontSize * k, lineHeight = capped.lineHeight * k)

    when (style) {
        ClassyTabBarStyle.Floating -> BoxWithConstraints(
            visualModifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = ClassyTabBarSpec.floatingLift),
            contentAlignment = Alignment.BottomCenter
        ) {
            val compactReferenceGeometry = fullFloatingInk
            val measuredShell = if (LocalNavigationHostManaged.current) LocalNavigationMeasuredShell.current else compactPhotoShellHeight
            val compactPad = if (compactReferenceGeometry && LocalNavigationHostManaged.current) LocalNavigationMeasuredPad.current
                else if (compactReferenceGeometry) EnlargedNavigationGeometry.shellPad else ClassyTabBarSpec.pad
            val margin = if (reserveOuterPadding && !LocalNavigationHostManaged.current) ClassyTabBarLayout.outerPadding(maxWidth, n, hasAction = false) else 0.dp
            val availablePx = with(density) {
                constraints.maxWidth - 2 * (margin.roundToPx() + compactPad.roundToPx())
            }
            val seats = if (compactReferenceGeometry) {
                val pitch = EnlargedNavigationGeometry.seatPitch(
                    availablePx, n, density, LocalNavigationMinimumPitch.current,
                )
                ClassyTabBarLayout.Seats(pitch.value, 1f)
            } else ClassyTabBarLayout.floating(widest, n, with(density) { availablePx.toDp().value }, density.density)
            TabBarCore(
                items, selectedIndex, onSelect, state, glass,
                vertical = false,
                baseSeat = seats.seat.dp,
                baseCross = if (compactReferenceGeometry) measuredShell else ClassyTabBarSpec.thickness,
                mainAxisPad = compactPad,
                labelStyle = scaled(seats.labelScale), collapsed = collapsed, onExpand = onExpand,
                collapseRequested = collapseRequested, fullFloatingInk = fullFloatingInk,
                compactPhoto = compactPhoto, compactLiquidTint = compactLiquidTint,
                compactPhotoShellHeight = measuredShell,
                compactReferenceGeometry = compactReferenceGeometry,
                compactSeatBudgetPx = availablePx,
                compactLiquidNoLens = compactLiquidNoLens,
                compactPhotoSourceSurfaces = compactPhotoSourceSurfaces,
                compactPhotoReference = compactPhotoReference,
                debugR66HeldInk = debugR66HeldInk,
                debugR67HeldInkScale = debugR67HeldInkScale,
            )
        }

        ClassyTabBarStyle.Vertical -> {
            val width = maxOf(ClassyTabBarSpec.railMinWidth.value, widest + ClassyTabBarLayout.LABEL_PAD * 2)
            TabBarCore(
                items, selectedIndex, onSelect, state, glass,
                vertical = true,
                baseSeat = (width - ClassyTabBarSpec.pad.value * 2).dp, baseCross = width.dp, mainAxisPad = ClassyTabBarSpec.pad,
                labelStyle = capped, modifier = visualModifier, collapsed = collapsed, onExpand = onExpand,
                collapseRequested = collapseRequested, fullFloatingInk = false
            )
        }

        ClassyTabBarStyle.WideFloating -> BoxWithConstraints(
            visualModifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = ClassyTabBarSpec.floatingLift),
            contentAlignment = Alignment.BottomCenter
        ) {
            val availablePx = constraints.maxWidth - 2 * with(density) {
                ClassyTabBarSpec.outerMargin.roundToPx()
            }
            val available = with(density) { availablePx.toDp().value }
            val seats = ClassyTabBarLayout.floating(widest, n, available, density.density)
            TabBarCore(
                items, selectedIndex, onSelect, state, glass,
                vertical = false,
                baseSeat = seats.seat.dp,
                baseCross = ClassyTabBarSpec.thickness,
                mainAxisPad = ClassyTabBarSpec.pad,
                labelStyle = scaled(seats.labelScale), collapsed = collapsed, onExpand = onExpand,
                collapseRequested = collapseRequested, fullFloatingInk = false,
                compactPhoto = null,
                compactPhotoShellHeight = ClassyTabBarSpec.thickness,
                compactReferenceGeometry = false,
                compactSeatBudgetPx = availablePx,
                compactLiquidNoLens = false,
                compactPhotoSourceSurfaces = null, compactPhotoReference = null,
                debugR66HeldInk = false, debugR67HeldInkScale = false,
            )
        }
    }
}

private val Capsule = ClassyShapes.capsule
private val PhotoNavigationCapsule = com.kyant.shapes.Capsule(com.kyant.shapes.RoundedCornerStyle.Circular)

internal object CompactNavigationGeometry {
    val shellHeightWithAction = 52.dp
    val shellHeightWithoutAction = 56.dp
    val narrowSeatPitch = 56.dp
    val narrowSeatPitchLimit = 68.dp
    val narrowOuterMargin = 12.dp
    val shellPad = 6.dp
    val seatCrossAxisPad = (shellHeightWithAction - ClassyTabBarLayout.MIN_TOUCH_SEAT.dp) / 2
    val seatVerticalInset = 3.5.dp
    val seatFitInset = 5.dp
    val iconSize = 22.dp
    val labelSize = 9.sp
    val labelHeight = 12.sp
    val iconLabelGap = 2.dp
    val seatPaintOutset = 1.dp
    const val pressScaleLimit = 1.06f

    internal data class RemainderSeats(val edgeWidth: Int, val pad: Int) {
        val map = FloatingNavigationSeatMap.twoPixelRemainder(edgeWidth, pad)
        val totalWidth: Int get() = map.width
        val pitch: Int get() = map.pitch

        fun width(index: Int): Int = map.logical(index).width

        fun start(index: Int): Int = map.logical(index).left

        fun center(position: Float): Float = physicalCenter(position, rtl = false)

        fun position(coordinate: Float): Float = map.position(coordinate)

        fun hit(coordinate: Float): Int = map.hit(coordinate)

        fun physicalCenter(position: Float, rtl: Boolean): Float =
            map.center(position, rtl, totalWidth.toFloat())
    }

    fun remainderSeats(availablePx: Int, count: Int, pitch: Dp, pad: Dp, density: Density): RemainderSeats? = with(density) {
        val edge = pitch.roundToPx()
        if (this.density == 2f && count == 3 && edge == narrowSeatPitch.roundToPx() && availablePx == 3 * edge + 2) {
            RemainderSeats(edge, pad.roundToPx())
        } else null
    }

    fun narrowLens(pitch: Dp, icon: Dp, gap: Dp, labelSizes: List<IntSize>, density: Density,
        remainder: RemainderSeats? = null): ClassyTabBarLayout.FloatingLens? =
        with(density) {
            val pitchPx = remainder?.pitch ?: pitch.roundToPx()
            val minimumHitWidthPx = remainder?.edgeWidth ?: pitchPx
            if (pitchPx !in narrowSeatPitch.roundToPx() until narrowSeatPitchLimit.roundToPx()) return@with null
            val iconPx = icon.roundToPx()
            val gapPx = gap.roundToPx()
            val labelHeightPx = labelSizes.maxOf { it.height }
            val stackPx = iconPx + gapPx + labelHeightPx
            val shellPx = shellHeightWithAction.roundToPx()
            val seatPaddingPx = seatCrossAxisPad.roundToPx()
            val seatHeightPx = shellPx - 2 * seatPaddingPx
            if (stackPx > seatHeightPx || iconPx > minimumHitWidthPx || labelSizes.any { it.width > minimumHitWidthPx }) return@with null
            fun centeredSpan(width: Int): Float = (width + (minimumHitWidthPx - width) % 2).toFloat()
            val iconSpan = centeredSpan(iconPx)
            val labelSpan = labelSizes.maxOf { centeredSpan(it.width) }
            val neighborSpan = maxOf(iconSpan, labelSpan)
            val fitHeight = shellHeightWithAction - seatVerticalInset * 2
            val paintHeightPx = (fitHeight + seatPaintOutset * 2).roundToPx()
            val visualPitch = remainder?.pitch?.toDp() ?: pitch
            val restWidthPx = (visualPitch - ClassyTabBarLayout.FLOATING_LENS_CROSS_INSET.dp * 2 + seatPaintOutset * 2).roundToPx()
            val inkGuardPx = .5.dp.toPx() + .5f
            val maxPaintWidthPx = floor(minOf(
                (pitchPx - neighborSpan / 2f - inkGuardPx) * 2f,
                (pitchPx + shellPad.roundToPx() * 2).toFloat(),
            ) / pressScaleLimit).toInt()
            val inkCenter = seatPaddingPx + ((seatHeightPx - stackPx) / 2f).roundToInt() + stackPx / 2f
            val maskCenter = ((shellPx - paintHeightPx) / 2f).roundToInt() + paintHeightPx / 2f
            for (width in restWidthPx..maxPaintWidthPx) {
                val shift = ClassyTabBarLayout.floatingInkShift(width.toFloat(), paintHeightPx.toFloat(),
                    iconSpan, labelSpan, labelHeightPx.toFloat(), gapPx.toFloat(), 0f) ?: continue
                return@with ClassyTabBarLayout.FloatingLens((width.toDp() - seatPaintOutset * 2).value,
                    fitHeight.value, (shift + maskCenter - inkCenter).toDp().value)
            }
            null
        }

    fun shellHeight(hasAction: Boolean): Dp =
        if (hasAction) shellHeightWithAction else shellHeightWithoutAction

    fun targetSeatPitchFor(shellHeight: Dp): Dp = shellHeight * 1.42f

    fun restLensHeight(shellHeight: Dp): Dp = shellHeight * .84f - seatPaintOutset * 2

    fun restingLens(
        pitch: Dp,
        shellHeight: Dp,
        icon: Dp,
        labelWidth: Dp,
        labelHeight: Dp,
        gap: Dp,
        labelOffset: Dp,
    ): ClassyTabBarLayout.FloatingLens {
        val height = restLensHeight(shellHeight)
        val preferred = (height + seatPaintOutset * 2) * 1.82f
        val edgeRoom = shellHeight * HeldNavigationSeat.HeldEdgeFraction
        val neighborCapacity = (pitch - maxOf(icon, labelWidth) / 2 - edgeRoom - .5.dp) * 2
        val paintedWidth = minOf(preferred, neighborCapacity, pitch + (preferred - targetSeatPitchFor(shellHeight)))
            .coerceAtLeast(labelWidth + .5.dp)
        return ClassyTabBarLayout.floatingLens(pitch.value, icon.value, labelWidth.value, labelHeight.value, gap.value,
            height.value, compactLiquid = true, labelOffset = labelOffset.value, paintOutset = seatPaintOutset.value,
            preferredWidth = (paintedWidth - seatPaintOutset * 2).value)
    }

    fun seatPitch(
        availablePx: Int,
        count: Int,
        density: Density,
        shellHeight: Dp = shellHeightWithoutAction,
    ): Dp = with(density) {
        (availablePx / count.coerceAtLeast(1))
            .coerceIn(
                ClassyTabBarLayout.MIN_TOUCH_SEAT.dp.roundToPx(),
                targetSeatPitchFor(shellHeight).roundToPx(),
            ).toDp()
    }

    fun labelStyle(base: TextStyle): TextStyle = base.copy(
        fontSize = base.fontSize * (labelSize.value / ClassyType.caption.fontSize.value),
        lineHeight = base.lineHeight * (labelHeight.value / ClassyType.caption.lineHeight.value),
        letterSpacing = 0.sp,
    )

    fun labelScale(widestLabel: Float, pitch: Dp): Float {
        val paintGap = 2 * (ClassyTabBarLayout.FLOATING_LENS_CROSS_INSET - seatPaintOutset.value)
        return ClassyTabBarLayout.fit(widestLabel, pitch.value, paintGap)
    }

    fun shellShape(bounds: Rect, layoutSize: Size): Shape =
        if (bounds == Rect(Offset.Zero, layoutSize)) PhotoNavigationCapsule else PhotoNavigationShellOutline(bounds)
}

internal fun photoNavigationShellShape(bounds: Rect, layoutSize: Size): Shape =
    EnlargedNavigationGeometry.shellShape(bounds, layoutSize)

private data class PhotoNavigationShellOutline(private val bounds: Rect) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: androidx.compose.ui.unit.Density): Outline =
        Outline.Rounded(RoundRect(bounds.left, bounds.top, bounds.right, bounds.bottom,
            CornerRadius(bounds.minDimension / 2f)))
}
private val Zero: () -> Float = { 0f }

@Composable
internal fun Modifier.navigationUniformSource(
    source: com.kyant.backdrop.backdrops.LayerBackdrop,
    surface: Color,
    geometry: () -> Rect = { Rect.Zero },
): Modifier {
    val fill = surface.copy(alpha = 1f)
    val currentGeometry by rememberUpdatedState(geometry)
    val contour = remember { derivedStateOf(structuralEqualityPolicy()) { currentGeometry() } }
    val recorder = remember(source, fill, contour) { Modifier.drawWithCache {
        contour.value
        var capture = true
        onDrawWithContent {
            com.imsx3d.classy.util.NavigationTrace.observer?.invoke("ClassyTabBar.uniform.draw")
            if (capture) {
                com.imsx3d.classy.util.NavigationTrace.observer?.invoke("ClassyTabBar.uniform.capture")
                drawContent()
                capture = false
            } else {
                drawRect(fill)
            }
        }
    }.glassLayer(source).background(fill) }
    return then(recorder)
}

internal class NavigationCapsuleShape(
    private val bounds: () -> Rect,
    topStart: androidx.compose.foundation.shape.CornerSize = navigationCapsuleCorner(bounds),
    topEnd: androidx.compose.foundation.shape.CornerSize = topStart,
    bottomEnd: androidx.compose.foundation.shape.CornerSize = topStart,
    bottomStart: androidx.compose.foundation.shape.CornerSize = topStart,
) : androidx.compose.foundation.shape.CornerBasedShape(topStart,topEnd,bottomEnd,bottomStart) {
    override fun copy(topStart: androidx.compose.foundation.shape.CornerSize,
        topEnd: androidx.compose.foundation.shape.CornerSize,
        bottomEnd: androidx.compose.foundation.shape.CornerSize,
        bottomStart: androidx.compose.foundation.shape.CornerSize) =
        NavigationCapsuleShape(bounds,topStart,topEnd,bottomEnd,bottomStart)
    override fun createOutline(size: Size, topStart: Float, topEnd: Float,
        bottomEnd: Float, bottomStart: Float, layoutDirection: LayoutDirection): Outline {
        val rect = bounds()
        val outline = if (listOf(topStart,topEnd,bottomEnd,bottomStart).all {it==rect.minDimension/2f})
            Capsule.createOutline(rect.size,layoutDirection,androidx.compose.ui.unit.Density(1f))
        else com.kyant.shapes.UnevenRoundedRectangle(topStart.dp,topEnd.dp,bottomEnd.dp,bottomStart.dp,
            com.kyant.shapes.RoundedCornerStyle.Continuous)
            .createOutline(rect.size,layoutDirection,androidx.compose.ui.unit.Density(1f))
        if (rect.topLeft == Offset.Zero) return outline
        return Outline.Generic(Path().apply { addOutline(outline); translate(rect.topLeft) })
    }
}

private fun navigationCapsuleCorner(bounds: () -> Rect) = object : androidx.compose.foundation.shape.CornerSize {
    override fun toPx(shapeSize: Size, density: androidx.compose.ui.unit.Density) = bounds().minDimension/2f
}

@Composable
private fun TabBarCore(
    items: List<ClassyTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    state: ClassyTabBarState,
    glass: ClassyGlassState?,
    vertical: Boolean,
    baseSeat: Dp,
    baseCross: Dp,
    mainAxisPad: Dp,
    labelStyle: TextStyle,
    modifier: Modifier = Modifier,
    collapsed: Boolean = false,
    onExpand: () -> Unit = {},
    collapseRequested: (() -> Boolean)? = null,
    fullFloatingInk: Boolean = false,
    compactPhoto: ((Rect) -> Backdrop?)? = null,
    compactLiquidTint: Float = CompactLiquidNavigationPolicy.DEFAULT_TINT,
    compactPhotoShellHeight: Dp = CompactLiquidNavigationPolicy.shellHeight,
    compactReferenceGeometry: Boolean = false,
    compactSeatBudgetPx: Int = 0,
    compactLiquidNoLens: Boolean = false,
    compactPhotoSourceSurfaces: (() -> List<Color>?)? = null,
    compactPhotoReference: ((Rect) -> Color?)? = null,
    debugR66HeldInk: Boolean = false,
    debugR67HeldInkScale: Boolean = false,
) {
    com.imsx3d.classy.util.NavigationTrace.observer?.invoke("ClassyTabBar.core.compose")
    val n = items.size.coerceAtLeast(1)
    val sceneAccent = LocalSceneAccent.current
    val baseColors = ClassyTheme.colors
    val lightPalette = LocalDefaultLightNavigationPalette.current
    val selectedOverlay = if (glass?.material == com.imsx3d.classy.ui.classy.glass.ClassyMaterial.Liquid) sceneSelectionOverlay(glass)
        else com.imsx3d.classy.ui.theme.raisedSelectionOverlay(glass?.dark ?: com.nevoit.glasense.theme.GlasenseTheme.darkTheme)
    val materialSurface = lightPalette?.navigationControlSurface ?: classyGlassSurfaceColor(glass)
    val estimatedSelectedSurface = (selectedOverlay ?: Color.Transparent).compositeOver(
        classyGlassSurfaceFill(GlassThickness.Medium, glass).compositeOver(baseColors.page))
    val selectedAccent = sceneAccent?.color(AccentRole.Selection,
        listOf(estimatedSelectedSurface),required=4.75f,name="navigation.selected.estimated")?.color
    val colors = if (selectedAccent == null) baseColors else baseColors.copy(accent = selectedAccent)
    val motion = glass?.motion ?: GlassMotion()
    val pressLimit = LocalNavigationPressLimit.current
    val pressObserver = LocalNavigationPressObserver.current
    var observedBounds by remember { mutableStateOf<Rect?>(null) }
    var observedOrigin by remember { mutableStateOf<Offset?>(null) }
    val reduced = glass?.reducedMotion ?: rememberSystemReducedMotion()
    val density = LocalDensity.current
    val horizontalFloating = !vertical && fullFloatingInk
    val compactNavigation = compactReferenceGeometry
    val compactLiquid = ClassyTabBarLayout.usesCompactLiquid(horizontalFloating, glass?.requested, glass?.material)
    val condense = remember(state, compactNavigation) {
        Animatable(if (compactNavigation || state.appeared || reduced || glass == null) 1f else 0f, visibilityThreshold = 0.001f)
    }
    val requestedCollapse by rememberUpdatedState(collapseRequested ?: {collapsed})
    val photoExpanded by remember(state) {
        derivedStateOf { state.collapse.value == 0f }
    }
    val photoPilot = compactLiquid && compactPhoto != null
    val photoFrameProvider = LocalCompactPhotoFrame.current
    fun photoEnvelope(bounds: Rect): Rect = if (compactPhotoShellHeight == CompactLiquidNavigationPolicy.shellHeight) bounds
        else with(density) {
            CompactLiquidNavigationPolicy.photoEnvelope(bounds, bounds.width, compactPhotoShellHeight.roundToPx().toFloat())
        }
    val photoFrame = if (photoPilot && photoFrameProvider != null) {
        observedBounds?.let { photoFrameProvider(photoEnvelope(it)) }
    } else null
    val photoBackdrop = if (photoPilot && photoExpanded && !requestedCollapse()) {
        if (photoFrameProvider != null) photoFrame?.backdrop else observedBounds?.let { compactPhoto?.invoke(photoEnvelope(it)) }
    } else null
    val photoActive = photoBackdrop != null
    val liveCapture = LocalCompactLiquidLiveCapture.current.takeIf { compactLiquid && !photoActive }
    val liveBackdrop = liveCapture?.takeIf { photoExpanded && !requestedCollapse() }
    val navigationBackdrop = photoBackdrop ?: liveBackdrop
    val neutralPilot = photoPilot && navigationBackdrop == null
    val photoPolicy = CompactLiquidNavigationPolicy
    val inkStyle = if (compactNavigation) EnlargedNavigationGeometry.labelStyle(labelStyle) else labelStyle
    val iconSize = if (compactNavigation) photoPolicy.iconSize else ClassyDockPhysics.ICON.dp
    val inkGap = if (compactNavigation) photoPolicy.iconLabelGap else 2.dp
    val labelMeasurer = rememberTextMeasurer()
    val labelSizes = remember(items, inkStyle, density, labelMeasurer) {
        items.map { labelMeasurer.measure(it.label, inkStyle, maxLines = 1, softWrap = false).size }
    }
    val labelWidth = with(density) { labelSizes.maxOf { it.width }.toDp() }
    val labelHeight = with(density) {
        if (horizontalFloating) labelSizes.maxOf { it.height }.toDp() else labelStyle.lineHeight.toDp()
    }
    val contentHeight = if (horizontalFloating) with(density) {
        (iconSize.roundToPx() + inkGap.roundToPx() + labelHeight.roundToPx()).toDp()
    } else iconSize + inkGap + labelHeight
    val inset = com.imsx3d.classy.ui.theme.SelectionStyle.Inset
    val seatCrossAxisPad = if (compactReferenceGeometry) {
        EnlargedNavigationGeometry.seatCrossAxisPad
    } else mainAxisPad
    val lensCrossAxisInset = when {
        compactReferenceGeometry -> EnlargedNavigationGeometry.seatVerticalInset
        compactNavigation -> photoPolicy.seatFitInset
        horizontalFloating -> seatCrossAxisPad + ClassyTabBarLayout.FLOATING_LENS_CROSS_INSET.dp
        else -> seatCrossAxisPad + inset
    }
    val shellCross = if (compactNavigation) compactPhotoShellHeight else baseCross
    val photoLabelOffset = if (compactNavigation) photoPolicy.labelOffset(compactPhotoShellHeight) else 0.dp
    val nominalLensHeight = if (compactReferenceGeometry) EnlargedNavigationGeometry.restLensHeight(shellCross)
        else shellCross - lensCrossAxisInset * 2
    val forceFixedFeedback = LocalNavigationForceFixedFeedback.current
    val floatingLens = if (compactReferenceGeometry && forceFixedFeedback) null else if (compactReferenceGeometry) {
        remember(baseSeat, labelSizes, density, shellCross) { EnlargedNavigationGeometry.lens(baseSeat, labelSizes, density, shellCross) }
    } else if (horizontalFloating) ClassyTabBarLayout.floatingLens(baseSeat.value,
        iconSize.value, labelWidth.value, labelHeight.value, inkGap.value,
        nominalLensHeight.value) else null
    val geometryFallback = compactReferenceGeometry && floatingLens == null
    val fixedSeatFits = geometryFallback && EnlargedNavigationGeometry.fixedSeatFits(baseSeat, labelSizes, density, shellCross)
    val fallbackObserver = LocalNavigationFallbackObserver.current
    SideEffect { fallbackObserver?.invoke(geometryFallback) }
    val actualLensDisabled = geometryFallback || (photoActive && compactLiquidNoLens)
    fun heldProbeActive() = !geometryFallback && HeldNavigationSeat.active(com.imsx3d.classy.BuildConfig.DEBUG, debugR66HeldInk,
        compactLiquid, compactLiquidNoLens, { photoExpanded }, requestedCollapse)
    val movingCompactSeat = compactNavigation && photoExpanded && !requestedCollapse() && !actualLensDisabled
    val movingLiquidLens = movingCompactSeat && compactLiquid
    val lensWidth = when {
        geometryFallback -> baseSeat - photoPolicy.seatPaintOutset * 2
        floatingLens != null -> floatingLens.width.dp
        vertical -> baseCross - lensCrossAxisInset * 2
        else -> maxOf(baseSeat - inset * 2, labelWidth + inset * 2, ClassyDockPhysics.ICON.dp + inset * 2).coerceAtMost(baseSeat)
    }
    val requiredLensHeight = when {
        geometryFallback -> shellCross - seatCrossAxisPad * 2 - photoPolicy.seatPaintOutset * 2
        floatingLens != null -> floatingLens.height.dp
        else -> ClassyTabBarLayout.capsuleHeight(lensWidth.value,
            maxOf(labelWidth.value, ClassyDockPhysics.ICON) + 2f, contentHeight.value + 2f).dp
    }
    val seat = if (vertical) maxOf(baseSeat, requiredLensHeight + inset * 2) else baseSeat
    val floatingSeats = if (horizontalFloating) remember(n, seat, mainAxisPad, density) {
        with(density) { FloatingNavigationSeatMap.equal(n, seat.roundToPx(), mainAxisPad.roundToPx()) }
    } else null
    val cross = when {
        vertical -> baseCross
        compactReferenceGeometry -> maxOf(shellCross, requiredLensHeight + photoPolicy.seatPaintOutset * 2)
        else -> maxOf(shellCross, requiredLensHeight + lensCrossAxisInset * 2)
    }
    val layoutCross = if (photoActive) maxOf(baseCross, cross) else cross
    val rtl = !vertical && LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val currentSelected by rememberUpdatedState(selectedIndex)
    val movingSeat by remember(state, n, floatingSeats) { derivedStateOf {
        floatingSeats?.selectedSeat(state.value) ?: ClassyDockPhysics.hoverIndex(state.value, n)
    } }
    val semanticSelection = if (compactNavigation) selectedIndex.coerceIn(0, n - 1) else movingSeat
    val currentOnSelect by rememberUpdatedState(onSelect)
    var heldRailSeat by remember { mutableIntStateOf(-1) }
    var heldHorizontalSeat by remember { mutableIntStateOf(-1) }
    val navigationHaptics = LocalNavigationHaptics.current
    val defaultHaptics = rememberClassyHaptics()
    fun pulse(event: ClassyHaptic) = navigationHaptics?.emit(event) ?: defaultHaptics.emit(event)

    val press = remember { Animatable(0f, visibilityThreshold = 0.001f) }
    val light = remember { Animatable(0f, visibilityThreshold = 0.001f) }
    var lightPos by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var dragReleased by remember { mutableStateOf(false) }
    var lensMotion by remember { mutableStateOf(HeldNavigationMotion()) }
    var lensRelease by remember { mutableStateOf<HeldNavigationRelease?>(null) }
    val jelly = remember { Animatable(0f, visibilityThreshold = .001f) }
    val pull = remember { Animatable(0f, visibilityThreshold = .001f) }
    val spread = remember { Animatable(0f, visibilityThreshold = .001f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    fun settleAt(target: Int, velocity: Float = state.velocity, lift: Boolean = true) {
        settleJob?.cancel()
        settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val animate = state.placed && !reduced
            if (!animate) {
                state.moveTo(target, false)
                press.snapTo(0f)
            } else if (vertical) {
                state.moveTo(target,true,ClassyMotion.travel.spec(),velocity)
                press.snapTo(0f)
            } else coroutineScope {
                launch(start = CoroutineStart.UNDISPATCHED) {
                    state.moveTo(target, true, ClassyMotion.travel.spec(damping = 1f), velocity)
                }
                if (lift) {
                    launch(start = CoroutineStart.UNDISPATCHED) { press.animateTo(1f, ClassyMotion.lift.spec()) }
                    snapshotFlow { ClassyDockPhysics.canSettle(press.value, state.value, target) }.first { it }
                }
                press.animateTo(0f, ClassyMotion.droplet.spec())
            }
        }
    }

    LaunchedEffect(reduced, compactNavigation) {
        if (reduced || compactNavigation) { jelly.snapTo(0f); return@LaunchedEffect }
        var previous = 0f
        snapshotFlow { dragReleased && !dragging && (state.position.isRunning || press.value > .001f) }.collectLatest { active ->
            if (!active) { jelly.snapTo(0f); return@collectLatest }
            while (true) {
                androidx.compose.runtime.withFrameNanos { }
                val velocity = state.velocity
                val brake = ((previous - velocity) / 16.7f).coerceAtLeast(0f)
                previous = velocity
                val target = ClassyDockPhysics.jelly(abs(velocity), brake)
                jelly.snapTo(jelly.value + (target - jelly.value) * .35f)
            }
        }
    }
    LaunchedEffect(state, reduced, rtl, movingCompactSeat) {
        if (reduced || !movingCompactSeat) {
            lensMotion = HeldNavigationMotion()
            lensRelease = null
            return@LaunchedEffect
        }
        snapshotFlow { (dragging && state.position.isRunning) ||
            (lensRelease != null && (state.position.isRunning || press.value > .001f)) || !lensMotion.isIdle }
            .collectLatest { active ->
                if (!active) {
                    if (!state.position.isRunning && press.value <= .001f) lensRelease = null
                    return@collectLatest
                }
                var previousTime = androidx.compose.runtime.withFrameNanos { it }
                var previousPosition = state.value
                var currentRelease: HeldNavigationRelease? = null
                var releaseSeconds = 0f
                while (true) {
                    val time = androidx.compose.runtime.withFrameNanos { it }
                    val seconds = ((time - previousTime) / 1_000_000_000f).coerceIn(.001f, .05f)
                    val position = state.value
                    val velocity = (position - previousPosition) / seconds * if (rtl) -1f else 1f
                    val release = lensRelease
                    if (release !== currentRelease) {
                        currentRelease = release
                        releaseSeconds = 0f
                    }
                    lensMotion = lensMotion.step(seconds, if (dragging || release != null) velocity else 0f,
                        release != null, release?.distance ?: 0f, abs(state.targetIndex - position),
                        release?.incomingSpeed ?: 0f, releaseSeconds)
                    releaseSeconds += seconds
                    previousTime = time
                    previousPosition = position
                }
            }
    }
    LaunchedEffect(condense) {
        state.appeared = true
        if (condense.value < 1f) condense.animateTo(1f, ClassyMotion.settle.spec())
    }


    if (photoPilot) LaunchedEffect(photoBackdrop != null, liveBackdrop != null) {
        val source = if (photoBackdrop != null) "photo" else if (liveBackdrop != null) "live" else "neutral"
        android.util.Log.i("ClassyLiquidNavPilot", "shell=$source")
    }
    if (photoPilot) LaunchedEffect(photoActive, compactLiquidTint, compactLiquidNoLens) {
        val normalizedTint = photoPolicy.normalizedTint(compactLiquidTint)
        android.util.Log.i("ClassyLiquidNavPilot", "selector normalizedTint=$normalizedTint " +
            "requestedNoLens=$compactLiquidNoLens actualLensDisabled=$actualLensDisabled")
    }
    LaunchedEffect(state,reduced) {
        snapshotFlow { requestedCollapse() }.distinctUntilChanged().collectLatest { folded ->
            val target=if(folded) 1f else 0f
            if(!state.collapseInitialized || reduced) {
                state.collapse.snapTo(target);state.collapseInitialized=true
            } else state.collapse.animateTo(target,androidx.compose.animation.core.tween(ClassyMotion.collapseMillis))
        }
    }
    val mainLength = if (compactReferenceGeometry) with(density) {
        (floatingSeats?.width ?: (seat.roundToPx() * n + mainAxisPad.roundToPx() * 2)).toDp()
    } else seat * n + mainAxisPad * 2
    val barSize = if (vertical) DpSize(layoutCross, mainLength) else DpSize(mainLength, layoutCross)
    val seatCrossSize = if (compactReferenceGeometry) with(density) {
        (layoutCross.roundToPx() - seatCrossAxisPad.roundToPx() * 2).toDp()
    } else layoutCross - seatCrossAxisPad * 2
    val seatSize = if (vertical) DpSize(seatCrossSize, seat) else DpSize(seat, seatCrossSize)
    val staticSelection = glass?.material != ClassyMaterial.Liquid
    val selectionInset = com.imsx3d.classy.ui.theme.SelectionStyle.Inset
    val fullDropletSize = run {
        if (vertical) DpSize(cross - lensCrossAxisInset * 2, seat - selectionInset * 2)
        else DpSize(lensWidth, if (compactReferenceGeometry) requiredLensHeight else cross - lensCrossAxisInset * 2)
    }
    val dropletSize = if (compactNavigation) photoPolicy.seatPaintSize(fullDropletSize) else fullDropletSize
    val seatPx = with(density) { if (horizontalFloating) seat.roundToPx().toFloat() else seat.toPx() }
    val padPx = with(density) { if (horizontalFloating) mainAxisPad.roundToPx().toFloat() else mainAxisPad.toPx() }
    val inkOffset = (layoutCross - cross) / 2
    val fittedInkShift = (floatingLens?.inkShift ?: 0f).dp
    val mainPx = with(density) { mainLength.roundToPx().toFloat() }
    val crossPx = with(density) { layoutCross.roundToPx().toFloat() }
    val foldedSurfaceHeight = if (compactReferenceGeometry) compactPhotoShellHeight else 52.dp
    val foldedPx = with(density) { foldedSurfaceHeight.toPx() }
    val foldedLens = if (horizontalFloating) ClassyTabBarLayout.FOLDED_LENS.dp else 40.dp
    val foldedLensPx = with(density) {foldedLens.toPx()}
    androidx.compose.runtime.SideEffect {
        state.expandedMainPx=mainPx; state.expandedCrossPx=crossPx
        if (horizontalFloating) state.expandedCompactSurfaceHeight = cross
    }
    fun visibleMain()=with(density) {
        androidx.compose.ui.unit.lerp(mainLength, foldedSurfaceHeight, state.collapse.value).roundToPx().toFloat()
    }
    fun visibleCross()=with(density) {
        androidx.compose.ui.unit.lerp(cross, foldedSurfaceHeight, state.collapse.value).roundToPx().toFloat()
    }
    fun barOrigin()=if(vertical) Offset(((crossPx-visibleCross())/2f).roundToInt().toFloat(),0f)
        else Offset(((mainPx-visibleMain())/2f).roundToInt().toFloat(),crossPx-visibleCross())
    fun barBounds()=Rect(barOrigin(),if(vertical) Size(visibleCross(),visibleMain()) else Size(visibleMain(),visibleCross()))
    val barShape=remember(state,mainPx,crossPx,foldedPx,vertical,cross) {
        NavigationCapsuleShape(bounds = {
            barBounds()
        })
    }
    val barShapeProvider: () -> Shape = {
        val rect=barBounds()
        if (compactNavigation) EnlargedNavigationGeometry.shellShape(rect, Size(mainPx, crossPx))
        else if(state.collapse.value==0f && cross == layoutCross) Capsule else NavigationCapsuleShape(bounds={rect})
    }
    val paintedShellShapeProvider: () -> Shape = {
        barShapeProvider()
    }
    fun lensExtent()=with(density) { Size(
        androidx.compose.ui.unit.lerp(dropletSize.width,foldedLens,state.collapse.value).roundToPx().toFloat(),
        androidx.compose.ui.unit.lerp(dropletSize.height,foldedLens,state.collapse.value).roundToPx().toFloat()) }
    val lensShape=remember(state,dropletSize,density,foldedLensPx) {
        NavigationCapsuleShape(bounds = { Rect(Offset.Zero,lensExtent()) })
    }
    val lensShapeProvider: () -> Shape = {
        val rect=Rect(Offset.Zero,lensExtent())
        if(state.collapse.value==0f) Capsule else NavigationCapsuleShape(bounds={rect})
    }
    fun lensStart(value: Float): Float {
        val clamped = value.coerceIn(0f, n - 1f)
        val index = if (rtl) n - 1f - clamped else clamped
        val currentLens=with(density) { androidx.compose.ui.unit.lerp(
            if(vertical) dropletSize.height else dropletSize.width,foldedLens,state.collapse.value).toPx() }
        val full = ClassyDockPhysics.lensStart(index,seatPx,padPx,currentLens)
        if (floatingSeats == null) return full * (1f-state.collapse.value) + (visibleMain()-currentLens)/2f * state.collapse.value
        val restCenter = floatingSeats.center(clamped, rtl, mainPx)
        val foldedCenter = (((mainPx-visibleMain())/2f).roundToInt()) + visibleMain()/2f
        val center = restCenter + (foldedCenter - restCenter) * state.collapse.value
        return center - barOrigin().x - lensExtent().width / 2f
    }
    LaunchedEffect(selectedIndex, n, reduced, compactNavigation) {
        val idx = selectedIndex.coerceIn(0, n-1)
        if (dragging || (state.placed && state.targetIndex == idx && (!reduced || state.value == idx.toFloat()))) return@LaunchedEffect
        settleAt(idx, lift = !compactNavigation)
    }

    val courseDragging = com.imsx3d.classy.ui.component.LocalScheduleChrome.current?.dragging == true
    val spec = glass?.spec(GlassThickness.Medium)
    val liveDark = glass?.dark == true
    val lightGlass = compactLiquid && !liveDark && glass?.highContrast != true && !actualLensDisabled
    val liveInk = if (liveDark) Color.White else Color.Black
    val liveCoat = if (liveDark) Color(0xFF222224) else Color(0xFFF2F2F4)
    val liveTint = photoPolicy.normalizedTint(compactLiquidTint)
    fun liveSeatCoat(press: Float) = if (liveDark) NavigationTerminalContact.darkSeatCoat(press)
        else Color.White.copy(alpha = .22f + .04f * press)
    val liveSpec = spec?.copy(
        blur = 2.dp, vibrancy = false, whiteFogAlpha = 0f, dimAlpha = 0f,
        tintAlpha = (if (liveDark) .60f else .62f) + .20f * liveTint,
        refractionHeight = 8.dp, refractionAmount = 4.dp, depthEffect = false,
        highlightAlpha = 0f, outlineAlpha = 0f, innerShadowAlpha = 0f,
    ).takeIf { liveBackdrop != null }
    val liveShellSurfaces = remember(liveSpec, liveCoat) {
        liveSpec?.let { photoPolicy.liveShellSurfaces(liveCoat, it.tintAlpha) }
    }
    val liveSelected = remember(liveShellSurfaces, liveDark, liveInk) {
        liveShellSurfaces?.let { surfaces ->
            val shell = if (liveDark) surfaces.last() else surfaces.first()
            val seat = liveSeatCoat(0f).compositeOver(shell)
            val blue = if (liveDark) Color(0xFF4BA0F8) else Color(0xFF0058B5)
            fun atContrast(minimum: Float): Color {
                if (GlassForegroundPolicy.contrast(blue, seat) >= minimum) return blue
                var low = 0f
                var high = 1f
                repeat(12) {
                    val mix = (low + high) / 2f
                    val candidate = androidx.compose.ui.graphics.lerp(blue, liveInk, mix)
                    if (GlassForegroundPolicy.contrast(candidate, seat) >= minimum) high = mix else low = mix
                }
                return androidx.compose.ui.graphics.lerp(blue, liveInk, high)
            }
            atContrast(4.75f) to atContrast(3.15f)
        }
    }
    val uniformCarrier = if (glass?.material?.samples == true && spec != null)
        Color.White.copy(alpha=spec.whiteFogAlpha).compositeOver(
            Color.Black.copy(alpha=spec.dimAlpha).compositeOver(materialSurface))
        else materialSurface
    val staticSelectionFill = com.imsx3d.classy.ui.theme.raisedSelectionSurface(uniformCarrier,
        glass?.dark ?: com.nevoit.glasense.theme.GlasenseTheme.darkTheme)
    val compactSelectionFill = lightPalette?.navigationControlActive ?: staticSelectionFill
    val compactSelectionInk = GlassForegroundPolicy.primary(compactSelectionFill)
    val photoInput = if (!photoPilot) null else if (photoFrameProvider != null) photoFrame?.surfaces
        else if (compactPhotoSourceSurfaces != null) compactPhotoSourceSurfaces()
        else photoPolicy.endpointColors.takeIf { photoActive }
    val brightPhoto = photoFrame?.bright == true
    val photoAppearance = remember(spec, compactLiquidTint, photoInput, brightPhoto) {
        if (brightPhoto) CompactPhotoAppearance.resolveBright(spec, compactLiquidTint, photoInput)
        else CompactPhotoAppearance.resolve(spec, compactLiquidTint, photoInput)
    }
    val photoReference = if (!neutralPilot || photoAppearance == null) null
        else if (photoFrameProvider != null) photoFrame?.reference
        else compactPhotoReference?.let { observedBounds?.let(it) }
    val photoCarrier = remember(photoAppearance, photoReference, brightPhoto) {
        if (brightPhoto) null else photoAppearance?.opaqueCarrier(photoReference)
    }
    val liveAppearance = photoAppearance.takeIf { photoActive }
    val photoShell = liveAppearance?.shell
    val photoInk = liveAppearance?.idleInk ?: photoCarrier?.idleInk
    val neutralCarrierFill = photoCarrier?.fill ?: materialSurface
    val compactIdleInk = if (compactNavigation) photoPolicy.idleTabInk(
        if (neutralPilot) neutralCarrierFill else uniformCarrier,
        liveShellSurfaces ?: photoShell?.surfaces,
    ) else Color.Unspecified
    val photoChroma = remember(liveAppearance, geometryFallback) { liveAppearance?.tabTransfer().takeUnless { geometryFallback } }
    val transmittedPhotoSeat = photoChroma != null
    val fixedSelectedLabel = if (compactNavigation && !movingCompactSeat) photoPolicy.photoSelectedInk(liveDark,
        compactSelectionFill, listOf(uniformCarrier), 4.75f) else null
    val fixedSelectedIcon = if (compactNavigation && !movingCompactSeat) photoPolicy.photoSelectedInk(liveDark,
        compactSelectionFill, listOf(uniformCarrier), 3.15f, fixedSelectedLabel) else null
    val photoSelectedLabel = if (!movingCompactSeat) liveSelected?.first ?: photoCarrier?.selectedLabel ?: fixedSelectedLabel
        else liveSelected?.first ?: photoChroma?.selectedLabel ?: photoCarrier?.selectedLabel
    val photoSelectedIcon = if (!movingCompactSeat) liveSelected?.second ?: photoCarrier?.selectedIcon ?: fixedSelectedIcon
        else liveSelected?.second ?: photoChroma?.selectedIcon ?: photoCarrier?.selectedIcon
    val darkRestShade = when {
        !movingCompactSeat || !liveDark || glass?.highContrast == true -> 0f
        liveBackdrop != null -> .22f
        transmittedPhotoSeat && photoInk == Color.White -> .28f
        !transmittedPhotoSeat -> .24f
        else -> 0f
    }
    fun restingSeatBounds(): Rect {
        if (state.collapse.value == 1f) return Rect.Zero
        val extent = lensExtent()
        val origin = barOrigin()
        val position = if (state.placed) state.value else semanticSelection.toFloat()
        return Rect(origin + Offset(lensStart(position),
            (visibleCross() - extent.height) / 2f), extent)
    }
    val r66Contour: () -> Rect = if (movingCompactSeat) {
        val r66Shape by rememberUpdatedState<() -> Rect>({
            val rest = restingSeatBounds()
            val shell = barBounds()
            val contour = HeldNavigationSeat.dragContour(rest, shell, press.value, reduced, lensMotion)
            if (!reduced) NavigationTerminalContact.prismContour(
                rest, contour, shell, press.value, state.compactActionCoordinates?.isAttached == true,
                rtl, constrained = baseSeat < EnlargedNavigationGeometry.narrowSeatPitchLimit,
            ) else contour
        })
        val contour by remember { derivedStateOf { r66Shape() } }
        val readContour: () -> Rect = { contour }
        readContour
    } else ({ Rect.Zero })
    val r66Coordinates = if (movingCompactSeat) remember { mutableStateOf<LayoutCoordinates?>(null) } else null
    fun seatForeground(index: Int, selected: Boolean): Color {
        if (compactNavigation) return if (selected) photoSelectedLabel ?: compactSelectionInk else compactIdleInk
        if (liveBackdrop != null) return if (selected) liveSelected?.first ?: liveInk else liveInk
        if (photoInk != null) return if (selected) photoSelectedLabel ?: compactSelectionInk else photoInk
        if (lightPalette != null) return if (selected) lightPalette.text else lightPalette.secondaryText
        val surfaces = listOf(if (!selected) uniformCarrier else if (staticSelection) staticSelectionFill
            else (selectedOverlay ?: colors.accent.copy(alpha=motion.dropletRestTint)).compositeOver(uniformCarrier))
        val policy = com.imsx3d.classy.ui.classy.glass.GlassForegroundPolicy
        val ink = policy.primary(surfaces)
        return if (selected) sceneAccent?.color(AccentRole.Selection,surfaces,required=4.75f,
            name=if(index==selectedIndex) "navigation.selected" else "")?.color
            ?: policy.selected(colors.accent,ink,surfaces)
            else policy.secondary(ink,surfaces)
    }
    val r66SeatFill = photoCarrier?.seat ?: compactSelectionFill
    val r66CarrierFill = photoCarrier?.fill ?: uniformCarrier
    val r66OpaqueSeat = if (movingCompactSeat) r66SeatFill.compositeOver(r66CarrierFill) else Color.Unspecified
    val r66Dark = movingCompactSeat && (photoInk ?: GlassForegroundPolicy.primary(r66OpaqueSeat)) == Color.White
    val r66Label = liveSelected?.first ?: if (movingCompactSeat && !transmittedPhotoSeat) remember(r66OpaqueSeat, r66Dark, photoSelectedLabel) {
        HeldNavigationSeat.selectedInk(r66OpaqueSeat, r66Dark, photoSelectedLabel)
    } else photoSelectedLabel ?: Color.Unspecified
    val r66Icon = liveSelected?.second ?: if (movingCompactSeat && !transmittedPhotoSeat) remember(r66OpaqueSeat, r66Dark, photoSelectedIcon) {
        HeldNavigationSeat.selectedInk(r66OpaqueSeat, r66Dark, photoSelectedIcon)
    } else photoSelectedIcon ?: r66Label
    val r66InkModifier: (@Composable (Boolean) -> Modifier)? = if (r66Coordinates != null) ({ label ->
        Modifier.heldNavigationInk({ r66Coordinates.value }, r66Contour, if (label) r66Label else r66Icon)
    }) else null
    val liquidInk = movingLiquidLens && !reduced && !debugR66HeldInk && !debugR67HeldInkScale
    val heldPhotoInkSurface = if (liquidInk && liveDark && photoFrame?.bright == false &&
        photoBackdrop != null && glass?.highContrast != true
    ) remember(photoBackdrop) { HeldNavigationPhotoSurface() } else null
    val r67InkModifier: (@Composable (Int, Boolean, HeldNavigationInkGeometry) -> Modifier)? =
        if (liquidInk && r66Coordinates != null) ({ index, label, geometry ->
            val fitInputs by rememberUpdatedState<() -> HeldNavigationInkFit?>({
                val slot = floatingSeats?.physical(index, rtl)
                if (slot == null) null else with(density) {
                    geometry.lensFit(label, r66Coordinates.value, barBounds(), slot.left.toFloat(), slot.right.toFloat(),
                        labelSizes[index], LiquidNavigationInk.bend.toPx() * LiquidNavigationInk.RuntimeBendScale,
                        LiquidNavigationInk.band.toPx() * LiquidNavigationInk.RuntimeBandScale,
                        LiquidNavigationInk.shoulderBend.toPx() * LiquidNavigationInk.RuntimeBendScale)
                }
            })
            val fit by remember(geometry, label) { derivedStateOf { fitInputs() } }
            Modifier.heldNavigationInk({ r66Coordinates.value }, r66Contour, if (label) r66Label else r66Icon,
                record = { geometry.record(label, it) }, contactFit = { fit }, contactPress = { press.value },
                photoSurface = heldPhotoInkSurface, label = label, pointerDown = { dragging })
        }) else if (debugR67HeldInkScale && r66Coordinates != null && !reduced) ({ index, label, geometry ->
            Modifier.heldNavigationInk({ r66Coordinates.value }, r66Contour, if (label) r66Label else r66Icon,
                record = { geometry.record(label, it) }, inkTransform = {
                    val slot = floatingSeats?.physical(index, rtl)
                    if (slot == null || !state.placed || !heldProbeActive()) null else {
                        geometry.transform(label, r66Coordinates.value, barBounds(), slot.left.toFloat(), slot.right.toFloat(),
                            labelSizes[index], HeldNavigationInkScale.scale(press.value, state.value, index, reduced))
                    }
                })
        }) else null
    val optics = com.imsx3d.classy.ui.classy.glass.LocalNavigationGlassOptics.current
    val uniformSource = rememberGlassLayer(barShape)
    val processedSurface = if (!compactNavigation && glass?.material?.samples == true) rememberGlassLayer(barShape) else null
    val surfaceSpec = photoChroma?.spec ?: liveSpec ?: spec?.let {
        if (glass.material.refracts) optics.surface(it) else it
    }.takeUnless { neutralPilot }
    fun carrierEdge(shape: () -> Shape): (DrawScope.() -> Unit)? {
        val outline = lightPalette?.navigationControlOutline ?: return null
        if (compactNavigation && glass?.material != ClassyMaterial.Frosted) return null
        return { drawOutline(shape().createOutline(size, layoutDirection, this), outline,
            style = Stroke(1.5.dp.toPx())) }
    }
    val lightLensFill: (() -> Color)? = lightPalette?.let { palette ->
        { palette.text.copy(alpha = .025f * press.value.coerceIn(0f, 1f)).compositeOver(palette.navigationControlActive) }
    }
    fun BackdropEffectScope.refractMovingSeat(contour: Rect, spec: GlassSpec) {
        val height = minOf(spec.refractionHeight.toPx(), 4.dp.toPx())
        val amount = minOf(spec.refractionAmount.toPx(), 2.dp.toPx()) * press.value.coerceIn(0f, 1f)
        navigationCapsuleLens(contour, height, amount, depth = false, insideOnly = true, directional = liveBackdrop != null)
    }
    val isolateLiveRefraction = liveBackdrop != null &&
        com.imsx3d.classy.ui.classy.glass.RenderIsolation.NavigationRefraction in
        com.imsx3d.classy.ui.classy.glass.LocalRenderIsolation.current
    val shellOpticsSource = if (movingLiquidLens && !reduced && !isolateLiveRefraction) {
        rememberGlassLayer()
    } else null
    val heldPrismBackdrop = if (shellOpticsSource != null) {
        val pageBackdrop = navigationBackdrop ?: rememberGlassPageBackdrop(baseColors.page)
        rememberGlassCombined(pageBackdrop, shellOpticsSource)
    } else null
    fun heldPrismCoverage() = if (heldPrismBackdrop != null) {
        .98f * NavigationTerminalContact.prismLift(press.value)
    } else 0f
    fun currentOpticalPress() = if (compactLiquid && !actualLensDisabled && !photoActive && !reduced && !movingCompactSeat) press.value else 0f
    fun Modifier.compactSeat(shapeProvider: () -> Shape) = drawWithCache {
        val outline = shapeProvider().createOutline(size, layoutDirection, this)
        onDrawBehind {
            drawOutline(outline, photoPolicy.seatFeedback(photoCarrier?.selectedLabel ?: compactSelectionInk,
                photoCarrier?.seat ?: compactSelectionFill, press.value))
        }
    }

    val tapOnly = LocalNavigationTapOnly.current
    val touch = if (tapOnly) Modifier.pointerInput(n, seatPx, padPx, mainPx, crossPx, rtl, floatingSeats) {
        detectTapGestures(
            onPress = { point ->
                val bounds = barBounds()
                if (ClassyDockPhysics.capsuleContains(bounds, point)) {
                    val job = scope.launch { press.animateTo(1f, ClassyMotion.lift.spec()) }
                    try { tryAwaitRelease() } finally {
                        job.cancel()
                        scope.launch { press.animateTo(0f, ClassyMotion.droplet.spec()) }
                    }
                }
            },
            onTap = { point ->
                if (ClassyDockPhysics.capsuleContains(barBounds(), point)) {
                    val coordinate = floatingSeats?.coordinate(point.x, rtl, mainPx) ?: if (rtl) mainPx - point.x else point.x
                    val target = floatingSeats?.hit(coordinate) ?: ClassyDockPhysics.tapIndex(coordinate, padPx, seatPx, n)
                    if (requestedCollapse()) onExpand() else {
                        if (target != currentSelected) pulse(ClassyHaptic.Snap)
                        currentOnSelect(target)
                    }
                }
            },
        )
    } else Modifier.pointerInput(n, seatPx, padPx, mainPx, crossPx, reduced, rtl, vertical, compactNavigation, floatingSeats) {
                val tracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val hitBounds = if (photoPilot && state.collapse.value == 0f) Rect(0f, 0f, mainPx, crossPx)
                        else barBounds()
                    fun contains(point: Offset) = if (compactNavigation) ClassyDockPhysics.capsuleContains(hitBounds, point)
                        else hitBounds.contains(point)
                    if (!contains(down.position)) return@awaitEachGesture
                    down.consume()
                    if (requestedCollapse()) { onExpand(); return@awaitEachGesture }
                    fun along(point: Offset): Float =
                        if (vertical) point.y else floatingSeats?.coordinate(point.x, rtl, mainPx)
                            ?: if (rtl) mainPx-point.x else point.x
                    fun hit(coordinate: Float): Int = floatingSeats?.hit(coordinate)
                        ?: ClassyDockPhysics.tapIndex(coordinate,padPx,seatPx,n)
                    val downCoordinate = along(down.position)
                    val start = hit(downCoordinate)
                    fun positionAt(coordinate: Float): Float =
                        floatingSeats?.position(coordinate) ?: ((coordinate - padPx) / seatPx - .5f)
                    fun bounded(position: Float) = if (vertical) ClassyDockPhysics.dragPosition(position, n)
                        else ClassyDockPhysics.horizontalPosition(position, n)
                    val downPosition = positionAt(downCoordinate)
                    var didDrag = false
                    val original = if (!vertical && state.targetIndex in 0 until n) state.targetIndex
                        else currentSelected.coerceIn(0, n - 1)
                    var lastPresented = original
                    var hover = original
                    var releasePosition = start.toFloat()
                    var followJob: Job? = null
                    var pressJob: Job? = null
                    var normalRelease = false
                    var pickedUp = false
                    var lastDetent = start
                    fun pickUp() {
                        if (compactNavigation && !pickedUp) {
                            pickedUp = true
                            pulse(ClassyHaptic.PickUp)
                        }
                    }
                    var lastMoveTime = down.uptimeMillis
                    var lastMoveAge = Long.MAX_VALUE
                    val canLift = !reduced && !vertical
                    var lifted = false
                    fun beginLift(position: Offset) {
                        lifted = true
                        lightPos = position
                        pressJob?.cancel()
                        pressJob = scope.launch(start=CoroutineStart.UNDISPATCHED) { press.animateTo(1f,ClassyMotion.lift.spec()) }
                        scope.launch { light.animateTo(1f,ClassyMotion.glowIn.spec()) }
                        scope.launch { spread.snapTo(0f) }
                    }
                    fun follow(value: Float) {
                        followJob = scope.launch(start = CoroutineStart.UNDISPATCHED) { state.dragTo(value, reduced || (!vertical && didDrag)) }
                    }
                    settleJob?.cancel()
                    dragging = true
                    dragReleased = false
                    lensRelease = null
                    if (vertical) heldRailSeat = start
                    tracker.resetTracking()
                    tracker.addPosition(down.uptimeMillis,Offset(start.toFloat(),0f))
                    if (compactNavigation) {
                        follow(start.toFloat())
                        if (reduced) pressJob = scope.launch(start = CoroutineStart.UNDISPATCHED) { press.snapTo(1f) }
                    } else if (canLift && start == hover && abs(state.value - start) < .001f) {
                        beginLift(down.position)
                    } else if (!vertical) {
                        heldHorizontalSeat = start
                        if (canLift && press.value > .001f) {
                            pressJob = scope.launch(start=CoroutineStart.UNDISPATCHED) { press.animateTo(0f,ClassyMotion.droplet.spec()) }
                        }
                    }
                    val hold = if (compactNavigation) scope.launch {
                        kotlinx.coroutines.delay(150L)
                        if (!pickedUp) {
                            pickUp()
                            if (canLift) beginLift(down.position)
                        }
                    } else null
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed) break
                            change.consume()
                            val coordinate = along(change.position)
                            val crossesSlop = !didDrag && abs(coordinate - downCoordinate) > viewConfiguration.touchSlop
                            // Once picked up, the floating seat owns this pointer until up or cancellation.
                            if (!pickedUp) {
                                if (!vertical && (didDrag || crossesSlop)) {
                                    if (!ClassyDockPhysics.withinHorizontalDragBand(
                                            hitBounds, change.position.y, viewConfiguration.touchSlop
                                        )
                                    ) break
                                } else if (compactNavigation) {
                                    if (!contains(change.position)) break
                                } else if (!didDrag) {
                                    val insideCrossAxis = if (vertical) {
                                        change.position.x >= hitBounds.left && change.position.x < hitBounds.right
                                    } else {
                                        change.position.y >= hitBounds.top && change.position.y < hitBounds.bottom
                                    }
                                    if (!insideCrossAxis || (!change.pressed && !hitBounds.contains(change.position))) break
                                }
                            }
                            if (lifted) lightPos = if (pickedUp) change.position.copy(y = down.position.y) else change.position
                            if (!change.pressed) {
                                if (!vertical && crossesSlop) didDrag = true
                                if (didDrag && !pickedUp) {
                                    releasePosition = bounded(positionAt(coordinate))
                                    if (vertical) {
                                        hover = floatingSeats?.draggedSeat(coordinate, releasePosition)
                                            ?: ClassyDockPhysics.hoverIndex(releasePosition, n)
                                    }
                                }
                                normalRelease = true
                                lastMoveAge = change.uptimeMillis - lastMoveTime
                                break
                            }
                            if (crossesSlop) {
                                pickUp()
                                didDrag = true
                                if (vertical) heldRailSeat = -1
                                heldHorizontalSeat = -1
                                if (canLift && !lifted) beginLift(change.position)
                            }
                            if (!reduced && !compactNavigation) {
                                val perpendicular = if (vertical) change.position.x else change.position.y
                                val outside = when {
                                    perpendicular < 0f -> perpendicular
                                    perpendicular > crossPx -> perpendicular-crossPx
                                    else -> 0f
                                }
                                val amount = ClassyDockPhysics.rubberBand(outside,crossPx*7f/32f)
                                scope.launch { pull.snapTo(amount) }
                            }
                            if (didDrag) {
                                val value = bounded(positionAt(coordinate))
                                val drapedOffset = if (compactNavigation) {
                                    val contactShift = (abs(coordinate - downCoordinate) / seatPx).coerceIn(0f, 1f)
                                    (start - downPosition) * (1f - contactShift)
                                } else 0f
                                val lensPosition = bounded(value + drapedOffset)
                                releasePosition = if (pickedUp) lensPosition else value
                                follow(lensPosition)
                                if (compactNavigation) {
                                    val seat = ClassyDockPhysics.hoverIndex(lensPosition, n)
                                    if (seat != lastDetent && abs(lensPosition - seat) <= .38f) {
                                        lastDetent = seat
                                        pulse(ClassyHaptic.Tick)
                                    }
                                }
                                tracker.addPosition(change.uptimeMillis,Offset(value,0f))
                                if (coordinate != along(change.previousPosition)) lastMoveTime = change.uptimeMillis
                                val index = floatingSeats?.draggedSeat(coordinate, value) ?: ClassyDockPhysics.hoverIndex(value,n)
                                if (index != hover) {
                                    hover = index
                                    if (!compactNavigation) {
                                        pulse(ClassyHaptic.Snap)
                                        lastPresented = index
                                        currentOnSelect(index)
                                    }
                                }
                            }
                        }
                    } finally {
                        hold?.cancel()
                        val lastVisibleVelocity = state.velocity
                        followJob?.cancel()
                        pressJob?.cancel()
                        if (vertical) heldRailSeat = -1
                        heldHorizontalSeat = -1
                        val velocity = if (didDrag && normalRelease) tracker.calculateVelocity().x else 0f
                        val presented = if (vertical) currentSelected else lastPresented
                        val target = if (normalRelease)
                            ClassyDockPhysics.releaseTarget(start,didDrag,hover,releasePosition,velocity,n)
                            else presented.coerceIn(0, n - 1)
                        dragging = false
                        dragReleased = didDrag && normalRelease
                        val releaseDistance = abs(target - state.value)
                        lensRelease = if (dragReleased && movingCompactSeat && !reduced) HeldNavigationRelease(
                            releaseDistance, HeldNavigationRelease.incomingSpeed(lastVisibleVelocity, velocity, lastMoveAge),
                        ) else null
                        val settleVelocity = when {
                            vertical -> velocity
                            dragReleased -> ClassyDockPhysics.horizontalSettleVelocity(state.value, target, lastVisibleVelocity)
                            else -> 0f
                        }
                        if (normalRelease && pickedUp) {
                            pulse(ClassyHaptic.PutDown)
                        } else if (normalRelease && target != presented && target != lastPresented) {
                            pulse(ClassyHaptic.Snap)
                        }
                        settleAt(target, settleVelocity, lift = !compactNavigation && normalRelease && (didDrag || target != presented))
                        if (target != presented) currentOnSelect(target)
                        scope.launch { pull.animateTo(0f,ClassyMotion.settle.spec()) }
                        if (lifted) {
                            scope.launch { light.animateTo(0f,ClassyMotion.glowOut.spec()) }
                            scope.launch { spread.animateTo(1f,ClassyMotion.glowOut.spec()) }
                        }
                    }
                }
            }

    Box(
        modifier
            .traceMeasure("ClassyTabBar")
            .then(if (horizontalFloating) Modifier.layout { measurable, constraints ->
                val measuredBar = measurable.measure(constraints)
                val axis = (measuredBar.height - cross.roundToPx() / 2f).roundToInt()
                layout(measuredBar.width, measuredBar.height, mapOf(CompactLiquidNavigationAxis to axis)) {
                    measuredBar.place(0, 0)
                }
            } else Modifier)
            .size(barSize)
            .onGloballyPositioned {
                if (photoPilot) observedBounds = it.boundsInRoot()
                if (pressObserver != null) observedOrigin = it.positionInRoot()
                liveCapture?.placeTarget(it)
                r66Coordinates?.value = it
            }
            .graphicsLayer {
                val k = condense.value
                val s = (0.9f + 0.1f * k)
                scaleX = s
                scaleY = s
            }
            .graphicsLayer {
                if (vertical) translationX = pull.value else translationY = pull.value
            }

    ) {
        HeldNavigationOpticalSurface(heldPhotoInkSurface, active = { dragging }) {
            if (!photoPilot && liveBackdrop == null) Box(Modifier.matchParentSize().graphicsLayer {
                alpha=if(state.collapse.value==1f) 0f else 1f
                val s = NavigationPressBudget.scale(press.value, 0f, vertical, reduced || compactNavigation, pressLimit).bar
                val axes = NavigationPressBudget.barAxes(s,size.width,size.height)
                scaleX = axes.x; scaleY = axes.y
            }.graphicsLayer { shape=barShapeProvider();clip=true }
                .navigationUniformSource(uniformSource,materialSurface,::barBounds))
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha=if(state.collapse.value==1f) 0f else 1f
                        val s = NavigationPressBudget.scale(press.value, 0f, vertical, reduced || compactNavigation, pressLimit).bar
                        val axes = NavigationPressBudget.barAxes(s,size.width,size.height)
                        scaleX = axes.x; scaleY = axes.y
                    }
                    .then(if (lightGlass) Modifier.dropShadow(shape = barShape) {
                        radius = 9.dp.toPx()
                        offset = Offset(0f, 2.dp.toPx())
                        color = Color(0xFF22304A).copy(alpha = .09f)
                    } else Modifier)
                    .then(if (shellOpticsSource != null) Modifier.glassLayer(shellOpticsSource) else Modifier)
                    .then(if (processedSurface != null) Modifier.glassLayer(processedSurface) else Modifier)
                    .classyGlass(
                        Capsule, GlassThickness.Medium, glass.takeUnless { neutralPilot },
                        backdrop = navigationBackdrop ?: uniformSource.takeUnless { photoPilot },
                        spec = surfaceSpec,
                        shapeProvider = paintedShellShapeProvider,
                        refractionEffect = surfaceSpec?.let { s -> {
                            if (!actualLensDisabled && !isolateLiveRefraction) {
                                val k=condense.value
                                if (compactLiquid) {
                                    val opticalStrength = ClassyTabBarLayout.compactRefraction(currentOpticalPress()) +
                                        if (lightGlass) .18f else 0f
                                    navigationCapsuleLens(barBounds(),s.refractionHeight.toPx()*k*opticalStrength,
                                        s.refractionAmount.toPx()*k*opticalStrength,s.depthEffect, directional = liveBackdrop != null)
                                }
                            }
                            if (movingLiquidLens && navigationBackdrop != null && heldPrismBackdrop == null && !isolateLiveRefraction) {
                                refractMovingSeat(r66Contour(), s)
                            }
                            photoChroma?.applyTo(
                                this,
                                if (movingCompactSeat) r66Contour() else restingSeatBounds(),
                                if (movingCompactSeat) 0f else press.value,
                                neutralSeatCoat = if (movingCompactSeat) HeldNavigationSeat.coat(press.value, photoInk == Color.White)
                                    else null,
                                seatWeight = if (heldPrismBackdrop == null) 1f else 1f - NavigationTerminalContact.prismLift(press.value),
                            )
                        } },
                        highlightScale = { if (photoBackdrop == null) 1f + .18f * currentOpticalPress() else 1f },
                        condense = { condense.value }, condenseScale = false,
                        tintScale = { if (courseDragging && photoBackdrop == null) .45f else 1f },
                        solidFillOverride = if (neutralPilot) neutralCarrierFill
                            else lightPalette?.navigationControlSurface ?: Color.Unspecified,
                        sampledSurfaceTint = photoShell?.color ?: liveCoat.takeIf { liveBackdrop != null } ?: Color.Unspecified,
                        onDrawFront = carrierEdge(barShapeProvider),
                    )
                    .graphicsLayer { shape=paintedShellShapeProvider();clip=true }
                    .then(if (compactLiquid && glass?.highContrast != true) {
                        Modifier.compactNavigationRim(liveDark, ::barBounds, lightGlass)
                    } else Modifier)
                    .classyDockLight({ light.value }, { lightPos }, { spread.value }, enabled = !reduced && !photoPilot && !movingCompactSeat)
            )
            if (movingCompactSeat) {
                val exteriorVisible by remember {
                    derivedStateOf {
                        val contour = r66Contour()
                        val shell = barBounds()
                        !contour.isEmpty && (contour.top < shell.top || contour.bottom > shell.bottom ||
                            contour.left < shell.left || contour.right > shell.right)
                    }
                }
                val exteriorBackdrop = heldPrismBackdrop ?: navigationBackdrop.takeIf { surfaceSpec != null }
                if (movingLiquidLens && exteriorVisible && exteriorBackdrop != null) {
                    val guard = with(density) { 8.dp.roundToPx() }
                    val sideGuard = if (heldPrismBackdrop != null) with(density) { 12.dp.roundToPx() } else guard
                    val origin = Offset(sideGuard.toFloat(), guard.toFloat())
                    fun exteriorContour() = r66Contour().translate(origin)
                    val exteriorFootprint = Modifier.matchParentSize().layout { measurable, constraints ->
                        val height = constraints.maxHeight + guard * 2
                        val width = constraints.maxWidth + sideGuard * 2
                        val expanded = measurable.measure(constraints.copy(minWidth = width, maxWidth = width,
                            minHeight = height, maxHeight = height))
                        layout(constraints.maxWidth, constraints.maxHeight) { expanded.place(-sideGuard, -guard) }
                    }
                    Box(exteriorFootprint.drawWithCache {
                        if (heldPrismBackdrop == null) {
                            val shell = NavigationCapsuleShape(bounds = { barBounds().translate(origin) })
                            val excluded = Path().apply { addOutline(shell.createOutline(size, layoutDirection, this@drawWithCache)) }
                            onDrawWithContent { clipPath(excluded, ClipOp.Difference) { this@onDrawWithContent.drawContent() } }
                        } else onDrawWithContent { drawContent() }
                    }.graphicsLayer {
                        alpha = if (heldPrismBackdrop != null) heldPrismCoverage() else 1f
                    }.classyNavigationExteriorLens(
                        backdrop = exteriorBackdrop,
                        shape = { NavigationCapsuleShape(bounds = ::exteriorContour) },
                        effects = {
                            if (heldPrismBackdrop != null) {
                                val lift = NavigationTerminalContact.prismLift(press.value)
                                navigationHeldPrism(exteriorContour(), barBounds().translate(origin), 10.dp.toPx(), lift,
                                    softRim = lightGlass)
                            } else if (!isolateLiveRefraction && surfaceSpec != null) {
                                refractMovingSeat(exteriorContour(), surfaceSpec)
                            }
                        },
                    ))
                    val heldPhoto = photoBackdrop?.takeIf { heldPrismBackdrop != null && glass?.highContrast != true }
                    if (heldPhoto != null) {
                        val centerVisible by remember { derivedStateOf { NavigationTerminalContact.prismLift(press.value) > 0f } }
                        if (centerVisible) {
                            val lightInk = photoInk == Color.White
                            val labelLight = r66Label.luminance()
                            val iconLight = r66Icon.luminance()
                            val labelContrast = photoPolicy.DarkSeatLabelContrast
                            val iconContrast = photoPolicy.DarkSeatIconContrast
                            val inkBoundary = if (lightInk) {
                                minOf((labelLight + .05f) / labelContrast, (iconLight + .05f) / iconContrast) - .05f
                            } else {
                                maxOf((labelLight + .05f) * labelContrast, (iconLight + .05f) * iconContrast) - .05f
                            }
                            if (inkBoundary in 0f..1f) {
                                Box(exteriorFootprint.classyNavigationExteriorLens(
                                    backdrop = heldPhoto,
                                    shape = { NavigationCapsuleShape(bounds = ::exteriorContour) },
                                    effects = {
                                        navigationHeldPhotoCenter(exteriorContour(), barBounds().translate(origin),
                                            10.dp.toPx(), NavigationTerminalContact.prismLift(press.value), inkBoundary, lightInk)
                                    },
                                ))
                            }
                        }
                    }
                }
                if (!geometryFallback && (!transmittedPhotoSeat || darkRestShade > 0f || (movingLiquidLens && exteriorVisible))) {
                    Box(Modifier.matchParentSize().drawWithCache {
                        val shell = Path().apply { addOutline(barShapeProvider().createOutline(size, layoutDirection, this@drawWithCache)) }
                        onDrawBehind {
                            val contour = r66Contour()
                            if (contour.isEmpty) return@onDrawBehind
                            val corners = CornerRadius(contour.minDimension / 2f)
                            fun DrawScope.paintSeat(color: Color) = drawRoundRect(color, contour.topLeft, contour.size, corners)
                            if (!transmittedPhotoSeat) {
                                val fill = if (liveBackdrop != null) liveSeatCoat(press.value.coerceIn(0f, 1f))
                                    else HeldNavigationSeat.paint(r66SeatFill, press.value, r66Dark)
                                if (movingLiquidLens) {
                                    val coverage = if (exteriorVisible) heldPrismCoverage() else 0f
                                    clipPath(shell) { paintSeat(fill.copy(alpha = fill.alpha * (1f - coverage))) }
                                } else paintSeat(fill)
                            }
                            val restShade = darkRestShade * (1f - press.value.coerceIn(0f, 1f))
                            if (restShade > 0f) clipPath(shell) { paintSeat(Color.Black.copy(alpha = restShade)) }
                            if (movingLiquidLens && exteriorVisible && heldPrismBackdrop == null) {
                                val tone = if (r66Dark) Color.White else Color.Black
                                val alpha = (if (r66Dark) .046f else .035f) * press.value.coerceIn(0f, 1f)
                                clipPath(shell, ClipOp.Difference) { paintSeat(tone.copy(alpha = alpha)) }
                            }
                        }
                    })
                }
            }
            if (movingLiquidLens && !reduced && liveBackdrop != null && !isolateLiveRefraction && r66Coordinates != null) {
                Box(Modifier.matchParentSize().drawWithCache {
                    val path = Path()
                    onDrawBehind {
                        val pressure = press.value
                        if (pressure <= 0f) return@onDrawBehind
                        val coordinates = r66Coordinates.value?.takeIf { it.isAttached } ?: return@onDrawBehind
                        val action = state.compactActionCoordinates?.takeIf { it.isAttached } ?: return@onDrawBehind
                        val actionBounds = Rect(coordinates.localPositionOf(action, Offset.Zero),
                            Size(action.size.width.toFloat(), action.size.height.toFloat()))
                        val contact = NavigationTerminalContact.resolve(r66Contour(), barBounds(), actionBounds, pressure)
                            ?: return@onDrawBehind
                        path.rewind()
                        contact.addTo(path)
                        drawCompactNavigationContact(liveBackdrop, coordinates, path, contact.center,
                            contact.seatShoulder.x, contact.actionShoulder.x, contact.strength, liveDark)
                    }
                })
            }
        }
        Box(Modifier.matchParentSize().zIndex(1f).graphicsLayer { shape=barShapeProvider();clip=true }) {
            Box(Modifier.matchParentSize()) {
                TabSeats(items,vertical,seatSize,mainAxisPad,seatCrossAxisPad,inkStyle,
                    com.imsx3d.classy.ui.classy.glass.GlassForegroundPolicy.primary(uniformCarrier),
                    selectedIndex=semanticSelection,inkSelectionIndex=if (movingCompactSeat) semanticSelection else movingSeat,
                    onSelect = { index ->
                        if (requestedCollapse()) onExpand() else {
                            if (index != selectedIndex) pulse(ClassyHaptic.Snap)
                            onSelect(index)
                        }
                    },
                    collapse={state.collapse.value},collapsed={requestedCollapse()},
                    foldedSurfaceHeight = foldedSurfaceHeight, lensSize=dropletSize, labelHeight = labelHeight, fitFloatingInk = horizontalFloating,
                    iconSize = iconSize, inkGap = inkGap, inkOffset = inkOffset, labelOffset = inkOffset + photoLabelOffset,
                    fittedInkShift = fittedInkShift,
                    floatingSeats = floatingSeats,
                    selectedIconColor = photoSelectedIcon,
                    heldInkModifier = r66InkModifier,
                    scaledHeldInkModifier = r67InkModifier,
                    iconScale = if (horizontalFloating) null else ({ if (reduced) 1f else 1f +
                        (minOf(motion.iconPressScale, pressLimit) - 1f) * press.value.coerceIn(0f, 1f) }),
                    colorForSeat={ seatForeground(it, !movingCompactSeat && it == movingSeat) })
            }
        }
        val selectionLayer: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
            state.value
            val p = if (reduced) 0f else press.value
            val j = if (reduced || dragging || !dragReleased) 0f else jelly.value
            val limit = if (compactNavigation) minOf(pressLimit, EnlargedNavigationGeometry.pressScaleLimit) else pressLimit
            val requested = NavigationPressBudget.scale(p, j, vertical, reduced || photoAppearance != null, limit)
            val extent = lensExtent()
            val horizontalCenter = lensStart(state.value) + extent.width / 2f
            val bounds = barBounds()
            val scale = if (geometryFallback || movingCompactSeat) requested.copy(x = 1f, y = 1f, bar = 1f)
            else if (horizontalFloating) ClassyTabBarLayout.boundFloatingPress(
                if (compactNavigation) requested.copy(bar = 1f) else requested,
                bounds.size, extent, abs(horizontalCenter - visibleMain() / 2f)) else requested
            if (horizontalFloating) transformOrigin = TransformOrigin(
                extent.width / (2 * size.width), extent.height / (2 * size.height))
            scaleX = scale.x; scaleY = scale.y
            if (pressObserver != null && condense.value >= .999f) observedOrigin?.let { root ->
                val center = Offset(root.x + bounds.left + if (vertical) bounds.width / 2f else horizontalCenter,
                    root.y + bounds.top + if (vertical) lensStart(state.value) + extent.height / 2f else bounds.height / 2f)
                val barScale = scale.bar
                val axes = NavigationPressBudget.barAxes(barScale,bounds.width,bounds.height)
                val barCenter = root + bounds.center
                val movingContour = r66Contour().takeIf { movingCompactSeat && !it.isEmpty }
                pressObserver(NavigationPressFrame(
                    Rect(barCenter.x-bounds.width*axes.x/2, barCenter.y-bounds.height*axes.y/2,
                        barCenter.x+bounds.width*axes.x/2, barCenter.y+bounds.height*axes.y/2),
                    movingContour?.translate(root)
                    ?: Rect(center.x-extent.width*scaleX/2,center.y-extent.height*scaleY/2,
                        center.x+extent.width*scaleX/2,center.y+extent.height*scaleY/2),
                    movingContour?.let { it.width / extent.width } ?: scaleX,
                    movingContour?.let { it.height / extent.height } ?: scaleY,
                    barScale,p,glass?.material?.key ?: "solid", state.value, movingSeat, center))
            }
        }
        val seatSurface = if (geometryFallback) {
            if (fixedSeatFits) Modifier.graphicsLayer(selectionLayer).drawWithCache {
                val corners = CornerRadius(4.dp.toPx())
                onDrawBehind {
                    drawRoundRect(photoPolicy.seatFeedback(compactSelectionInk, compactSelectionFill, press.value),
                        cornerRadius = corners)
                }
            } else Modifier
        } else if (compactNavigation) Modifier.graphicsLayer(selectionLayer)
            .then(if (movingCompactSeat || transmittedPhotoSeat) Modifier else Modifier.compactSeat(lensShapeProvider))
            else Modifier.classyGlassDroplet(
                shape = lensShape,
                shapeProvider = lensShapeProvider,
                surfaceBounds = { Rect(Offset.Zero,lensExtent()) },
                press = { press.value },
                glass = glass,
                navigationOptics = optics,
                processedSurface = processedSurface,
                carrier = uniformCarrier,
                solidFillOverride = lightLensFill,
                layerBlock = selectionLayer,
            )
        Box(
            Modifier
                .align(if (vertical) Alignment.TopCenter else AbsoluteAlignment.CenterLeft)
                .size(dropletSize)
                .graphicsLayer {
                    alpha = if (state.placed && state.collapse.value!=1f) 1f else 0f
                    val origin=barOrigin()
                    val extent=lensExtent()
                    val offset = lensStart(state.value)
                    translationX=origin.x+(if(vertical) (((visibleCross()-extent.width)/2f).roundToInt()-(crossPx-size.width).div(2f).roundToInt()).toFloat() else offset)
                    translationY=origin.y+(if(vertical) offset else (((visibleCross()-extent.height)/2f).roundToInt()-(crossPx-size.height).div(2f).roundToInt()).toFloat())
                }
                .then(seatSurface)
        )
        if (!vertical && !horizontalFloating) {
            Box(Modifier.matchParentSize().drawWithContent {
                val held = heldHorizontalSeat
                if (held < 0 || state.collapse.value != 0f) return@drawWithContent
                val extent = lensExtent()
                val outline = Capsule.createOutline(extent, layoutDirection, this)
                val top = ((crossPx - extent.height) / 2f).roundToInt().toFloat()
                translate(lensStart(held.toFloat()), top) {
                    val selected = held == movingSeat
                    drawOutline(outline, seatForeground(held, selected).copy(alpha = .10f))
                }
            })
        }
        if (vertical) {
            Box(Modifier.matchParentSize().drawWithContent {
                val held = heldRailSeat
                if (state.collapse.value != 0f || held < 0) return@drawWithContent
                val extent = lensExtent()
                val outline = Capsule.createOutline(extent, layoutDirection, this)
                val left = ((crossPx - extent.width) / 2).roundToInt().toFloat()
                translate(left, lensStart(held.toFloat())) {
                    drawOutline(outline, seatForeground(held, held == movingSeat).copy(alpha = .10f))
                }
            })
        }
        val foldedSource=rememberGlassLayer(Capsule)
        val foldedProcessed=if(!compactNavigation && glass?.material?.samples==true) rememberGlassLayer(Capsule) else null
        Box(Modifier.size(foldedSurfaceHeight).graphicsLayer {
            alpha=if(state.collapse.value==1f) 1f else 0f
            val origin=barOrigin();translationX=origin.x;translationY=origin.y
        }.clearAndSetSemantics {
            if(requestedCollapse()) {
                role=Role.Tab;selected=true
                text=androidx.compose.ui.text.AnnotatedString(items[semanticSelection].label)
                onClick {onExpand();true}
            }
        }) {
            if (!photoPilot) Box(Modifier.matchParentSize().clip(Capsule).navigationUniformSource(foldedSource,materialSurface))
            Box(Modifier.matchParentSize()
                .then(if(foldedProcessed!=null) Modifier.glassLayer(foldedProcessed) else Modifier)
                .classyGlass(Capsule,GlassThickness.Medium,glass.takeUnless { photoPilot },
                    backdrop=foldedSource.takeUnless { photoPilot },spec=surfaceSpec.takeUnless { photoPilot },condense={condense.value},condenseScale=false,
                    tintScale={if(courseDragging) .45f else 1f},
                    solidFillOverride = if (photoPilot) neutralCarrierFill
                        else lightPalette?.navigationControlSurface ?: Color.Unspecified,
                    onDrawFront = carrierEdge { Capsule })
                .clip(Capsule))
            val foldedSeat = if (compactNavigation) Modifier.compactSeat { Capsule }
                else Modifier.classyGlassDroplet(Capsule,Zero,glass,navigationOptics=optics,
                    processedSurface=foldedProcessed,carrier=uniformCarrier,solidFillOverride=lightLensFill)
            Box(Modifier.align(Alignment.Center).size(foldedLens).then(foldedSeat))
        }
        Box(Modifier.matchParentSize()
            .graphicsLayer {
                shape=if (photoPilot && state.collapse.value == 0f) Capsule else barShapeProvider();clip=true
            }
            .then(touch))
    }
}

@Composable
private fun TabSeats(
    items: List<ClassyTabItem>,
    vertical: Boolean,
    seatSize: DpSize,
    mainAxisPad: Dp,
    crossAxisPad: Dp,
    labelStyle: TextStyle,
    color: Color,
    selectedIndex: Int,
    inkSelectionIndex: Int = selectedIndex,
    onSelect: ((Int) -> Unit)?,
    lensSize: DpSize,
    labelHeight: Dp,
    fitFloatingInk: Boolean,
    iconSize: Dp,
    inkGap: Dp,
    foldedSurfaceHeight: Dp,
    inkOffset: Dp,
    labelOffset: Dp,
    fittedInkShift: Dp = 0.dp,
    floatingSeats: FloatingNavigationSeatMap? = null,
    selectedIconColor: Color?,
    heldInkModifier: (@Composable (Boolean) -> Modifier)? = null,
    scaledHeldInkModifier: (@Composable (Int, Boolean, HeldNavigationInkGeometry) -> Modifier)? = null,
    iconScale: (() -> Float)? = null,
    collapse: () -> Float = {0f},
    collapsed: () -> Boolean = {false},
    colorForSeat: ((Int) -> Color)? = null
) {
    com.imsx3d.classy.util.NavigationTrace.observer?.invoke("ClassyTabBar.seats.compose")
    val rtl = !vertical && LocalLayoutDirection.current == LayoutDirection.Rtl
    val horizontalPad = if (vertical) crossAxisPad else mainAxisPad
    val verticalPad = if (vertical) mainAxisPad else crossAxisPad
    val seat: @Composable (Int, ClassyTabItem) -> Unit = { i, item ->
        val isSelected = i == selectedIndex
        val isInkSelected = i == inkSelectionIndex
        val seatColor = colorForSeat?.invoke(i) ?: color
        val iconColor = if (isInkSelected && heldInkModifier == null) selectedIconColor ?: seatColor else seatColor
        val scaledInkGeometry = if (scaledHeldInkModifier == null) null else remember { HeldNavigationInkGeometry() }
        val inkObserver = LocalNavigationInkObserver.current
        var measuredIcon by remember { mutableStateOf<Rect?>(null) }
        var measuredLabel by remember { mutableStateOf<Rect?>(null) }
        var measuredText by remember { mutableStateOf<TextLayoutResult?>(null) }
        if (inkObserver != null) {
            val icon = measuredIcon
            val label = measuredLabel
            val text = measuredText
            if (icon != null && label != null && text != null) {
                SideEffect { inkObserver(i, NavigationInkBounds(icon, label, text)) }
            }
        }
        Box(
            Modifier
                .size(seatSize)
                .graphicsLayer {
                    val k=collapse()
                    alpha = if (isSelected) 1f else 1f-k
                    val padX = horizontalPad.roundToPx()
                    val padY = verticalPad.roundToPx()
                    val fullW = floatingSeats?.width ?: if (vertical) seatSize.width.roundToPx() + padX * 2
                        else seatSize.width.roundToPx() * items.size + padX * 2
                    val fullH=if(vertical) seatSize.height.roundToPx()*items.size+padY*2 else seatSize.height.roundToPx()+padY*2
                    val target = foldedSurfaceHeight.roundToPx().toFloat()
                    val originalX = floatingSeats?.physical(i, rtl)?.left?.toFloat()
                        ?: if (vertical) padX.toFloat() else padX + i * size.width
                    val originalY=if(vertical) padY+i*size.height else padY.toFloat()
                    val originX=((fullW-target)/2f).roundToInt()*k
                    val originY=if(vertical) 0f else (fullH-target)*k
                    translationX=originX+(((target-size.width)/2).roundToInt()-originalX)*k
                    translationY=originY+(((target-size.height)/2).roundToInt()-originalY)*k
                }
                .then(
                    if (onSelect != null) Modifier
                        .clearAndSetSemantics {
                            if(!collapsed()) {
                                role = Role.Tab
                                selected = isSelected
                                text = androidx.compose.ui.text.AnnotatedString(item.label)
                                onClick { onSelect(i);true }
                            }
                        }
                    else Modifier
                )
        ) {
        Column(
            Modifier.matchParentSize()
                .then(if (iconScale != null && isInkSelected) Modifier.drawWithCache {
                    val w=lensSize.width.toPx();val h=lensSize.height.toPx()
                    val path=Path().apply {addRoundRect(RoundRect(
                        Rect((size.width-w)/2f,(size.height-h)/2f,(size.width+w)/2f,(size.height+h)/2f),
                        CornerRadius(minOf(w,h)/2f)))}
                    onDrawWithContent {clipPath(path) {this@onDrawWithContent.drawContent()}}
                }.graphicsLayer {
                    val s = iconScale(); scaleX = s; scaleY = s
                } else Modifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.graphicsLayer {
                val seatHeight=seatSize.height.roundToPx()
                val iconHeight=iconSize.roundToPx()
                val expanded=((seatHeight-iconHeight-inkGap.roundToPx()-labelHeight.roundToPx())/2f).roundToInt()
                val folded=((seatHeight-iconHeight)/2f).roundToInt()
                val progress = if (fitFloatingInk) ((collapse() - .25f) / .75f).coerceAtLeast(0f) else collapse()
                translationY=inkOffset.toPx()+(folded-expanded)*progress+fittedInkShift.toPx()*(1f-progress)
            }.then(if (inkObserver != null) Modifier.onGloballyPositioned { measuredIcon = it.boundsInRoot() } else Modifier)) {
                val icon = if (vertical) {
                    if (isInkSelected) item.railSelectedIcon else item.railIcon
                } else {
                    if (isInkSelected) item.selectedIcon else item.icon
                }
                val inkModifier = if (scaledInkGeometry != null && scaledHeldInkModifier != null) {
                    scaledHeldInkModifier(i, false, scaledInkGeometry)
                } else heldInkModifier?.invoke(false) ?: Modifier
                ClassyIcon(icon, modifier = inkModifier, tint = iconColor, size = iconSize)
                if (item.badge) ClassyDot(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp))
            }
            Spacer(Modifier.height(inkGap))
            Text(item.label, modifier = Modifier.height(labelHeight).graphicsLayer {
                alpha = if (fitFloatingInk) (1f - collapse() * 4).coerceAtLeast(0f) else 1f-collapse()
                translationY = labelOffset.toPx() + fittedInkShift.toPx()
            }.then(if (inkObserver != null) Modifier.onGloballyPositioned { measuredLabel = it.boundsInRoot() } else Modifier)
                .then(if (scaledInkGeometry != null && scaledHeldInkModifier != null) {
                    scaledHeldInkModifier(i, true, scaledInkGeometry)
                } else heldInkModifier?.invoke(true) ?: Modifier)
                .clearAndSetSemantics {},
                style = labelStyle, color = seatColor, maxLines = 1,
                onTextLayout = if (inkObserver != null) ({ measuredText = it }) else null)
        }
        }
    }
    androidx.compose.ui.layout.Layout(content = { items.forEachIndexed { i, item -> seat(i, item) } }) { measurables, _ ->
        val w = seatSize.width.roundToPx()
        val h = seatSize.height.roundToPx()
        val padX = horizontalPad.roundToPx()
        val padY = verticalPad.roundToPx()
        val fullW = floatingSeats?.width ?: if (vertical) w + padX * 2 else w * items.size + padX * 2
        val fullH = if (vertical) h * items.size + padY * 2 else h + padY * 2
        val width = fullW
        val height = fullH
        val children = measurables.mapIndexed { index, measurable ->
            measurable.measure(androidx.compose.ui.unit.Constraints.fixed(floatingSeats?.logical(index)?.width ?: w, h))
        }
        layout(width, height) {
            children.forEachIndexed { index, child ->
                val originalX = floatingSeats?.logical(index)?.left ?: if (vertical) padX else padX + index * w
                val originalY = if (vertical) padY + index * h else padY
                child.placeRelative(originalX,originalY)
            }
        }
    }
}
