package com.imsx3d.classy.ui.component

import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyType
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.theme.SelectionStyle
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.glasenseM3Scheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun CompactWeekView(
    courses: List<CourseEntity>, visibleDays: Set<Int>, timeJson: String,
    today: LocalDate, weekDates: Map<Int, LocalDate>, greyDays: Set<Int>,
    onCourseClick: (CourseEntity) -> Unit,
) {
    val context = LocalContext.current
    val colors = glasenseM3Scheme()
    val sections = remember(courses, visibleDays) { WeekSchedule.sections(courses, visibleDays, hideEmpty = true) }
    val landing = remember(sections, weekDates, today) {
        WeekSchedule.landingDay(sections, weekDates::get, today)
    }
    val initialIndex = sections.takeWhile { it.days.first() != landing }.sumOf { it.courses.size + 1 }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val groupedCourses = remember(courses) { courses.groupBy { it.groupId } }
    val chrome = LocalScheduleChrome.current
    val hasBackground = LocalScheduleBackground.current
    val visible = LocalMainTabVisible.current
    LaunchedEffect(listState, chrome, hasBackground, visible) {
        if (hasBackground && visible) snapshotFlow { listState.isScrollInProgress }.collect {
            if (!it) chrome?.backdropSettled()
        }
    }
    CompositionLocalProvider(com.imsx3d.classy.ui.classy.background.LocalSceneTextScrolling provides
        remember(listState) { { listState.isScrollInProgress } }) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val navExtra = LocalNavExtraBottomPadding.current
            val trailingSpace = (maxHeight - navExtra - 72.dp).coerceAtLeast(0.dp)
            LazyColumn(Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("compact-week"), state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 2.dp + navExtra),
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (sections.isEmpty()) item {
                    SceneListText("weeklist.empty", stringResource(R.string.no_course), Modifier.padding(8.dp),
                        ClassyType.callout, colors.onSurfaceVariant)
                }
                sections.forEach { section ->
                    val day = section.days.first()
                    item(key = "day-$day") {
                        val date = weekDates[day]
                        val title = if (date == null) DateUtils.localizedDay(day, context) else localizedScheduleDate(date)
                        SceneListText("weeklist.short.$day", title, Modifier.padding(start = 4.dp)
                            .semantics { heading() }, ClassyType.footnoteEmphasized, colors.onSurfaceVariant)
                    }
                    section.courses.forEach { course ->
                        item(key = "course-$day-${course.id}") {
                            LessonRow(course, displayMode = "", timeJson = timeJson, onClick = { onCourseClick(course) },
                                isGrey = day in greyDays, groupRows = groupedCourses[course.groupId].orEmpty(),
                                wrapForReading = true, compact = true)
                        }
                    }
                }
                if (sections.isNotEmpty()) item { Spacer(Modifier.height(trailingSpace)) }
            }
        }
    }
}

@Composable
fun FullWeekView(
    courses: List<CourseEntity>, visibleDays: Set<Int> = (1..7).toSet(),
    displayMode: String = "node", timeJson: String = "", today: Int = DateUtils.todayDayOfWeek(),
    todayDate: LocalDate = LocalDate.now(), startDate: String = "", currentWeek: Int = 1,
    onCourseClick: (CourseEntity) -> Unit, modifier: Modifier = Modifier,
    greyDays: Set<Int> = emptySet(), greyMarks: Map<Int, String> = emptyMap(),
    userInputEnabled: Boolean = true, wrapForReading: Boolean = false
) {
    val context = LocalContext.current
    val backgroundLayout = com.imsx3d.classy.ui.classy.background.LocalBackgroundLayout.current
    val reportBackgroundLayout = com.imsx3d.classy.ui.classy.background.LocalBackgroundLayoutReporting.current
    SideEffect { if(reportBackgroundLayout()) backgroundLayout?.axis = null }
    var revision by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { AppPrefs.changeBus.collect { revision++ } }
    val settings = remember(revision) { Triple(AppPrefs.getWeekScale(context),
        AppPrefs.getGridCornerRatio(context), AppPrefs.isWeekHideEmptyDays(context)) }
    val twoColumn = remember(revision) { AppPrefs.isWeekTwoColumn(context) }
    val sections = remember(courses, visibleDays, settings.third) {
        WeekSchedule.sections(courses, visibleDays, settings.third)
    }
    val collapseCompleted = AppPrefs.isCollapseCompleted(context)
    val lessonEnds = remember(collapseCompleted, sections, timeJson) {
        if (collapseCompleted) sections.flatMap { it.courses }.mapNotNull { CourseCompletion.endTime(it, timeJson) }.toSet()
        else emptySet()
    }
    val now = rememberCourseClockState(lessonEnds).value
    val actualToday = LocalCourseClockOverride.current?.toLocalDate() ?: todayDate
    val dateOf: (Int) -> LocalDate? = { day ->
        runCatching { DateUtils.dateOfWeek(startDate, currentWeek, day) }.getOrNull()
    }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 600.dp
        val paired = twoColumn && maxWidth >= 600.dp
        val rows = remember(sections, paired) { WeekSchedule.columns(sections, paired) }
        val trailingSpace = maxHeight * .65f
        val landing = remember(sections, startDate, currentWeek, actualToday) {
            WeekSchedule.landingDay(sections, dateOf, actualToday)
        }
        val initial = rows.indexOfFirst { row -> row.any { landing in it.days } }.coerceAtLeast(0)
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = initial)
        val chrome = LocalScheduleChrome.current
        val hasBackground = LocalScheduleBackground.current
        val pageVisible = LocalMainTabVisible.current
        LaunchedEffect(listState, chrome, hasBackground, pageVisible) {
            if (!hasBackground || !pageVisible) return@LaunchedEffect
            snapshotFlow { Triple(listState.isScrollInProgress, listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset) }.collect { (scrolling, _, _) ->
                if (!scrolling) chrome?.backdropSettled()
            }
        }
        var requestedDay by rememberSaveable { mutableStateOf(landing) }
        val focusedDay by remember(rows, listState) {
            derivedStateOf {
                val row = rows.getOrNull(listState.firstVisibleItemIndex.coerceAtMost(rows.lastIndex)).orEmpty()
                requestedDay?.takeIf { d -> row.any { d in it.days } } ?: row.firstOrNull()?.days?.first()
            }
        }
        val scope = rememberCoroutineScope()
        val scale = settings.first * if (wide) 1.15f else 1f
        val colors = glasenseM3Scheme()
        Column(Modifier.widthIn(max = if (paired) 1120.dp else 640.dp).fillMaxSize()) {
            WeekDayNavigation(courses, visibleDays, dateOf, actualToday, focusedDay, greyMarks,
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp).onPlaced {
                    if(reportBackgroundLayout()) backgroundLayout?.days(it)
                }, wrapForReading) { day ->
                val target = sections.firstOrNull { day in it.days } ?: sections.firstOrNull { it.days.first() > day }
                    ?: sections.lastOrNull()
                val index = rows.indexOfFirst { target in it }
                if (userInputEnabled && index >= 0) {
                    requestedDay = day
                    scope.launch { listState.animateScrollToItem(index) }
                }
            }
            CompositionLocalProvider(com.imsx3d.classy.ui.classy.background.LocalSceneTextScrolling provides
                remember(listState) { { listState.isScrollInProgress } }) {
            LazyColumn(Modifier.fillMaxWidth().weight(1f), state = listState, userScrollEnabled = userInputEnabled,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom =
                    maxOf(LocalNavExtraBottomPadding.current, 24.dp)),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (rows.isEmpty()) item {
                    SceneListText("weeklist.empty", stringResource(R.string.no_course), Modifier.padding(16.dp),
                        androidx.compose.material3.LocalTextStyle.current, colors.onSurfaceVariant)
                }
                items(rows.size, key = { i -> rows[i].flatMap { it.days }.joinToString("-") }) { i ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top) {
                        rows[i].forEach { section ->
                            WeekDaySection(section, dateOf, actualToday, now, displayMode, timeJson,
                                greyDays, greyMarks, scale, settings.second, onCourseClick, Modifier.weight(1f), wrapForReading)
                        }
                        if (paired && rows[i].size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item { Spacer(Modifier.height(trailingSpace)) }
            }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekDayNavigation(courses: List<CourseEntity>, visibleDays: Set<Int>, dateOf: (Int) -> LocalDate?,
    today: LocalDate, focusedDay: Int?, marks: Map<Int, String>, modifier: Modifier, wrapForReading: Boolean,
    onDay: (Int) -> Unit) {
    val context = LocalContext.current
    val colors = glasenseM3Scheme()
    val dark = CourseColorUtil.isPaletteDark(SleepyTheme.palette)
    val slots = LocalCourseColorSlots.current
    val accent=com.imsx3d.classy.ui.classy.LocalSceneAccent.current
    val selection=com.imsx3d.classy.ui.theme.selectedSurfaceColors(colors.surface)
    val shape = SelectionStyle.Shape
    val inset = SelectionStyle.Inset
    val labelStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    val dateStyle = MaterialTheme.typography.labelSmall
    val markStyle = dateStyle.copy(fontSize = 9.sp)
    val markerHeight = 2.dp
    val maximumDotHeight = 10.dp
    val dayHeight = with(LocalDensity.current) {
        (labelStyle.lineHeight.toDp() + dateStyle.lineHeight.toDp() + inset * 4 + markerHeight + maximumDotHeight)
            .coerceAtLeast(64.dp)
    }
    val columns = if (wrapForReading) 4 else visibleDays.size.coerceAtLeast(1)
    Column(modifier.fillMaxWidth().selectableGroup().testTag("week-list-days")) {
        visibleDays.sorted().chunked(columns).forEach { days ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            days.forEach { day ->
                val date = dateOf(day)
                val isToday = date == today
                val past = date != null && date < today
                val selected = day == focusedDay
                val carrier = if (selected) selection.container else Color.Transparent
                val frost = if (selected && LocalScheduleBackground.current)
                    com.imsx3d.classy.ui.classy.background.rememberWeekSelectionFrost(
                        "weeknav.selected.$day", selection.container, selection.content) else null
                val opaqueSelection = LocalScheduleBackground.current && selected && carrier.alpha == 1f
                val sceneText = frost ?: if (opaqueSelection) null else com.imsx3d.classy.ui.classy.background.rememberSceneText("weeknav.day.$day",carrier)
                val sceneInk = sceneText?.ink
                val carrierInk = selection.content.takeIf { selected }
                val dayInk = sceneInk?.color ?: carrierInk ?: when {
                    isToday -> accent?.color(com.imsx3d.classy.ui.classy.AccentRole.Time, listOf(colors.surface),
                        name="weekList.today")?.color ?: colors.primary
                    past -> colors.onSurfaceVariant
                    else -> colors.onSurface
                }
                val dateInk = if (isToday) dayInk else sceneInk?.color ?: carrierInk ?: if(past) colors.onSurfaceVariant else colors.onSurface
                val markInk = sceneInk?.color ?: carrierInk ?: colors.onSurfaceVariant
                val dayCourses = courses.filter { it.day == day }.sortedBy { it.startNode }
                val label = DateUtils.localizedDay(day, context)
                val dateLabel = date?.format(DateTimeFormatter.ofPattern("MM-dd")).orEmpty()
                val todayLabel = if (isToday) stringResource(R.string.week_today) else null
                Box(Modifier.weight(1f).height(dayHeight).testTag("week-list-day-$day")
                    .semantics(mergeDescendants = true) {
                        role = Role.Tab
                        this.selected = selected
                        contentDescription = listOfNotNull(label, dateLabel.takeIf(String::isNotEmpty), marks[day]).joinToString(" ")
                        if (todayLabel != null) stateDescription = todayLabel
                    }
                    .noRippleClickable(feedbackShape = shape, feedbackInset = inset) { onDay(day) }
                    .padding(inset)) {
                Column(Modifier.fillMaxSize().clip(shape)
                    .then(if (frost == null) Modifier.background(carrier) else Modifier)
                    .then(sceneText?.boundsModifier ?: Modifier)
                    .padding(vertical = inset).clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween) {
                    Row {
                        Text(label, Modifier.alignByBaseline(), style = sceneInk?.let { labelStyle.copy(shadow=it.shadow) } ?: labelStyle,
                            color = dayInk, maxLines = 1)
                        marks[day]?.let { Text(it, Modifier.alignByBaseline().padding(start = 1.dp),
                            style = sceneInk?.let { markStyle.copy(shadow=it.shadow) } ?: markStyle, color = markInk) }
                    }
                    val displayedDateStyle = if (isToday) dateStyle.copy(fontWeight = FontWeight.SemiBold) else dateStyle
                    Text(dateLabel, style = sceneInk?.let { displayedDateStyle.copy(shadow=it.shadow) } ?: displayedDateStyle,
                        maxLines = 1, color = dateInk)
                    Box(Modifier.width(12.dp).height(markerHeight)) {
                        if (isToday) Box(Modifier.matchParentSize().background(dayInk, ClassyShapes.rounded(1.dp)))
                    }
                    FlowRow(Modifier.heightIn(min = 4.dp, max = maximumDotHeight), horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        dayCourses.forEach { course ->
                            val source = CourseColorUtil.pickAccentComposeWithGroupRows(course,
                                courses.filter { it.groupId == course.groupId }, dark, colors.onSurfaceVariant,
                                AppPrefs.isCourseColorless(context), slots[CourseColorUtil.colorSeed(course)])
                            Box(Modifier.size(4.dp).alpha(if (past) .45f else 1f).clip(ClassyShapes.capsule).background(
                                CourseColorUtil.softenedIndicator(source, colors.surface)))
                        }
                    }
                }
                }
            }
            repeat(columns - days.size) { Spacer(Modifier.weight(1f)) }
        }
        }
    }
}

@Composable
private fun WeekDaySection(section: WeekSchedule.Section, dateOf: (Int) -> LocalDate?, today: LocalDate,
    now: java.time.LocalDateTime,
    displayMode: String, timeJson: String, greyDays: Set<Int>, marks: Map<Int, String>, scale: Float,
    cornerRatio: Float, onCourse: (CourseEntity) -> Unit, modifier: Modifier, wrapForReading: Boolean) {
    val context = LocalContext.current
    val colors = glasenseM3Scheme()
    val first = section.days.first()
    val empty = section.courses.isEmpty()
    val date = dateOf(first)
    val collapseCompleted = AppPrefs.isCollapseCompleted(context)
    var revealCompleted by rememberSaveable(date.toString()) { mutableStateOf(false) }
    val partition = CourseCompletion.partition(section.courses, date ?: today, timeJson, now,
        collapseCompleted && date != null)
    val visibleCourses = if (revealCompleted) section.courses else partition.visible
    val title = if (section.days.size > 1) section.days.joinToString("、") { DateUtils.localizedDay(it, context) }
    else buildString {
        append(DateUtils.localizedDay(first, context))
        date?.let { append(" "); append(it.format(DateTimeFormatter.ofPattern("MM-dd"))) }
        when (date) { today -> append(" · " + stringResource(R.string.week_today))
            today.plusDays(1) -> append(" · " + stringResource(R.string.week_tomorrow)) }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy((8 * scale).dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            SceneListText("weeklist.title.${section.days.joinToString("-")}", title + if (empty) " · " + stringResource(R.string.no_course) else "",
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleSmall.copy(fontSize = (14 * scale).sp,
                    fontWeight = if (empty) FontWeight.Normal else FontWeight.SemiBold),
                color = if (date == today) com.imsx3d.classy.ui.classy.LocalSceneAccent.current?.color(
                    com.imsx3d.classy.ui.classy.AccentRole.Time,listOf(colors.surface),name="weekList.title")?.color ?: colors.primary else if (empty) colors.onSurfaceVariant else colors.onSurface)
            marks[first]?.let { DayMarkBadge(mark = it, scale = scale) }
        }
        val laneRows = remember(visibleCourses, timeJson) {
            ConflictLayoutEngine.weekLaneRows(visibleCourses, timeJson.ifBlank { null })
        }
        laneRows.forEachIndexed { rowIndex, row ->
            WeekSchedule.gapBefore(visibleCourses, row.courses, timeJson)?.let { minutes ->
                val gap = when {
                    minutes < 60 -> stringResource(R.string.week_gap_minutes, minutes)
                    minutes % 60 == 0 -> stringResource(R.string.week_gap_hours, minutes / 60)
                    else -> stringResource(R.string.week_gap_hours_minutes, minutes / 60, minutes % 60)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f).height(1.dp).background(colors.outlineVariant))
                    SceneListText("weeklist.gap.${section.days.joinToString("-")}.$rowIndex", gap, Modifier.padding(horizontal = 10.dp), style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant)
                    Spacer(Modifier.weight(1f).height(1.dp).background(colors.outlineVariant))
                }
            }
            if (row.laneCount > 1) SceneListText("weeklist.conflict.${section.days.joinToString("-")}.$rowIndex", stringResource(R.string.import_conflicts),
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = 6.dp
                val laneWidth = (maxWidth - gap * (row.laneCount - 1)) / row.laneCount
                val stack = laneWidth < 240.dp
                val lanes = (0 until row.laneCount).map { lane ->
                    row.courses.filter { row.laneOf[it.id] == lane || row.laneCount == 1 }
                }
                @Composable fun Lane(courses: List<CourseEntity>, modifier: Modifier) {
                    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        courses.forEach { course ->
                            LessonRow(course, displayMode, timeJson, { onCourse(course) },
                                isGrey = course.day in greyDays, scale = scale, cornerRatio = cornerRatio,
                                groupRows = section.courses.filter { it.groupId == course.groupId },
                                wrapForReading = wrapForReading, isToday = date == today)
                        }
                    }
                }
                if (stack) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    lanes.forEach { Lane(it, Modifier.fillMaxWidth()) }
                } else Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    lanes.forEach { Lane(it, Modifier.weight(1f)) }
                }
            }
        }
        if (partition.collapsed.isNotEmpty()) CompletedCourseSummary(partition.collapsed.size, revealCompleted) {
            revealCompleted = !revealCompleted
        }
    }
}

@Composable
private fun SceneListText(region: String, text: String, modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle, color: Color) {
    val scene = com.imsx3d.classy.ui.classy.background.rememberSceneText(region)
    Text(text, modifier.then(scene?.boundsModifier ?: Modifier),
        style = scene?.ink?.let { style.copy(shadow = it.shadow) } ?: style,
        color = scene?.ink?.color ?: color)
}
