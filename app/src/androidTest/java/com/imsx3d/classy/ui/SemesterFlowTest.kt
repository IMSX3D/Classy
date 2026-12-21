package com.imsx3d.classy.ui

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.lifecycle.ViewModelStore
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.AppDatabase
import com.imsx3d.classy.data.entity.*
import com.imsx3d.classy.data.repository.ScheduleRepository
import com.imsx3d.classy.ui.component.LocalCourseClockOverride
import com.imsx3d.classy.ui.nav.SleepyRoute
import com.imsx3d.classy.ui.nav.rememberSleepyNavigator
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.screen.mine.SemesterScreen
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class SemesterFlowTest {
    companion object { @org.junit.ClassRule @JvmField val foreground = ClassyForegroundRule() }
    @get:Rule val compose = createComposeRule()
    private fun capture(name: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.getExternalFilesDir(null), "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun courseSheetBackDoesNotFocusSearchAndNextBackReturnsToOrigin() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val repo = ScheduleRepository(database)
        val store = ViewModelStore()
        try {
            val table = repo.insertTable(TimeTableEntity(name = "Semester Back fixture", startDate = "2026-09-07", maxWeek = 20))
            val course = repo.insertCourse(CourseEntity(groupId = "semester-back", tableId = table,
                courseName = "Semester Back course", day = 1, startNode = 1, step = 1,
                startWeek = 1, endWeek = 20, color = ""))
            val vm = compose.runOnIdle {
                ScheduleViewModel(repo).also { store.put("semester-back", it); it.selectTable(table) }
            }
            compose.setContent {
                SleepyThemeProvider {
                    val navigator = rememberSleepyNavigator(SleepyRoute.Semester)
                    NavDisplay(
                        backStack = navigator.backStack,
                        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                        onBack = { navigator.pop() },
                        entryProvider = entryProvider {
                            entry<SleepyRoute.Main> { Text("Fixture timetable origin") }
                            entry<SleepyRoute.Semester> {
                                SemesterScreen(onBack = { navigator.pop() }, onSelect = {}, vm = vm)
                            }
                        },
                    )
                }
            }
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("semester-grid").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(context.getString(R.string.semester_tab_courses)).performScrollTo()
                .performTouchInput { click() }
            val row = compose.onNodeWithTag("semester-course-$course")
            val search = compose.onNodeWithTag("semester-search")
            row.performScrollTo()
            search.assertIsNotFocused()
            row.performTouchInput { click() }
            compose.onNodeWithTag("semester-course-sheet").assertIsDisplayed()

            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            compose.onNodeWithTag("semester-course-sheet").assertDoesNotExist()
            row.assertIsDisplayed()
            search.assertIsNotFocused()

            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            compose.onNodeWithText("Fixture timetable origin").assertIsDisplayed()
            row.assertDoesNotExist()
        } finally {
            compose.runOnIdle { store.clear() }
            database.close()
        }
    }

    @Test fun courseSelectionShowsActualIrregularTimeAndRoom() = runBlocking {
        val repo = SleepyApp.get().repository
        val previous = repo.getAllTables().firstOrNull { it.isDefault }?.id
        val table = repo.insertTable(TimeTableEntity(name = "Semester fixture", startDate = "2026-09-07", maxWeek = 20))
        val id = repo.insertCourse(CourseEntity(groupId = "semester-fixture", tableId = table,
            courseName = "Semester Algebra", room = "Lab 42", teacher = "Teacher A", day = 1,
            startNode = 1, step = 2, startWeek = 1, endWeek = 20, color = "",
            ownTime = true, startTime = "18:13", endTime = "19:27"))
        val store = ViewModelStore()
        lateinit var vm: ScheduleViewModel
        var selected by mutableStateOf<Long?>(null)
        try {
            compose.runOnIdle { vm = ScheduleViewModel(); store.put("semester-fixture", vm); vm.selectTable(table) }
            compose.waitUntil(5000) { !vm.state.value.loading && vm.state.value.courses.any { it.id == id } }
            val today = LocalDate.of(2026, 11, 3)
            val restoration = StateRestorationTester(compose)
            restoration.setContent { SleepyThemeProvider {
                CompositionLocalProvider(LocalCourseClockOverride provides today.atTime(12, 0)) {
                    key(selected) { SemesterScreen(onBack = { selected = null }, onSelect = { selected = it }, courseId = selected, vm = vm) }
                }
            } }
            compose.waitUntil(5000) { compose.onAllNodesWithTag("semester-grid").fetchSemanticsNodes().isNotEmpty() }
            capture("semester-overview")
            compose.onNodeWithText(SleepyApp.get().getString(com.imsx3d.classy.R.string.semester_tab_courses)).performScrollTo().performClick()
            compose.onNodeWithTag("semester-course-$id").performScrollTo().performClick()
            compose.onNodeWithTag("semester-open-calendar").performScrollTo().performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithText("18:13-19:27", substring = true).fetchSemanticsNodes().isNotEmpty() }
            capture("semester-calendar")
            compose.onNodeWithText("Lab 42", substring = true).performScrollTo().assertIsDisplayed()
            val first = LocalDate.of(2026, 9, 7)
            val dates = (0 until 20).map { first.plusWeeks(it.toLong()) }
            val initial = dates.first { !it.isBefore(today) }
            val todayCell = compose.onNodeWithTag("semester-date-$today")
            val todayMark = compose.onNodeWithTag("semester-calendar-today", useUnmergedTree = true)
            todayCell.assertIsNotSelected()
            todayMark.assertExists()
            todayCell.performScrollTo().performTouchInput { click() }
            todayCell.assertIsSelected()
            todayMark.assertExists()
            val emptyDay = YearMonth.from(initial).atDay(1).let { if (it.dayOfWeek.value == 1) it.plusDays(1) else it }
            compose.onNodeWithTag("semester-date-$emptyDay").performScrollTo().performClick()
            compose.onAllNodesWithText("Lab 42", substring = true).assertCountEquals(0)
            restoration.emulateSavedInstanceStateRestore()
            compose.waitUntil(5000) { compose.onAllNodesWithTag("semester-date-$emptyDay").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("semester-date-$emptyDay").assertIsSelected()
            todayCell.assertIsNotSelected()
            todayMark.assertExists()
            compose.onNodeWithTag("semester-date-$initial").performScrollTo().performClick()
            compose.onNodeWithText("Lab 42", substring = true).performScrollTo().assertIsDisplayed()
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val nextLabel = context.getString(com.imsx3d.classy.R.string.semester_next_month)
            compose.onNodeWithContentDescription(nextLabel).performScrollTo().performClick()
            val nextMonth = YearMonth.from(initial).plusMonths(1)
            compose.onNodeWithTag("semester-date-${nextMonth.atDay(1)}").assertExists()
            todayMark.assertDoesNotExist()
            compose.runOnIdle { assertEquals(id, selected) }
        } finally {
            compose.runOnIdle { store.clear() }
            repo.deleteTable(table)
            previous?.let { repo.setDefault(it) }
        }
    }
}
