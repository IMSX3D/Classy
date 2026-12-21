package com.imsx3d.classy.ui

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.pressBackUnconditionally
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.screen.widget.WidgetEditScheduleSection
import com.imsx3d.classy.ui.screen.widget.WidgetEditScope
import com.imsx3d.classy.ui.screen.widget.WidgetManagementScreen
import com.imsx3d.classy.ui.theme.DefaultUiPalette
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.widget.WidgetManagementViewModel
import com.imsx3d.classy.widget.rememberWidgetManagementViewModel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class WidgetSettingsEntryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun narrowBindingGroupStartsOnTheExistingSelectionWithoutWriting() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val followDefault = context.getString(R.string.widget_edit_default_label)
        val longName = "A long timetable name for a narrow widget configuration window"
        val writes = mutableListOf<Long?>()
        var binding by mutableStateOf<Long?>(2L)
        val tables = listOf(
            TimeTableEntity(id = 1L, name = "Other", startDate = "2026-11-02"),
            TimeTableEntity(id = 2L, name = longName, startDate = "2026-11-02"),
        )
        compose.setContent {
            CompositionLocalProvider(LocalDefaultUiPalette provides DefaultUiPalette.forScheduleDisplay(dark = false)) {
                MaterialTheme {
                    Box(Modifier.width(240.dp)) {
                        WidgetEditScheduleSection.Content(WidgetEditScope(13, binding, tables, onSelectTable = {
                            writes.add(it)
                            binding = it
                        }))
                    }
                }
            }
        }
        compose.onNodeWithText(longName).assertIsSelected()
        compose.onNodeWithText(followDefault).assertIsNotSelected()
        compose.runOnIdle { assertTrue(writes.isEmpty()) }
        compose.onNodeWithText(followDefault).performClick().assertIsSelected()
        compose.onNodeWithText(longName).assertIsNotSelected()
        compose.runOnIdle { assertEquals(listOf(null), writes) }
    }

    @Test fun widgetListSurvivesLeavingAndReenteringComposition() {
        var visible by mutableStateOf(true)
        var current: WidgetManagementViewModel? = null
        compose.setContent {
            if (visible) {
                val vm = rememberWidgetManagementViewModel()
                SideEffect { current = vm }
            }
        }
        compose.waitUntil(5000) { current?.state?.value != null }
        val first = current
        val snapshot = first!!.state.value
        compose.runOnIdle { visible = false }
        compose.waitForIdle()
        compose.runOnIdle { visible = true }
        compose.runOnIdle {
            assertSame("Navigation must reuse the Activity-owned model", first, current)
            assertEquals(snapshot, current!!.state.value)
            current!!.reload()
            current!!.reload()
            assertEquals("Refreshing must not clear the visible list", snapshot, current!!.state.value)
        }
    }

    @Test fun scheduleNamePreferenceSurvivesReentryAndCanBeRestored() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val original = com.imsx3d.classy.util.AppPrefs.isWidgetShowTableName(context)
        var visible by mutableStateOf(true)
        val title = context.getString(com.imsx3d.classy.R.string.widget_show_table_name)
        try {
            com.imsx3d.classy.util.AppPrefs.setWidgetShowTableName(context, true)
            compose.setContent {
                androidx.compose.material3.MaterialTheme {
                    if (visible) com.imsx3d.classy.ui.screen.widget.WidgetManagementScreen({}, {})
                }
            }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(title))
            compose.onNodeWithText(title).assertIsOn().performClick()
            compose.runOnIdle {
                assertFalse(com.imsx3d.classy.util.AppPrefs.isWidgetShowTableName(context))
                visible = false
            }
            compose.waitForIdle()
            compose.runOnIdle { visible = true }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(title))
            compose.onNodeWithText(title).assertIsOff().performClick()
            compose.runOnIdle { assertTrue(com.imsx3d.classy.util.AppPrefs.isWidgetShowTableName(context)) }
        } finally {
            com.imsx3d.classy.util.AppPrefs.setWidgetShowTableName(context, original)
        }
    }

    @Test fun courseNameAppliesOnlyWhenAnOptionIsChosen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("sleepy_prefs", Context.MODE_PRIVATE)
        val savedAlias = prefs.all[AppPrefs.KEY_WIDGET_USE_ALIAS] as? Boolean
        val nameTitle = context.getString(R.string.widget_edit_section_alias)
        val original = context.getString(R.string.settings_name_original)
        val alias = context.getString(R.string.settings_name_alias)
        var visible by mutableStateOf(true)

        fun showChoice(title: String, value: String) {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(title))
            compose.onNode(hasText(title) and hasText(value)).assertHasClickAction().performClick()
        }

        try {
            prefs.edit().putBoolean(AppPrefs.KEY_WIDGET_USE_ALIAS, false).commit()
            compose.setContent {
                MaterialTheme { if (visible) WidgetManagementScreen({}, {}) }
            }
            showChoice(nameTitle, original)
            compose.onNodeWithText(context.getString(R.string.widget_alias_hint)).assertIsDisplayed()
            pressBackUnconditionally()
            compose.onNodeWithText(context.getString(R.string.widget_alias_hint)).assertDoesNotExist()
            assertFalse(AppPrefs.isWidgetUseAlias(context))

            showChoice(nameTitle, original)
            compose.onNode(hasText(alias) and hasClickAction()).performClick()
            assertTrue(prefs.getBoolean(AppPrefs.KEY_WIDGET_USE_ALIAS, false))

            compose.runOnIdle { visible = false }
            compose.waitForIdle()
            compose.runOnIdle { visible = true }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(nameTitle))
            compose.onNode(hasText(nameTitle) and hasText(alias)).assertIsDisplayed()
        } finally {
            prefs.edit().apply {
                if (savedAlias == null) remove(AppPrefs.KEY_WIDGET_USE_ALIAS)
                else putBoolean(AppPrefs.KEY_WIDGET_USE_ALIAS, savedAlias)
            }.commit()
        }
    }

}
