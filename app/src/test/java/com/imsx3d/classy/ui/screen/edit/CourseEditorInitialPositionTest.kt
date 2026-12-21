package com.imsx3d.classy.ui.screen.edit

import org.junit.Assert.assertEquals
import org.junit.Test

class CourseEditorInitialPositionTest {
    @Test fun `first or missing meeting starts at the name while later meetings are targeted`() {
        assertEquals(0, courseEditorInitialListIndex(-1))
        assertEquals(0, courseEditorInitialListIndex(0))
        assertEquals(3, courseEditorInitialListIndex(1))
        assertEquals(10, courseEditorInitialListIndex(8))
    }
}
