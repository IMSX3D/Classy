package com.imsx3d.classy.util

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.Assert.assertTrue

class VersionUtilsTest {
    @Test fun comparesNumericVersionsAndIgnoresBuildSuffix() {
        assertEquals(0, VersionUtils.compare("1.0.25-debug", "1.0.25"))
        assertEquals(0, VersionUtils.compare("v1.0.26", "1.0.26"))
        assertTrue(VersionUtils.compare("1.0.25", "1.0.26") < 0)
        assertTrue(VersionUtils.compare("1.0.10", "1.0.9") > 0)
    }

    @Test fun stableFollowsPreviewsOfTheSameVersion() {
        val preview = "0.2.0-preview.1"
        assertTrue(VersionUtils.compare(preview, "0.1.1") > 0)
        assertTrue(VersionUtils.compare("v0.2.0", preview) > 0)
        assertTrue(VersionUtils.compare(preview, "0.2.0") < 0)
        assertTrue(VersionUtils.compare("0.2.0-preview.10", "0.2.0-preview.2") > 0)
    }
}
