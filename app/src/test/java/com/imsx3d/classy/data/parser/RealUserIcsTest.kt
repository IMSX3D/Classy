package com.imsx3d.classy.data.parser
import org.junit.Test
import org.junit.Assert.*

class RealUserIcsTest {

    private fun vevent(summary: String, dt: String, until: String, interval: Int, loc: String, desc: String) = """
BEGIN:VEVENT
DTSTAMP:20260824T110751Z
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
""" + vevent("算法设计与分析（理论）", "20260831", "20261122", 1, "三教337 王锐", "第1 - 2节\\n三教337\\n王锐") + "\n" +
vevent("毛泽东思想和中国特色社会主义理论体系概论（理论）", "20260910", "20260916", 1, "二教B121 赵丽娜", "第5 - 6节\\n二教B121\\n赵丽娜") + "\n" +
vevent("毛泽东思想和中国特色社会主义理论体系概论（理论）", "20260924", "20260930", 1, "二教B121 赵丽娜", "第5 - 6节\\n二教B121\\n赵丽娜") + "\n" +
vevent("创业基础（理论）", "20260908", "20260914", 1, "二教B203 李力", "第9 - 10节\\n二教B203\\n李力") + "\n" +
vevent("创业基础（理论）", "20261013", "20261019", 1, "二教B203 李力", "第9 - 10节\\n二教B203\\n李力") + "\n" +
vevent("创业基础（理论）", "20261110", "20261116", 1, "二教B203 李力", "第9 - 10节\\n二教B203\\n李力") + "\n" +
vevent("线性代数A3（理论）", "20260911", "20260917", 2, "二教B203 张艳妮", "第1 - 2节\\n二教B203\\n张艳妮") + "\n" +
vevent("Linux操作系统课程实训（环节）", "20261221", "20261227", 1, "三教337 辛钢", "第1 - 4节\\n三教337\\n辛钢") + """
END:VCALENDAR
    """.trimIndent()

    @Test fun importRealIcs() {
        val r = ScheduleParser.parse(ics, 7L)
        assertTrue("失败: ${r.exceptionOrNull()}", r.isSuccess)
        val pr = r.getOrThrow()
        assertTrue("courses=${pr.courses.size}", pr.courses.isNotEmpty())
        assertEquals("2026-08-31", pr.startDate)
    }

    @Test fun biweekly_twoSpacedEvents_collapsedToType2() {
        val pr = ScheduleParser.parse(ics, 7L).getOrThrow()
        val mg = pr.courses.filter { it.courseName.contains("毛泽东") }
        assertTrue(mg.isNotEmpty())
        val m = mg.single()
        assertEquals(2, m.type)
        assertEquals(2, m.startWeek)
        assertEquals(4, m.endWeek)
    }

    @Test fun scatteredIsolatedWeeks_perSegment() {
        val pr = ScheduleParser.parse(ics, 7L).getOrThrow()
        val cy = pr.courses.filter { it.courseName.contains("创业基础") }.sortedBy { it.startWeek }
        assertEquals(3, cy.size)
        assertEquals(listOf(2, 7, 11), cy.map { it.startWeek })
        assertTrue(cy.all { it.startWeek == it.endWeek })
    }

    @Test fun interval2SingleEvent_documentedLimitation() {
        val pr = ScheduleParser.parse(ics, 7L).getOrThrow()
        val xd = pr.courses.filter { it.courseName.contains("线性代数") && it.day == 5 }
        val x = xd.single()
        assertEquals(2, x.startWeek)
    }

    @Test fun singleWeekPracticum() {
        val pr = ScheduleParser.parse(ics, 7L).getOrThrow()
        val sx = pr.courses.filter { it.courseName.contains("实训") }
        assertTrue(sx.isNotEmpty())
        val s = sx.single()
        assertEquals(17, s.startWeek)
        assertEquals(17, s.endWeek)
        assertEquals(1, s.startNode)
        assertEquals(4, s.step)
    }
}
