package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class SchoolDomainMatchTest {

    private fun loadCatalog(): List<JwSchoolInfo> {
        val f = sequenceOf(
            File("src/main/assets/schools.json"),
            File("app/src/main/assets/schools.json"),
        ).firstOrNull { it.isFile }
            ?: error("schools.json 应存在")
        return JwImportViewModel.parseSchoolsJson(f.readText(Charsets.UTF_8))
    }

    private fun match(url: String, catalog: List<JwSchoolInfo> = loadCatalog()): JwSchoolInfo? =
        SchoolDomainMatch.matchSchool(url, catalog)


    @Test
    fun `hfut portal url maps to hfut catalog entry`() {
        val hfut = match("https://one.hfut.edu.cn/")
        assertNotNull("one.hfut.edu.cn 应映射到合肥工业大学目录条目", hfut)
        assertEquals("合肥工业大学", hfut!!.name)
        assertEquals("eams5", hfut.type)
        assertEquals("https://jxglstu.hfut.edu.cn/eams5-student/for-std/course-table", hfut.url)
    }

    @Test
    fun `subdomain forms all map to hfut`() {
        for (host in listOf(
            "https://cas.hfut.edu.cn/cas/login",
            "https://jxglstu.hfut.edu.cn",
            "https://www.hfut.edu.cn",
        )) {
            assertEquals("合肥工业大学", match(host)!!.name)
        }
    }

    @Test
    fun `ahu portal subdomain maps to ahu catalog entry`() {
        val ahu = match("https://one.ahu.edu.cn/")
        assertNotNull("one.ahu.edu.cn 应映射到安徽大学目录条目 (同类失败形态预防)", ahu)
        assertEquals("安徽大学", ahu!!.name)
        assertEquals("eams5", ahu.type)
    }


    @Test
    fun `webvpn rewritten urls are excluded from domain mapping`() {
        val catalog = loadCatalog()
        assertNull(
            "WebVPN 路径重写 host 不可见, 禁映射",
            match("https://webvpn.hfut.edu.cn/http/77726476706e697374/eams5-student/for-std/course-table", catalog)
        )
        assertNull(
            match("https://webvpn.hfut.edu.cn/webvpn/jxglstu.hfut.edu.cn/eams5-student", catalog)
        )
        assertNull(
            match("https://jxglstu.webvpn.whatever.edu.cn/eams5-student/for-std/course-table", catalog)
        )
    }


    @Test
    fun `pending or legacy entries are not matched`() {
        val catalog = listOf(
            JwSchoolInfo(
                sortKey = "X", name = "某待适配大学", url = "",
                type = null, status = JwSchoolInfo.STATUS_PENDING
            ),
        )
        assertNull(match("https://portal.example.edu.cn/", catalog))
    }

    @Test
    fun `supported entry without url is not matched`() {
        val catalog = listOf(
            JwSchoolInfo(sortKey = "X", name = "无URL大学", url = "", type = null),
        )
        assertNull(match("https://portal.example.edu.cn/", catalog))
    }


    @Test
    fun `unknown domain returns null`() {
        assertNull(match("https://portal.someother-university.edu.cn/", loadCatalog()))
    }

    @Test
    fun `blank host returns null`() {
        assertNull(match("", loadCatalog()))
        assertNull(match("not a url at all", loadCatalog()))
    }


    @Test
    fun `registrable domain heuristic matches school catalog families`() {
        assertEquals("hfut.edu.cn", SchoolDomainMatch.registrableDomain("one.hfut.edu.cn"))
        assertEquals("hfut.edu.cn", SchoolDomainMatch.registrableDomain("jxglstu.hfut.edu.cn"))
        assertEquals("ahu.edu.cn", SchoolDomainMatch.registrableDomain("jw.ahu.edu.cn"))
        assertEquals("cumtb.edu.cn", SchoolDomainMatch.registrableDomain("jwxt.cumtb.edu.cn"))
        assertEquals("example.com", SchoolDomainMatch.registrableDomain("a.b.example.com"))
        assertEquals("localhost", SchoolDomainMatch.registrableDomain("localhost"))
        assertEquals("edu.cn", SchoolDomainMatch.registrableDomain("edu.cn"))
    }

    @Test
    fun `registrable domain is case and dot tolerant`() {
        assertEquals(
            "hfut.edu.cn",
            SchoolDomainMatch.registrableDomain(" ONE.HFUT.EDU.CN. ")
        )
    }
}
