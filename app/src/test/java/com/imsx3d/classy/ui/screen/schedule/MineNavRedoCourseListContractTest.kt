package com.imsx3d.classy.ui.screen.schedule

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.screen.mine.isCourseListLoading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MineNavRedoCourseListContractTest {

    @Test
    fun `course list waits for the selected table instead of rendering previous rows`() {
        val first = TimeTableEntity(id = 1, name = "First", startDate = "2026-11-23")
        val second = first.copy(id = 2, name = "Second")
        val row = CourseEntity(id = 1, tableId = first.id, groupId = "course", courseName = "Course",
            day = 1, startNode = 1, step = 2, startWeek = 1, endWeek = 16, color = "#008080")
        val loaded = ScheduleState(loading = false, tables = listOf(first, second),
            selectedTableId = first.id, courses = listOf(row))
        val switching = loaded.copy(selectedTableId = second.id, loading = true)

        assertFalse(loaded.isCourseListLoading())
        assertTrue(switching.isCourseListLoading())
        assertTrue(switching.copy(loading = false).isCourseListLoading())
        assertTrue(switching.copy(loading = false, courses = emptyList(), tables = listOf(first)).isCourseListLoading())
        assertFalse(switching.copy(loading = false, courses = listOf(row.copy(tableId = second.id))).isCourseListLoading())
        assertFalse(switching.copy(loading = false, courses = emptyList()).isCourseListLoading())
    }

    @Test
    fun `course list waits on first load but the confirmed absence of tables is empty`() {
        assertTrue(ScheduleState().isCourseListLoading())
        assertFalse(ScheduleState(loading = false).isCourseListLoading())
    }

    @Test
    fun `new meetings inherit the first meeting weeks room and teacher per U14`() {
        val first=com.imsx3d.classy.ui.screen.edit.MeetingBlockDraft(1,androidx.compose.runtime.mutableStateListOf(3),
            5,2,"14:00","15:40",startWeek=3,endWeek=14,weekType=1,room="A101",teacher="Wang")
        val added=com.imsx3d.classy.ui.screen.edit.newMeetingDraft(first,2,20)
        assertEquals("A101",added.roomState);assertEquals("Wang",added.teacherState)
        assertEquals(3,added.startWeek);assertEquals(14,added.endWeek);assertEquals(1,added.weekType)
        added.roomState="Changed";assertEquals("A101",first.roomState)
    }


}
