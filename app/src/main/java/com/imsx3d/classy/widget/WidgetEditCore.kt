package com.imsx3d.classy.widget

import com.imsx3d.classy.data.entity.TimeTableEntity

internal object WidgetEditCore {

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
