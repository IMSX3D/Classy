package com.imsx3d.classy.util

enum class CompletedGridMode(val key: String) {
    Off("off"), Hide("hide");

    companion object {
        fun fromKey(key: String?): CompletedGridMode = entries.firstOrNull { it.key == key } ?: Off
    }

    fun forCompletion(completed: Boolean): CompletedGridMode = if (completed) this else Off

    fun forOccurrence(course: com.imsx3d.classy.data.entity.CourseEntity, date: java.time.LocalDate,
        timeJson: String?, now: java.time.LocalDateTime): CompletedGridMode =
        forCompletion(CourseCompletion.isCompleted(course, date, timeJson, now))
}
