package com.imsx3d.classy.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.imsx3d.classy.ui.theme.PrimaryActionColors
import com.imsx3d.classy.ui.theme.TOUCH_FEEDBACK_ALPHA
import com.imsx3d.classy.util.CourseColorUtil.contrastRatio

internal data class DateCalendarSelectionColors(val disk: Color, val digit: Color)

internal fun dateCalendarSelectionColors(
    canvas: Color,
    neutralDisk: Color,
    customAction: PrimaryActionColors?,
): DateCalendarSelectionColors {
    fun passes(disk: Color, digit: Color): Boolean {
        val held = digit.copy(alpha = TOUCH_FEEDBACK_ALPHA).compositeOver(disk)
        return contrastRatio(digit, disk) >= 4.5f && contrastRatio(disk, canvas) >= 3f &&
            contrastRatio(digit, held) >= 4.5f && contrastRatio(held, canvas) >= 3f
    }
    if (customAction != null) {
        val (fill, ink) = customAction
        if (passes(fill, ink)) return DateCalendarSelectionColors(fill, ink)
        if (passes(ink, fill)) return DateCalendarSelectionColors(ink, fill)
    }
    return DateCalendarSelectionColors(neutralDisk, canvas)
}
