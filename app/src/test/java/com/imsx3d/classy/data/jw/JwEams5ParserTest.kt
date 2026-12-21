package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JwEams5ParserTest {

    private fun loadJson(): String {
        val stream = javaClass.classLoader?.getResourceAsStream("jw/fixtures/eams5/schedule-table-datum.sample.json")
        assertNotNull("测试资源 schedule-table-datum.sample.json 应存在", stream)
        return stream!!.bufferedReader().use { it.readText() }
    }

    private fun parse() = JwEams5Parser(loadJson()).generateCourseList()

    @Test
    fun `parses EAMS5 schedule - total count equals scheduleList rows`() {
        val courses = parse()
        assertEquals("4 个 scheduleList 行应产出 4 个 JwCourse", 4, courses.size)
    }

    @Test
    fun `parses EAMS5 schedule - lesson 1001 高数 maps to correct course name and time`() {
        val courses = parse()
        val c = courses.firstOrNull { it.name == "高等数学" }
        assertNotNull("应找到 高等数学", c)
        c!!
        assertEquals("周1", 1, c.day)
        assertEquals("startNode", 1, c.startNode)
        assertEquals("endNode", 2, c.endNode)
        assertEquals("startWeek=weekIndex", 1, c.startWeek)
        assertEquals("endWeek=weekIndex (v1 单周)", 1, c.endWeek)
        assertEquals("type=0 (v1 无单双周判定)", 0, c.type)
        assertEquals("张三", "张三", c.teacher)
        assertEquals("A楼101", "A楼101", c.room)
    }

    @Test
    fun `parses EAMS5 schedule - 1002 大学物理 weekday mapping`() {
        val courses = parse()
        val c = courses.firstOrNull { it.name == "大学物理" }
        assertNotNull(c)
        c!!
        assertEquals("weekday=3 → day=3", 3, c.day)
        assertEquals("startNode (10:10 → node3)", 3, c.startNode)
        assertEquals("endNode", 4, c.endNode)
        assertEquals("weekIndex=1", 1, c.startWeek)
    }

    @Test
    fun `parses EAMS5 schedule - 1003 数据结构实验 4-period row`() {
        val courses = parse()
        val c = courses.firstOrNull { it.name == "数据结构实验" }
        assertNotNull(c)
        c!!
        assertEquals("weekday=5 → day=5", 5, c.day)
        assertEquals("startNode (14:00 → node5)", 5, c.startNode)
        assertEquals("endNode (startNode + periods - 1)", 8, c.endNode)
        assertEquals("room 实验楼401", "实验楼401", c.room)
        assertEquals("teacher 王五", "王五", c.teacher)
    }

    @Test
    fun `parses EAMS5 schedule - lessonId not in lessonList falls back to ID string`() {
        val parser = JwEams5Parser("""
            {
              "result": {
                "lessonList": [],
                "scheduleList": [
                  {
                    "lessonId": 9999,
                    "room": null,
                    "weekday": 2,
                    "personName": "外教",
                    "weekIndex": 3,
                    "startTime": 1900,
                    "periods": 1,
                    "endTime": 1950,
                    "date": "2024-09-10",
                    "lessonType": ""
                  }
                ]
              }
            }
        """.trimIndent())
        val courses = parser.generateCourseList()
        assertEquals(1, courses.size)
        assertEquals("9999", courses[0].name)
        assertEquals("空 room 应输出空串", "", courses[0].room)
    }

    @Test
    fun `cross-section class endTime at next section start`() {
        val parser = JwEams5Parser("""
            { "result": { "lessonList": [], "scheduleList": [
                { "lessonId": 7, "room": null, "weekday": 4, "personName": "X", "weekIndex": 6,
                  "startTime": 1400, "periods": 4, "endTime": 1755, "date": "2024-09-26", "lessonType": "" }
            ] } }
        """.trimIndent())
        val c = parser.generateCourseList().single()
        assertEquals("跨节次 endTime 兜底 periods", 8, c.endNode)
    }

    @Test
    fun `confidence is high when JSON shape matches datum`() {
        val p = JwEams5Parser(loadJson())
        assertTrue("confidence 应 > 80", p.confidence() >= 80)
    }

    @Test
    fun `matchedFeatures lists datum-shape anchors`() {
        val p = JwEams5Parser(loadJson())
        val feats = p.matchedFeatures()
        assertTrue("应含 scheduleList", feats.any { it.contains("scheduleList") })
        assertTrue("应含 lessonList", feats.any { it.contains("lessonList") })
    }

    @Test
    fun `unmappable start time falls back to periods not dropped`() {
        val p = JwEams5Parser("""
        {"result": {
          "lessonList": [{"id": 9001, "courseName": "兜底课"}],
          "scheduleList": [
            {"lessonId": 9001, "weekday": 2, "weekIndex": 3,
             "startTime": 0, "endTime": 0, "periods": 3}
          ]
        }}
        """.trimIndent())
        val courses = p.generateCourseList()
        assertEquals(1, courses.size)
        assertEquals(1, courses[0].startNode)
        assertEquals(3, courses[0].endNode)
    }

    @Test
    fun `unmappable start time without periods info drops row`() {
        val p = JwEams5Parser("""
        {"result": {
          "lessonList": [{"id": 9002, "courseName": "无信息课"}],
          "scheduleList": [
            {"lessonId": 9002, "weekday": 2, "weekIndex": 3,
             "startTime": 0, "endTime": 0, "periods": 0}
          ]
        }}
        """.trimIndent())
        assertTrue(p.generateCourseList().isEmpty())
    }


    @Test
    fun `parses AHU print-data - total count equals RLE-expanded activities rows`() {
        val stream = javaClass.classLoader?.getResourceAsStream("jw/fixtures/eams5/get-data-ahu.sample.json")
        assertNotNull("测试资源 get-data-ahu.sample.json 应存在", stream)
        val json = stream!!.bufferedReader().use { it.readText() }
        val courses = JwEams5Parser(json).generateCourseList()
        assertEquals("5 个 activities RLE 展开应产出 10 个 JwCourse", 10, courses.size)
    }

    @Test
    fun `parses AHU print-data - lesson 1001 高数 maps to correct fields`() {
        val stream = javaClass.classLoader?.getResourceAsStream("jw/fixtures/eams5/get-data-ahu.sample.json")
        val json = stream!!.bufferedReader().use { it.readText() }
        val courses = JwEams5Parser(json).generateCourseList()
        val c = courses.firstOrNull { it.name == "高等数学" }
        assertNotNull("应找到 高等数学", c)
        c!!
        assertEquals("周1", 1, c.day)
        assertEquals("startUnit=1", 1, c.startNode)
        assertEquals("endUnit=2", 2, c.endNode)
        assertEquals("weekIndexes 1-16 → startWeek=1", 1, c.startWeek)
        assertEquals("weekIndexes 1-16 → endWeek=16", 16, c.endWeek)
        assertEquals("teacherNames 单元素 join", "张教授", c.teacher)
        assertEquals("room campus+building+room 三段拼接", "龙河校区 博学南楼 A101", c.room)
    }

    @Test
    fun `parses AHU print-data - 1002 大学物理 多教师 join`() {
        val stream = javaClass.classLoader?.getResourceAsStream("jw/fixtures/eams5/get-data-ahu.sample.json")
        val json = stream!!.bufferedReader().use { it.readText() }
        val courses = JwEams5Parser(json).generateCourseList()
        val c = courses.firstOrNull { it.name == "大学物理" }
        assertNotNull(c)
        c!!
        assertEquals("teacherNames join '/'", "李副教授/钱讲师", c.teacher)
        assertEquals("周2", 2, c.day)
        assertEquals("startUnit=3", 3, c.startNode)
        assertEquals("endUnit=4", 4, c.endNode)
        assertEquals("weekIndexes 1-8双 → startWeek=2 (JwParity 抬)", 2, c.startWeek)
        assertEquals("weekIndexes 1-8双 → endWeek=8", 8, c.endWeek)
        assertEquals("weekIndexes 1-8双 → type=2 (双周)", 2, c.type)
    }

    @Test
    fun `parses AHU print-data - weekday mapping across week`() {
        val stream = javaClass.classLoader?.getResourceAsStream("jw/fixtures/eams5/get-data-ahu.sample.json")
        val json = stream!!.bufferedReader().use { it.readText() }
        val courses = JwEams5Parser(json).generateCourseList()
        val ds = courses.firstOrNull { it.name == "数据结构" }
        assertNotNull(ds)
        ds!!
        assertEquals("数据结构 周三", 3, ds.day)
        assertEquals("startUnit=5", 5, ds.startNode)
        assertEquals("endUnit=6", 6, ds.endNode)
        assertEquals("weekIndexes 5,7,9 离散第 1 段 startWeek=5", 5, ds.startWeek)
        val dsCount = courses.count { it.name == "数据结构" }
        assertEquals("数据结构 离散 emit 3 个", 3, dsCount)
    }

    @Test
    fun `parses AHU print-data - 1005 形势与政策 晚上段 bitmap`() {
        val stream = javaClass.classLoader?.getResourceAsStream("jw/fixtures/eams5/get-data-ahu.sample.json")
        val json = stream!!.bufferedReader().use { it.readText() }
        val courses = JwEams5Parser(json).generateCourseList()
        val c = courses.firstOrNull { it.name == "形势与政策" }
        assertNotNull(c)
        c!!
        assertEquals("startUnit=9", 9, c.startNode)
        assertEquals("endUnit=10", 10, c.endNode)
        assertEquals("周五", 5, c.day)
        assertEquals("weekIndexes bitmap 8,10,12,14 → startWeek=8", 8, c.startWeek)
    }

    @Test
    fun `parses AHU print-data - 1003 数据结构 跨校区 room`() {
        val stream = javaClass.classLoader?.getResourceAsStream("jw/fixtures/eams5/get-data-ahu.sample.json")
        val json = stream!!.bufferedReader().use { it.readText() }
        val courses = JwEams5Parser(json).generateCourseList()
        val c = courses.firstOrNull { it.name == "数据结构" }
        assertNotNull(c)
        c!!
        assertEquals("跨校区 room 三段拼接", "磬苑校区 计算机学院实验楼 301", c.room)
    }

    @Test
    fun `AHU print-data confidence highest among AHU shapes`() {
        val stream = javaClass.classLoader?.getResourceAsStream("jw/fixtures/eams5/get-data-ahu.sample.json")
        val json = stream!!.bufferedReader().use { it.readText() }
        val p = JwEams5Parser(json)
        assertEquals("AHU print-data confidence=100 (含 weekday+startUnit 权威)", 100, p.confidence())
        val feats = p.matchedFeatures()
        assertTrue("应含 studentTableVms 锚点", feats.any { it.contains("studentTableVms") })
    }

    @Test
    fun `AHU print-data precedence over data-lessons and HFUT shape`() {
        val p = JwEams5Parser("""
        {
          "code": 200,
          "studentTableVms": [{
            "activities": [
              {"lessonId": "A1", "courseName": "AHU优先课",
               "teacherNames": ["T"], "campus": "X", "building": "Y", "room": "Z",
               "weekday": 1, "weekIndexes": "1-16", "startUnit": 1, "endUnit": 2}
            ]
          }],
          "data": { "lessons": [
            {"lessonId": 1, "courseName": "AHU_metadata_课", "teacher": "T", "room": "R",
             "weekday": 1, "weekIndex": 1, "startTime": 800, "endTime": 950, "periods": 2}
          ]},
          "result": { "lessonList": [{"id":"99","courseName":"HFUT抢课"}],
                      "scheduleList": [{"lessonId":99, "weekday":1, "weekIndex":1,
                                        "startTime":800, "endTime":950, "periods":2}]}
        }
        """.trimIndent())
        val courses = p.generateCourseList()
        assertEquals("只产 1 课 (AHU print-data 形态优先)", 1, courses.size)
        assertEquals("AHU优先课", courses[0].name)
        assertEquals("X Y Z", courses[0].room)
    }

    @Test
    fun `AHU print-data confidence falls back to data-lessons when no activities`() {
        val p = JwEams5Parser("""
        {
          "code": 200,
          "data": { "lessons": [
            {"lessonId": 1, "courseName": "AHU_meta_only", "teacher": "T", "room": "R",
             "weekday": 1, "weekIndex": 1, "startTime": 800, "endTime": 950, "periods": 2}
          ]}
        }
        """.trimIndent())
        assertEquals("仅 data.lessons[] → confidence=85 (metadata-only)", 85, p.confidence())
        assertEquals(1, p.generateCourseList().size)
    }

    @Test
    fun `AHU empty weekIndexes falls back to week 1`() {
        val p = JwEams5Parser("""
        {
          "code": 200,
          "studentTableVms": [{
            "activities": [
              {"lessonId": "X", "courseName": "TestNoWeek",
               "teacherNames": ["T"], "weekday": 1, "weekIndexes": "",
               "startUnit": 1, "endUnit": 2}
            ]
          }]
        }
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("空 weekIndexes 兜底 1", 1, c.startWeek)
    }



    @Test
    fun `parseWeekRanges - 1-16单 emit 单周 type=1 JwParity 端点修正`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T单", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "1-16单", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("1-16单 startWeek=1", 1, c.startWeek)
        assertEquals("1-16单 endWeek=16 (JwParity 不收缩 endWeek)", 16, c.endWeek)
        assertEquals("1-16单 type=1 (Sleepy 单周)", 1, c.type)
    }

    @Test
    fun `parseWeekRanges - 2-15双 emit 双周 type=2 JwParity 端点修正`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T双", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "2-15双", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("2-15双 startWeek=2", 2, c.startWeek)
        assertEquals("2-15双 endWeek=15 (JwParity 不收缩)", 15, c.endWeek)
        assertEquals("2-15双 type=2 (Sleepy 双周)", 2, c.type)
    }

    @Test
    fun `parseWeekRanges - 1-16 全周 type=0`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T全", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "1-16", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("1-16 startWeek=1", 1, c.startWeek)
        assertEquals("1-16 endWeek=16", 16, c.endWeek)
        assertEquals("1-16 type=0 (全周)", 0, c.type)
    }

    @Test
    fun `parseWeekRanges - 1-16双 startWeek 抬到首个偶数`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T双起", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "1-16双", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("1-16双 startWeek=2 (JwParity 抬到首个偶数)", 2, c.startWeek)
        assertEquals("1-16双 type=2", 2, c.type)
    }

    @Test
    fun `parseWeekRanges - 1-16单 startWeek 保持 1 (本身就是奇数)`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T单起", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "1-16单", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("1-16单 startWeek=1 (本身就是奇数)", 1, c.startWeek)
    }

    @Test
    fun `parseWeekRanges - 8,10,12,14 离散 emit 多 JwCourse`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T离", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "8,10,12,14", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val cs = p.generateCourseList()
        assertEquals("4 段离散 emit 4 个 JwCourse", 4, cs.size)
        assertEquals("第 1 段 startWeek=8", 8, cs[0].startWeek)
        assertEquals("第 2 段 startWeek=10", 10, cs[1].startWeek)
        assertEquals("第 3 段 startWeek=12", 12, cs[2].startWeek)
        assertEquals("第 4 段 startWeek=14", 14, cs[3].startWeek)
        cs.forEach { assertEquals("离散 type=0", 0, it.type) }
    }

    @Test
    fun `parseWeekRanges - 1-8,10-16 组合区间 emit 2 个 JwCourse`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T组", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "1-8,10-16", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val cs = p.generateCourseList()
        assertEquals("2 段 emit 2 个 JwCourse", 2, cs.size)
        assertEquals("段 1 startWeek=1 endWeek=8", Triple(1, 8, 0), Triple(cs[0].startWeek, cs[0].endWeek, cs[0].type))
        assertEquals("段 2 startWeek=10 endWeek=16", Triple(10, 16, 0), Triple(cs[1].startWeek, cs[1].endWeek, cs[1].type))
    }

    @Test
    fun `parseWeekRanges - 1-16单 各 emit 单 JwCourse 端点修正`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T单端", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "5-5单", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("5-5单 startWeek=5", 5, c.startWeek)
        assertEquals("5-5单 endWeek=5 (无倒挂)", 5, c.endWeek)
        assertEquals("5-5单 type=1", 1, c.type)
    }

    @Test
    fun `parseWeekRanges - 6-6双 JwParity 端点相等时抬 start 到 6`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T双端", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "6-6双", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("6-6双 startWeek=6", 6, c.startWeek)
        assertEquals("6-6双 endWeek=6 (无倒挂)", 6, c.endWeek)
        assertEquals("6-6双 type=2", 2, c.type)
    }

    @Test
    fun `parseWeekRanges - even 英文兼容 type=2`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "Teven", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "1-16 even", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("even → type=2", 2, c.type)
    }

    @Test
    fun `parseWeekRanges - odd 英文兼容 type=1`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "Todd", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "1-16 odd", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("odd → type=1", 1, c.type)
    }

    @Test
    fun `parseWeekRanges - 5-12 区间基本`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T区", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "5-12", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("5-12 startWeek=5", 5, c.startWeek)
        assertEquals("5-12 endWeek=12", 12, c.endWeek)
    }

    @Test
    fun `parseWeekRanges - 单值 5周 emit startWeek=endWeek=5`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T单值", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "5周", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("5周 startWeek=5", 5, c.startWeek)
        assertEquals("5周 endWeek=5", 5, c.endWeek)
    }

    @Test
    fun `parseWeekRanges - 混合 1-8周(单),9-16周(双) 每段独立判定`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T混", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "1-8周(单),9-16周(双)", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val cs = p.generateCourseList()
        assertEquals("2 段 emit 2 个 JwCourse", 2, cs.size)
        assertEquals("段 1 (单周) startWeek=1", 1, cs[0].startWeek)
        assertEquals("段 1 (单周) type=1", 1, cs[0].type)
        assertEquals("段 2 (双周) startWeek=10 (JwParity 抬)", 10, cs[1].startWeek)
        assertEquals("段 2 (双周) type=2", 2, cs[1].type)
    }

    @Test
    fun `parseWeekRanges - 空 bitmap 兜底 (1,1,0)`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "T空", "teacherNames": ["t"],
           "weekday": 1, "weekIndexes": "", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        val c = p.generateCourseList().single()
        assertEquals("空 bitmap startWeek=1", 1, c.startWeek)
        assertEquals("空 bitmap endWeek=1", 1, c.endWeek)
        assertEquals("空 bitmap type=0", 0, c.type)
    }


    @Test
    fun `AHU print-data - teacherNames 数组 join 斜杠`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "Test", "teacherNames": ["张三", "李四"],
           "weekday": 1, "weekIndexes": "1-16", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        assertEquals("张三/李四", p.generateCourseList().single().teacher)
    }

    @Test
    fun `AHU print-data - teachers 数组 fallback`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "Test", "teachers": ["甲", "乙", "丙"],
           "weekday": 1, "weekIndexes": "1-16", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        assertEquals("甲/乙/丙", p.generateCourseList().single().teacher)
    }

    @Test
    fun `AHU print-data - teacherList 数组 fallback`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "Test", "teacherList": ["王老师"],
           "weekday": 1, "weekIndexes": "1-16", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        assertEquals("王老师", p.generateCourseList().single().teacher)
    }

    @Test
    fun `AHU print-data - 单字符串 teacher fallback`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "Test", "teacher": "外教",
           "weekday": 1, "weekIndexes": "1-16", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        assertEquals("外教", p.generateCourseList().single().teacher)
    }

    @Test
    fun `AHU print-data - personName 兜底 (HFUT 形态字段)`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "Test", "personName": "兜底教师",
           "weekday": 1, "weekIndexes": "1-16", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        assertEquals("兜底教师", p.generateCourseList().single().teacher)
    }

    @Test
    fun `AHU print-data - 全部缺 teacher 字段 emit 空串`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "无师课",
           "weekday": 1, "weekIndexes": "1-16", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        assertEquals("无 teacher 应输出空串", "", p.generateCourseList().single().teacher)
    }

    @Test
    fun `AHU print-data - 空数组 teacherNames 兜底到单字符串`() {
        val p = JwEams5Parser("""
        {"studentTableVms": [{"activities": [
          {"lessonId": "A", "courseName": "Test",
           "teacherNames": [], "teacher": "降级到单字符串",
           "weekday": 1, "weekIndexes": "1-16", "startUnit": 1, "endUnit": 2}
        ]}]}
        """.trimIndent())
        assertEquals("空数组降级到 teacher 单字符串", "降级到单字符串",
            p.generateCourseList().single().teacher)
    }
}