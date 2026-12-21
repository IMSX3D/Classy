package com.imsx3d.classy.ui.screen.schedule

import android.content.res.Resources
import com.imsx3d.classy.R
import com.imsx3d.classy.util.ScheduleMoment
import java.time.LocalDateTime
import java.time.Duration
import java.time.format.TextStyle
import java.util.Locale

internal data class ScheduleMomentCopy(val primary: ScheduleMoment.Line, val secondary: ScheduleMoment.Line?) {
    val information: String get() = listOfNotNull(primary.information, secondary?.information).joinToString(" · ")
}

internal fun scheduleMomentCopy(moment: ScheduleMoment.Now, now: LocalDateTime, holidayWeek: Boolean,
                               resources: Resources, locale: Locale): ScheduleMomentCopy {
    fun s(id: Int, vararg args: Any) = resources.getString(id, *args)
    fun warm(id: Int): String {
        val choices = resources.getStringArray(id)
        return choices[ScheduleMoment.rotationIndex(now.toLocalDate(), choices.size)]
    }
    fun lesson(item: ScheduleMoment.Lesson, withRoom: String, withoutRoom: String) =
        ScheduleMoment.Line(withRoom, withoutRoom, item.course.courseName, item.course.room)
    val scene = ScheduleMoment.scene(moment, now, holidayWeek)
    var secondary: ScheduleMoment.Line? = null
    val primary = when (scene) {
        ScheduleMoment.Scene.Break -> ScheduleMoment.Line(s(R.string.moment_break, checkNotNull(moment.resumeAt)))
        ScheduleMoment.Scene.Current -> {
            val item = checkNotNull(moment.current)
            val minutes = ScheduleMoment.minutesRemaining(item, now.toLocalTime())
            lesson(item, s(R.string.moment_current_room, minutes), s(R.string.moment_current, minutes))
        }
        ScheduleMoment.Scene.Soon -> {
            val item = checkNotNull(moment.next)
            val minutes = Duration.between(now.toLocalTime(), item.start).toMinutes().coerceAtLeast(1).toInt()
            lesson(item, s(R.string.moment_soon_room, minutes), s(R.string.moment_soon, minutes))
        }
        ScheduleMoment.Scene.Next -> {
            val item = checkNotNull(moment.next)
            lesson(item, s(R.string.moment_next_room, item.start), s(R.string.moment_next, item.start))
        }
        ScheduleMoment.Scene.Tomorrow -> {
            val item = checkNotNull(moment.tomorrow)
            val info = lesson(item, s(R.string.moment_tomorrow_room, item.start), s(R.string.moment_tomorrow, item.start))
            info.copy(warm = info.information + " · " + warm(R.array.moment_night_warmth))
        }
        ScheduleMoment.Scene.Done -> {
            moment.tomorrow?.let { secondary = lesson(it, s(R.string.moment_tomorrow, it.start), s(R.string.moment_tomorrow, it.start)) }
            ScheduleMoment.Line(s(R.string.schedule_now_done), warm = warm(R.array.moment_done_warmth))
        }
        ScheduleMoment.Scene.Free, ScheduleMoment.Scene.Holiday,
        ScheduleMoment.Scene.BeforeTerm, ScheduleMoment.Scene.AfterTerm -> {
            if (moment.upcoming != null && moment.upcomingDate != null) {
                val day = moment.upcomingDate.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                secondary = lesson(moment.upcoming, s(R.string.moment_upcoming, day, moment.upcoming.start),
                    s(R.string.moment_upcoming, day, moment.upcoming.start))
            }
            if (scene == ScheduleMoment.Scene.BeforeTerm) ScheduleMoment.Line(s(R.string.moment_before_term))
            else if (scene == ScheduleMoment.Scene.AfterTerm) ScheduleMoment.Line(s(R.string.moment_after_term))
            else if (scene == ScheduleMoment.Scene.Holiday) ScheduleMoment.Line(s(R.string.moment_holiday), warm = warm(R.array.moment_holiday_warmth))
            else ScheduleMoment.Line(s(R.string.schedule_now_free), warm = warm(R.array.moment_free_warmth))
        }
    }
    return ScheduleMomentCopy(primary, secondary)
}
