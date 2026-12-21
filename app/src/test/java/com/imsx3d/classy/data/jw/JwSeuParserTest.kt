package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JwSeuParserTest {

    private fun loadJson(): String {
        val stream = javaClass.classLoader?.getResourceAsStream("jw/fixtures/seu/courses.sample.json")
        assertNotNull("测试资源 courses.sample.json 应存在", stream)
        return stream!!.bufferedReader().use { it.readText() }
    }

    private fun parse() = JwSeuParser(loadJson()).generateCourseList()

    @Test
    fun `parses SEU courses - total count is correct`() {
        val courses = parse()
        assertEquals("期望 6 条 JwCourse", 6, courses.size)
    }

    @Test
    fun `parses SEU courses - 高等数学 maps to correct fields`() {
        val courses = parse()
        val c = courses.firstOrNull { it.name == "高等数学" }
        assertNotNull("应找到 高等数学", c)
        c!!
        assertEquals("周1", 1, c.day)
        assertEquals("KSJC=1", 1, c.startNode)
        assertEquals("JSJC=2", 2, c.endNode)
        assertEquals("ZCMC=1-16 → startWeek=1", 1, c.startWeek)
        assertEquals("endWeek=16", 16, c.endWeek)
        assertEquals("type=0 (每周)", 0, c.type)
        assertEquals("老师", "张老师", c.teacher)
        assertEquals("教室", "九龙湖A楼301", c.room)
    }

    @Test
    fun `parses SEU courses - 大学物理 weekday 3 nodes 5-6`() {
        val courses = parse()
        val c = courses.firstOrNull { it.name == "大学物理" }
        assertNotNull(c)
        c!!
        assertEquals("SKXQ=3", 3, c.day)
        assertEquals("KSJC=5", 5, c.startNode)
        assertEquals("JSJC=6", 6, c.endNode)
        assertEquals("ZCMC=2-15周(单) → 单周段首=3 (2 是偶数不在单周集合)", 3, c.startWeek)
        assertEquals("endWeek=15", 15, c.endWeek)
        assertEquals("type=1 (单周)", 1, c.type)
    }

    @Test
    fun `parses SEU courses - 离散周 2,4,6 expands to three entries`() {
        val courses = parse()
        val lab = courses.filter { it.name == "数据结构实验" }
        assertEquals("离散周展开为 3 条", 3, lab.size)
        assertEquals("week 2", 2, lab[0].startWeek)
        assertEquals("week 4", 4, lab[1].startWeek)
        assertEquals("week 6", 6, lab[2].startWeek)
        for (c in lab) {
            assertEquals("实验室都是同一天", 5, c.day)
            assertEquals("实验室都是 7-8 节", 7, c.startNode)
            assertEquals("实验室都是 7-8 节", 8, c.endNode)
        }
    }

    @Test
    fun `parses SEU courses - 双周课 type 2`() {
        val courses = parse()
        val c = courses.firstOrNull { it.name == "英语口语" }
        assertNotNull(c)
        c!!
        assertEquals("type=2 (双周)", 2, c.type)
        assertEquals("ZCMC=1-16周(双) → 双周段首=2", 2, c.startWeek)
        assertEquals("末双周 16", 16, c.endWeek)
    }

    @Test
    fun `parses SEU courses - null or missing fields tolerate`() {
        val parser = JwSeuParser("""
            [
              {
                "KCM": "测试课",
                "SKXQ": 4,
                "KSJC": 3,
                "JSJC": 4,
                "ZCMC": "1-8周",
                "SKJS": null,
                "JASMC": "null"
              }
            ]
        """.trimIndent())
        val courses = parser.generateCourseList()
        assertEquals(1, courses.size)
        assertEquals("null teacher → ''", "", courses[0].teacher)
        assertEquals("字符串 'null' room → ''", "", courses[0].room)
    }

    @Test
    fun `confidence is high when JSON shape matches`() {
        val p = JwSeuParser(loadJson())
        assertTrue("confidence 应 >= 80", p.confidence() >= 80)
    }

    @Test
    fun `matchedFeatures lists KCM anchor`() {
        val p = JwSeuParser(loadJson())
        val feats = p.matchedFeatures()
        assertTrue("应含 KCM 字段", feats.any { it.contains("KCM") })
    }

    @Test
    fun `mixed parity string applies marker per segment`() {
        val ranges = JwSeuParser("{}").parseWeekRanges("1-8(单),9-16(双)")
        assertEquals(2, ranges.size)
        assertEquals(Triple(1, 8, 1), ranges[0])
        assertEquals(Triple(10, 16, 2), ranges[1])
    }

    @Test
    fun `single week segment equal endpoints does not invert`() {
        val ranges = JwSeuParser("{}").parseWeekRanges("6-6(单)")
        assertEquals(listOf(Triple(7, 7, 1)), ranges)
    }

    @Test
    fun `scalar root json returns empty list not exception`() {
        val courses = JwSeuParser("42").generateCourseList()
        assertTrue(courses.isEmpty())
    }

    @Test
    fun `data object shape returns empty list not exception`() {
        val courses = JwSeuParser("""{"data":{"nested":1}}""").generateCourseList()
        assertTrue(courses.isEmpty())
    }
}
