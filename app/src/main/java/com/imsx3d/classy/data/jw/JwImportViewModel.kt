package com.imsx3d.classy.data.jw

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.data.AppDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

class JwImportViewModel(application: Application) : AndroidViewModel(application) {

    private val _schools = MutableStateFlow<List<JwSchoolInfo>>(emptyList())
    val schools: StateFlow<List<JwSchoolInfo>> = _schools.asStateFlow()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    private val schoolDirectoryLoader = LocalSchoolDirectoryLoader(viewModelScope) {
        withContext(Dispatchers.IO) {
            val app = getApplication<Application>()
            val text = app.assets.open("schools.json")
                .bufferedReader().use { it.readText() }
            parseSchoolsJson(text)
        }
    }

    internal val schoolDirectoryState: StateFlow<SchoolDirectoryState> = schoolDirectoryLoader.state

    init {
        reloadSchoolDirectory()
    }

    internal fun reloadSchoolDirectory() {
        schoolDirectoryLoader.reload { _schools.value = it }
    }

    var lastAttempts: List<JwParserRegistry.ParserAttempt> = emptyList()
        private set

    suspend fun parseHtml(html: String, protocolType: String, school: JwSchoolInfo? = null): List<JwCourse> = withContext(Dispatchers.IO) {
        val session=System.nanoTime()
        val start=System.nanoTime()
        fun log(result: String, count: Int = 0, attempts: List<JwParserRegistry.ParserAttempt> = emptyList()) {
            com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.IMPORT,
                com.imsx3d.classy.diagnostics.DiagnosticField.STEP to "parse",
                com.imsx3d.classy.diagnostics.DiagnosticField.SCHOOL to (school?.catalogNumber ?: "custom"),
                com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to result,
                com.imsx3d.classy.diagnostics.DiagnosticField.SESSION to session,
                com.imsx3d.classy.diagnostics.DiagnosticField.COUNT to count,
                com.imsx3d.classy.diagnostics.DiagnosticField.DURATION_MS to ((System.nanoTime()-start)/1_000_000))
            attempts.forEach { attempt ->
                com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.IMPORT,
                    com.imsx3d.classy.diagnostics.DiagnosticField.STEP to "parse",
                    com.imsx3d.classy.diagnostics.DiagnosticField.SCHOOL to (school?.catalogNumber ?: "custom"),
                    com.imsx3d.classy.diagnostics.DiagnosticField.PROTOCOL to (attempt.type ?: "unknown"),
                    com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to if(attempt.exception!=null || attempt.courseCount==0) "failure" else "success",
                    com.imsx3d.classy.diagnostics.DiagnosticField.COUNT to attempt.courseCount,
                    com.imsx3d.classy.diagnostics.DiagnosticField.SESSION to session)
            }
        }
        log("start")
        try {
            val (result, attempts)=if(protocolType.isBlank()) JwParserRegistry.selectBest(html, declaredType=null)
                else parseHtmlStatic(html,protocolType)
            lastAttempts=attempts
            lastDiagAttempts=attempts.map { JwParseDiagnostics.ParserAttempt(it.parserName,it.courseCount,it.exception) }
            log(if(result.isEmpty()) "failure" else "success",result.size,attempts)
            result
        } catch(cancel: kotlinx.coroutines.CancellationException) { log("cancel");throw cancel }
        catch(error: Exception) { log("failure",attempts=(error as? JwParseException)?.attempts.orEmpty());throw error }
    }

    var lastDiagAttempts: List<JwParseDiagnostics.ParserAttempt> = emptyList()
        private set

    private fun tryAllParsers(html: String, declaredType: String?): List<JwCourse> {
        val (best, attempts) = JwParserRegistry.selectBest(html, declaredType)
        lastAttempts = attempts
        return best
    }

    fun detectProtocolFromUrl(url: String): String? = inferProtocolFromUrl(url)

    fun detectProtocolFromHtml(html: String): String? = detectProtocolFromHtmlImpl(html)

    fun detectProtocol(html: String, url: String? = null): String? {
        url?.takeIf { it.isNotBlank() }?.let { u ->
            detectProtocolFromUrlImpl(u.lowercase())?.let { return it }
        }
        return detectProtocolFromHtmlImpl(html)
    }

    companion object {
        fun parseSchoolsJson(text: String): List<JwSchoolInfo> {
            val arr = JSONArray(text)
            val list = ArrayList<JwSchoolInfo>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                if (obj.keys().asSequence().any { it.startsWith("_") }) continue
                val aliasesArr = obj.optJSONArray("aliases")
                val aliases = if (aliasesArr != null) {
                    (0 until aliasesArr.length()).map { aliasesArr.getString(it) }
                } else emptyList()
                list += JwSchoolInfo(
                    sortKey = obj.optString("sortKey", ""),
                    name = obj.optString("name", ""),
                    url = obj.optString("url", ""),
                    type = obj.optString("type", "").ifBlank { null },
                    status = obj.optString("status", "").ifBlank { JwSchoolInfo.STATUS_SUPPORTED }
                        .let { raw ->
                            when (raw) {
                                JwSchoolInfo.STATUS_PENDING -> JwSchoolInfo.STATUS_PENDING
                                JwSchoolInfo.STATUS_LEGACY -> JwSchoolInfo.STATUS_LEGACY
                                JwSchoolInfo.STATUS_GRAD_SUPPORTED -> JwSchoolInfo.STATUS_GRAD_SUPPORTED
                                JwSchoolInfo.STATUS_GRAD_PENDING -> JwSchoolInfo.STATUS_GRAD_PENDING
                                else -> JwSchoolInfo.STATUS_SUPPORTED
                            }
                        },
                    aliases = aliases,
                    sortKeyFull = obj.optString("sortKeyFull", ""),
                    catalogNumber = i + 1
                )
            }
            return list
        }

        internal fun dispatchParser(html: String, protocolType: String): JwParser =
            JwParserRegistry.parserFor(protocolType, html)

        @JvmStatic
        fun tryAllParsersForTest(html: String): List<JwCourse> =
            JwParserRegistry.selectBest(html, declaredType = null).first

        @JvmStatic
        fun tryAllParsersForTestWithAttempts(html: String): Pair<List<JwCourse>, List<JwParserRegistry.ParserAttempt>> =
            JwParserRegistry.selectBest(html, declaredType = null)

        @JvmStatic
        fun isRoutable(type: String): Boolean = try {
            JwParserRegistry.parserFor(type, "<html></html>")
            true
        } catch (e: IllegalArgumentException) { false }

        @JvmStatic
        fun parseZfNewBridgeResult(raw: String): Triple<Boolean, String, String> {
            return try {
                val obj = org.json.JSONObject(raw)
                if (obj.optBoolean("ok", false)) {
                    val data = obj.optString("data", "")
                    if (obj.optString("format", "") != "zf_new") {
                        Triple(false, "", "OTHER")
                    } else if (data.isBlank()) {
                        Triple(false, "", "FORMAT_ERROR")
                    } else {
                        Triple(true, data, "")
                    }
                } else {
                    val kind = obj.optString("kind", "OTHER")
                    val err = obj.optString("err", "")
                    Triple(false, err, kind)
                }
            } catch (e: Exception) {
                Triple(false, e.message ?: "parse failed", "FORMAT_ERROR")
            }
        }

        internal fun parseHtmlStatic(
            html: String,
            protocolType: String,
        ): Pair<List<JwCourse>, List<JwParserRegistry.ParserAttempt>> {
            val parser = try {
                JwParserRegistry.parserFor(protocolType, html)
            } catch (e: IllegalArgumentException) {
                throw JwParseException(
                    "协议 $protocolType 暂不支持",
                    attempts = listOf(
                        JwParserRegistry.ParserAttempt(
                            parserName = "<none>",
                            type = protocolType,
                            courseCount = 0,
                            confidence = 0,
                            matchedFeatures = emptyList(),
                            exception = e::class.simpleName,
                        )
                    ),
                )
            }
            return try {
                val r = parser.generateCourseList()
                r to listOf(
                    JwParserRegistry.ParserAttempt(
                        parserName = parser.nameForDiag(),
                        type = protocolType,
                        courseCount = r.size,
                        confidence = parser.confidence(),
                        matchedFeatures = parser.matchedFeatures(),
                        exception = null,
                    )
                )
            } catch (e: JwParseException) {
                throw e
            } catch (e: Exception) {
                throw JwParseException(
                    "parser 解析异常: ${e::class.simpleName}: ${e.message?.take(60)}",
                    attempts = listOf(
                        JwParserRegistry.ParserAttempt(
                            parserName = parser.nameForDiag(),
                            type = protocolType,
                            courseCount = 0,
                            confidence = parser.confidence(),
                            matchedFeatures = parser.matchedFeatures(),
                            exception = "${e::class.simpleName}: ${e.message?.take(60)}",
                        )
                    ),
                )
            }
        }

        @JvmStatic fun detectProtocolFromUrlForTest(url: String): String? = inferProtocolFromUrl(url)

        internal fun inferProtocolFromUrl(url: String): String? =
            if (url.isBlank()) null else detectProtocolFromUrlImpl(url.lowercase())
        @JvmStatic fun detectProtocolFromHtmlForTest(html: String): String? = detectProtocolFromHtmlImpl(html)
        @JvmStatic fun detectProtocolForTest(html: String, url: String?): String? =
            url?.takeIf { it.isNotBlank() }?.let { u -> detectProtocolFromUrlImpl(u.lowercase())?.let { return it } }
                ?: detectProtocolFromHtmlImpl(html)
        @JvmStatic fun detectProtocolHitFeaturesForTest(html: String): List<String> = detectProtocolHitFeatures(html)

        internal fun detectProtocolFromUrlImpl(u: String): String? = when {
            u.matches(Regex("https?://jw\\.gxzyxysy\\.com(?::443)?/student/.*")) -> JwProtocol.TYPE_GXZYXYSY
            isChaoxingKbShareUrl(u) -> JwProtocol.TYPE_CHAOXING_KB
            u.matches(Regex(""".*/cas/login.*"""))
                || u.matches(Regex(""".*/authserver/login.*"""))
                || u.contains("/cas/login")
                || u.contains("/authserver/login") -> null

            u.contains("/webvpn/")
                || Regex("""/http/[0-9a-f]+/""").containsMatchIn(u)
                || u.contains(".webvpn.") -> {
                when {
                    u.contains("jw.nuit.edu.cn") -> JwProtocol.TYPE_NUIT
            u.contains("i.kust.edu.cn") || u.contains("kust.edu.cn") || u.contains("kmust.edu.cn") -> JwProtocol.TYPE_KUST
            u.contains("/jwapp/") -> JwProtocol.TYPE_WISEDU
                    u.contains("jwglxt")
                        || u.matches(Regex(""".*/xtgl(/|$).*"""))
                        || u.contains("/kbcx/")
                        || u.contains("xskbcx_cx")
                        || u.contains("/jwtottxuxsysb/") -> JwProtocol.TYPE_ZF_NEW
                    u.contains("default2.aspx")
                        || u.contains("xskbcx.aspx") -> JwProtocol.TYPE_ZF
                    u.contains("/jsxsd/")
                        || u.matches(Regex(""".*/jxd(/|$).*"""))
                        || u.contains("logon.do")
                        || u.contains("verifycode.servlet") -> JwProtocol.TYPE_QZ
                    u.contains("xkaction.do")
                        || u.contains("actiontype=6") -> JwProtocol.TYPE_URP
                    u.contains("thissemestercurriculum")
                        || u.contains("courseselect")
                        || u.contains("ajaxstudentschedule") -> JwProtocol.TYPE_URP_NEW
                    else -> null
                }
            }

            u.contains("jw.nuit.edu.cn") -> JwProtocol.TYPE_NUIT
            u.contains("i.kust.edu.cn") || u.contains("kust.edu.cn") || u.contains("kmust.edu.cn") -> JwProtocol.TYPE_KUST
            u.contains("byxt.buaa.edu.cn") -> JwProtocol.TYPE_NEU

            u.contains("/jwapp/") -> JwProtocol.TYPE_WISEDU

            u.contains("coursetableforstd")
                || u.contains("/edu/lesson/std/timetable") -> JwProtocol.TYPE_CLASSIC_EAMS

            u.contains("jxglstu")
                || u.contains("/eams5-student")
                || u.contains("/for-std/")
                || u.matches(Regex(""".*/for-std(/|$).*"""))
                || u.contains("jw.ahu.edu.cn")
                || u.contains("jwxt.cumtb.edu.cn") -> JwProtocol.TYPE_EAMS5

            u.matches(Regex("""https?://my\.cqu\.edu\.cn(/.*)?""")) -> JwProtocol.TYPE_CQU

            u.matches(Regex("""https?://yhxt\.swjtu\.edu\.cn(/.*)?""")) -> JwProtocol.TYPE_YETHAN

            u.matches(Regex("""https?://yjspy\.xju\.edu\.cn(/.*)?""")) -> JwProtocol.TYPE_XJU_POST

            u.contains("xkgo.ucas.ac.cn") && u.contains("/course/personschedule") -> JwProtocol.TYPE_UCAS

            u.contains("/ieas2.1")
                || u.matches(Regex(""".*/ieas2\.1(/|$).*"""))
                || u.contains("jwxt.buaa.edu.cn")
                || u.contains("jwxt-7001.e2.buaa.edu.cn") -> JwProtocol.TYPE_QZ_IEAS

            u.contains("jwglxt")
                || u.matches(Regex(""".*/xtgl(/|$).*"""))
                || u.contains("/kbcx/")
                || u.contains("xskbcx_cx")
                || u.contains("/jwtottxuxsysb/") -> JwProtocol.TYPE_ZF_NEW

            u.contains("default2.aspx")
                || u.contains("xskbcx.aspx") -> JwProtocol.TYPE_ZF

            u.contains("/jsxsd/")
                || u.matches(Regex(""".*/jxd(/|$).*"""))
                || u.contains("logon.do")
                || u.contains("verifycode.servlet") -> JwProtocol.TYPE_QZ

            u.contains("xkaction.do")
                || u.contains("actiontype=6") -> JwProtocol.TYPE_URP

            u.contains("thissemestercurriculum")
                || u.contains("courseselect")
                || u.contains("ajaxstudentschedule") -> JwProtocol.TYPE_URP_NEW

            u.contains("/xsgrkbcx")
                || u.contains("/new/xskb")
                || u.contains("jxfw.gdut")
                || u.contains("zhjw.smu")
                || u.contains("jxgl.wyu")
                || u.contains("jw.hbmu") -> JwProtocol.TYPE_CF

            u.contains("/new/student/xsgrkb") -> JwProtocol.TYPE_CF_NEW

            u.matches(Regex(".*/xsd(/|$).*"))
                || u.contains("/xsd/pkgl/")
                || u.contains("querykbforgrdb")
                || u.contains("sdpkkblist") -> JwProtocol.TYPE_CHAOXING

            u.contains("elective.pku")
                || u.contains("iaaa.pku") -> JwProtocol.TYPE_PKU

            u.contains("es.bnuz") -> JwProtocol.TYPE_BNUZ

            u.contains("kdjw.hnust")
                || u.contains("xxjw.hnust")
                || u.contains("jwgl.nepu") -> JwProtocol.TYPE_HNUST

            else -> null
        }

        internal fun detectProtocolFromHtmlImpl(html: String): String? {
            if (JwCellGridParser.matches(html)) return JwProtocol.TYPE_CELL_GRID
            if (html.trimStart().startsWith("{") && runCatching {
                org.json.JSONObject(html).optString("format") == "gxzyxysy-v1"
            }.getOrDefault(false)) return JwProtocol.TYPE_GXZYXYSY
            if (html.isBlank()) return null
            val lower = html.lowercase()
            val title = extractTitle(html)

            return when {
                ((lower.contains("es.bnuz") || lower.contains("action=\"default.aspx\""))
                    && !lower.contains("default2.aspx"))
                    || title.contains("北师大珠海")
                    || title.contains("珠海分校") -> JwProtocol.TYPE_BNUZ

                lower.contains("zftal-ui-")
                    || title.contains("教学管理信息服务平台")
                    || lower.contains("login_slogin.html")
                    || (title.contains("统一身份认证") && lower.contains("csrftoken")) -> JwProtocol.TYPE_ZF_NEW

                lower.contains("__viewstate")
                    || lower.contains("asp.net_sessionid")
                    || title.contains("欢迎使用正方教务管理系统")
                    || title.contains("正方教务管理系统")
                    || lower.contains("checkcode.aspx") -> JwProtocol.TYPE_ZF

                lower.contains("/framework/")
                    || lower.contains("verifycode.servlet")
                    || lower.contains("qzdatasoft.com")
                    || title.contains("强智")
                    || title.contains("教学一体化服务平台")
                    || lower.contains("logon.do")
                    || lower.contains("randomcode") -> JwProtocol.TYPE_QZ

                lower.contains("classdateandplace") -> JwProtocol.TYPE_NUIT
                lower.contains("queryaweekschedule") || lower.contains("resultsjsonarr") -> JwProtocol.TYPE_KUST

                lower.contains("/jwapp/sys/")
                    || (lower.contains("authserver/login") && lower.contains("execution=")) -> JwProtocol.TYPE_WISEDU

                lower.contains("/js/sm3/")
                    || lower.contains("sm3web.js")
                    || lower.contains("urpnova")
                    || lower.contains("/js/login/login.js") -> JwProtocol.TYPE_URP_NEW

                lower.contains("/new/student/xsgrkb")
                        || lower.contains("getcalendarweekdatas")
                        || lower.contains("ntsscalendar") -> JwProtocol.TYPE_CF_NEW


                lower.contains("displaytag")
                    || lower.contains("/checkcode")
                    || lower.contains("/js/xkaction.js") -> JwProtocol.TYPE_URP

                lower.contains("乘方教务")
                    || lower.contains("乘方科技")
                    || lower.contains("/new/validatecode") -> JwProtocol.TYPE_CF

                lower.contains("powered by chaoxing")
                    || lower.contains("超星综合教务") -> JwProtocol.TYPE_CHAOXING

                lower.contains("iaaa.pku.edu.cn")
                    || lower.contains("pku.edu.cn")
                    || lower.contains("北京大学选课系统")
                    || (lower.contains("oauth.jsp") && lower.contains("appid"))
                    || (lower.contains("syllabus") && lower.contains("elective")) -> JwProtocol.TYPE_PKU

                lower.contains("es.bnuz") -> JwProtocol.TYPE_BNUZ

                lower.contains("hnust.cn")
                    || lower.contains("hnust.edu.cn")
                    || lower.contains("form-new-hnkjdx") -> JwProtocol.TYPE_HNUST

                else -> null
            }
        }

        internal fun extractTitle(html: String): String {
            val start = html.indexOf("<title", ignoreCase = true)
            if (start < 0) return ""
            val openEnd = html.indexOf('>', start)
            if (openEnd < 0) return ""
            val closeStart = html.indexOf("</title>", openEnd + 1, ignoreCase = true)
            if (closeStart < 0) return ""
            return html.substring(openEnd + 1, closeStart).trim()
        }

        internal fun detectProtocolHitFeatures(html: String): List<String> {
            if (html.isBlank()) return emptyList()
            val lower = html.lowercase()
            val title = extractTitle(html)
            val hits = mutableListOf<String>()
            if (lower.contains("zftal-ui-")) hits += "zftal-ui-"
            if (title.contains("教学管理信息服务平台")) hits += "title:教学管理信息服务平台"
            if (lower.contains("__viewstate")) hits += "__VIEWSTATE"
            if (lower.contains("asp.net_sessionid")) hits += "ASP.NET_SessionId"
            if (lower.contains("verifycode.servlet")) hits += "verifycode.servlet"
            if (lower.contains("/framework/")) hits += "/framework/"
            if (lower.contains("qzdatasoft.com")) hits += "qzdatasoft.com"
            if (lower.contains("/jwapp/sys/")) hits += "/jwapp/sys/"
            if (lower.contains("/js/sm3/")) hits += "/js/sm3/"
            if (lower.contains("urpnova")) hits += "URPNova"
            if (lower.contains("displaytag")) hits += "displaytag"
            if (lower.contains("/js/xkaction.js")) hits += "/js/xkAction.js"
            if (lower.contains("/checkcode")) hits += "/checkCode"
            if (lower.contains("乘方教务")) hits += "乘方教务"
            if (lower.contains("乘方科技")) hits += "乘方科技"
            if (lower.contains("/new/student/xsgrkb")) hits += "/new/student/xsgrkb"
            if (lower.contains("getcalendarweekdatas")) hits += "getCalendarWeekDatas"
            if (lower.contains("ntsscalendar")) hits += "ntsscalendar"
            if (lower.contains("iaaa.pku.edu.cn")) hits += "iaaa.pku.edu.cn"
            if (lower.contains("pku.edu.cn")) hits += "pku.edu.cn"
            if (lower.contains("北京大学选课系统")) hits += "北京大学选课系统"
            if (lower.contains("es.bnuz")) hits += "es.bnuz"
            if (title.contains("北师大珠海") || title.contains("珠海分校")) hits += "title:北师大珠海"
            if (lower.contains("action=\"default.aspx\"")) hits += "form action=default.aspx"
            if (lower.contains("hnust.cn")) hits += "hnust.cn"
            if (lower.contains("hnust.edu.cn")) hits += "hnust.edu.cn"
            if (lower.contains("form-new-hnkjdx")) hits += "form-new-hnkjdx"
            return hits
        }

    }

    fun toCourseEntities(courses: List<JwCourse>, tableId: Long, defaultColor: String): List<CourseEntity> {
        return courses.map { jw ->
            val step = (jw.endNode - jw.startNode + 1).coerceAtLeast(1)
            CourseEntity(
                colorRenderVersion = "same-tone-v1",
                id = 0,
                groupId = "",
                tableId = tableId,
                courseName = jw.name.ifBlank { "未命名" },
                teacher = jw.teacher,
                room = jw.room,
                day = jw.day.coerceIn(1, 7),
                startNode = jw.startNode.coerceAtLeast(1),
                step = step,
                startWeek = jw.startWeek.coerceAtLeast(1),
                endWeek = jw.endWeek.coerceAtLeast(jw.startWeek),
                type = jw.type,
                color = defaultColor
            )
        }
    }

    suspend fun importAsNewTable(
        courses: List<JwCourse>,
        tableName: String,
        startDate: String? = null,
        timeJson: String = "",
        nodesPerDay: Int = 0,
        smartConfigJson: String = "",
        periodTable: com.imsx3d.classy.data.entity.PeriodTableEntity? = null,
        boundPeriodTableId: Long? = null,
        sourceSchool: JwSchoolInfo? = null
    ): Long = withContext(Dispatchers.IO) {
        if (courses.isEmpty()) throw IllegalArgumentException("课程列表为空，请确认已到达课表页面")

        val db = AppDatabase.get(getApplication())
        val newId = db.withTransaction {
            val tableDao = db.timeTableDao()
            val courseDao = db.courseDao()

            val resolvedStartDate = startDate?.takeIf { it.isNotBlank() }
                ?.let { DateUtils.normalizeStartDate(it) }
                ?: computeCurrentSemesterStart()
            val maxNode = if (nodesPerDay > 0) nodesPerDay else courses.maxOf { maxOf(it.startNode, it.endNode) }
            val newTable = TimeTableEntity(
                id = 0,
                name = tableName.ifBlank { "导入的课表" },
                startDate = resolvedStartDate,
                timeJson = timeJson.ifBlank { TimeTableUtils.DEFAULT_TIME_JSON },
                nodesPerDay = maxNode,
                isDefault = true,
                smartConfigJson = smartConfigJson
            )
            val autoPeriodTableId = periodTable?.let { pt ->
                val periodDao = db.periodTableDao()
                val courseNames = tableDao.getAll().map { it.name }
                val periodNames = periodDao.getAll().map { it.name }
                periodDao.insert(
                    pt.copy(
                        name = com.imsx3d.classy.util.TimeTableUtils.suggestUniqueName(pt.name, courseNames, periodNames),
                        nodesPerDay = pt.nodesPerDay.coerceAtLeast(1)
                    )
                )
            }
            val existingId = boundPeriodTableId?.also {
                checkNotNull(db.periodTableDao().getById(it)) { "Selected routine no longer exists" }
            }
            val boundTable = existingId?.let { TimeTableEntity.snapshotForBind(newTable, it) }
                ?: newTable.copy(periodTableId = autoPeriodTableId)
            val generatedId = tableDao.insert(boundTable)
            tableDao.setDefault(generatedId)

            val defaultColor = "#FF6750A4"
            val nameToGroup = mutableMapOf<String, String>()
            val entities = toCourseEntities(courses, generatedId, defaultColor).map { c ->
                val gid = nameToGroup.getOrPut(c.courseName) { java.util.UUID.randomUUID().toString() }
                c.copy(groupId = gid)
            }
            val rowIds = courseDao.insertAll(entities)
            sourceSchool?.let { school ->
                val saved = entities.mapIndexed { index, c -> c.copy(id = rowIds[index]) }
                tableDao.update(boundTable.copy(id = generatedId,
                    jwSourceJson = JwRefresh.encode(school, saved, saved.associate { JwRefresh.key(it) to it.id }, saved)))
            }
            generatedId
        }
        newId
    }

    private fun computeCurrentSemesterStart(): String {
        val today = LocalDate.now()
        val month = today.monthValue
        val semesterStartYear = if (month in 8..12) today.year else today.year - 1
        val semesterStartMonth = if (month in 8..12) 9 else 2
        val firstDay = LocalDate.of(semesterStartYear, semesterStartMonth, 1)
        return firstDay.with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY))
            .toString()
    }

    sealed class ImportState {
        object Idle : ImportState()
        data class Parsed(val courses: List<JwCourse>) : ImportState()
        data class Imported(val tableId: Long) : ImportState()
        data class Error(val message: String) : ImportState()
    }
}
