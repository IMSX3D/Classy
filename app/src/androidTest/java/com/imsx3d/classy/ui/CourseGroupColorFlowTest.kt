package com.imsx3d.classy.ui

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.lifecycle.ViewModelStore
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.*
import com.imsx3d.classy.ui.screen.edit.AddCourseScreen
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CourseGroupColorFlowTest {
    private val compose=createComposeRule()
    @get:Rule val rules: org.junit.rules.TestRule=org.junit.rules.RuleChain.outerRule(ClassyForegroundRule()).around(compose)
    @Test fun colorDraftSurvivesRestoreAndWholeSaveUndoRestoresEveryMeeting()=runBlocking<Unit> {
        val app=SleepyApp.get();val repo=app.repository
        val previous=repo.getAllTables().firstOrNull {it.isDefault}?.id
        val table=repo.insertTable(TimeTableEntity(name="Color fixture",startDate="2026-09-07"))
        val row=CourseEntity(tableId=table,groupId="color-flow",courseName="Color Algebra",day=2,startNode=1,step=2,
            startWeek=1,endWeek=16,color="#FF123456")
        val edited=row.copy(id=repo.insertCourse(row));repo.insertCourse(row.copy(day=4,colorMode=2,color="#FFABCDEF"))
        val original=repo.getCourses(table)
        val store=ViewModelStore();lateinit var vm: ScheduleViewModel;var visible by mutableStateOf(true);var saves=0
        fun label(id: Int)=app.getString(id)
        val restoration=StateRestorationTester(compose)
        try {
            compose.runOnIdle {vm=ScheduleViewModel();store.put("color",vm);vm.selectTable(table)}
            compose.waitUntil(5000) {!vm.state.value.loading && vm.state.value.effectiveCurrentTable?.id==table}
            restoration.setContent {SleepyThemeProvider {if(visible)AddCourseScreen({visible=false},{saves++;visible=false},edited,viewModel=vm)}}
            compose.waitUntil(10_000) {compose.onAllNodesWithTag("editor-meeting-1").fetchSemanticsNodes().isNotEmpty()}
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(label(R.string.course_color)))
            compose.onNodeWithText(label(R.string.edit_mixed_colors)).assertIsDisplayed()
            compose.onNodeWithText(label(R.string.course_color)).performClick()
            compose.onNodeWithText(app.getString(R.string.edit_palette_color,1)).performClick()
            compose.waitUntil(5000) {runCatching {compose.onNodeWithText(label(R.string.group_color_confirm_title)).assertIsDisplayed();true}.getOrDefault(false)}
            compose.onNodeWithText(label(R.string.group_color_confirm_title)).assertIsDisplayed()
            assertEquals(original,repo.getCourses(table))
            compose.onNodeWithText(label(R.string.cancel)).performClick()
            compose.waitUntil(5000) {compose.onAllNodesWithText(label(R.string.group_color_confirm_title)).fetchSemanticsNodes().isEmpty()}
            assertEquals(original,repo.getCourses(table))
            compose.onNodeWithText(label(R.string.course_color)).performClick()
            compose.onNodeWithText(app.getString(R.string.edit_palette_color,2)).performClick()
            compose.waitUntil(5000) {runCatching {compose.onNodeWithText(label(R.string.group_color_confirm_title)).assertIsDisplayed();true}.getOrDefault(false)}
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithText(label(R.string.group_color_confirm_title)).assertIsDisplayed()
            compose.onNodeWithText(label(R.string.edit_change_color)).performClick()
            compose.waitUntil(5000) {compose.onAllNodesWithText(label(R.string.group_color_confirm_title)).fetchSemanticsNodes().isEmpty()}
            assertEquals(original,repo.getCourses(table))
            compose.onNodeWithText(label(R.string.u13_save)).performClick();compose.waitUntil(10_000) {saves==1}
            val changed=repo.getCourses(table)
            assertEquals(2,changed.size);assertEquals(1,changed.map {it.color}.distinct().size)
            assertTrue(changed.all {it.color!="#FF123456" && it.colorMode==2})
            assertTrue(repo.restoreLastSnapshot());assertEquals(original,repo.getCourses(table))
        } finally {compose.runOnIdle {visible=false;store.clear()};repo.deleteTable(table);previous?.let {repo.setDefault(it)}}
    }
}
