package com.imsx3d.classy.ui.screen.today

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.component.*
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.*
import com.nevoit.glasense.core.component.Text
import com.nevoit.glasense.theme.GlasenseTheme
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal enum class TodayNowKind { Current, Break, Soon, Next }
internal data class TodayNowLabel(val kind: TodayNowKind, val minutes: Int = 0, val time: LocalTime)
internal fun todayClockAtom(time: String): String = time.replace(' ', '\u00A0')
internal fun todayNowLabel(lesson: ScheduleMoment.Lesson, now: LocalTime, timeJson: String?): TodayNowLabel {
    val resume = ScheduleMoment.breakResumeAt(lesson.course, timeJson.orEmpty(), now)
    val untilStart = Duration.between(now, lesson.start)
    return when {
        resume != null -> TodayNowLabel(TodayNowKind.Break, time = resume)
        now >= lesson.start && now < lesson.end -> TodayNowLabel(TodayNowKind.Current, ScheduleMoment.minutesRemaining(lesson, now), lesson.end)
        untilStart.seconds in 0..3600 -> TodayNowLabel(TodayNowKind.Soon, ((untilStart.seconds + 59) / 60).toInt().coerceAtLeast(1), lesson.start)
        else -> TodayNowLabel(TodayNowKind.Next, time = lesson.start)
    }
}

@Composable internal fun todayTime(time: LocalTime): String {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val skeleton = if (android.text.format.DateFormat.is24HourFormat(context)) "Hm" else "hm"
    return time.format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}

@Composable internal fun todayFocusTime(time: LocalTime): AnnotatedString {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val clock = todayClockAtom(todayTime(time))
    val period = if (android.text.format.DateFormat.is24HourFormat(context)) ""
        else todayClockAtom(time.format(DateTimeFormatter.ofPattern("a", locale)))
    return buildAnnotatedString {
        append(clock)
        val start = if (period.isNotEmpty()) clock.indexOf(period) else -1
        if (start >= 0 && start == clock.lastIndexOf(period)) {
            addStyle(ClassyType.calloutEmphasized.toSpanStyle(), start, start + period.length)
        }
    }
}

@Composable internal fun TodayNowCard(course: CourseEntity, timeJson: String?, clock: State<LocalDateTime>,
    groupRows: List<CourseEntity>, onClick: () -> Unit) {
    TodayComposition("now-card")
    val appearance = AppPrefs.getCourseAppearance(LocalContext.current)
    val dark = GlasenseTheme.darkTheme
    val palette = LocalDefaultUiPalette.current
    val slot = LocalCourseColorSlots.current[CourseColorUtil.colorSeed(course)]
    val shape = ClassyShapes.lg
    val source = courseCardSource(course, groupRows, appearance, dark, slot)
    val skin = rememberCourseCardSkin(appearance, source, course, dark, false, false, groupRows)
    val indicator = if (appearance == CourseAppearance.BAR) skin.stripe else null
    val ink = if (appearance.colorless && palette != null) palette.text else skin.ink
    val modifier = Modifier.fillMaxWidth().courseDetailAnchor(course.id)
    val carrier = if (appearance.colorless && palette != null) modifier.settingsCard(palette.surfaces.card, shape)
        else modifier.clip(shape).courseCardSurface(skin.copy(gradient = null, topHighlight = null, outline = null),
            shape, drawStripe = false)
    TodayNowText(course, timeJson, clock, ink, indicator, onClick,
        carrier.noRippleClickable(feedbackShape = shape, onClick = onClick).testTag("today-now-${course.id}"))
}

@Composable private fun TodayNowText(course: CourseEntity, timeJson: String?, clock: State<LocalDateTime>,
    ink: Color, indicator: Color?, onClick: () -> Unit, modifier: Modifier) {
    TodayComposition("now-text")
    val lesson = ScheduleMoment.lesson(course, timeJson.orEmpty())
    val label = lesson?.let {
        todayNowLabel(it, minOf(clock.value.toLocalTime(), it.end.minusNanos(1)), timeJson)
    }
    val heading = stringResource(when (label?.kind) {
        TodayNowKind.Current -> R.string.today_now_current
        TodayNowKind.Break -> R.string.today_now_break
        else -> R.string.today_now_next
    })
    val time = label?.let { todayFocusTime(it.time) } ?: AnnotatedString("")
    val clockLabel = when (label?.kind) {
        TodayNowKind.Current -> stringResource(R.string.today_clock_ends)
        TodayNowKind.Break -> stringResource(R.string.today_clock_resumes)
        TodayNowKind.Soon, TodayNowKind.Next -> stringResource(R.string.today_clock_starts)
        null -> ""
    }
    val countdown = when (label?.kind) {
        TodayNowKind.Current -> stringResource(R.string.today_minutes_left, label.minutes)
        TodayNowKind.Soon -> stringResource(R.string.today_minutes_to_start, label.minutes)
        else -> ""
    }
    val next = label?.kind == TodayNowKind.Soon || label?.kind == TodayNowKind.Next
    val secondary = listOf(countdown, course.teacher).filter(String::isNotBlank).joinToString(" · ")
    val description = listOf(heading, clockLabel, time.text, countdown, course.courseName, course.room, course.teacher)
        .filter(String::isNotBlank).joinToString(", ")
    Column(modifier.clearAndSetSemantics {
        contentDescription = description
        role = Role.Button
        onClick { onClick(); true }
    }.padding(horizontal = TodayTextInset, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (indicator != null) Box(Modifier.size(5.dp).background(indicator, CircleShape))
            Text(heading, style = ClassyType.calloutEmphasized, color = ink, modifier = Modifier.weight(1f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(course.courseName, style = ClassyType.emphasizedValue, color = ink)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!next && clockLabel.isNotBlank()) Text(clockLabel, style = ClassyType.callout, color = ink)
                if (time.isNotBlank()) {
                    FlowRow {
                        val style = ClassyType.calloutEmphasized.copy(fontFeatureSettings = "tnum")
                        Text(time, style = style, color = ink, maxLines = 1,
                            modifier = Modifier.testTag("today-focus-clock"))
                        if (next && lesson != null) Text("–" + todayClockAtom(todayTime(lesson.end)), style = style, color = ink)
                    }
                }
                if (course.room.isNotBlank()) Text(course.room, style = ClassyType.callout, color = ink)
            }
            if (secondary.isNotBlank()) Text(secondary, style = ClassyType.callout, color = ink)
        }
    }
}
