package com.imsx3d.classy.data.parser

import org.junit.Assert.*
import org.junit.Test

class IcsWakeUpImportTest {

    private val ics = """
        BEGIN:VCALENDAR
        VERSION:2.0
        PRODID:-//YZune//WakeUpSchedule//EN
        BEGIN:VEVENT
        SUMMARY:算法设计与分析（理论）
        DTSTART;TZID=Asia/Shanghai:20260831T082000
        DTEND;TZID=Asia/Shanghai:20260931T100000
        RRULE:FREQ=WEEKLY;UNTIL=20261122T160000Z;INTERVAL=1
        LOCATION:三教337 王锐
        DESCRIPTION:第1 - 2节\n三教337\n王锐
        END:VEVENT
        BEGIN:VEVENT
        SUMMARY:毛泽东思想和中国特色社会主义理论体系概论（理论）
        DTSTART;TZID=Asia/Shanghai:20260910T132000
        DTEND;TZID=Asia/Shanghai:20260910T150000
        RRULE:FREQ=WEEKLY;UNTIL=20260916T160000Z;INTERVAL=1
        LOCATION:二教B121 赵丽娜
        DESCRIPTION:第5 - 6节\n二教B121\n赵丽娜
        END:VEVENT
        BEGIN:VEVENT
        SUMMARY:毛泽东思想和中国特色社会主义理论体系概论（理论）
        DTSTART;TZID=Asia/Shanghai:20260924T132000
        DTEND;TZID=Asia/Shanghai:20260924T150000
        RRULE:FREQ=WEEKLY;UNTIL=20260930T160000Z;INTERVAL=1
        LOCATION:二教B121 赵丽娜
        DESCRIPTION:第5 - 6节\n二教B121\n赵丽娜
        END:VEVENT
        BEGIN:VEVENT
        SUMMARY:毛泽东思想和中国特色社会主义理论体系概论（理论）
        DTSTART;TZID=Asia/Shanghai:20261008T132000
        DTEND;TZID=Asia/Shanghai:20261008T150000
        RRULE:FREQ=WEEKLY;UNTIL=20261014T160000Z;INTERVAL=1
        LOCATION:二教B121 赵丽娜
        DESCRIPTION:第5 - 6节\n二教B121\n赵丽娜
        END:VEVENT
        BEGIN:VEVENT
        SUMMARY:毛泽东思想和中国特色社会主义理论体系概论（理论）
        DTSTART;TZID=Asia/Shanghai:20261022T132000
        DTEND;TZID=Asia/Shanghai:20261022T150000
        RRULE:FREQ=WEEKLY;UNTIL=20261028T160000Z;INTERVAL=1
        LOCATION:二教B121 赵丽娜
        DESCRIPTION:第5 - 6节\n二教B121\n赵丽娜
        END:VEVENT
        BEGIN:VEVENT
        SUMMARY:创业基础（理论）
        DTSTART;TZID=Asia/Shanghai:20260908T180000
        DTEND;TZID=Asia/Shanghai:20260908T193000
        RRULE:FREQ=WEEKLY;UNTIL=20260914T160000Z;INTERVAL=1
        LOCATION:二教B203 李力
        DESCRIPTION:第9 - 10节\n二教B203\n李力
        END:VEVENT
        BEGIN:VEVENT
        SUMMARY:创业基础（理论）
        DTSTART;TZID=Asia/Shanghai:20261013T180000
        DTEND;TZID=Asia/Shanghai:20261013T193000
        RRULE:FREQ=WEEKLY;UNTIL=20261019T160000Z;INTERVAL=1
        LOCATION:二教B203 李力
        DESCRIPTION:第9 - 10节\n二教B203\n李力
        END:VEVENT
        BEGIN:VEVENT
        SUMMARY:Linux操作系统课程实训（环节）
        DTSTART;TZID=Asia/Shanghai:20261221T082000
        DTEND;TZID=Asia/Shanghai:20261221T120000
        RRULE:FREQ=WEEKLY;UNTIL=20261227T160000Z;INTERVAL=1
        LOCATION:三教337 辛钢
        DESCRIPTION:第1 - 4节\n三教337\n辛钢
        END:VEVENT
        END:VCALENDAR
    """.trimIndent()

    @Test
    fun wakeUpIcs_parsesWeeksNodesTeacherAnchor() {
        val result = ScheduleParser.parse(ics, defaultTableId = 999L)
        assertTrue("Parse should succeed, got: ${result.exceptionOrNull()}", result.isSuccess)
        val parsed = result.getOrThrow()

        assertEquals("2026-08-31", parsed.startDate)

        assertEquals(5, parsed.courses.size)

        val algo = parsed.courses.first { it.courseName.startsWith("算法设计") }
        assertEquals("王锐", algo.teacher)
        assertEquals("三教337", algo.room)
        assertEquals(1, algo.day)
        assertEquals(1, algo.startNode)
        assertEquals(2, algo.step)
        assertEquals(1, algo.startWeek)
        assertEquals(12, algo.endWeek)
        assertEquals(0, algo.type)

        val mao = parsed.courses.first { it.courseName.startsWith("毛泽东") }
        assertEquals(2, mao.startWeek)
        assertEquals(8, mao.endWeek)
        assertEquals(2, mao.type)
        assertEquals(4, mao.day)
        assertEquals(5, mao.startNode)
        assertEquals(2, mao.step)

        val chuangs = parsed.courses.filter { it.courseName.startsWith("创业") }
        assertEquals(2, chuangs.size)
        assertEquals(setOf(2, 7), chuangs.map { it.startWeek }.toSet())
        chuangs.forEach { assertEquals(0, it.type); assertEquals(2, it.day); assertEquals(9, it.startNode); assertEquals(2, it.step) }

        val practice = parsed.courses.first { it.courseName.startsWith("Linux") }
        assertEquals(17, practice.startWeek)
        assertEquals(17, practice.endWeek)
        assertEquals(1, practice.startNode)
        assertEquals(4, practice.step)
    }

    @Test
    fun wakeUpIcs_roomAlternatingCourse_notFakeBiweekly() {
        val ics = """
            BEGIN:VCALENDAR
            VERSION:2.0
            PRODID:-//YZune//WakeUpSchedule//EN
            BEGIN:VEVENT
            SUMMARY:管理心理学★
            DTSTART;TZID=Asia/Shanghai:20240507T190000
            DTEND;TZID=Asia/Shanghai:20240507T203500
            RRULE:FREQ=WEEKLY;UNTIL=20240507T160000Z;INTERVAL=1
            LOCATION:博1-A102 段鑫星
            DESCRIPTION:第9 - 10节\n博1-A102\n段鑫星
            END:VEVENT
            BEGIN:VEVENT
            SUMMARY:管理心理学★
            DTSTART;TZID=Asia/Shanghai:20240514T190000
            DTEND;TZID=Asia/Shanghai:20240514T203500
            RRULE:FREQ=WEEKLY;UNTIL=20240514T160000Z;INTERVAL=1
            LOCATION:博5-BC区线上教室 段鑫星
            DESCRIPTION:第9 - 10节\n博5-BC区线上教室\n段鑫星
            END:VEVENT
            BEGIN:VEVENT
            SUMMARY:管理心理学★
            DTSTART;TZID=Asia/Shanghai:20240521T190000
            DTEND;TZID=Asia/Shanghai:20240521T203500
            RRULE:FREQ=WEEKLY;UNTIL=20240521T160000Z;INTERVAL=1
            LOCATION:博1-A102 段鑫星
            DESCRIPTION:第9 - 10节\n博1-A102\n段鑫星
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val parsed = ScheduleParser.parse(ics, defaultTableId = 999L).getOrThrow()
        assertEquals(1, parsed.courses.size)
        val c = parsed.courses[0]
        assertEquals(0, c.type)
        assertEquals(1, c.startWeek)
        assertEquals(3, c.endWeek)
        assertEquals(2, c.day)
        assertEquals(9, c.startNode)
        assertEquals(2, c.step)
        assertEquals("段鑫星", c.teacher)
        assertEquals("博1-A102", c.room)
    }

    @Test
    fun wakeUpIcs_trueBiweekly_stillDetected() {
        val sb = StringBuilder("BEGIN:VCALENDAR\nVERSION:2.0\nPRODID:-//YZune//WakeUpSchedule//EN\n")
        for (w in listOf(2, 4, 6, 8)) {
            val date = java.time.LocalDate.of(2026, 8, 31).plusWeeks((w - 1).toLong()).plusDays(1)
            val d = date.toString().replace("-", "")
            sb.append("""
                BEGIN:VEVENT
                SUMMARY:真双周课
                DTSTART;TZID=Asia/Shanghai:${d}T102000
                DTEND;TZID=Asia/Shanghai:${d}T120000
                RRULE:FREQ=WEEKLY;UNTIL=${d}T160000Z;INTERVAL=1
                LOCATION:A101 李老师
                DESCRIPTION:第5 - 6节\nA101\n李老师
                END:VEVENT
            """.trimIndent() + "\n")
        }
        sb.append("END:VCALENDAR")
        val parsed = ScheduleParser.parse(sb.toString(), defaultTableId = 999L).getOrThrow()
        assertEquals(1, parsed.courses.size)
        val c = parsed.courses[0]
        assertEquals(1, c.startWeek)
        assertEquals(7, c.endWeek)
        assertEquals(1, c.type)
        assertEquals("A101", c.room)
    }

    @Test
    fun sleepyIcs_roundTripStillWorks() {
        val table = com.imsx3d.classy.data.entity.TimeTableEntity(
            id = 1, name = "T", startDate = "2026-02-23", maxWeek = 18, nodesPerDay = 13,
            timeJson = """[{"node":1,"start":"08:00","end":"08:45"},{"node":2,"start":"08:50","end":"09:35"},{"node":3,"start":"10:00","end":"10:45"}]""",
            color = "#FF6750A4", isDefault = true
        )
        val courses = listOf(
            com.imsx3d.classy.data.entity.CourseEntity(
                id = 0, groupId = "", tableId = 1, courseName = "高数", teacher = "张三", room = "A101",
                day = 2, startNode = 1, step = 2, startWeek = 1, endWeek = 16, type = 0, color = "#FF6750A4"
            )
        )
        val exported = ScheduleExporter.exportIcs(table, courses)
        val parsed = ScheduleParser.parse(exported, defaultTableId = 999L).getOrThrow()
        assertEquals(1, parsed.courses.size)
        val c = parsed.courses[0]
        assertEquals("高数", c.courseName)
        assertEquals("张三", c.teacher)
        assertEquals("A101", c.room)
        assertEquals(2, c.day)
        assertEquals(1, c.startNode)
        assertEquals(2, c.step)
        assertEquals(1, c.startWeek)
        assertEquals(16, c.endWeek)
        assertEquals(0, c.type)
        assertEquals("2026-02-23", parsed.startDate)
    }

    @Test
    fun wakeUpIcs_harvestsTimeTableFromEvents() {
        val parsed = ScheduleParser.parse(ics, defaultTableId = 999L).getOrThrow()

        val timeJson = parsed.timeJson
        assertTrue("timeJson should be harvested", timeJson.isNotBlank())
        val nodes = org.json.JSONArray(timeJson).let { arr ->
            (0 until arr.length()).associate { i ->
                val o = arr.getJSONObject(i)
                o.getInt("node") to (o.getString("start") to o.getString("end"))
            }
        }
        assertEquals("08:20", nodes[1]?.first)
        assertEquals("12:00", nodes[4]?.second)
        assertEquals("13:20", nodes[5]?.first)
        assertEquals("15:00", nodes[6]?.second)
        assertEquals("18:00", nodes[9]?.first)
        assertEquals("19:30", nodes[10]?.second)
        assertEquals(10, parsed.nodesPerDay)
    }

    @Test
    fun wakeUpIcs_noTimeHarvestWhenSparse() {
        val sparse = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            SUMMARY:裸课
            DTSTART;TZID=Asia/Shanghai:20260831T082000
            RRULE:FREQ=WEEKLY;INTERVAL=1
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()
        val parsed = ScheduleParser.parse(sparse, defaultTableId = 999L).getOrThrow()
        assertTrue(parsed.timeJson.isBlank())
    }
}
