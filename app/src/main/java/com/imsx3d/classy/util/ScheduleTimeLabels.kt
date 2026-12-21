package com.imsx3d.classy.util

import java.time.LocalTime

enum class PeriodAxisStyle { NumberOnly, NumberFirst, TimeFirst, TimeOnly }
enum class CourseTimeMode { Off, CurrentAndNext, All }
enum class GridDividerMode { None, Sections, Each }

object ScheduleTimeLabels {
    fun centeredAxisTop(rowHeight: Int, textHeight: Int): Int =
        ((rowHeight - textHeight).coerceAtLeast(0)) / 2
    data class Axis(val primary: String, val secondary: String? = null, val end: String? = null,
                    val smallerTime: Boolean = false, val primaryIsTime: Boolean = false)
    fun axis(style: PeriodAxisStyle, number: String, start: String?, end: String?, showEnd: Boolean,
             timeFits: Boolean, smallerTimeFits: Boolean): Axis {
        if (style == PeriodAxisStyle.NumberOnly || start.isNullOrBlank() || end.isNullOrBlank() ||
            (!timeFits && !smallerTimeFits)) return Axis(number)
        val small = !timeFits
        return when(style) {
            PeriodAxisStyle.NumberOnly -> Axis(number)
            PeriodAxisStyle.NumberFirst -> Axis(number,start,end.takeIf { showEnd },small)
            PeriodAxisStyle.TimeFirst -> Axis(start,number,end.takeIf { showEnd },small,true)
            PeriodAxisStyle.TimeOnly -> Axis(start,null,end.takeIf { showEnd },small,true)
        }
    }
    enum class CourseLine { Until, Starts, Range }
    fun courseLine(mode: CourseTimeMode, current: Boolean, next: Boolean, hasTime: Boolean): CourseLine? = when {
        !hasTime || mode == CourseTimeMode.Off -> null
        current -> CourseLine.Until
        next -> CourseLine.Starts
        mode == CourseTimeMode.All -> CourseLine.Range
        else -> null
    }
    fun lineFits(textWidth: Float, availableWidth: Float, textHeight: Float, availableHeight: Float): Boolean =
        textWidth <= availableWidth && textHeight <= availableHeight
    fun divider(mode: GridDividerMode, previousStart: LocalTime?, start: LocalTime?, index: Int): Boolean {
        if(index == 0 || mode == GridDividerMode.None) return false
        if(mode == GridDividerMode.Each) return true
        fun part(t: LocalTime) = when { t.hour < 12 -> 0; t.hour < 18 -> 1; else -> 2 }
        return previousStart != null && start != null && part(previousStart) != part(start)
    }
    fun detail(period: String, start: String?, end: String?): String =
        if(start.isNullOrBlank() || end.isNullOrBlank()) period else "$period · $start–$end"
}
