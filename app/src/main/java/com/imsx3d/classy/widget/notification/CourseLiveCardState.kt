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
) {
    val progress: Int
        get() = progressPercent(notifyEpoch, classEpoch, nowEpoch)

    val isActive: Boolean
        get() = nowEpoch < classEpoch

    val primaryText: String
        get() = courseName

    val remainingMinutes: Int
        get() = ((classEpoch - nowEpoch) / 60_000L).coerceAtLeast(1L).toInt()

    val occurrenceKey: String get() = "$notificationId:$classEpoch"

    val detailText: String
        get() = buildList {
            if (startTime.isNotBlank()) add(startTime)
            if (room.isNotBlank()) add(room)
            if (teacher.isNotBlank()) add(teacher)
        }.joinToString("  ·  ")
}

internal fun progressPercent(notifyEpoch: Long, classEpoch: Long, nowEpoch: Long): Int {
    val total = (classEpoch - notifyEpoch).coerceAtLeast(1L)
    val elapsed = (nowEpoch - notifyEpoch).coerceIn(0L, total)
    return ((elapsed * 100L) / total).toInt().coerceIn(0, 100)
}
