package com.imsx3d.classy.ui.screen.schedule

import com.imsx3d.classy.ui.classy.background.sceneGlyphShadow
import com.imsx3d.classy.ui.classy.ClassyGlassCapsuleContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import com.imsx3d.classy.ui.classy.ClassyGlassCapsule
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyAnchoredMenu
import com.imsx3d.classy.ui.classy.ClassyMenuAction
import com.imsx3d.classy.ui.classy.ClassyMenuGroupDivider
import androidx.compose.material.icons.outlined.Palette
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.classy.ClassyHeaderIconButton
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.DefaultUiPalette
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.component.settingsCard
import com.imsx3d.classy.ui.component.sleepyExpandEnter
import com.imsx3d.classy.ui.component.sleepyExpandExit
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.ScheduleMoment
import com.imsx3d.classy.util.WeekDisplayContext
import java.time.format.DateTimeFormatter
@Composable
private fun MomentEvidenceText(id: String, text: String, style: androidx.compose.ui.text.TextStyle,
    color: Color, modifier: Modifier) {
    val sceneText = com.imsx3d.classy.ui.classy.background.rememberSceneText(id)
    val resolvedColor = sceneText?.ink?.color ?: color
    val resolvedStyle = if (sceneText?.ink != null) style.copy(shadow = sceneText.ink.shadow) else style
    val evidence = com.imsx3d.classy.diagnostics.GlassRenderDiagnostics
    val mode = com.imsx3d.classy.ui.classy.background.LocalSceneTextEvidence.current
    if (!evidence.enabled && mode == null) {
        Text(text, modifier = modifier.then(sceneText?.boundsModifier ?: Modifier),
            style = resolvedStyle, color = resolvedColor)
        return
    }
    var bounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    SideEffect { evidence.text(id, layout, bounds, resolvedColor) }
    val paint = when (mode) {
        "bare", "shadow" -> androidx.compose.ui.graphics.Color.Transparent
        "black" -> androidx.compose.ui.graphics.Color.Black
        "white" -> androidx.compose.ui.graphics.Color.White
        "faint" -> resolvedColor.copy(alpha = 1f / 255f)
        else -> resolvedColor
    }
    Text(text, style = resolvedStyle, color = paint,
        modifier = modifier.then(sceneText?.boundsModifier ?: Modifier).onGloballyPositioned {
            bounds = androidx.compose.ui.geometry.Rect(it.localToWindow(androidx.compose.ui.geometry.Offset.Zero),
                it.localToWindow(androidx.compose.ui.geometry.Offset(it.size.width.toFloat(), it.size.height.toFloat())))
        },
        onTextLayout = { layout = it })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleHeader(
    tableName: String,
    currentWeek: Int,
    maxWeek: Int,
    startDate: String,
    displayContext: WeekDisplayContext?,
    onSwitchTable: () -> Unit,
    onJumpToActual: () -> Unit,
    onSelectWeek: (Int) -> Unit,
    onShare: () -> Unit,
    onRefresh: () -> Unit,
    viewMode: ViewMode,
    onViewModeChange: (ViewMode) -> Unit,
    showViewSwitch: Boolean = false,
    viewSwitchEnabled: Boolean = true,
    onOpenSemester: () -> Unit = {},
    onOpenStudio: () -> Unit = {},
    onManageTable: () -> Unit = {},
    prepareTableEditor: @Composable () -> Unit = {},
    canRefresh: Boolean = false,
    onTimeline: () -> Unit = {},
    tableCount: Int = 1,
    onAddCourse: () -> Unit = {},
    backgroundContent: Boolean = true,
    backgroundExtraRows: Set<String> = emptySet(),
    defaultUi: DefaultUiPalette? = null,
    nextLesson: ScheduleMoment.Lesson? = null,
    nextStripe: Color? = null,
    currentLessonText: String = "",
    shortWindow: Boolean = false,
    showShortTimeline: Boolean = false,
    paperMood: com.imsx3d.classy.ui.component.PaperMood? = null,
    paperActive: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val sceneAccent = com.imsx3d.classy.ui.classy.LocalSceneAccent.current
    val sceneTime = defaultUi?.timeAccent ?: sceneAccent?.color(com.imsx3d.classy.ui.classy.AccentRole.Time,
        listOf(colors.surface),name="weekPanel.current")?.color ?: colors.primary
    val selection = com.imsx3d.classy.ui.theme.selectedSurfaceColors(defaultUi?.selection ?: colors.surfaceContainerHigh)
    val selectionInk = defaultUi?.text ?: selection.content
    val haptics = com.imsx3d.classy.ui.classy.rememberClassyHaptics()
    val pageVisible = com.imsx3d.classy.ui.component.LocalMainTabVisible.current
    val compactWithoutAdd = com.imsx3d.classy.ui.component.LocalCompactWithoutAdd.current
    var lastHapticWeek by remember { mutableIntStateOf(currentWeek) }
    LaunchedEffect(currentWeek) {
        if (pageVisible && lastHapticWeek != currentWeek) haptics.emit(com.imsx3d.classy.ui.classy.ClassyHaptic.Snap)
        lastHapticWeek = currentWeek
    }
    val collapsed = com.imsx3d.classy.ui.component.LocalScheduleChrome.current?.collapsed == true
    val actualWeek = displayContext?.actualWeek ?: remember(startDate) {
        if (startDate.isBlank()) 1 else DateUtils.currentWeek(startDate)
    }
    val semester = displayContext?.semesterStatus ?: DateUtils.semesterStatus(startDate, maxWeek)
    val hint = when (semester) {
        DateUtils.SemesterStatus.BEFORE_START -> stringResource(R.string.semester_not_started)
        DateUtils.SemesterStatus.AFTER_END -> stringResource(R.string.semester_ended)
        else -> null
    }
    var weeksOpen by rememberSaveable { mutableStateOf(false) }
    var actionsOpen by rememberSaveable { mutableStateOf(false) }
    var editRequest by remember { mutableStateOf<(() -> Unit)?>(null) }
    if (actionsOpen && pageVisible) prepareTableEditor()
    editRequest?.let { request -> LaunchedEffect(request) { request() } }
    val switchLabel = stringResource(R.string.schedule_switch_table)
    val backgroundLayout = com.imsx3d.classy.ui.classy.background.LocalBackgroundLayout.current
    val samplingDensity = LocalDensity.current
    val headerTopPadding = if (defaultUi != null || shortWindow) 4.dp else ClassyLayout.pageTitleTop
    val headerBottomPadding = if (defaultUi != null || shortWindow) 0.dp else 4.dp
    val minimumTitleHeight = 48.dp
    SideEffect {
        backgroundLayout?.configureHeaderSampling(
            with(samplingDensity) { headerTopPadding.roundToPx()+headerBottomPadding.roundToPx() },
            buildSet {
                if(hint != null) add("hint")
                addAll(backgroundExtraRows)
            },
            hasDays=backgroundContent, hasAxis=backgroundContent && viewMode==ViewMode.Cards,
            minimumRowHeight=with(samplingDensity) { minimumTitleHeight.roundToPx() })
    }
    Column(Modifier.fillMaxWidth().padding(start = com.imsx3d.classy.ui.theme.ClassyLayout.pagePadding,
        end = 12.dp, top = headerTopPadding, bottom = headerBottomPadding)) {
        val weekLabel = stringResource(R.string.schedule_week_prefix, currentWeek)
        val density = LocalDensity.current
        val otherViewMode = if (viewMode == ViewMode.Cards) ViewMode.Full else ViewMode.Cards
        val otherViewIcon = if (otherViewMode == ViewMode.Cards) Icons.Outlined.GridView else Icons.Outlined.ViewAgenda
        val readingWeek = showViewSwitch && viewMode == ViewMode.Full
        val headerNextLesson = nextLesson.takeUnless { readingWeek }
        val visibleCue = if (!shortWindow && !collapsed && (headerNextLesson != null || currentLessonText.isNotBlank()))
            ScheduleCue(headerNextLesson, nextStripe, currentLessonText) else null
        var retainedCue by remember { mutableStateOf(visibleCue) }
        if (visibleCue != null) SideEffect { retainedCue = visibleCue }
        val viewSwitchAction: @Composable () -> Unit = {
            ClassyMenuAction(stringResource(otherViewMode.labelRes), icon = otherViewIcon,
                onClick = { actionsOpen = false; onViewModeChange(otherViewMode) })
        }
        val moreControl: @Composable () -> Unit = {
            Box(Modifier.onSizeChanged { backgroundLayout?.headerPart("control",it.height) }) {
                val actionsLabel = stringResource(R.string.schedule_actions)
                val openActions = { editRequest = null; actionsOpen = true }
                ClassyHeaderIconButton(
                    Icons.Outlined.MoreHoriz, actionsLabel,
                    modifier = Modifier.testTag("schedule-actions-button"),
                    surfaceModifier = Modifier.testTag("schedule-actions-circle"),
                    active = actionsOpen && pageVisible,
                    onClick = openActions,
                )
                if (editRequest == null) ClassyAnchoredMenu(expanded = actionsOpen && pageVisible, onDismissRequest = { actionsOpen = false }) {
                    if (shortWindow && !showViewSwitch) viewSwitchAction()
                    if (canRefresh) ClassyMenuAction(stringResource(R.string.schedule_refresh_school), icon = Icons.Outlined.Refresh,
                        onClick = { actionsOpen = false; onRefresh() })
                    if (compactWithoutAdd) ClassyMenuAction(stringResource(R.string.schedule_add_course), icon = Icons.Outlined.Add,
                        onClick = { actionsOpen = false; onAddCourse() })
                    ClassyMenuAction(stringResource(R.string.schedule_manage_this), icon = Icons.Outlined.Edit,
                        onClick = {
                            if (editRequest == null) {
                                actionsOpen = false
                                editRequest = onManageTable
                            }
                        })
                    ClassyMenuAction(stringResource(R.string.schedule_share_table), icon = Icons.Outlined.IosShare,
                        onClick = { actionsOpen = false; onShare() })
                    ClassyMenuGroupDivider()
                    if (tableCount >= 2) ClassyMenuAction(switchLabel, icon = Icons.Outlined.SwapHoriz,
                        onClick = { actionsOpen = false; onSwitchTable() })
                    if (!shortWindow && !showViewSwitch) viewSwitchAction()
                    ClassyMenuAction(stringResource(R.string.semester_schedule_title), icon = Icons.Outlined.CalendarMonth,
                        onClick = { actionsOpen = false; onOpenSemester() })
                    ClassyMenuGroupDivider()
                    ClassyMenuAction(stringResource(R.string.studio_title), icon = Icons.Outlined.Palette,
                        onClick = { actionsOpen = false; onOpenStudio() })
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val oneRow = maxWidth >= (460 * density.fontScale).dp
            val reduced = !pageVisible || com.imsx3d.classy.ui.classy.glass.LocalClassyGlass.current?.reducedMotion == true
            val returning = currentWeek != actualWeek && actualWeek in 1..maxWeek
            val returnProgress = androidx.compose.animation.core.animateFloatAsState(if(returning) 1f else 0f,
                if(!pageVisible) androidx.compose.animation.core.tween(0)
                else if(reduced) androidx.compose.animation.core.tween(com.imsx3d.classy.ui.classy.ClassyMotion.fadeMillis)
                else com.imsx3d.classy.ui.classy.ClassyMotion.droplet.spec(),label="bare week return")
            val returnVisible by remember { derivedStateOf { returnProgress.value > .001f } }
            val iconOnlyReturn = maxWidth < (300 * density.fontScale).dp
            val returnMotion = Modifier.graphicsLayer {
                val progress = returnProgress.value
                alpha = progress.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0f, .5f)
                scaleX = if (reduced) 1f else .25f + .75f * progress
                scaleY = scaleX
            }
            val showProgress = com.imsx3d.classy.ui.component.LocalDebugWeekProgress.current ?: false
            val foreground = com.imsx3d.classy.ui.classy.ClassyTheme.colors
            val titleInk = defaultUi?.text ?: foreground.contentPrimary
            val sceneText = com.imsx3d.classy.ui.classy.background.rememberSceneText("header.title")
            val sceneInk = sceneText?.ink
            val stringReturnLabel = stringResource(R.string.schedule_back_to_current_week)
            val weekTitle: @Composable (Modifier) -> Unit = { titleModifier ->
                AnimatedContent(currentWeek, modifier=titleModifier.onSizeChanged {
                    backgroundLayout?.headerPart("primary",it.height)
                }, transitionSpec = {
                    if (reduced) fadeIn(androidx.compose.animation.core.tween(0)) togetherWith fadeOut(androidx.compose.animation.core.tween(0))
                    else (slideInVertically { if (targetState > initialState) it else -it } + fadeIn()) togetherWith
                        (slideOutVertically { if (targetState > initialState) -it else it } + fadeOut())
                }, label = "week number") { week ->
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (defaultUi != null) 2.dp else 0.dp)) {
                        Text(stringResource(R.string.schedule_week_prefix, week), color = sceneInk?.color ?: titleInk,
                            modifier = if (defaultUi == null) Modifier else Modifier.weight(1f, fill = false),
                            style = (if (shortWindow) ClassyType.title else ClassyType.scheduleTitle).copy(shadow=sceneInk?.shadow),
                            maxLines = if (defaultUi == null || shortWindow) 1 else Int.MAX_VALUE,
                            overflow = if (defaultUi == null || shortWindow) TextOverflow.Ellipsis else TextOverflow.Clip)
                        if (defaultUi != null) {
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null,
                                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = if (weeksOpen) 180f else 0f }
                                    .testTag("schedule-week-chevron"), tint = defaultUi.secondaryText)
                        } else {
                            val arrow = if (weeksOpen) com.imsx3d.classy.ui.classy.ClassyFacadeIcons.down.filled
                                else com.imsx3d.classy.ui.classy.ClassyFacadeIcons.down.outline
                            com.imsx3d.classy.ui.classy.ClassyIcon(arrow,
                                modifier = Modifier.size(22.dp).sceneGlyphShadow(arrow, sceneInk?.shadow),
                                tint = sceneInk?.color ?: titleInk, size = 22.dp)
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().then(if (reduced) Modifier else Modifier.animateContentSize(
                androidx.compose.animation.core.tween(240))).testTag(if (oneRow) "schedule-header-single" else "schedule-header-wrapped"),
                verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.imsx3d.classy.ui.component.PaperHeader(
                        paperMood.takeUnless { collapsed || shortWindow || returning }, Modifier.weight(1f),
                        active = paperActive && !actionsOpen && !weeksOpen,
                    ) {
                        Row(verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f,fill=false).heightIn(min=minimumTitleHeight)
                                .then(sceneText?.boundsModifier ?: Modifier)
                                .noRippleClickable(feedbackShape = SleepyTheme.Buttons.shape) { weeksOpen=true }
                                .semantics(mergeDescendants=true) { role=Role.Button;contentDescription=weekLabel }
                                .testTag("schedule-week-title"),
                                verticalArrangement = if (defaultUi != null || shortWindow) Arrangement.Center else Arrangement.Top) {
                                weekTitle(Modifier)
                                if (defaultUi != null && !collapsed) {
                                    if (tableCount >= 2) Text(tableName, color = defaultUi.secondaryText,
                                        modifier = Modifier.testTag("schedule-week-table-name"),
                                        style = ClassyType.footnote, maxLines = if (shortWindow) 1 else Int.MAX_VALUE,
                                        overflow = if (shortWindow) TextOverflow.Ellipsis else TextOverflow.Clip)
                                } else if (!collapsed && tableCount >= 2) Text(tableName, color = sceneInk?.color ?: foreground.contentPrimary,
                                    style = ClassyType.footnote.copy(shadow=sceneInk?.shadow), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if(showProgress) LinearProgressIndicator(progress = { (currentWeek.toFloat() / maxWeek.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    modifier = Modifier.widthIn(max=132.dp).fillMaxWidth().height(2.dp).testTag("schedule-week-progress"),
                                    color = foreground.contentPrimary, drawStopIndicator = {})
                            }
                            if (defaultUi != null) {
                                if (returning) ClassyHeaderIconButton(Icons.Outlined.Restore, stringReturnLabel,
                                    onClick = onJumpToActual)
                            } else if (returning || returnVisible) {
                                if (iconOnlyReturn || shortWindow) {
                                    ClassyHeaderIconButton(Icons.Outlined.Restore, stringReturnLabel,
                                        modifier = returnMotion, enabled = returning, onClick = onJumpToActual)
                                } else ClassyGlassCapsuleContent({ if (returning) onJumpToActual() },
                                    Modifier.height(36.dp).widthIn(min = 44.dp).then(returnMotion)
                                        .semantics { contentDescription = stringReturnLabel },
                                    minHeight = 36.dp, accentTime = true, accentId = "returnWeek") { ink ->
                                    Text(stringReturnLabel, Modifier.padding(horizontal = 12.dp), color = ink.contentPrimary,
                                        style = ClassyType.footnoteEmphasized, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (shortWindow && showShortTimeline) ClassyHeaderIconButton(Icons.Outlined.Schedule,
                        stringResource(R.string.schedule_timeline), onClick = onTimeline,
                        modifier = Modifier.testTag("schedule-short-timeline"))
                    moreControl()
                }
                if (showViewSwitch) {
                    TextButton(onClick = { onViewModeChange(otherViewMode) }, enabled = viewSwitchEnabled,
                        modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp).testTag("schedule-view-switch")) {
                        Icon(otherViewIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(if (otherViewMode == ViewMode.Full) R.string.schedule_week_list else R.string.view_cards))
                    }
                }
                AnimatedVisibility(visibleCue != null,
                    enter = sleepyExpandEnter(), exit = sleepyExpandExit()) {
                    (visibleCue ?: retainedCue)?.let { cue ->
                        DefaultScheduleCue(defaultUi, cue.lesson, cue.stripe, cue.currentText,
                            onTimeline.takeIf { visibleCue != null },
                            Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                }

            }
        }
        hint?.let { Text(it, style = MaterialTheme.typography.bodySmall,
            color = defaultUi?.secondaryText ?: colors.onSurfaceVariant, modifier = Modifier
                .onSizeChanged { backgroundLayout?.headerPart("hint",it.height) }.padding(bottom = 8.dp)) }
    }
    if (weeksOpen && pageVisible) {
        val weekCount = maxWeek.coerceAtLeast(1)
        @Composable fun WeekTile(week: Int) {
            val range = remember(startDate, week) {
                runCatching {
                    val first = DateUtils.dateOfWeek(startDate, week, 1)
                    val last = DateUtils.dateOfWeek(startDate, week, 7)
                    "${DateUtils.shortDateSlash(first)}–${DateUtils.shortDateSlash(last)}"
                }.getOrNull()
            }
            val chosen = currentWeek == week && week != actualWeek
            val touchBounds = if (shortWindow) Modifier.widthIn(min = 88.dp).heightIn(min = 48.dp)
                else Modifier.width(88.dp).heightIn(min = 52.dp).padding(com.imsx3d.classy.ui.theme.SelectionStyle.Inset)
            Column(touchBounds
                .clip(com.imsx3d.classy.ui.theme.SelectionStyle.Shape)
                .then(if(chosen) Modifier.background(selection.container) else Modifier)
                .testTag("week-panel-week-$week")
                .noRippleClickable(feedbackShape = com.imsx3d.classy.ui.theme.SelectionStyle.Shape) { weeksOpen = false; onSelectWeek(week) }
                .semantics { selected = currentWeek == week; role = Role.Button }
                .padding(com.imsx3d.classy.ui.theme.SelectionStyle.Inset),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (shortWindow) Arrangement.Center else Arrangement.Top) {
                Text(stringResource(R.string.schedule_week_prefix, week),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (chosen) selectionInk else defaultUi?.text ?: colors.onSurface)
                if (!shortWindow) range?.let { Text(it, style = MaterialTheme.typography.labelSmall,
                    color = if(chosen) selectionInk else defaultUi?.secondaryText ?: colors.onSurfaceVariant) }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.width(18.dp).height(3.dp).background(
                    if (week == actualWeek) sceneTime else androidx.compose.ui.graphics.Color.Transparent,
                    com.imsx3d.classy.ui.classy.ClassyShapes.rounded(2.dp)))
            }
        }
        AlertDialog(onDismissRequest = { weeksOpen = false },
            title = {
                if (shortWindow) Text(stringResource(R.string.schedule_jump_week), style = ClassyType.title)
                else Text(stringResource(R.string.schedule_jump_week))
            },
            text = {
                if (shortWindow) {
                    val initialWeek = (currentWeek - 1).coerceIn(0, weekCount - 1)
                    LazyRow(Modifier.fillMaxWidth(), state = rememberLazyListState(initialFirstVisibleItemIndex = initialWeek),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(weekCount, key = { it + 1 }) { WeekTile(it + 1) }
                    }
                } else {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                        TextButton(onClick = { weeksOpen = false; onOpenSemester() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("week-panel-overview")) {
                            Text(stringResource(R.string.semester_schedule_title), style = ClassyType.calloutEmphasized)
                        }
                        FlowRow(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..weekCount).forEach { WeekTile(it) }
                        }
                    }
                }
            },
            dismissButton = {
                if (!shortWindow && currentWeek != actualWeek && actualWeek in 1..maxWeek) {
                    TextButton(onClick = { weeksOpen = false; onJumpToActual() }) {
                        Text(stringResource(R.string.schedule_back_to_current_week))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { weeksOpen = false }) { Text(stringResource(R.string.cancel)) } })
    }
}

private data class ScheduleCue(val lesson: ScheduleMoment.Lesson?, val stripe: Color?, val currentText: String)

@Composable
private fun DefaultScheduleCue(
    palette: DefaultUiPalette?,
    lesson: ScheduleMoment.Lesson?,
    stripe: Color?,
    currentLessonText: String,
    onTimeline: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val timelineLabel = stringResource(R.string.schedule_timeline)
    val timelineAction = if (onTimeline != null) Modifier.noRippleClickable(feedbackShape = ClassyShapes.md, onClick = onTimeline)
        .semantics(mergeDescendants = true) { role = Role.Button; onClick(label = timelineLabel, action = null) } else Modifier
    val colors = com.imsx3d.classy.ui.classy.ClassyTheme.colors
    val secondary = palette?.secondaryText ?: colors.contentSecondary
    if (lesson == null) {
        val currentModifier = modifier.then(timelineAction).heightIn(min = ClassyLayout.minimumTouchTarget)
            .padding(10.dp).testTag("schedule-current-lesson")
        if (palette == null) MomentEvidenceText("moment.primary", currentLessonText,
            ClassyType.callout, secondary, currentModifier)
        else Text(currentLessonText, style = ClassyType.callout, color = secondary, modifier = currentModifier)
        return
    }
    val locale = LocalConfiguration.current.locales[0]
    val time24 = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    val timeFormat = remember(locale, time24) {
        DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, if (time24) "Hm" else "hm"), locale)
    }
    val card = modifier.settingsCard(palette?.surfaces?.card ?: colors.card, ClassyShapes.md).then(timelineAction)
    if (LocalConfiguration.current.screenWidthDp >= 840 && currentLessonText.isBlank()) {
        Row(card.heightIn(min = ClassyLayout.minimumTouchTarget).testTag("schedule-next-lesson")
            .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.u16_schedule_next_lesson), style = ClassyType.footnoteEmphasized, color = secondary)
            Text(lesson.course.courseName, Modifier.weight(1f), style = ClassyType.headline,
                color = palette?.text ?: colors.contentPrimary)
            com.imsx3d.classy.ui.component.CourseMetadata(
                "${lesson.start.format(timeFormat)}–${lesson.end.format(timeFormat)}", lesson.course.room,
                secondary, Modifier.widthIn(max = 460.dp), teacher = lesson.course.teacher)
            Icon(Icons.Outlined.ChevronRight, null, tint = secondary, modifier = Modifier.size(18.dp))
        }
        return
    }
    Column(card
        .heightIn(min = ClassyLayout.minimumTouchTarget).testTag("schedule-next-lesson")
        .padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (currentLessonText.isNotBlank()) {
            Text(currentLessonText, style = ClassyType.callout, color = secondary)
            HorizontalDivider(color = palette?.divider ?: colors.separator, modifier = Modifier.padding(vertical = 2.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.u16_schedule_next_lesson), style = ClassyType.footnoteEmphasized,
                color = secondary, modifier = Modifier.weight(1f))
            Icon(Icons.Outlined.ChevronRight, null, tint = secondary, modifier = Modifier.size(18.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (stripe != null) Box(Modifier.padding(top = 3.dp).width(3.dp).height(24.dp)
                .settingsCard(stripe, ClassyShapes.capsule))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(lesson.course.courseName,
                    style = ClassyType.headline.copy(lineBreak = LineBreak.Heading), color = palette?.text ?: colors.contentPrimary)
                com.imsx3d.classy.ui.component.CourseMetadata(
                    "${lesson.start.format(timeFormat)}–${lesson.end.format(timeFormat)}", lesson.course.room, secondary)
            }
        }
    }
}
