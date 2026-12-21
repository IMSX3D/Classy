package com.imsx3d.classy.util

import com.imsx3d.classy.util.TimeTableUtils.TimeSlotRow
import org.junit.Assert.assertEquals
import org.junit.Test

class Ics28CourseRemapTest {

    private val neu12 = TimeTableUtils.buildTimeJsonFromRows(
        listOf(
            TimeSlotRow(1, "08:00", "08:50"), TimeSlotRow(2, "08:50", "09:40"),
            TimeSlotRow(3, "10:00", "10:50"), TimeSlotRow(4, "10:50", "11:40"),
            TimeSlotRow(5, "14:00", "14:50"), TimeSlotRow(6, "14:50", "15:40"),
            TimeSlotRow(7, "16:00", "16:50"), TimeSlotRow(8, "16:50", "17:40"),
            TimeSlotRow(9, "18:30", "19:22"), TimeSlotRow(10, "19:22", "20:15"),
            TimeSlotRow(11, "20:15", "21:07"), TimeSlotRow(12, "21:07", "22:00")
        )
    )

    private val wrong16 = TimeTableUtils.buildTimeJsonFromRows(
        listOf(
            TimeSlotRow(1, "08:00", "08:45"), TimeSlotRow(2, "08:45", "09:30"),
            TimeSlotRow(3, "09:30", "10:15"), TimeSlotRow(4, "10:15", "11:00"),
            TimeSlotRow(5, "11:00", "11:45"), TimeSlotRow(6, "12:30", "13:15"),
            TimeSlotRow(7, "13:15", "14:00"), TimeSlotRow(8, "14:00", "14:45"),
            TimeSlotRow(9, "14:45", "15:30"), TimeSlotRow(10, "15:30", "16:15"),
            TimeSlotRow(11, "16:15", "17:00"), TimeSlotRow(12, "17:00", "17:45"),
            TimeSlotRow(13, "18:30", "19:22"), TimeSlotRow(14, "19:22", "20:15"),
            TimeSlotRow(15, "20:15", "21:07"), TimeSlotRow(16, "21:07", "22:00")
        )
    )

    @Test
    fun eveningCourse_16to12_movesToCorrectNodes() {
        assertEquals(9 to 4, TimeTableUtils.remapCourseNodes(13, 4, wrong16, neu12))
    }

    @Test
    fun morningCourse_staysPut() {
        assertEquals(1 to 2, TimeTableUtils.remapCourseNodes(1, 2, wrong16, neu12))
    }

    @Test
    fun middayCourse_shiftsToOverlapWindow() {
        assertEquals(2 to 3, TimeTableUtils.remapCourseNodes(3, 2, wrong16, neu12))
    }

    @Test
    fun sameTable_identicalJson_returnsSameSpan() {
        assertEquals(9 to 4, TimeTableUtils.remapCourseNodes(9, 4, neu12, neu12))
    }

    @Test
    fun oldRowMissing_keepsCourseUnchanged() {
        assertEquals(13 to 4, TimeTableUtils.remapCourseNodes(13, 4, neu12, neu12))
    }

    @Test
    fun courseBeyondNewTable_clampsToOverlappingTail() {
        assertEquals(11 to 2, TimeTableUtils.remapCourseNodes(15, 2, wrong16, neu12))
    }

    @Test
    fun blankOldJson_fallsBackToTwelveSmartRows_unmappableCourseKept() {
        assertEquals(16 to 2, TimeTableUtils.remapCourseNodes(16, 2, "", neu12))
    }
}
