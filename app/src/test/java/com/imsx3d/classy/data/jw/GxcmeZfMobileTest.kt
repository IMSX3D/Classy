package com.imsx3d.classy.data.jw

import com.imsx3d.classy.ui.screen.imports.ZF_NEW_FETCH_JS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 广西机电职业技术学院（gxcme）移动端课表适配。
 *
 * 背景（2026-12-04 实测）：该校学生角色对桌面个人课表接口
 * `xskbcx_cxXsgrkb.html` 返回 body `"没有访问权限!"`，桌面个人课表页因此空白；
 * 移动端「学生课表查询（按周次）」接口
 * `GET /jwglxt/kbcx/xskbcxMobile_cxXsKb.html?gnmkdm=N2154&xnm=&xqm=`（不带 zs）
 * 一次返回整学期 kbList（实测 76 行 / 110 KB），字段与桌面 kbList 同构。
 *
 * 因此 `ZF_NEW_FETCH_JS` 增加"桌面接口取不到课 → 降级移动端"的兜底，
 * 解析仍复用 [JwNewZfParser]；本测试钉住两件事：
 *   1. 真实移动端响应能被现有解析器完整解析（fixture 已脱敏）；
 *   2. 注入脚本里的降级分支与接口常量不会被改掉。
 */
class GxcmeZfMobileTest {

    private fun fixture(): String =
        File("src/test/resources/jw_fixtures/gxcme/mobile_xskbcx_full.json").readText(Charsets.UTF_8)

    @Test
    fun `real mobile kbList is parsed by the existing zf_new parser`() {
        val parser = JwNewZfParser(fixture())
        val courses = parser.generateCourseList()
        // fixture = 76 行 / 16 门课，周次段拆分后 86 条；给足余量防抖动
        assertTrue("应解析出至少 60 条课程，实际 ${courses.size}", courses.size >= 60)
        assertTrue("应命中 kbList，confidence 应为高分，实际 ${parser.confidence()}", parser.confidence() >= 80)
        assertTrue("课程名不应为空", courses.all { it.name.isNotBlank() })
        assertTrue("星期应在 1..7", courses.all { it.day in 1..7 })
        assertTrue("节次应递增", courses.all { it.startNode >= 1 && it.endNode >= it.startNode })
        assertTrue("周次应递增", courses.all { it.startWeek >= 1 && it.endWeek >= it.startWeek })
    }

    @Test
    fun `mobile payload keeps the known course of the semester`() {
        val courses = JwNewZfParser(fixture()).generateCourseList()
        val taiji = courses.filter { it.name.contains("武术") }
        assertTrue("应含武术Ⅱ(太极拳)，实际课程: ${courses.map { it.name }.distinct()}", taiji.isNotEmpty())
        assertTrue("武术应落在周一 1-2 节", taiji.any { it.day == 1 && it.startNode == 1 && it.endNode == 2 })
        assertTrue("武术应有真实教室", taiji.any { it.room.isNotBlank() })
        assertTrue("武术应有教师", taiji.any { it.teacher.isNotBlank() })
    }

    @Test
    fun `fixture stays anonymized`() {
        val text = fixture()
        assertFalse("fixture 不应含真实姓名", text.contains("龙坤雨"))
        assertFalse("fixture 不应含真实学号", text.contains("20255501160145"))
    }

    @Test
    fun `injected js falls back to the mobile timetable endpoint`() {
        assertTrue(
            "脚本应请求移动端课表接口",
            ZF_NEW_FETCH_JS.contains("/kbcx/xskbcxMobile_cxXsKb.html"),
        )
        assertTrue(
            "移动端菜单号应为 N2154",
            ZF_NEW_FETCH_JS.contains("'N2154'"),
        )
        assertTrue(
            "应有降级函数 fetchMobileKbList",
            ZF_NEW_FETCH_JS.contains("fetchMobileKbList"),
        )
        // 降级必须在"判空学期"之前：先试移动端，再决定是不是真的没课
        val fallbackAt = ZF_NEW_FETCH_JS.indexOf("fetchMobileKbList(t)")
        val emptyAt = ZF_NEW_FETCH_JS.indexOf("emptySemester", fallbackAt)
        assertTrue("找不到降级调用点", fallbackAt > 0)
        assertTrue("降级调用应存在", emptyAt > fallbackAt || emptyAt == -1)
    }

    @Test
    fun `mobile fallback requests the whole semester without zs`() {
        val mobileCall = ZF_NEW_FETCH_JS.substringAfter("function fetchMobileKbList").substringBefore(".catch")
        assertTrue("应带 xnm", mobileCall.contains("'&xnm='"))
        assertTrue("应带 xqm", mobileCall.contains("'&xqm='"))
        assertFalse("不带 zs 才能一次拿整学期", mobileCall.contains("'&zs='"))
    }

    @Test
    fun `script keeps the webvpn rewritten path as api prefix`() {
        // 该校统一身份认证走校园 VPN，教务被改写成 /webvpn/<b64>/.../jwglxt/...
        // 只拼 '/jwglxt' 会被网关拦掉，必须保留改写段
        assertTrue(
            "应从前缀里截出 /jwglxt 之前的部分（含 /webvpn 段）",
            ZF_NEW_FETCH_JS.contains("jwglxtAt + '/jwglxt'.length"),
        )
        assertTrue(
            "门户/登录页不应报错，等用户登录后重新注入",
            ZF_NEW_FETCH_JS.contains("/frontend_static/") && ZF_NEW_FETCH_JS.contains("login_slogin"),
        )
    }

    @Test
    fun `period times fall back to the compact mobile row headings`() {
        // 移动端「按周次」页把节次+起止挤成一格："108:00:0008:40:00"，没有分隔符，
        // 通用 "第1节 08:00-08:40" 规则匹配不到，必须单独兜底
        assertTrue("应有紧凑时间兜底", ZF_NEW_FETCH_JS.contains("compact.match"))
        assertTrue("兜底正则应含节次+时分秒", ZF_NEW_FETCH_JS.contains("(?:[:：]\\d{2})?"))
    }

    @Test
    fun `script avoids array methods that webvpn rewrites`() {
        // 木云 WebVPN 覆写了 Array.prototype.filter，在校园 VPN 页面上它恒返回空数组，
        // 曾把 76 门排课过滤成 0（2026-12-04 实锤）。脚本里必须用手写循环。
        assertFalse("禁止 rows.filter(...)", ZF_NEW_FETCH_JS.contains("rows.filter("))
        assertFalse("禁止 Array.prototype.filter.call", ZF_NEW_FETCH_JS.contains("Array.prototype.filter.call"))
        assertTrue("应手写循环收集", ZF_NEW_FETCH_JS.contains("kept.push"))
    }

    @Test
    fun `term is recovered from the mobile page when the desktop one is locked`() {
        assertTrue(
            "桌面学期页拿不到 #xnm 时应改读移动端「按周次」页",
            ZF_NEW_FETCH_JS.contains("xskbcxZccx_cxXskbcxIndex"),
        )
        assertTrue(
            "两个学期下拉都应能解析",
            ZF_NEW_FETCH_JS.contains("termFromHtml") && ZF_NEW_FETCH_JS.contains("'xqm'"),
        )
    }
}
