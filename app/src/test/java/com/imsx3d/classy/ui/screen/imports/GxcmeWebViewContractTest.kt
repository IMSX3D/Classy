package com.imsx3d.classy.ui.screen.imports

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 广西机电职业技术学院（gxcme）取数 ↔ 解析契约锁。
 *
 * 这条链路跨三处，任何一处单独改动都会让导入静默失败，所以按
 * [JwYethanWebViewContractTest] 的同款写法把"两边说的是同一件事"钉住：
 *
 *   1. [JwWebViewLoginScreen] 必须把 `type=zf_new` 分发给 `ZF_NEW_FETCH_JS`；
 *   2. [JwZfNewFetchJs] 抓到的移动端 `kbList` 字段名，必须正好是
 *      [com.imsx3d.classy.data.jw.JwNewZfParser] 读取的那一套；
 *   3. JS 回传的 `periods[]` 必须被 native 侧解析成作息行（否则确认页会报
 *      「第 1 节时间不能为空」，2026-12-04 真机实锤）。
 *
 * 页面证据：`docs/gxcme-2026-12-04/`（入口、接口、节次行文本）。
 */
class GxcmeWebViewContractTest {

    private fun src(relative: String): String = sequenceOf(
        System.getProperty("sleepy.test.root")?.let { File(it, relative) },
        File(relative),
        File("app/$relative"),
    ).filterNotNull().firstOrNull { it.isFile }?.readText()
        ?: error("Unable to load $relative")

    private val fetchJs: String =
        src("src/main/java/com/imsx3d/classy/ui/screen/imports/JwZfNewFetchJs.kt")

    private val parser: String =
        src("src/main/java/com/imsx3d/classy/data/jw/JwNewZfParser.kt")

    private val loginScreen: String =
        src("src/main/java/com/imsx3d/classy/ui/screen/imports/JwWebViewLoginScreen.kt")

    @Test
    fun dispatch_routes_zf_new_to_the_fetch_js() {
        assertTrue(
            "zf_new 必须走 ZF_NEW_FETCH_JS，而不是 outerHTML 抓取",
            Regex("""school\.type\s*==\s*JwProtocol\.TYPE_ZF_NEW""").containsMatchIn(loginScreen),
        )
        assertTrue(
            "注入点必须是 ZF_NEW_FETCH_JS",
            loginScreen.contains("evaluateJavascript(ZF_NEW_FETCH_JS"),
        )
    }

    @Test
    fun mobile_rows_carry_the_fields_the_parser_reads() {
        // JS 侧：移动端 kbList 透传，只按 kcmc/xqj 过滤
        assertTrue("JS 必须按 kcmc 判定有效行", fetchJs.contains("row.kcmc"))
        assertTrue("JS 必须按 xqj 判定有效行", fetchJs.contains("row.xqj"))
        // Kotlin 侧：解析器读的就是同一批键
        for (field in listOf("\"kcmc\"", "\"xqj\"", "\"jcs\"", "\"zcd\"", "\"cdmc\"")) {
            assertTrue("JwNewZfParser 必须读取 $field", parser.contains(field))
        }
    }

    @Test
    fun mobile_endpoint_keeps_the_whole_semester_contract() {
        assertTrue(
            "移动端课表端点",
            fetchJs.contains("/kbcx/xskbcxMobile_cxXsKb.html"),
        )
        assertTrue(
            "菜单号 N2154（该校移动端「学生课表查询（按周次）」）",
            fetchJs.contains("'N2154'"),
        )
        assertTrue(
            "必须带 xnm/xqm",
            fetchJs.contains("'&xnm='") && fetchJs.contains("'&xqm='"),
        )
        assertTrue(
            "不能带 zs：带 zs 只返回单周，整学期会丢课",
            !fetchJs.contains("'&zs='"),
        )
    }

    @Test
    fun periods_wire_format_matches_the_native_consumer() {
        assertTrue("JS 必须回传 periods 数组", fetchJs.contains("periods:periods"))
        assertTrue(
            "native 侧必须按 node/start/end 解析",
            loginScreen.contains("optJSONArray(\"periods\")") &&
                loginScreen.contains("\"node\"") && loginScreen.contains("\"start\"") && loginScreen.contains("\"end\""),
        )
        assertTrue(
            "确认页要用抓到的节次时间预填作息",
            loginScreen.contains("onHtmlCaptured(data, school, periods"),
        )
    }

    @Test
    fun webvpn_prefix_is_kept_for_fetch_urls() {
        // 该校统一身份认证走校园 VPN，教务在 /webvpn/<b64>/.../jwglxt/ 下改写；
        // 若退回硬拼 '/jwglxt'，请求会被网关挡掉（2026-12-04 实锤）。
        assertTrue(
            "JS 必须从 pathname 截出 /jwglxt 之前的部分",
            fetchJs.contains("jwglxtAt") && fetchJs.contains("substring(0, jwglxtAt"),
        )
        assertTrue(
            "门户/登录页应静默放行",
            fetchJs.contains("/frontend_static/") && fetchJs.contains("login_slogin"),
        )
    }
}
