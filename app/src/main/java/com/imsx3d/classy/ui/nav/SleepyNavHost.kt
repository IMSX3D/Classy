package com.imsx3d.classy.ui.nav

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import android.widget.Toast
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.scene.Scene
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.imsx3d.classy.R
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import com.imsx3d.classy.ui.classy.ClassyTabBar
import com.imsx3d.classy.ui.classy.ClassyTabBarSpec
import com.imsx3d.classy.ui.classy.ClassyTabBarState
import com.imsx3d.classy.ui.classy.ClassyTabBarStyle
import com.imsx3d.classy.ui.classy.ClassyTabItem
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.LocalNavigationHaptics
import com.imsx3d.classy.ui.classy.rememberNavigationHaptics
import com.imsx3d.classy.ui.classy.CompactLiquidNavigationAxis
import com.imsx3d.classy.ui.classy.glass.ClassyMaterial
import com.imsx3d.classy.ui.classy.glass.CompactLiquidNavigationPolicy
import com.imsx3d.classy.ui.classy.glass.CompactLiquidPhotoCapture
import com.imsx3d.classy.ui.classy.glass.compactLiquidLiveSource
import com.imsx3d.classy.ui.classy.glass.CompactLiquidLiveCapture
import com.imsx3d.classy.ui.classy.glass.LocalCompactLiquidLiveCapture
import com.imsx3d.classy.ui.classy.glass.LocalCompactPhotoFrame
import com.imsx3d.classy.ui.classy.glass.LocalDebugCompactLiquidNavigation
import com.imsx3d.classy.ui.classy.glass.LocalClassyCompactShadow
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.classy.glass.LocalClassyShadowEnabled
import com.imsx3d.classy.ui.classy.glass.classyGlassSource
import com.imsx3d.classy.ui.classy.glass.glassLayer
import com.imsx3d.classy.ui.classy.glass.rememberSystemReducedMotion
import com.imsx3d.classy.ui.classy.glass.ClassyGlassContent
import com.imsx3d.classy.ui.classy.glass.rememberClassyGlass
import com.imsx3d.classy.ui.component.LocalNavExtraBottomPadding
import com.imsx3d.classy.ui.component.CourseEditHandoff
import com.imsx3d.classy.ui.component.LocalCourseEditHandoff
import com.imsx3d.classy.ui.screen.imports.GuideImportHost
import com.imsx3d.classy.ui.screen.imports.MainImportHost
import com.imsx3d.classy.ui.screen.edit.AddCourseScreen
import com.imsx3d.classy.ui.screen.mine.AllTablesScreen
import com.imsx3d.classy.ui.screen.mine.CourseListScreen
import com.imsx3d.classy.ui.screen.mine.AppearanceScreen
import com.imsx3d.classy.ui.screen.mine.EditTableScreen
import com.imsx3d.classy.ui.screen.mine.GeneralSettingsScreen
import com.imsx3d.classy.ui.screen.mine.HolidaySettingsScreen
import com.imsx3d.classy.ui.screen.mine.ExportScreen
import com.imsx3d.classy.ui.screen.mine.ReminderScreen
import com.imsx3d.classy.ui.screen.mine.AboutScreen
import com.imsx3d.classy.util.UpdateNotifier
import com.imsx3d.classy.ui.screen.mine.LicenseScreen
import com.imsx3d.classy.ui.screen.mine.PeriodTablesScreen
import com.imsx3d.classy.ui.screen.mine.PeriodTableEditScreen
import com.imsx3d.classy.ui.screen.mine.PrepareTableEditor
import com.imsx3d.classy.ui.screen.schedule.ScheduleScreen
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.screen.schedule.ViewMode
import com.imsx3d.classy.ui.screen.studio.StudioPage
import com.imsx3d.classy.ui.screen.studio.StudioScreen
import com.imsx3d.classy.ui.screen.studio.studioViewModel
import com.imsx3d.classy.ui.screen.today.TodayScreen
import com.imsx3d.classy.ui.screen.widget.WidgetEditScreen
import com.imsx3d.classy.ui.screen.widget.WidgetManagementScreen
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.ui.theme.rememberDefaultNavigationUiPalette
import com.imsx3d.classy.ui.theme.LocalDefaultLightNavigationPalette
import com.imsx3d.classy.ui.theme.lightNavigationPalette
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.MainActivity
import com.imsx3d.classy.MainTabs
import com.imsx3d.classy.ui.component.rememberMainTabPresentation
import com.imsx3d.classy.Tab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

private fun SleepyRoute.ScheduleBackground.studioPage() = StudioPage.entries.firstOrNull { it.name == page }
    ?: StudioPage.Schemes

@Composable
internal fun showCompactNavigationAddButton(): Boolean {
    val override = if (com.imsx3d.classy.BuildConfig.DEBUG)
        com.imsx3d.classy.ui.component.LocalDebugBottomLayout.current else null
    return when (override) {
        com.imsx3d.classy.ui.component.DebugBottomLayout.Current -> true
        com.imsx3d.classy.ui.component.DebugBottomLayout.WithoutAdd -> false
        null -> AppPrefs.isShowNavigationAddButton(LocalContext.current)
    }
}

@Composable
internal fun CompactNavigationWithAdd(
    modifier: Modifier,
    tabCount: Int,
    tabBarState: ClassyTabBarState,
    bar: @Composable (Modifier) -> Unit,
    narrowWidthBudget: Boolean = true,
    followCollapsedCapsule: Boolean = false,
    committedIndex: Int = tabBarState.targetIndex.coerceAtLeast(0),
    showAction: Boolean = true,
    navigationItems: List<com.imsx3d.classy.ui.classy.ClassyTabItem>? = null,
    addMenu: @Composable (Modifier) -> Unit,
) {
    val geometry = com.imsx3d.classy.ui.classy.EnlargedNavigationGeometry
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal)),
    ) {
        val density = LocalDensity.current
        val scroll = androidx.compose.foundation.rememberScrollState()
        val verticalScroll = androidx.compose.foundation.rememberScrollState()
        val measuredItems = navigationItems ?: com.imsx3d.classy.ui.classy.classyNavigationItems()
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val labelStyle = geometry.labelStyle(com.imsx3d.classy.ui.classy.ClassyType.caption)
        val labelSizes = remember(measuredItems, labelStyle, density) {
            measuredItems.map { measurer.measure(it.label, labelStyle, maxLines = 1, softWrap = false).size }
        }
        val measuredLayout = remember(labelSizes, density) { geometry.measuredLayout(labelSizes, density) }
        val minimumPitch = measuredLayout.minimumPitch
        val measuredShell = measuredLayout.shellHeight
        val measuredPad = if (minimumPitch > geometry.narrowSeatPitch || measuredShell > geometry.shellHeight)
            measuredShell / 2 else geometry.shellPad
        val availableWidth = with(density) { maxWidth.roundToPx() }
        val minimumBar = with(density) { minimumPitch.roundToPx() * tabCount + measuredPad.roundToPx() * 2 }
        val outer = with(density) { geometry.minimumOuterMargin.roundToPx() }
        val action = with(density) { geometry.shellHeight.roundToPx() }
        val gap = with(density) { geometry.actionGap.roundToPx() }
        val extreme = availableWidth < minimumBar + outer * 2
        val stacked = showAction && availableWidth < minimumBar + outer * 2 + action + gap
        val systemBottom = WindowInsets.navigationBars.getBottom(density)
        val stackedHeight = geometry.shellHeight + measuredShell + geometry.actionGap + ClassyTabBarSpec.floatingLift +
            with(density) { systemBottom.toDp() } + 48.dp
        val scrollVertically = measuredShell + ClassyTabBarSpec.floatingLift + with(density) { systemBottom.toDp() } > maxHeight
        val usePageAction = stacked && maxHeight < stackedHeight
        val index by androidx.compose.runtime.rememberUpdatedState(committedIndex)
        val viewport = (availableWidth - outer * 2).coerceAtLeast(1)
        LaunchedEffect(availableWidth, maxHeight, stacked, extreme, usePageAction, minimumPitch, measuredShell) {
            tabBarState.moveTo(index.coerceIn(0, tabCount - 1), animate = false)
        }
        LaunchedEffect(extreme, committedIndex, viewport, scroll.maxValue) {
            if (extreme) {
                val pitch = with(density) { minimumPitch.roundToPx() }
                val start = with(density) { measuredPad.roundToPx() } + committedIndex * pitch
                scroll.scrollTo((start - (viewport - pitch) / 2).coerceIn(0, scroll.maxValue))
            }
        }
        androidx.compose.runtime.key(availableWidth, maxHeight, stacked, extreme, usePageAction, minimumPitch, measuredShell) {
            Layout(modifier = if (scrollVertically) Modifier.verticalScroll(verticalScroll) else Modifier, content = {
                CompositionLocalProvider(
                    com.imsx3d.classy.ui.classy.LocalNavigationHostManaged provides true,
                    com.imsx3d.classy.ui.classy.LocalNavigationMeasuredPad provides measuredPad,
                    com.imsx3d.classy.ui.classy.LocalNavigationMinimumPitch provides minimumPitch,
                    com.imsx3d.classy.ui.classy.LocalNavigationMeasuredShell provides measuredShell,
                    com.imsx3d.classy.ui.classy.LocalNavigationTapOnly provides extreme,
                ) {
                    if (extreme) {
                        Box(Modifier.width(with(density) { viewport.toDp() }).horizontalScroll(scroll)) {
                            bar(Modifier.width(with(density) { minimumBar.toDp() }))
                        }
                    } else bar(Modifier)
                }
                if (showAction && !usePageAction) {
                    CompositionLocalProvider(LocalCompactActionPlacement provides tabBarState) {
                        addMenu(Modifier.size(geometry.shellHeight))
                    }
                }
            }) { measurables, constraints ->
                val width = constraints.maxWidth
                val preferredOuter = geometry.preferredOuterMargin.roundToPx()
                val inline = showAction && !stacked
                val chosenOuter = if (inline) preferredOuter.coerceAtMost(
                    (width - minimumBar - action - gap) / 2,
                ).coerceAtLeast(outer) else preferredOuter.coerceAtMost((width - minimumBar) / 2).coerceAtLeast(outer)
                val budget = if (extreme) viewport else width - chosenOuter * 2 - if (inline) action + gap else 0
                val capsule = measurables[0].measure(Constraints(maxWidth = budget.coerceAtLeast(1), maxHeight = constraints.maxHeight))
                val add = measurables.getOrNull(1)?.measure(Constraints.fixed(action, action))
                val capStart = if (inline) (width - capsule.width - action - gap) / 2 else (width - capsule.width) / 2
                val capAxis = capsule[CompactLiquidNavigationAxis].takeUnless { it == AlignmentLine.Unspecified }
                    ?: capsule.height / 2
                val capTop = if (stacked && add != null) action + gap else 0
                val addTop = if (inline) capAxis - action / 2 else 0
                val height = maxOf(capTop + capsule.height, addTop + (add?.height ?: 0))
                layout(width, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
                    capsule.placeRelative(capStart, capTop)
                    if (add != null) {
                        val visible = if (followCollapsedCapsule) lerp(capsule.width.toDp(), geometry.shellHeight,
                            tabBarState.collapse.value).roundToPx() else capsule.width
                        val addStart = if (inline) capStart + capsule.width - (capsule.width - visible) / 2 + gap
                            else width - outer - action
                        add.placeRelative(addStart, addTop)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SleepyNavHost(
    nav: NavBackStack<NavKey>,
    navigator: SleepyNavigator,
    currentTab: Tab,
    setCurrentTab: (Tab) -> Unit,
    dockMaterial: com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice,
    onDockMaterialChange: (com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice) -> Unit,
    dockThemeTint: Boolean,
    onDockThemeTintChange: (Boolean) -> Unit,
    dockClarity: Float,
    onDockClarityChange: (Float) -> Unit,
    scheduleViewMode: ViewMode,
    onScheduleViewModeChange: (ViewMode) -> Unit,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    deepLinkCourse: CourseEntity?,
    onDeepLinkConsumed: () -> Unit,
    pendingPeriodScheduleOpen: Boolean,
    onDeclinePeriodScheduleOpen: () -> Unit,
    onExitPeriodEditor: (SleepyRoute.PeriodEdit) -> Unit,
    mainVm: ScheduleViewModel,
    currentTableId: Long?,
    mainScope: CoroutineScope,
    onCreateNewTable: () -> Unit,
    tabBarState: ClassyTabBarState,
) {
    val session = navigator.session
    val courseEditHandoff = remember { CourseEditHandoff() }
    val updateNoticeVisible by UpdateNotifier.noticeVisible.collectAsState()
    val settingsTransitionDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val settingsMotionEnabled = !rememberSystemReducedMotion()
    val activeRoute = nav.lastOrNull() as? SleepyRoute
    if (activeRoute == SleepyRoute.AllTables || activeRoute == SleepyRoute.Semester) {
        PrepareTableEditor(mainVm)
    }
    val stableDefaultCanvas = rememberDefaultUiPalette()?.surfaces?.base
        ?.takeIf { isDefaultUiCanvasRoute(nav.lastOrNull() as? SleepyRoute) }

    val currentRoute = navigator.backStack.lastOrNull() as? SleepyRoute.AddCourse
    LaunchedEffect(currentRoute, deepLinkCourse?.id) {
        if (currentRoute?.editing == true && session.editingCourse == null && deepLinkCourse == null) {
            navigator.pop()
        }
    }

    LaunchedEffect(deepLinkCourse?.id) {
        val course = deepLinkCourse ?: return@LaunchedEffect
        session.beginEditCourse(course)
        navigator.openAddCourse(courseId = course.id, editing = true)
        onDeepLinkConsumed()
    }

    val predictiveSpec: (AnimatedContentTransitionScope<Scene<NavKey>>, Int) -> ContentTransform =
        { scope, _ ->
            scope.layerPageTransform(false, settingsTransitionDirection,
                settingsMotionEnabled, predictive = true)
        }
    val activeStudio = (nav.lastOrNull() as? SleepyRoute.ScheduleBackground)?.let { studioViewModel(it.studioPage()) }

    val openScheduleImport = {
        navigator.popToMain()
        setCurrentTab(Tab.Schedule)
        MainActivity.autoShowImportOnceState.value = true
    }

    val pageCanvas = stableDefaultCanvas ?: MaterialTheme.colorScheme.background
    val pageDecorator = remember(pageCanvas) {
        NavEntryDecorator<NavKey> { entry -> TransitionPage(pageCanvas) { entry.Content() } }
    }
    NavDisplay(
        backStack = nav,
        modifier = if (stableDefaultCanvas == null) Modifier else
            Modifier.fillMaxSize().background(stableDefaultCanvas),
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            pageDecorator,
        ),
        onBack = {
            if (courseEditHandoff.pending == null && (activeStudio == null || activeStudio.leaveClean())) {
                val key = nav.lastOrNull() as? SleepyRoute.PeriodEdit
                if (key != null) onExitPeriodEditor(key) else navigator.pop()
            }
        },
        transitionSpec = {
            layerPageTransform(true, settingsTransitionDirection, settingsMotionEnabled)
        },
        popTransitionSpec = {
            layerPageTransform(false, settingsTransitionDirection, settingsMotionEnabled)
        },
        predictivePopTransitionSpec = predictiveSpec,
        entryProvider = entryProvider {
        entry<SleepyRoute.Main> {
            TableEditorOrigin(nav) {
                CompositionLocalProvider(LocalCourseEditHandoff provides courseEditHandoff) { MainRoute(
                    currentTab = currentTab,
                    setCurrentTab = setCurrentTab,
                    navigator = navigator,
                    mainVm = mainVm,
                    currentTableId = currentTableId,
                    mainScope = mainScope,
                    dockMaterial = dockMaterial,
                    dockThemeTint = dockThemeTint,
                    dockClarity = dockClarity,
                    scheduleViewMode = scheduleViewMode,
                    onScheduleViewModeChange = onScheduleViewModeChange,
                    onCreateNewTable = onCreateNewTable,
                    updateNoticeVisible = updateNoticeVisible,
                    tabBarState = tabBarState,
                ) }
            }
        }

        entry<SleepyRoute.AddCourse> { key ->
            val courseId = key.courseId
            val editing = key.editing
            val editingCourse = remember(editing, courseId) {
                if (editing) session.editingCourse else null
            }
            androidx.compose.runtime.DisposableEffect(key) {
                onDispose {
                    if (navigator.backStack.none { it is SleepyRoute.AddCourse && it.editing }) {
                        session.clearEditCourse()
                    }
                }
            }
            if (!editing || editingCourse != null) {
                CompositionLocalProvider(LocalCourseEditHandoff provides courseEditHandoff) {
                    AddCourseScreen(
                        onBack = {
                            session.clearEditCourse()
                            navigator.pop()
                        },
                        onSaved = {
                            session.clearEditCourse()
                            navigator.pop()
                        },
                        editingCourse = editingCourse,
                        prefill = key.prefill,
                        occurrenceWeek = key.occurrenceWeek,
                    )
                }
            }
        }

        entry<SleepyRoute.AllTables> {
            TableEditorOrigin(nav) {
                AllTablesScreen(
                    onBack = { navigator.pop() },
                    onCreateNewTable = {
                        val previousId = mainVm.state.value.currentTable?.id ?: NavSession.NO_ID
                        val newId = mainVm.createEmptyTable(commitSelection = false)
                        navigator.openEditTable(tableId = newId, pendingNew = newId, prevDefault = previousId)
                    },
                    onOpenEditTable = { tableId -> navigator.openEditTable(tableId = tableId) },
                    viewModel = mainVm,
                )
            }
        }

        entry<SleepyRoute.Semester> {
            TableEditorOrigin(nav) {
                com.imsx3d.classy.ui.screen.mine.SemesterScreen(onBack = { navigator.pop() },
                    onSelect = { navigator.push(SleepyRoute.SemesterCourse(it)) }, vm = mainVm,
                    onImport = { if (nav.lastOrNull() == SleepyRoute.Semester) openScheduleImport() },
                    onOpenTermSettings = { tableId -> navigator.openEditTable(tableId = tableId) },
                    onSelectWeek = { week ->
                        mainVm.changeWeek(week)
                        setCurrentTab(Tab.Schedule)
                        navigator.popToMain()
                    })
            }
        }
        entry<SleepyRoute.SemesterCourse> { key ->
            com.imsx3d.classy.ui.screen.mine.SemesterScreen(onBack = { navigator.pop() },
                onSelect = {}, courseId = key.courseId, vm = mainVm)
        }
        entry<SleepyRoute.CourseList> {
            CourseListScreen(onBack = { navigator.pop() }, onAddCourse = { navigator.openAddCourse() })
        }

        entry<SleepyRoute.EditTable> { key ->
            EditTableEntry(
                key = key,
                mainVm = mainVm,
                isCurrent = { nav.lastOrNull() == key },
                onExit = { if (nav.lastOrNull() == key) navigator.pop() },
            )
        }

        entry<SleepyRoute.Appearance> {
            AppearanceScreen(
                onBack = { navigator.pop() },
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                dockMaterial = dockMaterial,
                onDockMaterialChange = onDockMaterialChange,
                dockThemeTint = dockThemeTint,
                onDockThemeTintChange = onDockThemeTintChange,
                dockClarity = dockClarity,
                onDockClarityChange = onDockClarityChange,
                onOpenBackground = { navigator.openStudio("Background") },
                onOpenStudio = { navigator.openStudio(it) },
            )
        }

        entry<SleepyRoute.ScheduleBackground> { route ->
            val studioSchedule by mainVm.state.collectAsState()
            StudioScreen(route.studioPage(), studioSchedule, onBack = { navigator.pop() })
        }
        entry<SleepyRoute.SettingsHome> {
            com.imsx3d.classy.ui.screen.mine.SettingsHomeScreen(
                onBack = { navigator.pop() },
                onOpenScheduleDisplay = { navigator.openScheduleDisplay() },
                onOpenGeneral = { navigator.openGeneral() },
            )
        }

        entry<SleepyRoute.General> {
            GeneralSettingsScreen(onBack = { navigator.pop() })
        }

        entry<SleepyRoute.ControlGallery> {
            com.imsx3d.classy.ui.screen.mine.ControlGalleryScreen(onBack = { navigator.pop() })
        }

        entry<SleepyRoute.ScheduleDisplay> {
            com.imsx3d.classy.ui.screen.mine.ScheduleDisplayScreen(onBack = { navigator.pop() }, onOpenHoliday = { navigator.openHoliday() })
        }

        entry<SleepyRoute.Holiday> {
            HolidaySettingsScreen(
                onBack = { navigator.pop() },
                tableId = currentTableId,
                viewModel = mainVm
            )
        }

        entry<SleepyRoute.Export> {
            ExportScreen(onBack = { navigator.pop() })
        }

        entry<SleepyRoute.Reminder> {
            ReminderScreen(onBack = { navigator.pop() })
        }

        entry<SleepyRoute.Welcome> {
            com.imsx3d.classy.ui.screen.mine.GuideWelcomeScreen(
                onBack = { navigator.pop() },
                showBack = navigator.backStack.dropLast(1).lastOrNull() == SleepyRoute.Guide,
                onImport = openScheduleImport)
        }
        entry<SleepyRoute.Guide> {
            com.imsx3d.classy.ui.screen.mine.GuideScreen(
                onBack = { navigator.pop() },
                onTopic = { navigator.push(SleepyRoute.GuideTopic(it)) },
                onWelcome = { navigator.push(SleepyRoute.Welcome) })
        }
        entry<SleepyRoute.GuideTopic> { key ->
            var showImport by rememberSaveable { mutableStateOf(false) }
            var taskCanvasVisible by remember { mutableStateOf(false) }
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().then(if (taskCanvasVisible) Modifier.clearAndSetSemantics {} else Modifier)) {
                    com.imsx3d.classy.ui.screen.mine.GuideTopicScreen(key.topic, onBack = { navigator.pop() },
                        onDone = { navigator.pop(); navigator.openGuide() }, onOpen = {
                            if (nav.lastOrNull() == key) when (key.topic) {
                                0 -> { navigator.popToMain(); setCurrentTab(Tab.Schedule) }
                                1 -> showImport = true
                                2 -> navigator.openCourseList()
                                3 -> navigator.openAppearance()
                                4 -> navigator.openWidgetManagement()
                                5 -> navigator.openReminder()
                                6 -> navigator.openSemester()
                                7 -> navigator.openPeriodTables()
                            }
                        })
                }
                if (showImport) GuideImportHost(mainVm,
                    onDismiss = { showImport = false; taskCanvasVisible = false },
                    onTaskCanvasVisibility = { taskCanvasVisible = it })
            }
        }
        entry<SleepyRoute.About> {
            AboutScreen(
                onBack = { navigator.pop() },
                onOpenLicense = { navigator.openLicense() },
                updateNoticeVisible = updateNoticeVisible,
            )
        }

        entry<SleepyRoute.License> {
            LicenseScreen(onBack = { navigator.pop() })
        }

        entry<SleepyRoute.WidgetManagement> {
            WidgetManagementScreen(
                onBack = { navigator.pop() },
                onSelect = { widgetId -> navigator.openWidgetEdit(widgetId) },
            )
        }

        entry<SleepyRoute.WidgetEdit> { key ->
            WidgetEditScreen(
                widgetId = key.widgetId,
                onBack = { navigator.pop() },
            )
        }

        entry<SleepyRoute.PeriodTables> {
            val newDraftId = (navigator.backStack.lastOrNull() as? SleepyRoute.PeriodEdit)
                ?.takeIf { it.isNew }?.periodId
            PeriodTablesScreen(
                onBack = { navigator.pop() },
                onOpenEdit = { periodId -> navigator.openPeriodEdit(periodId, isNew = false) },
                onCreateNew = { newId -> navigator.createPeriodTableAndEdit(newId) },
                newDraftId = newDraftId,
            )
        }

        entry<SleepyRoute.PeriodEdit> { key ->
            val periodId = key.periodId
            PeriodTableEditScreen(
                periodTableId = periodId,
                isNewUnsaved = key.isNew,
                onBack = { onExitPeriodEditor(key) },
                isCurrent = { nav.lastOrNull() == key },
                scheduleOpeningRequested = pendingPeriodScheduleOpen,
                onKeepEditing = onDeclinePeriodScheduleOpen,
            )
        }
        }
    )
    BackHandler(enabled = courseEditHandoff.pending != null) {}
}

@Composable
private fun TableEditorOrigin(nav: NavBackStack<NavKey>, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().pointerInput(nav) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (nav.lastOrNull() is SleepyRoute.EditTable) event.changes.forEach { it.consume() }
                }
            }
        },
    ) { content() }
}

@Composable
internal fun EditTableEntry(
    key: SleepyRoute.EditTable,
    mainVm: ScheduleViewModel,
    isCurrent: () -> Boolean,
    onExit: () -> Unit,
) {
    val routeTableId = key.tableId.takeUnless { it == SleepyRoute.NO_ID }
    val routePendingNew = key.pendingNew.takeUnless { it == SleepyRoute.NO_ID }
    val routePrevDefault = key.prevDefault.takeUnless { it == SleepyRoute.NO_ID }
    var pending by rememberSaveable { mutableStateOf<Long?>(routePendingNew) }
    var finished by rememberSaveable { mutableStateOf(false) }
    val restoredFinished = remember { finished }
    LaunchedEffect(restoredFinished, isCurrent()) {
        if (restoredFinished && isCurrent()) onExit()
    }

    EditTableScreen(
        tableId = routeTableId,
        pendingNewTableId = pending,
        isCurrent = isCurrent,
        onBack = onExit,
        onDiscardPending = {
            val discardId = pending
            if (discardId != null) {
                mainVm.discardNewTable(discardId, routePrevDefault)
                pending = null
                finished = true
            }
        },
        onSaveCommitted = {
            pending = null
            finished = true
        },
        onSaved = onExit,
        onDeleted = onExit,
        viewModel = mainVm,
    )
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
private fun MainRoute(
    currentTab: Tab,
    setCurrentTab: (Tab) -> Unit,
    navigator: SleepyNavigator,
    mainVm: ScheduleViewModel,
    currentTableId: Long?,
    mainScope: CoroutineScope,
    dockMaterial: com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice,
    dockThemeTint: Boolean,
    dockClarity: Float,
    scheduleViewMode: ViewMode,
    onScheduleViewModeChange: (ViewMode) -> Unit,
    onCreateNewTable: () -> Unit,
    updateNoticeVisible: Boolean,
    tabBarState: ClassyTabBarState,
) {
    val tabItems = com.imsx3d.classy.ui.classy.classyNavigationItems(
        showMineBadge = updateNoticeVisible,
    )
    val holder: SaveableStateHolder = rememberSaveableStateHolder()
    var hasMountedMainTabs by rememberSaveable { mutableStateOf(false) }
    val mountAllTabsInitially = remember { !hasMountedMainTabs }
    SideEffect { hasMountedMainTabs = true }
    var showImportDrafts by rememberSaveable { mutableStateOf(false) }
    var taskCanvasVisible by remember { mutableStateOf(false) }
    val ctxForExit = LocalContext.current
    var lastBackAt by remember { mutableStateOf(0L) }
    LaunchedEffect(currentTab) { lastBackAt = 0L }
    val mainOwnsBack = navigator.backStack.lastOrNull() !is SleepyRoute.EditTable
    BackHandler(enabled = mainOwnsBack && currentTab != Tab.Schedule) {
        setCurrentTab(Tab.Schedule)
    }
    BackHandler(enabled = mainOwnsBack && currentTab == Tab.Schedule) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastBackAt < 2000L) {
            (ctxForExit as? android.app.Activity)?.finish()
        } else {
            lastBackAt = now
            Toast.makeText(ctxForExit, R.string.exit_press_back_again, Toast.LENGTH_SHORT).show()
        }
    }

    val activity = ctxForExit as? android.app.Activity
    val sizeClass = activity?.let { calculateWindowSizeClass(it) }
    val isCompact = sizeClass == null || sizeClass.widthSizeClass == WindowWidthSizeClass.Compact
    val style = ClassyTabBarStyle.Floating
    val showCompactAddButton = !isCompact || showCompactNavigationAddButton()
    val frostedFinish by remember(ctxForExit) { AppPrefs.frostedFinishFlow(ctxForExit) }
        .collectAsState(initial = AppPrefs.getFrostedFinish(ctxForExit))
    val hasBackground = com.imsx3d.classy.ui.classy.glass.rememberHasScheduleBackground()
    val requestedMaterial = dockMaterial.requested(hasBackground)
    val glass = rememberClassyGlass(
        requested = requestedMaterial,
        themeTint = dockThemeTint,
        clarity = dockClarity,
        frostedFinish = dockMaterial.finish(frostedFinish),
    )
    val surfaceGlass = if (requestedMaterial == ClassyMaterial.Liquid) {
        rememberClassyGlass(com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice.Auto.requested(hasBackground),
            themeTint = dockThemeTint)
    } else glass
    val liquidDebug = if (com.imsx3d.classy.BuildConfig.DEBUG) LocalDebugCompactLiquidNavigation.current else null
    val liquidPilot = liquidDebug?.pilot
    val pilotRequest = CompactLiquidNavigationPolicy.requested(com.imsx3d.classy.BuildConfig.DEBUG, liquidPilot, style)
    val pilotCandidate = if (pilotRequest != null) rememberClassyGlass(pilotRequest,
        themeTint = dockThemeTint, clarity = dockClarity) else null
    val pilotGlass = pilotCandidate?.takeIf { it.material == ClassyMaterial.Liquid }
    val navigationGlass = pilotGlass ?: glass
    com.imsx3d.classy.diagnostics.DiagnosticDisplayObservation(navigationGlass)
    val navigationRequested = if (pilotGlass != null) ClassyMaterial.Liquid else requestedMaterial
    val density = LocalDensity.current
    val mainState by mainVm.state.collectAsState()
    val presentation = rememberMainTabPresentation(currentTab, surfaceGlass.reducedMotion)
    val photoRecorder = if (liquidDebug != null && style == ClassyTabBarStyle.Floating && navigationGlass.material == ClassyMaterial.Liquid) {
        val viewport = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
        if (CompactLiquidNavigationPolicy.canCapture(liquidPilot, navigationRequested, navigationGlass.material,
            !mainState.loading, configuration.screenHeightDp, viewport)) {
            remember(viewport, configuration.screenWidthDp, configuration.screenHeightDp, density.density,
                density.fontScale, direction, activity?.isInMultiWindowMode) { CompactLiquidPhotoCapture(viewport) }
        } else null
    } else null
    val photoCapture = photoRecorder.takeIf { presentation.drawnTab == Tab.Schedule }
    val liveCapture = if (style == ClassyTabBarStyle.Floating &&
        !taskCanvasVisible && !showImportDrafts && !MainActivity.autoShowImportOnceState.value && liquidDebug == null &&
        requestedMaterial == ClassyMaterial.Liquid && navigationGlass.material == ClassyMaterial.Liquid &&
        !navigationGlass.reducedMotion && !navigationGlass.highContrast) {
        val viewport = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
        remember(viewport, density) { CompactLiquidLiveCapture() }
    } else null
    if (liquidPilot != null || navigationGlass.material == ClassyMaterial.Liquid)
        LaunchedEffect(pilotCandidate?.material, glass.material, style, currentTab, photoCapture, dockClarity) {
        android.util.Log.i("ClassyLiquidNavPilot", "mode=$liquidPilot request=${pilotRequest?.key ?: "none"} " +
            "effective=${pilotCandidate?.material?.key ?: "none"} public=${glass.material.key} " +
            "bar=${navigationGlass.material.key} clarity=$dockClarity style=$style " +
            "target=$currentTab captureEligible=${photoCapture != null}")
    }
    val sourceJson = mainState.currentTable?.jwSourceJson.orEmpty()
    val canRefresh = remember(sourceJson) {
        com.imsx3d.classy.data.jw.JwRefresh.decode(sourceJson)?.school?.hasUrl == true
    }
    val tabs: @Composable () -> Unit = {
        MainTabs(
            currentTab = currentTab,
            setCurrentTab = setCurrentTab,
            navigator = navigator,
            mainVm = mainVm,
            mainScope = mainScope,
            viewMode = scheduleViewMode,
            onViewModeChange = onScheduleViewModeChange,
            onCreateNewTable = onCreateNewTable,
            onOpenImportDrafts = { showImportDrafts = true },
            holder = holder,
            presentation = presentation,
            mountAllTabsInitially = mountAllTabsInitially,
            canRefresh = canRefresh,
            compactPhotoRecorder = photoRecorder,
            updateNoticeVisible = updateNoticeVisible,
            contentInsets = if (style == ClassyTabBarStyle.Vertical) WindowInsets.safeDrawing
                else WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        )
    }
    val scheduleChrome = remember { com.imsx3d.classy.ui.component.ScheduleChromeState() }
    val bar: @Composable (Modifier) -> Unit = { modifier ->
        val palette = rememberDefaultNavigationUiPalette()
        val lightPalette = palette.lightNavigationPalette()
        val compactScheduleShadow = currentTab == Tab.Schedule && style == ClassyTabBarStyle.Floating &&
            palette != null
        val compactShadow = lightPalette != null || compactScheduleShadow || LocalClassyCompactShadow.current
            val castShadow = LocalClassyShadowEnabled.current && navigationGlass.material != ClassyMaterial.Liquid &&
                navigationGlass.material != ClassyMaterial.Solid
        CompositionLocalProvider(LocalClassyCompactShadow provides compactShadow,
            LocalClassyShadowEnabled provides castShadow,
            LocalDefaultLightNavigationPalette provides lightPalette,
            LocalNavigationHaptics provides rememberNavigationHaptics(),
            LocalCompactLiquidLiveCapture provides liveCapture) {
            ClassyTabBar(
                items = tabItems,
                selectedIndex = currentTab.ordinal,
                onSelect = { setCurrentTab(Tab.entries[it]) },
                modifier = modifier,
                style = style,
                state = tabBarState,
                glass = navigationGlass,
                collapseRequested = {currentTab == Tab.Schedule && scheduleChrome.collapsed},
                onExpand = { scheduleChrome.collapsed = false },
                reserveOuterPadding = !showCompactAddButton,
                fullFloatingInk = style == ClassyTabBarStyle.Floating,
                compactPhoto = if (navigationGlass.material == ClassyMaterial.Liquid) ({ shell ->
                    photoCapture?.backdropFor(shell, with(density) { 8.dp.toPx() })
                }) else null,
                compactLiquidTint = liquidDebug?.tint ?: CompactLiquidNavigationPolicy.tintForClarity(navigationGlass.clarity),
                compactPhotoShellHeight = if (showCompactAddButton) CompactLiquidNavigationPolicy.shellHeight
                    else CompactLiquidNavigationPolicy.standaloneShellHeight,
                compactHasAction = showCompactAddButton &&
                    (navigationGlass.material == ClassyMaterial.Liquid || navigationGlass.material == ClassyMaterial.Solid),
                compactLiquidNoLens = liquidDebug?.noLens == true,
                compactPhotoSourceSurfaces = photoCapture?.let { it::sourceSurfaces },
                compactPhotoReference = photoCapture?.let { it::referenceFor },
                debugR66HeldInk = com.imsx3d.classy.BuildConfig.DEBUG && liquidDebug == null &&
                    requestedMaterial == ClassyMaterial.Liquid &&
                    activity?.intent?.getBooleanExtra("debug_r66_held_ink", false) == true,
                debugR67HeldInkScale = com.imsx3d.classy.BuildConfig.DEBUG &&
                    activity?.intent?.getBooleanExtra("debug_r67_held_ink_scale", false) == true,
            )
        }
    }
    val neutralNavigationBackdrop = com.imsx3d.classy.ui.classy.glass.rememberGlassPageBackdrop()
    val addMenu: @Composable (Modifier) -> Unit = { modifier ->
        MainAddMenu(
            canRefresh = canRefresh,
            onAddCourse = { navigator.openAddCourse() },
            onImport = { MainActivity.autoShowImportOnceState.value = true },
            onRefresh = {
                mainState.currentTable?.takeIf { canRefresh }?.let { table ->
                    ctxForExit.startActivity(android.content.Intent(ctxForExit,
                        com.imsx3d.classy.ui.screen.imports.JwImportActivity::class.java)
                        .putExtra(com.imsx3d.classy.ui.screen.imports.JwImportActivity.EXTRA_REFRESH_TABLE_ID, table.id))
                }
            },
            modifier = modifier,
            staticPhoto = if (style == ClassyTabBarStyle.Vertical) scheduleChrome.staticHeaderSource else null,
            neutralBackdrop = if (style == ClassyTabBarStyle.Vertical) neutralNavigationBackdrop else null,
            photoSelected = currentTab == Tab.Schedule,
            lightPalette = rememberDefaultNavigationUiPalette().lightNavigationPalette(),
            suppressCastShadow = pilotGlass != null,
            compactGlass = navigationGlass.takeIf { style == ClassyTabBarStyle.Floating },
            compactPhoto = photoCapture,
            compactLiquidTint = liquidDebug?.tint
                ?: CompactLiquidNavigationPolicy.tintForClarity(navigationGlass.clarity),
            compactLiquidNoLens = liquidDebug?.noLens == true,
        )
    }
    val photoFrame: ((androidx.compose.ui.geometry.Rect) -> CompactLiquidPhotoCapture.AppearanceFrame?)? =
        remember(photoCapture, density, liquidDebug) {
            if (liquidDebug == null) {
                { bounds -> photoCapture?.frameFor(bounds, with(density) { 8.dp.toPx() }) }
            } else null
        }
    CompositionLocalProvider(LocalClassyGlass provides surfaceGlass,
        LocalCompactPhotoFrame provides photoFrame,
        com.imsx3d.classy.ui.component.LocalScheduleChrome provides scheduleChrome,
        com.imsx3d.classy.ui.component.LocalCompactWithoutAdd provides (isCompact && !showCompactAddButton)) {
        val palette = rememberDefaultUiPalette()
        val pageColor = palette?.surfaces?.base ?: ClassyTheme.colors.page
        Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(if (taskCanvasVisible) Modifier.clearAndSetSemantics {} else Modifier)) {
        when (style) {
            ClassyTabBarStyle.Floating -> {
                val viewport = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
                val systemBottom = WindowInsets.navigationBars.getBottom(density)
                var overlayPx by remember(viewport, density.density, density.fontScale, showCompactAddButton, systemBottom) {
                    mutableIntStateOf(0)
                }
                val extra = (if (overlayPx > 0) with(density) { overlayPx.toDp() }
                    else ClassyTabBarSpec.floatingOccupied + with(density) { systemBottom.toDp() }) +
                    ClassyTabBarSpec.tailClearance
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().compactLiquidLiveSource(liveCapture).background(pageColor)) {
                        CompositionLocalProvider(LocalNavExtraBottomPadding provides extra) { tabs() }
                    }
                    val overlay = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .onGloballyPositioned { overlayPx = maxOf(overlayPx, it.size.height) }.testTag("navigation-overlay")
                    if (showCompactAddButton) {
                        CompactNavigationWithAdd(overlay, tabItems.size, tabBarState, bar,
                            followCollapsedCapsule = !isCompact, committedIndex = currentTab.ordinal, navigationItems = tabItems, addMenu = addMenu)
                    } else CompactNavigationWithAdd(overlay, tabItems.size, tabBarState, bar,
                        committedIndex = currentTab.ordinal, navigationItems = tabItems, showAction = false, addMenu = {})
                }
            }

            ClassyTabBarStyle.Vertical -> {
                val railAtEnd = com.imsx3d.classy.ui.component.LocalDebugRailAtEnd.current ?:
                    (AppPrefs.getNavigationPosition(ctxForExit) == com.imsx3d.classy.util.NavigationPosition.End)
                var railPx by remember(density.density, density.fontScale) { mutableIntStateOf(0) }
                val rail = if (railPx > 0) with(density) { railPx.toDp() } else ClassyTabBarSpec.railMinWidth
                val railShadow = surfaceGlass.spec(com.imsx3d.classy.ui.classy.glass.GlassThickness.Medium).shadowRadius
                val railShadowGutter = railShadow * 2 + railShadow / 6f
                Box(Modifier.fillMaxSize().background(pageColor)) {
                    Box(Modifier.fillMaxSize()) {
                        val readingInset = rail + RailMargin * 2
                        CompositionLocalProvider(
                            com.imsx3d.classy.ui.component.LocalNavStartPadding provides if (railAtEnd) 0.dp else readingInset,
                            com.imsx3d.classy.ui.component.LocalNavEndPadding provides if (railAtEnd) readingInset else 0.dp,
                        ) { tabs() }
                    }
                    Column(Modifier.align(if (railAtEnd) Alignment.CenterEnd else Alignment.CenterStart)
                        .then(Modifier.graphicsLayer {
                            translationY=(tabBarState.expandedMainPx-52.dp.toPx()).coerceAtLeast(0f)*tabBarState.collapse.value/2f
                            translationX=(tabBarState.expandedCrossPx-52.dp.toPx()).coerceAtLeast(0f)*
                                tabBarState.collapse.value/2f*(if(railAtEnd) 1f else -1f)
                        }).windowInsetsPadding(WindowInsets.safeDrawing).padding(RailMargin)
                        .verticalScroll(rememberScrollState())
                        .graphicsLayer {
                            val inset=(tabBarState.expandedCrossPx-52.dp.toPx()).coerceAtLeast(0f)*
                                tabBarState.collapse.value/2f
                            val overflow=30.dp.toPx()
                            shape=object : androidx.compose.ui.graphics.Shape {
                                override fun createOutline(bounds: androidx.compose.ui.geometry.Size,
                                    layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                                    density: androidx.compose.ui.unit.Density) =
                                    androidx.compose.ui.graphics.Outline.Rectangle(
                                        androidx.compose.ui.geometry.Rect(inset-overflow,-overflow,
                                            bounds.width-inset+overflow,bounds.height+overflow))
                            }
                            clip=true
                        }
                        .padding(vertical = railShadowGutter)
                        .onGloballyPositioned { railPx = maxOf(railPx, it.size.width) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        addMenu(Modifier)
                        bar(Modifier)
                    }
                }
            }

            ClassyTabBarStyle.WideFloating -> {
                val viewport = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
                val systemBottom = WindowInsets.navigationBars.getBottom(density)
                var overlayPx by remember(viewport, density.density, density.fontScale, systemBottom) {
                    mutableIntStateOf(0)
                }
                val extra = (if (overlayPx > 0) with(density) { overlayPx.toDp() }
                    else ClassyTabBarSpec.floatingOccupied + with(density) { systemBottom.toDp() }) +
                    ClassyTabBarSpec.tailClearance
                Box(Modifier.fillMaxSize().background(pageColor)) {
                    CompositionLocalProvider(LocalNavExtraBottomPadding provides extra) {
                        tabs()
                    }
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .onGloballyPositioned {
                            overlayPx = maxOf(overlayPx, it.size.height)
                        }.testTag("navigation-overlay")) {
                        bar(Modifier.align(Alignment.BottomCenter))
                        if (showCompactAddButton) {
                            addMenu(
                                Modifier.align(Alignment.BottomEnd)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(end = ClassyTabBarSpec.outerMargin)
                                    .height(ClassyTabBarSpec.thickness)
                            )
                        }
                    }
                }
            }
        }
        }
        MainImportHost(
            viewModel = mainVm,
            showDrafts = showImportDrafts,
            onDismissDrafts = { showImportDrafts = false },
            onTaskCanvasVisibility = { taskCanvasVisible = it },
            onExternalCanvasPlaced = { setCurrentTab(Tab.Schedule) },
        )
        }
    }
}

internal fun isDefaultUiCanvasRoute(route: SleepyRoute?): Boolean = when (route) {
    SleepyRoute.Main,
    SleepyRoute.SettingsHome,
    SleepyRoute.Appearance,
    SleepyRoute.ScheduleDisplay,
    SleepyRoute.General,
    SleepyRoute.AllTables,
    SleepyRoute.CourseList,
    SleepyRoute.WidgetManagement,
    is SleepyRoute.WidgetEdit -> true
    else -> false
}

private val RailMargin = 12.dp
