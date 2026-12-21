package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 合工大教务 (金智 EAMS5, eams5-student 系列) 课表 JSON 解析器。
 *
 * 适配学校：合肥工业大学 (jxglstu.hfut.edu.cn) + 安徽大学 (jw.ahu.edu.cn, 金智 EAMS 新版)。
 * 与 [JwCquParser] 同类：source 不是 HTML，而是课表 API 的 JSON 响应。
 *
 * 数据来源 (WebView 内 fetch):
 *
 *   **HFUT 形态** (JwWebViewLoginScreen.EAMS5_FETCH_JS 三段):
 *     1) GET /eams5-student/for-std/course-table                → studentId
 *     2) GET /eams5-student/for-std/lessons?studentId=…        → lessonIds[]
 *     3) POST /eams5-student/ws/schedule-table/datum            → 完整课表
 *        body: {"lessonIds":[…], "studentId":…, "weekIndex":""}
 *        resp: {"result":{"lessonList":[…],"scheduleList":[…],"scheduleGroupList":[…]}}
 *
 *   **AHU 形态** (JwWebViewLoginScreen.EAMS5_AHU_FETCH_JS, 2026-09-06 加):
 *     1) GET /student/for-std/course-table                       → HTML 含 allSemesters
 *     2) 从 HTML 提取 allSemesters, 取首个 semesterId
 *     3) GET /student/for-std/course-table/semester/<semesterId>/print-data
 *        ?semesterId=<id>&hasExperiment=false
 *        resp: {"studentTableVms":[{"activities":[…],"scheduleGroupVms":[…]}]}
 *        字段 (Landon-3314 + MoeclubM + abydym 共识):
 *          activity.lessonId (Long)         — 课程ID
 *          activity.courseName (String)     — 课程名
 *          activity.teacherNames (List)     — 教师姓名列表
 *          activity.campus (String)         — 校区
 *          activity.building (String)       — 教学楼
 *          activity.room (String)           — 教室
 *          activity.weekday (Int 1-7)       — 周几
 *          activity.weekIndexes (String)    — 周次位图, 形如 "1-16"/"1-16单"/"5,7,9-12"
 *          activity.startUnit (Int)         — 起始节次节点 (1-based)
 *          activity.endUnit (Int)           — 结束节次节点
 *
 *     (旧实现) GET /student/for-std/course-table/get-data?bizTypeId=2&semesterId=<id>&dataId=
 *        resp: {"data":{"lessons":[…]}}  — metadata-only (id/courseCode/courseName/examMode),
 *        不含 weekday/节次, 不可作为课表主数据源; 仅作为课程代码补充 (TODO v2 join by lessonId)。
 *
 * 字段映射（教务 → JwCourse）：
 *   HFUT scheduleList[].lessonId / AHU activities[].lessonId
 *     → 查 lessonList[].id → courseName; 找不到回退 lessonId.toString()
 *   room:
 *     HFUT: scheduleList[].room.nameZh
 *     AHU: campus + " " + building + " " + room (三段独立)
 *   weekday → day (1=周一..7=周日)
 *   teacher:
 *     HFUT: scheduleList[].personName
 *     AHU: activities[].teacherNames.joinToString("/")
 *   week:
 *     HFUT: scheduleList[].weekIndex (单值)
 *     AHU: activities[].weekIndexes (bitmap 字符串, v1 emit 起始周单值, type=0
 *           — 暂不解析 "1-16单" 等格式; v2 可加 RLE 推断)
 *   节次:
 *     HFUT: scheduleList[].startTime/endTime → 推断 startNode/endNode (标准 985 节次表)
 *     AHU: activities[].startUnit/endUnit (直接给定, 无需推断)
 *
 * v1 限制（同 [JwCquParser]）:
 *   1. **HFUT 节次推断**: HFUT 接口直接给绝对时间 (HHmm),不返回节次节点;
 *      推断表按典型上午 5 节次布局 (08:00 10:10 14:00 16:10 19:00 各为节次段起点)。
 *      AHU 直接给 startUnit/endUnit, 无需推断, 更精确。
 *   2. **每行一周**: HFUT 每行一周, type=0。AHU weekIndexes 是 bitmap,
 *      v1 简单取起始周 (左取 [0] 段第 1 个数字), type=0; 不解析 "1-16单" 等单双周标记。
 *   3. **periods 兜底**: HFUT startTime/endTime 推断不出时用 periods 兜底。
 *      AHU 不需要 (startUnit/endUnit 权威)。
 *
 * 外部佐证 (5 仓):
 *   HFUT: Chiu-xaH/HFUT-Schedule, BoynChan/HfutOpenApi, elonzh/django-hfut-auth, Aoi-cn/hfut_schedule_hacker
 *   AHU: MoeclubM/AHU-AIO (Dart, GPL-3.0), qiqqqqq517/shangkeschschedule (Apache-2.0),
 *        abydym/Ahu_Plus (GPL-3.0, Kotlin 同栈), Landon-3314/AHU-TimeTable (Flutter),
 *        Zeraora-807/Anhui-Univ-DSH-Tool (TypeScript)
 */
class JwEams5Parser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override fun generateCourseList(): List<JwCourse> {
        val root = runCatching {
            json.parseToJsonElement(source).jsonObject
        }.getOrNull() ?: return emptyList()

        val stVms = root["studentTableVms"] as? JsonArray
        if (stVms != null && stVms.isNotEmpty()) {
            val firstTable = stVms.firstOrNull()?.let { runCatching { it.jsonObject }.getOrNull() }
            val activities = firstTable?.get("activities") as? JsonArray
            if (activities != null && activities.isNotEmpty()) {
                return parseAhuPrintDataActivities(activities)
            }
        }
        val ahuLessons = root["data"]?.jsonObject?.get("lessons") as? JsonArray
        if (ahuLessons != null && ahuLessons.isNotEmpty()) {
            return parseAhuLessons(ahuLessons)
        }

        val result = root["result"]?.jsonObject ?: return emptyList()

        val unitByStart = mutableMapOf<Int, Int>()
        val unitEnds = mutableListOf<Pair<Int, Int>>()
        (root["courseUnitList"] as? JsonArray)?.let { units ->
            for (u in units) {
                val o = runCatching { u.jsonObject }.getOrNull() ?: continue
                val idx = o["indexNo"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull() ?: continue
                val st = o["startTime"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull() ?: continue
                val et = o["endTime"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull() ?: continue
                unitByStart[st] = idx
                unitEnds += et to idx
            }
            unitEnds.sortBy { it.first }
        }

        val nameMap = mutableMapOf<String, String>()
        val lessonArr = result["lessonList"] as? JsonArray
        if (lessonArr != null) {
            for (el in lessonArr) {
                val o = runCatching { el.jsonObject }.getOrNull() ?: continue
                val id = o["id"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }.orEmpty()
                val name = o["courseName"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }.orEmpty()
                if (id.isNotBlank() && name.isNotBlank()) nameMap[id] = name
            }
        }

        val scheduleArr = result["scheduleList"] as? JsonArray ?: return emptyList()

        val out = mutableListOf<JwCourse>()
        for (el in scheduleArr) {
            val o = runCatching { el.jsonObject }.getOrNull() ?: continue
            val lessonIdInt = o["lessonId"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: continue
            val lessonIdStr = lessonIdInt.toString()
            val name = nameMap[lessonIdStr] ?: lessonIdStr

            val room = runCatching {
                o["room"]?.let { it as? JsonObject }?.get("nameZh")?.let {
                    runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
                }
            }.getOrNull()?.trim().orEmpty()

            val teacher = o["personName"]?.let {
                runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
            }?.trim().orEmpty()

            val day = o["weekday"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: continue
            val weekIndex = o["weekIndex"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: continue
            val startTime = o["startTime"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull() ?: 0
            val endTime = o["endTime"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull() ?: 0
            val periods = o["periods"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull() ?: 1

            val inferred: Pair<Int, Int>? = if (unitByStart.isNotEmpty()) {
                val su = unitByStart[startTime]
                val eu = if (su != null) unitEnds.lastOrNull { it.first <= endTime }?.second else null
                if (su != null && eu != null && eu >= su) su to eu else inferNodes(startTime, endTime, periods)
            } else inferNodes(startTime, endTime, periods)
            if (inferred == null) continue

            out += JwCourse(
                name = name.trim(),
                room = room,
                teacher = teacher,
                day = day.coerceIn(1, 7),
                startNode = inferred.first.coerceAtLeast(1),
                endNode = inferred.second.coerceAtLeast(inferred.first),
                startWeek = weekIndex,
                endWeek = weekIndex,
                type = 0,
            )
        }
        return out
    }

    private fun parseAhuLessons(lessons: JsonArray): List<JwCourse> {
        val out = mutableListOf<JwCourse>()
        for (el in lessons) {
            val o = runCatching { el.jsonObject }.getOrNull() ?: continue
            val lessonId = o["lessonId"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?: o["id"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
            if (lessonId.isNullOrBlank()) continue

            val name = o["courseName"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?: lessonId

            val room = o["room"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?.trim().orEmpty()

            val teacher = o["teacher"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?: o["personName"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?.trim().orEmpty()

            val day = o["weekday"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: continue
            val weekIndex = o["weekIndex"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: continue
            val startTime = o["startTime"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull() ?: 0
            val endTime = o["endTime"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull() ?: 0
            val periods = o["periods"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull() ?: 1

            val inferred = inferNodes(startTime, endTime, periods)
            if (inferred == null) continue

            out += JwCourse(
                name = name.trim(),
                room = room,
                teacher = teacher,
                day = day.coerceIn(1, 7),
                startNode = inferred.first.coerceAtLeast(1),
                endNode = inferred.second.coerceAtLeast(inferred.first),
                startWeek = weekIndex,
                endWeek = weekIndex,
                type = 0,
            )
        }
        return out
    }

    private fun parseAhuPrintDataActivities(activities: JsonArray): List<JwCourse> {
        val out = mutableListOf<JwCourse>()
        for (el in activities) {
            val o = runCatching { el.jsonObject }.getOrNull() ?: continue
            val name = o["courseName"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?: continue

            val teacher = runCatching {
                val arr = o["teacherNames"] as? JsonArray
                    ?: o["teachers"] as? JsonArray
                    ?: o["teacherList"] as? JsonArray
                if (arr != null) {
                    val names = arr.mapNotNull { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                        .filter { it.isNotBlank() }
                    if (names.isNotEmpty()) return@runCatching names.joinToString("/")
                }
                o["teacher"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.trim()
                    ?: o["personName"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.trim()
                    ?: ""
            }.getOrNull().orEmpty()

            val campus = o["campus"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?.trim().orEmpty()
            val building = o["building"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?.trim().orEmpty()
            val roomNum = o["room"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?.trim().orEmpty()
            val room = listOf(campus, building, roomNum).filter { it.isNotEmpty() }.joinToString(" ")

            val day = o["weekday"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: continue
            val startNode = o["startUnit"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: continue
            val endNode = o["endUnit"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: continue

            val weekIndexesStr = o["weekIndexes"]?.let {
                runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
            }.orEmpty()
            val weekRanges = parseWeekRanges(weekIndexesStr)
            for ((startWeek, endWeek, weekType) in weekRanges) {
                out += JwCourse(
                    name = name.trim(),
                    room = room,
                    teacher = teacher,
                    day = day.coerceIn(1, 7),
                    startNode = startNode.coerceAtLeast(1),
                    endNode = endNode.coerceAtLeast(startNode),
                    startWeek = startWeek,
                    endWeek = endWeek,
                    type = weekType,
                )
            }
        }
        return out
    }

    internal fun parseWeekRanges(weekIndexes: String): List<Triple<Int, Int, Int>> {
        if (weekIndexes.isBlank()) return listOf(Triple(1, 1, 0))
        val clean = weekIndexes
            .replace("周", "")
            .replace("（", "(")
            .replace("）", ")")
            .replace("(", "(")
            .replace(")", ")")
        val segments = clean.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
        if (segments.isEmpty()) return listOf(Triple(1, 1, 0))

        val out = mutableListOf<Triple<Int, Int, Int>>()
        for (seg in segments) {
            val parity = when {
                seg.contains('单') || Regex("""\bodd\b""", RegexOption.IGNORE_CASE).containsMatchIn(seg) -> 1
                seg.contains('双') || Regex("""\beven\b""", RegexOption.IGNORE_CASE).containsMatchIn(seg) -> 2
                else -> 0
            }
            val bare = seg
                .replace("(单)", "").replace("(双)", "")
                .replace("(单", "").replace("(双", "")
                .replace("单", "").replace("双", "")
                .replace("odd", "", ignoreCase = true)
                .replace("even", "", ignoreCase = true)
                .trim()
            if (bare.isBlank()) continue
            if (bare.contains('-')) {
                val parts = bare.split("-", limit = 2).map { it.trim() }
                val a = parts.getOrNull(0)?.toIntOrNull() ?: continue
                val b = parts.getOrNull(1)?.toIntOrNull() ?: a
                val (sw, ew) = JwParity.adjustedRange(a, b, parity)
                out += Triple(sw, ew, parity)
            } else {
                val v = bare.toIntOrNull() ?: continue
                val (sw, ew) = JwParity.adjustedRange(v, v, parity)
                out += Triple(sw, ew, parity)
            }
        }
        return out.ifEmpty { listOf(Triple(1, 1, 0)) }
    }

    internal fun inferNodes(startTime: Int, endTime: Int, periods: Int): Pair<Int, Int>? {
        val startSec = sectionIndex(startTime)
        if (startSec == null) {
            if (periods <= 0) return null
            val endNode = (1 + periods - 1).coerceAtLeast(1)
            return 1 to endNode
        }
        val startNode = startSec * 2 + 1
        val endSec = sectionIndex(endTime)
        val endNode = when {
            endSec == null -> (startNode + periods - 1).coerceAtLeast(startNode)
            endSec == startSec -> startNode + 1
            endSec > startSec -> endSec * 2
            else -> startNode
        }
        return startNode to endNode.coerceAtLeast(startNode)
    }

    private fun sectionIndex(time: Int): Int? {
        val hour = time / 100
        val minute = time % 100
        val mins = hour * 60 + minute
        val slots = listOf(
            8 * 60 to 0,
            10 * 60 + 10 to 1,
            14 * 60 to 2,
            16 * 60 + 10 to 3,
            19 * 60 to 4,
        )
        for ((slotMins, sec) in slots) {
            if (kotlin.math.abs(mins - slotMins) <= 10) return sec
        }
        return null
    }

    override fun confidence(): Int = when {
        source.contains("studentTableVms") && source.contains("activities") -> 100
        source.contains("data") && source.contains("\"lessons\"") -> 85
        source.contains("scheduleList") && source.contains("lessonList") -> 95
        source.contains("schedule-table/datum") -> 80
        else -> 0
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("studentTableVms")) add("studentTableVms[0].activities (AHU print-data)")
        if (source.contains("data") && source.contains("\"lessons\"")) add("data.lessons (AHU get-data metadata)")
        if (source.contains("scheduleList")) add("result.scheduleList")
        if (source.contains("lessonList")) add("result.lessonList")
        if (source.contains("schedule-table/datum")) add("ws/schedule-table/datum")
    }
}