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

open class WeekViewWidgetReceiver : AppWidgetProvider() {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    open val variantHint: WidgetVariant = WidgetVariant.REGULAR

    private fun push(context: Context, awm: AppWidgetManager, id: Int) {
        val appearanceToken = com.imsx3d.classy.data.StudioCommitGate.token()
        val gen = WidgetResizeCore.bump(id)
        val variant = variantHint
        val data = loadDataSync(context, id)
        val opts = awm.getAppWidgetOptions(id)
        val (wDp, rawHDp) = RemoteViewsWidgetHelper.computeSizeDp(opts)
        val completedCount = (data.days + data.compactWindow).maxOfOrNull { it.completedCount } ?: 0
        val footerH = if (completedCount > 0) 48 else 0
        val hDp = (rawHDp - footerH).coerceAtLeast(1)
        val scheme = resolveSchemePublic(context, data.themeKey, data.isDark)
        val configure: (android.widget.RemoteViews) -> Unit = { views ->
            if (completedCount > 0) CompletedWidgetCourses.footer(context, views, id, completedCount, scheme)
        }
        val forceScroll = true
        val compactFace = variant == WidgetVariant.SMALL && wDp < 150
        val visibleDays = data.resolvedVisibleDays(context)
        val contentH = if (forceScroll) {
            WidgetBitmapRenderers.weekViewContentHeightDp(context, data, wDp.toFloat())
        } else if (compactFace) {
            WidgetBitmapRenderers.weekViewContentHeightDp(
                context,
                data.copy(days = WidgetBitmapRenderers.compactShownDays(
                    data, visibleDays, LocalDate.now().dayOfWeek.value
                )),
                wDp.toFloat(), maxCoursesPerDay = 5
            )
        } else {
            WidgetBitmapRenderers.weekViewContentHeightDp(
                context, data, wDp.toFloat(), maxCoursesPerDay = 5
            )
        }
        val shownDays = if (visibleDays.isEmpty()) data.days
            else data.days.filter { it.dayOfWeek in visibleDays }.sortedBy { it.dayOfWeek }
        val statusH = if (data.semesterStatus != DateUtils.SemesterStatus.IN_RANGE ||
            data.weekDisplayStatus != com.imsx3d.classy.util.WeekDisplayStatus.NORMAL) 16f else 0f
        val wins = if (!forceScroll && !compactFace && data.hasTable && shownDays.isNotEmpty() &&
            data.days.any { it.courses.isNotEmpty() }
        ) {
            val density = context.resources.displayMetrics.density
            val paint = android.graphics.Paint().apply {
                textSize = 9f * density
                typeface = android.graphics.Typeface.create(
                    android.graphics.Typeface.DEFAULT, android.graphics.Typeface.NORMAL
                )
            }
            val lineH = (paint.fontMetrics.descent - paint.fontMetrics.ascent) / density
            val colW = (wDp - 12f - 4f * (shownDays.size - 1)) / shownDays.size
            val maxTextWidth = (colW - 8f) * density
            val useAlias = com.imsx3d.classy.util.AppPrefs.isWidgetUseAlias(context)
            computeWeekViewWindows(shownDays, hDp.toFloat(), statusH, lineH) { c ->
                WidgetBitmapRenderers.wrapMax2Lines(
                    com.imsx3d.classy.util.CourseDisplayUtil.displayName(c, useAlias),
                    paint, maxTextWidth
                ).size * lineH + 3f
            }
        } else null
        val visibleByCol = wins?.map { w -> w.visible.flatMap { it.row.courses } }
        val footerByCol = wins?.map { w ->
            if (w.footer) context.getString(R.string.widget_footer_more_short, w.hiddenAheadCourses)
            else null
        }
        if (contentH <= hDp || wins != null) {
            RemoteViewsWidgetHelper.renderAndPush(
                context, awm, id, TAG,
                loadData = { data },
                renderBitmap = { d, w, h ->
                    WidgetBitmapRenderers.renderWeekView(
                        context, d, w, (h - footerH).coerceAtLeast(1f), variant,
                        visibleByCol = visibleByCol, footerByCol = footerByCol
                    )
                },
                layoutRes = if (completedCount > 0) R.layout.widget_completed_bitmap else R.layout.widget_bitmap_container,
                configureViews = configure,
                pushGen = gen, appearanceToken = appearanceToken
            )
        } else {
            val shell = WidgetBitmapRenderers.renderWeekView(context, data, wDp.toFloat(), hDp.toFloat(), variant)
            RemoteViewsWidgetHelper.pushScrollable(
                context, awm, id, TAG,
                layoutRes = if (completedCount > 0) R.layout.widget_completed_scroll else R.layout.widget_scroll_weeklist,
                shellBitmap = shell,
                scopeExtra = ScrollStripService.StripFactory.SCOPE_WEEKVIEW,
                configureViews = configure,
                pushGen = gen, appearanceToken = appearanceToken
            )
        }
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
        for (id in appWidgetIds) { CompletedWidgetCourses.remove(context, id); WidgetBindingStore.remove(context, id); WidgetCompactWindowStore.remove(context, id) }
    }

    companion object {
        private const val TAG = "WeekViewRV"

        internal fun computeWeekViewWindows(
            shownDays: List<DayData>,
            hDp: Float,
            statusH: Float,
            lineH: Float,
            heightOf: (com.imsx3d.classy.data.entity.CourseEntity) -> Float
        ): List<FixedWindowCore.WindowResult> = shownDays.map { day ->
            val availH = hDp - 56f - statusH
            val entries = day.courses.map { c ->
                FixedWindowCore.WindowEntry(
                    com.imsx3d.classy.util.ConflictLayoutEngine.WeekLaneRow(
                        listOf(c), mapOf(c.id to 0), 1
                    ),
                    heightOf(c), null, null
                )
            }
            FixedWindowCore.window(
                entries, availH, FixedWindowCore.Mode.HEAD, null,
                gapDp = 0f, footerH = lineH + 3f
            )
        }

        fun loadDataSync(context: Context, appWidgetId: Int): WeekData {
            val today = LocalDate.now()
            val isSystemDark = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val isDark = com.imsx3d.classy.util.AppPrefs.isDarkMode(context, isSystemDark)
            val themeKey = com.imsx3d.classy.util.AppPrefs.getThemeKey(context)
            return try {
                kotlinx.coroutines.runBlocking {
                    val app = com.imsx3d.classy.SleepyApp.get()
                    val repo = app.repository
                    val source = WidgetWeekDataLoader.resolve(appWidgetId)
                    if (source == null) {
                        WeekData(days = emptyList(), hasTable = false, isDark = isDark, themeKey = themeKey)
                    } else {
                        val table = source.table
                        val week = source.display.targetWeek
                        val status = source.display.semesterStatus
                        val days = (1..7).map { dayOfWeek ->
                            val date = source.dateFor(dayOfWeek)
                            val visible = source.coursesOn(date)
                            DayData(date = date, dayOfWeek = dayOfWeek, courses = visible, timeJson = table.timeJson)
                        }
                        val compactWindow = WidgetCompactWindow.build(
                            repo, table.id, table.timeJson, table.startDate, table.maxWeek,
                            today, WidgetCompactWindowStore.isTodayFirst(context, appWidgetId),
                            targetDate = source.display.targetDate.takeIf {
                                source.display.status == com.imsx3d.classy.util.WeekDisplayStatus.NEAREST_BUSY_DAY
                            },
                            displayWeek = source.display.targetWeek.takeIf {
                                source.display.status == com.imsx3d.classy.util.WeekDisplayStatus.NEAREST_BUSY_DAY
                            }
                        )
                        WeekData(days = days, hasTable = true, isDark = isDark, themeKey = themeKey, semesterStatus = status, compactWindow = compactWindow, weekDisplayStatus = source.display.status, colorCourses = source.courses)
                    }
                }
            } catch (_: Throwable) {
                WeekData(days = emptyList(), hasTable = false, isDark = isDark, themeKey = themeKey)
            }.withCompletionPolicy(context, appWidgetId)
        }
    }
}
