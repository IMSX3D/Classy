package com.imsx3d.classy.widget

import android.content.Context

object WidgetBindingStore {
    fun get(context: Context, widgetId: Int): Long? =
        WidgetBindingCore.read(loadAll(context), widgetId)

    fun put(context: Context, widgetId: Int, tableId: Long) {
        val data = loadAll(context).toMutableMap()
        if (get(context, widgetId) != tableId) WidgetReadTime.clear(context, widgetId)
        WidgetBindingCore.write(data, widgetId, tableId)
        saveAll(context, data)
    }

    fun remove(context: Context, widgetId: Int) {
        val data = loadAll(context).toMutableMap()
        WidgetReadTime.clear(context, widgetId)
        WidgetBindingCore.delete(data, widgetId)
        saveAll(context, data)
    }

    fun getAll(context: Context): Map<Int, Long> =
        WidgetBindingCore.parseAll(loadAll(context))

    private fun loadAll(context: Context): Map<String, Long> {
        val sp = context.getSharedPreferences(
            WidgetBindingCore.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        return sp.all.mapNotNull { (k, v) -> if (v is Long) k to v else null }.toMap()
    }

    private fun saveAll(context: Context, data: Map<String, Long>) {
        val sp = context.getSharedPreferences(
            WidgetBindingCore.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        val editor = sp.edit().clear()
        data.forEach { (k, v) -> editor.putLong(k, v) }
        editor.apply()
    }
}
