package com.imsx3d.classy


import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import com.imsx3d.classy.ui.nav.NavSession
import com.imsx3d.classy.ui.nav.ScheduleOpenDisposition
import com.imsx3d.classy.ui.nav.ScheduleOpenRequest
import com.imsx3d.classy.ui.nav.canOpenScheduleAfterPeriodEdit
import com.imsx3d.classy.ui.nav.rememberSleepyNavigator
import com.imsx3d.classy.ui.nav.scheduleOpenDisposition
import com.imsx3d.classy.ui.nav.SleepyNavHost
import com.imsx3d.classy.ui.nav.SleepyRoute
import com.imsx3d.classy.ui.nav.holdsUnsavedInput
import com.imsx3d.classy.ui.nav.SleepyNavigator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import android.widget.Toast
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.screen.schedule.ViewMode
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.jw.JwImportDraftCodec
import com.imsx3d.classy.ui.screen.imports.ImportDraft
import com.imsx3d.classy.ui.screen.imports.ImportReceiverActivity
import com.imsx3d.classy.ui.screen.imports.JwImportActivity
import com.imsx3d.classy.ui.screen.edit.AddCourseScreen
import com.imsx3d.classy.ui.classy.ClassyTabBarState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import com.imsx3d.classy.ui.screen.widget.WidgetManagementScreen
import com.imsx3d.classy.ui.screen.widget.WidgetEditScreen
import com.imsx3d.classy.ui.screen.mine.AllTablesScreen
import com.imsx3d.classy.ui.screen.mine.AppearanceScreen
import com.imsx3d.classy.ui.screen.mine.MineScreen
import com.imsx3d.classy.ui.screen.mine.EditTableScreen
import com.imsx3d.classy.ui.screen.mine.GeneralSettingsScreen
import com.imsx3d.classy.ui.screen.mine.HolidaySettingsScreen
import com.imsx3d.classy.ui.screen.mine.ExportScreen
import com.imsx3d.classy.ui.screen.mine.ReminderScreen
import com.imsx3d.classy.ui.screen.mine.AboutScreen
import com.imsx3d.classy.ui.screen.mine.LicenseScreen
import com.imsx3d.classy.data.CustomThemeStore
import com.imsx3d.classy.ui.screen.schedule.ScheduleScreen
import com.imsx3d.classy.ui.screen.today.TodayScreen
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.util.AppPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var realSystemDark: Boolean = false

    override fun attachBaseContext(newBase: android.content.Context) {
        val sysDark = (newBase.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        realSystemDark = sysDark
        val appDark = AppPrefs.isDarkMode(newBase, sysDark)
        val cfg = Configuration(newBase.resources.configuration)
        cfg.uiMode = (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (appDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        super.attachBaseContext(
            com.imsx3d.classy.util.LocaleHelper.wrapDefault(newBase.createConfigurationContext(cfg))
        )
    }

    companion object {
        const val EXTRA_COURSE_ID = "extra_course_id"
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val TAB_SCHEDULE = "schedule"
        fun intentForCourse(context: Context, courseId: Long): Intent {
            return Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_COURSE_ID, courseId)
            }
        }
        val pendingImportTextState: androidx.compose.runtime.MutableState<String?> =
            androidx.compose.runtime.mutableStateOf(null)
        val pendingImportTokenState = androidx.compose.runtime.mutableStateOf<String?>(null)
        internal var startedImportHost: MainActivity? = null
            private set
        var pendingImportToken: String?
            get() = pendingImportTokenState.value
            set(value) { pendingImportTokenState.value = value }
        @Volatile var incomingImportText: String? = null
        var pendingImportText: String?
            get() = pendingImportTextState.value
            set(v) { pendingImportTextState.value = v }
        val autoShowImportOnceState: androidx.compose.runtime.MutableState<Boolean> =
            androidx.compose.runtime.mutableStateOf(false)

    }

    private val scheduleOpenRequest by viewModels<ScheduleOpenRequest>()
    private val editingCourseFromIntent = MutableStateFlow<CourseEntity?>(null)
    private var pendingRecoveryRequests by mutableStateOf(
        com.imsx3d.classy.ui.screen.studio.PendingStudioRecoveryRequests()
    )
    internal var externalCanvasCanPrepare = false
    private var isMainImportRoute = false
    private var externalCanvasFrame: WarmExternalImportFrame? = null

    override fun onStart() {
        super.onStart()
        startedImportHost = this
    }

    override fun onStop() {
        if (startedImportHost === this) startedImportHost = null
        finishPreparingExternalCanvas()
        super.onStop()
    }

    internal fun prepareExternalCanvas(token: String): CompletableDeferred<Unit>? {
        val decor = window.decorView
        if (android.os.Build.VERSION.SDK_INT < 34 || !isMainImportRoute || !externalCanvasCanPrepare ||
            !decor.isShown || decor.windowVisibility != android.view.View.VISIBLE ||
            !decor.isHardwareAccelerated || externalCanvasFrame != null ||
            pendingImportToken != null || pendingImportText != null ||
            com.imsx3d.classy.util.PendingImportStore.active(this) != token) return null
        val frame = WarmExternalImportFrame(decor.viewTreeObserver, ::finishPreparingExternalCanvas)
        externalCanvasFrame = frame
        pendingImportToken = token
        return frame.ready
    }

    internal fun finishPreparingExternalCanvas() {
        if (android.os.Build.VERSION.SDK_INT >= 34) externalCanvasFrame?.close()
        externalCanvasFrame = null
    }

    internal fun externalCanvasPlaced() {
        if (android.os.Build.VERSION.SDK_INT >= 34) externalCanvasFrame?.awaitSubmission()
    }

    @androidx.annotation.RequiresApi(34)
    private class WarmExternalImportFrame(
        private val observer: android.view.ViewTreeObserver,
        onReady: () -> Unit,
    ) {
        val ready = CompletableDeferred<Unit>()
        private val frame = Runnable(onReady)
        private val visibility = android.view.ViewTreeObserver.OnWindowVisibilityChangeListener {
            if (it != android.view.View.VISIBLE) onReady()
        }
        private var registered = false

        init { observer.addOnWindowVisibilityChangeListener(visibility) }

        fun awaitSubmission() {
            if (!registered && observer.isAlive) {
                observer.registerFrameCommitCallback(frame)
                registered = true
            }
        }

        fun close() {
            if (observer.isAlive) {
                observer.removeOnWindowVisibilityChangeListener(visibility)
                if (registered) observer.unregisterFrameCommitCallback(frame)
            }
            ready.complete(Unit)
        }
    }
    val editingCourseFlow: StateFlow<CourseEntity?> = editingCourseFromIntent.asStateFlow()

    private val uiNightModeState: androidx.compose.runtime.MutableState<Int> =
        androidx.compose.runtime.mutableStateOf(Configuration.UI_MODE_NIGHT_UNDEFINED)

    private fun applyWindowBackground() {
        val dark = AppPrefs.isDarkMode(this, realSystemDark)
        val color = getColor(
            if (dark) com.imsx3d.classy.R.color.splash_background_dark
            else com.imsx3d.classy.R.color.splash_background
        )
        window.setBackgroundDrawable(ColorDrawable(color))
        window.decorView.setBackgroundColor(color)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        realSystemDark = (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        uiNightModeState.value = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        applyWindowBackground()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        val startupDeadline = android.os.SystemClock.uptimeMillis() + 1500L
        var initialContentCommitted = false
        splash.setKeepOnScreenCondition {
            !initialContentCommitted && android.os.SystemClock.uptimeMillis() < startupDeadline
        }
        super.onCreate(savedInstanceState)
        uiNightModeState.value = if (realSystemDark) Configuration.UI_MODE_NIGHT_YES
        else Configuration.UI_MODE_NIGHT_NO
        com.imsx3d.classy.util.UpdateManager.cleanOldApk(this)
        val startupDark = AppPrefs.isDarkMode(this, realSystemDark)
        val barStyle = androidx.activity.SystemBarStyle.auto(0, 0) { startupDark }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        applyWindowBackground()
        com.imsx3d.classy.util.HighRefreshRate.apply(this, com.imsx3d.classy.util.AppPrefs.isHighRefresh(this))
        com.imsx3d.classy.util.HighRefreshRate.reapplyAfterFirstFrame(this)
        val pendingStudioRecoveryIntent = (application as SleepyApp).studioRecoveryBlocked
        if (pendingStudioRecoveryIntent) queueRecoveryIntent(intent)
        else handleDeepLinkIntent(intent)
        com.imsx3d.classy.util.UpdateNotifier.loadDismissedVersion(this)
        com.imsx3d.classy.util.UpdateNotifier.maybeCheckOnStart(this, lifecycleScope)
        if (BuildConfig.DEBUG && intent.getBooleanExtra("mock_update", false)) {
            com.imsx3d.classy.util.UpdateNotifier.showMockUpdate()
        }
        setContent {
            val app = application as SleepyApp
            val recoveryStatus by app.studioRecovery.phase.collectAsState()
            if (recoveryStatus != com.imsx3d.classy.ui.screen.studio.StudioRecoveryPhase.Ready) {
                com.imsx3d.classy.ui.theme.SleepyThemeProvider(darkTheme = AppPrefs.isDarkMode(this@MainActivity,
                    uiNightModeState.value == Configuration.UI_MODE_NIGHT_YES)) {
                    com.imsx3d.classy.ui.screen.studio.StudioRecoveryScreen(app)
                }
                androidx.compose.runtime.SideEffect { initialContentCommitted = true }
                return@setContent
            }
            val queuedRecoveryRequests = pendingRecoveryRequests
            androidx.compose.runtime.LaunchedEffect(recoveryStatus, queuedRecoveryRequests) {
                val requests = pendingRecoveryRequests.takeIfReady(
                    recoveryStatus == com.imsx3d.classy.ui.screen.studio.StudioRecoveryPhase.Ready
                ) ?: return@LaunchedEffect
                intent.apply {
                    requests.courseId?.let { putExtra(EXTRA_COURSE_ID, it) }
                    if (requests.openSchedule) putExtra(EXTRA_OPEN_TAB, TAB_SCHEDULE)
                    requests.importText?.let {
                        putExtra(ImportReceiverActivity.EXTRA_IMPORT_TEXT, it)
                    }
                }
                if (handleDeepLinkIntent(intent)) {
                    pendingRecoveryRequests = com.imsx3d.classy.ui.screen.studio.PendingStudioRecoveryRequests()
                }
            }
            val systemDark = (uiNightModeState.value == Configuration.UI_MODE_NIGHT_YES)
            var themeMode by remember { mutableStateOf(AppPrefs.getThemeMode(this@MainActivity)) }
            var dark by remember(systemDark) { mutableStateOf(AppPrefs.isDarkMode(this@MainActivity, systemDark)) }
            fun applyTheme() { dark = AppPrefs.isDarkMode(this@MainActivity, systemDark) }
            val deepLinkCourse by editingCourseFlow.collectAsState()
            val themeKey by AppPrefs.themeKeyFlow(this@MainActivity).collectAsState(initial = AppPrefs.getThemeKey(this@MainActivity))
            val customThemesJson by CustomThemeStore.changes(this@MainActivity)
                .collectAsState(initial = "")
            SleepyThemeProvider(
                darkTheme = dark,
                themeKey = themeKey,
                customThemeVersion = customThemesJson
            ) {
                com.imsx3d.classy.ui.component.WhatsNewDialog()
                com.imsx3d.classy.diagnostics.DiagnosticsRoot {
                AppRoot(
                        scheduleOpenRequest = scheduleOpenRequest,
                        onInitialContentReady = { initialContentCommitted = true },
                        onMainImportRoute = { active ->
                            isMainImportRoute = active
                            if (!active) finishPreparingExternalCanvas()
                        },
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            AppPrefs.setThemeMode(this@MainActivity, mode)
                            themeMode = mode
                            applyTheme()
                            applyWindowBackground()
                            lifecycleScope.launch {
                                com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(this@MainActivity)
                            }
                        },
                        deepLinkCourse = deepLinkCourse,
                        onDeepLinkConsumed = { editingCourseFromIntent.value = null },
                        pendingImportText = pendingImportText ?: pendingImportToken,
                        consumePendingImportText = { MainActivity.pendingImportText = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if ((application as SleepyApp).studioRecoveryBlocked || !pendingRecoveryRequests.isEmpty) queueRecoveryIntent(intent)
        else handleDeepLinkIntent(intent)
    }

    private fun queueRecoveryIntent(intent: Intent?) {
        val importText = intent?.getStringExtra(
            ImportReceiverActivity.EXTRA_IMPORT_TEXT
        ) ?: incomingImportText
        pendingRecoveryRequests = pendingRecoveryRequests.merge(
            courseId = intent?.getLongExtra(EXTRA_COURSE_ID, -1L)?.takeIf { it > 0 },
            openSchedule = intent?.getStringExtra(EXTRA_OPEN_TAB) == TAB_SCHEDULE,
            importText = importText,
            refreshStoredImport = com.imsx3d.classy.util.PendingImportStore.active(this) != null
        )
    }

    private fun handleDeepLinkIntent(intent: Intent?): Boolean {
        if ((application as SleepyApp).studioRecoveryBlocked) return false
        pendingImportToken = com.imsx3d.classy.util.PendingImportStore.active(this)

        if (intent?.getStringExtra(EXTRA_OPEN_TAB) == TAB_SCHEDULE) {
            scheduleOpenRequest.receive()
            intent.removeExtra(EXTRA_OPEN_TAB)
        }
        val importText = intent?.getStringExtra(
            ImportReceiverActivity.EXTRA_IMPORT_TEXT
        ) ?: com.imsx3d.classy.MainActivity.incomingImportText
        if (!importText.isNullOrBlank()) {
            com.imsx3d.classy.MainActivity.pendingImportText = importText
            com.imsx3d.classy.MainActivity.incomingImportText = null
            intent?.removeExtra(ImportReceiverActivity.EXTRA_IMPORT_TEXT)
        }
        val courseId = intent?.getLongExtra(EXTRA_COURSE_ID, -1L) ?: -1L
        if (courseId <= 0) return true
        if (editingCourseFromIntent.value?.id == courseId) {
            intent?.removeExtra(EXTRA_COURSE_ID)
            return true
        }
        intent?.removeExtra(EXTRA_COURSE_ID)
        lifecycleScope.launch {
            try {
                val course = (application as SleepyApp).repository.getCourse(courseId)
                editingCourseFromIntent.value = course
            } catch (e: Throwable) {
                if (intent != null && intent === this@MainActivity.intent && !intent.hasExtra(EXTRA_COURSE_ID))
                    intent.putExtra(EXTRA_COURSE_ID, courseId)
                android.util.Log.e("Classy", "deep link course lookup failed", e)
            }
        }
        return true
    }
}

internal enum class Tab(val labelRes: Int, val icon: ImageVector) {
    Today(R.string.tab_today, Icons.Outlined.Today),
    Schedule(R.string.tab_schedule, Icons.Outlined.CalendarMonth),
    Mine(R.string.tab_mine, Icons.Outlined.Person)
}

@Composable
internal fun AppRoot(
    scheduleOpenRequest: ScheduleOpenRequest = viewModel(),
    onInitialContentReady: () -> Unit = {},
    onMainImportRoute: (Boolean) -> Unit = {},
    themeMode: String = AppPrefs.THEME_MODE_SYSTEM,
    onThemeModeChange: (String) -> Unit = {},
    deepLinkCourse: CourseEntity? = null,
    onDeepLinkConsumed: () -> Unit = {},
    pendingImportText: String? = null,
    consumePendingImportText: () -> Unit = {}
) {
    com.imsx3d.classy.ui.screen.mine.ReminderDeliveryPromptHost()
    var currentTab by rememberSaveable { mutableStateOf(Tab.Schedule) }
    val context = LocalContext.current
    var scheduleViewMode by rememberSaveable {
        mutableStateOf(
            if (AppPrefs.getStartView(context) == "cards") ViewMode.Cards else ViewMode.Full
        )
    }
    var dockMaterial by remember { mutableStateOf(AppPrefs.getDockMaterialChoice(context)) }
    var dockThemeTint by remember { mutableStateOf(AppPrefs.isDockThemeTint(context)) }
    var dockClarity by remember { mutableStateOf(AppPrefs.getDockClarity(context)) }
    LaunchedEffect(context) {
        AppPrefs.changeBus.collect { key ->
            if (key == "__appearance__") {
                dockMaterial = AppPrefs.getDockMaterialChoice(context)
                dockThemeTint = AppPrefs.isDockThemeTint(context)
                dockClarity = AppPrefs.getDockClarity(context)
            }
        }
    }
    val mainScope = rememberCoroutineScope()
    val mainVm: ScheduleViewModel = viewModel()
    val mainState by mainVm.state.collectAsState()
    val initialDataReady = !mainState.loading
    androidx.compose.runtime.SideEffect {
        if (initialDataReady) onInitialContentReady()
    }
    androidx.activity.compose.ReportDrawnWhen { initialDataReady }
    val initialRoute = remember {
        val external = (context as? android.app.Activity)?.intent?.let {
            it.action != android.content.Intent.ACTION_MAIN || it.data != null || pendingImportText != null
        } ?: false
        if (com.imsx3d.classy.util.GuidePrefs.offerWelcome(context, external))
            com.imsx3d.classy.ui.nav.SleepyRoute.Welcome else com.imsx3d.classy.ui.nav.SleepyRoute.Main
    }
    val navigator = rememberSleepyNavigator(initialRoute)
    val nav = navigator.backStack
    val isMainImportRoute = nav.lastOrNull() == com.imsx3d.classy.ui.nav.SleepyRoute.Main
    androidx.compose.runtime.SideEffect { onMainImportRoute(isMainImportRoute) }
    val tabBarState = remember { ClassyTabBarState() }

    LaunchedEffect(pendingImportText) {
        if (pendingImportText != null) {
            if (nav.none { it.holdsUnsavedInput() }) navigator.popToMain()
        }
    }

    fun openSchedule() {
        currentTab = Tab.Schedule
        navigator.popToMain()
    }
    val pendingScheduleOpen by scheduleOpenRequest.pending.collectAsState()
    val importPending by rememberUpdatedState(pendingImportText != null)
    val disposition = scheduleOpenDisposition(nav, importPending)
    LaunchedEffect(pendingScheduleOpen, disposition) {
        if (!pendingScheduleOpen) return@LaunchedEffect
        when (disposition) {
            ScheduleOpenDisposition.WaitForPeriodExit -> Unit
            ScheduleOpenDisposition.Drop -> scheduleOpenRequest.consume()
            ScheduleOpenDisposition.Open -> if (scheduleOpenRequest.consume()) openSchedule()
        }
    }

    com.imsx3d.classy.ui.classy.SceneAccentProvider {
    SleepyNavHost(
        nav = nav,
        navigator = navigator,
        currentTab = currentTab,
        setCurrentTab = { currentTab = it },
        dockMaterial = dockMaterial,
        onDockMaterialChange = { dockMaterial = it },
        dockThemeTint = dockThemeTint,
        onDockThemeTintChange = { dockThemeTint = it },
        dockClarity = dockClarity,
        onDockClarityChange = { dockClarity = it },
        scheduleViewMode = scheduleViewMode,
        onScheduleViewModeChange = { scheduleViewMode = it },
        themeMode = themeMode,
        onThemeModeChange = onThemeModeChange,
        deepLinkCourse = deepLinkCourse,
        onDeepLinkConsumed = onDeepLinkConsumed,
        pendingPeriodScheduleOpen = pendingScheduleOpen && disposition == ScheduleOpenDisposition.WaitForPeriodExit,
        onDeclinePeriodScheduleOpen = { scheduleOpenRequest.consume() },
        onExitPeriodEditor = { key ->
            if (nav.lastOrNull() == key) {
                val requested = scheduleOpenRequest.consume()
                if (requested && !importPending && canOpenScheduleAfterPeriodEdit(nav)) openSchedule()
                else navigator.pop()
            }
        },
        mainVm = mainVm,
        currentTableId = mainState.currentTable?.id,
        mainScope = mainScope,
        onCreateNewTable = {
            mainScope.launch {
                val previousId = mainVm.state.value.currentTable?.id ?: NavSession.NO_ID
                val newId = mainVm.createEmptyTable(commitSelection = false)
                navigator.openEditTable(tableId = newId, pendingNew = newId, prevDefault = previousId)
            }
        },
        tabBarState = tabBarState,
    )
    }
}

@Composable
internal fun MainTabs(
    currentTab: Tab,
    setCurrentTab: (Tab) -> Unit,
    navigator: SleepyNavigator,
    mainVm: ScheduleViewModel,
    mainScope: CoroutineScope,
    viewMode: ViewMode,
    onViewModeChange: (ViewMode) -> Unit,
    onCreateNewTable: () -> Unit,
    onOpenImportDrafts: () -> Unit,
    holder: SaveableStateHolder,
    presentation: com.imsx3d.classy.ui.component.MainTabPresentation<Tab>,
    mountAllTabsInitially: Boolean,
    canRefresh: Boolean,
    compactPhotoRecorder: com.imsx3d.classy.ui.classy.glass.CompactLiquidPhotoCapture?,
    updateNoticeVisible: Boolean = false,
    contentInsets: WindowInsets = WindowInsets(0,0,0,0),
) {
    val session = navigator.session
    val context = LocalContext.current
    val tabsState by mainVm.state.collectAsState()
    val courseColorSlots = androidx.compose.runtime.remember(tabsState.courses) {
        com.imsx3d.classy.util.CourseColorUtil.slotsFor(tabsState.courses)
    }
    androidx.compose.runtime.CompositionLocalProvider(
        com.imsx3d.classy.util.LocalCourseColorSlots provides courseColorSlots
    ) {
    com.imsx3d.classy.ui.component.MainTabTransition(currentTab, Tab.entries, presentation, mountAllTabsInitially) { visibleTab ->
    val defaultUiPalette = rememberDefaultUiPalette()
    val destination: @Composable () -> Unit = {
    when (visibleTab) {
        Tab.Schedule -> holder.SaveableStateProvider(visibleTab.name) {
            ScheduleScreen(
                viewMode = viewMode,
                onViewModeChange = onViewModeChange,
                onGoImport = { MainActivity.autoShowImportOnceState.value = true },
                onManualAdd = { navigator.openAddCourse() },
                onQuickAdd = { navigator.openAddCourse(prefill = it) },
                onCreateTable = onCreateNewTable,
                onOpenSemester = { navigator.openSemester() },
                onOpenStudio = { navigator.openStudio() },
                onManageTable = { tableId -> navigator.openEditTable(tableId = tableId) },
                viewModel = mainVm,
                onEditCourse = { course, week -> session.beginEditCourse(course); navigator.openAddCourse(course.id, editing = true, occurrenceWeek = week) })
        }
        Tab.Today -> holder.SaveableStateProvider(visibleTab.name) {
            TodayScreen(onEditCourse = { course, week -> session.beginEditCourse(course); navigator.openAddCourse(course.id, editing = true, occurrenceWeek = week) })
        }
        Tab.Mine -> holder.SaveableStateProvider(visibleTab.name) {
            MineScreen(
                onOpenTables = { navigator.openAllTables() },
                onOpenCourses = { navigator.openCourseList() },
                onOpenPeriodTables = { navigator.openPeriodTables() },
                onImport = { MainActivity.autoShowImportOnceState.value = true },
                onExport = { navigator.openExport() },
                onOpenDrafts = onOpenImportDrafts,
                canRefresh = canRefresh,
                onRefresh = { tabsState.currentTable?.let { table ->
                    context.startActivity(Intent(context, JwImportActivity::class.java)
                        .putExtra(JwImportActivity.EXTRA_REFRESH_TABLE_ID, table.id))
                } },
                onOpenCurrentWeek = {
                    tabsState.currentTable?.let { table ->
                        mainVm.changeWeek(com.imsx3d.classy.util.DateUtils.currentWeek(table.startDate).coerceIn(1, table.maxWeek.coerceAtLeast(1)))
                    }
                    setCurrentTab(Tab.Schedule)
                },
                onOpenSettings = { navigator.openSettings() },
                onOpenAppearance = { navigator.openAppearance() },
                onOpenWidgets = { navigator.openWidgetManagement() },
                onOpenReminder = { navigator.openReminder() },
                onOpenAbout = { navigator.openAbout() },
                onOpenGuide = { navigator.openGuide() },
                updateNoticeVisible = updateNoticeVisible)
        }
    }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        com.imsx3d.classy.ui.theme.LocalDefaultUiPalette provides defaultUiPalette,
        com.imsx3d.classy.ui.classy.glass.LocalCompactLiquidPhotoCapture provides compactPhotoRecorder.takeIf { visibleTab == Tab.Schedule },
    ) {
    if (visibleTab == Tab.Schedule) destination()
    else {
        com.imsx3d.classy.ui.classy.glass.ClassyGlassContent(
        glass = com.imsx3d.classy.ui.classy.glass.LocalClassyGlass.current,
        edgeHeight = 0.dp,
        pageColor = defaultUiPalette?.surfaces?.base ?: com.imsx3d.classy.ui.classy.ClassyTheme.colors.page,
        modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(contentInsets).padding(
                start = com.imsx3d.classy.ui.component.LocalNavStartPadding.current,
                end = com.imsx3d.classy.ui.component.LocalNavEndPadding.current,
            )) {
                destination()
            }
        }
    }
    }
    }
    }
}
