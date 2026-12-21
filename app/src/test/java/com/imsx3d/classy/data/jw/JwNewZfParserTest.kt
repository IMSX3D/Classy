package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JwNewZfParserTest {

    private fun readFixture(name: String): String {
        val stream = javaClass.classLoader.getResourceAsStream("zf-new/$name")
            ?: error("Fixture not found: zf-new/$name (请按 5.1 拷贝)")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun assertCourses(expectedName: String, actual: List<JwCourse>) {
        val expectedJson = readFixture("$expectedName.expected.json")
        val expected = parseExpected(expectedJson)
        assertEquals(
            "fixture=$expectedName 课程数不符",
            expected.size, actual.size
        )
        for ((i, e) in expected.withIndex()) {
            val a = actual[i]
            assertEquals("$expectedName[$i].name", e.name, a.name)
            assertEquals("$expectedName[$i].day", e.day, a.day)
            assertEquals("$expectedName[$i].startNode", e.startNode, a.startNode)
            assertEquals("$expectedName[$i].endNode", e.endNode, a.endNode)
            assertEquals("$expectedName[$i].startWeek", e.startWeek, a.startWeek)
            assertEquals("$expectedName[$i].endWeek", e.endWeek, a.endWeek)
            assertEquals("$expectedName[$i].type", e.type, a.type)
            assertEquals("$expectedName[$i].teacher", e.teacher, a.teacher)
            assertEquals("$expectedName[$i].room", e.room, a.room)
        }
    }

    private data class ExpectedCourse(
        val name: String, val day: Int, val startNode: Int, val endNode: Int,
        val startWeek: Int, val endWeek: Int, val type: Int,
        val teacher: String, val room: String
    )

    private fun parseExpected(json: String): List<ExpectedCourse> {
        val coursesStart = json.indexOf("\"courses\"")
        val body = if (coursesStart >= 0) json.substring(coursesStart) else json
        val courseBlocks = Regex("""\{[^{}]*"name"\s*:\s*"[^"]*"[^{}]*\}""").findAll(body)
        return courseBlocks.map { block ->
            fun fld(key: String): String =
                Regex(""""$key"\s*:\s*"?([^",}\n]+?)"?[,}\s]""").find(block.value)?.groupValues?.get(1).orEmpty()
            ExpectedCourse(
                name = fld("name"),
                day = fld("day").toIntOrNull() ?: 0,
                startNode = fld("startNode").toIntOrNull() ?: 0,
                endNode = fld("endNode").toIntOrNull() ?: 0,
                startWeek = fld("startWeek").toIntOrNull() ?: 0,
                endWeek = fld("endWeek").toIntOrNull() ?: 0,
                type = fld("type").toIntOrNull() ?: 0,
                teacher = fld("teacher"),
                room = fld("room")
            )
        }.toList()
    }


    @Test
    fun `json kblist range sections multi-segment and padded`() {
        val src = readFixture("kblist_range_sections.json")
        val courses = JwNewZfParser(src).generateCourseList()
        assertCourses("kblist_range_sections", courses)
    }

    @Test
    fun `json kblist single double weeks strip leading di-prefix`() {
        val src = readFixture("kblist_single_double_weeks.json")
        val courses = JwNewZfParser(src).generateCourseList()
        assertCourses("kblist_single_double_weeks", courses)
    }

    @Test
    fun `json kblist bitmap and extremes parses 32bit`() {
        val src = readFixture("kblist_bitmap_and_extremes.json")
        val courses = JwNewZfParser(src).generateCourseList()
        assertCourses("kblist_bitmap_and_extremes", courses)
    }

    @Test
    fun `json kblist missing fields drops course without jc`() {
        val src = readFixture("kblist_missing_fields.json")
        val courses = JwNewZfParser(src).generateCourseList()
        assertCourses("kblist_missing_fields", courses)
    }

    @Test
    fun `json kblist sjklist xsxx ignored kbList parsed`() {
        val src = readFixture("kblist_with_sjklist_and_empty.json")
        val courses = JwNewZfParser(src).generateCourseList()
        assertCourses("kblist_with_sjklist_and_empty", courses)
    }

    @Test
    fun `json kblist empty semester returns empty list`() {
        val src = readFixture("kblist_no_courses_this_semester.json")
        val courses = JwNewZfParser(src).generateCourseList()
        assertTrue("空学期应返回空列表", courses.isEmpty())
    }


    @Test
    fun `json mobile deeply wrapped data-kbList penetrates wrapper`() {
        val src = readFixture("kblist_mobile_deeply_wrapped.json")
        val courses = JwNewZfParser(src).generateCourseList()
        assertCourses("kblist_mobile_deeply_wrapped", courses)
    }


    @Test
    fun `cf-kbxx inline script with teaxms jxcdmcs is skipped silently`() {
        val src = readFixture("cf_typical_two_courses.html")
        val courses = JwNewZfParser(src).generateCourseList()
        assertTrue(
            "CF kbxx 必须被 JwNewZfParser 静默跳过 (teaxms/jxcdmcs/jcdm2/zcs 字段防御), " +
                "实际产出 ${courses.size} 门课: $courses",
            courses.isEmpty()
        )
    }


    @Test
    fun `html table1 festival view upstream NewZFParser structure`() {
        val src = readFixture("table1_festival_view.html")
        val courses = JwNewZfParser(src).generateCourseList()
        assertCourses("table1_festival_view", courses)
    }

    @Test
    fun `html kbgrid_table_0 grid view shiguang structure`() {
        val src = readFixture("grid_dual_view.html")
        val courses = JwNewZfParser(src).generateCourseList()
        assertCourses("grid_dual_view", courses)
    }

    @Test
    fun `html kblist_table list view shiguang structure`() {
        val src = readFixture("list_dual_view.html")
        val courses = JwNewZfParser(src).generateCourseList()
        assertCourses("list_dual_view", courses)
    }


    @Test
    fun `html grid empty semester returns empty list`() {
        val src = readFixture("grid_empty_semester.html")
        val courses = JwNewZfParser(src).generateCourseList()
        assertTrue("grid 空学期应返回空列表", courses.isEmpty())
    }

    @Test
    fun `html grid missing fields drops courses without p_2 p_1`() {
        val src = readFixture("grid_missing_fields.html")
        val courses = JwNewZfParser(src).generateCourseList()
        assertCourses("grid_missing_fields", courses)
    }

    @Test
    fun `html login page returns empty list for protocol layer diag`() {
        val src = readFixture("login_page.html")
        val courses = JwNewZfParser(src).generateCourseList()
        assertTrue("登录页应返回空列表", courses.isEmpty())
    }

    @Test
    fun `html kblist login page returns empty list`() {
        val src = readFixture("kblist_empty_semester.html")
        val courses = JwNewZfParser(src).generateCourseList()
        assertTrue("kblist 登录页应返回空列表", courses.isEmpty())
    }


    @Test
    fun `marker xskbcx does not match URL substring`() {
        val src = """
            <html><body>
            <script>var url = "/jwglxt/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151";</script>
            <table><tr><td>no data</td></tr></table>
            </body></html>
        """.trimIndent()
        val courses = JwNewZfParser(src).generateCourseList()
        assertTrue("URL 子串不应触发 JSON 解析", courses.isEmpty())
    }

    @Test
    fun `marker kbList takes priority over kbxx`() {
        val src = """
            {"kbList":[{"kcmc":"正课","xqj":1,"jc":"1-2","zcd":"1-16周","cdmc":"A101","xm":"张老师"}],
             "kbxx":[{"kcmc":"垃圾","xqj":9,"jc":"0","zcd":"","cdmc":"","xm":""}]}
        """.trimIndent()
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals("正课", courses[0].name)
    }


    @Test
    fun `section range 1-2 yields single section`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"1-2","zcd":"1-16周","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals(1, courses[0].startNode)
        assertEquals(2, courses[0].endNode)
    }

    @Test
    fun `section range 3-4 6-7 multi-segment yields two courses per week-range`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":3,"jc":"3-4,6-7","zcd":"1-16周","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(2, courses.size)
        assertEquals(3, courses[0].startNode); assertEquals(4, courses[0].endNode)
        assertEquals(6, courses[1].startNode); assertEquals(7, courses[1].endNode)
    }

    @Test
    fun `section padded 0102 yields 1-2`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"0102","zcd":"1-16周","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals(1, courses[0].startNode)
        assertEquals(2, courses[0].endNode)
    }

    @Test
    fun `section padded 0304 yields 3-4`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"0304","zcd":"1-16周","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals(3, courses[0].startNode)
        assertEquals(4, courses[0].endNode)
    }

    @Test
    fun `section padded 01021314 yields two courses 1-2 and 13-14`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"01021314","zcd":"1-16周","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(2, courses.size)
        assertEquals(1, courses[0].startNode); assertEquals(2, courses[0].endNode)
        assertEquals(13, courses[1].startNode); assertEquals(14, courses[1].endNode)
    }

    @Test
    fun `section single digit 5 yields 5-5`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"5","zcd":"1-16周","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals(5, courses[0].startNode); assertEquals(5, courses[0].endNode)
    }


    @Test
    fun `week strip di-prefix`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"1-2","zcd":"第1-16周","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(1, courses[0].startWeek); assertEquals(16, courses[0].endWeek)
    }

    @Test
    fun `week strip braces and di-prefix SHUFEZJ style`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"1-2","zcd":"{第1-16周}","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(1, courses[0].startWeek); assertEquals(16, courses[0].endWeek)
    }

    @Test
    fun `week double-zhou suffix not confused with dan`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"1-2","zcd":"第2-16周(双周)","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(2, courses[0].type)
    }

    @Test
    fun `week comma segment 1-8 11-16 with dan suffix`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"1-2","zcd":"1-8,11-16周(双)","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(2, courses.size)
        assertEquals(1, courses[0].startWeek); assertEquals(8, courses[0].endWeek)
        assertEquals(11, courses[1].startWeek); assertEquals(16, courses[1].endWeek)
    }


    @Test
    fun `room prefers cdmc over jasmc`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"1-2","zcd":"1-16周","jasmc":"甲上101","jxcd":"教学场地","cdmc":"真教室101","xm":"张老师"}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals("真教室101", courses[0].room)
    }

    @Test
    fun `teacher prefers xm over jsxm`() {
        val src = """{"kbList":[{"kcmc":"A","xqj":1,"jc":"1-2","zcd":"1-16周","cdmc":"","xm":"真教师","jsxm":"变体教师"}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals("真教师", courses[0].teacher)
    }

    @Test
    fun `day uses xqjmc text fallback when xqj missing`() {
        val src = """{"kbList":[{"kcmc":"A","jc":"1-2","zcd":"1-16周","cdmc":"","xm":"","xqjmc":"星期五"}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(5, courses[0].day)
    }

    @Test
    fun `day uses xqjmc zhou-tian alias for Sunday`() {
        val src = """{"kbList":[{"kcmc":"A","jc":"1-2","zcd":"1-16周","cdmc":"","xm":"","xqjmc":"周天"}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(7, courses[0].day)
    }


    @Test
    fun `bracketed theory kcmc preserved verbatim for GDMU issue 20`() {
        val src = """{"kbList":[{"kcmc":"市场营销学(理论)","xqj":1,"jc":"1-2","zcd":"1-16周","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals("市场营销学(理论)", courses[0].name)
    }

    @Test
    fun `bracketed experiment kcmc preserved verbatim for GDMU issue 20`() {
        val src = """{"kbList":[{"kcmc":"全口义齿工艺技术(实验)","xqj":2,"jc":"3-4","zcd":"1-16周","cdmc":"","xm":""}]}"""
        val courses = JwNewZfParser(src).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals("全口义齿工艺技术(实验)", courses[0].name)
    }
}
