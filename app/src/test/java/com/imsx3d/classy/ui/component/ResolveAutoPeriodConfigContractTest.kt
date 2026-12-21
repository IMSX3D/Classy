package com.imsx3d.classy.ui.component

import com.imsx3d.classy.data.entity.DurationOption
import com.imsx3d.classy.data.entity.SmartPeriodConfig
import com.imsx3d.classy.util.TimeTableUtils
import com.imsx3d.classy.util.TimeTableUtils.EdgeClass
import com.imsx3d.classy.util.TimeTableUtils.TimeSlotRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolveAutoPeriodConfigContractTest {

    private fun row(node: Int, start: String, end: String, edge: EdgeClass? = null) =
        TimeSlotRow(node, start, end, edge)

    @Test
    fun `45-30 manual rows become primary 45 with 30 group at node 3`() {
        val rows = listOf(
            row(1, "08:00", "08:45"),
            row(2, "08:55", "09:40"),
            row(3, "10:10", "10:40")
        )

        val resolved = resolveAutoPeriodConfig(rows, null)

        assertNotNull(resolved)
        assertEquals(45, resolved!!.periodMinutes)
        assertEquals(3, resolved.totalPeriods)
        assertEquals(listOf(DurationOption(30, isLong = false)), resolved.durations)
        assertEquals(listOf<Int?>(null, null, 0), resolved.periodAssignments)
        assertEquals(listOf("08:00" to "08:45", "08:55" to "09:40", "10:10" to "10:40"),
            resolved.derive().map { it.start to it.end })
    }

    @Test
    fun `stored config preserved when it still derives the current rows`() {
        val rows = listOf(
            row(1, "08:00", "08:45"),
            row(2, "08:55", "09:40"),
            row(3, "10:10", "10:40")
        )
        val stored = resolveAutoPeriodConfig(rows, null)!!
        val labelled = stored.copy(
            durations = listOf(DurationOption(30, isLong = true, label = "短课"))
        )

        val resolved = resolveAutoPeriodConfig(rows, labelled)

        assertNotNull(resolved)
        assertSame(labelled, resolved)
        assertEquals("短课", resolved!!.durations.single().label)
    }

    @Test
    fun `stored config is re-inferred when it no longer matches current rows`() {
        val originalRows = listOf(
            row(1, "08:00", "08:45"),
            row(2, "08:55", "09:40"),
            row(3, "10:10", "10:40")
        )
        val stored = resolveAutoPeriodConfig(originalRows, null)!!
        val mutated = listOf(
            row(1, "08:00", "08:45"),
            row(2, "08:55", "09:40"),
            row(3, "10:00", "10:30")
        )

        val resolved = resolveAutoPeriodConfig(mutated, stored)

        assertNotNull(resolved)
        assertEquals(45, resolved!!.periodMinutes)
        assertEquals(3, resolved.totalPeriods)
        assertEquals(listOf("08:00" to "08:45", "08:55" to "09:40", "10:00" to "10:30"),
            resolved.derive().map { it.start to it.end })
    }

    @Test
    fun `round trip preserves every valid standard start end pair`() {
        val rows = listOf(
            row(1, "08:00", "08:45"),
            row(2, "08:55", "09:25"),
            row(3, "10:25", "11:10"),
            row(4, "11:20", "12:05"),
            row(5, "13:30", "14:15"),
            row(6, "14:25", "14:55")
        )

        val firstPass = resolveAutoPeriodConfig(rows, null)
        assertNotNull(firstPass)

        val secondPass = resolveAutoPeriodConfig(rows, firstPass)
        assertSame(firstPass, secondPass)
        assertEquals(rows.map { it.node }, secondPass!!.derive().map { it.node })
        assertEquals(rows.map { it.start to it.end }, secondPass.derive().map { it.start to it.end })
    }

    @Test
    fun `manual to auto sync preserves edge rows while replacing standard rows`() {
        val before = row(0, "07:00", "07:30", EdgeClass.Before)
        val first = row(1, "08:00", "08:45")
        val after = row(4, "22:00", "23:00", EdgeClass.After)
        val existing = listOf(before, first, after)
        val derived = listOf(
            row(1, "08:10", "08:55"),
            row(2, "09:05", "09:50")
        )

        val synced = mergeAutoRows(existing, derived)

        assertEquals(
            listOf(before, derived[0], after, derived[1]),
            synced
        )
        assertEquals(listOf(EdgeClass.Before, null, EdgeClass.After, null), synced.map { it.edgeClass })
    }

    @Test
    fun `edge rows are excluded from inference and from derive match`() {
        val standard = listOf(
            row(1, "08:00", "08:45"),
            row(2, "08:55", "09:40"),
            row(3, "09:50", "10:35")
        )
        val rowsWithEdges = listOf(
            row(0, "07:00", "07:59", EdgeClass.Before),
            standard[0],
            standard[1],
            standard[2],
            row(4, "22:00", "23:00", EdgeClass.After)
        )

        val resolved = resolveAutoPeriodConfig(rowsWithEdges, null)

        assertNotNull(resolved)
        assertEquals(3, resolved!!.totalPeriods)
        assertEquals(standard.map { it.start to it.end },
            resolved.derive().map { it.start to it.end })
        assertSame(resolved, resolveAutoPeriodConfig(rowsWithEdges, resolved))
    }

    @Test
    fun `existing auto config changes still sync derived rows`() {
        val rows = listOf(
            row(1, "08:00", "08:45"),
            row(2, "08:55", "09:40")
        )
        val resolved = resolveAutoPeriodConfig(rows, null)!!

        val edited = resolved.copy(periodMinutes = 50)
        assertEquals(listOf("08:00" to "08:50", "09:00" to "09:50"),
            edited.derive().map { it.start to it.end })
        val rowsForEdited = edited.derive().map { TimeSlotRow(it.node, it.start, it.end) }
        assertSame(edited, resolveAutoPeriodConfig(rowsForEdited, edited))
    }

    @Test
    fun `duplicate standard nodes return null without throwing`() {
        val rows = listOf(
            row(1, "08:00", "08:45"),
            row(1, "08:55", "09:40")
        )

        assertNull(resolveAutoPeriodConfig(rows, SmartPeriodConfig(totalPeriods = 2)))
    }

    @Test
    fun `uninferable rows return null so caller can decide fallback`() {
        assertNull(resolveAutoPeriodConfig(emptyList(), null))
        assertNull(resolveAutoPeriodConfig(listOf(row(1, "bad", "08:45")), null))
        assertNull(resolveAutoPeriodConfig(listOf(row(1, "09:00", "08:45")), null))
        assertNull(resolveAutoPeriodConfig(
            listOf(row(1, "08:00", "08:45"), row(3, "08:55", "09:40")), null))
    }

    @Test
    fun `stored config preserved when it still derives rows with edge rows ignored`() {
        val standard = listOf(
            row(1, "08:00", "08:45"),
            row(2, "08:55", "09:40"),
            row(3, "10:10", "10:40")
        )
        val stored = resolveAutoPeriodConfig(standard, null)!!
        val labelled = stored.copy(
            durations = listOf(DurationOption(30, isLong = false, label = "短课"))
        )

        val rowsWithEdges = listOf(
            row(0, "07:00", "07:59", EdgeClass.Before),
            standard[0], standard[1], standard[2],
            row(4, "22:00", "23:00", EdgeClass.After)
        )

        val resolved = resolveAutoPeriodConfig(rowsWithEdges, labelled)

        assertNotNull(resolved)
        assertSame(labelled, resolved)
        assertTrue(resolved!!.durations.single().label == "短课")
    }

    @Test
    fun `resolve util delegates to inferSmartPeriodConfig for unstored path`() {
        val rows = listOf(
            row(1, "08:00", "08:45"),
            row(2, "08:55", "09:40"),
            row(3, "09:50", "10:35")
        )
        val resolved = resolveAutoPeriodConfig(rows, null)
        val expected = TimeTableUtils.inferSmartPeriodConfig(rows)
        assertNotNull(resolved)
        assertNotNull(expected)
        assertEquals(expected!!.periodMinutes, resolved!!.periodMinutes)
        assertEquals(expected.totalPeriods, resolved.totalPeriods)
        assertEquals(expected.durations, resolved.durations)
        assertEquals(expected.breaks, resolved.breaks)
        assertEquals(expected.periodAssignments, resolved.periodAssignments)
        assertEquals(expected.transitionAssignments, resolved.transitionAssignments)
    }
}