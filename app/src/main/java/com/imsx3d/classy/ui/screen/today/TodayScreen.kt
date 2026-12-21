package com.imsx3d.classy.ui.screen.today

import com.imsx3d.classy.ui.screen.schedule.ScheduleOccurrence
import com.imsx3d.classy.ui.screen.schedule.deletion
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.component.*
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.glasenseM3Scheme
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.*
import com.nevoit.glasense.core.component.Text
import com.nevoit.glasense.theme.GlasenseTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal val LocalTodayCompositionObserver = staticCompositionLocalOf<((String) -> Unit)?> { null }
@Composable internal inline fun TodayComposition(section: String) {
    LocalTodayCompositionObserver.current?.let { observer -> SideEffect { observer(section) } }
}

@Composable
fun TodayScreen(onEditCourse: (CourseEntity, Int?) -> Unit = { _, _ -> },
    viewModel: ScheduleViewModel = viewModel(), onGoImport: (() -> Unit)? = null) {
    val state by viewModel.state.collectAsState()
    val table = state.effectiveCurrentTable
    val collapseCompleted = AppPrefs.isCollapseCompleted(LocalContext.current)
    val lessonEnds = remember(collapseCompleted, state.courses, table?.timeJson) {
        if (collapseCompleted) state.courses.mapNotNull { CourseCompletion.endTime(it, table?.timeJson) }.toSet()
        else emptySet()
    }
    val clock = rememberCourseClockState(lessonEnds)
    val today by remember(clock) { derivedStateOf { clock.value.toLocalDate() } }
    val holidays = remember(state.holidaySnapshot, state.transfers) {
        state.holidaySnapshot.courseHolidays(state.transfers)
    }
    val source = CourseDateResolver.teachingDate(today, state.transfers) ?: today
    val week = table?.let { DateUtils.currentWeek(it.startDate, today) } ?: state.currentWeek
    val status = table?.let { DateUtils.semesterStatus(it.startDate, it.maxWeek, source) } ?: DateUtils.SemesterStatus.IN_RANGE
    val makeUpSourceWeek = table?.let { todayMakeUpSourceWeek(it.startDate, today, source) }
    val todayCourses = remember(today, table, state.courses, state.transfers, holidays) {
        if (table == null || today in holidays) emptyList() else CourseDateResolver.coursesOn(today,
            table.startDate, table.maxWeek, state.courses, state.transfers).map { it.normalizeNode(table.timeJson) }
    }
    val tomorrow = today.plusDays(1)
    val tomorrowHoliday = tomorrow in holidays
    val tomorrowCourses = remember(tomorrow, table, state.courses, state.transfers, tomorrowHoliday) {
        if (tomorrowHoliday) emptyList() else table?.let { CourseDateResolver.coursesOn(tomorrow, it.startDate, it.maxWeek,
            state.courses, state.transfers).map { c -> c.normalizeNode(it.timeJson) } }.orEmpty()
    }
    val future = remember(today, table, state.courses, state.transfers, holidays) {
        table?.let { ScheduleMoment.onDate(state.courses, it.startDate, it.maxWeek, state.transfers,
            today.atStartOfDay(), it.timeJson, holidays) }
    }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedDate by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTableId by rememberSaveable { mutableStateOf<Long?>(null) }
    val date = selectedDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val detailCourses = remember(date, selectedTableId, table, state.loading, state.courses, state.transfers, holidays) {
        if (state.loading || date == null || table == null || date in holidays) emptyList()
        else todayDetailCourses(date, selectedTableId, table, state.courses, state.transfers)
    }
    val selected = detailCourses.firstOrNull { it.id == selectedId }
    val detailProgress = remember(selected?.id, date, table, state.courses, state.transfers, state.effectivePeriodTable) {
        if (selected == null || date == null || table == null) null
        else CourseDetailProgress.resolve(selected.id, date, table, state.courses, state.transfers, state.effectivePeriodTable)
    }
    fun clearSelection() {
        selectedId = null
        selectedDate = null
        selectedTableId = null
    }
    LaunchedEffect(selectedId, selected, state.loading) {
        if (selectedId != null && selected == null && !state.loading) clearSelection()
    }
    CourseDetailAnchorProvider {
        val anchors = LocalCourseDetailAnchors.current
        if (state.loading) {
            TodayLoading()
        } else TodayClockContent(today, week, status, todayCourses, table?.timeJson, clock,
            knownHoliday = today in holidays, collapseCompleted = collapseCompleted, tomorrowCourses = tomorrowCourses,
            tomorrowLesson = future?.tomorrow, upcomingDate = future?.upcomingDate,
            termStart = table?.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            hasTable = table != null, onGoImport = onGoImport, upcomingLesson = future?.upcoming,
            makeUpSourceWeek = makeUpSourceWeek, paperActive = selectedId == null,
            onSelectCourse = { c, d ->
                if (selectedId == null) {
                    anchors?.select(c.id)
                    selectedId = c.id
                    selectedDate = d.toString()
                    selectedTableId = c.tableId
                }
            })
        CourseDetailSheet(course = selected.takeIf { LocalMainTabVisible.current },
            date = date,
            progress = detailProgress?.at(clock.value),
            deletion = if (selected == null || date == null) null else
                CourseDateResolver.teachingDate(date, state.transfers)?.let {
                    ScheduleOccurrence(selected.tableId, selected.id, date, it).deletion(state)
                },
            readState = { viewModel.state.value },
            allCourses = if (selectedId == null) todayCourses else detailCourses,
            timeJson = table?.timeJson, onDismiss = ::clearSelection,
            onEdit = { c ->
                val latest = viewModel.state.value
                val current = latest.effectiveCurrentTable
                val teachingDate = date?.let { CourseDateResolver.teachingDate(it, latest.transfers) }
                val occurrenceWeek = if (!latest.loading && date != null && teachingDate != null && current != null &&
                    c.id == selectedId && c.tableId == selectedTableId &&
                    todayDetailCourses(date, selectedTableId, current, latest.courses, latest.transfers).any { it.id == c.id }) {
                    DateUtils.currentWeek(current.startDate, teachingDate)
                } else null
                val original = latest.courses.firstOrNull { it.tableId == c.tableId && it.id == c.id }
                clearSelection()
                if (occurrenceWeek != null && original != null) {
                    onEditCourse(original, occurrenceWeek)
                    true
                } else false
            })
    }
}

internal fun todayDetailCourses(date: LocalDate, selectedTableId: Long?, table: TimeTableEntity,
    courses: List<CourseEntity>, transfers: List<HolidayTransferEntry>): List<CourseEntity> =
    if (selectedTableId != table.id) emptyList()
    else CourseDateResolver.coursesOn(date, table.startDate, table.maxWeek, courses.filter { it.tableId == table.id }, transfers)
        .map { it.normalizeNode(table.timeJson) }

@Composable
internal fun TodayLoading() {
    TodayComposition("loading")
    val colors = GlasenseTheme.colors
    Text(stringResource(R.string.today_loading), style = ClassyType.body,
        color = LocalDefaultUiPalette.current?.secondaryText ?: colors.contentVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp).testTag("today-loading"))
}

internal data class TodayPartition(val focusId: Long?, val completedIds: Set<Long>)
private data class TodayVisibleCourses(val focusId: Long?, val courses: List<CourseEntity>)
internal fun todayPartition(lessons: List<ScheduleMoment.Lesson>, timeJson: String?, time: LocalTime): TodayPartition {
    val moment = ScheduleMoment.forOrderedLessons(lessons, time, timeJson.orEmpty())
    return TodayPartition((moment.current ?: moment.next)?.course?.id,
        lessons.filter { time >= it.end }.mapTo(linkedSetOf()) { it.course.id })
}
internal fun todayHasRoomForColumns(widthDp: Float, heightDp: Float, fontScale: Float) =
    widthDp >= 760f && heightDp >= 420f && fontScale < 1.3f
internal fun todayMakeUpSourceWeek(startDate: String, date: LocalDate, teachingDate: LocalDate): Int? =
    if (DateUtils.mondayOf(date) != DateUtils.mondayOf(teachingDate)) DateUtils.currentWeek(startDate, teachingDate)
    else null

internal enum class TodayFooter { None, NoTable, BeforeTerm, AfterTerm, Holiday, Done, Free }
internal fun todayFooter(hasTable: Boolean, status: DateUtils.SemesterStatus, holiday: Boolean,
    hasCourses: Boolean, hasRemaining: Boolean): TodayFooter = when {
    !hasTable -> TodayFooter.NoTable
    status == DateUtils.SemesterStatus.BEFORE_START -> TodayFooter.BeforeTerm
    status == DateUtils.SemesterStatus.AFTER_END -> TodayFooter.AfterTerm
    holiday -> TodayFooter.Holiday
    hasRemaining -> TodayFooter.None
    hasCourses -> TodayFooter.Done
    else -> TodayFooter.Free
}

internal fun todayShowsUpcomingSummary(footer: TodayFooter, hasDate: Boolean, showsTomorrowRows: Boolean,
    roomy: Boolean): Boolean = hasDate && !showsTomorrowRows && when (footer) {
    TodayFooter.Free, TodayFooter.Holiday, TodayFooter.Done -> true
    TodayFooter.None -> roomy
    else -> false
}

internal data class TodayUpcomingClass(val date: LocalDate, val lesson: ScheduleMoment.Lesson?)

internal fun todayUpcomingClass(today: LocalDate, upcomingDate: LocalDate?, upcomingLesson: ScheduleMoment.Lesson?,
    tomorrowLesson: ScheduleMoment.Lesson?): TodayUpcomingClass? {
    val tomorrow = today.plusDays(1)
    if (upcomingDate != null && upcomingDate > today) {
        return TodayUpcomingClass(upcomingDate, upcomingLesson ?: tomorrowLesson.takeIf { upcomingDate == tomorrow })
    }
    return tomorrowLesson?.let { TodayUpcomingClass(tomorrow, it) }
}

@Suppress("UNUSED_PARAMETER")
@Composable internal fun TodayContent(today: LocalDate, actualWeek: Int, semesterStatus: DateUtils.SemesterStatus,
    todayCourses: List<CourseEntity>, timeJson: String?, now: LocalDateTime,
    holidayGrey: Boolean = false, knownHoliday: Boolean = false,
    collapseCompleted: Boolean = AppPrefs.isCollapseCompleted(LocalContext.current),
    tomorrowLesson: ScheduleMoment.Lesson? = null, tomorrowCourses: List<CourseEntity> = emptyList(),
    upcomingDate: LocalDate? = null, termStart: LocalDate? = null, hasTable: Boolean = true,
    onGoImport: (() -> Unit)? = null, onSelectCourse: (CourseEntity) -> Unit,
    upcomingLesson: ScheduleMoment.Lesson? = null,
) = TodayClockContent(today, actualWeek, semesterStatus, todayCourses, timeJson, rememberUpdatedState(now),
    knownHoliday, collapseCompleted, tomorrowLesson, tomorrowCourses, upcomingDate, termStart,
    hasTable, onGoImport, { c, _ -> onSelectCourse(c) }, upcomingLesson)

@Composable internal fun TodayClockContent(today: LocalDate, actualWeek: Int, semesterStatus: DateUtils.SemesterStatus,
    todayCourses: List<CourseEntity>, timeJson: String?, clock: State<LocalDateTime>, knownHoliday: Boolean = false,
    collapseCompleted: Boolean = AppPrefs.isCollapseCompleted(LocalContext.current),
    tomorrowLesson: ScheduleMoment.Lesson? = null, tomorrowCourses: List<CourseEntity> = emptyList(),
    upcomingDate: LocalDate? = null, termStart: LocalDate? = null, hasTable: Boolean = true,
    onGoImport: (() -> Unit)? = null, onSelectCourse: (CourseEntity, LocalDate) -> Unit,
    upcomingLesson: ScheduleMoment.Lesson? = null, makeUpSourceWeek: Int? = null, paperActive: Boolean = true) {
    TodayComposition("page")
    val lessons = remember(todayCourses, timeJson) {
        ScheduleMoment.orderedLessons(todayCourses, timeJson.orEmpty())
    }
    val partition by remember(lessons, timeJson, clock) {
        derivedStateOf { todayPartition(lessons, timeJson, clock.value.toLocalTime()) }
    }
    val mood by remember(lessons, timeJson, clock) {
        derivedStateOf { ScheduleMoment.forOrderedLessons(lessons, clock.value.toLocalTime(), timeJson.orEmpty()).paperMood() }
    }
    var reveal by rememberSaveable(today.toString()) { mutableStateOf(false) }
    BackHandler(reveal && LocalMainTabVisible.current) { reveal = false }
    val collapseTimes = remember(todayCourses, timeJson, collapseCompleted) {
        if (collapseCompleted) todayCourses.mapNotNull { course ->
            CourseCompletion.endTime(course, timeJson)?.let { end -> course to end }
        } else emptyList()
    }
    val collapsed by remember(collapseTimes, today, clock) {
        derivedStateOf {
            val now = clock.value
            val time = now.toLocalTime()
            if (now.toLocalDate() != today) emptyList()
            else collapseTimes.mapNotNull { (course, end) -> course.takeIf { time >= end } }
        }
    }
    val collapsedIds = remember(collapsed) { collapsed.mapTo(hashSetOf()) { it.id } }
    val completed = remember(todayCourses, partition, collapsedIds) {
        todayCourses.filter { it.id in partition.completedIds && it.id !in collapsedIds }
    }
    val remaining = remember(todayCourses, partition, collapsedIds) {
        todayCourses.filter { it.id !in partition.completedIds && it.id !in collapsedIds }
    }
    val footer = todayFooter(hasTable, semesterStatus, knownHoliday, todayCourses.isNotEmpty(), remaining.isNotEmpty())
    val upcoming = todayUpcomingClass(today, upcomingDate, upcomingLesson, tomorrowLesson)
    val density = LocalDensity.current
    val scroll = rememberLazyListState()
    val tomorrowScroll = rememberLazyListState()
    val tomorrow = today.plusDays(1)
    val bottomPadding = LocalNavExtraBottomPadding.current + 16.dp
    val showNotice = com.imsx3d.classy.diagnostics.diagnosticCrashNoticeVisible()
    val colors = GlasenseTheme.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(com.imsx3d.classy.ui.theme.LocalDefaultUiPalette.current?.surfaces?.base ?: colors.pageBackground),
        contentAlignment = Alignment.TopCenter) {
        val roomy = todayHasRoomForColumns(maxWidth.value, maxHeight.value, density.fontScale)
        val showsTomorrowRows = roomy && hasTable && tomorrowCourses.isNotEmpty()
        val wide = showsTomorrowRows && todayCourses.isNotEmpty()
        val emptyDay = todayCourses.isEmpty() && (footer == TodayFooter.Free || footer == TodayFooter.Holiday)
        val centerStatus = emptyDay || footer == TodayFooter.NoTable || footer == TodayFooter.AfterTerm
        val compactScene = maxHeight - bottomPadding < 460.dp * density.fontScale || showsTomorrowRows
        val showSummary = todayShowsUpcomingSummary(footer, upcoming != null, showsTomorrowRows, roomy)
        val paper = mood.takeIf { remaining.isNotEmpty() && (!compactScene || wide) }
        Column(Modifier.widthIn(max = if (wide) 904.dp else 496.dp).fillMaxSize().padding(horizontal = 16.dp)) {
            if (wide) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    TodayDateHeader(today, actualWeek, makeUpSourceWeek, semesterStatus, hasTable, Modifier.weight(1f), paper = paper, active = paperActive)
                    TodayAgendaHeader(stringResource(R.string.tomorrow),
                        localizedTodayDate(tomorrow, includeYear = tomorrow.year != today.year),
                        Modifier.weight(1f), titleTag = "tomorrow-day-context", contextTag = "tomorrow-date-context")
                }
            } else {
                TodayDateHeader(today, actualWeek, makeUpSourceWeek, semesterStatus, hasTable, dayOff = emptyDay, paper = paper, active = paperActive)
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                LazyColumn(Modifier.weight(1f).fillMaxHeight().testTag("today-list"), state = scroll,
                    contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding),
                    verticalArrangement = if (centerStatus && !showNotice)
                        Arrangement.spacedBy(20.dp, Alignment.CenterVertically) else Arrangement.spacedBy(20.dp)) {
                    if (showNotice) item("notice") { com.imsx3d.classy.diagnostics.DiagnosticCrashNoticeSlot() }
                    if (footer != TodayFooter.None) item("footer") {
                        if (emptyDay) TodayDayOff(footer, compactScene)
                        else TodayEnding(footer, termStart, onGoImport, compactScene)
                    }
                    if (remaining.isNotEmpty()) item("remaining") {
                        val reduced = LocalClassyGlass.current?.reducedMotion == true || !android.animation.ValueAnimator.areAnimatorsEnabled()
                        key(today) {
                            Crossfade(TodayVisibleCourses(partition.focusId, remaining),
                                animationSpec = if (reduced) snap() else tween(ClassyMotion.fadeMillis), label = "today-boundary") { visible ->
                                TodayCourseGroups(visible.courses, timeJson, visible.focusId, clock) { onSelectCourse(it, today) }
                            }
                        }
                    }
                    if (collapsed.isNotEmpty()) item("completed-summary") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TodayCompletedSummary(collapsed.size, reveal) { reveal = !reveal }
                            if (reveal) TodayCompactGroup(collapsed, timeJson) { onSelectCourse(it, today) }
                        }
                    }
                    if (completed.isNotEmpty()) item("completed") {
                        TodayCompactGroup(completed, timeJson) { onSelectCourse(it, today) }
                    }
                    if (showsTomorrowRows && !wide) item("tomorrow") {
                        TodayTomorrowAgenda(today, tomorrow, tomorrowCourses, timeJson, onSelectCourse)
                    } else if (showSummary && upcoming != null) item("upcoming") {
                        TodayUpcomingSummary(upcoming, today, emptyDay)
                    }
                }
                if (wide) {
                    LazyColumn(Modifier.weight(1f).fillMaxHeight().testTag("tomorrow-column"),
                        state = tomorrowScroll, contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding)) {
                        item("tomorrow") {
                            Box(Modifier.testTag("today-tomorrow-agenda")) {
                                TodayCompactGroup(tomorrowCourses, timeJson) { onSelectCourse(it, tomorrow) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun TodayDateHeader(
    date: LocalDate,
    week: Int,
    makeUpSourceWeek: Int?,
    status: DateUtils.SemesterStatus,
    hasTable: Boolean,
    modifier: Modifier = Modifier,
    dayOff: Boolean = false,
    paper: PaperMood?, active: Boolean,
) {
    TodayComposition("header")
    val locale = LocalConfiguration.current.locales[0]
    val datePattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEMMMd")
    val weekLabel = if (!hasTable || status != DateUtils.SemesterStatus.IN_RANGE) null
        else if (makeUpSourceWeek != null) stringResource(R.string.today_make_up_source_week, makeUpSourceWeek)
        else stringResource(R.string.schedule_current_week, week)
    val title = date.format(DateTimeFormatter.ofPattern(datePattern, locale))
    if (dayOff) return DayOffDate(title, weekLabel, modifier)
    PaperHeader(paper, modifier.fillMaxWidth(), active) {
        TodayAgendaHeader(title, weekLabel, Modifier, titleTag = "today-date-context", contextTag = "today-week-context")
    }
}

@Composable private fun TodayAgendaHeader(title: String, context: String?, modifier: Modifier,
    titleTag: String, contextTag: String) {
    val colors = ClassyTheme.colors
    Column(modifier.padding(start = TodayTextInset, end = TodayTextInset, top = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = ClassyType.headline,
            color = colors.contentPrimary, modifier = Modifier.semantics { heading() }.testTag(titleTag))
        if (context != null) {
            Text(context, style = ClassyType.footnote, color = colors.contentSecondary, modifier = Modifier.testTag(contextTag))
        }
    }
}
@Composable internal fun localizedTodayDate(date: LocalDate, includeYear: Boolean = false): String {
    val locale = LocalConfiguration.current.locales[0]
    val skeleton = if (includeYear) "yMMMd" else "MMMd"
    return date.format(DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}
@Composable internal fun localizedTodayWeekday(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("EEEE", LocalConfiguration.current.locales[0]))

@Composable private fun localizedUpcomingDate(date: LocalDate, today: LocalDate): String =
    localizedTodayDate(date, includeYear = date.year != today.year) + " " + localizedTodayWeekday(date)

@Composable private fun TodayTomorrowAgenda(today: LocalDate, tomorrow: LocalDate, courses: List<CourseEntity>,
    timeJson: String?, onSelectCourse: (CourseEntity, LocalDate) -> Unit) {
    Column(Modifier.testTag("today-tomorrow-agenda"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TodaySectionLabel(stringResource(R.string.today_tomorrow_heading, localizedUpcomingDate(tomorrow, today)))
        TodayCompactGroup(courses, timeJson) { onSelectCourse(it, tomorrow) }
    }
}

@Composable private fun TodayUpcomingSummary(upcoming: TodayUpcomingClass, today: LocalDate, emptyDay: Boolean) {
    val label = stringResource(R.string.today_next_date, localizedUpcomingDate(upcoming.date, today))
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }.testTag("today-upcoming")) {
        if (emptyDay) DayOffPreview(label, upcoming.lesson)
        else {
            TodaySectionLabel(label)
            upcoming.lesson?.let { TodayAgendaLine(it.course, it.start) }
        }
    }
}

@Composable private fun TodayEnding(
    footer: TodayFooter,
    termStart: LocalDate?,
    onGoImport: (() -> Unit)?,
    compact: Boolean,
) {
    TodayComposition("status")
    val title = when (footer) {
        TodayFooter.NoTable -> stringResource(R.string.today_no_table)
        TodayFooter.BeforeTerm -> termStart?.let { stringResource(R.string.today_term_start, localizedTodayDate(it)) } ?: stringResource(R.string.semester_not_started)
        TodayFooter.AfterTerm -> stringResource(R.string.today_term_done)
        TodayFooter.Holiday -> stringResource(R.string.today_holiday)
        TodayFooter.Done -> stringResource(R.string.today_done)
        else -> stringResource(R.string.today_free)
    }
    val scene = when (footer) {
        TodayFooter.Done -> PaperScene.Done
        TodayFooter.NoTable -> PaperScene.Notebook
        TodayFooter.AfterTerm -> PaperScene.Graduation
        else -> null
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = TodayTextInset).testTag("today-footer"),
        horizontalAlignment = if (scene == null) Alignment.Start else Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (scene == null || compact) 8.dp else 14.dp)) {
        if (scene != null) PaperIllustration(scene, if (compact) 96.dp else if (footer == TodayFooter.Done) 128.dp else 164.dp)
        Text(title, style = if (scene == null) ClassyType.body else ClassyType.title,
            textAlign = if (scene == null) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.Center,
            color = ClassyTheme.colors.contentPrimary)
        if (footer == TodayFooter.NoTable) {
            ClassyButton(stringResource(R.string.today_import), enabled = onGoImport != null, onClick = { onGoImport?.invoke() })
        }
    }
}

@Composable private fun TodayCompletedSummary(count: Int, expanded: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.Text(
        stringResource(if (expanded) R.string.completed_courses_collapse else R.string.today_completed_view, count),
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics { role = Role.Button }.noRippleClickable(onClick = onClick)
            .padding(horizontal = TodayTextInset, vertical = 12.dp),
        style = ClassyType.calloutEmphasized, color = glasenseM3Scheme().onSurfaceVariant)
}
