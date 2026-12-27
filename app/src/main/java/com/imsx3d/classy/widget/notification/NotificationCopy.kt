package com.imsx3d.classy.widget.notification

object NotificationCopy {
    fun banner(state: CourseLiveCardState): String = timeAndPlace(state.startTime, state.room)

    fun beforeClassPreview(
        context: android.content.Context,
        minutes: Int,
        startTime: String,
        room: String,
        surface: BeforeClassNotificationPolicy.Surface
    ): String = when (surface) {
        BeforeClassNotificationPolicy.Surface.LiveCard -> beforeClass(context, minutes, room)
        BeforeClassNotificationPolicy.Surface.Banner -> timeAndPlace(startTime, room)
    }

    fun beforeClass(context: android.content.Context, state: CourseLiveCardState): String =
        if (state.isBeforeClass) beforeClass(context, state.remainingMinutes, state.room)
        else state.room.trim()

    fun beforeClass(context: android.content.Context, minutes: Int, room: String): String =
        timeAndPlace(notificationLocaleContext(context).getString(com.imsx3d.classy.R.string.notification_starts_in, minutes), room)

    fun capsule(context: android.content.Context, state: CourseLiveCardState): String =
        if (state.isBeforeClass) {
            notificationLocaleContext(context).getString(
                com.imsx3d.classy.R.string.notification_minutes_short,
                state.remainingMinutes
            )
        } else {
            capsuleRoomAfterClass(state)
        }

    internal fun capsuleRoomAfterClass(state: CourseLiveCardState): String = state.room.trim()

    fun timeAndPlace(time: String, room: String): String = listOf(time.trim(), room.trim())
        .filter(String::isNotBlank).joinToString(" · ")
    fun expanded(name: String, time: String, room: String, teacher: String): String =
        listOf(name.trim(), timeAndPlace(time, room), teacher.trim()).filter(String::isNotBlank).joinToString("\n")
    fun firstClass(name: String, time: String, room: String): String =
        listOf(time.trim(), name.trim(), room.trim()).filter(String::isNotBlank).joinToString(" · ")
}

internal fun notificationLocaleContext(context: android.content.Context): android.content.Context {
    val locale = com.imsx3d.classy.util.LocaleHelper.getLocale(com.imsx3d.classy.util.AppPrefs.getLanguage(context))
    val config = android.content.res.Configuration(context.resources.configuration)
    config.setLocales(android.os.LocaleList(locale))
    return context.createConfigurationContext(config)
}
