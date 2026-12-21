package com.imsx3d.classy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyHeaderIconButton
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.LocalHasCustomTheme
import com.imsx3d.classy.ui.theme.SelectionStyle
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.theme.primaryActionColors
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields

@Composable
internal fun DateCalendarYearAction(choosingYear: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        Box(Modifier.heightIn(min = ClassyLayout.minimumTouchTarget)
            .noRippleClickable(feedbackShape = ClassyShapes.capsule, onClick = onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.CenterStart) {
            Text(stringResource(if (choosingYear) R.string.date_picker_back_to_calendar else R.string.date_picker_choose_year),
                style = ClassyType.callout, color = ClassyTheme.colors.contentSecondary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClassyDateCalendar(picker: DatePickerState, selectedDate: LocalDate?, today: LocalDate,
    cellHeight: Dp, choosingYear: Boolean, onYearChosen: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val month = YearMonth.from(Instant.ofEpochMilli(picker.displayedMonthMillis).atOffset(ZoneOffset.UTC))
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val offset = (month.atDay(1).dayOfWeek.value - firstDay.value + 7) % 7
    val monthFormat = remember(locale) {
        DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale)
    }
    val fullDate = remember(locale) {
        DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMMEEEEd"), locale)
    }
    val summaryDate = remember(locale) {
        DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMd"), locale)
    }
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false } }
    val colors = ClassyTheme.colors
    val customAction = if (LocalHasCustomTheme.current) primaryActionColors() else null
    val selectionColors = remember(colors.elevated, colors.contentPrimary, customAction) {
        dateCalendarSelectionColors(colors.elevated, colors.contentPrimary, customAction)
    }
    val shape = ClassyShapes.capsule
    val direction = LocalLayoutDirection.current
    val lineHeight = with(LocalDensity.current) { ClassyType.callout.lineHeight.toDp() }
    val rowHeight = maxOf(cellHeight, lineHeight + 12.dp)
    val dayHeight = rowHeight.coerceAtLeast(40.dp)
    val range = picker.yearRange
    val previousEnabled = month != YearMonth.of(range.first, 1)
    val nextEnabled = month != YearMonth.of(range.last, 12)
    fun showMonth(newMonth: YearMonth) {
        if (newMonth.year in range) picker.displayedMonthMillis = newMonth.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    }

    BoxWithConstraints(Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(horizontal = 12.dp)) {
        val markSize = minOf(maxWidth / 7 - 4.dp, dayHeight - 4.dp, 40.dp).coerceAtLeast(0.dp)
        val markTop = (dayHeight - markSize) / 2
        Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(month.format(monthFormat), Modifier.weight(1f).padding(start = 8.dp, end = 8.dp).semantics { heading() },
                style = ClassyType.title, color = colors.contentPrimary)
            if (!choosingYear) {
                ClassyHeaderIconButton(Icons.Outlined.ChevronLeft, stringResource(R.string.semester_previous_month),
                    enabled = previousEnabled, onClick = { showMonth(month.minusMonths(1)) })
                ClassyHeaderIconButton(Icons.Outlined.ChevronRight, stringResource(R.string.semester_next_month),
                    enabled = nextEnabled, onClick = { showMonth(month.plusMonths(1)) })
            }
        }
        if (selectedDate != null && (choosingYear || YearMonth.from(selectedDate) != month)) {
            val summary = if (selectedDate == today) datePickerTodayLabel(today, selectedDate)
                else stringResource(R.string.date_picker_selected, selectedDate.format(summaryDate))
            Text(summary,
                Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
                style = ClassyType.footnote, color = colors.contentSecondary)
        }
        if (choosingYear) {
            LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.height(rowHeight * 5),
                state = rememberLazyGridState(initialFirstVisibleItemIndex = (month.year - range.first) / 3 * 3)) {
                items(range.toList(), key = { it }) { year ->
                    Box(Modifier.height(rowHeight).noRippleClickable(feedbackShape = SelectionStyle.Shape, feedbackInset = 3.dp) {
                        showMonth(month.withYear(year))
                        onYearChosen()
                    }.semantics { selected = year == month.year; role = Role.RadioButton }, contentAlignment = Alignment.Center) {
                        Text(numbers.format(year), style = ClassyType.callout,
                            fontWeight = if (year == month.year) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        } else Column(Modifier.pointerInput(month, range, direction) {
            var distance = 0f
            detectHorizontalDragGestures(onDragStart = { distance = 0f }, onDragEnd = {
                val travel = if (direction == LayoutDirection.Ltr) distance else -distance
                if (travel < -32.dp.toPx()) showMonth(month.plusMonths(1))
                if (travel > 32.dp.toPx()) showMonth(month.minusMonths(1))
            }) { change, delta -> change.consume(); distance += delta }
        }) {
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val day = firstDay.plus(column.toLong())
                    Text(day.getDisplayName(TextStyle.NARROW, locale), Modifier.weight(1f).semantics {
                        contentDescription = day.getDisplayName(TextStyle.FULL, locale)
                    }, textAlign = TextAlign.Center, style = ClassyType.footnote, color = colors.contentSecondary)
                }
            }
            repeat((offset + month.lengthOfMonth() + 6) / 7) { week ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { column ->
                        val day = week * 7 + column - offset + 1
                        val cell = Modifier.weight(1f).height(dayHeight)
                        if (day !in 1..month.lengthOfMonth()) Spacer(cell)
                        else {
                            val date = month.atDay(day)
                            val chosen = date == selectedDate
                            val dateText = date.format(fullDate)
                            val description = if (date == today) stringResource(R.string.date_picker_today, dateText) else dateText
                            Box(cell.noRippleClickable(feedbackShape = shape, feedbackHeight = markSize,
                                    feedbackWidth = markSize, feedbackTop = markTop,
                                    feedbackInk = if (chosen) selectionColors.digit else colors.contentPrimary) {
                                    picker.selectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
                                }.semantics {
                                    contentDescription = description
                                    selected = chosen
                                    role = Role.RadioButton
                                }, contentAlignment = Alignment.Center) {
                                if (chosen) Box(Modifier.size(markSize).background(selectionColors.disk, shape)
                                    .testTag("date-calendar-selected"))
                                Text(numbers.format(day), style = ClassyType.callout,
                                    color = if (chosen) selectionColors.digit else colors.contentPrimary)
                                if (date == today && !chosen) DateUnderline(colors.contentSecondary,
                                    Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).testTag("date-calendar-today"))
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

