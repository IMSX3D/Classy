package com.imsx3d.classy.widget

import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.TimeTableEntity

object WidgetTableResolver {
    suspend fun resolveCurrentTable(): TimeTableEntity? {
        val repo = SleepyApp.get().repository
        val all = repo.getAllTables()
        val defaultTable = all.firstOrNull { it.isDefault }
        if (defaultTable != null) {
            return defaultTable.hydratedWith(repo.getPeriodTableOrNull(defaultTable.periodTableId))
        }
        var best: TimeTableEntity? = null
        var bestCount = -1
        for (table in all) {
            val count = runCatching { repo.getCourses(table.id).size }.getOrDefault(0)
            if (count > bestCount) {
                best = table
                bestCount = count
            }
        }
        val chosen = best.takeIf { bestCount > 0 } ?: return null
        return chosen.hydratedWith(repo.getPeriodTableOrNull(chosen.periodTableId))
    }

    private suspend fun com.imsx3d.classy.data.repository.ScheduleRepository.getPeriodTableOrNull(
        periodTableId: Long?
    ) = periodTableId?.let { runCatching { getPeriodTable(it) }.getOrNull() }

    suspend fun resolveBoundTable(widgetId: Int): TimeTableEntity? {
        val app = SleepyApp.get()
        val boundId = WidgetBindingStore.get(app, widgetId) ?: return null
        val table = runCatching { app.repository.getTable(boundId) }.getOrNull() ?: return null
        val periodTable = table.periodTableId?.let {
            runCatching { app.repository.getPeriodTable(it) }.getOrNull()
        }
        return table.hydratedWith(periodTable)
    }
}
