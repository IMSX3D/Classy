package com.imsx3d.classy.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object WidgetUpdater {

    private const val TAG = "WidgetUpdater"
    private const val WORK_NAME = "sleepy_widget_update"
    private const val MIDNIGHT_WORK_NAME = "sleepy_widget_midnight_update"
    internal const val REPEAT_MINUTES = WidgetRefreshPlan.FALLBACK_MINUTES
    private val observingForeground = AtomicBoolean(false)

    internal fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return remoteViewsReceiverClasses.any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
    }

    private fun observeForeground(context: Context) {
        if (!observingForeground.compareAndSet(false, true)) return
        val app = context.applicationContext
        Handler(Looper.getMainLooper()).post {
            ProcessLifecycleOwner.get().lifecycle.addObserver(LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { notifyDataChanged(app) }
                }
            })
        }
    }

    fun reconcileBindings(context: Context) {
        if (!hasWidgets(context)) {
            WidgetBoundaryScheduler.cancel(context)
            WorkManager.getInstance(context).cancelUniqueWork(MIDNIGHT_WORK_NAME)
        }
    }

    internal val remoteViewsReceiverClasses: List<Class<out AppWidgetProvider>> =
        ALL_WIDGET_VARIANTS.map { it.receiverClass }

    internal fun nextMidnightDelayMillis(now: LocalDateTime): Long {
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
        return Duration.between(now, nextMidnight).toMillis()
    }

    fun schedule(context: Context) {
        observeForeground(context)
        WidgetScreenRefreshObserver.register(context)
        WorkManager.getInstance(context).cancelUniqueWork(MIDNIGHT_WORK_NAME)
        val request = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(
            REPEAT_MINUTES, TimeUnit.MINUTES
        )
            .setConstraints(Constraints.Builder().build())
            .setInitialDelay(3, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    suspend fun notifyDataChanged(context: Context) {
        withContext(Dispatchers.IO) {
            val awm = AppWidgetManager.getInstance(context)

            val remoteViewsReceivers = remoteViewsReceiverClasses
            for (receiver in remoteViewsReceivers) {
                try {
                    val component = ComponentName(context, receiver)
                    val ids = awm.getAppWidgetIds(component)
                    if (ids.isNotEmpty()) {
                        Log.d(TAG, "${receiver.simpleName} ids=${ids.toList()}, broadcasting UPDATE")
                        val intent = Intent("android.appwidget.action.APPWIDGET_UPDATE").apply {
                            this.component = component
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                        }
                        context.sendBroadcast(intent)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "${receiver.simpleName} broadcast failed", e)
                }
            }

            WidgetBoundaryScheduler.armNext(context)
        }
    }
}
