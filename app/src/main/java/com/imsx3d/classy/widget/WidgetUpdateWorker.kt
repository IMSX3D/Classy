package com.imsx3d.classy.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class WidgetUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        WidgetUpdater.notifyDataChanged(applicationContext)
        try { com.imsx3d.classy.SleepyApp.get().notificationScheduler.ensureActiveFluidCloud() } catch (_: Throwable) {}
        return Result.success()
    }
}
