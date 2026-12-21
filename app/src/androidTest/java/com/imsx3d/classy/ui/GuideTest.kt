package com.imsx3d.classy.ui

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import java.io.File
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.screen.mine.GuideTopicScreen
import com.imsx3d.classy.ui.screen.mine.GuideScreen
import com.imsx3d.classy.ui.screen.mine.GuideWelcomeScreen
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import com.imsx3d.classy.util.AppPrefs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class GuideTest {
    private val compose = createComposeRule()
    @get:Rule val rules: org.junit.rules.TestRule = org.junit.rules.RuleChain
        .outerRule(ClassyForegroundRule()).around(compose)
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun label(id: Int) = context.getString(id)

    private fun node(id: Int): SemanticsNodeInteraction {
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(label(id)))
        return compose.onNodeWithText(label(id))
    }

    @Test fun importGuideShowsTheRealSourceNamesOnlyWhenChoosingASource() {
        var opened = 0
        compose.setContent { SleepyThemeProvider(darkTheme = false) {
            GuideTopicScreen(1, onBack = {}, onOpen = { opened++ })
        } }

        val sources = listOf(R.string.import_jw, R.string.import_paste, R.string.import_file)
        sources.forEach { node(it).assertIsDisplayed().assertHasNoClickAction() }
        node(R.string.import_title).performClick()
        compose.runOnIdle { assertEquals(1, opened) }

        node(R.string.guide_next).performClick()
        node(R.string.import_title).assertHasClickAction()
        sources.forEach { compose.onNodeWithText(label(it)).assertDoesNotExist() }
        node(R.string.guide_next).performClick()
        node(R.string.guide_done).assertHasClickAction()
        compose.onNodeWithText(label(R.string.import_title)).assertDoesNotExist()
        sources.forEach { compose.onNodeWithText(label(it)).assertDoesNotExist() }
    }

    @Test fun allTopicsCanFinishWithoutChangingRealPreferences() {
        var topic by mutableIntStateOf(0)
        var finished = 0
        val prefs = context.getSharedPreferences("sleepy_prefs", 0)
        val before = prefs.all.toMap()
        compose.setContent { SleepyThemeProvider(darkTheme = false) {
            key(topic) { GuideTopicScreen(topic, onBack = {}, onOpen = {}, onDone = { finished++ }) }
        } }
        for (i in 0..7) {
            compose.runOnIdle { topic = i }
            File(context.getExternalFilesDir(null), "guide-$i.png").outputStream().use {
                compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            repeat(2) { node(R.string.guide_next).performClick() }
            node(R.string.guide_done).performClick()
        }
        compose.runOnIdle { assertEquals(8, finished); assertEquals(before, prefs.all) }
    }

    @Test fun exampleEditsSurviveRecreationWithoutSavingACourse() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { SleepyThemeProvider(darkTheme = true) {
            GuideTopicScreen(2, onBack = {}, onOpen = {})
        } }
        node(R.string.guide_example_title).performTextReplacement("Sample edit")
        node(R.string.guide_save).performClick()
        node(R.string.guide_next).performClick()
        restoration.emulateSavedInstanceStateRestore()
        node(R.string.guide_saved).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.guide_step, 2, 3)).assertExists()
        compose.onAllNodesWithText("Sample edit").assertCountEquals(2)
    }

    @Test fun welcomeCanBeSkippedWithoutCompletingLessons() {
        var skipped = false
        compose.setContent { SleepyThemeProvider(darkTheme = false) {
            GuideWelcomeScreen(onBack = { skipped = true }, onImport = {})
        } }
        compose.onNodeWithContentDescription(label(R.string.back)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.guide_skip)).performClick()
        compose.runOnIdle { assertTrue(skipped) }
    }

    private fun openWelcomeThemeChoices() {
        compose.onNodeWithText(label(R.string.guide_theme_choices)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test fun shortWelcomeCanScrollThemeChoicesWithoutMovingImportAndLater() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(density.density, 1.5f)) {
                Box(Modifier.size(320.dp, 360.dp)) {
                    SleepyThemeProvider(darkTheme = true) { GuideWelcomeScreen(onBack = {}, onImport = {}) }
                }
            }
        }
        val importAction = compose.onNodeWithText(label(R.string.guide_import)).assertIsDisplayed()
        val later = compose.onNodeWithText(label(R.string.guide_skip)).assertIsDisplayed()
        val importBounds = importAction.getUnclippedBoundsInRoot()
        val laterBounds = later.getUnclippedBoundsInRoot()
        val bodyScroll = compose.onNodeWithTag("guide_welcome_body_scroll")
        val top = bodyScroll.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        openWelcomeThemeChoices()
        val last = com.imsx3d.classy.ui.theme.ThemePresets.selectable.last()
        compose.onNodeWithContentDescription(label(last.nameRes)).performScrollTo().assertIsDisplayed()
        assertTrue(bodyScroll.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value() > top)
        assertEquals(importBounds, importAction.assertIsDisplayed().getUnclippedBoundsInRoot())
        assertEquals(laterBounds, later.assertIsDisplayed().getUnclippedBoundsInRoot())
    }

    @Test fun welcomeFitsPhoneTabletAndSplitWindowWidths() {
        var width by mutableIntStateOf(360)
        var height by mutableIntStateOf(560)
        var fontScale by mutableFloatStateOf(1f)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(density.density, fontScale)) {
                BoxWithConstraints {
                    Box(Modifier.size(minOf(width.dp, maxWidth), minOf(height.dp, maxHeight))) {
                        SleepyThemeProvider(darkTheme = false) { GuideWelcomeScreen(onBack = {}, onImport = {}) }
                    }
                }
            }
        }
        for ((nextWidth, nextHeight, nextFontScale) in listOf(Triple(360, 560, 1f),
            Triple(800, 900, 1f), Triple(480, 600, 1f), Triple(240, 640, 1.5f))) {
            compose.runOnIdle { width = nextWidth; height = nextHeight; fontScale = nextFontScale }
            compose.waitForIdle()
            compose.onNodeWithText(label(R.string.guide_welcome)).assertIsDisplayed()
            val importAction = compose.onNodeWithText(label(R.string.guide_import)).assertIsDisplayed()
            val later = compose.onNodeWithText(label(R.string.guide_skip)).assertIsDisplayed()
            val importBounds = importAction.getUnclippedBoundsInRoot()
            val laterBounds = later.getUnclippedBoundsInRoot()
            val preview = compose.onNodeWithTag("guide_welcome_preview").assertHasNoClickAction()
            compose.onNodeWithText(label(R.string.guide_welcome_sample), useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(label(R.string.guide_welcome_course_time), useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed()
            assertEquals(importBounds, importAction.assertIsDisplayed().getUnclippedBoundsInRoot())
            assertEquals(laterBounds, later.assertIsDisplayed().getUnclippedBoundsInRoot())
            assertTrue((preview.getUnclippedBoundsInRoot().right - preview.getUnclippedBoundsInRoot().left) <= 528.dp)
            val immediateNotice = compose.onNodeWithText(label(R.string.guide_theme_immediate))
            immediateNotice.assertDoesNotExist()
            openWelcomeThemeChoices()
            val firstChoice = compose.onNodeWithContentDescription(
                label(com.imsx3d.classy.ui.theme.ThemePresets.selectable.first().nameRes))
            val window = compose.onRoot().getUnclippedBoundsInRoot()
            if (nextWidth == 800 && window.right - window.left >= 600.dp &&
                window.bottom - window.top >= 720.dp) {
                val body = compose.onNodeWithTag("guide_welcome_body_scroll").getUnclippedBoundsInRoot()
                for (choice in com.imsx3d.classy.ui.theme.ThemePresets.selectable) {
                    val bounds = compose.onNodeWithContentDescription(label(choice.nameRes))
                        .assertIsDisplayed().getUnclippedBoundsInRoot()
                    assertTrue(bounds.top >= body.top && bounds.bottom <= body.bottom)
                }
            }
            immediateNotice.performScrollTo().assertIsDisplayed()
            firstChoice.performScrollTo().assertIsDisplayed()
            val notice = immediateNotice.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val first = firstChoice.fetchSemanticsNode().boundsInRoot
            with(compose.density) {
                val fullNotice = immediateNotice.getUnclippedBoundsInRoot()
                assertEquals((fullNotice.bottom - fullNotice.top).toPx(), notice.height, .5f)
                assertEquals(48.dp.toPx(), first.height, .5f)
            }
            assertTrue("$nextWidth x $nextHeight: full notice precedes the first swatch", notice.bottom < first.top)
            if (nextWidth == 240) {
                val fourthChoice = compose.onNodeWithContentDescription(
                    label(com.imsx3d.classy.ui.theme.ThemePresets.selectable[3].nameRes))
                assertTrue(fourthChoice.getUnclippedBoundsInRoot().top > firstChoice.getUnclippedBoundsInRoot().top)
            }
            openWelcomeThemeChoices()
            compose.onNodeWithText(label(R.string.guide_welcome)).performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun guideReplayProvidesReturnAndImportWithoutWritingPreferences() {
        val prefs = context.getSharedPreferences("sleepy_prefs", 0)
        val before = prefs.all.toMap()
        var replaying by mutableStateOf(false)
        var imported = 0
        compose.setContent { SleepyThemeProvider(darkTheme = true) {
            if (replaying) GuideWelcomeScreen({ replaying = false }, { imported++ }, showBack = true)
            else GuideScreen({}, {}, { replaying = true })
        } }
        node(R.string.guide_replay).performClick()
        compose.onNodeWithText(label(R.string.guide_import)).performClick()
        compose.runOnIdle { assertEquals(1, imported) }
        compose.onNodeWithContentDescription(label(R.string.back)).performClick()
        node(R.string.guide_replay).assertIsDisplayed()
        compose.runOnIdle { assertEquals(before, prefs.all) }
    }
}
