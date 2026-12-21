package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HfutIssue25UrlEntryTest {


    @Test
    fun `hfut eams5 course-table url detects eams5`() {
        assertEquals(
            JwProtocol.TYPE_EAMS5,
            JwImportViewModel.detectProtocolFromUrlForTest(
                "https://jxglstu.hfut.edu.cn/eams5-student/for-std/course-table"
            )
        )
    }

    @Test
    fun `hfut jxglstu bare host detects eams5`() {
        assertEquals(
            JwProtocol.TYPE_EAMS5,
            JwImportViewModel.detectProtocolFromUrlForTest("https://jxglstu.hfut.edu.cn")
        )
    }

    @Test
    fun `ahu supwisdom short prefix url detects eams5`() {
        assertEquals(
            JwProtocol.TYPE_EAMS5,
            JwImportViewModel.detectProtocolFromUrlForTest(
                "https://jw.ahu.edu.cn/student/for-std/course-table"
            )
        )
    }

    @Test
    fun `cumtb supwisdom short prefix url detects eams5`() {
        assertEquals(
            JwProtocol.TYPE_EAMS5,
            JwImportViewModel.detectProtocolFromUrlForTest(
                "https://jwxt.cumtb.edu.cn/student/for-std/course-table"
            )
        )
    }

    @Test
    fun `for-std path on unknown host detects eams5`() {
        assertEquals(
            JwProtocol.TYPE_EAMS5,
            JwImportViewModel.detectProtocolFromUrlForTest(
                "https://unknown-supwisdom.edu.cn/student/for-std/course-table"
            )
        )
    }

    @Test
    fun `for-std path without trailing slash detects eams5`() {
        assertEquals(
            JwProtocol.TYPE_EAMS5,
            JwImportViewModel.detectProtocolFromUrlForTest(
                "https://jw.ahu.edu.cn/student/for-std"
            )
        )
    }


    @Test
    fun `hfut portal home url is not eams5 anchor`() {
        assertNull(
            JwImportViewModel.detectProtocolFromUrlForTest("https://one.hfut.edu.cn/")
        )
    }

    @Test
    fun `forum-standard path is not eams5`() {
        assertNull(
            JwImportViewModel.detectProtocolFromUrlForTest("https://example.com/forum-standard")
        )
    }

    @Test
    fun `webvpn rewrite keeps host anchors invisible`() {
        assertNull(
            JwImportViewModel.detectProtocolFromUrlForTest(
                "https://webvpn.example.edu.cn/http/77726476706e697374/student/for-std/course-table"
            )
        )
        assertNull(
            JwImportViewModel.detectProtocolFromUrlForTest(
                "https://jxglstu.webvpn.example.edu.cn/eams5-student/for-std/course-table"
            )
        )
    }


    private fun loadResource(path: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream(path)
            ?: error("测试资源 $path 应存在")
        return stream.bufferedReader().use { it.readText() }
    }

    @Test
    fun `issue25 portal home fixture has no protocol fingerprint`() {
        val html = loadResource("jw/fixtures/eams5/hfut-portal-home-issue25.sample.html")
        assertNull(
            "门户 SPA 壳不得被 HTML 层误判为任何协议",
            JwImportViewModel.detectProtocolFromHtmlForTest(html)
        )
    }

    @Test
    fun `issue25 portal home fixture yields zero courses across all parsers`() {
        val html = loadResource("jw/fixtures/eams5/hfut-portal-home-issue25.sample.html")
        val (courses, _) = JwImportViewModel.tryAllParsersForTestWithAttempts(html)
        assertEquals("门户页喂任何 parser 都必须是 0 课 (issue #25 实际失败形态)", 0, courses.size)
    }

    @Test
    fun `issue25 portal course-timetable json is not parseable as eams5`() {
        val json = loadResource("jw/fixtures/eams5/hfut-portal-course-timetable-issue25.sample.json")
        val parser = JwEams5Parser(json)
        assertEquals("门户周切片 JSON 不得被 EAMS5 parser 解析出课 (防幻影导入)", 0, parser.generateCourseList().size)
        org.junit.Assert.assertTrue(
            "fixture 必须保留门户 API 真实字段名 (kcmc/skjc/cxjc), 否则脱敏时丢了证据价值",
            json.contains("\"kcmc\"") && json.contains("\"skjc\"") && json.contains("\"cxjc\"")
        )
    }
}
