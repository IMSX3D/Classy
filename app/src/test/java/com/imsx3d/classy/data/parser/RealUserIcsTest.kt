package com.imsx3d.classy.data.parser
import org.junit.Test
import org.junit.Assert.*

/**
 * 合成的 WakeUp ICS，用于验证节次、单双周和散周。
 * DTSTART 的首周作为周次基准。
 * DESCRIPTION 保留 WakeUp 的节次、地点和教师字段结构。
 * 不同事件按课程与节次合并。
 */
class RealUserIcsTest {

    private fun vevent(summary: String, dt: String, until: String, interval: Int, loc: String, desc: String) = """
BEGIN:VEVENT
DTSTAMP:20260101T000000Z
SUMMARY:$summary
DTSTART;TZID=Asia/Shanghai:${dt}T082000
DTEND;TZID=Asia/Shanghai:${dt}T100000
RRULE:FREQ=WEEKLY;UNTIL=${until}T160000Z;INTERVAL=$interval
LOCATION:$loc
DESCRIPTION:$desc
END:VEVENT
    """.trimIndent()

    private val ics = """
BEGIN:VCALENDAR
VERSION:2.0
PRODID:-//YZune//WakeUpSchedule//EN
""" + vevent("样例基础课", "20260831", "20261122", 1, "样板楼 01 示例教师 1", "第1 - 2节\\n样板楼 01\\n示例教师 1") + "\n" +
vevent("样例双周课", "20260910", "20260916", 1, "样板楼 02 示例教师 2", "第5 - 6节\\n样板楼 02\\n示例教师 2") + "\n" +
vevent("样例双周课", "20260924", "20260930", 1, "样板楼 02 示例教师 2", "第5 - 6节\\n样板楼 02\\n示例教师 2") + "\n" +
vevent("样例专题课", "20260908", "20260914", 1, "样板楼 03 示例教师 3", "第9 - 10节\\n样板楼 03\\n示例教师 3") + "\n" +
vevent("样例专题课", "20261013", "20261019", 1, "样板楼 03 示例教师 3", "第9 - 10节\\n样板楼 03\\n示例教师 3") + "\n" +
vevent("样例专题课", "20261110", "20261116", 1, "样板楼 03 示例教师 3", "第9 - 10节\\n样板楼 03\\n示例教师 3") + "\n" +
vevent("样例间隔课", "20260911", "20260917", 2, "样板楼 04 示例教师 4", "第1 - 2节\\n样板楼 04\\n示例教师 4") + "\n" +
vevent("样例实训课", "20261221", "20261227", 1, "样板楼 05 示例教师 5", "第1 - 4节\\n样板楼 05\\n示例教师 5") + """
END:VCALENDAR
    """.trimIndent()

    @Test fun importSyntheticIcs() {
        val r = ScheduleParser.parse(ics, 7L)
        assertTrue("失败: ${r.exceptionOrNull()}", r.isSuccess)
        val pr = r.getOrThrow()
        assertTrue("courses=${pr.courses.size}", pr.courses.isNotEmpty())
        assertEquals("2026-08-31", pr.startDate)  // 学期首收割 = 最早 DTSTART
    }

    @Test fun biweekly_twoSpacedEvents_collapsedToType2() {
        // 周四第 2、4 周的两次独立事件合并为双周段。
        val pr = ScheduleParser.parse(ics, 7L).getOrThrow()
        val mg = pr.courses.filter { it.courseName.contains("样例双周课") }
        assertTrue(mg.isNotEmpty())
        val m = mg.single()
        assertEquals(2, m.type)
        assertEquals(2, m.startWeek)
        assertEquals(4, m.endWeek)
    }

    @Test fun scatteredIsolatedWeeks_perSegment() {
        // 第 2、7、11 周的三个事件各自成段。
        val pr = ScheduleParser.parse(ics, 7L).getOrThrow()
        val cy = pr.courses.filter { it.courseName.contains("样例专题课") }.sortedBy { it.startWeek }
        assertEquals(3, cy.size)
        assertEquals(listOf(2, 7, 11), cy.map { it.startWeek })
        assertTrue(cy.all { it.startWeek == it.endWeek })
    }

    @Test fun interval2SingleEvent_documentedLimitation() {
        // 单条 INTERVAL=2 事件通过单段分支导入。
        // 每次出现分别导出的事件可通过间隔推断单双周。
        // 这里验证单条事件的起始周。
        val pr = ScheduleParser.parse(ics, 7L).getOrThrow()
        val xd = pr.courses.filter { it.courseName.contains("样例间隔课") && it.day == 5 }
        val x = xd.single()
        assertEquals(2, x.startWeek)  // 起周正确; type 见注释
    }

    @Test fun singleWeekPracticum() {
        // 第 17 周独立开课，占第 1 至 4 节。
        val pr = ScheduleParser.parse(ics, 7L).getOrThrow()
        val sx = pr.courses.filter { it.courseName.contains("样例实训课") }
        assertTrue(sx.isNotEmpty())
        val s = sx.single()
        assertEquals(17, s.startWeek)
        assertEquals(17, s.endWeek)
        assertEquals(1, s.startNode)
        assertEquals(4, s.step)
    }
}
