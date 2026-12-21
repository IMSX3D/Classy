package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwScuParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override fun generateCourseList(): List<JwCourse> {
        val root = runCatching { json.parseToJsonElement(source).jsonObject }
            .getOrNull() ?: return emptyList()
        val dateList = root["dateList"] as? JsonArray ?: return emptyList()
        val first = dateList.firstOrNull() as? JsonObject ?: return emptyList()
        val selectCourseList = first["selectCourseList"] as? JsonArray ?: return emptyList()
        val out = mutableListOf<JwCourse>()
        for (el in selectCourseList) {
            val course = el as? JsonObject ?: continue
            val name = course.str("courseName")
            if (name.isEmpty()) continue
            val teacher = course.str("attendClassTeacher")
            val timeAndPlaceList = course["timeAndPlaceList"] as? JsonArray ?: continue
            for (tpEl in timeAndPlaceList) {
                val tp = tpEl as? JsonObject ?: continue
                val building = tp.str("teachingBuildingName")
                val classroom = tp.str("classroomName")
                val room = building + classroom
                val weekDesc = tp.str("weekDescription")
                val startNode = tp.str("classSessions").toIntOrNull() ?: continue
                val continuing = tp.str("continuingSession").toIntOrNull() ?: 1
                val endNode = startNode + continuing - 1
                val rawDay = tp.str("classDay").toIntOrNull() ?: continue
                val day = rawDay + 1
                val (parity, cleanedWeeks) = extractParity(weekDesc)
                val weeks = parseWeeks(cleanedWeeks)
                for ((sw, ew) in weeks) {
                    val adjustedStart = when (parity) {
                        1 -> if (sw % 2 == 0) sw + 1 else sw
                        2 -> if (sw % 2 != 0) sw + 1 else sw
                        else -> sw
                    }
                    out += JwCourse(
                        name = name,
                        room = room,
                        teacher = teacher,
                        day = day,
                        startNode = startNode,
                        endNode = endNode,
                        startWeek = adjustedStart,
                        endWeek = ew,
                        type = parity,
                    )
                }
            }
        }
        return out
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
        val clean = s.replace(Regex("[^\\d\\-,]"), "")
        if (clean.isBlank()) return emptyList()
        val out = mutableListOf<Pair<Int, Int>>()
        for (seg in clean.split(",").map { it.trim() }.filter { it.isNotEmpty() }) {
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
            val dl = root["dateList"] as? JsonArray
            if (dl != null && dl.isNotEmpty()) {
                val first = dl[0] as? JsonObject
                if ((first?.get("selectCourseList")) is JsonArray) 90 else 0
            } else 0
        }.getOrDefault(0)
    }

    override fun matchedFeatures(): List<String> {
        val out = mutableListOf<String>()
        val ok = runCatching {
            val root = json.parseToJsonElement(source).jsonObject
            val dl = root["dateList"] as? JsonArray
            dl != null && dl.isNotEmpty() &&
                ((dl[0] as? JsonObject)?.get("selectCourseList")) is JsonArray
        }.getOrDefault(false)
        if (ok) out += "selectCourseList"
        return out
    }
}

private fun JsonObject.str(key: String): String =
    runCatching { (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty() }
        .getOrDefault("")