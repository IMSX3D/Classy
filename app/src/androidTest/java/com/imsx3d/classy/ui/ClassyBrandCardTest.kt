package com.imsx3d.classy.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.ui.component.ClassyBrandCard
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ClassyBrandCardTest {
    private val compose = createComposeRule()
    @get:Rule val rules: org.junit.rules.TestRule = org.junit.rules.RuleChain
        .outerRule(ClassyForegroundRule()).around(compose)
    @Test fun aboutLetterStaysHiddenUntilSecretEnvelopeIsOpenedAndSurvivesRestore() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val title = context.getString(com.imsx3d.classy.R.string.about_letter_title)
        val body = context.resources.getStringArray(com.imsx3d.classy.R.array.about_heart_paragraphs)[0]
        val restoration = StateRestorationTester(compose)
        var theme by androidx.compose.runtime.mutableStateOf(com.imsx3d.classy.ui.theme.ThemePresets.KEY_SPRING)
        restoration.setContent {
            SleepyThemeProvider(themeKey = theme) { com.imsx3d.classy.ui.screen.mine.AboutScreen(onBack = {}) }
        }
        compose.onNodeWithTag("settings-compact-header").assertIsDisplayed()
        compose.onNodeWithText(title).assertDoesNotExist()
        compose.onNodeWithTag("classy-brand-card").performTouchInput {
            repeat(5) { click(center); advanceEventTime(120) }
        }
        compose.onNodeWithTag("brand-secret-letter").assertIsDisplayed()
        compose.onNodeWithText(title).assertDoesNotExist()
        compose.onNodeWithTag("brand-secret-letter").performClick()
        compose.onNodeWithText(body).assertIsDisplayed()
        val position = compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
        compose.runOnIdle { theme = com.imsx3d.classy.ui.theme.ThemePresets.KEY_CLASSIC }
        assertEquals(position, compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(body).assertIsDisplayed()
        assertEquals(position, compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithText(title).performClick()
        compose.onNodeWithText(body).assertDoesNotExist()
    }

    @Test fun fiveQuickTapsRevealLetterWithoutOpeningItAutomatically() {
        var opened = 0
        compose.setContent { SleepyThemeProvider { ClassyBrandCard(onOpenLetter = { opened++ }) } }
        val card = compose.onNodeWithTag("classy-brand-card")
        card.performTouchInput {
            repeat(5) { click(center); advanceEventTime(120) }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("brand-secret-letter").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, opened) }
        compose.onNodeWithTag("brand-secret-letter").performClick()
        compose.runOnIdle { assertEquals(1, opened) }
    }

    @Test fun spacedTapsAndDragsDoNotUnlockLetter() {
        compose.setContent { SleepyThemeProvider { ClassyBrandCard() } }
        val card = compose.onNodeWithTag("classy-brand-card")
        card.performTouchInput {
            repeat(5) { click(center); advanceEventTime(1000) }
            repeat(5) {
                down(center); moveBy(androidx.compose.ui.geometry.Offset(50f, 0f)); up()
                advanceEventTime(100)
            }
        }
        compose.onNodeWithTag("brand-secret-letter").assertDoesNotExist()
    }

    @Test fun developerLetterStartsClosedAndCanBeOpenedAndClosed() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val body = context.resources.getStringArray(com.imsx3d.classy.R.array.about_heart_paragraphs)[0]
        compose.setContent {
            SleepyThemeProvider {
                Column(Modifier.verticalScroll(rememberScrollState())) { com.imsx3d.classy.ui.component.DeveloperLetter() }
            }
        }
        compose.onNodeWithText(body).assertDoesNotExist()
        val title = context.getString(com.imsx3d.classy.R.string.about_letter_title)
        compose.onNodeWithText(title).performClick()
        compose.onNodeWithText(body).assertIsDisplayed()
        compose.onNodeWithText(title).performClick()
        compose.onNodeWithText(body).assertDoesNotExist()
    }

    @Test fun cardDoesNotStealPageScroll() {
        lateinit var scroll: androidx.compose.foundation.ScrollState
        compose.setContent {
            SleepyThemeProvider {
                scroll = rememberScrollState()
                Column(Modifier.verticalScroll(scroll)) {
                    ClassyBrandCard()
                    Spacer(Modifier.height(1500.dp))
                    Text("Bottom")
                }
            }
        }
        compose.onNodeWithTag("classy-brand-card").performTouchInput { swipeUp() }
        compose.runOnIdle { assertTrue(scroll.value > 0) }
    }
}
