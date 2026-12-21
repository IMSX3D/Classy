package com.imsx3d.classy.ui.screen.imports

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JwQzAppWebViewContractTest {

    private val source: String = sequenceOf(
        System.getProperty("sleepy.test.root")?.let { java.io.File(it, "app/src/main/java/com/imsx3d/classy/ui/screen/imports/JwWebViewLoginScreen.kt") },
        java.io.File("app/src/main/java/com/imsx3d/classy/ui/screen/imports/JwWebViewLoginScreen.kt"),
    ).filterNotNull().firstOrNull { it.isFile }?.readText() ?: error("Unable to load JwWebViewLoginScreen.kt source")

    @Test
    fun qzAppWebView_dispatch_selects_a_dedicated_fetch_branch() {
        assertTrue(
            "Capturing qz_app must not fall through to the generic Wisedu dqxnxq/xskcb flow",
            Regex("""school\.type\s*==\s*JwProtocol\.TYPE_QZ_APP""").containsMatchIn(source)
        )
        assertTrue(
            "There must be a dedicated qz_app fetch JS constant",
            source.contains("QZ_APP_FETCH_JS")
        )
    }

    @Test
    fun qzAppFetchJs_discovers_ApiUrl_via_serverconfig_and_posts_curriculum() {
        val start = source.indexOf("const val QZ_APP_FETCH_JS")
        val end = source.indexOf("const val WHUT_FETCH_JS")
        assertTrue("QZ_APP_FETCH_JS constant missing or after WHUT_FETCH_JS", start >= 0 && end > start)
        val js = source.substring(start, end)

        assertTrue("必须 GET 相对 serverconfig.json", js.contains("serverconfig.json"))
        assertTrue("必须有 /dist/serverconfig.json 回退", js.contains("/dist/serverconfig.json"))
        assertTrue("必须读 ApiUrl 字段", js.contains("ApiUrl"))
        assertFalse("禁止硬编码 /njwhd 前缀", js.contains("/njwhd"))

        assertTrue("必须从 sessionStorage 取 Token", js.contains("sessionStorage.getItem('Token')"))
        assertTrue("必须带 token 请求头", js.contains("'token': token") || js.contains("\"token\": token"))

        assertTrue("必须 POST /student/curriculum (带 week 参数)",
            js.contains("/student/curriculum?week="))
        assertTrue("必须先取 /teachingWeek 周数列表",
            js.contains("/teachingWeek"))
        assertTrue("必须按周数循环抓取 (week=' + w)",
            Regex("""week='\s*\+\s*w""").containsMatchIn(js))
        assertTrue("必须合并多周响应成 {weeks:[…]} 组合源", js.contains("weeks:"))
        assertTrue("必须 method:'POST'", js.contains("method:'POST'"))
        assertTrue("必须 credentials:'include'", js.contains("credentials:'include'"))

        assertTrue("必须识别 code=='401' 过期", js.contains("401"))
        assertTrue("必须经 __sleepyBridge.onWiseduResult 回传",
            js.contains("__sleepyBridge.onWiseduResult"))
        assertTrue("必须 {ok,data} 信封", js.contains("ok:true") && js.contains("data:"))

        assertFalse("JS 禁现 classTime", js.contains("classTime"))
        assertFalse("JS 禁现 classWeek", js.contains("classWeek"))
        assertFalse("JS 禁现 classWeekDetails", js.contains("classWeekDetails"))
        assertFalse("JS 禁现 courseName", js.contains("courseName"))
    }
}
