package com.imsx3d.classy.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.CourseCompletion
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.imsx3d.classy.data.StudioCommitGate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object WidgetBoundaryScheduler {
    private const val TAG = "WidgetBoundaryScheduler"
    private const val RC = WidgetRefreshPlan.REQUEST_CODE

    internal fun nextBoundaryMin(endMins: List<Int>, nowMin: Int): Int? =
        endMins.filter { it > nowMin }.minOrNull()

    internal fun rowEndMins(courses: List<CourseEntity>, timeJson: String?): List<Int> =
        courses.mapNotNull { CourseCompletion.endTime(it, timeJson)?.let { t -> t.hour * 60 + t.minute } }

    internal fun nextRefreshAt(ends: List<LocalTime>, now: LocalDateTime): LocalDateTime {
        val date = now.toLocalDate()
        return WidgetRefreshPlan.nextBoundary(ends.map { WidgetRefreshOccurrence(null, date.atTime(it)) }, now)
    }

    private val updates = Mutex()
    suspend fun armNext(context: Context) = StudioCommitGate.read { armInsideGate(context) }
    private suspend fun armInsideGate(context: Context) = updates.withLock {
        try {
            val awm = AppWidgetManager.getInstance(context)
            val widgets = ALL_WIDGET_VARIANTS.flatMap { variant ->
                awm.getAppWidgetIds(ComponentName(context, variant.receiverClass)).asList()
            }
            val am = context.getSystemService(AlarmManager::class.java)
            val pending = buildPendingIntent(context)
            cancelLegacy(context)
            if (widgets.isEmpty()) {
                cancel(context)
                return@withLock
            }
            val snapshot = LocalDateTime.now()
            val date = snapshot.toLocalDate()
            val occurrences = widgets.flatMap { id ->
                val source = WidgetWeekDataLoader.resolve(id, snapshot) ?: return@flatMap emptyList()
                // Date arrows only repaint the widget. Keep today's boundaries armed even
                // while a Today widget is showing another date, so returning needs no re-arm.
                source.coursesOn(date).mapNotNull { course ->
                    CourseCompletion.collapseAt(course, date, source.table.timeJson)
                        ?.let { end ->
                            // All three desktop variants show the end time during class without a minute ticker.
                            val start = widgetLesson(course, date, source.table.timeJson)?.start
                            WidgetRefreshOccurrence(start?.let(date::atTime), end, showStart = true)
                        }
                }
            }
            if (!WidgetUpdater.hasWidgets(context)) {
                WidgetUpdater.reconcileBindings(context)
                return@withLock
            }
            val now = LocalDateTime.now()
            val next = WidgetRefreshPlan.nextAlarmAt(occurrences, snapshot, now) {
                try {
                    context.sendBroadcast(Intent(context, WidgetBoundaryReceiver::class.java))
                } catch (e: RuntimeException) {
                    Log.w(TAG, "Catch-up failed, keeping the next boundary", e)
                }
            }
            val progress = if (date == now.toLocalDate()) WidgetRefreshPlan.nextProgress(occurrences, now) else null
            val triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
            cancelProgress(context)
            if (progress != null) {
                val at = progress.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val progressPending = buildPendingIntent(context, WidgetRefreshPlan.PROGRESS_REQUEST_CODE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                    am.set(AlarmManager.RTC, at, progressPending)
                } else {
                    am.setExact(AlarmManager.RTC, at, progressPending)
                }
            }
            Log.d(TAG, "next refresh=$next widgets=${widgets.size}")
            Log.d(TAG, "progress refresh=$progress interactive=${context.getSystemService(PowerManager::class.java).isInteractive}")
        } catch (e: Exception) {
            Log.e(TAG, "armNext failed", e)
        }
    }

    @Synchronized
    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(buildPendingIntent(context))
        cancelProgress(context)
        cancelLegacy(context)
    }

    @Synchronized
    fun cancelProgress(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(
            buildPendingIntent(context, WidgetRefreshPlan.PROGRESS_REQUEST_CODE))
    }

    private fun cancelLegacy(context: Context) {
        PendingIntent.getBroadcast(context, 7601, Intent(context, WidgetBoundaryReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let {
            context.getSystemService(AlarmManager::class.java).cancel(it)
            it.cancel()
        }
    }

    private fun buildPendingIntent(context: Context, requestCode: Int = RC): PendingIntent =
        PendingIntent.getBroadcast(
            context, requestCode, Intent(context, WidgetBoundaryReceiver::class.java)
                .setAction(if (requestCode == WidgetRefreshPlan.PROGRESS_REQUEST_CODE) PROGRESS_ACTION else null),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    internal const val PROGRESS_ACTION = "com.imsx3d.classy.widget.PROGRESS_REFRESH"
}

class WidgetBoundaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeout(9_000) {
                    if (intent.action == WidgetBoundaryScheduler.PROGRESS_ACTION &&
                        !context.getSystemService(PowerManager::class.java).isInteractive) {
                        WidgetBoundaryScheduler.armNext(context.applicationContext)
                    } else {
                        WidgetUpdater.notifyDataChanged(context.applicationContext)
                    }
                }
            } catch (e: Exception) {
                Log.w("WidgetBoundaryReceiver", "Widget refresh failed", e)
            } finally {
                pending.finish()
            }
        }
    }
}
