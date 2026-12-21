package com.imsx3d.classy.data.jw

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

data class JwImportDraftSnapshot(
    val school: JwSchoolInfo,
    val courses: List<JwCourse>,
    val periods: List<JwImportDraftPeriod>,
    val termStartDate: String = "",
    val tableName: String = "",
    val smartConfigJson: String = "",
    val phase: JwImportDraftPhase = JwImportDraftPhase.CONFIGURE_CONFIRM,
    val selectedPeriodTableId: Long? = -1L,
    val refreshTableId: Long? = null,
)

data class JwImportDraftPeriod(
    val node: Int,
    val start: String,
    val end: String,
)

enum class JwImportDraftPhase {
    WEBVIEW_LOGIN,
    CONFIGURE_CONFIRM,
}

object JwImportDraftCodec {
    const val SCHEMA_VERSION: Int = 1

    fun toJson(snapshot: JwImportDraftSnapshot): String = JSONObject().apply {
        put("schemaVersion", SCHEMA_VERSION)
        put("phase", snapshot.phase.name)
        put("school", schoolToJson(snapshot.school))
        put("courses", JSONArray().apply {
            snapshot.courses.forEach { put(courseToJson(it)) }
        })
        put("periods", JSONArray().apply {
            snapshot.periods.forEach { put(periodToJson(it)) }
        })
        put("termStartDate", snapshot.termStartDate)
        put("tableName", snapshot.tableName)
        put("smartConfigJson", snapshot.smartConfigJson)
        put("refreshTableId", snapshot.refreshTableId ?: JSONObject.NULL)
        put("selectedPeriodTableId", snapshot.selectedPeriodTableId ?: JSONObject.NULL)
    }.toString()

    fun fromJson(json: String): JwImportDraftSnapshot? = runCatching {
        val root = JSONObject(json)
        if (root.optInt("schemaVersion", -1) != SCHEMA_VERSION) return null

        val phase = when (root.optString("phase", JwImportDraftPhase.CONFIGURE_CONFIRM.name)) {
            JwImportDraftPhase.WEBVIEW_LOGIN.name -> JwImportDraftPhase.WEBVIEW_LOGIN
            JwImportDraftPhase.CONFIGURE_CONFIRM.name -> JwImportDraftPhase.CONFIGURE_CONFIRM
            else -> return null
        }
        val school = schoolFromJson(root.optJSONObject("school") ?: return null) ?: return null
        val coursesJson = root.optJSONArray("courses") ?: return null
        val periodsJson = root.optJSONArray("periods") ?: return null
        val courses = buildList {
            for (index in 0 until coursesJson.length()) {
                add(courseFromJson(coursesJson.optJSONObject(index) ?: return null) ?: return null)
            }
        }
        if (school.sortKey.isEmpty() && phase == JwImportDraftPhase.CONFIGURE_CONFIRM && courses.isEmpty()) return null
        val periods = buildList {
            for (index in 0 until periodsJson.length()) {
                add(periodFromJson(periodsJson.optJSONObject(index) ?: return null) ?: return null)
            }
        }

        JwImportDraftSnapshot(
            school = school,
            courses = courses,
            periods = periods,
            termStartDate = root.optString("termStartDate", ""),
            tableName = root.optString("tableName", ""),
            smartConfigJson = root.optString("smartConfigJson", ""),
            phase = phase,
            refreshTableId = root.optLong("refreshTableId", 0L).takeIf { it > 0 },
            selectedPeriodTableId = when {
                !root.has("selectedPeriodTableId") -> -1L
                root.isNull("selectedPeriodTableId") -> null
                else -> root.getLong("selectedPeriodTableId").also { require(it == -1L || it > 0L) }
            },
        )
    }.getOrNull()

    internal fun sourceSchoolFromJson(json: String): JwSchoolInfo? = runCatching {
        val root = JSONObject(json)
        if (root.optInt("schemaVersion", -1) != SCHEMA_VERSION) return null
        schoolFromJson(root.getJSONObject("school"))
    }.getOrNull()

    private fun schoolToJson(school: JwSchoolInfo): JSONObject = JSONObject().apply {
        put("sortKey", school.sortKey)
        put("name", school.name)
        put("url", school.url)
        put("type", school.type ?: JSONObject.NULL)
        put("status", school.status)
        put("aliases", JSONArray().apply { school.aliases.forEach(::put) })
        put("sortKeyFull", school.sortKeyFull)
        put("enableFetch", school.enableFetch)
        school.catalogNumber?.let { put("catalogNumber", it) }
    }

    private fun schoolFromJson(json: JSONObject): JwSchoolInfo? {
        val sortKey = json.optString("sortKey", "")
        val name = json.optString("name", "")
        if (name.isBlank() || (sortKey.isBlank() && !isCustomSchool(json))) return null
        val aliasesJson = json.optJSONArray("aliases")
        val aliases = if (aliasesJson == null) {
            emptyList()
        } else {
            buildList {
                for (index in 0 until aliasesJson.length()) {
                    val alias = aliasesJson.optString(index, "")
                    if (alias.isBlank()) return null
                    add(alias)
                }
            }
        }
        return JwSchoolInfo(
            sortKey = sortKey,
            name = name,
            url = json.optString("url", ""),
            type = if (json.isNull("type")) null else json.optString("type", "").ifBlank { null },
            status = json.optString("status", JwSchoolInfo.STATUS_SUPPORTED),
            aliases = aliases,
            sortKeyFull = json.optString("sortKeyFull", ""),
            enableFetch = json.optBoolean("enableFetch", false),
            catalogNumber = if(json.has("catalogNumber")) json.optInt("catalogNumber").takeIf { it > 0 } else null,
        )
    }

    private fun isCustomSchool(json: JSONObject): Boolean {
        if (json.opt("sortKey") != "" || json.opt("name") !is String || json.has("catalogNumber") ||
            json.opt("status") != JwSchoolInfo.STATUS_SUPPORTED || json.opt("sortKeyFull") != "" ||
            json.opt("enableFetch") != false || json.optJSONArray("aliases")?.length() != 0
        ) return false
        val type = json.opt("type")
        if (type != JSONObject.NULL && (type !is String ||
                (type !in JwProtocol.ALL_TYPES && type !in JwProtocol.WAKEUP_COMPAT_TYPES))
        ) return false
        val url = json.opt("url") as? String ?: return false
        if (type == JwProtocol.TYPE_CHAOXING_KB) return isChaoxingKbShareUrl(url)
        val uri = URI(url)
        return (uri.scheme == "http" || uri.scheme == "https") && !uri.host.isNullOrBlank() &&
            uri.rawUserInfo == null && (uri.port == -1 || uri.port in 1..65535)
    }

    private fun courseToJson(course: JwCourse): JSONObject = JSONObject().apply {
        put("name", course.name)
        put("room", course.room)
        put("teacher", course.teacher)
        put("day", course.day)
        put("startNode", course.startNode)
        put("endNode", course.endNode)
        put("startWeek", course.startWeek)
        put("endWeek", course.endWeek)
        put("type", course.type)
    }

    private fun courseFromJson(json: JSONObject): JwCourse? {
        val course = JwCourse(
            name = json.optString("name", ""),
            room = json.optString("room", ""),
            teacher = json.optString("teacher", ""),
            day = json.optInt("day", 0),
            startNode = json.optInt("startNode", 0),
            endNode = json.optInt("endNode", 0),
            startWeek = json.optInt("startWeek", 0),
            endWeek = json.optInt("endWeek", 0),
            type = json.optInt("type", 0),
        )
        return course.takeIf {
            it.name.isNotBlank() && it.day in 1..7 &&
                it.startNode >= 1 && it.endNode >= it.startNode &&
                it.startWeek >= 1 && it.endWeek >= it.startWeek &&
                it.type >= 0
        }
    }

    private fun periodToJson(period: JwImportDraftPeriod): JSONObject = JSONObject().apply {
        put("node", period.node)
        put("start", period.start)
        put("end", period.end)
    }

    private fun periodFromJson(json: JSONObject): JwImportDraftPeriod? {
        val period = JwImportDraftPeriod(
            node = json.optInt("node", 0),
            start = json.optString("start", ""),
            end = json.optString("end", ""),
        )
        return period.takeIf {
            it.node >= 1 &&
                ((it.start.isBlank() && it.end.isBlank()) ||
                    (it.start.matches(Regex("^\\d{2}:\\d{2}$")) &&
                        it.end.matches(Regex("^\\d{2}:\\d{2}$")) && it.start < it.end))
        }
    }
}
