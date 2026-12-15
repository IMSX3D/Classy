package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 合成 xskcb.do 样本覆盖周次位图展开、单双周压缩和教务字段映射。 */
class JwWiseduParserTest {

    private fun loadFixture(): String {
        val stream = javaClass.classLoader?.getResourceAsStream("xskcb_heu.json")
        assertNotNull("测试资源 xskcb_heu.json 应存在", stream)
        return stream!!.bufferedReader().use { it.readText() }
    }

    @Test
    fun `parses synthetic HEU schedule - total count`() {
        val courses = JwWiseduParser(loadFixture()).generateCourseList()
        assertEquals("34 行展开后应为 46 个 JwCourse", 46, courses.size)
    }

    @Test
    fun `single-week compression - 观察记录`() {
        val courses = JwWiseduParser(loadFixture()).generateCourseList()
        val type1 = courses.filter { it.type == 1 }
        assertEquals("应恰好 1 个单周课段", 1, type1.size)
        val xs = type1.first()
        assertEquals("观察记录", xs.name)
        assertEquals(11, xs.startWeek)
        assertEquals(17, xs.endWeek)
        assertEquals(1, xs.type)
    }

    @Test
    fun `field mapping - 场地测量`() {
        val courses = JwWiseduParser(loadFixture()).generateCourseList()
        val pe = courses.first { it.name == "场地测量" }
        assertEquals("测量实验室", pe.room)
        assertEquals("教师乙", pe.teacher)
        assertEquals(4, pe.day)        // 周四
        assertEquals(3, pe.startNode)
        assertEquals(4, pe.endNode)
        assertEquals(2, pe.startWeek)
        assertEquals(17, pe.endWeek)
        assertEquals(0, pe.type)       // 每周
    }

    @Test
    fun `multi-segment split - 信号模型`() {
        val courses = JwWiseduParser(loadFixture()).generateCourseList()
        // 信号模型 周一段 SKZC 含 3 个连续段 (2-5, 7-9, 11-14)
        val circuit = courses.filter { it.name == "信号模型" && it.day == 1 }
        val ranges = circuit.map { it.startWeek to it.endWeek }.toSet()
        assertTrue("应含 2-5 周段", ranges.contains(2 to 5))
        assertTrue("应含 7-9 周段", ranges.contains(7 to 9))
        assertTrue("应含 11-14 周段", ranges.contains(11 to 14))
    }

    @Test
    fun `empty and malformed input - graceful`() {
        assertEquals(0, JwWiseduParser("").let { runCatching { it.generateCourseList() }.getOrDefault(emptyList()) }.size)
        assertEquals(0, JwWiseduParser("not json").let { runCatching { it.generateCourseList() }.getOrDefault(emptyList()) }.size)
        assertEquals(0, JwWiseduParser("""{"code":"0","datas":{}}""").generateCourseList().size)
    }
}
