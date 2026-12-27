package com.imsx3d.classy.widget

import com.imsx3d.classy.data.entity.TimeTableEntity

internal object WidgetEditCore {

    // Keep the theme's original alpha at zero transparency, including custom themes.
    fun backgroundArgb(surface: Int, transparency: Int): Int {
        val opacity = 100 - transparency.coerceIn(0, 100)
        val alpha = ((surface ushr 24) * opacity + 50) / 100
        return (surface and 0x00ffffff) or (alpha shl 24)
    }

    fun filterAvailableTables(
        all: List<TimeTableEntity>,
        countCourses: (Long) -> Int
    ): List<TimeTableEntity> = all.filter { countCourses(it.id) > 0 }

    fun initialBinding(raw: Map<String, Long>, widgetId: Int): Long? =
        WidgetBindingCore.read(raw, widgetId)

    fun applyBindingChange(
        raw: MutableMap<String, Long>,
        widgetId: Int,
        newTableId: Long?
    ) {
        if (newTableId == null) WidgetBindingCore.delete(raw, widgetId)
        else WidgetBindingCore.write(raw, widgetId, newTableId)
    }

    fun displayBinding(raw: Long?): Long? = raw?.takeIf { it > 0L }
}
