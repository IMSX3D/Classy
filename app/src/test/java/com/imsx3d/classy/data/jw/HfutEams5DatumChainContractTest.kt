package com.imsx3d.classy.data.jw

import org.junit.Assert.assertTrue
import org.junit.Test

class HfutEams5DatumChainContractTest {

    private fun loadSourceFile(path: String): String {
        for (p in listOf("src/main/java/$path", "app/src/main/java/$path")) {
            val f = java.io.File(p)
            if (f.isFile) return f.readText(Charsets.UTF_8)
        }
        error("source file $path should exist")
    }

    private fun extractEams5FetchJs(src: String): String {
        val marker = "private const val EAMS5_FETCH_JS = \"\"\""
        val start = src.indexOf(marker)
        assertTrue("EAMS5_FETCH_JS must exist", start >= 0)
        val bodyStart = start + marker.length
        val bodyEnd = src.indexOf("\"\"\"", bodyStart)
        assertTrue("EAMS5_FETCH_JS must close", bodyEnd > bodyStart)
        return src.substring(bodyStart, bodyEnd)
    }

    private fun webViewSource(): String =
        loadSourceFile("com/imsx3d/classy/ui/screen/imports/JwWebViewLoginScreen.kt")

    private fun js(): String = extractEams5FetchJs(webViewSource())

    @Test
    fun `v2 chain fetches info page for bizTypeId`() {
        val js = js()
        assertTrue("must GET for-std/course-table/info/<sid>", js.contains("/for-std/course-table/info/"))
        assertTrue("must parse bizTypeId from info html", js.contains("bizTypeId\\s*[=:]"))
    }

    @Test
    fun `v2 chain fetches get-data with bizTypeId and dataId`() {
        val js = js()
        assertTrue("must GET get-data endpoint", js.contains("/for-std/course-table/get-data?bizTypeId=' + biz"))
        assertTrue("get-data must pass dataId=sid", js.contains("&dataId=' + sid"))
        assertTrue("get-data must pass semesterId when known", js.contains("&semesterId=' + sem"))
    }

    @Test
    fun `v2 chain reads lessonIds from get-data response`() {
        val js = js()
        assertTrue("must read top-level lessonIds", js.contains("j.lessonIds"))
        assertTrue("must accept result-wrapped lessonIds", js.contains("j.result && j.result.lessonIds"))
    }

    @Test
    fun `studentId falls back to redirect final url info path`() {
        val js = js()
        assertTrue(
            "must fall back to finalUrl info path",
            js.contains("/for-std\\/course-table\\/info\\/(\\d+)/.exec(ctx.finalUrl)"),
        )
    }

    @Test
    fun `v2 datum body carries lessonIds and numeric studentId`() {
        val js = js()
        assertTrue("datum body must send parsed ids", js.contains("lessonIds: ids"))
        assertTrue("datum body must keep weekIndex", js.contains("weekIndex: ''"))
        assertTrue(
            "pure-digit studentId must be sent as Number (reference repo sends int)",
            js.contains("/^\\d+\$/.test(sid) ? Number(sid) : sid")
        )
    }

    @Test
    fun `v2 chain keeps v1 empty-lessonIds fallback for other schools`() {
        val js = js()
        assertTrue("must short-circuit get-data via Promise.resolve fallback", js.contains("Promise.resolve('')"))
        assertTrue("get-data must only run when biz parsed", js.contains("var chain = biz"))
    }

    @Test
    fun `v2 datum error message keeps original prefix`() {
        assertTrue(js().contains("POST schedule-table/datum 失败 HTTP ' + r.status"))
    }
}
