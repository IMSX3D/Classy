package com.imsx3d.classy.ui.screen.mine

import com.imsx3d.classy.ui.classy.ClassyShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.DayOfWeek
import java.time.format.TextStyle
import com.imsx3d.classy.ui.classy.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.*
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun SemesterScreen(onBack: () -> Unit, onSelect: (Long) -> Unit,
    courseId: Long? = null, vm: ScheduleViewModel = viewModel(), onSelectWeek: (Int) -> Unit = {},
    onOpenTermSettings: ((Long) -> Unit)? = null, onImport: (() -> Unit)? = null) {
    val state by vm.state.collectAsState()
    val table = state.effectiveCurrentTable
    var query by rememberSaveable { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    val result by key(table, state.courses, state.transfers, state.loading, retry) {
        produceState<Result<List<SemesterCourse>>?>(null) {
            if (!state.loading) value = withContext(Dispatchers.Default) {
                runCatching { if (table == null) emptyList() else SemesterTimetable.project(table, state.courses, state.transfers) }
            }
        }
    }
    val groups = result?.getOrNull().orEmpty()
    val selected = groups.firstOrNull { group -> group.rows.any { it.id == courseId } }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val palette = rememberDefaultUiPalette(forScheduleDisplay = true)
    if (courseId == null && result?.isSuccess == true && table != null) {
        val slots = remember(state.courses) { CourseColorUtil.slotsFor(state.courses) }
        CompositionLocalProvider(LocalCourseColorSlots provides slots, LocalDefaultUiPalette provides palette) {
            SemesterTimetablePage(table, groups, query, { query = it }, onBack, onSelect, onSelectWeek,
                onOpenTermSettings = onOpenTermSettings?.let { action -> { action(table.id) } }, onImport = onImport)
        }
        return
    }
    val inherited = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalDefaultUiPalette provides palette) {
        MaterialTheme(colorScheme = palette?.scheduleDisplayScheme(inherited) ?: inherited) {
            if (selected != null && table != null) {
                CompositionLocalProvider(LocalContentColor provides contentColorFor(MaterialTheme.colorScheme.background)) {
                    key(table.id, selected.id) {
                        SemesterCourseCalendarPage(selected, table.name, locale, state.transfers, onBack)
                    }
                }
                return@MaterialTheme
            }
            ClassyScrollingPage(title = stringResource(R.string.semester_schedule_title),
                onBack = onBack, subtitle = table?.name, containerColor = MaterialTheme.colorScheme.background) {
                when {
                    result == null -> item { SupportingText(stringResource(R.string.loading)) }
                    result?.isFailure == true -> item { SettingsGroupCard {
                        SettingsGroupRow(title = stringResource(R.string.semester_schedule_retry), onClick = { retry++ })
                    } }
                    courseId == null -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SupportingText(stringResource(R.string.semester_schedule_empty))
                            if (onImport != null) com.imsx3d.classy.ui.classy.ClassyButton(
                                stringResource(R.string.semester_import_courses), onClick = onImport)
                        }
                    }
                    else -> item { SupportingText(stringResource(R.string.semester_schedule_missing)) }
                }
            }
        }
    }
}

@Composable
private fun SemesterCourseCalendarPage(
    course: SemesterCourse,
    sourceName: String,
    locale: java.util.Locale,
    transfers: List<HolidayTransferEntry>,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = LocalDefaultUiPalette.current
    Box(
        Modifier.fillMaxSize().background(colors.background).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = ClassyLayout.readingWidth).fillMaxSize()) {
            Box(
                Modifier.fillMaxWidth().height(ClassyU13Metrics.toolbar)
                    .padding(horizontal = ClassyLayout.pagePadding),
                contentAlignment = Alignment.CenterStart,
            ) {
                ClassyNavigationBack(onBack)
            }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(
                    start = ClassyLayout.pagePadding, end = ClassyLayout.pagePadding,
                    top = ClassySpace.groupGap, bottom = ClassyLayout.pagePadding,
                ),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(ClassySpace.titleToContent)) {
                        Column(verticalArrangement = Arrangement.spacedBy(ClassySpace.labelGap)) {
                            ClassyText(course.name, Modifier.semantics { heading() },
                                style = ClassyType.pageTitle, color = palette?.text ?: colors.onSurface)
                            if (sourceName.isNotBlank()) {
                                ClassyText(sourceName, style = ClassyType.callout, color = colors.onSurfaceVariant)
                            }
                        }
                        SemesterCalendar(course, locale, transfers)
                    }
                }
            }
        }
    }
}


@Composable
private fun SemesterCalendar(group: SemesterCourse, locale: java.util.Locale,
    transfers: List<HolidayTransferEntry>) {
    val byDate = remember(group) { group.occurrences.groupBy { it.date } }
    if (byDate.isEmpty()) {
        SupportingText(stringResource(R.string.semester_schedule_empty))
        return
    }
    val dates = remember(byDate) { byDate.keys.sorted() }
    val today = rememberCourseClock().toLocalDate()
    val initial = remember(group.id, dates) { dates.firstOrNull { !it.isBefore(today) } ?: dates.first() }
    var selectedIso by rememberSaveable { mutableStateOf(initial.toString()) }
    var monthIso by rememberSaveable { mutableStateOf(YearMonth.from(initial).toString()) }
    val firstMonth = YearMonth.from(dates.first())
    val lastMonth = YearMonth.from(dates.last())
    val restoredDate = remember(selectedIso) { runCatching { LocalDate.parse(selectedIso) }.getOrNull() }
    val month = remember(monthIso, restoredDate, initial, firstMonth, lastMonth) {
        runCatching { YearMonth.parse(monthIso) }.getOrNull()
            ?.takeIf { it >= firstMonth && it <= lastMonth }
            ?: restoredDate?.let(YearMonth::from)?.takeIf { it >= firstMonth && it <= lastMonth }
            ?: YearMonth.from(initial)
    }
    val selectedDate = restoredDate?.takeIf { YearMonth.from(it) == month }
        ?: dates.firstOrNull { YearMonth.from(it) == month }
        ?: month.atDay(1)
    LaunchedEffect(group.id, dates.first(), dates.last()) {
        if (selectedIso != selectedDate.toString()) selectedIso = selectedDate.toString()
        if (monthIso != month.toString()) monthIso = month.toString()
    }
    val colors = MaterialTheme.colorScheme
    val palette = LocalDefaultUiPalette.current
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
    val monthFormat = remember(locale) {
        DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale)
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsGroupCard {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = month > firstMonth, onClick = {
                    monthIso = month.minusMonths(1).toString()
                    selectedIso = dates.firstOrNull { YearMonth.from(it).toString() == monthIso }?.toString()
                        ?: YearMonth.parse(monthIso).atDay(1).toString()
                }) { Icon(Icons.Outlined.ChevronLeft, stringResource(R.string.semester_previous_month)) }
                Text(month.format(monthFormat), Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium)
                IconButton(enabled = month < lastMonth, onClick = {
                    monthIso = month.plusMonths(1).toString()
                    selectedIso = dates.firstOrNull { YearMonth.from(it).toString() == monthIso }?.toString()
                        ?: YearMonth.parse(monthIso).atDay(1).toString()
                }) { Icon(Icons.Outlined.ChevronRight, stringResource(R.string.semester_next_month)) }
            }
            Row(Modifier.padding(horizontal = 4.dp)) {
                (1..7).forEach { day -> Text(DayOfWeek.of(day).getDisplayName(TextStyle.NARROW, locale),
                    Modifier.weight(1f).padding(vertical = 8.dp), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
            }
            val offset = month.atDay(1).dayOfWeek.value - 1
            val cells = ((offset + month.lengthOfMonth() + 6) / 7) * 7
            (0 until cells).chunked(7).forEach { week ->
                Row(Modifier.padding(horizontal = 4.dp)) {
                    week.forEach { cell ->
                        val day = cell - offset + 1
                        if (day !in 1..month.lengthOfMonth()) {
                            Spacer(Modifier.weight(1f).height(52.dp))
                        } else {
                            val date = month.atDay(day)
                            val hasClass = date in byDate
                            val chosen = date == selectedDate
                            val shape = ClassyShapes.rounded(12.dp)
                            val description = date.format(dateFormat) + ", " + stringResource(
                                if (hasClass) R.string.semester_has_class else R.string.semester_no_class)
                            Column(Modifier.testTag("semester-date-$date").weight(1f).heightIn(min = 52.dp).padding(2.dp).clip(shape)
                                .background(if (chosen) colors.secondaryContainer else if (palette != null)
                                    androidx.compose.ui.graphics.Color.Transparent else colors.surfaceContainer)
                                .noRippleClickable(feedbackShape = shape) { selectedIso = date.toString() }
                                .semantics { contentDescription = description; selected = chosen }
                                .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(day.toString(), style = MaterialTheme.typography.bodyMedium,
                                    color = if (chosen) colors.onSecondaryContainer else colors.onSurface)
                                if (date == today) {
                                    DateUnderline(if (chosen) colors.onSecondaryContainer else colors.onSurface,
                                        Modifier.testTag("semester-calendar-today"))
                                } else Spacer(Modifier.height(2.dp))
                                Box(Modifier.size(4.dp).background(if (hasClass) palette?.timeAccent ?: colors.primary else
                                    androidx.compose.ui.graphics.Color.Transparent, ClassyShapes.rounded(2.dp)))
                            }
                        }
                    }
                }
            }
            SupportingText(stringResource(R.string.semester_calendar_hint), Modifier.padding(12.dp))
        }
        Text(selectedDate.format(dateFormat), style = MaterialTheme.typography.titleSmall)
        val occurrences = byDate[selectedDate].orEmpty()
        if (occurrences.isEmpty()) SupportingText(stringResource(R.string.semester_no_class))
        if (occurrences.isNotEmpty()) {
            SettingsGroupCard {
                occurrences.forEachIndexed { index, occurrence ->
                    if (index > 0) SettingsRowDivider()
                    SettingsGroupRow(title = occurrence.time ?: stringResource(R.string.semester_schedule_time_missing),
                        subtitle = listOf(occurrence.course.room, occurrence.course.teacher)
                            .filter { it.isNotBlank() }.joinToString(" · ").ifEmpty { null })
                }
            }
            transfers.firstOrNull { it.targetDate == selectedDate }?.let { transfer ->
                SupportingText(stringResource(R.string.semester_transferred_from, transfer.sourceDate.format(dateFormat)))
            }
        }
    }
}
