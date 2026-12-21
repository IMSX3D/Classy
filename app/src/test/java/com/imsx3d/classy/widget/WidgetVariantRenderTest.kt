package com.imsx3d.classy.widget

import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WidgetVariantRenderTest {

    private val data = WidgetData(
        date = LocalDate.of(2026, 9, 1),
        courses = listOf(
            testCourse(name = "高等数学", startNode = 1),
            testCourse(name = "大学英语", startNode = 3),
            testCourse(name = "数据结构", startNode = 5)
        ),
        timeJson = TimeTableUtils.DEFAULT_TIME_JSON,
        hasTable = true
    )

    private val resNames = mapOf(
        R.string.widget_create_schedule to "widget_create_schedule",
        R.string.semester_not_started to "semester_not_started",
        R.string.semester_ended to "semester_ended",
        R.string.today_no_course to "today_no_course",
        R.string.no_course to "no_course"
    )

    private fun resolve(resId: Int): String = resNames.getValue(resId)

    @Test
    fun `compact texts keep all courses`() {
        val texts = WidgetBitmapRenderers.todayCompactTexts(::resolve, data)
        assertEquals(listOf("高等数学", "大学英语", "数据结构"), texts)
    }

    @Test
    fun `compact texts cover no-table out-of-semester and empty states`() {
        val noTable = data.copy(hasTable = false)
        assertEquals(
            listOf("widget_create_schedule"),
            WidgetBitmapRenderers.todayCompactTexts(::resolve, noTable)
        )

        val beforeStart = data.copy(semesterStatus = DateUtils.SemesterStatus.BEFORE_START)
        assertEquals(
            listOf("semester_not_started"),
            WidgetBitmapRenderers.todayCompactTexts(::resolve, beforeStart)
        )

        val afterEnd = data.copy(semesterStatus = DateUtils.SemesterStatus.AFTER_END)
        assertEquals(
            listOf("semester_ended"),
            WidgetBitmapRenderers.todayCompactTexts(::resolve, afterEnd)
        )

        val empty = data.copy(courses = emptyList())
        assertEquals(
            listOf("today_no_course"),
            WidgetBitmapRenderers.todayCompactTexts(::resolve, empty)
        )
    }

    private val twoDayData = TwoDayData(
        days = listOf(
            DayData(
                date = LocalDate.of(2026, 9, 1),
                dayOfWeek = 2,
                courses = listOf(
                    testCourse(name = "高等数学", startNode = 1),
                    testCourse(name = "大学英语", startNode = 3)
                ),
                timeJson = TimeTableUtils.DEFAULT_TIME_JSON
            ),
            DayData(
                date = LocalDate.of(2026, 9, 2),
                dayOfWeek = 3,
                courses = listOf(testCourse(name = "数据结构", startNode = 5)),
                timeJson = TimeTableUtils.DEFAULT_TIME_JSON
            )
        ),
        hasTable = true
    )

    @Test
    fun `twoDay compact texts keep all courses across both days`() {
        val texts = WidgetBitmapRenderers.twoDayCompactTexts(::resolve, twoDayData)
        assertEquals(listOf("高等数学", "大学英语", "数据结构"), texts)
    }

    @Test
    fun `twoDay compact texts cover no-table out-of-semester and empty states`() {
        val noTable = twoDayData.copy(hasTable = false)
        assertEquals(
            listOf("widget_create_schedule"),
            WidgetBitmapRenderers.twoDayCompactTexts(::resolve, noTable)
        )

        val beforeStart = twoDayData.copy(semesterStatus = DateUtils.SemesterStatus.BEFORE_START)
        assertEquals(
            listOf("semester_not_started"),
            WidgetBitmapRenderers.twoDayCompactTexts(::resolve, beforeStart)
        )

        val afterEnd = twoDayData.copy(semesterStatus = DateUtils.SemesterStatus.AFTER_END)
        assertEquals(
            listOf("semester_ended"),
            WidgetBitmapRenderers.twoDayCompactTexts(::resolve, afterEnd)
        )

        val empty = twoDayData.copy(days = twoDayData.days.map { it.copy(courses = emptyList()) })
        assertEquals(
            listOf("no_course"),
            WidgetBitmapRenderers.twoDayCompactTexts(::resolve, empty)
        )
    }

    private fun weekDataAllDays(): WeekData = WeekData(
        days = (1..7).map { dow ->
            DayData(
                date = LocalDate.of(2026, 8, 31).plusDays(dow.toLong() - 1),
                dayOfWeek = dow,
                courses = listOf(testCourse(name = "day$dow 课", startNode = 1)),
                timeJson = TimeTableUtils.DEFAULT_TIME_JSON
            )
        },
        hasTable = true
    )

    private fun weekDataOnlyThursday(): WeekData = WeekData(
        days = (1..7).map { dow ->
            DayData(
                date = LocalDate.of(2026, 8, 31).plusDays(dow.toLong() - 1),
                dayOfWeek = dow,
                courses = if (dow == 4) listOf(testCourse(name = "周四课", startNode = 1)) else emptyList(),
                timeJson = TimeTableUtils.DEFAULT_TIME_JSON
            )
        },
        hasTable = true
    )

    @Test
    fun `weekView compact columns center on today`() {
        assertEquals(
            listOf(2, 3, 4),
            WidgetBitmapRenderers.weekViewCompactColumns(weekDataAllDays(), todayDow = 3, maxColumns = 3)
        )
    }

    @Test
    fun `weekView compact columns skip empty days`() {
        assertEquals(
            listOf(3, 4),
            WidgetBitmapRenderers.weekViewCompactColumns(weekDataOnlyThursday(), todayDow = 3, maxColumns = 3)
        )
    }

    @Test
    fun `weekView compact columns include today even if empty`() {
        val cols = WidgetBitmapRenderers.weekViewCompactColumns(weekDataOnlyThursday(), todayDow = 3, maxColumns = 3)
        assertTrue("today(3) must appear in $cols", 3 in cols)
        assertTrue("thursday(4) must appear in $cols", 4 in cols)
    }

    @Test
    fun `compact window today first is today plus two`() {
        val wed = LocalDate.of(2026, 9, 2)
        assertEquals(
            listOf(wed, wed.plusDays(1), wed.plusDays(2)),
            WidgetBitmapRenderers.compactWindowDates(wed, todayFirst = true)
        )
    }

    @Test
    fun `compact window today first sunday rolls into next week`() {
        val sun = LocalDate.of(2026, 9, 6)
        assertEquals(
            listOf(sun, sun.plusDays(1), sun.plusDays(2)),
            WidgetBitmapRenderers.compactWindowDates(sun, todayFirst = true)
        )
    }

    @Test
    fun `compact window today second monday includes last sunday`() {
        val mon = LocalDate.of(2026, 8, 31)
        assertEquals(
            listOf(mon.minusDays(1), mon, mon.plusDays(1)),
            WidgetBitmapRenderers.compactWindowDates(mon, todayFirst = false)
        )
    }

    @Test
    fun `compact shown days prefers window in date order across weeks`() {
        val mon = LocalDate.of(2026, 8, 31)
        val win = listOf(
            DayData(mon.minusDays(1), 7, listOf(testCourse(name = "上周日课", startNode = 1)), TimeTableUtils.DEFAULT_TIME_JSON),
            DayData(mon, 1, listOf(testCourse(name = "周一课", startNode = 1)), TimeTableUtils.DEFAULT_TIME_JSON),
            DayData(mon.plusDays(1), 2, listOf(testCourse(name = "下周二课", startNode = 1)), TimeTableUtils.DEFAULT_TIME_JSON),
        )
        val data = weekDataAllDays().copy(compactWindow = win)
        val shown = WidgetBitmapRenderers.compactShownDays(data, visibleDays = (1..7).toSet(), todayDow = 1)
        assertEquals(listOf(mon.minusDays(1), mon, mon.plusDays(1)), shown.map { it.date })
    }

    @Test
    fun `compact shown days window respects visibleDays and defends empty filter`() {
        val mon = LocalDate.of(2026, 8, 31)
        val win = listOf(
            DayData(mon.minusDays(1), 7, emptyList(), TimeTableUtils.DEFAULT_TIME_JSON),
            DayData(mon, 1, emptyList(), TimeTableUtils.DEFAULT_TIME_JSON),
            DayData(mon.plusDays(1), 2, emptyList(), TimeTableUtils.DEFAULT_TIME_JSON),
        )
        val data = weekDataAllDays().copy(compactWindow = win)
        assertEquals(
            listOf(mon, mon.plusDays(1)),
            WidgetBitmapRenderers.compactShownDays(data, visibleDays = setOf(1, 2), todayDow = 1).map { it.date }
        )
        assertEquals(3, WidgetBitmapRenderers.compactShownDays(data, visibleDays = setOf(5), todayDow = 1).size)
    }

    @Test
    fun `compact shown days falls back to legacy columns without window`() {
        val shown = WidgetBitmapRenderers.compactShownDays(weekDataAllDays(), visibleDays = (1..7).toSet(), todayDow = 3)
        assertEquals(listOf(2, 3, 4), shown.map { it.dayOfWeek })
    }

    private fun fullWeekWithCourses(): WeekData {
        val timeJson = TimeTableUtils.DEFAULT_TIME_JSON
        return WeekData(
            days = (1..7).map { dow ->
                DayData(
                    date = LocalDate.of(2026, 8, 31).plusDays(dow.toLong() - 1),
                    dayOfWeek = dow,
                    courses = listOf(testCourse(name = "周$dow 课", startNode = 1)),
                    timeJson = timeJson
                )
            },
            hasTable = true
        )
    }

    @Test
    fun `weekGrid minimum maps today day to WidgetData`() {
        val wd = fullWeekWithCourses()
        val today = LocalDate.of(2026, 9, 2)
        val mapped = WidgetBitmapRenderers.weekGridMinimumTodayData(wd, today)
        assertEquals(today, mapped.date)
        assertEquals(listOf("周3 课"), mapped.courses.map { it.courseName })
        assertEquals(wd.days[2].timeJson, mapped.timeJson)
        assertTrue(mapped.hasTable)
        assertEquals(wd.themeKey, mapped.themeKey)
        assertEquals(wd.isDark, mapped.isDark)
        assertEquals(wd.semesterStatus, mapped.semesterStatus)
    }

    @Test
    fun `weekGrid minimum maps missing today to empty courses not no-table`() {
        val emptyDays = fullWeekWithCourses().copy(
            days = fullWeekWithCourses().days.map { it.copy(courses = emptyList()) }
        )
        val mapped = WidgetBitmapRenderers.weekGridMinimumTodayData(emptyDays, LocalDate.of(2026, 9, 2))
        assertTrue(mapped.hasTable)
        assertTrue(mapped.courses.isEmpty())
    }

    @Test
    fun `weekGrid minimum no-table passes through`() {
        val noTable = fullWeekWithCourses().copy(hasTable = false)
        val mapped = WidgetBitmapRenderers.weekGridMinimumTodayData(noTable, LocalDate.of(2026, 9, 2))
        assertFalse(mapped.hasTable)
    }


    @Test
    fun `courseMetaLines single line fits time and location`() {
        val lines = WidgetBitmapRenderers.courseMetaLines(
            measure = { _ -> 10f },
            maxWidth = 100f,
            timeStr = "3-4节",
            room = "教3-101"
        )
        assertEquals(listOf("3-4节 · 教3-101"), lines)
    }

    @Test
    fun `courseMetaLines overflow keeps single line with both halves ellipsized`() {
        val lines = WidgetBitmapRenderers.courseMetaLines(
            measure = { t -> t.length * 10f },
            maxWidth = 100f,
            timeStr = "3-4节",
            room = "教3-101"
        )
        assertEquals(listOf("3-… · 教3…"), lines)
    }

    @Test
    fun `courseMetaLines extreme overflow still returns exactly one line`() {
        val lines = WidgetBitmapRenderers.courseMetaLines(
            measure = { t -> t.length * 10f },
            maxWidth = 10f,
            timeStr = "3-4节",
            room = "教3-101"
        )
        assertEquals(1, lines.size)
    }

    @Test
    fun `courseMetaLines no room returns time only`() {
        val lines = WidgetBitmapRenderers.courseMetaLines(
            measure = { _ -> 10f },
            maxWidth = 100f,
            timeStr = "3-4节",
            room = ""
        )
        assertEquals(listOf("3-4节"), lines)
    }

    @Test
    fun `courseMetaLines no time returns room only`() {
        val lines = WidgetBitmapRenderers.courseMetaLines(
            measure = { _ -> 10f },
            maxWidth = 100f,
            timeStr = "",
            room = "教3-101"
        )
        assertEquals(listOf("教3-101"), lines)
    }

    @Test
    fun `courseMetaLines both blank returns empty`() {
        val lines = WidgetBitmapRenderers.courseMetaLines(
            measure = { _ -> 10f },
            maxWidth = 100f,
            timeStr = "",
            room = "  "
        )
        assertTrue(lines.isEmpty())
    }
}

private fun testCourse(name: String, startNode: Int): CourseEntity = CourseEntity(
    id = 0L,
    groupId = "grp-widget-test",
    tableId = 1L,
    courseName = name,
    day = 2,
    startNode = startNode,
    step = 2,
    startWeek = 1,
    endWeek = 16,
    color = "#FF6750A4"
)
