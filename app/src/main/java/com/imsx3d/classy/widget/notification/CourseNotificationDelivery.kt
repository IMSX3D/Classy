package com.imsx3d.classy.widget.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import com.imsx3d.classy.data.StudioCommitGate
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.imsx3d.classy.MainActivity
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppPrefs

object CourseNotificationDelivery {
    fun contentIntent(context: Context): PendingIntent = PendingIntent.getActivity(context, 0,
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SCHEDULE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun hasAlerted(context: Context, state: CourseLiveCardState): Boolean =
        context.getSharedPreferences("course_notification_delivery", Context.MODE_PRIVATE)
            .getStringSet("alerted", emptySet()).orEmpty().contains(state.occurrenceKey)

    fun markAlerted(context: Context, state: CourseLiveCardState) {
        val prefs = context.getSharedPreferences("course_notification_delivery", Context.MODE_PRIVATE)
        val keys = prefs.getStringSet("alerted", emptySet()).orEmpty() + state.occurrenceKey
        val recent = keys.sortedByDescending { it.substringAfterLast(':').toLongOrNull() ?: 0L }.take(512).toSet()
        prefs.edit().putStringSet("alerted", recent).apply()
    }

    fun allowed(context: Context): Boolean = AppPrefs.isReminderEnabled(context) &&
        BeforeClassNotificationPolicy.enabled(context) &&
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    suspend fun deliver(context: Context, state: CourseLiveCardState) {
        val appearanceToken = state.appearanceGeneration
        if (!allowed(context) || !state.isActive) return
        if (BeforeClassNotificationPolicy.surface(context) == BeforeClassNotificationPolicy.Surface.LiveCard) {
            try {
                FluidCloudService.start(context, Intent(context, FluidCloudService::class.java).apply {
                    putExtra("courseName", state.courseName); putExtra("room", state.room)
                    putExtra("startTime", state.startTime); putExtra("notifyEpoch", state.notifyEpoch)
                    putExtra("classEpoch", state.classEpoch); putExtra("notificationId", state.notificationId)
                    putExtra("endEpoch", state.endEpoch)
                    putExtra("postClassDelayMillis", state.postClassDelayMillis)
                    putExtra("studioAppearanceToken", appearanceToken)
                    state.accentArgb?.let { putExtra("accentArgb", it) }
                })
                return
            } catch (e: RuntimeException) {
                android.util.Log.w("CourseNotification", "Live notification unavailable; using reminder", e)
            }
        }
        postBanner(context, state)
    }

    fun banner(context: Context, state: CourseLiveCardState): Notification {
        val detail = NotificationCopy.banner(state)
        return NotificationCompat.Builder(context, CourseNotificationScheduler.CHANNEL_BEFORE_CLASS)
            .setSmallIcon(R.drawable.ic_classy_notification)
            .setContentTitle(state.courseName)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setWhen(state.classEpoch).setShowWhen(state.useBannerCountdown)
            .setUsesChronometer(state.useBannerCountdown).setChronometerCountDown(state.useBannerCountdown)
            .setTimeoutAfter((state.visibleUntil - state.nowEpoch).coerceAtLeast(1L))
            .setOnlyAlertOnce(true).setSilent(!state.canAlert || hasAlerted(context, state))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentIntent(context)).setAutoCancel(true).build()
    }

    fun postBanner(context: Context, state: CourseLiveCardState) {
        if (!allowed(context) || !state.isActive) return
        val appearanceToken = state.appearanceGeneration
        val notification = banner(context, state)
        StudioCommitGate.publishIfCurrent(appearanceToken) {
            context.getSystemService(NotificationManager::class.java).notify(state.notificationId, notification)
            markAlerted(context, state)
        }
    }
}
