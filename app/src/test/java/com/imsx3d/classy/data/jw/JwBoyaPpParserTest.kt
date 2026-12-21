package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JwBoyaPpParserTest {

    private fun loadFixture(): String =
        File("src/test/resources/jw/fixtures/boya_pp/ysu-2026-2027-1.json")
            .readText(Charsets.UTF_8)

    private fun parse(source: String = loadFixture()): List<JwCourse> =
        JwBoyaPpParser(source).generateCourseList()

    @Test
    fun `parses 56 rows into 18 course blocks`() {
        assertEquals(18, parse().size)
    }

    @Test
    fun `consecutive single-period rows merge into continuous block`() {
        val c = parse().first { it.name == "样例课程B1" }
        assertEquals(2, c.day)
        assertEquals(5, c.startNode)
        assertEquals(8, c.endNode)
        assertEquals(2, c.startWeek)
        assertEquals(2, c.endWeek)
        assertEquals(0, c.type)
        assertEquals("教师B1", c.teacher)
        assertEquals("教室B1", c.room)
    }

    @Test
    fun `gapped week set splits into two runs of same slot`() {
        val cs = parse().filter { it.name == "样例课程B2" && it.day == 1 }
        assertEquals(2, cs.size)
        val cont = cs.first { it.startWeek == 2 }
        assertEquals(3, cont.endWeek)
        assertEquals(0, cont.type)
        val gap = cs.first { it.startWeek == 10 }
        assertEquals(10, gap.endWeek)
        assertEquals(5 to 6, gap.startNode to gap.endNode)
        assertEquals("教师B2", cs[0].teacher)
        assertEquals("教室B2", cs[0].room)
    }

    @Test
    fun `same slot across different weeks stays split when node ranges differ`() {
        val cs = parse().filter { it.name == "样例课程B3" && it.day == 6 }
        assertEquals(5, cs.size)
        assertTrue(cs.any { it.startNode == 3 && it.endNode == 4 && it.startWeek == 6 && it.endWeek == 6 })
        assertTrue(cs.any { it.startNode == 5 && it.endNode == 6 && it.startWeek == 2 && it.endWeek == 2 })
        assertTrue(cs.any { it.startNode == 5 && it.endNode == 6 && it.startWeek == 5 && it.endWeek == 7 })
        assertTrue(cs.any { it.startNode == 7 && it.endNode == 8 && it.startWeek == 2 && it.endWeek == 2 })
        assertTrue(cs.any { it.startNode == 7 && it.endNode == 8 && it.startWeek == 5 && it.endWeek == 5 })
        assertEquals("教师B3", cs[0].teacher)
    }

    @Test
    fun `same course different rooms stay separate blocks`() {
        val cs = parse().filter { it.name == "样例课程B4" }
        assertEquals(4, cs.size)
        val d3 = cs.filter { it.day == 3 }
        assertEquals(2, d3.size)
        assertTrue(d3.all { it.startNode == 9 && it.endNode == 12 && it.room == "教室B3" })
        val d7 = cs.filter { it.day == 7 }
        assertEquals(2, d7.size)
        assertTrue(d7.all { it.room == "教室B4" })
        assertEquals("教师B4", d3[0].teacher)
    }

    @Test
    fun `suspension rows are excluded`() {
        assertTrue(parse().none { it.name == "样例课程B6" })
    }

    @Test
    fun `string whichWeek is tolerated and empty room falls back to classroomCode`() {
        val c = parse().first { it.name == "样例课程B7" }
        assertEquals(4, c.day)
        assertEquals(3, c.startNode)
        assertEquals(6, c.startWeek)
        assertEquals("999888", c.room)
        assertEquals("教师B7", c.teacher)
    }

    @Test
    fun `teacher names are joined and deduplicated`() {
        val cs = parse().filter { it.name == "样例课程B5" }
        assertTrue(cs.isNotEmpty())
        for (c in cs) {
            assertEquals("教师B5", c.teacher)
        }
    }

    @Test
    fun `raw bare-array form parses like wrapped form`() {
        val bare = extractRowsForTest(loadFixture())
        assertEquals(18, JwBoyaPpParser(bare).generateCourseList().size)
    }

    @Test
    fun `code-envelope form parses like fetch form`() {
        val envelope = """{"code":200,"message":"操作成功","data":${extractRowsForTest(loadFixture())}}"""
        assertEquals(18, JwBoyaPpParser(envelope).generateCourseList().size)
    }

    @Test
    fun `non-json garbage yields empty list not crash`() {
        assertTrue(JwBoyaPpParser("<html>404</html>").generateCourseList().isEmpty())
        assertTrue(JwBoyaPpParser("").generateCourseList().isEmpty())
        assertTrue(JwBoyaPpParser("""{"code":200,"data":[]}""").generateCourseList().isEmpty())
    }

    @Test
    fun `confidence is high only for boya anchors`() {
        assertTrue(JwBoyaPpParser(loadFixture()).confidence() >= 80)
        assertEquals(0, JwBoyaPpParser("""{"kbList":[]}""").confidence())
    }

    private fun extractRowsForTest(source: String): String {
        val root = kotlinx.serialization.json.Json.parseToJsonElement(source)
        return (root as kotlinx.serialization.json.JsonObject)["rows"]!!.toString()
    }
}
