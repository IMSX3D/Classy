package com.imsx3d.classy.widget

import android.content.Context
import com.imsx3d.classy.util.AppPrefs

object WidgetCompactWindowStore {

    fun isTodayFirst(context: Context, widgetId: Int): Boolean =
        WidgetCompactWindowCore.resolve(read(context, widgetId), true)

    fun setTodayFirst(context: Context, widgetId: Int, todayFirst: Boolean) {
        synchronized(writeLock) {
            val raw = loadAll(context).toMutableMap()
            WidgetCompactWindowCore.write(raw, widgetId, todayFirst)
            saveAll(context, raw)
        }
    }

    fun remove(context: Context, widgetId: Int) {
        synchronized(writeLock) {
            val raw = loadAll(context).toMutableMap()
            WidgetCompactWindowCore.delete(raw, widgetId)
            saveAll(context, raw)
        }
    }

    private val writeLock = Any()

    private fun read(context: Context, widgetId: Int): Boolean? =
        WidgetCompactWindowCore.read(loadAll(context), widgetId)

    private fun loadAll(context: Context): Map<String, Boolean> {
        val sp = context.getSharedPreferences(WidgetCompactWindowCore.PREFS_NAME, Context.MODE_PRIVATE)
        return sp.all.mapNotNull { (k, v) -> if (v is Boolean) k to v else null }.toMap()
    }

    private fun saveAll(context: Context, data: Map<String, Boolean>) {
        val sp = context.getSharedPreferences(WidgetCompactWindowCore.PREFS_NAME, Context.MODE_PRIVATE)
        val editor = sp.edit().clear()
        data.forEach { (k, v) -> editor.putBoolean(k, v) }
        editor.apply()
    }
}
