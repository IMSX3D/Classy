package com.imsx3d.classy.ui.screen.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.rememberTextMeasurer
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.classy.ClassySheet
import com.imsx3d.classy.ui.classy.ClassyText
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.component.detailPeriodRange
import com.imsx3d.classy.ui.component.localizedScheduleDate
import com.imsx3d.classy.util.CourseDateResolver
import com.imsx3d.classy.util.HolidayTransferEntry
import com.imsx3d.classy.util.ScheduleMoment
import java.time.LocalDate

internal data class ScheduleTimelineDay(val tableId: Long, val date: LocalDate) {
    companion object {
        val Saver = Saver<ScheduleTimelineDay?, LongArray>(
            save = { day -> day?.let { longArrayOf(it.tableId, it.date.toEpochDay()) } },
            restore = { ScheduleTimelineDay(it[0], LocalDate.ofEpochDay(it[1])) },
        )
    }
}

internal data class ScheduleTimelineRow(val course: CourseEntity, val lesson: ScheduleMoment.Lesson?)

internal fun scheduleTimelineRows(date: LocalDate, table: TimeTableEntity, courses: List<CourseEntity>,
    transfers: List<HolidayTransferEntry>): List<ScheduleTimelineRow> =
    CourseDateResolver.coursesOn(date, table.startDate, table.maxWeek, courses.filter { it.tableId == table.id }, transfers)
        .map { ScheduleTimelineRow(it, ScheduleMoment.lesson(it, table.timeJson)) }
        .sortedWith(compareBy<ScheduleTimelineRow> { it.lesson == null }.thenBy { it.lesson?.start }
            .thenBy { it.course.startNode })

internal fun scheduleTimelineSupportingText(time: String, location: String): String =
    listOf(time, location).filter { it.isNotBlank() }.joinToString(" · ")

@Composable
internal fun ScheduleDayTimeline(date: LocalDate, table: TimeTableEntity, courses: List<CourseEntity>,
    transfers: List<HolidayTransferEntry>, holiday: String?, onClosed: () -> Unit) {
    val rows = remember(date, table, courses, transfers) { scheduleTimelineRows(date, table, courses, transfers) }
    ClassySheet.ReadOnly(localizedScheduleDate(date), onClosed) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            holiday?.takeIf { it.isNotBlank() }?.let {
                ClassyText(it, style = ClassyType.callout, color = ClassyTheme.colors.contentSecondary)
            }
            if (rows.isEmpty()) ClassyText(stringResource(R.string.schedule_day_free))
            rows.forEach { row ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ClassyText(row.course.courseName, style = ClassyType.headline)
                    val time = row.lesson?.let { "${it.start}–${it.end}" }
                        ?: row.course.detailPeriodRange()?.let { stringResource(R.string.course_period_detail, it) }.orEmpty()
                    val supportingText = scheduleTimelineSupportingText(time, row.course.room)
                    if (supportingText.isNotEmpty()) {
                        val measurer = rememberTextMeasurer()
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val fits = measurer.measure(supportingText, ClassyType.callout,
                                softWrap = false).size.width <= constraints.maxWidth
                            if (fits || time.isBlank() || row.course.room.isBlank()) {
                                ClassyText(supportingText, style = ClassyType.callout,
                                    color = ClassyTheme.colors.contentSecondary)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ClassyText(time, modifier = Modifier.fillMaxWidth(), style = ClassyType.callout,
                                        color = ClassyTheme.colors.contentSecondary)
                                    ClassyText(row.course.room, modifier = Modifier.fillMaxWidth(), style = ClassyType.callout,
                                        color = ClassyTheme.colors.contentSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
