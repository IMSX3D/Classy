package com.imsx3d.classy.ui.screen.today

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.component.courseDetailAnchor
import com.imsx3d.classy.ui.component.settingsCard
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.*
import com.nevoit.glasense.core.component.Text
import com.nevoit.glasense.theme.GlasenseTheme
import java.time.LocalDateTime
import java.time.LocalTime

internal val TodayTextInset = 16.dp
private val AgendaClockGap = 16.dp
private fun agendaClockWidth(fontScale: Float) = 72.dp * fontScale
private fun agendaHasClockColumn(innerWidth: Dp, fontScale: Float) = innerWidth >= 196.dp * fontScale

@Composable private fun todayAgendaCardColor() = LocalDefaultUiPalette.current?.surfaces?.card ?: ClassyTheme.colors.card

@Composable internal fun TodayCompactRow(course: CourseEntity, timeJson: String?, groupRows: List<CourseEntity>, onClick: () -> Unit) {
    TodayComposition("row-${course.id}")
    val colors = ClassyTheme.colors
    val appearance = AppPrefs.getCourseAppearance(LocalContext.current)
    val accent = if (appearance.colorless) colors.contentSecondary else
        CourseColorUtil.pickAccentComposeWithGroupRows(course, groupRows, GlasenseTheme.darkTheme,
            colors.contentSecondary, slot = LocalCourseColorSlots.current[CourseColorUtil.colorSeed(course)])
    val indicator = if (appearance.colorless) null else CourseColorUtil.softenedIndicator(accent, todayAgendaCardColor())
    val time = ScheduleMoment.lesson(course, timeJson.orEmpty())?.start
    TodayAgendaLine(course, time, Modifier.heightIn(min = 48.dp).courseDetailAnchor(course.id)
        .noRippleClickable(onClick = onClick).semantics(mergeDescendants = true) { role = Role.Button }
        .testTag("today-row-${course.id}"), indicator, reserveIndicator = true, surface = todayAgendaCardColor())
}

@Composable internal fun TodayAgendaLine(course: CourseEntity, time: LocalTime?, modifier: Modifier = Modifier,
    indicator: Color? = null, reserveIndicator: Boolean = false, surface: Color? = null) {
    val colors = ClassyTheme.colors
    val page = LocalDefaultUiPalette.current?.surfaces?.base ?: colors.page
    val carrier = (surface ?: page).compositeOver(page)
    val primaryInk = CourseColorUtil.textColorOn(carrier, GlasenseTheme.darkTheme, colors.contentPrimary)
    val secondaryInk = CourseColorUtil.textColorOn(carrier, GlasenseTheme.darkTheme, colors.contentSecondary)
    val fontScale = LocalDensity.current.fontScale
    val timeText = time?.let { todayClockAtom(todayTime(it)) }
    BoxWithConstraints(Modifier.fillMaxWidth().then(modifier)
        .padding(horizontal = TodayTextInset, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
        val columns = agendaHasClockColumn(maxWidth, fontScale)
        val clock: @Composable (Modifier) -> Unit = { modifier ->
            if (timeText != null) Text(timeText, modifier = modifier.testTag("today-agenda-clock-${course.id}"),
                softWrap = false, style = ClassyType.calloutEmphasized.copy(fontFeatureSettings = "tnum"),
                color = secondaryInk)
        }
        val details: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier) {
                Text(course.courseName, style = ClassyType.headline, color = primaryInk)
                if (course.room.isNotBlank()) Text(course.room, style = ClassyType.footnote, color = secondaryInk)
            }
        }
        val marker: @Composable () -> Unit = {
            Box(Modifier.width(AgendaClockGap).padding(top = 8.5.dp)) {
                if (indicator != null) Box(Modifier.size(5.dp)
                    .background(indicator, CircleShape).testTag("today-agenda-indicator-${course.id}"))
            }
        }
        if (columns) {
            Row(Modifier.fillMaxWidth()) {
                if (timeText == null) Spacer(Modifier.width(agendaClockWidth(fontScale)))
                else clock(Modifier.width(agendaClockWidth(fontScale)).alignByBaseline())
                marker()
                details(Modifier.weight(1f).alignBy(FirstBaseline))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                clock(Modifier.fillMaxWidth().padding(start = if (reserveIndicator) AgendaClockGap else 0.dp))
                Row {
                    if (reserveIndicator) marker()
                    details(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable internal fun TodayCompactGroup(courses: List<CourseEntity>, timeJson: String?, onClick: (CourseEntity) -> Unit) {
    TodayCourseGroups(courses, timeJson, null, null, onClick)
}

@Composable internal fun TodayCourseGroups(courses: List<CourseEntity>, timeJson: String?, focus: Long?,
    clock: State<LocalDateTime>?, onClick: (CourseEntity) -> Unit) {
    TodayComposition("groups")
    val ordered = remember(courses, timeJson) { courses.sortedWith(compareBy<CourseEntity> {
        ScheduleMoment.lesson(it, timeJson.orEmpty())?.start }.thenBy { it.id }) }
    val groups = remember(ordered, timeJson) { ConflictLayoutEngine.weekLaneRows(ordered, timeJson) }
    val focusGroup = groups.firstOrNull { row -> row.courses.any { it.id == focus } }
    val colors = ClassyTheme.colors
    val agendaCard = todayAgendaCardColor()
    val fontScale = LocalDensity.current.fontScale
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (focusGroup != null && clock != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (focusGroup.laneCount > 1) TodaySectionLabel(stringResource(R.string.import_conflicts))
                TodayLanes(focusGroup.laneCount) { lane ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        focusGroup.courses.filter { focusGroup.laneOf[it.id] == lane || focusGroup.laneCount == 1 }.forEach { course ->
                            if (course.id == focus) TodayNowCard(course, timeJson, clock, courses.filter { it.groupId == course.groupId }) { onClick(course) }
                            else Column(Modifier.settingsCard(agendaCard, ClassyShapes.lg)) {
                                TodayCompactRow(course, timeJson, courses.filter { it.groupId == course.groupId }) { onClick(course) }
                            }
                        }
                    }
                }
            }
        }
        val rest = groups.filter { it != focusGroup }
        if (rest.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (focus != null) TodaySectionLabel(stringResource(R.string.today_up_next))
                BoxWithConstraints(Modifier.fillMaxWidth().settingsCard(agendaCard, ClassyShapes.lg)) {
                    val columns = agendaHasClockColumn(maxWidth - TodayTextInset * 2, fontScale)
                    Column {
                        rest.forEachIndexed { index, row ->
                            if (index > 0) {
                                val aligned = columns && row.laneCount == 1 && rest[index - 1].laneCount == 1
                                val start = if (aligned) TodayTextInset + agendaClockWidth(fontScale) + AgendaClockGap else TodayTextInset
                                HorizontalDivider(Modifier.padding(start = start, end = TodayTextInset), color = colors.separator)
                            }
                            if (row.laneCount > 1) Box(Modifier.padding(top = 8.dp)) {
                                TodaySectionLabel(stringResource(R.string.import_conflicts))
                            }
                            TodayLanes(row.laneCount) { lane -> Column {
                                row.courses.filter { row.laneOf[it.id] == lane || row.laneCount == 1 }.forEach { course ->
                                    TodayCompactRow(course, timeJson, courses.filter { it.groupId == course.groupId }) { onClick(course) }
                                }
                            } }
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun TodaySectionLabel(label: String) = Text(label,
    modifier = Modifier.padding(horizontal = TodayTextInset).semantics { heading() },
    style = ClassyType.calloutEmphasized, color = ClassyTheme.colors.contentSecondary)

@Composable private fun TodayLanes(count: Int, content: @Composable (Int) -> Unit) {
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if ((maxWidth - 10.dp * (count - 1)) / count < 156.dp * scale) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(count) { content(it) }
        } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(count) { lane -> Box(Modifier.weight(1f)) { content(lane) } }
        }
    }
}
