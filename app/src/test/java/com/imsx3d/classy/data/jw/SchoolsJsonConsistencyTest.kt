package com.imsx3d.classy.data.jw

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SchoolsJsonConsistencyTest {

    private val schoolsJson: String by lazy {
        File("src/main/assets/schools.json").readText(Charsets.UTF_8)
    }

    private data class Entry(val name: String, val type: String?, val url: String)

    private fun loadEntries(): List<Entry> {
        val arr = JSONArray(schoolsJson)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Entry(o.optString("name", ""), o.optString("type", "").ifBlank { null }, o.optString("url", ""))
        }
    }

    @Test
    fun `every school type is a declared protocol constant`() {
        val declared = setOf(
            JwProtocol.TYPE_ZF, JwProtocol.TYPE_ZF_1, JwProtocol.TYPE_ZF_NEW,
            JwProtocol.TYPE_URP, JwProtocol.TYPE_URP_NEW,
            JwProtocol.TYPE_QZ, JwProtocol.TYPE_QZ_OLD, JwProtocol.TYPE_QZ_CRAZY,
            JwProtocol.TYPE_QZ_BR, JwProtocol.TYPE_QZ_WITH_NODE, JwProtocol.TYPE_QZ_IEAS,
            JwProtocol.TYPE_QZ_APP, JwProtocol.TYPE_UCAS,
            JwProtocol.TYPE_CF, JwProtocol.TYPE_CF_NEW, JwProtocol.TYPE_PKU, JwProtocol.TYPE_BNUZ,
            JwProtocol.TYPE_HNUST, JwProtocol.TYPE_HNIU, JwProtocol.TYPE_WISEDU,
            JwProtocol.TYPE_CQU, JwProtocol.TYPE_CHAOXING, JwProtocol.TYPE_BOYA_PP, JwProtocol.TYPE_EAMS5,
            JwProtocol.TYPE_SEU, JwProtocol.TYPE_ZJU, JwProtocol.TYPE_USTC,
            JwProtocol.TYPE_SCU,
            JwProtocol.TYPE_NEU,
            JwProtocol.TYPE_WHUT, JwProtocol.TYPE_CLASSIC_EAMS,
            JwProtocol.TYPE_BJTU,
            JwProtocol.TYPE_YETHAN,
            JwProtocol.TYPE_XJU_POST,
            JwProtocol.TYPE_KUST,
            JwProtocol.TYPE_NUIT,
            JwProtocol.TYPE_GXZYXYSY,
        )
        val bad = loadEntries().filter { it.type != null && it.type !in declared }
        assertEquals("type 未在 JwProtocol 声明的条目: ${bad.map { it.name to it.type }}", 0, bad.size)
    }

    @Test
    fun `every school type is routable to a parser`() {
        val unrouted = loadEntries().filter { it.type != null && !JwImportViewModel.isRoutable(it.type) }
        assertEquals("无法路由的条目: ${unrouted.map { it.name to it.type }}", 0, unrouted.size)
    }

    @Test
    fun `every school type exposes displayName and category`() {
        val bad = loadEntries().filter {
            it.type != null && (JwProtocol.displayName(it.type).isBlank() || JwProtocol.category(it.type).isBlank())
        }
        assertEquals("displayName/category 缺失的 type: ${bad.map { it.type }}", 0, bad.size)
    }

    @Test
    fun `every school entry has non-blank url`() {
        val blank = loadEntries().filter { it.url.isBlank() }
        assertEquals("URL 为空的条目: ${blank.map { it.name }}", 0, blank.size)
    }

    @Test
    fun `at least 14 protocol types are exercised by the school list`() {
        val used = loadEntries().mapNotNull { it.type }.toSet()
        val exercised = JwProtocol.ALL_TYPES.count { it in used }
        assertTrue("schools.json 至少覆盖 14 个 type, 实际 $used (exercised=$exercised)", exercised >= 14)
    }

    @Test
    fun `all routable types can actually parse a trivial source without crashing`() {
        for (t in JwProtocol.ALL_TYPES) {
            if (!JwImportViewModel.isRoutable(t)) continue
            val parser = JwParserRegistry.parserFor(t, "<html><body></body></html>")
            assertNotNull("type=$t 应产出 JwParser 实例", parser)
        }
    }

    @Test
    fun `explicitly listed drift-prone types have live entries`() {
        val types = loadEntries().mapNotNull { it.type }
        for (t in listOf(JwProtocol.TYPE_HNUST, JwProtocol.TYPE_CF, JwProtocol.TYPE_PKU, JwProtocol.TYPE_BNUZ)) {
            assertTrue("type=$t 应至少有 1 所学校", types.count { it == t } >= 1)
        }
        val hnust = loadEntries().filter { it.type == JwProtocol.TYPE_HNUST }
        assertEquals(3, hnust.size)
    }

    @Test
    fun `B-batch first wave (seu zju ustc scu) has at least one live entry each`() {
        val types = loadEntries().mapNotNull { it.type }
        for (t in listOf(JwProtocol.TYPE_SEU, JwProtocol.TYPE_ZJU, JwProtocol.TYPE_USTC, JwProtocol.TYPE_SCU, JwProtocol.TYPE_NEU)) {
            assertTrue("B档第一波 type=$t 应至少有 1 所学校", types.count { it == t } >= 1)
        }
    }

    @Test
    fun `status field if present is one of the known lifecycle values`() {
        val known = setOf("supported", "pending", "grad_supported", "grad_pending", "legacy")
        val arr = JSONArray(schoolsJson)
        val bad = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i).optString("status", "")
            if (s.isNotBlank() && s !in known) bad.add("${arr.getJSONObject(i).optString("name")}=$s")
        }
        assertEquals("非法 status 值: $bad", 0, bad.size)
    }
}
