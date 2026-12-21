package com.imsx3d.classy.util

import org.junit.Assert.assertEquals
import org.junit.Test

class SimplifiedAppearanceTest {
    @Test fun legacyCombinationsResolveToOneChoice() {
        assertEquals(CourseAppearance.BAR, CourseAppearance.fromLegacy("bar", false))
        assertEquals(CourseAppearance.FILL, CourseAppearance.fromLegacy("fill", false))
        assertEquals(CourseAppearance.NEUTRAL, CourseAppearance.fromLegacy("bar", true))
        assertEquals(CourseAppearance.NEUTRAL, CourseAppearance.fromLegacy("fill", true))
        assertEquals(CourseAppearance.FILL, CourseAppearance.fromLegacy(null, false))
        assertEquals(CourseAppearance.FILL, CourseAppearance.fromLegacy("unknown", false))
    }

    @Test fun selectionsRoundTripThroughLegacyStorage() {
        CourseAppearance.entries.forEach {
            assertEquals(it, CourseAppearance.fromLegacy(it.style, it.colorless))
        }
    }

}
