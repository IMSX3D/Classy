package com.imsx3d.classy.diagnostics

import android.app.ActivityManager
import android.app.Application
import android.os.Build
import com.imsx3d.classy.BuildConfig
import java.io.File

object Diagnostics {
    @Volatile private var store: DiagnosticLogStore? = null
    @Volatile var enabled = true
    @Volatile var page = "main"
    private var app: Application? = null
    private var prior: Thread.UncaughtExceptionHandler? = null

    fun initialize(application: Application) {
        if (store != null) return
        app = application
        store = DiagnosticLogStore(File(application.noBackupFilesDir, "diagnostics/events"))
        prior = Thread.getDefaultUncaughtExceptionHandler()
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: android.app.Activity) {
                page=when(activity.javaClass.simpleName) {
                    "DiagnosticsActivity" -> "diagnostics"
                    "JwImportActivity" -> "import"
                    "MainActivity" -> "main"
                    else -> "other"
                }
            }
            override fun onActivityCreated(activity: android.app.Activity, state: android.os.Bundle?) = Unit
            override fun onActivityStarted(activity: android.app.Activity) = Unit
            override fun onActivityPaused(activity: android.app.Activity) = Unit
            override fun onActivityStopped(activity: android.app.Activity) = Unit
            override fun onActivitySaveInstanceState(activity: android.app.Activity, state: android.os.Bundle) = Unit
            override fun onActivityDestroyed(activity: android.app.Activity) = Unit
        })
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val frames = error.stackTrace.filter { it.className.startsWith("com.imsx3d.classy.") }
                    .take(30).joinToString("\n") { "${it.className}#${it.methodName}:${it.lineNumber}" }
                store?.record(DiagnosticEvent.CRASH, mapOf(DiagnosticField.EXCEPTION to error.javaClass.name,
                    DiagnosticField.STACK to frames, DiagnosticField.PAGE to page), synchronous = true)
                File(application.noBackupFilesDir, "diagnostics/crash-pending").apply { parentFile?.mkdirs(); writeText("1") }
            } catch (_: Throwable) { }
            finally {
                val handler = prior
                if (handler != null) handler.uncaughtException(thread, error)
                else { android.os.Process.killProcess(android.os.Process.myPid()); kotlin.system.exitProcess(10) }
            }
        }
        record(DiagnosticEvent.START, DiagnosticField.VERSION to BuildConfig.VERSION_CODE, DiagnosticField.SDK to Build.VERSION.SDK_INT)
        Thread({ readExitReasons(application) }, "Classy-exit-history").apply { isDaemon = true; start() }
    }

    fun record(event: DiagnosticEvent, vararg values: Pair<DiagnosticField, Any>) {
        if (enabled) runCatching { store?.record(event, values.toMap()) }
    }
    fun checkDatabase() {
        val application=app ?: return
        val valid=runCatching { com.imsx3d.classy.data.AppDatabase.get(application).openHelper.readableDatabase
            .query("PRAGMA quick_check(1)").use { it.moveToFirst() && it.getString(0)=="ok" } }.getOrDefault(false)
        record(DiagnosticEvent.DATA,DiagnosticField.STEP to "integrity",DiagnosticField.RESULT to if(valid) "success" else "failure")
    }
    fun logs(): Map<String, ByteArray> = store?.snapshot().orEmpty()
    fun logSnapshot(): DiagnosticLogSnapshot = store?.readSnapshot() ?: DiagnosticLogSnapshot(emptyMap(), 0)
    fun consumeCrashNotice(): Boolean = synchronized(this) {
        val file = app?.let { File(it.noBackupFilesDir, "diagnostics/crash-pending") } ?: return false
        file.exists() && file.delete()
    }
    private fun readExitReasons(application: Application) {
        if (Build.VERSION.SDK_INT < 30) return
        runCatching {
            val preferences = application.getSharedPreferences("diagnostics_exit", 0)
            val last = preferences.getLong("last", 0)
            val exits = application.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(application.packageName, 0, 8).filter { it.timestamp > last }.sortedBy { it.timestamp }
            exits.forEach { record(DiagnosticEvent.EXIT, DiagnosticField.REASON to it.reason, DiagnosticField.TIME_MS to it.timestamp) }
            exits.lastOrNull()?.let { preferences.edit().putLong("last", it.timestamp).apply() }
        }
    }
}
