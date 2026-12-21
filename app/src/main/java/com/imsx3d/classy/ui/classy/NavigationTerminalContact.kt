package com.imsx3d.classy.ui.classy

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlin.math.abs
import kotlin.math.sqrt

internal data class NavigationTerminalContact(
    val seatShoulder: Offset,
    val actionShoulder: Offset,
    val center: Offset,
    val waist: Float,
    val strength: Float,
    val seatTangent: Float,
    val actionTangent: Float,
) {
    fun addTo(path: Path) {
        val seatX = seatShoulder.x
        val actionX = actionShoulder.x
        val seatTop = center.y - seatShoulder.y
        val actionTop = center.y - actionShoulder.y
        val seatSpan = center.x - seatX
        val actionSpan = actionX - center.x
        val seatHandle = seatSpan.coerceIn(
            -(seatShoulder.y - waist) / seatTangent, (seatShoulder.y - waist) / seatTangent,
        ) * .38f
        val actionHandle = actionSpan.coerceIn(
            -(actionShoulder.y - waist) / actionTangent, (actionShoulder.y - waist) / actionTangent,
        ) * .38f
        val seatControl = seatTop + abs(seatHandle) * seatTangent
        val actionControl = actionTop + abs(actionHandle) * actionTangent
        val waistTop = center.y - waist
        val waistBottom = center.y + waist
        path.moveTo(seatX, seatTop)
        path.cubicTo(seatX + seatHandle, seatControl, center.x - seatSpan * .38f, waistTop, center.x, waistTop)
        path.cubicTo(center.x + actionSpan * .38f, waistTop, actionX - actionHandle, actionControl, actionX, actionTop)
        path.lineTo(actionX, center.y + actionShoulder.y)
        path.cubicTo(actionX - actionHandle, 2f * center.y - actionControl, center.x + actionSpan * .38f, waistBottom,
            center.x, waistBottom)
        path.cubicTo(center.x - seatSpan * .38f, waistBottom, seatX + seatHandle, 2f * center.y - seatControl,
            seatX, center.y + seatShoulder.y)
        path.close()
    }

    companion object {
        private fun smooth(value: Float): Float = value.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

        fun prismLift(press: Float): Float = smooth(press)

        fun prismContour(rest: Rect, contour: Rect, shell: Rect, press: Float, hasAction: Boolean,
            rtl: Boolean, constrained: Boolean = false): Rect {
            if (rest.isEmpty || contour.isEmpty || shell.isEmpty || press <= 0f) return contour
            val lift = prismLift(press)
            val distance = if (rtl) rest.left - shell.left else shell.right - rest.right
            val proximity = if (hasAction) smooth((.32f - distance / shell.height) / .16f) else 0f
            val verticalAdjustment = shell.height * (.021f - .032f * proximity) * lift
            val top = contour.top - verticalAdjustment
            val bottom = contour.bottom + verticalAdjustment
            if (proximity == 0f) return Rect(contour.left, top, contour.right, bottom)
            val extension = (distance + shell.height * if (constrained) .115f else .17f) * lift
            val innerShoulder = if (constrained) 0f else shell.height * .018f * lift
            fun mix(from: Float, to: Float) = from + (to - from) * proximity
            val left = if (rtl) mix(contour.left, minOf(contour.left, rest.left - extension))
                else mix(contour.left, rest.left - innerShoulder)
            val right = if (rtl) mix(contour.right, rest.right + innerShoulder)
                else mix(contour.right, maxOf(contour.right, rest.right + extension))
            val axis = rest.center.x + shell.height * (if (rtl) -.051f else .051f) * lift
            val recenter = if (constrained) 0f else (axis - (left + right) * .5f) * proximity * lift
            return Rect(left + recenter, top, right + recenter, bottom)
        }

        fun darkSeatCoat(press: Float): Color {
            val lift = prismLift(press)
            return if (lift <= .75f) Color.Black.copy(alpha = .30f * (1f - lift / .75f))
            else Color.White.copy(alpha = .035f * (lift - .75f) / .25f)
        }

        fun resolve(seat: Rect, shell: Rect, action: Rect, press: Float): NavigationTerminalContact? {
            if (seat.isEmpty || shell.isEmpty || action.isEmpty || press <= 0f) return null
            val direction = if (action.center.x > shell.center.x) 1f else -1f
            val seatEdge = if (direction > 0f) seat.right else seat.left
            val shellEdge = if (direction > 0f) shell.right else shell.left
            val actionEdge = if (direction > 0f) action.left else action.right
            val diameter = minOf(shell.height, action.minDimension)
            val shellGap = (actionEdge - shellEdge) * direction
            val gap = (actionEdge - seatEdge) * direction
            if (shellGap < 0f || gap < -diameter * .10f || abs(seat.center.y - action.center.y) > diameter * .09f) return null
            val strength = smooth((press - .25f) / .75f) * smooth((.28f - gap / diameter) / .11f)
            if (strength < .002f) return null

            val center = Offset((seatEdge + actionEdge) / 2f, (seat.center.y + action.center.y) / 2f)
            val waist = diameter * .22f * sqrt(strength)
            val shoulder = waist * 1.24f
            fun tangentRun(radius: Float, rise: Float): Float = sqrt((radius * radius - rise * rise).coerceAtLeast(0f))
            val yOffset = abs(seat.center.y - action.center.y) / 2f
            val rise = shoulder + yOffset
            val seatRadius = seat.minDimension / 2f
            val actionRadius = action.minDimension / 2f
            val seatRun = tangentRun(seatRadius, rise)
            val actionRun = tangentRun(actionRadius, rise)
            val seatInset = seatRadius - seatRun
            val actionInset = actionRadius - actionRun
            val seatX = if (direction > 0f) minOf(seatEdge - seatInset, center.x - diameter * .025f)
                else maxOf(seatEdge + seatInset, center.x + diameter * .025f)
            val actionX = if (direction > 0f) maxOf(actionEdge + actionInset, center.x + diameter * .025f)
                else minOf(actionEdge - actionInset, center.x - diameter * .025f)
            return NavigationTerminalContact(Offset(seatX, shoulder), Offset(actionX, shoulder), center, waist,
                strength, seatRun / rise, actionRun / rise)
        }
    }
}
