package com.imsx3d.classy.util

enum class WeekendVisibility(val key: String) {
    Always("always"), WhenScheduled("when_scheduled"), Hidden("hidden");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: WhenScheduled
    }
}

object WeekendDisplayPolicy {
    fun migrate(legacyDays: String?): Map<Int, WeekendVisibility> {
        val days = legacyDays?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.toSet()
        return (6..7).associateWith { day ->
            when {
                days == null -> WeekendVisibility.WhenScheduled
                day in days -> WeekendVisibility.Always
                else -> WeekendVisibility.Hidden
            }
        }
    }

    fun resolve(weekdays: Set<Int>, modes: Map<Int, WeekendVisibility>, scheduledDays: Set<Int>): Set<Int> =
        weekdays.filter { it in 1..5 }.toSet() + (6..7).filter { day ->
            when (modes[day] ?: WeekendVisibility.WhenScheduled) {
                WeekendVisibility.Always -> true
                WeekendVisibility.WhenScheduled -> day in scheduledDays
                WeekendVisibility.Hidden -> false
            }
        }
}
