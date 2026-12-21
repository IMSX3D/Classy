package com.imsx3d.classy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import com.imsx3d.classy.ui.component.SettingsSwitchRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.ClassyFacadeIcons
import com.imsx3d.classy.ui.classy.ClassyTabBar
import com.imsx3d.classy.ui.classy.ClassyTabBarStyle
import com.imsx3d.classy.ui.classy.ClassyTabItem
import com.imsx3d.classy.ui.component.MainTabTransition
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainTabTransitionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun touchOnlyReachesTheVisibleDestinationAndPreservesEachTabsState() {
        val labels = listOf("Today", "Schedule", "Me")
        val destinations = labels.indices.toList()
        val tabs = listOf(
            ClassyTabItem(ClassyFacadeIcons.todaySun.outline, labels[0]),
            ClassyTabItem(ClassyFacadeIcons.schedule.outline, labels[1]),
            ClassyTabItem(ClassyFacadeIcons.mine.outline, labels[2]),
        )
        var selected by mutableIntStateOf(0)
        val activations = mutableListOf<Int>()
        compose.setContent {
            SleepyThemeProvider {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        MainTabTransition(selected, destinations) { destination ->
                            var taps by remember { mutableIntStateOf(0) }
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Row(Modifier.fillMaxWidth().height(56.dp)) {
                                    destinations.forEach { position ->
                                        Box(Modifier.weight(1f).fillMaxSize().testTag("tab-position-$position")) {
                                            if (position == destination) {
                                                Box(Modifier.fillMaxSize().testTag("tab-action-$destination").clickable {
                                                    taps++
                                                    activations.add(destination)
                                                }, contentAlignment = Alignment.Center) {
                                                    Text("Body $destination: $taps")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ClassyTabBar(tabs, selected, { selected = it }, style = ClassyTabBarStyle.Floating)
                }
            }
        }

        val expected = mutableListOf<Int>()
        val tapsPerDestination = IntArray(destinations.size)
        fun tapContentSlot(position: Int) {
            compose.onNodeWithTag("tab-position-$position").assertIsDisplayed().performTouchInput { click() }
        }
        for (destination in listOf(0, 1, 2, 0, 2, 1)) {
            val tab = compose.onNodeWithText(labels[destination]).assertIsDisplayed()
            tab.performTouchInput { click() }
            compose.waitForIdle()
            tab.assertIsSelected()
            for (hidden in destinations.filter { it != destination }) {
                compose.onNodeWithText(labels[hidden]).assertIsNotSelected()
                compose.onNodeWithTag("tab-action-$hidden").assertDoesNotExist()
                tapContentSlot(hidden)
                compose.runOnIdle { assertEquals(expected, activations) }
            }
            compose.onNodeWithText("Body $destination: ${tapsPerDestination[destination]}").assertIsDisplayed()
            compose.onNodeWithTag("tab-action-$destination").assertIsDisplayed()
            tapContentSlot(destination)
            expected.add(destination)
            tapsPerDestination[destination]++
            compose.runOnIdle { assertEquals(expected, activations) }
            compose.onNodeWithText("Body $destination: ${tapsPerDestination[destination]}").assertIsDisplayed()
        }
    }

    @Test fun peersRetainTheirInstancesAndAnimationDoesNotRecomposeTheirContent() {
        var tab by mutableStateOf("A")
        val mounts = mutableMapOf<String, Int>()
        val disposals = mutableMapOf<String, Int>()
        val compositions = mutableMapOf<String, Int>()
        compose.setContent {
            MaterialTheme {
                MainTabTransition(tab, listOf("A", "B", "C")) { shown ->
                    DisposableEffect(Unit) {
                        mounts[shown] = (mounts[shown] ?: 0) + 1
                        onDispose { disposals[shown] = (disposals[shown] ?: 0) + 1 }
                    }
                    SideEffect { compositions[shown] = (compositions[shown] ?: 0) + 1 }
                    Text("retained-$shown")
                }
            }
        }
        compose.mainClock.autoAdvance = false
        for (destination in listOf("B", "C", "A", "C", "B", "A")) {
            compose.runOnIdle { tab = destination }
            compose.mainClock.advanceTimeBy(32)
            val start = compositions.toMap()
            repeat(8) { compose.mainClock.advanceTimeByFrame() }
            compose.runOnIdle {
                org.junit.Assert.assertEquals(start, compositions)
                org.junit.Assert.assertEquals(mapOf("A" to 1, "B" to 1, "C" to 1), mounts)
                org.junit.Assert.assertTrue(disposals.isEmpty())
            }
        }
        compose.mainClock.autoAdvance = true
    }

    @Test fun rapidReversalKeepsSingleSaveableOwnerAndHidesOutgoingSemantics() {
        var tab by mutableStateOf("A")
        compose.setContent {
            MaterialTheme {
                val holder = rememberSaveableStateHolder()
                MainTabTransition(tab, listOf("A", "B")) { shown ->
                    holder.SaveableStateProvider(shown) {
                        val value = rememberSaveable { "state-$shown" }
                        Text(value)
                    }
                }
            }
        }
        compose.mainClock.autoAdvance = false
        repeat(4) {
            compose.runOnIdle { tab = "B" }
            compose.mainClock.advanceTimeBy(32)
            compose.onNodeWithText("state-A").assertDoesNotExist()
            compose.mainClock.advanceTimeBy(160)
            compose.onNodeWithText("state-B").assertExists()
            compose.runOnIdle { tab = "A" }
            compose.mainClock.advanceTimeBy(32)
            compose.onNodeWithText("state-B").assertDoesNotExist()
            compose.mainClock.advanceTimeBy(160)
            compose.onNodeWithText("state-A").assertExists()
        }
        compose.mainClock.autoAdvance = true
    }

    @Test fun normalAndInterruptedHandoffsNeverPaintBothBodiesOrAnEmptyCanvas() {
        var tab by mutableStateOf("A")
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.White).testTag("tab-canvas")) {
                    MainTabTransition(tab, listOf("A", "B")) { shown ->
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.align(if (shown == "A") Alignment.CenterStart else Alignment.CenterEnd)
                                .fillMaxSize(fraction = .4f).background(if (shown == "A") Color.Red else Color.Blue))
                        }
                    }
                }
            }
        }

        fun assertOnlyOneBody(): String {
            val image = compose.onNodeWithTag("tab-canvas").captureToImage().toPixelMap()
            val left = image[image.width / 5, image.height / 2]
            val right = image[image.width * 4 / 5, image.height / 2]
            val red = left.red - left.blue > .35f
            val blue = right.blue - right.red > .35f
            assertTrue("Expected one painted body, red=$left blue=$right", red.xor(blue))
            return if (red) "A" else "B"
        }

        compose.mainClock.autoAdvance = false
        compose.runOnIdle { tab = "B" }
        repeat(4) { compose.mainClock.advanceTimeByFrame(); assertEquals("B", assertOnlyOneBody()) }
        compose.runOnIdle { tab = "A" }
        repeat(6) { compose.mainClock.advanceTimeByFrame(); assertEquals("A", assertOnlyOneBody()) }
        compose.runOnIdle { tab = "B" }
        repeat(16) { compose.mainClock.advanceTimeByFrame(); assertOnlyOneBody() }
        org.junit.Assert.assertEquals("B", assertOnlyOneBody())
        compose.mainClock.autoAdvance = true
    }

    @Test fun switchRowHasOneAccessibleActionAndWritesOncePerToggle() {
        var checked by mutableStateOf(false)
        var writes = 0
        compose.setContent {
            MaterialTheme {
                SettingsSwitchRow(title = "Setting", checked = checked, onCheckedChange = {
                    checked = it
                    writes++
                })
            }
        }
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertCountEquals(1)
        compose.onNodeWithText("Setting").assertIsOff().performClick().assertIsOn()
        compose.runOnIdle { org.junit.Assert.assertEquals(1, writes) }
        compose.onNodeWithText("Setting").performClick().assertIsOff()
        compose.runOnIdle { org.junit.Assert.assertEquals(2, writes) }
    }
}
