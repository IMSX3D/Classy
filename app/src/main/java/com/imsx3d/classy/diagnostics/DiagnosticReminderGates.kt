package com.imsx3d.classy.diagnostics

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.imsx3d.classy.widget.notification.CourseNotificationScheduler

internal object DiagnosticReminderGates {
    private var previous = emptyMap<String, Boolean>()

    @Synchronized fun observe(context: Context) = runCatching {
        if (!Diagnostics.enabled) return@runCatching
        val manager = context.getSystemService(NotificationManager::class.java)
        val gates = buildMap {
            put("permission", NotificationManagerCompat.from(context).areNotificationsEnabled())
            put("exact_alarm", Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
            for ((kind, id) in listOf("today" to CourseNotificationScheduler.CHANNEL_DAILY,
                "before_class" to CourseNotificationScheduler.CHANNEL_BEFORE_CLASS,
                "live_card" to CourseNotificationScheduler.CHANNEL_FLUID)) {
                manager.getNotificationChannel(id)?.let { put(kind, it.importance != NotificationManager.IMPORTANCE_NONE) }
            }
        }
        for ((kind, allowed) in gates) if (previous[kind] != allowed) {
            Diagnostics.record(DiagnosticEvent.REMINDER,
                DiagnosticField.KIND to if (kind in setOf("permission", "exact_alarm")) "permission" else "channel",
                DiagnosticField.REASON to kind,
                DiagnosticField.RESULT to if (allowed) "enabled" else "disabled")
        }
        previous = gates
    }
}
