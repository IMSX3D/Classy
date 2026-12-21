package com.imsx3d.classy.widget

internal object WidgetBindingCore {
    const val KEY_PREFIX: String = "app_widget_"

    const val PREFS_NAME: String = "widget_bindings"

    fun key(widgetId: Int): String = "$KEY_PREFIX$widgetId"

    fun parseAll(raw: Map<String, Long>): Map<Int, Long> =
        raw.mapNotNull { (k, v) ->
            val id = k.removePrefix(KEY_PREFIX).toIntOrNull()
            if (id != null) id to v else null
        }.toMap()

    fun read(raw: Map<String, Long>, widgetId: Int): Long? = raw[key(widgetId)]

    fun write(raw: MutableMap<String, Long>, widgetId: Int, tableId: Long) {
        raw[key(widgetId)] = tableId
    }

    fun delete(raw: MutableMap<String, Long>, widgetId: Int) {
        raw.remove(key(widgetId))
    }

    fun <T> resolveBoundTableId(boundTableId: Long?, loadTable: (Long) -> T?): T? =
        boundTableId?.let(loadTable)
}
