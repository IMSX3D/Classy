package com.imsx3d.classy.ui.classy

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs

internal object HeldNavigationInkScale {
    const val Target = 1.25f
    private const val Clearance = 1f

    fun scale(press: Float, position: Float, index: Int, reduced: Boolean): Float {
        if (reduced || !press.isFinite() || !position.isFinite()) return 1f
        val ownership = (1f - 2f * abs(position - index)).coerceIn(0f, 1f)
        return 1f + (Target - 1f) * press.coerceIn(0f, 1f) * ownership
    }

    fun scaled(bounds: Rect, anchor: Offset, scale: Float): Rect = Rect(
        anchor + (bounds.topLeft - anchor) * scale,
        anchor + (bounds.bottomRight - anchor) * scale,
    )

    fun anchor(icon: Rect, label: Rect, shell: Rect, slotLeft: Float, slotRight: Float): Offset? {
        return fit(icon, label, shell, slotLeft, slotRight, 0f, 0f)?.anchor
    }

    fun fit(
        icon: Rect,
        label: Rect,
        shell: Rect,
        slotLeft: Float,
        slotRight: Float,
        bend: Float,
        band: Float,
        shoulderBend: Float = bend,
    ): HeldNavigationInkFit? {
        if (icon.isEmpty || label.isEmpty || shell.isEmpty || icon.bottom > label.top) return null
        val ink = Rect(minOf(icon.left, label.left), icon.top, maxOf(icon.right, label.right), label.bottom)
        val insetShell = shell.deflate(Clearance)
        if (insetShell.isEmpty) return null
        val anchor = ink.center
        fun fits(bounds: Rect, scale: Float, displacement: Float): Boolean {
            val grown = scaled(bounds, anchor, scale).inflate(displacement * scale)
            return grown.left >= slotLeft + Clearance && grown.right <= slotRight - Clearance &&
                ClassyDockPhysics.capsuleContains(insetShell, grown.topLeft) &&
                ClassyDockPhysics.capsuleContains(insetShell, grown.topRight) &&
                ClassyDockPhysics.capsuleContains(insetShell, grown.bottomLeft) &&
                ClassyDockPhysics.capsuleContains(insetShell, grown.bottomRight)
        }
        fun fitsBoth(scale: Float, displacement: Float = bend) =
            fits(icon, scale, displacement) && fits(label, scale, displacement)
        fun fitted(scale: Float): HeldNavigationInkFit {
            val supportedBend = if (fitsBoth(scale, shoulderBend)) shoulderBend else bend
            return HeldNavigationInkFit(anchor, scale, bend, supportedBend)
        }
        if (band <= 0f) return HeldNavigationInkFit(anchor, Target, 0f).takeIf { fitsBoth(Target) }
        if (!fitsBoth(1f)) return null
        val radius = (ink.bottomRight - anchor).getDistance()
        val stableMaximum = (1f + .25f * band / radius).coerceAtMost(Target)
        if (fitsBoth(stableMaximum)) return fitted(stableMaximum)
        var lower = 1f
        var upper = stableMaximum
        repeat(8) {
            val scale = (lower + upper) / 2f
            if (fitsBoth(scale)) lower = scale else upper = scale
        }
        return fitted(lower)
    }
}

internal data class HeldNavigationInkTransform(val anchor: Offset, val scale: Float)

internal data class HeldNavigationInkFit(val anchor: Offset, val scale: Float, val bend: Float, val shoulderBend: Float = bend)

internal class HeldNavigationInkGeometry {
    private var icon by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())
    private var label by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())

    fun record(isLabel: Boolean, coordinates: LayoutCoordinates) {
        if (isLabel) label = coordinates else icon = coordinates
    }

    fun transform(
        isLabel: Boolean,
        parent: LayoutCoordinates?,
        shell: Rect,
        slotLeft: Float,
        slotRight: Float,
        measuredLabel: IntSize,
        scale: Float,
    ): HeldNavigationInkTransform? {
        if (scale <= 1f) return null
        val fit = lensFit(isLabel, parent, shell, slotLeft, slotRight, measuredLabel, 0f, 0f) ?: return null
        return HeldNavigationInkTransform(fit.anchor, scale)
    }

    fun lensFit(
        isLabel: Boolean,
        parent: LayoutCoordinates?,
        shell: Rect,
        slotLeft: Float,
        slotRight: Float,
        measuredLabel: IntSize,
        bend: Float,
        band: Float,
        shoulderBend: Float = bend,
    ): HeldNavigationInkFit? {
        val space = parent?.takeIf { it.isAttached } ?: return null
        fun bounds(coordinates: LayoutCoordinates?): Rect? {
            if (coordinates?.isAttached != true) return null
            return Rect(space.localPositionOf(coordinates, Offset.Zero),
                Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat()))
        }
        val iconBounds = bounds(icon) ?: return null
        val labelBounds = bounds(label) ?: return null
        if (labelBounds.width < measuredLabel.width || labelBounds.height < measuredLabel.height) return null
        val fit = HeldNavigationInkScale.fit(iconBounds, labelBounds, shell, slotLeft, slotRight, bend, band, shoulderBend) ?: return null
        val origin = if (isLabel) labelBounds.topLeft else iconBounds.topLeft
        return fit.copy(anchor = fit.anchor - origin)
    }
}
