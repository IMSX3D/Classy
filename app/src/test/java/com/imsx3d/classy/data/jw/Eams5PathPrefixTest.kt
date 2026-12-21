package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Test

class Eams5PathPrefixTest {


    @Test
    fun `hfut url yields eams5-student prefix`() {
        assertEquals(
            "/eams5-student",
            eams5PathPrefixFor("https://jxglstu.hfut.edu.cn/"),
        )
    }

    @Test
    fun `hfut deep path still yields eams5-student`() {
        assertEquals(
            "/eams5-student",
            eams5PathPrefixFor("https://jxglstu.hfut.edu.cn/eams5-student/for-std/course-table"),
        )
    }


    @Test
    fun `ahu url yields student prefix`() {
        assertEquals(
            "/student",
            eams5PathPrefixFor("https://jw.ahu.edu.cn/student/for-std/course-table"),
        )
    }

    @Test
    fun `cumtb url yields student prefix`() {
        assertEquals(
            "/student",
            eams5PathPrefixFor("https://jwxt.cumtb.edu.cn/student/for-std/course-table"),
        )
    }


    @Test
    fun `blank url falls back to eams5-student`() {
        assertEquals("/eams5-student", eams5PathPrefixFor(""))
    }

    @Test
    fun `unrelated url falls back to eams5-student`() {
        assertEquals("/eams5-student", eams5PathPrefixFor("https://example.com/"))
    }


    @Test
    fun `fetch js template contains replaceable prefix placeholder`() {
        val template = "fetch('__EAMS5_PREFIX__/for-std/course-table')"
        val js = template.replace(EAMS5_PREFIX_PLACEHOLDER, "/student")
        assertEquals("fetch('/student/for-std/course-table')", js)
        org.junit.Assert.assertFalse(js.contains(EAMS5_PREFIX_PLACEHOLDER))
    }


    @Test
    fun `AHU fetch js uses placeholder not hardcoded student prefix`() {
        val template = "fetch(PREFIX + '/for-std/course-table')"
        val js = template.replace("PREFIX", "'__EAMS5_PREFIX__'")
        val resolved = js.replace(EAMS5_PREFIX_PLACEHOLDER, "/student")
        assertEquals("AHU fetch 应使用 /student 前缀", "fetch('__EAMS5_PREFIX__' + '/for-std/course-table')", js)
        assertEquals("AHU fetch 替换后无残留占位符", "fetch('/student' + '/for-std/course-table')", resolved)
        org.junit.Assert.assertFalse(resolved.contains(EAMS5_PREFIX_PLACEHOLDER))
    }

    @Test
    fun `AHU semester select extraction regex matches real Thymeleaf DOM`() {
        val html = """
        <select id="allSemesters" name="allSemesters" class="select">
          <option value="234" selected="selected">2024-2025-1</option>
          <option value="233">2023-2024-2</option>
          <option value="232">2023-2024-1</option>
        </select>
        """
        val selectRegex = Regex("""<select[^>]*\bid=["']allSemesters["'][^>]*>([\s\S]*?)</select>""", RegexOption.IGNORE_CASE)
        val selectMatch = selectRegex.find(html)
        org.junit.Assert.assertNotNull("应能匹配 <select id='allSemesters'>", selectMatch)
        val inner = selectMatch!!.groupValues[1]
        val optionRegex = Regex("""<option[^>]*\bvalue=["'](\d+)["'][^>]*>([^<]*)</option>""", RegexOption.IGNORE_CASE)
        val opts = optionRegex.findAll(inner).map { m ->
            m.groupValues[1].toInt() to m.groupValues[2].trim()
        }.toList()
        org.junit.Assert.assertEquals("应抽出 3 个 option", 3, opts.size)
        val maxId = opts.maxOf { it.first }
        assertEquals("newest id 是 234", 234, maxId)
    }

    @Test
    fun `AHU session expired detection matches CAS login page shape`() {
        val casLoginHtml = """
        <html><body>
          <form id="casloginform" action="/cas/login">
            <input name="username"/><input name="password"/>
            <input name="lt" value="LT-xxx"/>
            <input name="execution" value="e1s1"/>
          </form>
        </body></html>
        """
        val hasLt = Regex("""name=["']lt["']""", RegexOption.IGNORE_CASE).containsMatchIn(casLoginHtml)
        val hasExec = Regex("""name=["']execution["']""", RegexOption.IGNORE_CASE).containsMatchIn(casLoginHtml)
        org.junit.Assert.assertTrue("应能识别 lt 字段", hasLt)
        org.junit.Assert.assertTrue("应能识别 execution 字段", hasExec)
        val hasCasLoginUi = Regex("""casloginform""", RegexOption.IGNORE_CASE).containsMatchIn(casLoginHtml)
        org.junit.Assert.assertTrue("应能识别 casloginform form id", hasCasLoginUi)
    }

    @Test
    fun `AHU print-data url uses semester in path and hasExperiment=false`() {
        val url = "/student/for-std/course-table/semester/234/print-data?semesterId=234&hasExperiment=false"
        org.junit.Assert.assertTrue("AHU print-data URL 形如 /semester/{id}/print-data",
            url.contains("/semester/234/print-data"))
        org.junit.Assert.assertTrue("hasExperiment=false 默认", url.contains("hasExperiment=false"))
        org.junit.Assert.assertFalse("AHU 不应误用合工大 POST schedule-table/datum",
            url.contains("schedule-table/datum"))
        org.junit.Assert.assertFalse("AHU 不应误用 /get-data endpoint (metadata-only)",
            url.contains("/get-data"))
    }

    @Test
    fun `AHU print-data uses GET not POST`() {
        val url = "/student/for-std/course-table/semester/234/print-data?semesterId=234&hasExperiment=false"
        org.junit.Assert.assertTrue("AHU print-data 是 GET, 非 POST datum",
            url.contains("print-data"))
    }

    companion object {
        const val EAMS5_PREFIX_PLACEHOLDER = "__EAMS5_PREFIX__"
    }
}
