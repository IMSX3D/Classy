package com.imsx3d.classy

import android.app.Application
import android.content.res.Configuration
import android.os.Build
import android.util.Log
import com.imsx3d.classy.data.AppDatabase
import com.imsx3d.classy.data.ScheduleBackgroundStore
import com.imsx3d.classy.data.repository.ScheduleRepository
import com.imsx3d.classy.data.repository.ImportDraftRepository
import com.imsx3d.classy.ui.screen.studio.recoverStudioPhotos
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.HolidayManager
import com.imsx3d.classy.widget.WidgetPreviewRegistrar
import com.imsx3d.classy.widget.WidgetUpdater
import com.imsx3d.classy.widget.notification.CourseNotificationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SleepyApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val repository: ScheduleRepository by lazy { ScheduleRepository(database) }
    val importDraftRepository: ImportDraftRepository by lazy { ImportDraftRepository(database) }
    val notificationScheduler: CourseNotificationScheduler by lazy {
        CourseNotificationScheduler(this)
    }

    internal val studioRecovery = com.imsx3d.classy.ui.screen.studio.StudioRecoveryState()
    val studioRecoveryBlocked: Boolean get() = studioRecovery.blocked
    suspend fun retryStudioRecovery(cancel: Boolean = false) {
        val coordinator = com.imsx3d.classy.ui.screen.studio.StudioCompletionCoordinator(this, repository)
        studioRecovery.resolve { consistent ->
            if (cancel) coordinator.cancelPending(consistent) else coordinator.recover(consistent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        runCatching { ScheduleBackgroundStore.recover(this) }.onFailure { failure ->
            Log.w("SleepyApp", "Background import recovery failed: ${failure.javaClass.simpleName}")
        }
        com.imsx3d.classy.diagnostics.Diagnostics.initialize(this)
        AppPrefs.prepareForUi()
        if (com.imsx3d.classy.util.AppIdentity.hasReleaseUpdates) AppPrefs.updateChannel(this)
        if (com.imsx3d.classy.ui.screen.studio.StudioCompletionJournal(this).exists()) {
            studioRecovery.pending()
            runCatching {
                kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { retryStudioRecovery() }
            }.onFailure { failure ->
                Log.w("SleepyApp", "Appearance recovery requires user action: ${failure.javaClass.simpleName}")
            }
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                getSharedPreferences("sleepy_prefs", android.content.Context.MODE_PRIVATE)
                AppPrefs.installDiagnosticObserver(this@SleepyApp)
                recoverStudioPhotos(this@SleepyApp)
            }
        }
        androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onStart(owner: androidx.lifecycle.LifecycleOwner) {
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        try { notificationScheduler.reschedule() } catch (_: Throwable) {}
                    }
                }
            }
        )
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            WidgetUpdater.notifyDataChanged(this@SleepyApp)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                WidgetPreviewRegistrar.clearLegacyGeneratedPreviews(this@SleepyApp)
            }
        }
        WidgetUpdater.schedule(this@SleepyApp)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try { HolidayManager.preload(this@SleepyApp) } catch (_: Throwable) {}
        }
    }

    private var lastNightMode: Int = -1
    private var lastFontScale: Float = -1f

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val curNight = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val curFontScale = newConfig.fontScale
        if (curNight != lastNightMode || curFontScale != lastFontScale) {
            lastNightMode = curNight
            lastFontScale = curFontScale
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    WidgetUpdater.notifyDataChanged(this@SleepyApp)
                } catch (_: Throwable) {}
            }
        }
    }

    companion object {
        @Volatile
        private var instance: SleepyApp? = null

        fun get(): SleepyApp = instance
            ?: throw IllegalStateException("SleepyApp.onCreate() not called yet")
    }
}
