package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodTablePreviewTest {

    private val oldJson = """
        [{"node":1,"start":"08:00","end":"08:45"},
         {"node":2,"start":"08:55","end":"09:40"},
         {"node":3,"start":"10:00","end":"10:45"},
         {"node":4,"start":"10:55","end":"11:40"}]
    """.trimIndent()

    private val newJson = """
        [{"node":1,"start":"08:20","end":"09:05"},
         {"node":2,"start":"08:55","end":"09:40"},
         {"node":3,"start":"10:00","end":"10:45"},
         {"node":4,"start":"10:55","end":"11:40"}]
    """.trimIndent()

    private fun course(
        name: String,
        startNode: Int = 1,
        step: Int = 2,
        ownTime: Boolean = false
    ) = CourseEntity(
        id = 0,
        groupId = "g-$name",
        tableId = 1,
        courseName = name,
        day = 1,
        startNode = startNode,
        step = step,
        startWeek = 1,
        endWeek = 16,
        color = "#FF6750A4",
        ownTime = ownTime,
        startTime = if (ownTime) "07:30" else "",
        endTime = if (ownTime) "09:00" else ""
    )

    @Test
    fun changed_node_shows_old_to_new_time_for_bound_courses() {
        val courses = listOf(course("高数", startNode = 1, step = 2))
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, newJson, courses)
        assertEquals(1, preview.changedCourses.size)
        val change = preview.changedCourses.first()
        assertEquals("高数", change.courseName)
        assertEquals("08:00-09:40", change.oldTime)
        assertEquals("08:20-09:40", change.newTime)
        assertEquals(0, preview.unchangedCount)
    }

    @Test
    fun course_on_untouched_nodes_counts_as_unchanged() {
        val courses = listOf(
            course("高数", startNode = 1, step = 2),
            course("英语", startNode = 3, step = 2)
        )
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, newJson, courses)
        assertEquals(1, preview.changedCourses.size)
        assertEquals("高数", preview.changedCourses.first().courseName)
        assertEquals(1, preview.unchangedCount)
    }

    @Test
    fun ownTime_courses_are_excluded_from_interpretation() {
        val courses = listOf(
            course("自定义课", startNode = 1, step = 2, ownTime = true),
            course("高数", startNode = 1, step = 1)
        )
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, newJson, courses)
        assertEquals(1, preview.changedCourses.size)
        assertTrue(preview.changedCourses.none { it.courseName == "自定义课" })
        assertEquals(0, preview.unchangedCount)
    }

    @Test
    fun identical_timejson_yields_no_changes() {
        val courses = listOf(course("高数"), course("英语", startNode = 3, step = 1))
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, oldJson, courses)
        assertTrue(preview.changedCourses.isEmpty())
        assertEquals(2, preview.unchangedCount)
    }

    @Test
    fun missing_node_in_old_table_reports_null_old_time() {
        val sparseOld = """[{"node":1,"start":"08:00","end":"08:45"}]"""
        val courses = listOf(course("大四专选", startNode = 3, step = 1))
        val preview = TimeTableUtils.previewPeriodTableChange(sparseOld, newJson, courses)
        assertEquals(1, preview.changedCourses.size)
        assertNull(preview.changedCourses.first().oldTime)
        assertEquals("10:00-10:45", preview.changedCourses.first().newTime)
    }

    @Test
    fun node_numbers_are_never_rewritten_by_preview() {
        val courses = listOf(course("高数", startNode = 1, step = 3))
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, newJson, courses)
        val change = preview.changedCourses.firstOrNull()
            ?: error("跨变化节次的课必须出现在预览里")
        assertEquals(1, change.startNode)
        assertEquals(3, change.step)
    }

    @Test
    fun empty_courses_give_empty_preview() {
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, newJson, emptyList())
        assertTrue(preview.changedCourses.isEmpty())
        assertEquals(0, preview.unchangedCount)
    }


    @Test
    fun user_scenario_editing_first_period_lists_all_first_period_courses() {
        val edited = """
            [{"node":1,"start":"08:00","end":"09:20"},
             {"node":2,"start":"08:55","end":"09:40"},
             {"node":3,"start":"10:00","end":"10:45"},
             {"node":4,"start":"10:55","end":"11:40"}]
        """.trimIndent()
        val courses = listOf(
            course("高数", startNode = 1, step = 1),
            course("英语", startNode = 1, step = 2),
            course("体育", startNode = 3, step = 2)
        )
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, edited, courses)
        assertEquals("第一节相关课必须全部报变化", 2, preview.changedCourses.size)
        val names = preview.changedCourses.map { it.courseName }.sorted()
        assertEquals(listOf("英语", "高数"), names)
        val gaoshu = preview.changedCourses.first { it.courseName == "高数" }
        assertEquals("08:00-08:45", gaoshu.oldTime)
        assertEquals("08:00-09:20", gaoshu.newTime)
        assertEquals(1, preview.unchangedCount)
    }

    @Test
    fun large_batch_first_period_change_not_swallowed() {
        val edited = oldJson.replace("08:45", "09:20")
        val courses = (1..40).map { course("课$it", startNode = 1, step = 2) } +
            listOf(course("体育", startNode = 3, step = 2))
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, edited, courses)
        assertEquals("40 门早八连堂课必须全部报变化", 40, preview.changedCourses.size)
        assertEquals(1, preview.unchangedCount)
    }

    @Test
    fun week_type_does_not_block_time_interpretation() {
        val edited = oldJson.replace("08:45", "09:20")
        val base = course("大物", startNode = 1, step = 2)
        val variants = listOf(0, 1, 2, 3).map { t -> base.copy(type = t) }
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, edited, variants)
        assertEquals("四种周次类型的早八课全部要报变化", 4, preview.changedCourses.size)
    }

    @Test
    fun roundtrip_through_buildTimeJsonFromRows_preserves_change_detection() {
        val editedRows = TimeTableUtils.parseTimeSlotRows(oldJson).map {
            if (it.node == 1) it.copy(end = "09:20") else it
        }
        val editedJson = TimeTableUtils.buildTimeJsonFromRows(editedRows)
        val courses = listOf(course("高数", startNode = 1, step = 2))
        val preview = TimeTableUtils.previewPeriodTableChange(oldJson, editedJson, courses)
        assertEquals(1, preview.changedCourses.size)
        assertEquals("08:00-09:40", preview.changedCourses.first().newTime)
        assertEquals("变化节次必须精确指向第 1 节", listOf(1), preview.changedCourses.first().changedNodes)
    }
}
