package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.*
import org.junit.Test

class CourseWeekDeletionTest {
    private val course = CourseEntity(id = 9, tableId = 2, groupId = "math", courseName = "数学",
        teacher = "老师", room = "A101", note = "note", alias = "alias", day = 3, startNode = 3, step = 2,
        startWeek = 1, endWeek = 3, type = 0, color = "#FF009900", colorMode = 2,
        ownTime = true, isIrregularNode = true, isIrregularTime = true, startTime = "10:00", endTime = "11:00",
        credit = 3f, level = 2)

    @Test fun middleOfThreeWeeksLeavesTwoRowsWithDistinctIdsAndAllMetadata() {
        val rows = splitCourseWeeks(course, 2)
        assertEquals(listOf(1..1, 3..3), rows.map { it.startWeek..it.endWeek })
        assertEquals(listOf(9L, 0L), rows.map { it.id })
        rows.forEach { assertEquals(course, it.copy(id = course.id, startWeek = 1, endWeek = 3)) }
    }

    @Test fun firstAndLastWeekLeaveOneRowWithOriginalIdentity() {
        assertEquals(listOf(course.copy(startWeek = 2)), splitCourseWeeks(course, 1))
        assertEquals(listOf(course.copy(endWeek = 2)), splitCourseWeeks(course, 3))
    }

    @Test fun singleWeekAndOnlyActualOddOrEvenWeekLeaveNoRows() {
        for (source in listOf(course.copy(startWeek = 2, endWeek = 2),
            course.copy(startWeek = 2, endWeek = 4, type = 1),
            course.copy(startWeek = 1, endWeek = 3, type = 2))) {
            val week = (source.startWeek..source.endWeek).single(source::inWeek)
            assertFalse(courseSpansMultipleWeeks(source))
            assertTrue(splitCourseWeeks(source, week).isEmpty())
        }
    }

    @Test fun oddAndEvenRemaindersNeverBecomeWeeklyOrRetainEmptySegments() {
        for (type in listOf(1, 2)) {
            val source = course.copy(startWeek = 1, endWeek = 10, type = type)
            for (removed in (1..10).filter(source::inWeek)) {
                val rows = splitCourseWeeks(source, removed)
                assertTrue(rows.all { it.type == type && it.inWeek(it.startWeek) && it.inWeek(it.endWeek) })
                for (week in 0..11) assertEquals("type=$type removed=$removed week=$week",
                    if (week != removed && source.inWeek(week)) 1 else 0, rows.count { it.inWeek(week) })
            }
        }
    }

    @Test fun inactiveWeekReturnsOriginalUnchanged() {
        for (week in listOf(0, 4, Int.MIN_VALUE, Int.MAX_VALUE)) assertEquals(listOf(course), splitCourseWeeks(course, week))
        val odd = course.copy(type = 1)
        assertEquals(listOf(odd), splitCourseWeeks(odd, 2))
    }

    @Test fun explicitAndLegacyTypesFollowInWeekWithoutChangingTheirType() {
        for (type in listOf(0, 3, 19)) {
            val source = course.copy(type = type)
            assertEquals(listOf(1, 3), (1..3).filter { w -> splitCourseWeeks(source, 2).any { it.inWeek(w) } })
            assertTrue(splitCourseWeeks(source, 2).all { it.type == type })
        }
    }

    @Test fun emptyAndParityEmptyRangesDoNotOfferMultipleWeeks() {
        assertFalse(courseSpansMultipleWeeks(course.copy(startWeek = 4, endWeek = 3)))
        assertFalse(courseSpansMultipleWeeks(course.copy(startWeek = 2, endWeek = 2, type = 1)))
        assertTrue(courseSpansMultipleWeeks(course.copy(type = 1)))
        assertTrue(courseSpansMultipleWeeks(course))
    }

    @Test fun blankGroupDoesNotChangeSplitScopeOrMetadata() {
        val source = course.copy(groupId = "")
        assertTrue(splitCourseWeeks(source, 2).all { it.groupId.isEmpty() })
    }

    @Test fun viewedWeekSurvivesNavigationSerializationAndLegacyRoutesRemainValid() {
        val route = com.imsx3d.classy.ui.nav.SleepyRoute.AddCourse(courseId = 9, editing = true, occurrenceWeek = 2)
        val serializer = com.imsx3d.classy.ui.nav.SleepyRoute.AddCourse.serializer()
        val json = kotlinx.serialization.json.Json.encodeToString(serializer, route)
        assertEquals(route, kotlinx.serialization.json.Json.decodeFromString(serializer, json))
        val legacy = kotlinx.serialization.json.Json.decodeFromString(serializer, """{"courseId":9,"editing":true}""")
        assertNull(legacy.occurrenceWeek)
    }
}
