package com.imsx3d.classy.ui.component

import com.imsx3d.classy.ui.classy.ClassyShapes
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.boundsInRoot
import com.imsx3d.classy.util.GridHitRow
import com.imsx3d.classy.util.GridSelection
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.imsx3d.classy.diagnostics.accentBounds
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.pointer.pointerInput
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.glasenseM3Scheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.ConflictLayoutEngine
import com.imsx3d.classy.util.CourseColorUtil
import com.imsx3d.classy.util.CourseDisplayUtil
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.GridDayWindows
import com.imsx3d.classy.util.TimeTableUtils
import com.imsx3d.classy.util.ScheduleMoment
import com.imsx3d.classy.util.TimetableViewportPolicy
import kotlinx.coroutines.flow.filter
import java.time.LocalTime
import kotlin.math.abs

internal fun scheduleGridFitHeaderInset(expandedHeight: Int, currentHeight: Int, viewportStartsBelowHeader: Boolean): Int =
    if (viewportStartsBelowHeader && expandedHeight > 0) expandedHeight - currentHeight
    else expandedHeight.coerceAtLeast(0)

data class TimeSlot(
    val label: String,
    val start: LocalTime,
    val end: LocalTime,
    val displayStart: String,
    val displayEnd: String,
    val nodeStart: Int,
    val nodeEnd: Int
) {
    val timeString: String get() = "$displayStart-$displayEnd"

    val isPlaceholder: Boolean get() = label.isEmpty()
}

private fun isTodayColumn(
    day: Int,
    startDate: String,
    currentWeek: Int,
    todayDate: java.time.LocalDate
): Boolean = startDate.isNotBlank() && runCatching {
    DateUtils.isDateToday(DateUtils.dateOfWeek(startDate, currentWeek, day), todayDate)
}.getOrDefault(false)

@Composable
fun CardsGridView(
    courses: List<CourseEntity>,
    allCourses: List<CourseEntity> = courses,
    timeSlots: List<TimeSlot>,
    visibleDays: Set<Int> = (1..7).toSet(),
    showDate: Boolean = false,
    startDate: String = "",
    currentWeek: Int = 1,
    today: Int = DateUtils.todayDayOfWeek(),
    todayDate: java.time.LocalDate = java.time.LocalDate.now(),
    onCourseClick: (CourseEntity) -> Unit,
    modifier: Modifier = Modifier,
    greyDays: Set<Int> = emptySet(),
    greyMarks: Map<Int, String> = emptyMap(),
    topOverrides: Map<String, Long> = emptyMap(),
    onSetTopOverride: (String, Long?) -> Unit = { _, _ -> },
    rotationSteps: Map<String, Int> = emptyMap(),
    onRotationStep: (String, Int) -> Unit = { _, _ -> },
    timeJson: String? = null,
    rowHeightScale: Float = 1f,
    onRowHeightScaleChange: (Float) -> Unit = {},
    onRowHeightScaleFinished: (Boolean) -> Unit = {},
    pinchZoomEnabled: Boolean = false,
    interactionKey: Long = 0L,
    onQuickAdd: (GridSelection) -> Unit = {},
    onMoveCourse: (CourseEntity, GridSelection) -> Unit = { _, _ -> },
    onGestureActive: (Boolean) -> Unit = {},
    onDayClick: (Int) -> Unit = {},
    holidayName: String? = null,
    userInputEnabled: Boolean = true,
    previewViewport: Boolean = false,
    previewFocusCourseId: Long? = null,
    previewFocusAnyDay: Boolean = false,
    viewportStartsBelowHeader: Boolean = false,
    compactDayHeaders: Boolean = false,
    browseNarrowDays: Boolean = false,
    dayAnchor: Int = 0,
    onDayAnchorChange: (Int) -> Unit = {},
) {
    com.imsx3d.classy.util.NavigationTrace.begin("CardsGridView.compose")
    val originalDensity = LocalDensity.current
    val axisDensity = androidx.compose.ui.unit.Density(originalDensity.density,
        com.imsx3d.classy.util.GridTextPolicy.axisFontScale(originalDensity.fontScale))
    androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(
        originalDensity.density, com.imsx3d.classy.util.GridTextPolicy.fontScale(originalDensity.fontScale))) {
    val sharedCourseMeasurer = LocalCourseTextMeasurer.current ?: rememberTextMeasurer(cacheSize = 256)
    val membersByGroup = remember(courses) { courses.groupBy { it.groupId } }
    androidx.compose.runtime.CompositionLocalProvider(LocalCourseTextMeasurer provides sharedCourseMeasurer,
        LocalCourseGridReadOnly provides !userInputEnabled) {
    val interaction = remember(interactionKey, currentWeek) { GridCourseInteraction() }
    var selectedHeaderDay by rememberSaveable(interactionKey, currentWeek) { mutableStateOf<Int?>(null) }
    val dayHeaderPalette = if (compactDayHeaders && userInputEnabled && !previewViewport)
        com.imsx3d.classy.ui.theme.LocalDefaultUiPalette.current else null
    val pageVisible = LocalMainTabVisible.current
    LaunchedEffect(pageVisible) { if (!pageVisible) interaction.clear() }
    interaction.onAdd = onQuickAdd
    interaction.onMove = onMoveCourse
    androidx.activity.compose.BackHandler(enabled = pageVisible && interaction.selection != null) { interaction.clear() }
    LaunchedEffect(interaction.dragging) { onGestureActive(interaction.dragging) }
    LaunchedEffect(courses, timeSlots, visibleDays, rowHeightScale) { interaction.clear() }
    DisposableEffect(interaction) { onDispose { onGestureActive(false) } }
    val colors = glasenseM3Scheme()
    var prefVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        AppPrefs.changeBus.filter {
            it == AppPrefs.KEY_GRID_SCALE || it == AppPrefs.KEY_GRID_CORNER_RATIO ||
                it == AppPrefs.KEY_GRID_USE_ALIAS ||
                it == AppPrefs.KEY_COURSE_COLOR_STYLE || it == AppPrefs.KEY_COURSE_COLORLESS ||
                it == AppPrefs.KEY_GRID_ADAPTIVE_HEIGHT ||
                it == AppPrefs.KEY_GRID_AUTO_HIDE_EMPTY_EVENING ||
                it == AppPrefs.KEY_GRID_EVENING_START
        }.collect { prefVersion++ }
    }
    val context = LocalContext.current
    val adaptiveHeight = AppPrefs.isGridAdaptiveHeight(context)
    val autoHideEmptyEvening = AppPrefs.isGridAutoHideEmptyEvening(context)
    val eveningStart = TimetableViewportPolicy.parseEveningStart(
        AppPrefs.getGridEveningStart(context)
    )

    val visibleSlotResult = remember(
        allCourses,
        timeSlots,
        visibleDays,
        timeJson,
        autoHideEmptyEvening,
        eveningStart,
        prefVersion
    ) {
        TimetableViewportPolicy.selectVisibleSlots(
            allCourses = allCourses,
            timeSlots = timeSlots,
            visibleDays = visibleDays,
            timeJson = timeJson,
            autoHideEmptyEvening = false,
            eveningStart = eveningStart
        )
    }
    val baseSlots = visibleSlotResult.slots
    val renderPlan = remember(baseSlots, timeJson, courses) {
        if (timeJson != null) TimeTableUtils.buildRenderSlotPlan(courses, timeJson, baseSlots)
        else TimeTableUtils.RenderSlotPlan(baseSlots)
    }
    val renderSlots = renderPlan.slots
    val maxNode = renderSlots.maxOfOrNull { it.nodeEnd } ?: 12
    val availableDays = visibleDays.sorted()

    var expandedPlaceholders by remember { mutableStateOf(setOf<String>()) }
    fun togglePlaceholder(key: String) {
        expandedPlaceholders = if (key in expandedPlaceholders) expandedPlaceholders - key
        else expandedPlaceholders + key
    }

    fun slotIndexOf(node: Int): Int = renderSlots.indexOfFirst { it.nodeStart == node }

    val scale = AppPrefs.getGridScale(context)
    val cornerRatio = AppPrefs.getGridCornerRatio(context)
    val d = { v: Float -> (v * scale).dp }

    val reserveDayMark = availableDays.any { !greyMarks[it].isNullOrBlank() }
    val headerDensity = LocalDensity.current
    val backgroundLayout = com.imsx3d.classy.ui.classy.background.LocalBackgroundLayout.current
    val reportBackgroundLayout = com.imsx3d.classy.ui.classy.background.LocalBackgroundLayoutReporting.current
    val headH = with(headerDensity) {
        (14f * scale).sp.toDp() + (if (showDate) (12f * scale).sp.toDp() else 0.dp) +
            (if (reserveDayMark) (BADGE_SLOT_SP * scale).sp.toDp() else 0.dp)
    } + d(if (showDate) 12f else 8f)
    val axisMeasurer = sharedCourseMeasurer
    val axisTimeStyle = com.imsx3d.classy.ui.classy.ClassyType.footnote.copy(
        fontSize = (12 * scale).sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
    val axisTimeWidth = axisMeasurer.measure("23:59", axisTimeStyle, softWrap = false, density = axisDensity).size.width
    val timeW = maxOf(d(44f), with(headerDensity) { axisTimeWidth.toDp() } + d(4f))
    val labelContext = LocalContext.current
    val axisStyle = AppPrefs.getPeriodAxisStyle(labelContext)
    val dividerMode = AppPrefs.getGridDividerMode(labelContext)
    val knownTimes = remember(timeJson) { TimeTableUtils.parseNodes(timeJson.orEmpty()).associateBy { it.node } }
    val placeholderTextHeightDp = (with(headerDensity) { (11 * scale).sp.toDp() * 2 } + d(8f)).value
    val gapH = d(4f)
    val gapW = d(4f)

    val gridBgShape = com.nevoit.glasense.theme.GlasenseTheme.specs.cardShape

    Box(
        modifier = modifier.traceMeasure("CardsGridView")
            .fillMaxSize()
            .background(Color.Transparent, gridBgShape)
            .padding(d(8f))
    ) {
        BoxWithConstraints(modifier = Modifier.traceMeasure("CardsGridView.constraints").fillMaxSize()) {
            com.imsx3d.classy.util.NavigationTrace.begin("CardsGridView.constraintsContent")
            if (previewViewport && maxHeight < headH) {
                com.imsx3d.classy.util.NavigationTrace.end()
                return@BoxWithConstraints
            }
            LocalGridConstraintObserver.current?.let { observer -> SideEffect { observer() } }
            val navExtra = LocalNavExtraBottomPadding.current
            val clock = rememberCourseClock()
            val initialDay = clock.dayOfWeek.value.takeIf { day ->
                day in visibleDays && isTodayColumn(day, startDate, currentWeek, clock.toLocalDate())
            } ?: availableDays.firstOrNull() ?: 0
            val dayCapacity = if (browseNarrowDays && userInputEnabled && !previewViewport) {
                GridDayWindows.capacity(maxWidth.value, timeW.value, gapW.value, originalDensity.fontScale, availableDays.size)
            } else availableDays.size
            val dayPages = remember(availableDays, dayCapacity) { GridDayWindows.pages(availableDays, dayCapacity) }
            val dayPage = GridDayWindows.pageOf(dayPages, dayAnchor.takeIf { it in visibleDays } ?: initialDay)
            val sortedDays = dayPages[dayPage]
            val dayCount = sortedDays.size
            val dayToolbarHeight = if (dayPages.size > 1) 48.dp else 0.dp
            val fitViewport = LocalScheduleGridViewport.current
            val fitHeaderInset = with(headerDensity) {
                (fitViewport?.expandedHeight ?: 0).toDp()
            }
            val availableGridHeight = (maxHeight - fitHeaderInset - headH - gapH - navExtra - dayToolbarHeight)
                .value
                .coerceAtLeast(0f)
            val gridWidthPx = constraints.maxWidth
            val wideViewport = maxWidth >= 600.dp
            val eveningRuns = remember(renderSlots, courses, timeJson, autoHideEmptyEvening, eveningStart) {
                TimetableViewportPolicy.emptyEveningRuns(renderSlots,
                    courses.map { ScheduleMoment.lesson(it, timeJson.orEmpty()) }, autoHideEmptyEvening, eveningStart)
            }
            val foldedRuns = remember(eveningRuns, renderSlots, expandedPlaceholders) { eveningRuns.filter { renderSlots[it.first].timeString !in expandedPlaceholders } }
            val lessons = remember(courses, timeJson) { courses.map { ScheduleMoment.lesson(it, timeJson.orEmpty()) } }
            val compressedWeights = remember(renderPlan, renderSlots, lessons, autoHideEmptyEvening, eveningStart) {
                (renderPlan.slotWeights ?: List(renderSlots.size) { 1f }).mapIndexed { i, weight ->
                    renderSlots.getOrNull(i)?.let { slot ->
                        TimetableViewportPolicy.compressEveningWeight(weight, slot, lessons, autoHideEmptyEvening, eveningStart)
                    } ?: weight
                }
            }
            val targetColW = (maxWidth - timeW - gapW * (dayCapacity + 1)) / dayCapacity.coerceAtLeast(1)
            val animatedColW by androidx.compose.animation.core.animateFloatAsState(
                targetColW.value, com.imsx3d.classy.ui.classy.ClassyMotion.travel.spec(), label = "dayColumnWidth")
            val colW = if (dayPages.size > 1) targetColW else animatedColW.dp
            val originalRowHeight = if (wideViewport) TimetableViewportPolicy.wideRowHeightDp(
                availableGridHeight, compressedWeights, scale
            ) else TimetableViewportPolicy.baseRowHeightDp(
                adaptive = adaptiveHeight,
                fitRowHeightDp = TimetableViewportPolicy.fitRowHeightDp(
                    availableGridHeightDp = availableGridHeight,
                    slotWeights = renderPlan.slotWeights,
                    slotCount = renderSlots.size,
                    contentScale = scale
                ),
                contentScale = scale
            )
            val baseRowHeight = TimetableViewportPolicy.proportionedAutoRowHeightDp(
                adaptiveHeight, originalRowHeight, colW.value, scale)
            val requestedRowHeightDp = TimetableViewportPolicy.manualRowHeightDp(
                baseRowHeightDp = baseRowHeight,
                verticalScale = rowHeightScale,
                minRowHeightDp = TimetableViewportPolicy.MIN_ROW_DP * scale.coerceIn(0.7f, 1.3f),
                maxRowHeightDp = maxOf(TimetableViewportPolicy.MAX_ROW_DP * scale.coerceIn(0.7f, 1.3f), baseRowHeight)
            )
            val readableAxisHeight = with(axisDensity) {
                (13 * scale).sp.toDp() + (11 * scale).sp.toDp() * 2
            } + d(8f)
            val rowH = maxOf(requestedRowHeightDp.dp, readableAxisHeight)
            val rowHeightDp = rowH.value
            val haptics = com.imsx3d.classy.ui.classy.rememberClassyHaptics()
            var timesThreshold by remember { mutableStateOf(rowHeightScale >= 1.3f) }

            val effectiveWeights: List<Float>? = remember(renderPlan, renderSlots, expandedPlaceholders, foldedRuns,
                rowHeightDp, placeholderTextHeightDp, axisDensity, scale) {
                val base = renderPlan.slotWeights ?: List(renderSlots.size) { 1f }
                base.mapIndexed { i, w ->
                    val slot = renderSlots.getOrNull(i)
                    if (slot != null && slot.isPlaceholder && slot.timeString in expandedPlaceholders) {
                        maxOf(
                            w,
                            TimeTableUtils.placeholderExpandedWeight(
                                rowHeightDp = rowHeightDp,
                                gapDp = TimetableViewportPolicy.ROW_GAP_DP,
                                requiredTextHeightDp = placeholderTextHeightDp
                            )
                        )
                    } else if (foldedRuns.any { i in it && i != it.first }) 0f
                    else if (foldedRuns.any { i == it.first }) {
                        maxOf(.7f, with(axisDensity) { (24 * scale).sp.toDp().value } / rowHeightDp)
                    } else if (slot != null) w
                    else w
                }
            }

            fun yOfRows(r: Float): Dp {
                val ws = effectiveWeights ?: return rowH * r
                var acc = 0f
                val full = r.toInt().coerceAtMost(ws.size)
                for (i in 0 until full) acc += ws[i]
                if (full < ws.size && r > full) acc += ws[full] * (r - full)
                return rowH * acc
            }
            fun rowHeightAt(i: Int): Dp = rowH * (effectiveWeights?.getOrNull(i) ?: 1f)
            fun courseSpan(course: CourseEntity, index: Int): Pair<Dp, Dp> {
                val fractional = if (course.ownTime) TimeTableUtils.timeToFractionalRows(
                    course.startTime, course.endTime, renderSlots
                ) else null
                if (fractional != null) {
                    val top = yOfRows(fractional.first)
                    return top to ((yOfRows(fractional.second) - top).coerceAtLeast(rowH * .3f) - gapH)
                }
                val steps = course.step.coerceIn(1, renderSlots.size - index)
                val top = yOfRows(index.toFloat())
                return top to (yOfRows((index + steps).toFloat()) - top - gapH)
            }

            val gridH = yOfRows(renderSlots.size.coerceAtLeast(1).toFloat())

            val density = LocalDensity.current
            LaunchedEffect(maxWidth, maxHeight, density.density, density.fontScale) {
                interaction.clear()
            }
            interaction.days = sortedDays
            interaction.left = with(density) { (timeW + gapW).toPx() }
            interaction.width = with(density) { colW.toPx() }
            interaction.gap = with(density) { gapW.toPx() }
            interaction.rows = renderSlots.mapIndexed { index, slot ->
                GridHitRow(if (slot.isPlaceholder || foldedRuns.any { index in it && it.count()>1 }) null else slot.nodeStart,
                    with(density) { yOfRows(index.toFloat()).toPx() },
                    with(density) { (yOfRows((index + 1).toFloat()) - gapH).toPx() },
                    edge = !slot.isPlaceholder && slot.nodeStart !in 1..TimeTableUtils.maxStandardNode(timeJson ?: ""))
            }
            val actualToday = LocalCourseClockOverride.current?.toLocalDate() ?: todayDate
            val currentRow = remember(clock, renderSlots) {
                val time = clock.toLocalTime().toSecondOfDay() / 60f
                com.imsx3d.classy.util.GridTextPolicy.liveRow(time, renderSlots.map { slot ->
                    slot.start.toSecondOfDay() / 60f to slot.end.toSecondOfDay() / 60f
                })
            }
            val leadRow = ((currentRow ?: 0f) - 1f).coerceAtLeast(0f)
            val isCurrentWeek = isTodayColumn(clock.dayOfWeek.value, startDate, currentWeek, clock.toLocalDate())
            val viewportHeight = (maxHeight - headH - gapH).coerceAtLeast(0.dp)
            val focus = if (previewViewport && (isCurrentWeek || previewFocusAnyDay)) courses.firstOrNull {
                it.id == previewFocusCourseId && (previewFocusAnyDay || it.day == clock.dayOfWeek.value) && it.day in visibleDays
            } else null
            val focusIndex = focus?.let { slotIndexOf(it.startNode) }?.takeIf { it >= 0 }
            val previewRow = focusIndex ?: currentRow?.toInt() ?: 0
            val previewLead = yOfRows((previewRow - 1).coerceAtLeast(0).toFloat())
            val previewTarget = if (!isCurrentWeek && !previewFocusAnyDay) 0.dp else if (focus != null && focusIndex != null) {
                val (top, height) = courseSpan(focus, focusIndex)
                val beforeCourse = minOf(previewLead, top)
                if (top + height - beforeCourse <= viewportHeight) beforeCourse else top
            } else if (rowHeightAt(previewRow) * 2 <= viewportHeight) previewLead else yOfRows(previewRow.toFloat())
            val initialScroll = with(density) {
                if (previewViewport) previewTarget.roundToPx()
                else if (isCurrentWeek) yOfRows(leadRow).toPx().toInt() else 0
            }
            val scrollState = rememberScrollState(initial = initialScroll)
            if (previewViewport) LaunchedEffect(clock.toLocalDate(), currentWeek, initialScroll, previewFocusCourseId, timeJson) {
                scrollState.scrollTo(initialScroll)
            }
            val axisViewportHeight = with(density) { viewportHeight.roundToPx() }
            val previewTop = if (previewViewport) with(density) { scrollState.value.toDp() } else 0.dp
            val previewBottom = previewTop + viewportHeight
            fun axisRowVisible(index: Int): Boolean {
                if (!previewViewport) return true
                val top = with(density) { yOfRows(index.toFloat()).roundToPx() } - scrollState.value
                val bottom = top + with(density) { rowHeightAt(index).roundToPx() }
                return top >= 0 && bottom <= axisViewportHeight
            }
            val chrome = LocalScheduleChrome.current
            val chromeScroll = remember(chrome) {
                object : NestedScrollConnection {
                    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                        if (source == NestedScrollSource.UserInput && kotlin.math.abs(consumed.y) > 2f) {
                            chrome?.collapsed = consumed.y < 0f
                        }
                        return Offset.Zero
                    }
                }
            }
            LaunchedEffect(scrollState, chrome, pageVisible) {
                if (pageVisible) androidx.compose.runtime.snapshotFlow { scrollState.value }.collect { offset ->
                    if (offset == 0) chrome?.collapsed = false
                }
            }
            DisposableEffect(chrome) { onDispose { chrome?.collapsed = false; chrome?.dragging = false } }
            LaunchedEffect(interaction.dragging) { chrome?.dragging = interaction.dragging }
            var viewportCoordinates by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
            val dragBottomInset by rememberUpdatedState(with(density) { navExtra.toPx() })
            LaunchedEffect(interaction.dragging, pageVisible) {
                if (!pageVisible || !interaction.dragging) return@LaunchedEffect
                var previous = withFrameNanos { it }
                while (interaction.dragging) {
                    val now = withFrameNanos { it }
                    val elapsed = ((now - previous) / 1_000_000_000f).coerceAtMost(.05f)
                    previous = now
                    val y = interaction.pointerRoot?.y ?: continue
                    val bounds = viewportCoordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: continue
                    val usableBottom = bounds.bottom - dragBottomInset
                    val edge = minOf(with(density) { 48.dp.toPx() }, (usableBottom - bounds.top) / 2f)
                    if (edge <= 0f) continue
                    val speed = when {
                        y < bounds.top + edge -> -((bounds.top + edge - y) / edge).coerceIn(0f, 1f)
                        y > usableBottom - edge -> ((y - usableBottom + edge) / edge).coerceIn(0f, 1f)
                        else -> 0f
                    }
                    if (speed != 0f) {
                        scrollState.scrollBy(speed * with(density) { 360.dp.toPx() } * elapsed)
                        interaction.refreshPointer()
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (viewportStartsBelowHeader && fitViewport != null) Modifier.layout { child, bounds ->
                        val viewport = (bounds.maxHeight - fitViewport.height).coerceAtLeast(0)
                        val measured = child.measure(bounds.copy(minHeight = viewport, maxHeight = viewport))
                        layout(measured.width, bounds.maxHeight) { measured.placeRelative(0, 0) }
                    } else Modifier)
                    .onPlaced { viewportCoordinates = it }
                    .then(
                        if (pinchZoomEnabled && pageVisible && userInputEnabled) Modifier.verticalResizeGesture(
                            interaction = interaction,
                            baseRowHeightDp = baseRowHeight,
                            minRowHeightDp = maxOf(readableAxisHeight.value, TimetableViewportPolicy.MIN_ROW_DP * scale),
                            currentRowHeightDp = rowHeightDp,
                            contentScale = scale,
                            onRowHeightScaleChange = { value ->
                                val nextScale = value
                                if ((nextScale >= 1.3f) != timesThreshold) {
                                    timesThreshold = nextScale >= 1.3f
                                    haptics.emit(com.imsx3d.classy.ui.classy.ClassyHaptic.Threshold)
                                }
                                onRowHeightScaleChange(nextScale)
                            },
                            onFinished = onRowHeightScaleFinished
                        ) else Modifier
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                ) {
                if (dayPages.size > 1) {
                    val firstDay = DateUtils.localizedDay(sortedDays.first(), labelContext)
                    val lastDay = DateUtils.localizedDay(sortedDays.last(), labelContext)
                    val rangeLabel = if (sortedDays.size == 1) firstDay
                        else stringResource(R.string.schedule_day_window_range, firstDay, lastDay)
                    GridDayWindowToolbar(dayPage, dayPages.size, rangeLabel, !interaction.dragging) { targetPage ->
                        interaction.clear()
                        onDayAnchorChange(dayPages[targetPage].first())
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(headH).onPlaced { if(reportBackgroundLayout()) backgroundLayout?.days(it) },
                    horizontalArrangement = Arrangement.spacedBy(gapW),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(timeW))
                    for (day in sortedDays) {
                        val dateStr = if (showDate && startDate.isNotBlank()) {
                            try {
                                val ds = DateUtils.dateOfWeek(startDate, currentWeek, day)
                                DateUtils.shortDate(ds)
                            } catch (_: Exception) { null }
                        } else null
                        val isToday = isTodayColumn(day, startDate, currentWeek, actualToday)
                        val isSelected = selectedHeaderDay == day
                        val dayModifier = Modifier.width(colW).fillMaxHeight().testTag("grid-day-$day")
                            .semantics { selected = isSelected }
                        val openDay = { selectedHeaderDay = day; onDayClick(day) }
                        if (dayHeaderPalette != null) {
                            DefaultGridDayHead(DateUtils.localizedDay(day, labelContext), dateStr,
                                greyMarks[day], reserveDayMark, isToday, day in greyDays, isSelected,
                                day, colW, scale, dayHeaderPalette, dayModifier, openDay)
                        } else {
                            DayHeadCell(
                                day = day,
                                isToday = isToday,
                                isGrey = day in greyDays,
                                mark = greyMarks[day],
                                reserveMark = reserveDayMark,
                                cellWidth = colW,
                                courseCount = courses.count { it.day == day },
                                dateStr = dateStr,
                                scale = scale,
                                cornerRatio = cornerRatio,
                                isSelected = isSelected,
                                modifier = dayModifier,
                                onClick = openDay.takeIf { userInputEnabled },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(gapH))

                Column(Modifier.fillMaxWidth().weight(1f)
                    .testTag(if (previewViewport) "studio-preview-grid" else "schedule-grid-scroll").onPlaced {
                    if(reportBackgroundLayout()) backgroundLayout?.axis(it,with(headerDensity) { timeW.toPx() })
                }.nestedScroll(chromeScroll)
                    .verticalScroll(scrollState, enabled = (userInputEnabled || previewViewport) && !interaction.dragging)) {
                val page = remember { CourseGridPage() }
                LocalCourseGridPageObserver.current?.let {observer -> SideEffect {observer(page)}}
                val textCache = LocalGridPageTextCache.current ?: rememberGridPageTextCache()
                val scenePreview = com.imsx3d.classy.ui.classy.background.LocalScheduleScenePreview.current
                androidx.compose.runtime.CompositionLocalProvider(LocalCourseGridPage provides if(scenePreview==null) page else null,
                    LocalGridPageTextCache provides textCache) {
                Box(modifier = Modifier.fillMaxWidth().height(gridH)
                    .then(if(scenePreview==null) Modifier.courseGridPage(page, fadeTop = !previewViewport) {scrollState.value} else Modifier)
                    .onPlaced {
                        interaction.grid = it
                    }
                    .pointerInput(interaction, userInputEnabled) {
                        if (userInputEnabled) detectTapGestures(onTap = interaction::select)
                    }
                    .pointerInput(interaction) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                if (event.changes.count { it.pressed } > 1) interaction.clear()
                            }
                        }
                    }
                ) {
                    renderSlots.forEachIndexed { index, slot ->
                        if (foldedRuns.any { index in it }) return@forEachIndexed
                        val previous = renderSlots.getOrNull(index-1)
                        if (com.imsx3d.classy.util.ScheduleTimeLabels.divider(dividerMode,
                                previous?.let { knownTimes[it.nodeStart]?.start }, knownTimes[slot.nodeStart]?.start, index)) {
                            val lineColor=colors.onSurface.copy(alpha = if (com.nevoit.glasense.theme.GlasenseTheme.darkTheme) .08f else .10f)
                            GridPageCanvas(inputs = lineColor, modifier = Modifier.offset(x = timeW, y = yOfRows(index.toFloat()))
                                .width((colW+gapW)*dayCount).height(.5.dp)) {drawRect(lineColor)}
                        }
                    }
                    sortedDays.forEachIndexed { index, day ->
                        if (isTodayColumn(day, startDate, currentWeek, clock.toLocalDate())) {
                            if (com.imsx3d.classy.BuildConfig.DEBUG && LocalDebugTodayBand.current)
                                GridPageCanvas(inputs = colors.primary, modifier = Modifier.offset(x = timeW + gapW + (colW + gapW) * index).width(colW).height(gridH)) {
                                    drawRect(colors.primary.copy(alpha=.055f))
                                }
                            currentRow?.let { row ->
                                val occupied = courses.any { course -> course.day == day &&
                                    com.imsx3d.classy.util.ScheduleMoment.lesson(course,timeJson.orEmpty())?.let {
                                        clock.toLocalTime() >= it.start && clock.toLocalTime() < it.end
                                    } == true }
                                if (!occupied) Box(Modifier.offset(x = timeW + gapW + (colW + gapW) * index, y = yOfRows(row))
                                    .width(colW).height(2.dp).background(
                                        com.imsx3d.classy.ui.classy.LocalSceneAccent.current?.color(
                                            com.imsx3d.classy.ui.classy.AccentRole.Time,
                                            listOf(com.imsx3d.classy.ui.classy.ClassyTheme.colors.page),3f)?.color ?: colors.primary))
                            }
                        }
                    }
                    for ((i, slot) in renderSlots.withIndex()) {
                        if (!axisRowVisible(i)) continue
                        if (foldedRuns.any { i in it && i != it.first }) continue
                        val folded = foldedRuns.firstOrNull { i == it.first }
                        if (folded != null && folded.count() > 1) {
                            val last = renderSlots[folded.last]
                            val summary = stringResource(R.string.schedule_empty_period_range,
                                slot.label, last.label, slot.displayStart)
                            val ink = com.imsx3d.classy.ui.classy.background.rememberSceneText("axis.empty.${slot.nodeStart}")
                            Box(Modifier.offset(y = yOfRows(i.toFloat())).fillMaxWidth()
                                .height(rowHeightAt(i)).then(if (userInputEnabled) Modifier.noRippleClickable {
                                    togglePlaceholder(slot.timeString)
                                } else Modifier),
                                contentAlignment = Alignment.CenterStart) {
                                Text(summary, modifier = Modifier.then(ink?.boundsModifier ?: Modifier),
                                    style = com.imsx3d.classy.ui.classy.ClassyType.caption.copy(shadow = ink?.ink?.shadow),
                                    color = ink?.ink?.color ?: colors.onSurface)
                            }
                            continue
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeightAt(i) - gapH)
                                .offset(y = yOfRows(i.toFloat())),
                            horizontalArrangement = Arrangement.spacedBy(gapW),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val phFitsText = if (!slot.isPlaceholder) true else {
                                TimeTableUtils.placeholderTextFits(
                                    rowWeight = effectiveWeights?.getOrNull(i) ?: 1f,
                                    rowHeightDp = rowHeightDp,
                                    gapDp = TimetableViewportPolicy.ROW_GAP_DP,
                                    requiredTextHeightDp = placeholderTextHeightDp
                                )
                            }
                            androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides axisDensity) {
                            SingleTimeHeadCell(
                                slot = slot,
                                scale = scale,
                                modifier = Modifier.width(timeW).fillMaxHeight(),
                                cornerRatio = cornerRatio,
                                textFits = phFitsText,
                                showTimes = rowHeightScale >= 1.3f || wideViewport,
                                axisStyle = axisStyle,
                                compressed = folded != null,
                                hasTime = slot.isPlaceholder || knownTimes.containsKey(slot.nodeStart),
                                breakMinutes = renderSlots.drop(i + 1).firstOrNull { !it.isPlaceholder }?.let {
                                    java.time.Duration.between(slot.end, it.start).toMinutes().coerceAtLeast(0).toInt()
                                },
                                onToggleExpand = if (userInputEnabled && slot.isPlaceholder && !phFitsText) {
                                    { togglePlaceholder(slot.timeString) }
                                } else null
                            )
                            }
                            for (day in sortedDays) {
                                Spacer(modifier = Modifier.width(colW).fillMaxHeight())
                            }
                        }
                    }

                    val context = LocalContext.current
                    val conflictStyle = AppPrefs.getConflictStyle(context)
                    fun setTopOverride(key: String, courseId: Long?) = onSetTopOverride(key, courseId)

                    val defaultTopMap by AppPrefs.conflictDefaultTopFlow(context).collectAsState(
                        initial = AppPrefs.getConflictDefaultTop(context)
                    )

                    val clusters = remember(courses, timeJson) { ConflictLayoutEngine.findClusters(courses, timeJson) }
                    val clusteredIds = remember(clusters) { clusters.flatMap { c -> c.courses.map { it.id } }.toSet() }

                    for (cluster in clusters) {
                        if (cluster.day !in sortedDays) continue
                        val inGrid = cluster.courses.filter {
                            slotIndexOf(it.startNode) >= 0
                        }
                        if (inGrid.isEmpty()) continue
                        val anchor = cluster.courses.first()
                        val dayIdx = sortedDays.indexOf(cluster.day)
                        val cardX = timeW + gapW + (colW + gapW) * dayIdx
                        val anchorFrac = if (anchor.ownTime && anchor.startTime.isNotBlank() && anchor.endTime.isNotBlank()) {
                            TimeTableUtils.timeToFractionalRows(anchor.startTime, anchor.endTime, renderSlots)?.first
                        } else null
                        val anchorRow = anchorFrac ?: slotIndexOf(anchor.startNode).coerceAtLeast(0).toFloat()
                        val cardY = yOfRows(anchorRow)
                        val clusterKey = ConflictLayoutEngine.conflictClusterKey(cluster)

                        ConflictClusterCard(
                            cluster = cluster,
                            style = conflictStyle,
                            topOverrideId = topOverrides[clusterKey] ?: defaultTopMap[clusterKey],
                            onPickTop = { id -> setTopOverride(clusterKey, id) },
                            rotationStep = rotationSteps[clusterKey],
                            onRotate = {
                                onRotationStep(clusterKey, (rotationSteps[clusterKey] ?: 0) + 1)
                            },
                            onPickFromBadge = { layerPos ->
                                onRotationStep(clusterKey, layerPos)
                            },
                            onCourseClick = { interaction.clear(); onCourseClick(it) },
                            courseGesture = { if (userInputEnabled) Modifier.courseYield(it, interaction).courseDrag(it, interaction) else Modifier },
                            colW = colW,
                            rowH = rowH,
                            maxNode = maxNode,
                            timeSlots = renderSlots,
                            spanDpOf = { from, to -> yOfRows(to) - yOfRows(from) },
                            timeW = timeW,
                            gapW = gapW,
                            gapH = gapH,
                            isGrey = cluster.day in greyDays,
                            modifier = Modifier.offset(x = cardX, y = cardY),
                            previewViewport = if (previewViewport) (previewTop - cardY)..(previewBottom - cardY) else null,
                        )
                    }

                    for (course in courses) {
                        if (course.day !in sortedDays) continue
                        if (previewViewport && LocalCompletedGridMode.current(course) == com.imsx3d.classy.util.CompletedGridMode.Hide) continue
                        val nodeIdx = slotIndexOf(course.startNode)
                        if (nodeIdx < 0) continue
                        if (course.id in clusteredIds) continue
                        val dayIdx = sortedDays.indexOf(course.day)
                        val cardX = timeW + gapW + (colW + gapW) * dayIdx
                        val (top, height) = courseSpan(course, nodeIdx)
                        val cardY = if (previewViewport) maxOf(top, previewTop) else top
                        val cardH = if (previewViewport) minOf(top + height, previewBottom) - cardY else height
                        if (previewViewport && cardH < 32.dp) continue

                        val cardModifier = remember(course, interaction, userInputEnabled, cardX, cardY, colW, cardH) {
                            Modifier.offset(x = cardX, y = cardY).width(colW).height(cardH)
                                .then(if (userInputEnabled) Modifier.courseYield(course, interaction).courseDrag(course, interaction) else Modifier)
                        }
                        CourseOverlayCard(
                            course = course,
                            onClick = { interaction.clear(); onCourseClick(course) },
                            modifier = cardModifier,
                            isGrey = course.day in greyDays,
                            scale = scale,
                            cornerRatio = cornerRatio,
                            groupRows = membersByGroup.getValue(course.groupId),
                            fixedCell = with(density) {
                                androidx.compose.ui.unit.IntSize(
                                    colW.roundToPx().coerceIn(0, gridWidthPx),
                                    cardH.roundToPx().coerceIn(0, gridH.roundToPx().coerceAtLeast(0))
                                )
                            }
                        )
                    }
                    if (courses.isEmpty() && !holidayName.isNullOrBlank()) Text(holidayName,
                        modifier = Modifier.align(Alignment.Center), style = MaterialTheme.typography.headlineMedium,
                        color = colors.onSurface)
                    GridSelectionOverlay(interaction)
                }
                }
                    if (navExtra > 0.dp) Spacer(modifier = Modifier.height(navExtra))
                    ScheduleGridScrollTail()
                }
                }
            }
            com.imsx3d.classy.util.NavigationTrace.end()
        }
    }
    }
    com.imsx3d.classy.util.NavigationTrace.end()
}
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun GridDayWindowToolbar(page: Int, pageCount: Int, rangeLabel: String, enabled: Boolean, onPageChange: (Int) -> Unit) {
    val ink = com.imsx3d.classy.ui.classy.ClassyTheme.colors.contentPrimary
    val controlColors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
        contentColor = ink, disabledContentColor = ink.copy(alpha = .38f))
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalRippleConfiguration provides
        androidx.compose.material3.RippleConfiguration(color = ink)) {
    Row(Modifier.fillMaxWidth().height(48.dp).testTag("grid-day-window-toolbar"),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onPageChange(page - 1) }, enabled = enabled && page > 0,
            colors = controlColors,
            modifier = Modifier.size(48.dp).testTag("grid-day-window-earlier")) {
            Icon(Icons.Outlined.ChevronLeft, stringResource(R.string.schedule_earlier_days))
        }
        Text(rangeLabel, modifier = Modifier.width(96.dp), textAlign = TextAlign.Center,
            style = com.imsx3d.classy.ui.classy.ClassyType.footnote,
            color = com.imsx3d.classy.ui.classy.ClassyTheme.colors.contentSecondary)
        IconButton(onClick = { onPageChange(page + 1) }, enabled = enabled && page < pageCount - 1,
            colors = controlColors,
            modifier = Modifier.size(48.dp).testTag("grid-day-window-later")) {
            Icon(Icons.Outlined.ChevronRight, stringResource(R.string.schedule_later_days))
        }
    }
    }
}

private fun Modifier.verticalResizeGesture(
    interaction: GridCourseInteraction,
    minRowHeightDp: Float,
    baseRowHeightDp: Float,
    currentRowHeightDp: Float,
    contentScale: Float,
    onRowHeightScaleChange: (Float) -> Unit,
    onFinished: (Boolean) -> Unit,
): Modifier = composed {
    val pixelDensity by rememberUpdatedState(LocalDensity.current.density)
    val latestBaseRowHeight by rememberUpdatedState(baseRowHeightDp)
    val latestRowHeight by rememberUpdatedState(currentRowHeightDp)
    val latestScale by rememberUpdatedState(contentScale)
    val latestOnChange by rememberUpdatedState(onRowHeightScaleChange)
    val latestOnFinished by rememberUpdatedState(onFinished)
    pointerInput(interaction, minRowHeightDp, contentScale) {
        awaitEachGesture {
            val pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial
            awaitFirstDown(requireUnconsumed = false, pass = pass)
            var startVerticalSpan: Float? = null
            var startHorizontalSpan = 0f
            var startRowHeight = latestRowHeight
            var baseRowHeight = latestBaseRowHeight
            var locked = false
            var completed = false
            try {
                do {
                    val event = awaitPointerEvent(pass)
                    if (event.changes.any { it.isConsumed }) break
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.size > 2) break
                    if (pressed.size < 2 && startVerticalSpan != null) {
                        completed = event.changes.any { it.previousPressed && !it.pressed }
                        break
                    }
                    if (pressed.size == 2) {
                        val first = pressed[0].position
                        val second = pressed[1].position
                        val verticalSpan = abs(first.y - second.y) / pixelDensity
                        val horizontalSpan = abs(first.x - second.x) / pixelDensity
                        if (startVerticalSpan == null) {
                            startVerticalSpan = verticalSpan.coerceAtLeast(1f)
                            startHorizontalSpan = horizontalSpan
                            startRowHeight = latestRowHeight
                            baseRowHeight = latestBaseRowHeight
                        }
                        val initialSpan = checkNotNull(startVerticalSpan)
                        if (!locked && TimetableViewportPolicy.locksVerticalResize(initialSpan,
                                verticalSpan, startHorizontalSpan, horizontalSpan)) locked = true
                        if (locked) {
                            val safeScale = latestScale.coerceIn(.7f, 1.3f)
                            val rowHeight = TimetableViewportPolicy.rowHeightFromVerticalSpan(startRowHeight,
                                initialSpan, verticalSpan, minRowHeightDp,
                                maxOf(TimetableViewportPolicy.MAX_ROW_DP * safeScale, startRowHeight))
                            latestOnChange(rowHeight / baseRowHeight.coerceAtLeast(1f))
                            event.changes.forEach { it.consume() }
                        } else {
                            val verticalDelta = abs(verticalSpan - initialSpan)
                            val horizontalDelta = abs(horizontalSpan - startHorizontalSpan)
                            if (horizontalDelta >= TimetableViewportPolicy.VERTICAL_GESTURE_THRESHOLD_DP &&
                                horizontalDelta > verticalDelta * TimetableViewportPolicy.VERTICAL_DOMINANCE_RATIO) {
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                } while (event.changes.any { it.pressed })
            } finally {
                if (locked) latestOnFinished(completed)
            }
        }
    }
}



@Composable
private fun SingleTimeHeadCell(slot: TimeSlot, scale: Float = 1f, modifier: Modifier = Modifier, cornerRatio: Float = 1f,
    textFits: Boolean = true, showTimes: Boolean = false,
    axisStyle: com.imsx3d.classy.util.PeriodAxisStyle = com.imsx3d.classy.util.PeriodAxisStyle.NumberFirst,
    hasTime: Boolean = true, compressed: Boolean = false,
    breakMinutes: Int? = null, onToggleExpand: (() -> Unit)? = null) {
    val colors = glasenseM3Scheme()
    val sd = { v: Float -> (v * scale).dp }
    val sceneText = com.imsx3d.classy.ui.classy.background.rememberSceneText("axis.${slot.label}-${slot.displayStart}")
    val sceneInk = sceneText?.ink
    val readOnly = LocalCourseGridReadOnly.current
    val isPh = slot.isPlaceholder
    val periodDescription = stringResource(R.string.period_format_node, slot.label)
    var showPeriod by remember { mutableStateOf(false) }
    if (showPeriod && LocalMainTabVisible.current) androidx.compose.material3.AlertDialog(onDismissRequest = { showPeriod = false },
        title = { Text(periodDescription) }, text = { Text(if (breakMinutes == null) slot.timeString else
            stringResource(R.string.schedule_period_info, slot.label, slot.timeString, breakMinutes)) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { showPeriod = false }) {
            Text(stringResource(R.string.schedule_usage_done))
        } })
    val phCollapsed = isPh && !textFits
    Column(
        modifier = modifier.traceMeasure("SingleTimeHeadCell")
            .padding(horizontal = sd(1f))
            .then(if (readOnly) Modifier else Modifier.noRippleClickable {
                if (onToggleExpand != null) onToggleExpand() else showPeriod = true
            }),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (phCollapsed) {
            Text(
                text = "＋",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp,
                    fontSize = (13 * scale).sp,
                    lineHeight = (15 * scale).sp
                ),
                color = colors.onSurfaceVariant.copy(alpha = 0.45f),
                maxLines = 1
            )
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                com.imsx3d.classy.util.NavigationTrace.begin("SingleTimeHeadCell.constraintsContent")
                val measurer = LocalCourseTextMeasurer.current ?: rememberTextMeasurer()
                val density = LocalDensity.current
                val timeFirst = axisStyle == com.imsx3d.classy.util.PeriodAxisStyle.TimeFirst ||
                    axisStyle == com.imsx3d.classy.util.PeriodAxisStyle.TimeOnly
                val mainStyle = com.imsx3d.classy.ui.classy.ClassyType.footnote.copy(
                    fontSize = (12*scale).sp, fontWeight = FontWeight.SemiBold, shadow = sceneInk?.shadow)
                val timeStyle = (if(timeFirst) mainStyle else com.imsx3d.classy.ui.classy.ClassyType.caption.copy(fontSize=(11*scale).sp))
                    .copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, shadow = sceneInk?.shadow)
                val smaller = timeStyle.copy(fontSize = (10*scale).sp)
                val limit = with(density) { maxWidth.toPx() }
                fun fits(style: androidx.compose.ui.text.TextStyle) = listOf(slot.displayStart,slot.displayEnd).all {
                    measurer.measure(it,style,softWrap=false,maxLines=1).size.width <= limit
                }
                val availableHeight = with(density) { maxHeight.toPx() }
                com.imsx3d.classy.util.NavigationTrace.begin("SingleTimeHeadCell.textMeasure")
                val numberHeight = measurer.measure(slot.label,mainStyle,maxLines=1).size.height
                fun baseHeight(style: androidx.compose.ui.text.TextStyle): Int =
                    measurer.measure(slot.displayStart,style,maxLines=1).size.height +
                        if(axisStyle == com.imsx3d.classy.util.PeriodAxisStyle.TimeOnly || isPh) 0 else numberHeight
                val normalFits = fits(timeStyle) && baseHeight(timeStyle) <= availableHeight
                val smallFits = fits(smaller) && baseHeight(smaller) <= availableHeight
                val endStyle = if(normalFits) timeStyle else smaller
                val endFits = baseHeight(endStyle) + measurer.measure(slot.displayEnd,endStyle,maxLines=1).size.height <= availableHeight
                com.imsx3d.classy.util.NavigationTrace.end()
                val label = com.imsx3d.classy.util.ScheduleTimeLabels.axis(
                    if(isPh) com.imsx3d.classy.util.PeriodAxisStyle.TimeOnly
                    else if (compressed && axisStyle == com.imsx3d.classy.util.PeriodAxisStyle.NumberOnly)
                        com.imsx3d.classy.util.PeriodAxisStyle.NumberFirst else axisStyle,
                    slot.label, slot.displayStart.takeIf { hasTime }, slot.displayEnd.takeIf { hasTime },
                    (showTimes || isPh) && endFits, normalFits, smallFits)
                val chosenTime = if(label.smallerTime) smaller else timeStyle
                Box(Modifier.fillMaxWidth().layout { measurable, constraints ->
                    val text = measurable.measure(constraints.copy(minHeight = 0))
                    val rowHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else text.height
                    layout(text.width, rowHeight) {
                        text.placeRelative(0, com.imsx3d.classy.util.ScheduleTimeLabels.centeredAxisTop(rowHeight, text.height))
                    }
                }) {
                Column(Modifier.fillMaxWidth().then(sceneText?.boundsModifier ?: Modifier)
                    .semantics { contentDescription = periodDescription },
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(label.primary, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = if(label.primaryIsTime) chosenTime else mainStyle,
                        color=sceneInk?.color ?: colors.onSurface, maxLines=1, softWrap=false)
                    label.secondary?.let { Text(it, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style=if(label.primaryIsTime) com.imsx3d.classy.ui.classy.ClassyType.caption.copy(shadow=sceneInk?.shadow) else chosenTime,
                        color=sceneInk?.color ?: colors.onSurface,maxLines=1,softWrap=false) }
                    label.end?.let { Text(it,modifier = Modifier.fillMaxWidth(),textAlign = TextAlign.Center,style=chosenTime,color=sceneInk?.color ?: colors.onSurface,maxLines=1,softWrap=false) }
                }
                }
                com.imsx3d.classy.util.NavigationTrace.end()
            }
        }
    }
}


@Composable
internal fun CourseOverlayCard(
    course: CourseEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isGrey: Boolean = false,
    scale: Float = 1f,
    cornerRatio: Float = 1f,
    groupRows: List<CourseEntity> = listOf(course),
    fixedCell: androidx.compose.ui.unit.IntSize? = null
) {
    val palette = SleepyTheme.palette
    val context = androidx.compose.ui.platform.LocalContext.current
    val colorSlots = com.imsx3d.classy.util.LocalCourseColorSlots.current
    val appearance = AppPrefs.getCourseAppearance(context)
    val source = courseCardSource(course, groupRows, appearance, CourseColorUtil.isPaletteDark(palette),
        colorSlots[CourseColorUtil.colorSeed(course)])
    ClassyCourseCard(course, source, appearance, CourseColorUtil.isPaletteDark(palette),
        false, isGrey, modifier, scale, cornerRatio, onClick, groupRows, fixedCell = fixedCell)
}

@Composable
internal fun DayMarkBadge(mark: String, scale: Float, modifier: Modifier = Modifier, containerColor: Color? = null, contentColor: Color? = null) {
    val colors = glasenseM3Scheme()
    val density = LocalDensity.current
    val side = with(density) { (BADGE_SIDE_SP * scale).sp.toDp() }
    val radius = with(density) { (BADGE_RADIUS_SP * scale).sp.toDp() }
    Box(
        modifier = modifier
            .size(side)
            .clip(ClassyShapes.rounded(radius))
            .background(containerColor ?: colors.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = mark,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp,
                fontWeight = FontWeight.SemiBold,
                fontSize = (BADGE_FONT_SP * scale).sp,
                lineHeight = (BADGE_FONT_SP * scale).sp
            ),
            color = contentColor ?: colors.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

private const val BADGE_SIDE_SP = 15f
private const val BADGE_FONT_SP = 9f
private const val BADGE_RADIUS_SP = 4f

@Composable
internal fun DefaultGridDayHead(
    dayLabel: String,
    date: String?,
    mark: String?,
    reserveMark: Boolean,
    isToday: Boolean,
    isGrey: Boolean,
    isSelected: Boolean,
    day: Int,
    cellWidth: Dp,
    scale: Float,
    palette: com.imsx3d.classy.ui.theme.DefaultUiPalette?,
    modifier: Modifier,
    onClick: (() -> Unit)?,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val shape = ClassyShapes.rounded((7 * scale).dp)
    val markerHeight = with(LocalDensity.current) { (BADGE_SLOT_SP * scale).sp.toDp() }
    val density = LocalDensity.current
    val measurer = LocalCourseTextMeasurer.current ?: rememberTextMeasurer()
    val colors = glasenseM3Scheme()
    val page = com.imsx3d.classy.ui.classy.ClassyTheme.colors.page
    val selection = com.imsx3d.classy.ui.theme.selectedSurfaceColors(colors.surface)
    val sceneRegion = if (isToday) "day.$day.marker" else "day.$day"
    val scene = if (palette == null) com.imsx3d.classy.ui.classy.background.rememberSceneText(sceneRegion) else null
    val frost = if (palette == null && isSelected && LocalScheduleBackground.current)
        com.imsx3d.classy.ui.classy.background.rememberWeekSelectionFrost("gridnav.selected.$day", selection.container, selection.content)
    else null
    val ink = when {
        palette != null -> if (isGrey) palette.secondaryText else palette.text
        isSelected || pressed -> frost?.ink?.color ?: selection.content
        scene?.ink != null -> scene.ink.color
        isGrey -> colors.onSurfaceVariant
        else -> colors.onSurface
    }
    val shadow = scene?.ink?.shadow?.takeUnless { isSelected || pressed }
    val accent = if (!isToday) ink else if (palette != null) palette.timeAccent else {
        val markSurface = if (isSelected || pressed) selection.container else page
        val sceneAccent = com.imsx3d.classy.ui.classy.LocalSceneAccent.current
        val themeAccent = com.imsx3d.classy.ui.classy.ClassyTheme.colors.accent
        val solidAccent = sceneAccent?.color(com.imsx3d.classy.ui.classy.AccentRole.Time,
            listOf(markSurface), 3f, name = if (scene?.ink != null && !isSelected && !pressed) "" else "today.mark")?.color ?: themeAccent
        if (scene?.ink != null && !isSelected && !pressed) ink else {
            if (com.imsx3d.classy.ui.classy.background.BackgroundContrast.ratio(solidAccent.toArgb(), markSurface.toArgb()) >= 3f) solidAccent else ink
        }
    }
    val weekdayStyle = MaterialTheme.typography.labelLarge.copy(
        letterSpacing = 0.sp,
        fontWeight = FontWeight.SemiBold,
        fontSize = (12 * scale).sp,
        lineHeight = (14 * scale).sp,
    )
    val baseDateStyle = MaterialTheme.typography.labelSmall.copy(
        letterSpacing = 0.sp,
        fontWeight = FontWeight.SemiBold,
        fontSize = (10 * scale).sp,
        lineHeight = (12 * scale).sp,
    )
    val dateWidth = date?.let { measurer.measure(it, baseDateStyle, softWrap = false).size.width } ?: 0
    val dateFit = if (dateWidth > 0) (with(density) { (cellWidth - 2.dp).toPx() } / dateWidth).coerceIn(.1f, 1f) else 1f
    val dateStyle = baseDateStyle.copy(fontSize = baseDateStyle.fontSize * dateFit, shadow = shadow)
    val stableTextWidth = with(density) {
        maxOf(
            measurer.measure(dayLabel, weekdayStyle, softWrap = false).size.width,
            date?.let { measurer.measure(it, dateStyle, softWrap = false).size.width } ?: 0,
        ).toDp()
    }.coerceAtMost((cellWidth - 2.dp).coerceAtLeast(0.dp))
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick) else Modifier)
            .then(scene?.boundsModifier ?: Modifier)
            .then(if (isToday) Modifier.accentBounds("today") else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (reserveMark) {
            Box(Modifier.height(markerHeight), contentAlignment = Alignment.Center) {
                if (!mark.isNullOrBlank()) DayMarkBadge(mark, scale)
            }
        }
        Column(
            modifier = Modifier
                .widthIn(min = stableTextWidth)
                .clip(shape)
                .then(when {
                    frost != null -> frost.boundsModifier
                    isSelected || pressed -> Modifier.background(palette?.gridDaySelection ?: selection.container, shape)
                    else -> Modifier
                })
                .drawWithContent {
                    drawContent()
                    if (pressed) drawRect(ink.copy(alpha = .08f))
                }
                .padding(vertical = (2 * scale).dp)
                .testTag("grid-day-text-group-$day"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = dayLabel,
                modifier = if (isToday) Modifier.accentBounds("today.weekday") else Modifier,
                color = ink,
                style = weekdayStyle.copy(fontWeight = if (isToday || isSelected) FontWeight.SemiBold else FontWeight.Normal, shadow = shadow),
                maxLines = 1,
            )
            if (date != null) Text(
                text = date,
                color = ink,
                style = dateStyle.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal),
                modifier = Modifier.padding(top = (2 * scale).dp)
                    .then(if (isToday) Modifier.accentBounds("today.date") else Modifier),
                maxLines = 1,
                softWrap = false,
            )
        }
        Box(Modifier.height(4.dp).fillMaxWidth().testTag("grid-day-marker-slot-$day"),
            contentAlignment = Alignment.Center) {
            if (isToday) DateUnderline(accent, Modifier.accentBounds("today.mark"), shadow?.color)
        }
    }
}

private const val BADGE_SLOT_SP = 16f

@Composable
internal fun DayHeadCell(day: Int, isToday: Boolean, isGrey: Boolean = false, mark: String? = null, reserveMark: Boolean = false, cellWidth: Dp, courseCount: Int, dateStr: String? = null, dayLabel: String = DateUtils.localizedDay(day, androidx.compose.ui.platform.LocalContext.current), modifier: Modifier = Modifier, scale: Float = 1f, cornerRatio: Float = 1f, isSelected: Boolean = false, onClick: (() -> Unit)? = null) {
    val review = if (com.imsx3d.classy.BuildConfig.DEBUG) LocalTodayHeaderReview.current else null
    if (review == null || !isToday) {
        DefaultGridDayHead(dayLabel, dateStr, mark, reserveMark, isToday, isGrey, isSelected,
            day, cellWidth, scale, null, modifier, onClick)
        return
    }
    val colors = glasenseM3Scheme()
    val sceneText = if (!isToday) com.imsx3d.classy.ui.classy.background.rememberSceneText("day.$day") else null
    val sceneInk = sceneText?.ink
    val secondary = if (LocalScheduleBackground.current) colors.onSurface.copy(alpha=.6f) else colors.onSurfaceVariant
    val sd = { v: Float -> (v * scale).dp }
    val density = LocalDensity.current
    val stampSlotH = with(density) { (BADGE_SLOT_SP * scale).sp.toDp() }
    val dark = com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    if (isToday && review == TodayHeaderReview.NeutralMarker) {
        NeutralTodayHead(dayLabel,dateStr.orEmpty(),mark,reserveMark,scale,cellWidth,
            modifier.then(if (onClick != null) Modifier.noRippleClickable(onClick) else Modifier),"day.$day.marker")
        return
    }
    val pale = isToday && review == TodayHeaderReview.Pale
    val dot = isToday && review == TodayHeaderReview.DateDot
    val dateCapsule = isToday && review == TodayHeaderReview.DateCapsule
    val mediumBlock = isToday && review == TodayHeaderReview.MediumBlock
    val reviewRaster = com.imsx3d.classy.ui.classy.background.LocalBackgroundReading.current
    val reviewKey = com.imsx3d.classy.ui.classy.background.LocalBackgroundLayout.current?.rasterKey
    val page = com.imsx3d.classy.ui.classy.ClassyTheme.colors.page
    val medium = if (mediumBlock) remember(colors.primaryContainer,colors.onPrimaryContainer,reviewRaster,reviewKey,page) {
        reviewMediumHeaderColors(colors.primaryContainer,colors.onPrimaryContainer,
            reviewHeaderSurfaces(reviewRaster,reviewKey,page,Color.Transparent))
    } else colors.primaryContainer to colors.onPrimaryContainer
    val legacyPillBg = if (mediumBlock) medium.first else if (pale) colors.primary.copy(alpha = .10f) else if (dark) {
        colors.primary.copy(alpha = com.imsx3d.classy.util.TodayHighlight.DARK_PILL_ALPHA)
    } else colors.primary
    val sceneAccent = com.imsx3d.classy.ui.classy.LocalSceneAccent.current
    val sceneSurfaces = if(isToday && sceneAccent != null) remember(reviewRaster,reviewKey,page) {
        reviewHeaderSurfaces(reviewRaster,reviewKey,page,Color.Transparent).map { Color(it) }
    } else emptyList()
    val sceneFill = if(isToday) sceneAccent?.color(com.imsx3d.classy.ui.classy.AccentRole.Time,
        sceneSurfaces,3f,name="today.fill")?.color else null
    val pillBg = if (isToday && sceneFill != null) sceneFill else legacyPillBg
    val pillFg = if (isToday && sceneAccent != null) reviewSurfaceInk(pillBg) else if (mediumBlock) medium.second else if (pale || dot || dateCapsule) {
        remember(pale,dot,dateCapsule,dark,colors.primary,reviewRaster,reviewKey,page) {
            reviewHeaderInk(colors.primary,dark,reviewHeaderSurfaces(reviewRaster,reviewKey,page,
                if (pale) colors.primary.copy(alpha=.10f) else Color.Transparent))
        }
    } else if (dark && isToday) {
        remember(colors.primary, pillBg, reviewRaster, reviewKey, page) {
            reviewHeaderInk(colors.primary, true,
                reviewHeaderSurfaces(reviewRaster, reviewKey, page, pillBg))
        }
    } else if (dark) colors.primary else colors.onPrimary
    if(isToday && com.imsx3d.classy.BuildConfig.DEBUG) {
        val surfaces=remember(pillBg,reviewRaster,reviewKey,page) {
            reviewHeaderSurfaces(reviewRaster,reviewKey,page,pillBg)
        }
        SideEffect { com.imsx3d.classy.diagnostics.SceneAccentDiagnostics.paints["today.text"] = mapOf(
            "role" to "Text", "color" to pillFg.toArgb(), "surfaces" to surfaces.toList(),
            "minimum" to surfaces.minOf { com.imsx3d.classy.ui.classy.background.BackgroundContrast.ratio(pillFg.toArgb(),it) },
            "required" to 4.5f,"fallback" to false) }
    }
    val fg = when {
        !isToday && sceneInk != null -> sceneInk.color
        isToday -> pillFg
        isGrey -> if(LocalScheduleBackground.current) secondary else colors.onSurfaceVariant.copy(alpha = SleepyTheme.Alpha.inactive)
        else -> secondary
    }
    val dateMeasurer = LocalCourseTextMeasurer.current ?: rememberTextMeasurer()
    val dateStyle = MaterialTheme.typography.labelSmall.copy(
        letterSpacing = 0.sp, fontWeight = FontWeight.SemiBold,
        fontSize = (10 * scale).sp, lineHeight = (12 * scale).sp
    )
    val dateWidth = dateMeasurer.measure(dateStr.orEmpty(), dateStyle, softWrap = false).size.width
    val dateFit = if (dateWidth == 0) 1f else
        (with(density) { (cellWidth - sd(4f)).toPx() } / dateWidth).coerceIn(.1f, 1f)
    val todayPill = if (isToday && !dot && !dateCapsule) {
        Modifier.clip(ClassyShapes.rounded(sd(9f))).background(pillBg)
    } else Modifier
    Column(
        modifier = if(isToday) modifier.accentBounds("today") else modifier.then(sceneText?.boundsModifier ?: Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (reserveMark) {
            Box(modifier = Modifier.height(stampSlotH), contentAlignment = Alignment.Center) {
                if (!mark.isNullOrBlank()) DayMarkBadge(mark = mark, scale = scale)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(todayPill)
                .padding(vertical = sd(4f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dayLabel,
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp,
                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = (12 * scale).sp,
                    lineHeight = (14 * scale).sp, shadow = if (!isToday) sceneInk?.shadow else null
                ),
                color = fg,
                maxLines = 1
            )
            val ds = dateStr
            if (ds != null && dateCapsule) {
                Box(Modifier.padding(top=sd(2f)).clip(ClassyShapes.capsule)
                    .background(colors.primary).padding(horizontal=sd(4f),vertical=sd(1f)),
                    contentAlignment=Alignment.Center) {
                    Text(ds,color=reviewSurfaceInk(colors.primary),style=dateStyle,maxLines=1,softWrap=false)
                }
            } else if (ds != null && dot) {
                Box(Modifier.padding(top=sd(2f)).size(sd(18f)).clip(ClassyShapes.capsule)
                    .background(colors.primary),contentAlignment=Alignment.Center) {
                    Text(ds.substringAfterLast('-').substringAfterLast('/'),color=reviewSurfaceInk(colors.primary),
                        style=dateStyle.copy(fontSize=(10*scale).sp),maxLines=1,softWrap=false)
                }
            } else if (ds != null) {
                Text(
                    text = ds,
                    style = dateStyle.copy(fontSize = (10 * scale * dateFit).sp, shadow = if (!isToday) sceneInk?.shadow else null),
                    color = if (isToday) pillFg else sceneInk?.color ?: secondary,
                    modifier = Modifier
                        .padding(top = sd(2f))
                        .padding(horizontal = sd(1f), vertical = sd(1f)),
                    softWrap = false,
                    maxLines = 1
                )
            }
        }
    }
}






internal val WEEK_LANE_SCALE_BASE = 150f

internal const val WEEK_LANE_SCALE_FLOOR = 0.6f

internal fun weekLaneFontScale(laneW: Dp): Float =
    if (laneW >= WEEK_LANE_SCALE_BASE.dp) 1f
    else (laneW.value / WEEK_LANE_SCALE_BASE).coerceAtLeast(WEEK_LANE_SCALE_FLOOR)

internal fun weekLaneHideSideLabel(laneW: Dp): Boolean = laneW < 110.dp

@Composable
internal fun LessonRow(
    course: CourseEntity,
    displayMode: String,
    timeJson: String,
    onClick: () -> Unit,
    isGrey: Boolean = false,
    scale: Float = 1f,
    cornerRatio: Float = 1f,
    laneScale: Float = 1f,
    hideSideLabel: Boolean = false,
    groupRows: List<CourseEntity> = listOf(course),
    wrapForReading: Boolean = false,
    isToday: Boolean = true,
    compact: Boolean = false,
) {
    val palette = SleepyTheme.palette
    val context = androidx.compose.ui.platform.LocalContext.current
    val name = CourseDisplayUtil.displayName(course, AppPrefs.isWeekUseAlias(context))
    val effScale = scale * laneScale
    val sd = { v: Float -> (v * effScale).dp }
    val appearance = AppPrefs.getCourseAppearance(context)
    val dark = CourseColorUtil.isPaletteDark(palette)
    val source = courseCardSource(course, groupRows, appearance, dark,
        com.imsx3d.classy.util.LocalCourseColorSlots.current[CourseColorUtil.colorSeed(course)])
    val knownHoliday = LocalCourseHoliday.current(course)
    val skin = rememberCourseCardSkin(appearance, source, course, dark,
        isGrey && !knownHoliday, isGrey && knownHoliday, groupRows)
    val barStyle = skin.stripe != null
    val effectiveFg = skin.ink
    val effectiveFgVariant = skin.ink
    val shape = ClassyShapes.rounded(sd(minOf(12f * cornerRatio, 16f)))
    val holidayStyle = AppPrefs.getHolidayStyle(context)
    val textDecoration = if (knownHoliday && holidayStyle == "strikethrough") androidx.compose.ui.text.style.TextDecoration.LineThrough else null
    val roomInfo = if (knownHoliday) stringResource(R.string.course_holiday) else course.room

    val lesson = com.imsx3d.classy.util.WeekSchedule.lessonTime(course, timeJson)
    val period = if (course.step == 1) course.startNode.toString()
        else "${course.startNode}–${course.startNode + course.step - 1}"
    val nodeLabel = stringResource(R.string.week_periods, period)
    val range = lesson?.let { "${it.start}–${it.end}" }
    val axisStyle = AppPrefs.getPeriodAxisStyle(context)
    val sideLabel = com.imsx3d.classy.util.ScheduleTimeLabels.axis(axisStyle,
        nodeLabel, range, range, false, true, true)
    val rowPadding = sd(if (compact) 6f else 14f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (compact) Modifier.heightIn(min = 48.dp).testTag("compact-course-${course.id}") else Modifier)
            .height(IntrinsicSize.Min)
            .clip(shape)
            .courseCardSurface(skin, shape,
                drawStripe = false)
            .noRippleClickable(feedbackShape = shape, onClick = onClick)
            .padding(start = sd(if (barStyle) 10f else 12f), end = sd(12f), top = rowPadding, bottom = rowPadding),
        horizontalArrangement = Arrangement.spacedBy(sd(8f))
    ) {
        if (barStyle) {
            Box(
                modifier = Modifier
                    .width(sd(3f))
                    .fillMaxHeight()
                    .clip(ClassyShapes.rounded(sd(2f)))
                    .background(checkNotNull(skin.stripe))
            )
        }
        val sideStyle = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp,
            fontSize = (13 * effScale).sp,
            lineHeight = (18 * effScale).sp,
            fontWeight = FontWeight.SemiBold,
            textDecoration = textDecoration
        )
        @Composable fun TimeLabels(modifier: Modifier) {
            Column(modifier, verticalArrangement = Arrangement.spacedBy(sd(2f))) {
                Text(sideLabel.primary, style = if (sideLabel.primaryIsTime) sideStyle.copy(
                    fontSize = (11 * effScale).sp, fontWeight = FontWeight.Normal) else sideStyle,
                    color = effectiveFg, maxLines = if (wrapForReading) Int.MAX_VALUE else 1, softWrap = wrapForReading)
                sideLabel.secondary?.let {
                    Text(it, style = sideStyle.copy(fontSize = (11 * effScale).sp,
                        lineHeight = (15 * effScale).sp,
                        fontWeight = if (sideLabel.primaryIsTime) FontWeight.SemiBold else FontWeight.Normal),
                        color = effectiveFg, maxLines = if (wrapForReading) Int.MAX_VALUE else 1, softWrap = wrapForReading)
                }
            }
        }
        if (!hideSideLabel && !wrapForReading) TimeLabels(Modifier.width(sd(90f)))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (15 * effScale).sp,
                    lineHeight = (20 * effScale).sp,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Top,
                        trim = LineHeightStyle.Trim.FirstLineTop
                    ),
                    textDecoration = textDecoration
                ),
                color = effectiveFg,
                maxLines = if (wrapForReading) Int.MAX_VALUE else 2,
                overflow = if (wrapForReading) TextOverflow.Clip else TextOverflow.Ellipsis
            )
            if (compact) {
                Text(range ?: nodeLabel, style = com.imsx3d.classy.ui.classy.ClassyType.footnote.copy(
                    textDecoration = textDecoration), color = effectiveFg)
            } else if (!hideSideLabel && wrapForReading) TimeLabels(Modifier.padding(top = sd(4f)))
            if (!compact && LocalNextCourseId.current == course.id && (!wrapForReading || isToday)) {
                ScheduleMoment.lesson(course, timeJson)?.let { next ->
                    val rangeAlreadyShown = wrapForReading && !hideSideLabel && lesson?.start == next.start &&
                        axisStyle != com.imsx3d.classy.util.PeriodAxisStyle.NumberOnly
                    Text(
                        text = if (rangeAlreadyShown) stringResource(R.string.u16_schedule_next_lesson)
                            else stringResource(R.string.course_time_starts, next.start.toString()),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp,
                            fontSize = (11 * effScale).sp, lineHeight = (14 * effScale).sp,
                            fontWeight = FontWeight.Bold),
                        color = effectiveFg, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            val meta = buildString {
                if (course.teacher.isNotBlank()) append(course.teacher)
                if (roomInfo.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(roomInfo)
                }
            }
            if (meta.isNotEmpty() && !hideSideLabel && !compact) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp,
                        fontSize = (12 * effScale).sp,
                        lineHeight = (16 * effScale).sp,
                        textDecoration = textDecoration
                    ),
                    color = effectiveFgVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


@Composable
fun SectionHead(title: String, action: String? = null) {
    val colors = glasenseM3Scheme()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurface
        )
        if (action != null) {
            Text(
                text = action,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp,
                    color = colors.primary
                )
            )
        }
    }
}
