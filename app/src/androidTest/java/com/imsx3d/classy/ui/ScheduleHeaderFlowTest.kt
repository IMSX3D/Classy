package com.imsx3d.classy.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.component.FullWeekView
import com.imsx3d.classy.ui.screen.schedule.ScheduleHeader
import com.imsx3d.classy.ui.screen.schedule.ViewMode
import com.imsx3d.classy.ui.theme.DefaultUiPalette
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import com.imsx3d.classy.util.ScheduleMoment
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class ScheduleHeaderFlowTest {
    companion object { @org.junit.ClassRule @JvmField val foreground = ClassyForegroundRule() }
    @get:Rule val compose = createComposeRule()
    private fun label(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test fun weekListSeparatesTodayFromTheDayChosenForScrolling() {
        val monday = LocalDate.parse("2026-11-23")
        val lessons = (1..7).map { day ->
            CourseEntity(id = day.toLong(), groupId = "week-nav-$day", tableId = -7, day = day,
                courseName = "Lesson $day", startNode = 1, step = 1, startWeek = 1, endWeek = 1, color = "")
        }
        var today by mutableStateOf(monday)
        compose.setContent {
            SleepyThemeProvider {
                FullWeekView(lessons, todayDate = today, startDate = monday.toString(), onCourseClick = {})
            }
        }
        val mondayLabel = compose.onNodeWithTag("week-list-day-1")
        val tuesdayLabel = compose.onNodeWithTag("week-list-day-2")
        val hasToday = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, label(R.string.week_today))
        val noToday = SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)
        mondayLabel.assertIsDisplayed().assertIsSelected().assert(hasToday).assertHeightIsAtLeast(48.dp)
        tuesdayLabel.assertIsDisplayed().assertIsNotSelected().assert(noToday).performClick()
        tuesdayLabel.assertIsSelected().assert(noToday)
        mondayLabel.assertIsNotSelected().assert(hasToday)
        compose.runOnIdle { today = monday.minusDays(1) }
        mondayLabel.assertIsNotSelected().assert(noToday)
        tuesdayLabel.assertIsSelected().assert(noToday)
    }

    @Test fun longTitleKeepsActionsReachableAndRefreshClosesMenu() {
        var refreshes = 0
        compose.setContent {
            SleepyThemeProvider {
                Column(Modifier.widthIn(max = 320.dp)) {
                    ScheduleHeader("A very long timetable title that must not cover actions", 3, 20,
                        "2026-08-31", null, {}, {}, {}, {}, { refreshes++ }, ViewMode.Cards, {}, canRefresh = true,tableCount=2)
                }
            }
        }
        compose.onNodeWithContentDescription(label(R.string.schedule_actions)).assertIsDisplayed().performClick()
        compose.onNodeWithText(label(R.string.schedule_refresh_school)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, refreshes) }
        compose.onNodeWithText(label(R.string.schedule_refresh_school)).assertDoesNotExist()
        compose.onNodeWithContentDescription(label(R.string.schedule_actions)).performClick()
        compose.onNodeWithText(label(R.string.schedule_switch_table)).assertIsDisplayed()
    }

    @Test fun narrowLargeFontWrapsWithoutHidingWeekOrMore() {
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, 1.5f)) {
                SleepyThemeProvider {
                    Column(Modifier.widthIn(max = 260.dp)) {
                        ScheduleHeader("A long timetable title", 12, 20, "2026-08-31", null,
                            {}, {}, {}, {}, {}, ViewMode.Cards, {})
                    }
                }
            }
        }
        compose.onNodeWithTag("schedule-header-wrapped").assertExists()
        compose.onNodeWithContentDescription(label(R.string.schedule_actions)).assertIsDisplayed()
        compose.onNodeWithText(InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.schedule_week_prefix, 12)).assertIsDisplayed()
        compose.onNodeWithTag("schedule-scale-commit-row").assertDoesNotExist()
    }

    @Test fun singleTableOmitsItsNameAndDisabledMomentLeavesNoRow() {
        var tables by mutableIntStateOf(1)
        var hint by mutableStateOf(true)
        compose.setContent {
            SleepyThemeProvider {
                Column(Modifier.widthIn(max=360.dp)) {
                    ScheduleHeader("Only timetable",1,20,java.time.LocalDate.now().toString(),null,
                        {},{},{},{},{},ViewMode.Cards,{},
                        currentLessonText=if(hint) "Mathematics · 10 min left" else "",tableCount=tables)
                }
            }
        }
        compose.onNodeWithText("Only timetable").assertDoesNotExist()
        compose.onNodeWithTag("schedule-week-progress").assertDoesNotExist()
        val withHint=compose.onNodeWithTag("schedule-header-wrapped").fetchSemanticsNode().boundsInRoot.height
        compose.onNodeWithText("Mathematics · 10 min left",useUnmergedTree=true).assertIsDisplayed()
        compose.runOnIdle { hint=false }
        compose.onNodeWithText("Mathematics · 10 min left",useUnmergedTree=true).assertDoesNotExist()
        val withoutHint=compose.onNodeWithTag("schedule-header-wrapped").fetchSemanticsNode().boundsInRoot.height
        org.junit.Assert.assertTrue("Disabling the hint removes its surface and height",withHint-withoutHint>=40f)
        compose.runOnIdle { tables=2 }
        compose.onNodeWithText("Only timetable",useUnmergedTree=true).assertIsDisplayed()
    }

    @Test fun nextCueKeepsItsContentAndTouchActionOutsideTheDefaultPalette() {
        val course = CourseEntity(groupId = "scene-next", tableId = 1, courseName = "Applied Mathematics",
            room = "Science Hall 204", day = 1, startNode = 1, step = 2, startWeek = 1, endWeek = 16, color = "#6750A4")
        val start = LocalTime.of(13, 47)
        val end = LocalTime.of(15, 20)
        val next = ScheduleMoment.Lesson(course, start, end)
        val current = "English · 10 min left · Hall 110"
        var useDefault by mutableStateOf(true)
        var readingWeek by mutableStateOf(false)
        var shortWindow by mutableStateOf(false)
        var opens = 0
        var timeRange = ""
        compose.setContent {
            SleepyThemeProvider(darkTheme = !useDefault) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
                val cycle = if (android.text.format.DateFormat.is24HourFormat(context)) "Hm" else "hm"
                val format = java.time.format.DateTimeFormatter.ofPattern(
                    android.text.format.DateFormat.getBestDateTimePattern(locale, cycle), locale)
                SideEffect { timeRange = "${start.format(format)}–${end.format(format)}" }
                Column(Modifier.widthIn(max = 300.dp)) {
                    ScheduleHeader("Timetable", 1, 16, LocalDate.now().toString(), null,
                        {}, {}, {}, {}, {}, if (readingWeek) ViewMode.Full else ViewMode.Cards, {},
                        showViewSwitch = readingWeek, defaultUi = if (useDefault) DefaultUiPalette.create(false) else null,
                        nextLesson = next, currentLessonText = current, shortWindow = shortWindow,
                        showShortTimeline = true, onTimeline = { opens++ })
                }
            }
        }
        val nextCue = compose.onNodeWithTag("schedule-next-lesson")
        val currentCue = compose.onNodeWithTag("schedule-current-lesson")
        for (default in listOf(true, false)) {
            compose.runOnIdle { useDefault = default }
            nextCue.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            compose.onNodeWithText(current, useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithText(course.courseName, useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithText(course.room, useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithText(compose.runOnIdle { timeRange }, useUnmergedTree = true).assertIsDisplayed()
            nextCue.performTouchInput { click() }
        }
        compose.runOnIdle { assertEquals(2, opens); readingWeek = true }
        nextCue.assertDoesNotExist()
        currentCue.assertIsDisplayed().assertHeightIsAtLeast(48.dp).performTouchInput { click() }
        compose.runOnIdle { assertEquals(3, opens); shortWindow = true }
        nextCue.assertDoesNotExist()
        currentCue.assertDoesNotExist()
        compose.onNodeWithTag("schedule-short-timeline").assertIsDisplayed().performTouchInput { click() }
        compose.runOnIdle { assertEquals(4, opens) }
    }

    @Test fun initialScheduleDoesNotInterruptWithUsageGuide() {
        compose.setContent {
            SleepyThemeProvider {
                ScheduleHeader("Example", 3, 20, "2026-08-31", null,
                    {}, {}, {}, {}, {}, ViewMode.Cards, {})
            }
        }
        compose.onNodeWithText(label(R.string.schedule_usage_body)).assertDoesNotExist()
        compose.onNodeWithContentDescription(label(R.string.schedule_actions)).performClick()
        compose.onNodeWithText(label(R.string.schedule_usage_title)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.schedule_switch_table)).assertDoesNotExist()
    }

    @Test fun helpReopensScheduleUsageWithoutLeavingTheHelpPage() {
        compose.setContent { SleepyThemeProvider {
            com.imsx3d.classy.ui.screen.mine.GuideScreen({}, {}, {})
        } }
        compose.onNodeWithText(label(R.string.schedule_usage_title)).performScrollTo().performClick()
        compose.onNodeWithText(label(R.string.schedule_usage_body)).assertIsDisplayed()
        compose.onNodeWithText(label(R.string.schedule_usage_done)).performClick()
        compose.onNodeWithText(label(R.string.schedule_usage_body)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.guide_title)).assertIsDisplayed()
    }
}
