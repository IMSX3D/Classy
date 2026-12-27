package com.imsx3d.classy.widget.notification

data class CourseLiveCardState(
    val courseName: String,
    val room: String,
    val teacher: String,
    val startTime: String,
    val notifyEpoch: Long,
    val classEpoch: Long,
    val nowEpoch: Long,
    val updateSequence: Int = 0,
    val notificationId: Int = CourseNotificationScheduler.NOTIFY_BEFORE_CLASS_BASE,
    val accentArgb: Int? = null,
    val appearanceGeneration: Long = com.imsx3d.classy.data.StudioCommitGate.token(),
    val endEpoch: Long = 0L,
    val postClassDelayMillis: Long = 0L,
) {
    val progress: Int
        get() = progressPercent(notifyEpoch, classEpoch, nowEpoch)

    val isActive: Boolean
        get() = nowEpoch < visibleUntil

    val visibleUntil: Long
        get() = visibleUntilEpoch(classEpoch, endEpoch, postClassDelayMillis)

    val nextTransition: Long
        get() = if (isBeforeClass) classEpoch else visibleUntil

    // A system chronometer cannot stop itself while a retained banner stays visible.
    val useBannerCountdown: Boolean
        get() = isBeforeClass && visibleUntil == classEpoch

    val canAlert: Boolean
        get() = isBeforeClass && updateSequence <= 1

    val isBeforeClass: Boolean
        get() = nowEpoch < classEpoch

    val isPostClass: Boolean
        get() = isActive && !isBeforeClass

    val primaryText: String
        get() = courseName

    val remainingMinutes: Int
        get() = if (isBeforeClass) ((classEpoch - nowEpoch) / 60_000L).coerceAtLeast(1L).toInt() else 0

    val occurrenceKey: String get() = "$notificationId:$classEpoch"

    val detailText: String
        get() = buildList {
            if (startTime.isNotBlank()) add(startTime)
            if (room.isNotBlank()) add(room)
            if (teacher.isNotBlank()) add(teacher)
        }.joinToString("  ·  ")
}

internal fun visibleUntilEpoch(classEpoch: Long, endEpoch: Long, delayMillis: Long): Long {
    if (classEpoch <= 0L || endEpoch <= classEpoch || delayMillis <= 0L) return classEpoch
    val delayed = classEpoch + delayMillis.coerceAtMost(Long.MAX_VALUE - classEpoch)
    return minOf(endEpoch, delayed)
}

internal fun progressPercent(notifyEpoch: Long, classEpoch: Long, nowEpoch: Long): Int {
    val total = (classEpoch - notifyEpoch).coerceAtLeast(1L)
    val elapsed = (nowEpoch - notifyEpoch).coerceIn(0L, total)
    return ((elapsed * 100L) / total).toInt().coerceIn(0, 100)
}
