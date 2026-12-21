package com.imsx3d.classy.ui.screen.today

import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.component.PaperScene
import com.imsx3d.classy.ui.component.PaperIllustration
import com.imsx3d.classy.util.ScheduleMoment
import com.nevoit.glasense.core.component.Text

@Composable
internal fun TodayDayOff(footer: TodayFooter, compact: Boolean) {
    TodayComposition("status")
    Column(Modifier.fillMaxWidth().testTag("today-footer"), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp)) {
        PaperIllustration(PaperScene.DayOff, if (compact) 104.dp else 184.dp)
        Text(stringResource(if (footer == TodayFooter.Holiday) R.string.today_holiday else R.string.today_free),
            style = if (compact) ClassyType.title else ClassyType.scheduleTitle,
            color = ClassyTheme.colors.contentPrimary, textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() })
    }
}

@Composable
internal fun DayOffDate(title: String, week: String?, modifier: Modifier) {
    val colors = ClassyTheme.colors
    Column(modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, Modifier.testTag("today-date-context").semantics { heading() },
            textAlign = TextAlign.Center, style = ClassyType.title, color = colors.contentPrimary)
        if (week != null) {
            val rule = Modifier.width(24.dp).height(1.dp).background(colors.contentSecondary.copy(alpha = .26f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(rule)
                Text(week, Modifier.weight(1f, fill = false).testTag("today-week-context"),
                    textAlign = TextAlign.Center, style = ClassyType.callout, color = colors.contentSecondary)
                Spacer(rule)
            }
        }
    }
}

@Composable
internal fun DayOffPreview(label: String, lesson: ScheduleMoment.Lesson?) {
    val colors = ClassyTheme.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(label, style = ClassyType.callout, color = colors.contentSecondary, textAlign = TextAlign.Center)
        if (lesson == null) return@Column
        val course = lesson.course
        val time = todayFocusTime(lesson.start)
        val clock: @Composable () -> Unit = {
            Text(time, style = ClassyType.importantTime, color = colors.contentPrimary,
                maxLines = 1, modifier = Modifier.testTag("today-agenda-clock-${course.id}"))
        }
        val details: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(course.courseName, style = ClassyType.title, color = colors.contentPrimary)
                if (course.room.isNotBlank()) Text(course.room, style = ClassyType.body, color = colors.contentSecondary)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 226.dp * LocalDensity.current.fontScale) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    clock()
                    Box(Modifier.weight(1f)) { details() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    clock()
                    details()
                }
            }
        }
    }
}
