package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwNeuParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override fun generateCourseList(): List<JwCourse> {
        val root = runCatching { json.parseToJsonElement(source).jsonObject }
            .getOrNull() ?: return emptyList()
        val datas = root["datas"] as? JsonObject ?: return emptyList()
        val arranged = datas["arrangedList"] as? JsonArray ?: return emptyList()
        val out = mutableListOf<JwCourse>()
        for (el in arranged) {
            val obj = el as? JsonObject ?: continue
            val name = obj.str("courseName")
            if (name.isEmpty()) continue
            val day = obj.str("dayOfWeek").toIntOrNull() ?: continue
            val begin = obj.str("beginSection").toIntOrNull() ?: continue
            val end = obj.str("endSection").toIntOrNull() ?: begin
            val weeksAndTeachers = obj.str("weeksAndTeachers")
            val titleDetail = obj["titleDetail"] as? JsonArray
            val cellDetail = obj["cellDetail"] as? JsonArray
            val placeName = obj.str("placeName")
            val isLab = name.startsWith("[实]")
            val entries = if (isLab) {
                listOf(extractLabWeeksAndRoom(obj, weeksAndTeachers))
            } else {
                extractWeeksAndRooms(titleDetail, weeksAndTeachers, cellDetail, placeName)
            }
            val teacher = when {
                isLab -> extractLabTeacher(titleDetail)
                extractTeacherFromCellDetail(cellDetail).isNotEmpty() ->
                    extractTeacherFromCellDetail(cellDetail)
                else -> extractTeacher(weeksAndTeachers)
            }
            for ((weeksStr, room) in entries) {
                if (weeksStr.isEmpty()) continue
                val (parity, cleanedWeeks) = extractParity(weeksStr)
                for ((sw, ew) in parseWeeks(cleanedWeeks)) {
                    val (adjustedStart, adjustedEnd) = JwParity.adjustedRange(sw, ew, parity)
                    out += JwCourse(
                        name = name,
                        room = room,
                        teacher = teacher,
                        day = day,
                        startNode = begin,
                        endNode = end,
                        startWeek = adjustedStart,
                        endWeek = adjustedEnd,
                        type = parity,
                    )
                }
            }
        }
        return out
    }

    internal fun extractTeacher(s: String): String {
        if (s.isBlank()) return ""
        val parts = s.split("/").map { it.trim() }
        val last = parts.lastOrNull() ?: return ""
        return last.replace("[主讲]", "").replace("[主讲 ", "").trim()
    }

    internal fun extractWeeksAndRooms(
        titleDetail: JsonArray?,
        weeksAndTeachers: String,
        cellDetail: JsonArray? = null,
        placeName: String? = null,
    ): List<Pair<String, String>> {
        val byCell = extractCellDetailPairs(cellDetail, placeName)
        if (byCell.isNotEmpty()) return byCell

        val details = mutableListOf<Pair<String, String>>()
        if (titleDetail != null) {
            for (i in 1 until titleDetail.size) {
                val s = (titleDetail[i] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (s.isEmpty() || !s.first().isDigit()) continue
                val parts = s.split(" ").filter { it.isNotEmpty() }
                if (parts.size >= 2) {
                    val weeks = parts.first().trim()
                    val rawRoom = parts.last().trim()
                    val room = if (rawRoom.endsWith("校区")) "待定" else rawRoom
                    details += weeks to room
                } else {
                    details += parts.first().trim() to ""
                }
            }
        }
        if (details.isNotEmpty()) return details
        val fallbackWeeks = weeksAndTeachers.split("/").firstOrNull()?.trim().orEmpty()
        if (fallbackWeeks.isNotEmpty()) return listOf(fallbackWeeks to "")
        return if (!placeName.isNullOrBlank()) listOf("1-16周" to placeName) else emptyList()
    }

    private fun extractCellDetailPairs(
        cellDetail: JsonArray?,
        placeName: String?,
    ): List<Pair<String, String>> {
        if (cellDetail == null || cellDetail.isEmpty()) return emptyList()
        val teacherWeekPattern = Regex("""([^\[\]]+)\[(\d[^\]]*?周?)\]""")
        val texts = cellDetail.mapNotNull { (it as? JsonObject) }
            .map { it.str("text").trim() }
            .filter { it.isNotEmpty() }

        val out = mutableListOf<Pair<String, String>>()
        for (text in texts) {
            for (m in teacherWeekPattern.findAll(text)) {
                val weeks = m.groupValues[2].trim()
                if (weeks.any { it.isDigit() }) out += weeks to ""
            }
        }
        if (out.isEmpty()) return emptyList()

        val room = texts.firstOrNull { !teacherWeekPattern.containsMatchIn(it) } ?: ""
        return out.map { it.first to room }
    }

    internal fun extractTeacherFromCellDetail(cellDetail: JsonArray?): String {
        if (cellDetail == null || cellDetail.isEmpty()) return ""
        val teacherWeekPattern = Regex("""([^\[\]]+)\[(\d[^\]]*?周?)\]""")
        for (el in cellDetail) {
            val obj = el as? JsonObject ?: continue
            val text = obj.str("text").trim()
            val m = teacherWeekPattern.find(text) ?: continue
            return m.groupValues[1].trim()
        }
        return ""
    }

    private fun extractLabTeacher(titleDetail: JsonArray?): String {
        val detail = (titleDetail?.getOrNull(1) as? JsonPrimitive)
            ?.contentOrNull?.trim().orEmpty()
        return detail.split(Regex("\\s+")).getOrNull(1).orEmpty()
    }

    private fun extractLabWeeksAndRoom(
        obj: JsonObject,
        weeksAndTeachers: String,
    ): Pair<String, String> {
        val rawPlace = obj.str("placeName")
        val place = rawPlace.split(Regex("\\s+")).firstOrNull().orEmpty()
        val room = if (place.endsWith(")")) "暂未安排教室" else place
        val weeks = weeksAndTeachers.substringBefore("[").trim()
        return weeks to room
    }

    internal fun extractParity(s: String): Pair<Int, String> {
        val parity = when {
            "单" in s -> 1
            "双" in s -> 2
            else -> 0
        }
        val clean = s.replace("（", "(").replace("）", ")")
            .replace("(单)", "").replace("(双)", "")
        return parity to clean
    }

    internal fun parseWeeks(s: String): List<Pair<Int, Int>> {
        if (s.isBlank()) return emptyList()
        val clean = s.replace("周", "").replace("单周", "").replace("双周", "")
            .replace("单", "").replace("双", "").trim()
        if (clean.isBlank()) return emptyList()
        val out = mutableListOf<Pair<Int, Int>>()
        for (seg in clean.split(",", "，", "、").map { it.trim() }.filter { it.isNotEmpty() }) {
            if (seg.contains("-")) {
                val parts = seg.split("-", limit = 2).map { it.trim() }
                val a = parts.getOrNull(0)?.toIntOrNull() ?: continue
                val b = parts.getOrNull(1)?.toIntOrNull() ?: a
                out += a to b
            } else {
                val v = seg.toIntOrNull() ?: continue
                out += v to v
            }
        }
        return out
    }

    override fun confidence(): Int {
        if (source.isBlank()) return 0
        return runCatching {
            val root = json.parseToJsonElement(source).jsonObject
            val datas = root["datas"] as? JsonObject
            if ((datas?.get("arrangedList")) is JsonArray) 90 else 0
        }.getOrDefault(0)
    }

    override fun matchedFeatures(): List<String> {
        val out = mutableListOf<String>()
        val ok = runCatching {
            val root = json.parseToJsonElement(source).jsonObject
            val datas = root["datas"] as? JsonObject
            (datas?.get("arrangedList")) is JsonArray
        }.getOrDefault(false)
        if (ok) out += "arrangedList"
        return out
    }
}

private fun JsonObject.str(key: String): String =
    runCatching { (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty() }
        .getOrDefault("")
