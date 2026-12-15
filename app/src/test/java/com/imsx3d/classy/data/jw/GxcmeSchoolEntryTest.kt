package com.imsx3d.classy.data.jw

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 广西机电职业技术学院（gxcme，正方新版 jwglxt）入口回归。
 *
 * 入口事实（2026-12-04 实测，未登录状态即可复现）：
 *   - 入口是学校统一身份认证/VPN 门户 `https://sec.gxcme.edu.cn/frontend_static/frontend/login/index.html#/login`
 *     登录页（`zftal-ui-*` 资源、`#mm` 密码框、`DLSFBXYZM=0` 即未启用登录验证码）；
 *   - `/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html`、`xskbcx_cxXsgrkb.html`、`xskbcx_cxRjc.html`
 *     三个课表端点在未登录时一律 302 回上述登录页 —— 端口存在且属于标准正方新版，
 *     因此走 [com.imsx3d.classy.ui.screen.imports.ZF_NEW_FETCH_JS] 的三段接口，
 *     不再依赖 outerHTML 抓表格。
 *   - 主机对校外可直连（DNS 210.36.158.189，无需先登校园 VPN），故不配 `enableFetch`：
 *     该开关只影响强智 `/jsxsd/` 是否强推 fetch，对 zf_new 无作用。
 */
class GxcmeSchoolEntryTest {

    private val schoolName = "广西机电职业技术学院"
    private val expectedUrl = "https://sec.gxcme.edu.cn/frontend_static/frontend/login/index.html#/login"

    /** 登录后从门户点「教务系统」进入的地址（木云 WebVPN 改写形态），课表取数只在这个上下文里跑 */
    private val afterLoginUrl =
        "https://sec.gxcme.edu.cn/webvpn/AAA/BBB/jwglxt/xtgl/index_initMenu.html?vpn-0&jsdm=xs"

    private val mainJson: String by lazy {
        File("src/main/assets/schools.json").readText(Charsets.UTF_8)
    }
    private val fixtureJson: String by lazy {
        File("src/test/resources/jw/schools.json").readText(Charsets.UTF_8)
    }

    private fun entries(json: String): List<JSONObject> {
        val arr = JSONArray(json)
        return (0 until arr.length()).map { arr.getJSONObject(it) }
    }

    private fun entry(json: String): JSONObject {
        val matches = entries(json).filter { it.optString("name") == schoolName }
        assertEquals("$schoolName 必须有且仅有一条条目", 1, matches.size)
        return matches.single()
    }

    private fun aliases(e: JSONObject): List<String> =
        e.optJSONArray("aliases")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()

    @Test
    fun `entry is a selectable zf_new pointing at the school sso portal`() {
        val e = entry(mainJson)
        assertEquals("G", e.optString("sortKey"))
        assertEquals("guangxijidianzhiyejishuxueyuan", e.optString("sortKeyFull"))
        assertEquals(JwProtocol.TYPE_ZF_NEW, e.optString("type"))
        assertEquals(expectedUrl, e.optString("url"))
        assertEquals(
            "条目必须默认 supported，否则学校列表里点不进导入",
            JwSchoolInfo.STATUS_SUPPORTED,
            e.optString("status", JwSchoolInfo.STATUS_SUPPORTED),
        )
    }

    @Test
    fun `aliases cover domain pinyin and common short names`() {
        val a = aliases(entry(mainJson))
        for (q in listOf("gxcme", "广西机电", "机电职院")) {
            assertTrue("缺少搜索别名 '$q'（实际 $a）", q in a)
        }
    }

    @Test
    fun `zf new fetch bridge is picked for this url`() {
        val e = entry(mainJson)
        val school = JwSchoolInfo(
            sortKey = e.optString("sortKey"),
            name = schoolName,
            url = e.optString("url"),
            type = e.optString("type"),
        )
        // 只有 pick 返回 ZF_NEW，WebView 才会注入三段接口的 fetch JS；
        // 返回 null 会退回 outerHTML，而定格表格在新版正方里是 JS 渲染的空壳。
        // 门户页本身不注入 fetch（还没登录），登录后进入 /webvpn/.../jwglxt/ 才注入
        assertNull("门户页不应选到 fetch", JwFetchProtocol.pick(school, school.url))
        assertEquals(FetchKind.ZF_NEW, JwFetchProtocol.pick(school, afterLoginUrl))
        assertEquals("jwglxt", JwFetchProtocol.pathSegment(FetchKind.ZF_NEW))
        // URL 未带 gnmkdm 时必须回落到个人课表菜单号 N2151（与 JwZfNewFetchJs 一致）
        assertEquals("N2151", JwFetchProtocol.extractGnmkdm(school.url, "N2151"))
    }

    @Test
    fun `entry sits after Guangxi University in the file and sorts before Guangxi Keji Shifan`() {
        // 清单在文件里按 (sortKey, sortKeyFull) 落位: 广西大学(guangxidaxue)
        // → 广西机电(guangxijidian…) → 广西科技师范(guangxikeji…)。
        val all = entries(mainJson)
        val idx = all.indexOfFirst { it.optString("name") == schoolName }
        assertEquals("广西大学", all[idx - 1].optString("name"))
        assertEquals("广西科技师范学院", all[idx + 1].optString("name"))

        val sorted = all.sortedWith(
            compareBy({ it.optString("sortKey") }, { it.optString("sortKeyFull") }),
        )
        val names = sorted.map { it.optString("name") }
        assertTrue("广西大学 应排在 $schoolName 之前", names.indexOf("广西大学") < names.indexOf(schoolName))
        assertTrue("$schoolName 应排在 广西科技师范学院 之前", names.indexOf(schoolName) < names.indexOf("广西科技师范学院"))
    }

    @Test
    fun `test fixture copy stays identical to the main asset`() {
        // app/src/test/resources/jw/schools.json 是主资产的 1:1 副本；
        // 收录新校忘了同步会让 JwNewSchoolsTest 里的数量/条目断言悄悄落后。
        assertEquals("测试副本必须与 app/src/main/assets/schools.json 同步", mainJson, fixtureJson)
        entry(fixtureJson)
    }
}
