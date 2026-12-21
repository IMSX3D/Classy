package com.imsx3d.classy.widget.notification

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.imsx3d.classy.util.AppPrefs

object BeforeClassNotificationPolicy {
    enum class Surface { Banner, LiveCard }

    fun showLiveCardSetting(sdk: Int): Boolean = sdk >= 36

    fun select(sdk: Int, liveEnabled: Boolean, promotionAllowed: Boolean): Surface =
        if (showLiveCardSetting(sdk) && liveEnabled && promotionAllowed) Surface.LiveCard else Surface.Banner

    fun migrateLivePreference(savedLiveEnabled: Boolean?): Boolean = savedLiveEnabled ?: true

    private fun prefs(context: Context) = context.getSharedPreferences("sleepy_prefs", Context.MODE_PRIVATE)
    fun liveEnabled(context: Context): Boolean = prefs(context).let {
        migrateLivePreference(if (it.contains(AppPrefs.KEY_BEFORE_CLASS_FLUID)) it.getBoolean(AppPrefs.KEY_BEFORE_CLASS_FLUID, true) else null)
    }
    fun setLiveEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(AppPrefs.KEY_BEFORE_CLASS_FLUID, enabled).apply()
    }
    fun enabled(context: Context): Boolean = prefs(context).getBoolean(AppPrefs.KEY_BEFORE_CLASS_ENABLED, true)
    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(AppPrefs.KEY_BEFORE_CLASS_ENABLED, enabled).apply()
    }
    fun promotionAllowed(context: Context): Boolean = Build.VERSION.SDK_INT >= 36 &&
        context.getSystemService(NotificationManager::class.java).canPostPromotedNotifications()
    fun surface(context: Context): Surface = select(Build.VERSION.SDK_INT, liveEnabled(context), promotionAllowed(context))

    fun showPromotionWarning(sdk: Int, liveEnabled: Boolean, promotionAllowed: Boolean): Boolean =
        sdk >= 36 && liveEnabled && !promotionAllowed

    fun nextUpdateDelay(nowEpoch: Long, classEpoch: Long): Long =
        minOf(60_000L - Math.floorMod(nowEpoch, 60_000L), (classEpoch - nowEpoch).coerceAtLeast(1L))

    fun notificationId(courseId: Long, classEpoch: Long): Int =
        10_000 + ("$courseId:$classEpoch".hashCode() and 0x3fffffff)
}
