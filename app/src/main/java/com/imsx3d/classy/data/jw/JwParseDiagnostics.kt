package com.imsx3d.classy.data.jw

import org.jsoup.Jsoup

object JwParseDiagnostics {

    enum class Category {
        SESSION_EXPIRED,
        NO_TABLE_CONTAINER,
        HEADER_NO_NODE,
        IMAGE_OR_EMPTY_CELLS,
        EMPTY_SEMESTER,
        WRONG_PROTOCOL,
        UNKNOWN_EMPTY,
    }

    data class ParserAttempt(
        val parserName: String,
        val courseCount: Int,
        val exception: String?,
    )

    data class Result(
        val category: Category,
        val attempts: List<ParserAttempt>,
        val matchedFeatures: List<String>,
        val courseCount: Int,
        val userMessage: String,
    )

    val LOGOUT_REDIRECT: Regex = Regex(
        """(?is)<script[^>]*>\s*(?:window\.)?(?:parent|top)\.location(?:\.href)?\s*=\s*['"]logout\.aspx['"]\s*;?\s*</script>"""
    )

    fun classify(html: String, url: String, school: JwSchoolInfo?, parsersAttempted: List<ParserAttempt>): Result {
        require(html.isNotBlank()) { "html 不能为空" }
        val doc = Jsoup.parse(html)
        val bodyText = doc.body()?.text() ?: ""
        val matched = mutableListOf<String>()

        val loginMarkers = listOf(
            "logout-redirect" to LOGOUT_REDIRECT,
            "login_slogin" to Regex("""login_slogin|csrfToken|csrftoken"""),
            "登录" to Regex("""用户登录|请输入密码|请输入账号|登录系统|统一身份认证登录|请重新登录"""),
            "captcha" to Regex("""kaptcha|verifycode|RANDOMCODE|输入验证码|CheckCode"""),
            "logon" to Regex("""Logon\.do\?method=logon|/jsxsd/xk/LoginToXk|Logon\.do"""),
            "cas" to Regex("""iaaa\.pku\.edu\.cn|/cas/login|casAuth"""),
            "viewstate" to Regex("""__VIEWSTATE|ASP\.NET_SessionId"""),
        )
        var loginHit = false
        for ((name, re) in loginMarkers) {
            if (re.containsMatchIn(html)) {
                matched += name
                loginHit = true
            }
        }
        val formAction = doc.select("form[action]").firstOrNull()?.attr("action") ?: ""
        val looksLikeLogin = loginHit ||
                (formAction.isNotBlank() &&
                    (formAction.contains("login", ignoreCase = true) ||
                     formAction.contains("Logon", ignoreCase = true) ||
                     formAction.contains("slogin", ignoreCase = true)) &&
                    !formAction.contains("xskbcx", ignoreCase = true) &&
                    !formAction.contains("xskb", ignoreCase = true))
        if (looksLikeLogin) {
            return Result(
                category = Category.SESSION_EXPIRED,
                attempts = parsersAttempted,
                matchedFeatures = matched,
                courseCount = 0,
                userMessage = "登录页与会话过期：检测到 ${matched.joinToString("/")}，" +
                    "请确认已完成登录并停留在「个人课表」页（而非登录页或首页）"
            )
        }

        val emptySemesterMarkers = listOf(
            "暂无课表", "暂无课程", "本学期暂无", "本学期无课",
            "尚未产生课表数据", "本学期暂无课表数据", "未查询到课表",
            "没有可选的课程", "未排课"
        )
        val emptyHit = emptySemesterMarkers.firstOrNull { bodyText.contains(it) }
        if (emptyHit != null) {
            matched += emptyHit
            return Result(
                category = Category.EMPTY_SEMESTER,
                attempts = parsersAttempted,
                matchedFeatures = matched,
                courseCount = 0,
                userMessage = "页面声明本学期暂无课程：\"" + emptyHit + "\"。请确认已选对学期，" +
                    "或下学期开学后再导入"
            )
        }

        val containerMarkers = listOf(
            "id=Table1" to Regex("""(?i)id\s*=\s*["']Table1["']"""),
            "id=kbtable" to Regex("""(?i)id\s*=\s*["']kbtable["']"""),
            "id=table1" to Regex("""(?i)id\s*=\s*["']table1["']"""),
            "kbList" to Regex("""["']kbList["']"""),
            "kbxx" to Regex("""var\s+kbxx\s*=|kbxx\s*=\s*\["""),
            "kbgrid" to Regex("kbgrid_table|kbgrid_view"),
            "kblist" to Regex("kblist_table"),
            "dateList" to Regex("""["']dateList["']"""),
            "datagrid" to Regex("""\.datagrid\b|class\s*=\s*["'][^"']*datagrid"""),
            "displayTag" to Regex("""class\s*=\s*["'][^"']*displayTag"""),
        )
        val containerHits = containerMarkers.filter { (_, re) -> re.containsMatchIn(html) }.map { it.first }
        if (containerHits.isEmpty()) {
            matched += "no_container"
            return Result(
                category = Category.NO_TABLE_CONTAINER,
                attempts = parsersAttempted,
                matchedFeatures = matched,
                courseCount = 0,
                userMessage = "未找到课表容器（Table1 / kbtable / kbList / dateList 均缺失）。" +
                    "可能原因：①抓取协议与实际教务系统不匹配；②WebView 抓取时机过早，课表尚未加载；" +
                    "③页面为图片课表或跨域 iframe"
            )
        }
        matched += containerHits

        val hasNodeHeader = Regex("""第\s*[一二三四五六七八九十0-9]+\s*节""").containsMatchIn(bodyText)
        if (!hasNodeHeader && containerHits.any { it != "kbList" && it != "dateList" && it != "kbxx" }) {
            return Result(
                category = Category.HEADER_NO_NODE,
                attempts = parsersAttempted,
                matchedFeatures = matched,
                courseCount = 0,
                userMessage = "找到课表容器（${containerHits.joinToString("/")}）但未识别到逐节行头。" +
                    "可能原因：①该课表为图片截图，请改用 HTML/CSV 文件导入或手动添加；" +
                    "②组头被合并（如'第一节-第二节'），请反馈开发者适配"
            )
        }

        val imgInTable = doc.select("table img").size + doc.select("td img").size
        val imgWithLongAlt = doc.select("img").count { it.attr("alt").length >= 3 }
        if (imgInTable >= 2 || imgWithLongAlt >= 1) {
            return Result(
                category = Category.IMAGE_OR_EMPTY_CELLS,
                attempts = parsersAttempted,
                matchedFeatures = matched + "img_in_table",
                courseCount = 0,
                userMessage = "课表单元格为图片（检测到 $imgInTable 个 <img>），Classy 无法识别。" +
                    "建议改用 HTML/CSV 文件导入，或手动添加课程"
            )
        }

        val schoolType = school?.type
        val expectedFamily = when (schoolType) {
            JwProtocol.TYPE_ZF, JwProtocol.TYPE_ZF_1 -> setOf("id=Table1")
            JwProtocol.TYPE_ZF_NEW -> setOf("kbList", "kbgrid", "kblist")
            JwProtocol.TYPE_QZ, JwProtocol.TYPE_QZ_CRAZY, JwProtocol.TYPE_QZ_BR,
            JwProtocol.TYPE_QZ_WITH_NODE, JwProtocol.TYPE_QZ_OLD -> setOf("id=kbtable")
            JwProtocol.TYPE_URP_NEW -> setOf("dateList")
            JwProtocol.TYPE_URP -> setOf("displayTag")
            JwProtocol.TYPE_CF -> setOf("kbxx")
            JwProtocol.TYPE_PKU -> setOf("datagrid")
            JwProtocol.TYPE_BNUZ -> setOf("id=table1", "id=Table1")
            else -> null
        }
        if (expectedFamily != null && containerHits.none { it in expectedFamily }) {
            return Result(
                category = Category.WRONG_PROTOCOL,
                attempts = parsersAttempted,
                matchedFeatures = matched,
                courseCount = 0,
                userMessage = "抓取协议与学校配置不一致：学校标注 $schoolType，" +
                    "但页面容器为 ${containerHits.joinToString("/")}。" +
                    "可能原因：①学校已切换教务系统，请反馈开发者更新 schools.json；" +
                    "②抓取时机过早；③页面为图片课表"
            )
        }

        return Result(
            category = Category.UNKNOWN_EMPTY,
            attempts = parsersAttempted,
            matchedFeatures = matched,
            courseCount = 0,
            userMessage = "解析结果为空，但未找到明确原因。请尝试重新加载页面或反馈开发者。" +
                "（诊断特征：${matched.take(5).joinToString("/")}）"
        )
    }
}
