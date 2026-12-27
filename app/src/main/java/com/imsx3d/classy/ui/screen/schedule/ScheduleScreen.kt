package com.imsx3d.classy.ui.screen.schedule

import com.imsx3d.classy.ui.component.PaperIllustration
import com.imsx3d.classy.ui.component.PaperScene
import androidx.activity.compose.LocalActivity
import com.imsx3d.classy.ui.classy.ClassyShapes
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected

import com.imsx3d.classy.ui.component.CourseCompletionAtClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.screen.mine.PrepareTableEditor
import kotlinx.coroutines.flow.collectLatest
import com.imsx3d.classy.ui.component.CardsGridView
import com.imsx3d.classy.ui.component.CompactWeekView
import com.imsx3d.classy.ui.component.CourseDetailSheet
import com.imsx3d.classy.ui.component.FullWeekView
import com.imsx3d.classy.ui.component.SectionHead
import com.imsx3d.classy.ui.component.SegmentedSwitcher
import com.imsx3d.classy.ui.component.ShareScheduleSheet
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.theme.primaryFilledButtonColors
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.ui.theme.DefaultUiPalette
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.selectedSurfaceColors
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.CourseColorUtil
import com.imsx3d.classy.util.LocalCourseColorSlots
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.ScheduleMoment
import com.imsx3d.classy.ui.component.paperMood
import com.imsx3d.classy.util.TimeTableUtils
import com.imsx3d.classy.util.WeekDisplayContext
import com.imsx3d.classy.util.WeekDisplayResolver
import com.imsx3d.classy.util.WeekDisplayStatus
import java.time.LocalDate
import com.imsx3d.classy.ui.component.settingsCard
import kotlinx.coroutines.launch
import com.imsx3d.classy.ui.component.GlasenseButton

enum class ViewMode(val labelRes: Int) {
    Full(R.string.view_full),
    Cards(R.string.view_cards)
}

internal fun showScheduleViewSwitch(widthDp: Int, fontScale: Float, visibleDayCount: Int) =
    widthDp <= 300 && fontScale >= 1.3f && visibleDayCount == 7

internal fun useShortSchedule(isMultiWindow: Boolean, heightDp: Int) =
    isMultiWindow && heightDp in 1..300

internal fun scheduleViewForWindow(preferred: ViewMode, explicitlySelected: Boolean, shortWindow: Boolean) =
    if (shortWindow && !explicitlySelected) ViewMode.Full else preferred

internal fun nextLessonForHeader(
    moment: ScheduleMoment.Now?, selectedWeek: Int, actualWeek: Int, hintEnabled: Boolean,
): ScheduleMoment.Lesson? = moment?.next?.takeIf {
    hintEnabled && selectedWeek == actualWeek && !moment.holidayToday &&
        moment.semesterStatus == DateUtils.SemesterStatus.IN_RANGE
}

internal fun scheduleGridBodyHeight(containerHeight: Int, headerHeight: Int, defaultGrid: Boolean): Int =
    if (defaultGrid) (containerHeight - headerHeight.coerceAtLeast(0)).coerceAtLeast(0) else containerHeight

internal fun schedulePageColor(defaultUi: DefaultUiPalette?, inherited: Color): Color =
    defaultUi?.surfaces?.base ?: inherited

@Composable
fun ScheduleScreen(
    viewMode: ViewMode,
    onViewModeChange: (ViewMode) -> Unit,
    onGoImport: () -> Unit = {},
    onManualAdd: () -> Unit = {},
    onManageTable: ((Long) -> Unit)? = null,
    onQuickAdd: (com.imsx3d.classy.util.CourseGridPrefill) -> Unit = {},
    onCreateTable: () -> Unit = {},
    onEditCourse: (CourseEntity, Int?) -> Unit = { _, _ -> },
    onOpenSemester: () -> Unit = {},
    onOpenStudio: () -> Unit = {},
    viewModel: ScheduleViewModel = viewModel()
) {
    val palette = rememberDefaultUiPalette()
    if (palette == null) {
        ScheduleScreenContent(viewMode, onViewModeChange, onGoImport, onManualAdd, onManageTable,
            onQuickAdd, onCreateTable, onEditCourse, onOpenSemester, onOpenStudio, viewModel, null)
    } else {
        val inherited = MaterialTheme.colorScheme
        val colors = remember(inherited, palette) { palette.settingsScheme(inherited) }
        CompositionLocalProvider(LocalDefaultUiPalette provides palette) {
            MaterialTheme(colorScheme = colors) {
                ScheduleScreenContent(viewMode, onViewModeChange, onGoImport, onManualAdd, onManageTable,
                    onQuickAdd, onCreateTable, onEditCourse, onOpenSemester, onOpenStudio, viewModel, palette)
            }
        }
    }
}

@Composable
private fun ScheduleScreenContent(
    viewMode: ViewMode,
    onViewModeChange: (ViewMode) -> Unit,
    onGoImport: () -> Unit,
    onManualAdd: () -> Unit,
    onManageTable: ((Long) -> Unit)?,
    onQuickAdd: (com.imsx3d.classy.util.CourseGridPrefill) -> Unit,
    onCreateTable: () -> Unit,
    onEditCourse: (CourseEntity, Int?) -> Unit,
    onOpenSemester: () -> Unit,
    onOpenStudio: () -> Unit,
    viewModel: ScheduleViewModel,
    defaultUi: DefaultUiPalette?,
) {
    com.imsx3d.classy.util.NavigationTrace.begin("ScheduleScreen.compose")
    val pageVisible = com.imsx3d.classy.ui.component.LocalMainTabVisible.current
    val visibleOnClick = rememberUpdatedState(pageVisible)
    val state by viewModel.state.collectAsState()
    val displayedTableId = state.currentTable?.id
    val context = androidx.compose.ui.platform.LocalContext.current
    var gestureActive by remember { mutableStateOf(false) }
    var moveRequest by remember(state.selectedTableId, viewMode) {
        mutableStateOf<com.imsx3d.classy.ui.component.CourseMoveRequest?>(null)
    }
    LaunchedEffect(state.selectedWeek) { moveRequest = null }
    moveRequest?.takeIf { pageVisible }?.let { request ->
        com.imsx3d.classy.ui.component.CourseMoveDialog(request, onDismiss = { moveRequest = null })
    }
    val selectedOccurrence = rememberSaveable(stateSaver = scheduleOccurrenceSaver) {
        mutableStateOf<ScheduleOccurrence?>(null)
    }
    var topOverrides by remember { mutableStateOf(mapOf<String, Long>()) }
    val setTopOverride: (String, Long?) -> Unit = { key, courseId ->
        topOverrides = if (courseId == null) topOverrides - key else topOverrides + (key to courseId)
    }
    var rotationSteps by remember { mutableStateOf(mapOf<String, Int>()) }
    var displayRevision by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { AppPrefs.changeBus.collect { displayRevision++ } }
    val displayMode = remember(displayRevision) { AppPrefs.getDisplayMode(context) }
    val showDate = true
    val dayPolicyRevision = displayRevision
    var gestureRowScale by remember(state.selectedTableId) { mutableStateOf<Float?>(null) }
    val rowHeightScale = gestureRowScale ?: AppPrefs.getGridRowScale(context)

    val hasTable = state.tables.isNotEmpty()
    val hasCourses = state.courses.isNotEmpty()
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val windowWidthDp = configuration.screenWidthDp
    val shortWindow = hasCourses && useShortSchedule(LocalActivity.current?.isInMultiWindowMode == true,
        configuration.screenHeightDp)
    var viewExplicitlySelected by rememberSaveable { mutableStateOf(false) }
    val displayViewMode = scheduleViewForWindow(viewMode, viewExplicitlySelected, shortWindow)
    val compactWeek = shortWindow && displayViewMode == ViewMode.Full
    val fontScale = LocalDensity.current.fontScale
    val needsViewSwitch = if (hasCourses && windowWidthDp <= 300 && fontScale >= 1.3f) {
        val visibleDayCount = remember(context, state.effectiveCurrentTable, state.courses, state.transfers, state.selectedWeek, dayPolicyRevision) {
            val table = state.effectiveCurrentTable
            if (table == null || AppPrefs.getVisibleDays(context).size != 7) 0
            else {
                val displayedDays = com.imsx3d.classy.util.CourseDateResolver.displayWeek(
                    state.selectedWeek, table.startDate, table.maxWeek, state.courses, state.transfers
                ).map { it.day }.toSet()
                AppPrefs.getVisibleDays(context, displayedDays).size
            }
        }
        showScheduleViewSwitch(windowWidthDp, fontScale, visibleDayCount)
    } else false
    val clockEnds = remember(state.courses, state.effectiveCurrentTable?.timeJson) {
        state.courses.flatMap { course ->
            com.imsx3d.classy.util.ScheduleMoment.lesson(course,
                state.effectiveCurrentTable?.timeJson.orEmpty())?.let { listOf(it.start, it.end) }.orEmpty()
        }.toSet()
    }
    val now by com.imsx3d.classy.ui.component.rememberCourseClockState(clockEnds)
    val courseHolidays = remember(state.holidaySnapshot, state.transfers) {
        state.holidaySnapshot.courseHolidays(state.transfers)
    }
    val pageTable = remember(state.tables, state.selectedTableId) { state.currentTable }
    val pageEffectiveTable = remember(pageTable, state.effectivePeriodTable) {
        pageTable?.hydratedWith(state.effectivePeriodTable)
    }
    val pageCourses = state.courses
    val pageTransfers = state.transfers
    val pageHolidays = state.holidaySnapshot
    val pageTableId = state.selectedTableId
    val momentTable = pageEffectiveTable
    val timeJson = momentTable?.timeJson
    val gridTimeSlots = remember(timeJson) { timeJson?.let(TimeTableUtils::timeSlotsFor).orEmpty() }
    com.imsx3d.classy.util.NavigationTrace.begin("ScheduleScreen.moment")
    val date = now.toLocalDate()
    val time = now.toLocalTime()
    val startDate = momentTable?.startDate
    val maxWeek = momentTable?.maxWeek
    val dayLessons = remember(date, momentTable?.id, startDate, maxWeek, timeJson,
        state.courses, state.transfers, courseHolidays) {
        if (momentTable == null) emptyList()
        else ScheduleMoment.lessonsOn(date, state.courses, momentTable.startDate, momentTable.maxWeek,
            state.transfers, momentTable.timeJson, courseHolidays)
    }
    val moment = remember(momentTable?.id, dayLessons, timeJson, date, time, startDate, maxWeek, courseHolidays) {
        momentTable?.let { table ->
            ScheduleMoment.forOrderedLessons(dayLessons, time, table.timeJson).copy(
                semesterStatus = DateUtils.semesterStatus(table.startDate, table.maxWeek, date),
                holidayToday = date in courseHolidays,
            )
        }
    }
    val momentLocale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val hintEnabled = AppPrefs.getShowCurrentCourse(context)
    val showMoment = ScheduleMoment.showHeaderHint(moment, now, hintEnabled)
    val nextLesson = if (shortWindow) null else nextLessonForHeader(moment, state.selectedWeek,
        DateUtils.currentWeek(state.currentTable?.startDate.orEmpty(), now.toLocalDate()), hintEnabled)
    val nextStripe = nextLesson?.course?.let { course ->
        val slots = LocalCourseColorSlots.current
        val dark = com.nevoit.glasense.theme.GlasenseTheme.darkTheme
        val appearance = AppPrefs.getCourseAppearance(context)
        val group = remember(course.groupId, state.courses) { state.courses.filter { it.groupId == course.groupId } }
        val colors = com.imsx3d.classy.ui.classy.ClassyTheme.colors
        val secondary = defaultUi?.secondaryText ?: colors.contentSecondary
        val accent = if (appearance.colorless) secondary else CourseColorUtil.pickAccentComposeWithGroupRows(
            course, group, dark, secondary, slot = slots[CourseColorUtil.colorSeed(course)])
        CourseColorUtil.softenedIndicator(accent, defaultUi?.surfaces?.card ?: colors.card)
    }
    val nowText = moment?.takeIf { showMoment && it.current != null && !shortWindow }?.let {
        scheduleMomentCopy(it, now, holidayWeek = false, resources = context.resources,
            locale = momentLocale).primary.information
    }.orEmpty()
    com.imsx3d.classy.util.NavigationTrace.end()
    var timelineDay by rememberSaveable(stateSaver = ScheduleTimelineDay.Saver) { mutableStateOf(null) }
    val selectedTimelineDay = timelineDay
    val timelineTable = pageEffectiveTable
    LaunchedEffect(selectedTimelineDay, state.selectedTableId, state.loading) {
        if (selectedTimelineDay != null && !state.loading && state.selectedTableId != selectedTimelineDay.tableId) {
            timelineDay = null
        }
    }
    if (pageVisible && !state.loading && selectedTimelineDay != null && timelineTable?.id == selectedTimelineDay.tableId) {
        key(selectedTimelineDay) {
            ScheduleDayTimeline(selectedTimelineDay.date, timelineTable, state.courses, state.transfers,
                state.holidaySnapshot.names[selectedTimelineDay.date], onClosed = { timelineDay = null })
        }
    }
    val openTimeline: (LocalDate) -> Unit = { date ->
        if (visibleOnClick.value && timelineDay == null && timelineTable != null) {
            timelineDay = ScheduleTimelineDay(timelineTable.id, date)
        }
    }

    com.imsx3d.classy.ui.component.CourseDetailAnchorProvider {
    com.imsx3d.classy.ui.component.ScheduleBackground(
        captureForHeader = true,
        layoutIdentity = listOf(state.selectedTableId, state.effectiveCurrentTable?.timeJson,
            state.courses, displayViewMode, shortWindow, rowHeightScale, displayRevision, state.tables.size,
            state.weekDisplayContext?.semesterStatus),
        paintBackground = state.loading || !hasTable || (!hasCourses && viewMode != ViewMode.Cards)
    ) {
    val backgroundLayout = com.imsx3d.classy.ui.classy.background.LocalBackgroundLayout.current
    val pageColor = schedulePageColor(defaultUi, com.imsx3d.classy.ui.classy.ClassyTheme.colors.page)
    val horizontalInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    Box(
        modifier = Modifier.fillMaxSize().then(if (defaultUi == null) Modifier
            else Modifier.settingsCard(pageColor, androidx.compose.ui.graphics.RectangleShape))
    ) {
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Text(stringResource(R.string.loading),
                    modifier = Modifier.onPlaced { backgroundLayout?.title(it) },
                    color = defaultUi?.secondaryText ?: MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (!hasTable) {
            if (pageVisible && onManageTable != null) PrepareTableEditor(viewModel)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(horizontalInsets)
                    .padding(
                        start = com.imsx3d.classy.ui.component.LocalNavStartPadding.current,
                        end = com.imsx3d.classy.ui.component.LocalNavEndPadding.current,
                        bottom = com.imsx3d.classy.ui.component.LocalNavExtraBottomPadding.current
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                EmptyState(
                    modifier = Modifier.align(Alignment.Center).onPlaced { backgroundLayout?.title(it) },
                    onGoImport = onGoImport,
                    onCreateTable = onCreateTable
                )
            }
        } else {
            var showShareSheet by remember { mutableStateOf(false) }
            var showTableSwitcher by remember { mutableStateOf(false) }
            val headerCueLayoutIdentity = listOf(
                nextLesson?.course?.id,
                nextLesson?.course?.courseName,
                nextLesson?.course?.room,
                nextLesson?.start,
                nextLesson?.end,
                moment?.current != null && nowText.isNotBlank()
            )
            val defaultGridViewport = defaultUi != null && displayViewMode == ViewMode.Cards
            val fittedViewport = defaultGridViewport || shortWindow
            val gridViewport = if (fittedViewport) remember {
                com.imsx3d.classy.ui.component.ScheduleGridViewportState()
            } else remember(state.selectedTableId, state.tables.size,
                state.weekDisplayContext?.semesterStatus, headerCueLayoutIdentity) {
                com.imsx3d.classy.ui.component.ScheduleGridViewportState()
            }
            com.imsx3d.classy.ui.component.LocalScheduleGridViewportObserver.current?.let { observer -> androidx.compose.runtime.SideEffect { observer(gridViewport) } }
            val headerChrome = com.imsx3d.classy.ui.component.LocalScheduleChrome.current
            com.imsx3d.classy.ui.component.LocalScheduleChromeObserver.current?.let { observer ->
                androidx.compose.runtime.SideEffect { observer(headerChrome) }
            }
            val backgroundLayout = com.imsx3d.classy.ui.classy.background.LocalBackgroundLayout.current
            val headerDensity = LocalDensity.current
            val bleedTop = with(headerDensity) { androidx.compose.foundation.layout.WindowInsets.statusBars.getTop(this).toDp() }
            val statusHeight = with(headerDensity) { bleedTop.roundToPx() }
            val scheduleHeader: @Composable () -> Unit = {
            val targetFit = if (fittedViewport) Modifier.layout { measurable, constraints ->
                val header = measurable.measure(constraints)
                val height = header.height + statusHeight
                if (isLookingAhead) gridViewport.expandedTargetFor(constraints.maxWidth,
                    listOf(state.selectedTableId, state.tables.size,
                        state.weekDisplayContext?.semesterStatus, headerCueLayoutIdentity,
                        headerDensity.density, headerDensity.fontScale),
                    height, headerChrome?.collapsed == true)
                else gridViewport.placement(height)
                layout(header.width, header.height) { header.placeRelative(0, 0) }
            } else Modifier.onSizeChanged {
                gridViewport.header(it.width, it.height + statusHeight, headerChrome?.collapsed == true)
            }
            Box(Modifier.fillMaxWidth().windowInsetsPadding(horizontalInsets).padding(top=bleedTop).padding(
                start = com.imsx3d.classy.ui.component.LocalNavStartPadding.current,
                end = com.imsx3d.classy.ui.component.LocalNavEndPadding.current,
            ).zIndex(1f).then(targetFit).onPlaced { backgroundLayout?.title(it, gridViewport.expandedHeight)
            }) {
            CompositionLocalProvider(com.imsx3d.classy.ui.classy.glass.LocalClassyBackdropOverride provides
                com.imsx3d.classy.ui.classy.glass.LocalClassyHeaderBackdrop.current,
                com.imsx3d.classy.ui.classy.glass.LocalClassyInnerShadowEnabled provides false,
                com.imsx3d.classy.ui.classy.glass.LocalClassyCompactShadow provides true,
                com.imsx3d.classy.ui.classy.glass.LocalClassyShadowEnabled provides
                    com.imsx3d.classy.ui.classy.glass.LocalClassyHeaderShadowEnabled.current) {
            Column {
            val emptyHeaderAction = !hasCourses && com.imsx3d.classy.ui.component.LocalCompactWithoutAdd.current
            ScheduleHeader(
                paperMood = moment.paperMood().takeIf { hasCourses && !state.loading },
                paperActive = selectedOccurrence.value == null && !showShareSheet && !showTableSwitcher && selectedTimelineDay == null,
                backgroundContent = !compactWeek && (hasCourses || viewMode == ViewMode.Cards),
                backgroundExtraRows = if(emptyHeaderAction) setOf("emptyAction") else emptySet(),
                canRefresh = remember(state.currentTable?.jwSourceJson) {
                    com.imsx3d.classy.data.jw.JwRefresh.decode(state.currentTable?.jwSourceJson.orEmpty())?.school?.hasUrl == true
                },
                defaultUi = defaultUi,
                nextLesson = nextLesson,
                nextStripe = nextStripe,
                currentLessonText = nowText.takeIf { moment?.current != null }.orEmpty(),
                onTimeline = { openTimeline(now.toLocalDate()) },
                shortWindow = shortWindow,
                showShortTimeline = timelineTable?.let(com.imsx3d.classy.util.SemesterTimetable::hasStartDate) == true,
                tableName = state.currentTable?.name.orEmpty(),
                tableCount = state.tables.size,
                onAddCourse = onManualAdd,
                viewMode = displayViewMode,
                onViewModeChange = { mode ->
                    viewExplicitlySelected = true
                    onViewModeChange(mode)
                },
                showViewSwitch = needsViewSwitch && !shortWindow,
                viewSwitchEnabled = !gestureActive,
                currentWeek = state.selectedWeek,
                maxWeek = state.currentTable?.maxWeek ?: 20,
                startDate = state.currentTable?.startDate ?: "",
                displayContext = state.weekDisplayContext,
                onSwitchTable = { showTableSwitcher = true },
                onJumpToActual = {
                    val start = state.currentTable?.startDate ?: return@ScheduleHeader
                    viewModel.changeWeek(DateUtils.currentWeek(start))
                },
                onSelectWeek = { week -> viewModel.changeWeek(week) },
                onShare = { showShareSheet = true },
                onOpenSemester = onOpenSemester,
                onOpenStudio = onOpenStudio,
                onManageTable = { if (displayedTableId != null) onManageTable?.invoke(displayedTableId) },
                prepareTableEditor = { if (onManageTable != null) PrepareTableEditor(viewModel) },
                onRefresh = {
                    state.currentTable?.id?.let { id ->
                        context.startActivity(android.content.Intent(context,
                            com.imsx3d.classy.ui.screen.imports.JwImportActivity::class.java)
                            .putExtra(com.imsx3d.classy.ui.screen.imports.JwImportActivity.EXTRA_REFRESH_TABLE_ID, id))
                    }
                }
            )
            com.imsx3d.classy.diagnostics.DiagnosticCrashNoticeSlot(Modifier.padding(horizontal=16.dp,vertical=8.dp))
            if(emptyHeaderAction) {
                com.imsx3d.classy.ui.classy.ClassyButton(stringResource(R.string.schedule_add_course),onManualAdd,
                    modifier=Modifier.onSizeChanged { backgroundLayout?.headerPart("emptyAction",it.height) }
                        .padding(horizontal=16.dp,vertical=8.dp),
                    style=com.imsx3d.classy.ui.classy.ClassyButtonStyle.Primary)
            }
            }
            }
            }
            }
            if (fittedViewport) LookaheadScope { scheduleHeader() } else scheduleHeader()
            if (showShareSheet && pageVisible) {
                state.currentTable?.let { table ->
                    ShareScheduleSheet(
                        table = table,
                        courses = state.courses,
                        onDismiss = { showShareSheet = false }
                    )
                }
            }

            if (showTableSwitcher && pageVisible) {
                TableSwitcherDialog(
                    tables = state.tables,
                    selectedTableId = state.selectedTableId,
                    onSelect = { id ->
                        if (id != state.selectedTableId) selectedOccurrence.value = null
                        viewModel.selectTable(id)
                        showTableSwitcher = false
                    },
                    onDismiss = { showTableSwitcher = false }
                )
            }

            val pagerMaxWeek = state.currentTable?.maxWeek ?: 20
            val pagerState = rememberPagerState(
                initialPage = (state.selectedWeek - 1).coerceIn(0, (pagerMaxWeek - 1).coerceAtLeast(0)),
                pageCount = { pagerMaxWeek.coerceAtLeast(1) }
            )
            val weekCache = remember(state.effectiveCurrentTable, state.courses, state.transfers) {
                mutableMapOf<Int, List<CourseEntity>>()
            }
            LaunchedEffect(pagerState, weekCache, state.effectiveCurrentTable, state.courses, state.transfers) {
                val table = state.effectiveCurrentTable ?: return@LaunchedEffect
                androidx.compose.runtime.snapshotFlow { pagerState.settledPage to pagerState.isScrollInProgress }
                    .collectLatest { (page, moving) ->
                        if (moving) return@collectLatest
                        kotlinx.coroutines.delay(180)
                        for (neighbor in listOf(page-1, page+1).filter { it in 0 until pagerMaxWeek && it !in weekCache }) {
                            val rows = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                com.imsx3d.classy.util.CourseDateResolver.displayWeek(neighbor+1, table.startDate,
                                    table.maxWeek, state.courses, state.transfers).map { it.normalizeNode(table.timeJson) }
                            }
                            weekCache[neighbor] = rows
                        }
                        weekCache.keys.filter { kotlin.math.abs(it-page)>2 }.forEach { weekCache.remove(it) }
                    }
            }
            val scheduleChrome = com.imsx3d.classy.ui.component.LocalScheduleChrome.current
            LaunchedEffect(pagerState, scheduleChrome, state.selectedTableId, pageVisible) {
                if (!pageVisible) return@LaunchedEffect
                androidx.compose.runtime.snapshotFlow { pagerState.settledPage }.collect {
                    scheduleChrome?.backdropSettled()
                }
            }

            var syncingFromState by remember { mutableStateOf(false) }

            LaunchedEffect(pagerState, pageVisible) {
                if (!pageVisible) return@LaunchedEffect
                val gate = com.imsx3d.classy.ui.component.WeekPagerCommitGate()
                androidx.compose.runtime.snapshotFlow {
                    Triple(pagerState.settledPage, pagerState.isScrollInProgress, syncingFromState)
                }.collect { (page, moving, fromState) ->
                    val committed = gate.observe(page, moving, fromState)
                    if (committed != null && committed + 1 != viewModel.state.value.selectedWeek)
                        viewModel.changeWeek(committed + 1)
                }
            }

            LaunchedEffect(state.selectedWeek, pageVisible) {
                if (!pageVisible) return@LaunchedEffect
                val targetPage = (state.selectedWeek - 1).coerceIn(0, pagerMaxWeek - 1)
                if (pagerState.currentPage != targetPage) {
                    syncingFromState = true
                    try {
                        pagerState.scrollToPage(targetPage)
                    } finally {
                        syncingFromState = false
                    }
                }
            }

            if (!hasCourses && viewMode != ViewMode.Cards) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(horizontalInsets).padding(16.dp)) {
                    NoCourseState(Modifier.align(Alignment.Center),
                        tableName = state.currentTable?.name.orEmpty(),
                        onAddCourse = onManualAdd, onImport = onGoImport)
                }
            } else {
            com.imsx3d.classy.ui.classy.glass.ClassyGlassContent(
                glass = com.imsx3d.classy.ui.classy.glass.LocalClassyGlass.current,
                retainPlacement = true,
                edgeHeight = 0.dp,
                pageColor = pageColor,
                modifier = Modifier.fillMaxSize()) {
            com.imsx3d.classy.ui.component.ScheduleBackground {
            val gridDensity = LocalDensity.current
            val gridTextDensity = remember(gridDensity) { androidx.compose.ui.unit.Density(
                gridDensity.density, com.imsx3d.classy.util.GridTextPolicy.fontScale(gridDensity.fontScale)) }
            val gridFontResolver = androidx.compose.ui.platform.LocalFontFamilyResolver.current
            val gridDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
            val weekTextMeasurer = remember(gridFontResolver, gridTextDensity, gridDirection) {
                androidx.compose.ui.text.TextMeasurer(gridFontResolver, gridTextDensity, gridDirection, cacheSize = 512)
            }
            val weekTextCache = com.imsx3d.classy.ui.component.rememberGridPageTextCache(gridTextDensity)
            CompositionLocalProvider(com.imsx3d.classy.ui.component.LocalScheduleGridViewport provides gridViewport,
                com.imsx3d.classy.ui.component.LocalGridPageTextCache provides weekTextCache,
                com.imsx3d.classy.ui.component.LocalCourseTextMeasurer provides weekTextMeasurer) {
            com.imsx3d.classy.ui.component.RetainedWeekPager(
                state = pagerState,
                selectedPage = (state.selectedWeek - 1).coerceIn(0, pagerMaxWeek - 1),
                userScrollEnabled = !gestureActive,
                modifier = Modifier.fillMaxSize().windowInsetsPadding(horizontalInsets)
                    .clipToBounds().layout { measurable, constraints ->
                    val headerOffset = gridViewport.height.coerceIn(0, constraints.maxHeight)
                    val bodyHeight = if (displayViewMode == ViewMode.Cards) constraints.maxHeight
                        else scheduleGridBodyHeight(constraints.maxHeight, headerOffset, fittedViewport)
                    val childConstraints = constraints.copy(minHeight = 0, maxHeight = bodyHeight)
                    val child = measurable.measure(childConstraints)
                    layout(constraints.maxWidth, constraints.maxHeight) { child.placeRelative(0, headerOffset) }
                }.padding(start = com.imsx3d.classy.ui.component.LocalNavStartPadding.current,
                    end = com.imsx3d.classy.ui.component.LocalNavEndPadding.current)
            ) { page ->
                com.imsx3d.classy.util.NavigationTrace.begin("ScheduleScreen.pagerPage")
                com.imsx3d.classy.util.NavigationTrace.begin("ScheduleScreen.displayWeek")
                val renderCourses = remember(page, pageEffectiveTable, pageCourses, pageTransfers) {
                    weekCache[page] ?: pageEffectiveTable?.let { table ->
                    com.imsx3d.classy.util.CourseDateResolver.displayWeek(
                        page + 1, table.startDate, table.maxWeek, pageCourses, pageTransfers
                    ).map { it.normalizeNode(table.timeJson) }
                    }.orEmpty()
                }
                val sourceTable = pageEffectiveTable
                val transfers = pageTransfers
                val openCourse: (CourseEntity) -> Unit = { displayed ->
                    if (visibleOnClick.value && selectedOccurrence.value == null && sourceTable != null) {
                        val occurrence = ScheduleOccurrence.fromPage(sourceTable, page + 1, displayed, transfers)
                        if (occurrence?.resolve(viewModel.state.value) != null) selectedOccurrence.value = occurrence
                    }
                }
                val visibleDays = remember(renderCourses, dayPolicyRevision) {
                    AppPrefs.getVisibleDays(context, renderCourses.map { it.day }.toSet())
                }
                com.imsx3d.classy.util.NavigationTrace.end()
                val weekDates = remember(page, pageTable?.startDate) {
                    val table = pageTable
                    if (table == null || !com.imsx3d.classy.util.SemesterTimetable.hasStartDate(table)) emptyMap()
                    else (1..7).associateWith { day -> DateUtils.dateOfWeek(table.startDate, page + 1, day) }
                }
                val greyDays = remember(weekDates, pageHolidays, pageTransfers) {
                    weekDates.filterValues { pageHolidays.grey(it, pageTransfers) }.keys
                }
                val greyMarks = remember(weekDates, pageHolidays) {
                    weekDates.mapNotNull { (day, date) -> pageHolidays.marker(date)?.let { day to it } }.toMap()
                }
                CourseCompletionAtClock(
                    startDate = pageTable?.startDate.orEmpty(),
                    week = page + 1,
                    timeJson = pageEffectiveTable?.timeJson,
                    holidays = courseHolidays,
                    now = now
                ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.imsx3d.classy.ui.classy.background.LocalBackgroundLayoutReporting provides
                        { page == pagerState.settledPage && page == pagerState.currentPage &&
                            !pagerState.isScrollInProgress && pagerState.currentPageOffsetFraction == 0f },
                    com.imsx3d.classy.ui.component.LocalNextCourseId provides moment?.next?.course?.id?.takeIf { page + 1 == DateUtils.currentWeek(pageTable?.startDate.orEmpty(), now.toLocalDate()) }) {
                val modeState = androidx.compose.runtime.key(pageTableId) { rememberSaveableStateHolder() }
                var dayAnchor by rememberSaveable(pageTableId, page) { mutableIntStateOf(0) }
                modeState.SaveableStateProvider(if (compactWeek) "compact-week" else displayViewMode.name) {
                when (displayViewMode) {
                    ViewMode.Full -> if (compactWeek) CompactWeekView(
                        courses = renderCourses,
                        visibleDays = visibleDays,
                        timeJson = timeJson.orEmpty(),
                        today = now.toLocalDate(),
                        weekDates = weekDates,
                        greyDays = greyDays,
                        onCourseClick = openCourse
                    ) else FullWeekView(
                        courses = renderCourses,
                        visibleDays = visibleDays,
                        displayMode = displayMode,
                        timeJson = pageEffectiveTable?.timeJson ?: "",
                        startDate = pageTable?.startDate ?: "",
                        currentWeek = page + 1,
                        onCourseClick = openCourse,
                        greyDays = greyDays,
                        greyMarks = greyMarks,
                        wrapForReading = showScheduleViewSwitch(windowWidthDp, fontScale, visibleDays.size)
                    )
                    ViewMode.Cards -> CardsGridView(
                        courses = renderCourses,
                        allCourses = pageCourses,
                        timeSlots = gridTimeSlots,
                        visibleDays = visibleDays,
                        showDate = showDate,
                        onDayClick = { day -> weekDates[day]?.let(openTimeline) },
                        holidayName = weekDates.values.mapNotNull { pageHolidays.names[it] }.distinct().joinToString(" · ").takeIf { it.isNotBlank() },
                        startDate = pageTable?.startDate ?: "",
                        currentWeek = page + 1,
                        onCourseClick = openCourse,
                        greyDays = greyDays,
                        greyMarks = greyMarks,
                        topOverrides = topOverrides,
                        onSetTopOverride = setTopOverride,
                        rotationSteps = rotationSteps,
                        onRotationStep = { key, step ->
                            rotationSteps = if (step <= 0) rotationSteps - key
                            else rotationSteps + (key to step)
                        },
                        timeJson = pageEffectiveTable?.timeJson,
                        rowHeightScale = rowHeightScale,
                        onRowHeightScaleChange = { gestureRowScale = it },
                        onRowHeightScaleFinished = { completed ->
                            val finalScale = gestureRowScale
                            if (completed && finalScale != null && finalScale.isFinite() && finalScale > 0f &&
                                kotlin.math.abs(finalScale - AppPrefs.getGridRowScale(context)) > .001f) {
                                AppPrefs.setGridRowScale(context, finalScale)
                            }
                            gestureRowScale = null
                        },
                        pinchZoomEnabled = AppPrefs.isGridPinchZoom(context),
                        viewportStartsBelowHeader = fittedViewport,
                        compactDayHeaders = defaultUi != null,
                        browseNarrowDays = true,
                        dayAnchor = dayAnchor,
                        onDayAnchorChange = { dayAnchor = it },
                        interactionKey = pageTableId ?: 0L,
                        onGestureActive = { gestureActive = it },
                        onQuickAdd = { selected ->
                            pageEffectiveTable?.let { table ->
                                onQuickAdd(com.imsx3d.classy.util.CourseGridPrefill(table.id,
                                    selected.day, selected.startNode, selected.step, table.maxWeek,
                                    isIrregularNode = selected.startNode !in 1..TimeTableUtils.maxStandardNode(table.timeJson),
                                    browsedWeek = page + 1))
                            }
                        },
                        onMoveCourse = { displayed, target ->
                            val table = pageEffectiveTable
                            val original = pageCourses.firstOrNull { it.id == displayed.id }
                            if (table != null && original != null) {
                                val date = DateUtils.dateOfWeek(table.startDate, page + 1, displayed.day)
                                val sourceDate = com.imsx3d.classy.util.CourseDateResolver.teachingDate(date, pageTransfers)
                                if (sourceDate != null) {
                                    moveRequest = com.imsx3d.classy.ui.component.CourseMoveRequest(
                                        original, DateUtils.currentWeek(table.startDate, sourceDate),
                                        page + 1, target, table, pageTransfers)
                                }
                            }
                        }
                    )
                }
                }
                }
                }
                com.imsx3d.classy.util.NavigationTrace.end()
            }
            }
        }
        }

        }
        }
        var feedback by remember(state.selectedTableId, pageVisible) { mutableStateOf<OccurrenceFeedback?>(null) }
        ScheduleDetailHost(selectedOccurrence, state, { viewModel.state.value }, pageVisible, now, onEditCourse,
            onDeleted = { feedback = it }) { clusterKey, repId ->
            rotationSteps = rotationSteps - clusterKey
            setTopOverride(clusterKey, repId)
            AppPrefs.putConflictDefaultTop(context, clusterKey, repId)
        }
        if (pageVisible) feedback?.let { notice ->
            OccurrenceFeedbackHost(notice, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(horizontalInsets),
                readState = { viewModel.state.value }, restore = { com.imsx3d.classy.SleepyApp.get().repository.restoreLastSnapshot(it) },
                onFinished = { if (feedback === notice) feedback = null })
        }
    }
}
}
    com.imsx3d.classy.util.NavigationTrace.end()
}

private val scheduleOccurrenceSaver = Saver<ScheduleOccurrence?, LongArray>(
    save = { selected -> selected?.let { longArrayOf(it.tableId, it.rowId, it.date.toEpochDay(), it.teachingDate.toEpochDay()) } },
    restore = { ScheduleOccurrence(it[0], it[1], LocalDate.ofEpochDay(it[2]), LocalDate.ofEpochDay(it[3])) },
)

private data class ScheduleDetailPresentation(
    val course: CourseEntity,
    val dayCourses: List<CourseEntity>,
    val progress: com.imsx3d.classy.util.CourseDetailProgress?,
)

@Composable
private fun ScheduleDetailHost(selectedOccurrence: androidx.compose.runtime.MutableState<ScheduleOccurrence?>,
    state: ScheduleState, readState: () -> ScheduleState, pageVisible: Boolean, now: java.time.LocalDateTime,
    onEditCourse: (CourseEntity, Int?) -> Unit,
    onDeleted: (OccurrenceFeedback) -> Unit,
    onDefaultTopChanged: (String, Long?) -> Unit) {
    val selected = selectedOccurrence.value
    val table = state.effectiveCurrentTable
    val visibleNow by rememberUpdatedState(pageVisible)
    val editCourseNow by rememberUpdatedState(onEditCourse)
    val readStateNow by rememberUpdatedState(readState)
    val detail = remember(selected, table, state.selectedTableId, state.loading, state.courses, state.transfers, state.effectivePeriodTable) {
        if (selected == null || table == null) null else selected.resolve(state)?.let { resolved ->
            val dayCourses = resolved.originalRowsOnDate.map {
                it.copy(day = selected.date.dayOfWeek.value).normalizeNode(table.timeJson)
            }
            ScheduleDetailPresentation(
                dayCourses.first { it.id == resolved.original.id },
                dayCourses,
                com.imsx3d.classy.util.CourseDetailProgress.resolve(selected.rowId, selected.date, table,
                    state.courses, state.transfers, state.effectivePeriodTable),
            )
        }
    }
    var lastDetail by remember(state.selectedTableId, selected?.rowId, selected?.date) { mutableStateOf<ScheduleDetailPresentation?>(null) }
    if (detail != null) SideEffect { lastDetail = detail }
    LaunchedEffect(selected, state.selectedTableId, state.loading, detail) {
        if (selected != null && selectedOccurrence.value === selected &&
            ((state.selectedTableId != null && state.selectedTableId != selected.tableId) ||
                (!state.loading && detail == null))) selectedOccurrence.value = null
    }

    val rendered = detail ?: lastDetail
    val allCourses = if (state.loading) emptyList() else rendered?.dayCourses
        ?: remember(table, state.courses, state.transfers, state.selectedWeek) { state.currentWeekCourses }
    CourseDetailSheet(
        course = detail?.course?.takeIf { pageVisible },
        progress = detail?.progress?.at(now),
        date = selected?.date,
        deletion = selected?.deletion(state),
        readState = readStateNow,
        onDeleted = onDeleted,
        allCourses = allCourses,
        timeJson = table?.timeJson?.takeUnless { state.loading },
        onDismiss = { if (selectedOccurrence.value === selected) selectedOccurrence.value = null },
        onEdit = { displayed ->
            if (selected != null && visibleNow && selectedOccurrence.value === selected &&
                displayed.id == selected.rowId && displayed.tableId == selected.tableId &&
                displayed.day == selected.date.dayOfWeek.value) {
                val latest = selected.resolve(readStateNow())
                selectedOccurrence.value = null
                if (latest != null) editCourseNow(latest.original, latest.sourceWeek)
                latest != null
            } else false
        },
        onDefaultTopChanged = onDefaultTopChanged,
    )
}

@Composable
internal fun TableSwitcherDialog(
    tables: List<TimeTableEntity>,
    selectedTableId: Long?,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurfaceVariant,
        title = { Text(stringResource(R.string.schedule_switch_table)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tables.forEach { table ->
                    val isCurrent = table.id == selectedTableId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SleepyTheme.shapes.small)
                            .background(if (isCurrent) colors.primaryContainer else colors.surfaceContainer)
                            .noRippleClickable { if (isCurrent) onDismiss() else onSelect(table.id) }
                            .heightIn(min = 48.dp)
                            .semantics { role = androidx.compose.ui.semantics.Role.RadioButton; selected = isCurrent }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = table.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isCurrent) colors.onPrimaryContainer else colors.onSurface,
                            maxLines = 2,
                            modifier = Modifier.weight(1f)
                        )
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {}
    )
}

@Composable
private fun WeekNavButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    contentDescriptionRes: Int? = null
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(ClassyShapes.capsule)
            .noRippleClickable(onClick)
            .padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescriptionRes?.let { stringResource(it) },
            tint = com.nevoit.glasense.theme.GlasenseTheme.colors.contentVariant
        )
    }
}

@Composable
private fun NoCourseState(
    modifier: Modifier = Modifier,
    tableName: String,
    onAddCourse: () -> Unit,
    onImport: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .widthIn(max = com.imsx3d.classy.ui.theme.ClassyLayout.readingWidth)
            .fillMaxWidth()
            .settingsCard(colors.surfaceContainer)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.schedule_empty_name, tableName),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface
        )
        Text(
            text = stringResource(R.string.schedule_empty_name_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
        Button(
                colors = primaryFilledButtonColors(),
            onClick = onAddCourse,
            modifier = Modifier.fillMaxWidth().height(SleepyTheme.Buttons.ctaHeight),
            shape = SleepyTheme.Buttons.shape,
        ) {
            Text(stringResource(R.string.schedule_manual_first))
        }
        GlasenseButton(
            text = stringResource(R.string.schedule_go_manage),
            onClick = onImport,
            cta = true
        )
    }
}

@Composable
private fun EmptyState(
    modifier: Modifier = Modifier,
    onGoImport: () -> Unit = {},
    onCreateTable: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .widthIn(max = com.imsx3d.classy.ui.theme.ClassyLayout.readingWidth)
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PaperIllustration(PaperScene.Notebook)
        Text(
            text = stringResource(R.string.schedule_empty),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface
        )
        Text(
            text = stringResource(R.string.schedule_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
        Button(
            colors = primaryFilledButtonColors(),
            onClick = onGoImport,
            modifier = Modifier.fillMaxWidth().heightIn(min = SleepyTheme.Buttons.ctaHeight),
            shape = SleepyTheme.Buttons.shape,
        ) {
            Text(stringResource(R.string.schedule_empty_import), textAlign = TextAlign.Center)
        }
        androidx.compose.material3.TextButton(onClick = onCreateTable,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.schedule_empty_create_table), textAlign = TextAlign.Center)
        }
    }
}
