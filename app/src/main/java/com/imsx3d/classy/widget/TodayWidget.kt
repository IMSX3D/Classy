package com.imsx3d.classy.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.util.ConflictLayoutEngine
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import com.imsx3d.classy.util.WeekDisplayResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

open class TodayWidgetReceiver : AppWidgetProvider() {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    open val variantHint: WidgetVariant = WidgetVariant.REGULAR

    private suspend fun push(context: Context, awm: AppWidgetManager, id: Int) {
        CourseRowPusher.push(context, awm, id, CourseRowWidgetService.CourseRowFactory.SCOPE_TODAY)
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
            CompletedWidgetCourses.remove(context, id); WidgetBindingStore.remove(context, id)
            WidgetBindingStore.setTransparency(context, id, 0)
            TodayDateNavStore.remove(context, id)
            WidgetResizeCore.remove(id)
        }
        WidgetUpdater.reconcileBindings(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when {
            intent.action == WidgetVendorActions.XIAOMI_UPDATE_ACTION ->
                WidgetVendorActions.dispatchXiaomiUpdate(this, context, intent)
            intent.action in setOf(ACTION_PREV_DAY, ACTION_NEXT_DAY, ACTION_RESET_DAY) ->
                handleNav(context, intent)
            else -> super.onReceive(context, intent)
        }
    }

    private fun handleNav(context: Context, intent: Intent) {
        val action = intent.action
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val pending = goAsync()
        ioScope.launch {
            try {
                when (navDelta(action)) {
                    -1L -> TodayDateNavStore.shift(context, widgetId, LocalDate.now(), -1L)
                    1L -> TodayDateNavStore.shift(context, widgetId, LocalDate.now(), 1L)
                    else -> {
                        if (action == ACTION_RESET_DAY) TodayDateNavStore.remove(context, widgetId)
                    }
                }
                push(context, AppWidgetManager.getInstance(context), widgetId)
            } catch (e: Throwable) {
                Log.e(TAG, "nav failed $widgetId", e)
            } finally { pending.finish() }
        }
    }

    companion object {
        private const val TAG = "TodayWidgetRV"

        const val ACTION_PREV_DAY = "com.imsx3d.classy.widget.TODAY_NAV_PREV"
        const val ACTION_NEXT_DAY = "com.imsx3d.classy.widget.TODAY_NAV_NEXT"
        const val ACTION_RESET_DAY = "com.imsx3d.classy.widget.TODAY_NAV_RESET"

        fun navDelta(action: String?): Long? = when (action) {
            ACTION_PREV_DAY -> -1L
            ACTION_NEXT_DAY -> 1L
            else -> null
        }









        fun loadDataSync(context: Context, appWidgetId: Int): WidgetData {
            val now = LocalDate.now()
            val manualNavigation = TodayDateNavStore.hasNavigation(context, appWidgetId)
            return loadDataForDate(
                context, appWidgetId,
                TodayDateNavStore.target(context, appWidgetId, now), now,
                autoNearestBusyDay = !manualNavigation
            )
        }

        fun loadDataForDate(
            context: Context,
            appWidgetId: Int,
            target: LocalDate,
            today: LocalDate,
            autoNearestBusyDay: Boolean = false
        ): WidgetData {
            val isSystemDark = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val isDark = com.imsx3d.classy.util.AppPrefs.isDarkMode(context, isSystemDark)
            val themeKey = com.imsx3d.classy.util.AppPrefs.getThemeKey(context)
            val themeMode = com.imsx3d.classy.util.AppPrefs.getThemeMode(context)
            Log.d("TodayWidget", "DIAG: isDark=$isDark isSystemDark=$isSystemDark themeMode=$themeMode themeKey=$themeKey")
            return try {
                runBlocking {
                    val source = WidgetWeekDataLoader.resolve(appWidgetId)
                    if (source == null) {
                        WidgetData(date = target, courses = emptyList(), timeJson = TimeTableUtils.DEFAULT_TIME_JSON, hasTable = false, isDark = isDark, themeKey = themeKey, isToday = target == today)
                    } else {
                        val table = source.table
                        val effectiveTarget = if (autoNearestBusyDay &&
                            source.display.status == com.imsx3d.classy.util.WeekDisplayStatus.NEAREST_BUSY_DAY
                        ) source.display.targetDate else target
                        val status = HolidayTransferHelper.semesterStatus(context, table, effectiveTarget)
                        val week = DateUtils.currentWeek(table.startDate, effectiveTarget)
                        val visible = source.coursesOn(effectiveTarget)
                        WidgetData(
                            date = effectiveTarget,
                            courses = visible,
                            timeJson = table.timeJson,
                            hasTable = true,
                            isDark = isDark,
                            themeKey = themeKey,
                            colorCourses = source.courses,
                            semesterStatus = status,
                            isToday = effectiveTarget == today,
                            weekDisplayStatus = WeekDisplayResolver.statusForSelectedWeek(
                                source.display, week
                            )
                        )
                    }
                }
            } catch (_: Throwable) {
                WidgetData(date = target, courses = emptyList(), timeJson = TimeTableUtils.DEFAULT_TIME_JSON, loadFailed = true, hasTable = false, isDark = isDark, themeKey = themeKey, isToday = target == today)
            }.withCompletionPolicy(context, appWidgetId)
        }
    }
}
