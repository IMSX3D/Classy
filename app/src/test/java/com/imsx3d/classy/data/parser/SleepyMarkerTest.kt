package com.imsx3d.classy.data.parser

import org.junit.Assert.*
import org.junit.Test

class SleepyMarkerTest {

    private val courses = """
        高等数学	张三	A101	1	1-2	1-16	0
        大学英语	李四	B202	3	3-4	1-16	1
    """.trimIndent()

    @Test
    fun aiChatterOutsideMarkers_isDropped() {
        val text = """
            好的，我已经看了你的课表截图，下面是转换结果：
            <<<SLEEPY-BEGIN>>>
            $courses
            <<<SLEEPY-END>>>
            希望对你有帮助！如果还需要调整格式，随时告诉我～
        """.trimIndent()
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
        assertEquals("高等数学", r.courses[0].courseName)
        assertEquals(1, r.courses[0].day)
        assertEquals(2, r.courses[0].step)
        assertEquals("大学英语", r.courses[1].courseName)
    }

    @Test
    fun missingEndMarker_stillParses() {
        val text = "转换如下：\n<<<SLEEPY-BEGIN>>>\n$courses"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
    }

    @Test
    fun missingBeginMarker_stillParses() {
        val text = "$courses\n<<<SLEEPY-END>>>\n祝使用愉快！"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
    }

    @Test
    fun noMarkers_handwrittenTextUnaffected() {
        val r = ScheduleParser.parse(courses, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
    }

    @Test
    fun markersInsideCodeFence_alsoWork() {
        val text = "结果：\n```\n<<<SLEEPY-BEGIN>>>\n$courses\n<<<SLEEPY-END>>>\n```"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
    }


    @Test
    fun sloppyMarker_missingDashes_stillExtracted() {
        val text = "转换结果：\n{{SLEEPY BEGIN}}\n$courses\n<<sleepy-end>>\n祝好！"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
    }

    @Test
    fun markdownTable_output_parsed() {
        val text = """
            好的，转换结果：
            <<<SLEEPY-BEGIN>>>
            | 课程 | 老师 | 教室 | 星期 | 节次 | 周次 | 类型 |
            |---|---|---|---|---|---|---|
            | 高等数学 | 张三 | A101 | 1 | 1-2 | 1-16 | 0 |
            | 大学英语 | 李四 | B202 | 3 | 3-4 | 1-16 | 1 |
            <<<SLEEPY-END>>>
        """.trimIndent()
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        val named = r.courses.map { it.courseName }
        assertTrue("高等数学" in named && "大学英语" in named)
        assertTrue(r.droppedLines.isNotEmpty())
    }

    @Test
    fun chineseWeekday_accepted() {
        val text = "<<<SLEEPY-BEGIN>>>\n高等数学\t张三\tA101\t周一\t1-2\t1-16\t0\n<<<SLEEPY-END>>>"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(1, r.courses.size)
        assertEquals(1, r.courses[0].day)
    }

    @Test
    fun fullWidthDigits_normalized() {
        val text = "<<<SLEEPY-BEGIN>>>\n高等数学\t张三\tＡ１０１\t１\t１－２\t１－１６\t０\n<<<SLEEPY-END>>>"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(1, r.courses.size)
        assertEquals(1, r.courses[0].day)
        assertEquals(1, r.courses[0].startNode)
        assertEquals(2, r.courses[0].step)
        assertEquals(16, r.courses[0].endWeek)
    }

    @Test
    fun reversedRanges_sorted() {
        val text = "<<<SLEEPY-BEGIN>>>\n高等数学\t张三\tA101\t1\t2-1\t16-1\t0\n<<<SLEEPY-END>>>"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(1, r.courses[0].startNode)
        assertEquals(2, r.courses[0].step)
        assertEquals(1, r.courses[0].startWeek)
        assertEquals(16, r.courses[0].endWeek)
    }

    @Test
    fun outOfRangeDay_clamped() {
        val text = "<<<SLEEPY-BEGIN>>>\n高等数学\t张三\tA101\t0\t1-2\t1-16\t0\n大学英语\t李四\tB202\t8\t3-4\t1-16\t0\n<<<SLEEPY-END>>>"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
        assertTrue(r.courses.all { it.day in 1..7 })
    }

    @Test
    fun markdownBold_strippedFromCourseName() {
        val text = "<<<SLEEPY-BEGIN>>>\n**高等数学**\t张三\tA101\t1\t1-2\t1-16\t0\n<<<SLEEPY-END>>>"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals("高等数学", r.courses[0].courseName)
    }

    @Test
    fun csvWithoutTeacherColumn_nowDetected() {
        val csv = "课程,教室,星期,节次,周次\n高等数学,A101,1,1-2,1-16\n大学英语,B202,3,3-4,1-16"
        val r = ScheduleParser.parse(csv, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
        assertEquals("", r.courses[0].teacher)
    }

    @Test
    fun garbageLines_reportedInDropped() {
        val text = "<<<SLEEPY-BEGIN>>>\n$courses\n这是AI瞎说的一行\n高数\t张三\n<<<SLEEPY-END>>>"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
        assertEquals(2, r.droppedLines.size)
        assertTrue(r.droppedLines.any { it.contains("这是AI瞎说的") })
    }


    @Test
    fun plainText_timeTableLines_harvested() {
        val text = "<<<SLEEPY-BEGIN>>>\n第1节 08:00-09:35\n第2节 09:55-11:30\n第3节 13:30-15:05\n$courses\n<<<SLEEPY-END>>>"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
        assertTrue(r.timeJson.isNotBlank())
        assertEquals(4, r.nodesPerDay)
        val nodes = com.imsx3d.classy.util.TimeTableUtils.parseNodes(r.timeJson)
        assertEquals(3, nodes.size)
        assertEquals(java.time.LocalTime.of(8, 0), nodes[0].start)
        assertEquals(java.time.LocalTime.of(9, 35), nodes[0].end)
        assertEquals(java.time.LocalTime.of(13, 30), nodes[2].start)
    }

    @Test
    fun plainText_timeTable_noColonFormat_alsoWork() {
        val text = "时间表 1 08:00 09:35\n时间表 2 09:55 11:30\n$courses"
        val r = ScheduleParser.parse(text, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
        assertEquals(4, r.nodesPerDay)
    }

    @Test
    fun plainText_noTimeTable_unaffected() {
        val r = ScheduleParser.parse(courses, 0L).getOrThrow()
        assertEquals("", r.timeJson)
        assertEquals(4, r.nodesPerDay)
    }

    @Test
    fun csv_timeColumns_harvested() {
        val csv = "课程,教师,教室,星期,节次,周次,开始时间,结束时间\n" +
            "高等数学,张三,A101,1,1-2,1-16,08:00,09:35\n" +
            "大学英语,李四,B202,3,3-4,1-16,13:30,15:05"
        val r = ScheduleParser.parse(csv, 0L).getOrThrow()
        assertEquals(2, r.courses.size)
        assertEquals(4, r.nodesPerDay)
        val nodes = com.imsx3d.classy.util.TimeTableUtils.parseNodes(r.timeJson)
        assertEquals(java.time.LocalTime.of(8, 0), nodes.first { it.node == 1 }.start)
        assertEquals(java.time.LocalTime.of(9, 35), nodes.first { it.node == 2 }.end)
        assertEquals(java.time.LocalTime.of(13, 30), nodes.first { it.node == 3 }.start)
        assertEquals(java.time.LocalTime.of(15, 5), nodes.first { it.node == 4 }.end)
    }

    @Test
    fun sleepyJsonRoundTrip_timeJsonPreserved() {
        val exported = """
            {
              "name": "我的课表",
              "startDate": "2026-09-07",
              "tableInfo": {
                "name": "我的课表",
                "startDate": "2026-09-07",
                "maxWeek": 20,
                "nodesPerDay": 3,
                "time": "[{\"node\":1,\"start\":\"08:00\",\"end\":\"09:35\"},{\"node\":2,\"start\":\"09:55\",\"end\":\"11:30\"}]"
              },
              "courses": [
                {"name":"高等数学","teacher":"张三","position":"A101","day":1,"startNode":1,"step":2,"startWeek":1,"endWeek":16,"type":0}
              ]
            }
        """.trimIndent()
        val r = ScheduleParser.parse(exported, 0L).getOrThrow()
        assertEquals(1, r.courses.size)
        assertTrue(r.timeJson.isNotBlank())
        assertEquals(3, r.nodesPerDay)
    }

    @Test
    fun wakeupNative_timeList_harvested() {
        val json = """
            {
              "name": "WakeUp表",
              "startDate": "2026-09-07",
              "tableInfo": {
                "timeList": [
                  {"node": 1, "startTime": "08:00", "endTime": "09:35"},
                  {"node": 2, "startTime": "09:55", "endTime": "11:30"}
                ]
              },
              "courses": [
                {"name":"高数","teacher":"张三","position":"A101","day":1,"startNode":1,"step":2,"startWeek":1,"endWeek":16,"type":0}
              ]
            }
        """.trimIndent()
        val r = ScheduleParser.parse(json, 0L).getOrThrow()
        assertEquals(1, r.courses.size)
        assertEquals(2, r.nodesPerDay)
        assertTrue(r.timeJson.contains("\"node\":1"))
        assertTrue(r.timeJson.contains("09:35"))
    }

    @Test fun timeBlock_valid() {
        val input = "<<<SLEEPY-TIME-BEGIN>>>" + "\n第1节 08:00-09:35" + "\n第2节 09:55-11:30" + "\n<<<SLEEPY-TIME-END>>>" + "\n高等数学\t张三\tA101\t1\t1-2\t1-16\t0"
        val r = ScheduleParser.parse(input, 0L).getOrThrow()
        assertEquals(1, r.courses.size)
        assertEquals(2, r.nodesPerDay)
        assertTrue(r.timeJson.contains("08:00"))
    }

    @Test fun timeBlock_missingEnd_selfHeal() {
        val input = "<<<SLEEPY-TIME-BEGIN>>>" + "\n第1节 08:00-09:35" + "\n第2节 09:55-11:30" + "\n高等数学\t张三\tA101\t1\t1-2\t1-16\t0"
        val r = ScheduleParser.parse(input, 0L).getOrThrow()
        assertEquals(1, r.courses.size)
        assertEquals(2, r.nodesPerDay)
    }

    @Test fun timeBlock_noMarkers_inline() {
        val input = "第1节 08:00-09:35" + "\n第2节 09:55-11:30" + "\n高等数学\t张三\tA101\t1\t1-2\t1-16\t0"
        val r = ScheduleParser.parse(input, 0L).getOrThrow()
        assertEquals(1, r.courses.size)
        assertEquals(2, r.nodesPerDay)
    }

    @Test fun timeBlock_withinOuter() {
        val input = "<<<SLEEPY-BEGIN>>>\n<<<SLEEPY-TIME-BEGIN>>>\n第1节 08:00-09:35\n<<<SLEEPY-TIME-END>>>\n高等数学\t张三\tA101\t1\t1-2\t1-16\t0\n<<<SLEEPY-END>>>"
        val r = ScheduleParser.parse(input, 0L).getOrThrow()
        assertEquals(1, r.courses.size)
    }

    @Test fun timeBlock_variantBrackets() {
        val input = "{{{SLEEPY-TIME-BEGIN}}}" + "\n第1节 08:00-09:35" + "\n第2节 09:55-11:30" + "\n{{{SLEEPY-TIME-END}}}" + "\n高等数学\t张三\tA101\t1\t1-2\t1-16\t0"
        val r = ScheduleParser.parse(input, 0L).getOrThrow()
        assertEquals(1, r.courses.size)
        assertEquals(2, r.nodesPerDay)
    }

}
