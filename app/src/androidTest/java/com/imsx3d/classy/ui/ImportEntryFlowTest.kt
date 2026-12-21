package com.imsx3d.classy.ui

import android.view.inspector.WindowInspector
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.R
import com.imsx3d.classy.AppRoot
import com.imsx3d.classy.MainActivity
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.classy.glass.ClassyMaterial
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.ui.classy.glass.rememberClassyGlass
import com.imsx3d.classy.ui.screen.imports.ImportDraftTask
import com.imsx3d.classy.ui.screen.imports.ImportSheet
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.DefaultUiPalette
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import com.imsx3d.classy.ui.theme.SurfaceLadder
import com.imsx3d.classy.ui.theme.fieldSurface
import com.imsx3d.classy.util.PendingImportStore
import com.imsx3d.classy.util.hct.Hct
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportEntryFlowTest {
    private val compose = createComposeRule()
    @get:Rule val rules: org.junit.rules.TestRule = org.junit.rules.RuleChain.outerRule(ClassyForegroundRule()).around(compose)
    private fun label(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @OptIn(ExperimentalMaterial3Api::class)
    private fun open(vm: ScheduleViewModel? = null, darkTheme: Boolean = false, reducedMotion: Boolean = false,
        defaultAppearance: Boolean = false,
        onDismiss: () -> Unit = {}) {
        compose.setContent {
            SleepyThemeProvider(darkTheme = darkTheme) {
                val importContent: @Composable () -> Unit = {
                    ImportSheet(rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        onDismiss = onDismiss, onJwImportRequested = {}, onImported = {},
                        viewModel=vm ?: androidx.lifecycle.viewmodel.compose.viewModel())
                }
                if (reducedMotion) {
                    val glass = rememberClassyGlass(ClassyMaterial.Solid, reducedMotionOverride = true)
                    CompositionLocalProvider(LocalClassyGlass provides glass, content = importContent)
                } else if (defaultAppearance) {
                    val base = LocalContext.current
                    val isolated = androidx.compose.runtime.remember(base) {
                        object : android.content.ContextWrapper(base) {
                            override fun getFilesDir() = java.io.File(base.cacheDir, "import-default-appearance")
                            override fun getSharedPreferences(name: String, mode: Int) =
                                base.getSharedPreferences("import-default-appearance-$name", mode)
                        }
                    }
                    CompositionLocalProvider(LocalContext provides isolated, content = importContent)
                } else importContent()
            }
        }
    }

    @Test fun lightImportTaskUsesDefaultCanvasAndFieldAtRest() = verifyImportTaskAppearance(dark = false)

    @Test fun darkImportTaskUsesDefaultCanvasAndFieldAtRest() = verifyImportTaskAppearance(dark = true)

    @Test fun draftsFromMySlideOverTheUndimmedActivityWithoutOpeningAWindow() {
        val show = mutableStateOf(false)
        val sourceColor = Color(0xFF649AC2)
        val taskColor = DefaultUiPalette.forScheduleDisplay(false).surfaces.base
        compose.setContent {
            SleepyThemeProvider(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Box(Modifier.fillMaxSize().background(sourceColor).testTag("drafts-source-root")) {
                        val drafts = updateTransition(show.value, label = "drafts-test")
                        if (drafts.currentState || drafts.targetState) drafts.ImportDraftTask(
                            emptyList(), { show.value = false }, {}, {},
                        )
                    }
                }
            }
        }
        val windows = compose.runOnIdle { WindowInspector.getGlobalWindowViews().size }
        val source = compose.onNodeWithTag("drafts-source-root")
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { show.value = true }
            var sawSlideEdge = false
            repeat(16) {
                compose.mainClock.advanceTimeByFrame()
                val pixels = source.captureToImage().toPixelMap()
                val sampleLeft = pixels[pixels.width / 8, pixels.height / 4].toArgb()
                val sampleRight = pixels[pixels.width * 7 / 8, pixels.height / 4].toArgb()
                val surfaces = setOf(sourceColor.toArgb(), taskColor.toArgb())
                assertTrue("The uncovered source and draft canvas stay undimmed",
                    sampleLeft in surfaces && sampleRight in surfaces)
                if (sampleLeft == sourceColor.toArgb() && sampleRight == taskColor.toArgb()) {
                    sawSlideEdge = true
                }
                compose.runOnIdle { assertEquals(windows, WindowInspector.getGlobalWindowViews().size) }
            }
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) assertTrue(sawSlideEdge)
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithText(label(R.string.import_drafts)).assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        compose.onNodeWithText(label(R.string.import_drafts)).assertDoesNotExist()
    }

    @Test fun sameWindowSourceCanDismissWithSystemBack() {
        var dismissed = false
        open(onDismiss = { dismissed = true })
        compose.onNodeWithText(label(R.string.import_file)).assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        compose.runOnIdle { assertTrue(dismissed) }
    }

    private fun verifyImportTaskAppearance(dark: Boolean) {
        open(darkTheme = dark, defaultAppearance = true)
        val source = compose.onNodeWithText(label(R.string.import_file))
        source.assertIsDisplayed()
        compose.onNodeWithText(label(R.string.import_paste)).performClick()
        source.assertDoesNotExist()
        val canvas = DefaultUiPalette.forScheduleDisplay(dark).surfaces.base
        fun verifyCanvas() {
            val pixels = compose.onAllNodesWithTag("import-task-canvas").onLast().captureToImage().toPixelMap()
            val renderedCanvas = pixels[pixels.width / 32, pixels.height / 2].toArgb()
            assertEquals(canvas.toArgb(), renderedCanvas)
            if (!dark) assertEquals(0xFFFDFCFD.toInt(), renderedCanvas)
        }
        verifyCanvas()
        val field = compose.onNode(hasSetTextAction()).captureToImage().toPixelMap()
        val renderedField = field[field.width / 2, field.height / 2].toArgb()
        assertEquals(fieldSurface(canvas, dark, defaultUi = true).resting.toArgb(), renderedField)
        if (!dark) {
            val host = Hct.fromInt(canvas.toArgb())
            val editable = Hct.from(host.hue, minOf(host.chroma, SurfaceLadder.MAX_CHROMA), host.tone - 2.0)
            assertEquals(0xFFF7F6F7.toInt(), renderedField)
            assertEquals(editable.toInt(), renderedField)
            assertTrue(Hct.fromInt(renderedField).tone < host.tone)
        }
        compose.onNodeWithText(label(R.string.guide_next)).assertIsNotEnabled()
        val sourceWindows = compose.runOnIdle { WindowInspector.getGlobalWindowViews().toSet() }
        fun verifyTaskWindows() = compose.runOnIdle {
            val taskWindows = WindowInspector.getGlobalWindowViews().filter { it !in sourceWindows }
            assertTrue("A full-screen task window must be present", taskWindows.isNotEmpty())
            taskWindows.forEach { view ->
                val attributes = view.layoutParams as android.view.WindowManager.LayoutParams
                assertEquals("Task navigation must preserve the source page brightness", 0,
                    attributes.flags and android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                assertEquals(0f, attributes.dimAmount, 0f)
            }
        }
        compose.onNodeWithText(label(R.string.import_supported_formats)).performClick()
        compose.onNodeWithText(label(R.string.format_csv)).assertIsDisplayed()
        verifyCanvas()
        verifyTaskWindows()
        compose.onNodeWithText(label(R.string.format_csv)).performClick()
        verifyCanvas()
        verifyTaskWindows()
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        compose.onNodeWithText(label(R.string.format_csv)).assertIsDisplayed()
        verifyTaskWindows()
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        source.assertIsDisplayed()
    }

    @Test fun scannedTimetableWaitsForConfirmationBeforeWriting() = runBlocking<Unit> {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val repository = SleepyApp.get().repository
        val before = repository.getAllTables()
        val monitor = object : android.app.Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: android.content.Intent): android.app.Instrumentation.ActivityResult? {
                if (intent.action != "com.google.zxing.client.android.SCAN") return null
                val sample = "#classy-v1\nTScan sample|2026-09-07|20|12\nNd\nCStudio|2|3-4|1-16|Teacher|Room B||||"
                return android.app.Instrumentation.ActivityResult(android.app.Activity.RESULT_OK,
                    android.content.Intent().putExtra("SCAN_RESULT_FORMAT", "QR_CODE").putExtra("SCAN_RESULT", sample))
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            open()
            compose.onNodeWithText(label(R.string.import_qr)).performClick()
            fun awaitText(id: Int) = compose.waitUntil(8000) {
                compose.onAllNodesWithText(label(id)).fetchSemanticsNodes().isNotEmpty()
            }
            if (before.isNotEmpty()) {
                awaitText(R.string.reimport_as_new)
                compose.onNodeWithText(label(R.string.reimport_as_new)).performClick()
            }
            val firstImport = before.isEmpty()
            awaitText(if (firstImport) R.string.import_confirm else R.string.import_confirm_title)
            val submit = if (firstImport) R.string.tc_import_submit else R.string.import_confirm
            compose.onNodeWithText(label(submit)).assertIsEnabled()
            assertEquals(before, repository.getAllTables())
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    @Test fun sourceChoicesStayCompactAndHelpReturnsToChoices() {
        open()
        val top = compose.onNodeWithText(label(R.string.import_title)).getUnclippedBoundsInRoot().top
        val bottom = compose.onNodeWithText(label(R.string.import_file)).getUnclippedBoundsInRoot().bottom
        org.junit.Assert.assertTrue(bottom - top <= 480.dp)
        compose.onNodeWithText(label(R.string.import_jw)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.import_file)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.tc_import_jw_help)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.tc_import_file_help)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.format_csv)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.import_supported_formats)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.import_paste)).performClick()
        compose.onNodeWithText(label(R.string.import_supported_formats)).performClick()
        compose.onNodeWithText(label(R.string.format_csv)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.back)).assertDoesNotExist()
        compose.onAllNodesWithContentDescription(label(R.string.back)).onLast().performClick()
        compose.onAllNodesWithContentDescription(label(R.string.back)).onLast().performClick()
        compose.onNodeWithText(label(R.string.import_file)).assertIsDisplayed()
    }

    @Test fun pasteHandoffKeepsTaskCanvasBeforeAndAfterTheSourceExit() {
        open()
        val source = compose.onNodeWithText(label(R.string.import_file))
        source.assertIsDisplayed()
        val windowCount = compose.runOnIdle { WindowInspector.getGlobalWindowViews().size }
        fun textPresent(id: Int) = compose.onAllNodesWithText(label(id)).fetchSemanticsNodes().isNotEmpty()
        fun tagged(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText(label(R.string.import_paste)).performClick()
            var formMountedBeforeSourceExit = false
            var checkedFormPixels = false
            repeat(55) { frame ->
                compose.mainClock.advanceTimeByFrame()
                val sourcePresent = textPresent(R.string.import_file)
                val pasteForm = tagged("import-paste-title") && tagged("import-paste-field")
                if (sourcePresent && pasteForm) formMountedBeforeSourceExit = true
                assertTrue("Bare frame without source or laid out paste content: $frame", sourcePresent || pasteForm)
                compose.runOnIdle { assertTrue(WindowInspector.getGlobalWindowViews().size <= windowCount) }
                if (!sourcePresent && !checkedFormPixels) {
                    assertInk("import-paste-title")
                    checkedFormPixels = true
                }
            }
            assertTrue("The paste form must be ready before source leaves", formMountedBeforeSourceExit)
            assertTrue("The paste task never took over", checkedFormPixels)
            compose.onNode(hasSetTextAction()).assertIsEnabled()
            compose.onAllNodesWithContentDescription(label(R.string.back)).onLast().performClick()
            var formRetainedDuringReturn = false
            repeat(55) { frame ->
                compose.mainClock.advanceTimeByFrame()
                val sourcePresent = textPresent(R.string.import_file)
                val pasteForm = tagged("import-paste-title") && tagged("import-paste-field")
                if (sourcePresent && pasteForm) formRetainedDuringReturn = true
                assertTrue("Bare paste return frame: $frame", sourcePresent || pasteForm)
            }
            assertTrue("Returning source must lay out before the paste form leaves", formRetainedDuringReturn)
        } finally { compose.mainClock.autoAdvance = true }
        source.assertIsDisplayed()
        compose.onNodeWithTag("import-task-handoff").assertDoesNotExist()
    }

    private fun assertInk(tag: String) {
        val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        var darkest = 1f
        var lightest = 0f
        for (row in 0 until pixels.height) for (column in 0 until pixels.width) {
            val luminance = pixels[column, row].luminance()
            darkest = minOf(darkest, luminance)
            lightest = maxOf(lightest, luminance)
        }
        assertTrue("Task content $tag has no rendered ink", lightest - darkest > .20f)
    }

    @Test fun guideImportReturnsToTheSameLessonStepFromBackAndOutsideTap() = runBlocking<Unit> {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val repository = SleepyApp.get().repository
        val tablesBefore = repository.getAllTables()
        val coursesBefore = tablesBefore.associate { it.id to repository.getCourses(it.id) }
        val periodsBefore = repository.getAllPeriodTables()
        val initialContentReady = java.util.concurrent.atomic.AtomicBoolean(false)
        lateinit var hostView: android.view.View
        compose.setContent {
            hostView = LocalView.current
            SleepyThemeProvider { AppRoot(onInitialContentReady = { initialContentReady.set(true) }) }
        }
        fun guideAction(text: String): SemanticsNodeInteraction {
            val matcher = hasText(text)
            if (compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) {
                compose.waitUntil(8_000) {
                    compose.onAllNodes(hasScrollToIndexAction(), useUnmergedTree = true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                compose.onAllNodes(hasScrollToIndexAction(), useUnmergedTree = true)
                    .onLast().performScrollToNode(matcher)
            }
            val owner = hasClickAction() and (matcher or hasAnyDescendant(matcher))
            return compose.onNode(owner, useUnmergedTree = true).performScrollTo()
                .assertIsDisplayed().assertIsEnabled()
        }
        fun clickSetting(text: String) {
            guideAction(text).performClick()
        }
        fun assertLessonStep(step: Int) {
            val matcher = hasText(context.getString(R.string.guide_step, step, 3))
            compose.waitUntil(8_000) {
                compose.onAllNodes(hasScrollToIndexAction(), useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onAllNodes(hasScrollToIndexAction(), useUnmergedTree = true)
                .onLast().performScrollToNode(matcher)
            compose.onNode(matcher, useUnmergedTree = true).assertIsDisplayed()
        }
        try {
        val topic = context.resources.getStringArray(R.array.guide_topics)[1]
        val fileAction = compose.onNode(hasText(label(R.string.import_file)) and hasClickAction())
        compose.waitUntil(15_000) { initialContentReady.get() }
        compose.waitForIdle()
        val mineTab = compose.onNode(hasText(label(R.string.tab_mine)) and hasClickAction())
        mineTab.performClick()
        compose.waitUntil(8_000) {
            compose.onAllNodes(hasText(label(R.string.tab_mine)) and isSelected()).fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText(label(R.string.mine_schedule_data), useUnmergedTree = true).assertIsDisplayed()
        compose.waitForIdle()
        mineTab.assertIsSelected()
        val mineList = compose.onNode(hasScrollAction() and
            hasAnyDescendant(hasText(label(R.string.all_tables))), useUnmergedTree = true)
        repeat(4) {
            mineList.performTouchInput {
                swipe(androidx.compose.ui.geometry.Offset(width * .25f, height * .65f),
                    androidx.compose.ui.geometry.Offset(width * .25f, height * .25f), 450)
            }
        }
        mineTab.assertIsSelected()
        val guideEntry = guideAction(label(R.string.guide_title))
        val guideTap = guideEntry.fetchSemanticsNode().boundsInRoot.center
        val navigationControls = compose.onAllNodes(hasClickAction() and
            hasAnyAncestor(hasTestTag("navigation-overlay")), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertTrue("Guide touch must clear navigation controls", navigationControls.none {
            it.boundsInRoot.contains(guideTap)
        })
        guideEntry.performClick()
        compose.waitUntil(8_000) {
            compose.onAllNodesWithText(label(R.string.guide_subtitle), useUnmergedTree = true)
                .fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText(label(R.string.guide_subtitle), useUnmergedTree = true).assertIsDisplayed()
        clickSetting(topic)
        assertLessonStep(1)
        clickSetting(label(R.string.guide_next))
        assertLessonStep(2)
        clickSetting(label(R.string.import_title))
        fileAction.assertIsDisplayed()
        compose.onNode(hasText(label(R.string.import_paste)) and hasClickAction()).performClick()
        compose.onNodeWithTag("import-paste-field").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        fileAction.assertIsDisplayed()
        compose.onNodeWithTag("import-paste-field").assertDoesNotExist()
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        fileAction.assertDoesNotExist()
        assertLessonStep(2)

        clickSetting(label(R.string.guide_previous))
        assertLessonStep(1)
        clickSetting(label(R.string.import_title))
        fileAction.assertIsDisplayed()
        val (tapX, tapY) = compose.runOnIdle {
            val origin = IntArray(2).also(hostView::getLocationOnScreen)
            origin[0] + hostView.width / 2 to origin[1] + hostView.height / 5
        }
        instrumentation.uiAutomation.executeShellCommand("input tap $tapX $tapY").use { descriptor ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
        }
        fileAction.assertDoesNotExist()
        assertLessonStep(1)
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        guideAction(topic).assertIsDisplayed()
        assertEquals(tablesBefore, repository.getAllTables())
        assertEquals(coursesBefore, tablesBefore.associate { it.id to repository.getCourses(it.id) })
        assertEquals(periodsBefore, repository.getAllPeriodTables())
        } catch (failure: Throwable) {
            val dir = java.io.File(context.filesDir, "guide-entry-failure").apply { mkdirs() }
            android.util.Log.e("GuideEntryFailure", "Failure snapshot at ${dir.absolutePath}", failure)
            runCatching {
                val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true)
                val count = roots.fetchSemanticsNodes(atLeastOneRootRequired = false).size
                java.io.File(dir, "unmerged.txt").writeText(buildString {
                    appendLine("roots=$count")
                    repeat(count) { index ->
                        appendLine("ROOT $index")
                        appendLine(runCatching { roots[index].printToString() }.getOrElse { error ->
                            android.util.Log.e("GuideEntryFailure", "Cannot print root $index", error)
                            error.stackTraceToString()
                        })
                    }
                })
            }.onFailure { android.util.Log.e("GuideEntryFailure", "Cannot export roots", it) }
            runCatching {
                val image = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
                try { java.io.File(dir, "screen.png").outputStream().use {
                    check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                } } finally { image.recycle() }
            }.onFailure { android.util.Log.e("GuideEntryFailure", "Cannot export screenshot", it) }
            throw failure
        }
    }

    @Test fun semesterEmptyActionUsesScheduleImportHostAndCancelDoesNotImport() = kotlinx.coroutines.runBlocking<Unit> {
        val repo = SleepyApp.get().repository
        val previous = repo.getDefaultTable()?.id
        val table = repo.insertTable(TimeTableEntity(name = "Empty semester fixture", startDate = "2026-09-07"))
        try {
            repo.setDefault(table)
            val tableIdsBefore = repo.getAllTables().map { it.id }.toSet()
            compose.setContent { SleepyThemeProvider { AppRoot() } }
            val actions = label(R.string.schedule_actions)
            compose.waitUntil(8000) { compose.onAllNodesWithContentDescription(actions).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription(actions).performClick()
            compose.onNodeWithText(label(R.string.semester_schedule_title)).performClick()
            val import = label(R.string.semester_import_courses)
            compose.waitUntil(8000) { compose.onAllNodesWithText(import).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(import).performScrollTo().assertIsEnabled().performClick()
            compose.onNodeWithText(label(R.string.import_jw)).assertIsDisplayed()
            compose.onNodeWithText(label(R.string.import_file)).assertIsDisplayed()
            androidx.test.espresso.Espresso.pressBackUnconditionally()
            compose.onNodeWithText(label(R.string.import_jw)).assertDoesNotExist()
            compose.onNodeWithContentDescription(actions).assertIsDisplayed()
            org.junit.Assert.assertEquals(tableIdsBefore, repo.getAllTables().map { it.id }.toSet())
            org.junit.Assert.assertTrue(repo.getCourses(table).isEmpty())
        } finally {
            repo.deleteTable(table)
            previous?.let { repo.setDefault(it) }
        }
    }

    @Test fun validPreviewBackKeepsInputWithoutApplying() = kotlinx.coroutines.runBlocking<Unit> {
        val repo=com.imsx3d.classy.SleepyApp.get().repository
        val previous=repo.getDefaultTable()?.id
        val table=repo.insertTable(com.imsx3d.classy.data.entity.TimeTableEntity(name="Preview fixture",startDate="2026-03-02"))
        val store=androidx.lifecycle.ViewModelStore()
        lateinit var vm: com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
        try {
        compose.runOnIdle {vm=com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel();store.put("preview",vm);vm.selectTable(table)}
        compose.waitUntil(8000) {!vm.state.value.loading && vm.state.value.effectiveCurrentTable?.id==table}
        open(vm)
        compose.onNodeWithText(label(R.string.import_paste)).performClick()
        val sample = "#classy-v1\nTPreview Test|2026-03-02|20|12\nNd\nCTest Course|1|1-2|1-16|Teacher|A101||||"
        compose.onNode(hasSetTextAction()).performTextInput(sample)
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.onNodeWithText(label(R.string.guide_next)).performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText(label(R.string.reimport_destination)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(label(R.string.reimport_destination)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.reimport_as_new)).performClick()
        compose.onNodeWithText(label(R.string.import_confirm_title)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.import_table_name)).assertIsDisplayed()
        compose.onNode(hasSetTextAction() and hasText("Preview Test")).performTextReplacement("Discarded name")
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        compose.onNodeWithText(label(R.string.unsaved_discard)).performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText(label(R.string.reimport_destination)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(label(R.string.reimport_as_new)).performClick()
        compose.onNode(hasSetTextAction() and hasText("Preview Test")).assertExists()
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        compose.onNodeWithText(label(R.string.reimport_destination)).assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBackUnconditionally()
        compose.onNode(hasSetTextAction()).assertTextContains(sample)
        org.junit.Assert.assertTrue(repo.getCourses(table).isEmpty())
        } finally {compose.runOnIdle {store.clear()};repo.deleteTable(table);previous?.let {repo.setDefault(it)}}
    }

    @Test fun textFailureAndCancelKeepInputWithoutImporting() {
        open()
        compose.onNodeWithText(label(R.string.import_paste)).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("invalid-import-for-ui-test")
        compose.onNodeWithText(label(R.string.guide_next)).performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("import-paste-error").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("import-paste-error").assertIsDisplayed()
        compose.onNodeWithText(label(R.string.jw_error_dialog_title)).assertDoesNotExist()
        compose.onNode(hasSetTextAction()).assertTextContains("invalid-import-for-ui-test")
        compose.onNodeWithText(label(R.string.cancel)).assertDoesNotExist()
        compose.onAllNodesWithContentDescription(label(R.string.back)).onLast().performClick()
        compose.onNodeWithText(label(R.string.import_paste)).performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("invalid-import-for-ui-test")
    }

    @Test fun incomingDocumentWaitsForSourceExitAndCancelReturnsWithoutApplying() = verifyDocumentHandoff()

    @Test fun reducedMotionDocumentCancelRendersOneCompleteGroupPerFrame() = verifyDocumentHandoff(reducedMotion = true)

    @Test fun darkReducedMotionDocumentCancelRendersOneCompleteGroupPerFrame() =
        verifyDocumentHandoff(reducedMotion = true, dark = true)

    private fun verifyDocumentHandoff(reducedMotion: Boolean = false, dark: Boolean = false) = runBlocking<Unit> {
        val repo = SleepyApp.get().repository
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val previousToken = PendingImportStore.active(context)
        assertEquals("Use an isolated app database without an existing external draft", null, previousToken)
        val previousDefault = repo.getDefaultTable()?.id
        val table = repo.insertTable(TimeTableEntity(name = "External import fixture", startDate = "2026-09-07"))
        try {
            repo.setDefault(table)
            val originalTables = repo.getAllTables()
            withRetryHost(table, dark, reducedMotion) {
                val source = compose.onNodeWithText(label(R.string.import_file))
                val destination = compose.onNodeWithText(label(R.string.reimport_destination))
                val windows = compose.runOnIdle { WindowInspector.getGlobalWindowViews().size }
                source.assertIsDisplayed()
                val sample = "#classy-v1\nTExternal Sheet|2026-09-07|20|12\nNd\nCIncoming course|1|1-2|1-16|Teacher|A101||||"
                val token = PendingImportStore.save(context, sample)
                try {
                    compose.mainClock.autoAdvance = false
                    compose.runOnIdle { MainActivity.pendingImportToken = token }
                    fun verifyOnePerFrame(entering: Boolean) {
                        var checkedDocumentPixels = false
                        var retainedDestinationRows = false
                        repeat(60) { frame ->
                            compose.mainClock.advanceTimeByFrame()
                            listOf("classy-bottom-sheet", "classy-bottom-sheet-handle", "classy-bottom-sheet-scrim").forEach { tag ->
                                val count = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size
                                assertTrue("Unexpected $tag count $count on frame ${compose.mainClock.currentTime}",
                                    if (entering) count <= 1 else count == 1)
                            }
                            val sourceExists = compose.onAllNodesWithText(label(R.string.import_file)).fetchSemanticsNodes().isNotEmpty()
                            val destinationExists = compose.onAllNodesWithText(label(R.string.reimport_destination)).fetchSemanticsNodes().isNotEmpty()
                            val documentTitle = compose.onAllNodesWithTag("import-document-title").fetchSemanticsNodes().isNotEmpty()
                            val loading = compose.onAllNodesWithTag("import-document-loading").fetchSemanticsNodes().isNotEmpty()
                            if (entering) {
                                assertTrue("Two action sheets on the same entry frame", !sourceExists || !destinationExists)
                                assertTrue("Document content appeared before the source sheet closed on frame $frame",
                                    !sourceExists || (!documentTitle && !loading))
                                if (!sourceExists && !destinationExists) {
                                    assertTrue("Loading content disappeared before destination on frame $frame", documentTitle && loading)
                                    if (!checkedDocumentPixels) {
                                        assertInk("import-document-loading")
                                        checkedDocumentPixels = true
                                    }
                                }
                            } else {
                                val destinationRows = compose.onAllNodesWithText(label(R.string.reimport_as_new))
                                    .fetchSemanticsNodes().isNotEmpty()
                                assertTrue("No real cancellation content on frame $frame", sourceExists || (destinationExists && destinationRows))
                                assertTrue("Cancel restarted loading on frame $frame", !loading)
                                if (reducedMotion) {
                                    val sourceTitle = compose.onAllNodesWithText(label(R.string.import_title), useUnmergedTree = true)
                                        .fetchSemanticsNodes().isNotEmpty()
                                    assertTrue("Reduced motion drew mixed title/actions on cancel frame $frame",
                                        sourceTitle == sourceExists && destinationExists == destinationRows && (sourceExists xor destinationExists))
                                }
                                if (frame < 6 && destinationExists && destinationRows) retainedDestinationRows = true
                            }
                            compose.runOnIdle { assertTrue(WindowInspector.getGlobalWindowViews().size <= windows) }
                        }
                        if (!entering && !reducedMotion && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                            assertTrue("Destination action rows disappeared before the cancel transition", retainedDestinationRows)
                        }
                    }
                    verifyOnePerFrame(entering = true)
                    destination.assertIsDisplayed()
                    source.assertDoesNotExist()
                    val scrim = compose.onNodeWithTag("classy-bottom-sheet-scrim", useUnmergedTree = true)
                    scrim.performTouchInput { doubleClick(androidx.compose.ui.geometry.Offset(3f, 3f)) }
                    verifyOnePerFrame(entering = false)
                    source.assertIsDisplayed()
                    destination.assertDoesNotExist()
                } finally {
                    compose.mainClock.autoAdvance = true
                    compose.runOnIdle { MainActivity.pendingImportToken = null }
                    PendingImportStore.discard(context, token)
                }
            }
            assertEquals(originalTables, repo.getAllTables())
            assertTrue(repo.getCourses(table).isEmpty())
        } finally {
            repo.deleteTable(table)
            previousDefault?.let { repo.setDefault(it) }
        }
    }

    @Test fun malformedJsonRetriesIntoFirstImportReviewWithoutSaving() = runBlocking<Unit> {
        val repo = SleepyApp.get().repository
        assertTrue("Run the first-import case on a clean app database", repo.getAllTables().isEmpty())
        withRetryHost {
            submitCorrectedJson()
            assertCorrectedReview(R.string.import_confirm)
        }
        assertTrue(repo.getAllTables().isEmpty())
    }

    @Test fun malformedJsonRetriesIntoExistingTableDestinationWithoutSaving() = runBlocking<Unit> {
        val repo = SleepyApp.get().repository
        val previousDefault = repo.getDefaultTable()?.id
        val table = repo.insertTable(TimeTableEntity(name = "Retry destination fixture", startDate = "2026-09-07"))
        try {
            repo.setDefault(table)
            val tables = repo.getAllTables()
            withRetryHost(table) {
                submitCorrectedJson()
                val destination = label(R.string.reimport_destination)
                compose.waitUntil(8000) { compose.onAllNodesWithText(destination).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(destination).assertIsDisplayed()
                compose.onNodeWithText(label(R.string.reimport_as_new)).performClick()
                assertCorrectedReview(R.string.import_confirm_title)
            }
            assertEquals(tables, repo.getAllTables())
            assertTrue(repo.getCourses(table).isEmpty())
        } finally {
            repo.deleteTable(table)
            previousDefault?.let { repo.setDefault(it) }
        }
    }

    private fun withRetryHost(table: Long? = null, dark: Boolean = false, reducedMotion: Boolean = false, verify: () -> Unit) {
        val store = ViewModelStore()
        lateinit var viewModel: ScheduleViewModel
        compose.runOnIdle {
            viewModel = ScheduleViewModel()
            store.put("retry", viewModel)
            if (table != null) viewModel.selectTable(table)
        }
        try {
            compose.waitUntil(8000) {
                !viewModel.state.value.loading && viewModel.state.value.effectiveCurrentTable?.id == table
            }
            open(viewModel, darkTheme = dark, reducedMotion = reducedMotion)
            verify()
        } finally {
            compose.runOnIdle { store.clear() }
        }
    }

    private fun submitCorrectedJson() {
        compose.onNodeWithText(label(R.string.import_paste)).performClick()
        val marker = "synthetic-import-redaction-marker"
        val truncated = "{\"name\":\"$marker\",\"courses\":[{\"name\":\"Retry course\""
        val corrected = "$truncated,\"day\":1,\"startNode\":1,\"step\":2,\"startWeek\":1,\"endWeek\":16}]}"
        val draft = compose.onNode(hasSetTextAction())
        val next = compose.onNodeWithText(label(R.string.guide_next))
        val error = compose.onNodeWithTag("import-paste-error")
        draft.performTextInput(truncated)
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        next.performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithTag("import-paste-error").fetchSemanticsNodes().isNotEmpty() }
        error.assertIsDisplayed().assertTextEquals(label(R.string.import_parse_failed))
        compose.onAllNodesWithText(marker, substring = true).assertCountEquals(1)
        draft.assertTextContains(truncated)
        next.assertIsEnabled()
        draft.performTextReplacement(corrected)
        error.assertDoesNotExist()
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        next.performClick()
    }

    private fun assertCorrectedReview(title: Int) {
        compose.waitUntil(8000) { compose.onAllNodesWithText(label(title)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(label(title)).assertIsDisplayed()
        compose.onNodeWithText("Retry course").assertIsDisplayed()
    }
}
