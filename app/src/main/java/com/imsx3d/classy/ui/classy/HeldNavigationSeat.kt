package com.imsx3d.classy.ui.classy

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import com.imsx3d.classy.ui.classy.glass.GlassForegroundPolicy
import kotlin.math.abs
import kotlin.math.exp

internal object HeldNavigationSeat {
    const val DarkCoat = .15f
    const val LightCoat = .055f
    private const val LabelContrast = 4.75f
    const val HeldEdgeFraction = .067f
    private const val SettlingEdgeFraction = .10f
    private const val DragLeadFraction = .225f
    private const val DragTrailFraction = .055f

    fun active(debug: Boolean, optIn: Boolean, compactLiquid: Boolean, noLens: Boolean,
        expanded: () -> Boolean, collapsing: () -> Boolean): Boolean =
        debug && optIn && compactLiquid && !noLens && expanded() && !collapsing()

    fun contour(rest: Rect, shell: Rect, press: Float, reduced: Boolean): Rect {
        if (reduced || press <= 0f || rest.isEmpty || shell.isEmpty) return rest
        val height = shell.height
        val heldOutset = height * HeldEdgeFraction
        val sideRoom = minOf(rest.left - shell.left, shell.right - rest.right) + heldOutset * .5f
        val widthGrowth = minOf(height * HeldEdgeFraction, sideRoom.coerceAtLeast(0f))
        val lift = press.coerceIn(0f, 1f)
        return Rect(
            rest.left - widthGrowth * lift,
            rest.top + (shell.top - heldOutset - rest.top) * lift,
            rest.right + widthGrowth * lift,
            rest.bottom + (shell.bottom + heldOutset - rest.bottom) * lift,
        )
    }

    fun dragContour(
        rest: Rect,
        shell: Rect,
        press: Float,
        reduced: Boolean,
        deformation: HeldNavigationMotion,
    ): Rect {
        val base = contour(rest, shell, press, reduced)
        if (reduced || deformation.isIdle || base.isEmpty || shell.isEmpty) return base
        val height = shell.height
        val lead = height * DragLeadFraction
        val trail = height * DragTrailFraction
        val left = lead * deformation.left + trail * deformation.right
        val right = lead * deformation.right + trail * deformation.left
        val squeeze = height * .035f * deformation.compression
        val horizontalEdge = height * HeldEdgeFraction * .5f
        val verticalEdge = height * SettlingEdgeFraction
        return Rect(
            maxOf(shell.left - horizontalEdge, base.left - left + squeeze),
            maxOf(shell.top - verticalEdge, base.top - squeeze),
            minOf(shell.right + horizontalEdge, base.right + right - squeeze),
            minOf(shell.bottom + verticalEdge, base.bottom + squeeze),
        )
    }

    fun coat(press: Float, darkCarrier: Boolean): Float =
        press.coerceIn(0f, 1f) * if (darkCarrier) DarkCoat else LightCoat

    fun paint(idle: Color, press: Float, darkCarrier: Boolean): Color =
        Color.White.copy(alpha = coat(press, darkCarrier)).compositeOver(idle)

    fun selectedInk(idleSeat: Color, darkCarrier: Boolean, preferred: Color? = null): Color {
        val accent = preferred ?: if (darkCarrier) Color(0xFF4BA0F8) else Color(0xFF0362BE)
        val neutral = if (darkCarrier) Color.White else Color.Black
        val held = paint(idleSeat, 1f, darkCarrier)
        fun readable(color: Color): Boolean = GlassForegroundPolicy.contrast(color, idleSeat) >= LabelContrast &&
            GlassForegroundPolicy.contrast(color, held) >= LabelContrast
        if (readable(accent)) return accent
        var low = 0f
        var high = 1f
        repeat(12) {
            val middle = (low + high) / 2f
            if (readable(lerp(accent, neutral, middle))) high = middle else low = middle
        }
        return lerp(accent, neutral, high)
    }
}

internal data class HeldNavigationMotion(
    val left: Float = 0f,
    val right: Float = 0f,
    val compression: Float = 0f,
) {
    val isIdle: Boolean get() = left == 0f && right == 0f && compression == 0f

    fun step(seconds: Float, velocity: Float, releasing: Boolean,
        releaseDistance: Float, remaining: Float, incomingSpeed: Float = 0f,
        releaseSeconds: Float = 0f): HeldNavigationMotion {
        val motion = (velocity / 4f).coerceIn(-1f, 1f)
        val amplitude = ((releaseDistance - .05f) / .28f).coerceIn(0f, 1f)
        val approach = (remaining / .15f).coerceIn(0f, 1f)
        val arrival = if (releasing) {
            val carry = (incomingSpeed / 4f).coerceIn(0f, 1f) * .82f * exp(-releaseSeconds * 12f)
            (1f - approach) * maxOf(amplitude * abs(motion), carry)
        } else 0f
        val glide = if (releasing) .7f * approach else 1f
        fun damp(current: Float, target: Float, response: Float): Float {
            val next = target + (current - target) * exp(-seconds * response)
            return if (abs(next) < .001f) 0f else next
        }
        return HeldNavigationMotion(
            damp(left, (-motion).coerceAtLeast(0f) * glide, if (motion < 0f) 26f else 15f),
            damp(right, motion.coerceAtLeast(0f) * glide, if (motion > 0f) 26f else 15f),
            damp(compression, arrival, if (arrival > compression) 31f else 19f),
        )
    }
}

internal data class HeldNavigationRelease(val distance: Float, val incomingSpeed: Float) {
    companion object {
        fun incomingSpeed(visibleVelocity: Float, trackedVelocity: Float, lastMoveAgeMillis: Long): Float {
            val contactWeight = (1f - lastMoveAgeMillis / 64f).coerceIn(0f, 1f)
            return maxOf(abs(visibleVelocity), abs(trackedVelocity) * contactWeight).coerceAtMost(4f)
        }
    }
}

@Composable
internal fun Modifier.heldNavigationInk(
    parent: () -> LayoutCoordinates?,
    contour: () -> Rect,
    selected: Color,
    record: ((LayoutCoordinates) -> Unit)? = null,
    inkTransform: (() -> HeldNavigationInkTransform?)? = null,
    contactFit: (() -> HeldNavigationInkFit?)? = null,
    contactPress: () -> Float = { 0f },
    photoSurface: HeldNavigationPhotoSurface? = null,
    label: Boolean = false,
    pointerDown: () -> Boolean = { false },
): Modifier {
    val coordinates = remember { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
    val contactEffect = remember(contactFit != null, selected) {
        if (contactFit == null || Build.VERSION.SDK_INT < 33) null
        else runCatching { LiquidNavigationInkEffect(selected) }.getOrNull()
    }
    return onGloballyPositioned {
        coordinates.value = it
        record?.invoke(it)
    }.drawWithCache {
        val paint = Paint()
        val bounds = Rect(Offset.Zero, size)
        val gutterPixels = LiquidNavigationInk.gutter.roundToPx()
        val gutter = Offset(gutterPixels.toFloat(), gutterPixels.toFloat())
        val band = LiquidNavigationInk.band.toPx() * LiquidNavigationInk.RuntimeBandScale
        val layerSize = IntSize(size.width.toInt() + gutterPixels * 2, size.height.toInt() + gutterPixels * 2)
        val contactLayer = if (contactEffect != null && !bounds.isEmpty &&
            layerSize.width.toLong() * layerSize.height <= LiquidNavigationInk.MaxLayerPixels
        ) obtainGraphicsLayer().apply {
            record(size = layerSize) capture@ { translate(gutter.x, gutter.y) { this@capture.drawContent() } }
        } else null
        val surfaceTileX = layerSize.width + 2
        val surfaceLayerSize = IntSize(surfaceTileX + layerSize.width, layerSize.height)
        val sampledInkLayer = if (photoSurface != null && contactLayer != null &&
            surfaceLayerSize.width.toLong() * surfaceLayerSize.height <= LiquidNavigationInk.MaxLayerPixels
        ) obtainGraphicsLayer() else null
        onDrawWithContent {
            val space = parent()
            val child = coordinates.value
            val seat = contour()
            if (space?.isAttached != true || child?.isAttached != true || seat.isEmpty) {
                drawContent()
                return@onDrawWithContent
            }
            val local = seat.translate(-space.localPositionOf(child, Offset.Zero))
            val press = contactPress().coerceIn(0f, 1f)
            if (Build.VERSION.SDK_INT >= 33 && contactEffect != null && contactLayer != null && press > 0f) {
                val fit = contactFit?.invoke()
                if (fit != null) {
                    val grown = HeldNavigationInkScale.scaled(bounds, fit.anchor, fit.scale * press + 1f - press)
                        .inflate(fit.bend * fit.scale * press)
                    if (local.overlaps(grown) && bounds.inflate(gutter.x).contains(grown.topLeft) &&
                        bounds.inflate(gutter.x).contains(grown.bottomRight)
                    ) {
                        val surfaceCoordinates = photoSurface?.coordinates
                        val opticalSurface = photoSurface?.layer
                        val inkLayer = if (pointerDown() && sampledInkLayer != null && opticalSurface != null &&
                            surfaceCoordinates?.isAttached == true
                        ) {
                            val origin = surfaceCoordinates.localPositionOf(child, Offset.Zero)
                            contactLayer.renderEffect = null
                            sampledInkLayer.record(size = surfaceLayerSize) {
                                drawLayer(contactLayer)
                                clipRect(left = surfaceTileX.toFloat()) {
                                    translate(surfaceTileX + gutter.x - origin.x, gutter.y - origin.y) {
                                        drawLayer(opticalSurface)
                                    }
                                }
                            }
                            sampledInkLayer.renderEffect = contactEffect.effect(local, fit, gutter, band, press,
                                surfaceTileX.toFloat(), layerSize.width.toFloat(), label)
                            sampledInkLayer
                        } else {
                            contactLayer.renderEffect = contactEffect.effect(local, fit, gutter, band, press)
                            contactLayer
                        }
                        translate(-gutter.x, -gutter.y) { drawLayer(inkLayer) }
                        return@onDrawWithContent
                    }
                }
            }
            val transform = inkTransform?.invoke()
            val inkBounds = if (transform == null) bounds
                else HeldNavigationInkScale.scaled(bounds, transform.anchor, transform.scale)
            fun drawInk() {
                if (transform == null) drawContent()
                else scale(transform.scale, transform.scale, transform.anchor) { this@onDrawWithContent.drawContent() }
            }
            if (!local.overlaps(inkBounds)) {
                drawInk()
                return@onDrawWithContent
            }
            drawIntoCanvas { it.saveLayer(inkBounds, paint) }
            try {
                drawInk()
                drawRoundRect(
                    selected, local.topLeft, local.size, CornerRadius(local.minDimension / 2f),
                    blendMode = BlendMode.SrcAtop,
                )
            } finally {
                drawIntoCanvas { it.restore() }
            }
        }
    }
}
