package com.imsx3d.classy.widget

import android.content.Context
import androidx.core.content.edit
import java.time.LocalDate

object TodayDateNavStore {

    private val writeLock = Any()

    fun target(context: Context, widgetId: Int, today: LocalDate): LocalDate {
        val entry = read(context, widgetId)
        val epoch = TodayDateNavCore.resolveTargetEpochDay(entry, today.toEpochDay())
        return LocalDate.ofEpochDay(epoch)
    }

    fun hasNavigation(context: Context, widgetId: Int): Boolean =
        read(context, widgetId) != null

    fun shift(context: Context, widgetId: Int, today: LocalDate, deltaDays: Long) {
        synchronized(writeLock) {
            val entry = read(context, widgetId)
            val newEntry = TodayDateNavCore.shift(entry, today.toEpochDay(), deltaDays)
            val raw = loadAll(context).toMutableMap()
            TodayDateNavCore.write(raw, widgetId, newEntry)
            saveAll(context, raw)
        }
    }

    fun remove(context: Context, widgetId: Int) {
        synchronized(writeLock) {
            val raw = loadAll(context).toMutableMap()
            TodayDateNavCore.delete(raw, widgetId)
            saveAll(context, raw)
        }
    }

    private fun read(context: Context, widgetId: Int): TodayDateNavCore.Entry? =
        TodayDateNavCore.read(loadAll(context), widgetId)

    private fun loadAll(context: Context): Map<String, Long> {
        val sp = context.getSharedPreferences(
            TodayDateNavCore.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        return sp.all.mapNotNull { (k, v) -> if (v is Long) k to v else null }.toMap()
    }

    private fun saveAll(context: Context, data: Map<String, Long>) {
        val sp = context.getSharedPreferences(
            TodayDateNavCore.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        sp.edit {
            clear()
            data.forEach { (k, v) -> putLong(k, v) }
        }
    }
}
