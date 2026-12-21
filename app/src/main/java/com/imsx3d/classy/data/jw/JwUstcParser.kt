package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwUstcParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override fun generateCourseList(): List<JwCourse> {
        val root = runCatching { json.parseToJsonElement(source).jsonObject }
            .getOrNull() ?: return emptyList()
        val tableVm = root["studentTableVm"] as? JsonObject ?: return emptyList()
        val activities = tableVm["activities"] as? JsonArray ?: return emptyList()
        val out = mutableListOf<JwCourse>()
        for (el in activities) {
            val obj = el as? JsonObject ?: continue
            val name = obj.str("courseName")
            if (name.isEmpty()) continue
            val room = obj.fallbackRoom()
            val teacher = obj.joinTeachers()
            val fromCode = obj.parseLessonCode()
            val (startNode, endNode) = if (fromCode.first > 0) fromCode
                else inferNodesFromTime(obj.str("startDate"), obj.str("endDate")) ?: continue
            val weekday = obj.str("weekday").toIntOrNull() ?: continue
            val weeksStr = obj.str("weeksStr")
            if (weeksStr.isEmpty()) continue
            val (typeInt, cleanStr) = parseWeeksType(weeksStr)
            for ((segStart, segEnd) in parseWeekSegments(cleanStr)) {
                val (sw, ew) = JwParity.adjustedRange(segStart, segEnd, typeInt)
                out += JwCourse(
                    name = name,
                    room = room,
                    teacher = teacher,
                    day = weekday,
                    startNode = startNode,
                    endNode = endNode,
                    startWeek = sw,
                    endWeek = ew,
                    type = typeInt,
                )
            }
        }
        return out
    }

    internal fun parseWeeksType(s: String): Pair<Int, String> {
        return when {
            s.contains("单") -> 1 to s.replace("单", "").trim()
            s.contains("双") -> 2 to s.replace("双", "").trim()
            else -> 0 to s.trim()
        }
    }

    internal fun parseWeekSegments(s: String): List<Pair<Int, Int>> {
        if (s.isBlank()) return emptyList()
        val out = mutableListOf<Pair<Int, Int>>()
        for (seg in s.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }) {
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

    private fun JsonObject.fallbackRoom(): String {
        val room = str("room")
        if (room.isNotEmpty()) return room
        val custom = str("customPlace")
        return custom
    }

    private fun JsonObject.joinTeachers(): String {
        val arr = this["teachers"] as? JsonArray ?: return str("teachers")
        return arr.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
    }

    private fun JsonObject.parseLessonCode(): Pair<Int, Int> {
        val s = str("lessonCode")
        if (s.length < 4 || !s.all { it.isDigit() }) return 0 to 0
        val start = s.substring(0, 2).toIntOrNull() ?: 0
        val end = s.substring(2, 4).toIntOrNull() ?: start
        return start to end
    }

    private fun inferNodesFromTime(startDate: String, endDate: String): Pair<Int, Int>? {
        fun parseHHmm(s: String): Int? {
            val parts = s.split(":")
            val h = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: return null
            val m = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return h * 60 + m
        }
        val startMins = parseHHmm(startDate) ?: return null
        val endMins = parseHHmm(endDate) ?: return null
        val slots = listOf(
            8 * 60 to 1,
            10 * 60 + 10 to 3,
            14 * 60 to 5,
            16 * 60 + 10 to 7,
            19 * 60 to 9,
        )
        fun nodeOf(mins: Int): Int? {
            for ((slotMins, node) in slots) {
                if (kotlin.math.abs(mins - slotMins) <= 10) return node
            }
            return null
        }
        val startNode = nodeOf(startMins) ?: return null
        val endNode = (nodeOf(endMins) ?: (startNode + 1)).coerceAtLeast(startNode)
        return startNode to endNode
    }

    override fun confidence(): Int {
        if (source.isBlank()) return 0
        return runCatching {
            val root = json.parseToJsonElement(source).jsonObject
            if (root["studentTableVm"] is JsonObject) 90 else 0
        }.getOrDefault(0)
    }

    override fun matchedFeatures(): List<String> {
        val out = mutableListOf<String>()
        if (runCatching { json.parseToJsonElement(source).jsonObject["studentTableVm"] is JsonObject }
                .getOrDefault(false)) {
            out += "studentTableVm"
        }
        return out
    }
}

private fun JsonObject.str(key: String): String =
    runCatching { (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty() }
        .getOrDefault("")
