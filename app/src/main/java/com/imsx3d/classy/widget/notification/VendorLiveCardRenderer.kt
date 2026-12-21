package com.imsx3d.classy.widget.notification

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.widget.resolveSchemePublic
import androidx.compose.ui.graphics.toArgb

enum class LiveCardVendor {
    OPPO,
    ONEPLUS,
    REALME,
    XIAOMI,
    VIVO,
    IQOO,
    MEIZU,
    HUAWEI,
    HONOR,
    SAMSUNG,
    GENERIC
}

fun detectLiveCardVendor(manufacturer: String = Build.MANUFACTURER): LiveCardVendor {
    return when (manufacturer.trim().lowercase()) {
        "oppo" -> LiveCardVendor.OPPO
        "oneplus" -> LiveCardVendor.ONEPLUS
        "realme" -> LiveCardVendor.REALME
        "xiaomi", "redmi", "poco" -> LiveCardVendor.XIAOMI
        "vivo" -> LiveCardVendor.VIVO
        "iqoo" -> LiveCardVendor.IQOO
        "meizu" -> LiveCardVendor.MEIZU
        "huawei" -> LiveCardVendor.HUAWEI
        "honor" -> LiveCardVendor.HONOR
        "samsung" -> LiveCardVendor.SAMSUNG
        else -> LiveCardVendor.GENERIC
    }
}

object VendorLiveCardRenderer {
    fun build(
        context: Context,
        state: CourseLiveCardState,
        contentIntent: PendingIntent,
        channelId: String,
        vendor: LiveCardVendor = detectLiveCardVendor()
    ): Notification {
        val primaryText = state.courseName
        val detailText = NotificationCopy.beforeClass(context, state)
        val isSystemDark = (context.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val scheme = resolveSchemePublic(
            context,
            AppPrefs.getThemeKey(context),
            AppPrefs.isDarkMode(context, isSystemDark)
        )
        val accent = androidx.compose.ui.graphics.Color(state.accentArgb ?: scheme.primary.toArgb())
        val courseColor = com.imsx3d.classy.util.CourseColorUtil.softenedIndicator(accent, scheme.surface).toArgb()
        val segmentLengths = beforeClassProgressSegments(state.notifyEpoch, state.classEpoch)
        val style = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(state.progress.coerceIn(0, 100))
            .setProgressSegments(segmentLengths.map { NotificationCompat.ProgressStyle.Segment(it).setColor(courseColor) })
            .addProgressPoint(NotificationCompat.ProgressStyle.Point(100).setColor(courseColor))
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_classy_notification)
            .setColor(courseColor)
            .setContentTitle(primaryText)
            .setContentText(detailText)
            .setStyle(style)
            .setShowWhen(false)
            .setTimeoutAfter((state.classEpoch - state.nowEpoch).coerceAtLeast(1L))
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setRequestPromotedOngoing(true)
            .setSilent(state.updateSequence <= 1 && CourseNotificationDelivery.hasAlerted(context, state))
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(contentIntent)
            .setShortCriticalText(NotificationCopy.capsule(context, state))

        if (Build.VERSION.SDK_INT < 36) when (vendor) {
            LiveCardVendor.XIAOMI -> Unit
            LiveCardVendor.VIVO, LiveCardVendor.IQOO -> addVivoExtras(builder, state, contentIntent, context, primaryText, detailText)
            LiveCardVendor.MEIZU -> addMeizuExtras(builder, state, contentIntent, context, courseColor, primaryText)
            LiveCardVendor.OPPO, LiveCardVendor.ONEPLUS, LiveCardVendor.REALME,
            LiveCardVendor.HUAWEI, LiveCardVendor.HONOR, LiveCardVendor.SAMSUNG,
            LiveCardVendor.GENERIC -> Unit
        }
        return builder.build()
    }

    private fun addVivoExtras(
        builder: NotificationCompat.Builder,
        state: CourseLiveCardState,
        contentIntent: PendingIntent,
        context: Context,
        primaryText: String,
        detailText: String
    ) {
        val extras = Bundle().apply {
            putInt(
                "notification.superx.operation",
                when {
                    !state.isActive -> 2
                    state.updateSequence <= 1 -> 0
                    else -> 1
                }
            )
            putBoolean("notification.superx.showNotify", true)
            putInt("notification.superx.template", 2)
            putString("notification.superx.scene", "METTING")
            putInt("notification.superx.changedRecord", state.updateSequence)
            putParcelable("notification.superx.clickResp", contentIntent)
            putBundle("notification.superx.baseInfos", Bundle().apply {
                putCharSequence("title", primaryText)
                putCharSequence("content", detailText)
                putInt("progressState", if (state.isActive) 0 else 1)
            })
            putBundle("notification.superx.infos", Bundle().apply {
                putInt("progress", state.progress)
                putParcelableArrayList("nodeIcon", arrayListOf(
                    Icon.createWithResource(context, R.drawable.ic_classy_notification),
                    Icon.createWithResource(context, R.drawable.ic_classy_notification)
                ))
            })
            putBundle("notification.superx.shortInfos", Bundle().apply {
                putParcelable("image", Icon.createWithResource(context, R.drawable.ic_classy_notification))
                putParcelable("imageClickResp", contentIntent)
                putCharSequence("describeShort", primaryText)
                putCharSequence("coreInfoShort", NotificationCopy.capsule(context, state))
            })
            putBundle("notification.superx.capsule", Bundle().apply {
                putInt("state", if (state.isActive) 1 else 0)
                putParcelable("icon", Icon.createWithResource(context, R.drawable.ic_classy_notification))
                putString("content", NotificationCopy.capsule(context, state))
            })
        }
        builder.addExtras(extras)
    }

    private fun addMeizuExtras(
        builder: NotificationCompat.Builder,
        state: CourseLiveCardState,
        contentIntent: PendingIntent,
        context: Context,
        themeColor: Int,
        primaryText: String
    ) {
        val isDarkTheme = AppPrefs.isDarkMode(
            context,
            (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        )
        val capsule = Bundle().apply {
            putInt("notification.live.capsuleStatus", 1)
            putInt("notification.live.capsuleType", 5)
            putString("notification.live.capsuleContent", NotificationCopy.capsule(context, state))
            putParcelable("notification.live.capsuleIcon", Icon.createWithResource(context, R.drawable.ic_classy_notification))
            putInt("notification.live.capsuleBgColor", themeColor)
            putInt(
                "notification.live.capsuleContentColor",
                com.imsx3d.classy.util.CourseColorUtil.textColorOn(
                    themeColor, isDarkTheme, 0xFFFFFFFF.toInt()
                )
            )
        }
        builder.addExtras(Bundle().apply {
            putBoolean("is_live", true)
            putInt("notification.live.operation", if (state.updateSequence <= 1) 0 else 1)
            putInt("notification.live.type", 2)
            putBundle("notification.live.capsule", capsule)
        })
    }
}
