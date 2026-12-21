package com.imsx3d.classy.diagnostics

import android.content.Context
import android.opengl.EGL14
import android.opengl.GLES20
import android.os.Build
import kotlinx.serialization.json.*

object DiagnosticEnvironment {
    private val cachedRenderer: String by lazy {
        var result = "unknown"
        Thread({ result = queryRenderer() }, "Classy-renderer-info").apply { start(); join() }
        result
    }
    fun snapshot(context: Context): String = buildJsonObject {
        put("version",com.imsx3d.classy.BuildConfig.VERSION_NAME);put("versionCode",com.imsx3d.classy.BuildConfig.VERSION_CODE)
        put("model",Build.MODEL);put("manufacturer",Build.MANUFACTURER);put("sdk",Build.VERSION.SDK_INT)
        put("android",Build.VERSION.RELEASE);put("vendorBuild",Build.DISPLAY)
        put("language",context.resources.configuration.locales[0].toLanguageTag());put("timeZone",java.util.TimeZone.getDefault().id)
        put("fontScale",context.resources.configuration.fontScale);put("density",context.resources.displayMetrics.densityDpi)
        @Suppress("DEPRECATION") val display=context.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(android.view.Display.DEFAULT_DISPLAY)
        put("refreshRate",display?.refreshRate ?: 0f)
        put("notificationsAllowed",androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled())
        put("overlaysAllowed",android.provider.Settings.canDrawOverlays(context))
        put("exactAlarmsAllowed",Build.VERSION.SDK_INT<31 || context.getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms())
        put("installPackagesAllowed",if(Build.VERSION.SDK_INT>=26) context.packageManager.canRequestPackageInstalls() else false)
        put("notificationPolicyAccess",context.getSystemService(android.app.NotificationManager::class.java).isNotificationPolicyAccessGranted)
        put("powerSave",context.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode)
        put("renderer",cachedRenderer)
        put("weekStart", "MONDAY")
        put("semesterSettings", buildJsonArray {
            runCatching {
                com.imsx3d.classy.data.AppDatabase.get(context).openHelper.readableDatabase
                    .query("SELECT id, startDate, maxWeek FROM time_tables ORDER BY id").use { cursor ->
                        while (cursor.moveToNext()) add(buildJsonObject {
                            put("startDate", cursor.getString(1)); put("totalWeeks", cursor.getInt(2))
                            put("currentWeek", com.imsx3d.classy.util.DateUtils.currentWeek(cursor.getString(1)))
                            put("holidayTransferCount", com.imsx3d.classy.util.AppPrefs.getHolidayTransfers(context,cursor.getLong(0)).size)
                        })
                    }
            }
        })
        android.webkit.WebView.getCurrentWebViewPackage()?.let { put("webViewPackage",it.packageName);put("webViewVersion",it.versionName.orEmpty()) }
    }.toString()

    private fun queryRenderer(): String {
        val display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if(display==EGL14.EGL_NO_DISPLAY) return "unknown"
        var surface=EGL14.EGL_NO_SURFACE
        var context=EGL14.EGL_NO_CONTEXT
        return try {
            if(!EGL14.eglInitialize(display,null,0,null,0)) return "unknown"
            val configs=arrayOfNulls<android.opengl.EGLConfig>(1)
            val count=IntArray(1)
            if(!EGL14.eglChooseConfig(display,intArrayOf(EGL14.EGL_RENDERABLE_TYPE,EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE,EGL14.EGL_PBUFFER_BIT,EGL14.EGL_NONE),0,configs,0,1,count,0) || count[0]==0) return "unknown"
            context=EGL14.eglCreateContext(display,configs[0],EGL14.EGL_NO_CONTEXT,intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE),0)
            surface=EGL14.eglCreatePbufferSurface(display,configs[0],intArrayOf(EGL14.EGL_WIDTH,1,EGL14.EGL_HEIGHT,1,EGL14.EGL_NONE),0)
            if(!EGL14.eglMakeCurrent(display,surface,surface,context)) "unknown"
            else GLES20.glGetString(GLES20.GL_RENDERER)?.take(200) ?: "unknown"
        } catch(_: Exception) { "unknown" }
        finally {
            EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT)
            if(surface!=EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display,surface)
            if(context!=EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display,context)
            EGL14.eglReleaseThread()
        }
    }
}
