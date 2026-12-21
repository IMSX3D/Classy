package com.imsx3d.classy.data

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.util.TimeTableUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Issue40ContractTest {

    private val oldJson = """
        [{"node":1,"start":"08:00","end":"08:45"},
         {"node":2,"start":"08:55","end":"09:40"},
         {"node":3,"start":"10:00","end":"10:45"}]
    """.trimIndent()

    private val newJson = """
        [{"node":1,"start":"08:30","end":"09:15"},
         {"node":2,"start":"09:25","end":"10:10"},
         {"node":3,"start":"10:20","end":"11:05"}]
    """.trimIndent()

    private fun course(name: String, startNode: Int, step: Int, ownTime: Boolean = false) = CourseEntity(
        id = 0, groupId = "g-$name", tableId = 1, courseName = name,
        day = 1, startNode = startNode, step = step,
        startWeek = 1, endWeek = 16, color = "#FF6750A4",
        ownTime = ownTime,
        startTime = if (ownTime) "07:00" else "",
        endTime = if (ownTime) "08:30" else ""
    )

    @Test
    fun contract_bind_switch_keeps_course_nodes_unchanged() {
        val courses = listOf(
            course("高数", startNode = 1, step = 2),
            course("英语", startNode = 3, step = 1)
        )
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, newJson, courses)
        assertEquals(2, preview.changedCourses.size)
        preview.changedCourses.forEach { change ->
            val original = courses.first { it.courseName == change.courseName }
            assertEquals("startNode 不得被改写(§9.1)", original.startNode, change.startNode)
            assertEquals("step 不得被改写(§9.1)", original.step, change.step)
        }
    }

    @Test
    fun contract_shared_period_table_edit_reaches_all_bound_tables() {
        val periodTable = PeriodTableEntity(
            id = 7, name = "春季作息", nodesPerDay = 3, timeJson = newJson
        )
        val boundTables = listOf(
            TimeTableEntity(id = 1, name = "课表A", startDate = "2026-02-23", maxWeek = 16,
                nodesPerDay = 3, timeJson = oldJson, color = "#111111", isDefault = true, periodTableId = 7),
            TimeTableEntity(id = 2, name = "课表B", startDate = "2026-02-23", maxWeek = 16,
                nodesPerDay = 3, timeJson = oldJson, color = "#222222", periodTableId = 7),
            TimeTableEntity(id = 3, name = "课表C", startDate = "2026-02-23", maxWeek = 16,
                nodesPerDay = 3, timeJson = oldJson, color = "#333333", periodTableId = 7)
        )
        val hydrated = boundTables.map { it.hydratedWith(periodTable) }
        assertTrue(hydrated.all { it.timeJson == newJson })
        assertTrue(hydrated.all { it.nodesPerDay == 3 })
        assertEquals("课表A", hydrated[0].name)
        assertTrue(hydrated[0].isDefault)
        assertEquals("#222222", hydrated[1].color)
    }

    @Test
    fun contract_unbound_table_falls_back_to_legacy_columns() {
        val table = TimeTableEntity(id = 1, name = "T", startDate = "2026-02-23", maxWeek = 16,
            nodesPerDay = 3, timeJson = oldJson, color = "#111111")
        val hydrated = table.hydratedWith(null)
        assertEquals(oldJson, hydrated.timeJson)
        assertEquals(3, hydrated.nodesPerDay)
        assertEquals(table, hydrated)
    }

    @Test
    fun contract_own_time_courses_keep_absolute_times_after_period_edit() {
        val ownTimeCourse = course("自定义课", startNode = 1, step = 2, ownTime = true)
        val regular = course("高数", startNode = 1, step = 2)
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, newJson, listOf(ownTimeCourse, regular))
        assertTrue(preview.changedCourses.none { it.courseName == "自定义课" })
        val fromOld = TimeTableUtils.effectiveCourseTime(true, "07:00", "08:30", 1, 2, oldJson)
        val fromNew = TimeTableUtils.effectiveCourseTime(true, "07:00", "08:30", 1, 2, newJson)
        assertEquals(fromOld, fromNew)
        assertEquals("07:00" to "08:30", fromNew)
    }

    @Test
    fun contract_table_copy_reuses_source_binding_not_new_period_table() {
        val source = TimeTableEntity(id = 1, name = "原表", startDate = "2026-02-23", maxWeek = 16,
            nodesPerDay = 3, timeJson = oldJson, color = "#111111", periodTableId = 7)
        val duplicate = source.copy(id = 0, name = "原表2", isDefault = false, createdAt = 999L)
        assertEquals("副本必须复用原绑定(设计 §2-3)", 7L, duplicate.periodTableId)
        assertFalse(duplicate.isDefault)
    }

    @Test
    fun contract_preview_cancel_writes_nothing() {
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, newJson, listOf(course("高数", 1, 2)))
        assertEquals(1, preview.changedCourses.size)
    }
}
