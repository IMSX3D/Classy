package com.imsx3d.classy.ui.classy

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

internal object EnlargedNavigationGeometry {
    val shellHeight = 64.dp
    val shellHeightWithAction = shellHeight
    val shellHeightWithoutAction = shellHeight
    val narrowSeatPitchLimit = 68.dp
    val seatVerticalInset = 4.dp
    val seatFitInset = 5.dp
    val shellPad = 4.dp
    val seatCrossAxisPad = 4.dp
    val narrowSeatPitch = 62.dp
    val minimumOuterMargin = 6.dp
    val preferredOuterMargin = 18.dp
    val iconSize = 24.dp
    val labelSize = 10.sp
    val labelHeight = 14.sp
    val iconLabelGap = 2.dp
    val seatPaintOutset = 1.dp
    val actionGap = shellHeight * (13f / 103f)
    const val pressScaleLimit = 1.06f

    fun shellShape(bounds: Rect, layoutSize: Size): Shape = CompactNavigationGeometry.shellShape(bounds, layoutSize)

    fun restLensHeight(shellHeight: Dp): Dp = shellHeight * .84f - seatPaintOutset * 2

    fun seatPitch(availablePx: Int, count: Int, density: Density, minimum: Dp = narrowSeatPitch): Dp = with(density) {
        (availablePx / count.coerceAtLeast(1)).coerceIn(minimum.roundToPx(),
            maxOf(minimum, targetSeatPitch()).roundToPx()).toDp()
    }

    data class MeasuredLayout(val minimumPitch: Dp, val shellHeight: Dp)

    fun measuredLayout(labelSizes: List<IntSize>, density: Density): MeasuredLayout = with(density) {
        val inset = ceil(2.dp.toPx() + 1f).toInt()
        val width = maxOf(iconSize.roundToPx(), labelSizes.maxOfOrNull { it.width } ?: 0)
        val stack = iconSize.roundToPx() + iconLabelGap.roundToPx() + (labelSizes.maxOfOrNull { it.height } ?: 0)
        val requiredPitch = maxOf(iconSize.roundToPx(), labelSizes.maxOfOrNull { it.width } ?: 0) + inset * 2
        val requiredHeight = stack + inset * 2 + seatCrossAxisPad.roundToPx() * 2
        return@with MeasuredLayout(
            if (requiredPitch > narrowSeatPitch.roundToPx()) requiredPitch.toDp() else narrowSeatPitch,
            if (requiredHeight > shellHeight.roundToPx()) requiredHeight.toDp() else shellHeight,
        )
    }

    fun labelStyle(base: TextStyle): TextStyle = base.copy(
        fontSize = base.fontSize * (labelSize.value / ClassyType.caption.fontSize.value),
        lineHeight = base.lineHeight * (labelHeight.value / ClassyType.caption.lineHeight.value),
        letterSpacing = 0.sp,
    )

    fun targetSeatPitch(): Dp = shellHeight * 1.42f

    fun fixedSeatFits(pitch: Dp, labelSizes: List<IntSize>, density: Density, actualShellHeight: Dp = shellHeight): Boolean = with(density) {
        if (labelSizes.isEmpty()) return@with false
        val width = pitch.roundToPx()
        val height = actualShellHeight.roundToPx() - seatCrossAxisPad.roundToPx() * 2
        val icon = iconSize.roundToPx()
        val gap = iconLabelGap.roundToPx()
        val inset = 2.dp.toPx() + 1f
        val stack = icon + gap + labelSizes.maxOf { it.height }
        val stackTop = ((height - stack) / 2f).roundToInt()
        fun span(value: Int) = value + (width - value) % 2
        width >= icon && labelSizes.all { it.width <= width } &&
            maxOf(span(icon), labelSizes.maxOf { span(it.width) }) + inset * 2 <= width &&
            stackTop >= inset && stackTop + stack <= height - inset
    }

    fun lens(pitch: Dp, labelSizes: List<IntSize>, density: Density, actualShellHeight: Dp = shellHeight): ClassyTabBarLayout.FloatingLens? = with(density) {
        if (labelSizes.isEmpty()) return@with null
        val shellPx = actualShellHeight.roundToPx()
        val seatPx = pitch.roundToPx()
        val seatHeightPx = shellPx - seatCrossAxisPad.roundToPx() * 2
        val iconPx = iconSize.roundToPx()
        val gapPx = iconLabelGap.roundToPx()
        val labelHeightPx = labelSizes.maxOf { it.height }
        if (iconPx + gapPx + labelHeightPx > seatHeightPx || labelSizes.any { it.width > seatPx }) return@with null
        fun centeredSpan(width: Int) = (width + (seatPx - width) % 2).toFloat()
        val inkSpan = maxOf(centeredSpan(iconPx), labelSizes.maxOf { centeredSpan(it.width) })
        val edgeInset = 2.dp.toPx()
        val neighbourGuard = .5.dp.toPx() + .5f
        val maximumWidth = floor((seatPx - inkSpan / 2f - neighbourGuard) * 2f / pressScaleLimit).toInt()
        val minimumWidth = maxOf(ceil(inkSpan + edgeInset * 2f).toInt(), (pitch - 2.dp).roundToPx())
        val minimumHeight = (actualShellHeight * .84f).roundToPx()
        for (height in minimumHeight..shellPx) {
            for (width in minimumWidth..maximumWidth) {
                val shift = ClassyTabBarLayout.floatingPixelInkShift(width, height, seatPx, seatHeightPx,
                    iconPx, labelSizes, gapPx, 0f, 0f, edgeInset) ?: continue
                return@with ClassyTabBarLayout.FloatingLens(
                    (width.toDp() - seatPaintOutset * 2).value,
                    (height.toDp() - seatPaintOutset * 2).value,
                    shift.toDp().value,
                )
            }
        }
        null
    }
}
