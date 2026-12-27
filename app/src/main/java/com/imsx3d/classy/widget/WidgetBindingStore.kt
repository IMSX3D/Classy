package com.imsx3d.classy.widget

import android.content.Context

object WidgetBindingStore {
    // Backgrounds are independent of bindings. Following the current table must
    // never reset an instance's background, even when it has no explicit binding.
    private fun backgrounds(context: Context) =
        context.getSharedPreferences("widget_background_transparency", Context.MODE_PRIVATE)

    internal fun transparency(context: Context, widgetId: Int): Int =
        backgrounds(context).getInt(widgetId.toString(), 0).coerceIn(0, 100)

    internal fun setTransparency(context: Context, widgetId: Int, percent: Int) {
        val key = widgetId.toString()
        val editor = backgrounds(context).edit()
        if (percent <= 0) editor.remove(key) else editor.putInt(key, percent.coerceAtMost(100))
        editor.apply()
    }

    fun get(context: Context, widgetId: Int): Long? =
        WidgetBindingCore.read(loadAll(context), widgetId)

    fun put(context: Context, widgetId: Int, tableId: Long) {
        if (get(context, widgetId) != tableId) WidgetReadTime.clear(context, widgetId)
        preferences(context).edit().putLong(WidgetBindingCore.key(widgetId), tableId).apply()
    }

    fun remove(context: Context, widgetId: Int) {
        WidgetReadTime.clear(context, widgetId)
        preferences(context).edit().remove(WidgetBindingCore.key(widgetId)).apply()
    }

    fun getAll(context: Context): Map<Int, Long> =
        WidgetBindingCore.parseAll(loadAll(context))

    private fun preferences(context: Context) =
        context.getSharedPreferences(WidgetBindingCore.PREFS_NAME, Context.MODE_PRIVATE)

    private fun loadAll(context: Context): Map<String, Long> =
        preferences(context).all.mapNotNull { (k, v) -> if (v is Long) k to v else null }.toMap()
}
