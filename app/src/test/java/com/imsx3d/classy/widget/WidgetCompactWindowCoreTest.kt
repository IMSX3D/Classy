package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetCompactWindowCoreTest {

    @Test fun nearestThursdayIsVisibleInsteadOfMondayToWednesday() {
        val today = java.time.LocalDate.parse("2026-10-05")
        val target = today.plusDays(3)
        assertEquals(listOf(target, target.plusDays(1), target.plusDays(2)),
            WidgetCompactWindowCore.dates(today, target, true))
    }

    @Test fun centeredNearestDateCrossesYearBoundary() {
        val target = java.time.LocalDate.parse("2027-01-01")
        assertEquals(listOf(target.minusDays(1), target, target.plusDays(1)),
            WidgetCompactWindowCore.dates(target.minusDays(5), target, false))
        assertEquals(target, WidgetCompactWindowCore.dates(target, null, false)[1])
    }

    @Test
    fun `read returns null until explicitly written`() {
        assertNull(WidgetCompactWindowCore.read(emptyMap(), 7))
    }

    @Test
    fun `write then read round-trips per widget id`() {
        val raw = mutableMapOf<String, Boolean>()
        WidgetCompactWindowCore.write(raw, 1, todayFirst = false)
        WidgetCompactWindowCore.write(raw, 2, todayFirst = true)
        assertEquals(false, WidgetCompactWindowCore.read(raw, 1))
        assertEquals(true, WidgetCompactWindowCore.read(raw, 2))
        assertNull(WidgetCompactWindowCore.read(raw, 3))
    }

    @Test
    fun `delete clears only the target widget`() {
        val raw = mutableMapOf<String, Boolean>()
        WidgetCompactWindowCore.write(raw, 1, todayFirst = false)
        WidgetCompactWindowCore.write(raw, 2, todayFirst = false)
        WidgetCompactWindowCore.delete(raw, 1)
        assertNull(WidgetCompactWindowCore.read(raw, 1))
        assertEquals(false, WidgetCompactWindowCore.read(raw, 2))
    }

    @Test
    fun `resolve prefers explicit and falls back to legacy global`() {
        assertTrue(WidgetCompactWindowCore.resolve(explicit = null, legacyGlobal = true))
        assertFalse(WidgetCompactWindowCore.resolve(explicit = null, legacyGlobal = false))
        assertTrue(WidgetCompactWindowCore.resolve(explicit = true, legacyGlobal = false))
        assertFalse(WidgetCompactWindowCore.resolve(explicit = false, legacyGlobal = true))
    }
}

class WidgetCompactWindowWiringTest {
}
