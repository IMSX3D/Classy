package com.imsx3d.classy.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.R
import com.imsx3d.classy.data.AppDatabase
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.data.jw.JwProtocol
import com.imsx3d.classy.data.jw.JwSchoolInfo
import com.imsx3d.classy.data.repository.ScheduleRepository
import com.imsx3d.classy.ui.screen.imports.JwRefreshReviewPage
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class JwRefreshReviewStateTest {
    @get:Rule val compose = createComposeRule()
    @Test fun deselectedAdditionAndTermConfirmationSurviveSavedStateRestoration(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val table = TimeTableEntity(name = "Renamed timetable", startDate = "2026-08-31")
            val id = db.timeTableDao().insert(table)
            val rows = listOf(CourseEntity(tableId = id, groupId = "", courseName = "Algebra",
                day = 1, startNode = 1, step = 1, startWeek = 1, endWeek = 16, type = 1, color = "#123456",
                teacher = "Teacher A", room = "   ", ownTime = true, startTime = "10:05", endTime = "10:55"))
            val school = JwSchoolInfo("", "Custom source", "https://example.org", JwProtocol.TYPE_CHAOXING_KB)
            val restore = StateRestorationTester(compose)
            restore.setContent {
                SleepyThemeProvider {
                    JwRefreshReviewPage(id, school, rows, {}, {}, ScheduleRepository(db))
                }
            }
            val addition = context.getString(R.string.jw_refresh_add, "Algebra")
            val term = context.getString(R.string.jw_refresh_review_confirm_term, table.name, table.startDate)
            val sourceName = JwProtocol.sourceDisplayName(school)
            val source = context.getString(R.string.jw_refresh_review_source, sourceName)
            compose.waitUntil(5000) { compose.onAllNodesWithText(table.name).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(source).assertExists()
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(addition))
            val details = listOf(
                context.resources.getStringArray(R.array.day_names)[0],
                context.getString(R.string.edge_node_label, 1),
                "10:05–10:55",
                context.getString(R.string.edit_week_range, 1, 16),
                context.getString(R.string.week_odd),
                context.getString(R.string.jw_refresh_review_teacher, "Teacher A"),
            ).joinToString(" · ")
            compose.onNodeWithText(details).assertExists()
            compose.onNodeWithText(addition).performClick()
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(term))
            compose.onNodeWithText(term).performClick()
            compose.onNodeWithText(context.getString(R.string.jw_refresh_apply)).assertIsEnabled()
            restore.emulateSavedInstanceStateRestore()
            compose.waitUntil(5000) { compose.onAllNodesWithText(term).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(term).assertIsOn()
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(addition))
            compose.onNodeWithText(addition).assertIsOff()
            compose.onNodeWithText(context.getString(R.string.jw_refresh_apply)).assertIsEnabled()
        } finally { db.close() }
    }

    @Test fun cancelAndReopenBeforeApplyingToRenamedTable(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val table = TimeTableEntity(name = "Renamed", startDate = "2026-08-31")
            val id = db.timeTableDao().insert(table)
            val before = db.timeTableDao().getById(id)!!
            val row = CourseEntity(tableId = id, groupId = "g", courseName = "Lab", day = 2,
                startNode = 1, step = 2, startWeek = 1, endWeek = 4, color = "#123456")
            val local = row.copy(courseName = "Local", note = "Preserve")
            val localId = db.courseDao().insert(local)
            val school = JwSchoolInfo("A", "School", "https://example.org", "zf_new")
            val open = androidx.compose.runtime.mutableStateOf(true)
            val done = java.util.concurrent.atomic.AtomicBoolean(false)
            val repo = ScheduleRepository(db)
            compose.setContent {
                SleepyThemeProvider {
                    if (open.value) JwRefreshReviewPage(id,school,listOf(row),
                        { open.value = false }, { done.set(true) }, repo)
                }
            }
            fun awaitReview() = compose.waitUntil(10000) {
                compose.onAllNodesWithText(table.name).fetchSemanticsNodes().isNotEmpty()
            }
            awaitReview()
            androidx.test.espresso.Espresso.pressBack()
            compose.runOnIdle { org.junit.Assert.assertFalse(open.value) }
            org.junit.Assert.assertEquals(before, db.timeTableDao().getById(id))
            org.junit.Assert.assertEquals(1, db.courseDao().getByTable(id).size)
            compose.runOnIdle { open.value = true }
            awaitReview()
            val term = context.getString(R.string.jw_refresh_review_confirm_term, table.name, table.startDate)
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(term))
            compose.onNodeWithText(term).performClick()
            compose.onNodeWithText(term).assertIsOn()
            compose.onNodeWithText(context.getString(R.string.jw_refresh_apply)).assertIsEnabled()
                .performTouchInput { click() }
            compose.waitForIdle()
            compose.onNodeWithText(context.getString(R.string.jw_refresh_failed)).assertDoesNotExist()
            compose.waitUntil(10000) { done.get() }
            org.junit.Assert.assertEquals(before,db.timeTableDao().getById(id)!!.copy(jwSourceJson = ""))
            org.junit.Assert.assertEquals(local.copy(id = localId),db.courseDao().getById(localId))
            org.junit.Assert.assertEquals(2,db.courseDao().getByTable(id).size)
        } finally { db.close() }
    }
}
