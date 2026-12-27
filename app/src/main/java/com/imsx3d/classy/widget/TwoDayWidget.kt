package com.imsx3d.classy.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

open class TwoDayWidgetReceiver : AppWidgetProvider() {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    open val variantHint: WidgetVariant = WidgetVariant.REGULAR

    private suspend fun push(context: Context, awm: AppWidgetManager, id: Int) {
        CourseRowPusher.push(context, awm, id, CourseRowWidgetService.CourseRowFactory.SCOPE_TWODAY)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetVendorActions.XIAOMI_UPDATE_ACTION) {
            WidgetVendorActions.dispatchXiaomiUpdate(this, context, intent)
        } else {
            super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, awm: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        ioScope.launch {
            try {
                com.imsx3d.classy.diagnostics.DiagnosticWidgetEvents.updated(context, ids)
                for (id in ids) {
                    try { push(context, awm, id) }
                    catch (e: Throwable) { Log.e(TAG, "render failed $id", e) }
                }
                kotlinx.coroutines.withContext(Dispatchers.IO) { WidgetBoundaryScheduler.armNext(context) }
            } finally { pending.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, awm: AppWidgetManager, id: Int, newOptions: Bundle
    ) {
        val pending = goAsync()
        ioScope.launch {
            try { push(context, awm, id) }
            catch (e: Throwable) { Log.e(TAG, "optionsChanged render failed $id", e) }
            finally { pending.finish() }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val pending = goAsync()
        ioScope.launch {
            try { com.imsx3d.classy.diagnostics.DiagnosticWidgetEvents.deleted(context, appWidgetIds) }
            finally { pending.finish() }
        }
        for (id in appWidgetIds) {
            TwoDayPublication.remove(context, id)
            CompletedWidgetCourses.remove(context, id)
            WidgetBindingStore.remove(context, id)
            WidgetBindingStore.setTransparency(context, id, 0)
        }
        WidgetUpdater.reconcileBindings(context)
    }

    companion object {
        private const val TAG = "TwoDayRV"



        fun loadDataSync(context: Context, appWidgetId: Int): TwoDayData {
            val today = LocalDate.now()
            val tomorrow = today.plusDays(1)
            val isSystemDark = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val isDark = com.imsx3d.classy.util.AppPrefs.isDarkMode(context, isSystemDark)
            val themeKey = com.imsx3d.classy.util.AppPrefs.getThemeKey(context)
            return try {
                runBlocking {
                    val source = WidgetWeekDataLoader.resolve(appWidgetId)
                    if (source == null) {
                        TwoDayData(days = emptyList(), hasTable = false, isDark = isDark, themeKey = themeKey)
                    } else {
                        val table = source.table
                        val dates = listOf(today, tomorrow)
                        val status = HolidayTransferHelper.semesterStatus(context, table, dates.first())
                        val days = dates.map { date ->
                            val dow = date.dayOfWeek.value
                            val courses = source.coursesOn(date)
                            DayData(date = date, dayOfWeek = dow, courses = courses, timeJson = table.timeJson)
                        }
                        TwoDayData(
                            days = days,
                            hasTable = true,
                            isDark = isDark,
                            themeKey = themeKey,
                            colorCourses = source.courses,
                            semesterStatus = status,
                            weekDisplayStatus = source.display.status
                        )
                    }
                }
            } catch (_: Throwable) {
                TwoDayData(days = emptyList(), loadFailed = true, hasTable = false, isDark = isDark, themeKey = themeKey)
            }.withCompletionPolicy(context, appWidgetId)
        }
    }
}
