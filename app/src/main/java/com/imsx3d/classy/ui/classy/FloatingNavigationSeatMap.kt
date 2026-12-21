package com.imsx3d.classy.ui.classy

internal class FloatingNavigationSeatMap private constructor(
    private val slots: List<Span>,
    pad: Int,
    private val usesRemainder: Boolean,
) {
    internal data class Span(val left: Int, val width: Int) {
        val right: Int get() = left + width
        val center: Float get() = left + width / 2f
    }

    val width = slots.last().right + pad
    private val mirroredSlots = slots.map { Span(width - it.right, it.width) }
    val pitch = if (usesRemainder) (slots[1].center - slots[0].center).toInt() else slots[0].width

    fun logical(index: Int): Span = slots[index]

    fun physical(index: Int, rtl: Boolean): Span = if (rtl) mirroredSlots[index] else logical(index)

    fun coordinate(physical: Float, rtl: Boolean, measuredWidth: Float): Float =
        if (rtl) (if (usesRemainder) width.toFloat() else measuredWidth) - physical else physical

    fun position(coordinate: Float): Float = if (usesRemainder) (coordinate - slots[0].center) / pitch
        else (coordinate - slots[0].left) / pitch - .5f

    fun hit(coordinate: Float): Int = if (usesRemainder) {
        when {
            coordinate < slots[1].left -> 0
            coordinate < slots[2].left -> 1
            else -> 2
        }
    } else ClassyDockPhysics.tapIndex(coordinate, slots[0].left.toFloat(), pitch.toFloat(), slots.size)

    fun draggedSeat(coordinate: Float, position: Float): Int = if (usesRemainder) {
        val touchSeat = hit(coordinate)
        ClassyDockPhysics.nearestCenterTarget(touchSeat, touchSeat, position, slots.size)
    } else ClassyDockPhysics.hoverIndex(position, slots.size)

    fun selectedSeat(position: Float): Int = draggedSeat(slots[0].center + position * pitch, position)

    fun center(position: Float, rtl: Boolean, measuredWidth: Float): Float = if (usesRemainder) {
        coordinate(slots[0].center + position * pitch, rtl, measuredWidth)
    } else if (rtl) measuredWidth - slots[0].left - (position + .5f) * pitch
    else slots[0].left + (position + .5f) * pitch

    companion object {
        fun equal(count: Int, width: Int, pad: Int): FloatingNavigationSeatMap =
            FloatingNavigationSeatMap(List(count) { index -> Span(pad + index * width, width) }, pad, false)

        fun twoPixelRemainder(edgeWidth: Int, pad: Int): FloatingNavigationSeatMap = FloatingNavigationSeatMap(
            listOf(Span(pad, edgeWidth), Span(pad + edgeWidth, edgeWidth + 2), Span(pad + 2 * edgeWidth + 2, edgeWidth)),
            pad, true,
        )
    }
}
