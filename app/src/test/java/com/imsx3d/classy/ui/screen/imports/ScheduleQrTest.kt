package com.imsx3d.classy.ui.screen.imports

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleQrTest {
    private val csv = "course,teacher,room,weekday,period,weeks,type\n" +
        "Calculus,John,A101,Monday,1-2,1-16,weekly\nEnglish,Mary,B202,3,3-4,1-16,odd"

    @Test fun scannedCsvProvidesBothCoursesForReview() {
        val text = requireNotNull(scheduleQrText("\uFEFF$csv", "QR_CODE"))
        val courses = parseScheduleQr(text, 42L).getOrThrow().courses
        assertEquals(listOf("Calculus", "English"), courses.map { it.courseName })
    }

    @Test fun checksLinksAfterRemovingWhitespaceAndByteOrderMarks() {
        assertNull(scheduleQrText(" \n\uFEFFhttps://example.invalid/\n$csv", "QR_CODE"))
        assertEquals(csv, scheduleQrText(" \n\uFEFF$csv", "QR_CODE"))
    }

    @Test fun rejectsLinksEvenWhenTheyContainParseableRows() {
        assertNull(scheduleQrText(" https://example.invalid/\n$csv", null))
        assertNull(scheduleQrText("intent://schedule", "QR_CODE"))
        assertNull(scheduleQrText(csv, "CODE_128"))
        assertNull(scheduleQrText("x".repeat(4097), null))
        assertTrue(parseScheduleQr("Hello", 42L).isFailure)
    }
}
