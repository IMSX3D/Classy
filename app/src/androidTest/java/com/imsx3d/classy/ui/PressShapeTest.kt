package com.imsx3d.classy.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.imsx3d.classy.ui.classy.ClassyTabBar
import com.imsx3d.classy.ui.classy.ClassyTabBarStyle
import com.imsx3d.classy.ui.classy.ClassyTabItem
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PressShapeTest {
    @get:Rule val compose = createComposeRule()
    @Test fun floatingFirstMiddleLastSelect() = verify(ClassyTabBarStyle.Floating)
    @Test fun verticalFirstMiddleLastSelect() = verify(ClassyTabBarStyle.Vertical)
    private fun verify(style: ClassyTabBarStyle) {
        var selected by mutableIntStateOf(0)
        compose.setContent { SleepyThemeProvider {
            Box(Modifier.fillMaxSize().padding(12.dp)) {
                ClassyTabBar(List(4) { ClassyTabItem(Icons.Outlined.Home, "Tab$it") },
                    selected, { selected = it }, style = style)
            }
        } }
        for (i in listOf(3, 1, 0)) {
            compose.onNodeWithText("Tab$i").performClick()
            compose.runOnIdle { assertEquals(i, selected) }
            compose.onNodeWithText("Tab$i").assertIsSelected()
        }
    }
}
