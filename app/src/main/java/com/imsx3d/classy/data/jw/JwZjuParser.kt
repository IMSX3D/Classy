package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwZjuParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override fun generateCourseList(): List<JwCourse> {
        val root = runCatching { json.parseToJsonElement(source).jsonObject }
            .getOrNull() ?: return emptyList()
        val kbList = root["kbList"] as? JsonArray ?: return emptyList()
        val out = mutableListOf<JwCourse>()
        for (el in kbList) {
            val obj = el as? JsonObject ?: continue
            val xqj = obj.str("xqj").toIntOrNull() ?: continue
            val dsz = obj.str("dsz")
            val typeInt = when (dsz) {
                "0" -> 1
                "1" -> 2
                else -> 0
            }
            val djj = obj.str("djj").toIntOrNull() ?: continue
            val skcd = obj.str("skcd").toIntOrNull() ?: 1
            val rawKcb = obj.str("kcb")
            val kcb = rawKcb.split("zwf")[0].split("<br>")
            if (kcb.isEmpty()) continue
            val name = kcb.getOrNull(0)?.replace("(", "（")?.replace(")", "）")?.trim() ?: continue
            val timeString = kcb.getOrNull(1)?.trim().orEmpty()
            val teacher = kcb.getOrNull(2)?.trim().orEmpty()
            val location = kcb.getOrNull(3)?.trim().orEmpty()
            val segments = parseWeekSegments(timeString)
            for ((startW, endW) in segments) {
                val (sw, ew) = JwParity.adjustedRange(startW, endW, typeInt)
                out += JwCourse(
                    name = name,
                    room = location,
                    teacher = teacher,
                    day = xqj,
                    startNode = djj,
                    endNode = djj + skcd - 1,
                    startWeek = sw,
                    endWeek = ew,
                    type = typeInt,
                )
            }
        }
        return out
    }

    internal fun parseWeekSegments(s: String): List<Pair<Int, Int>> {
        if (s.isBlank()) return emptyList()
        val clean = s.replace("周", "").replace("(单)", "").replace("(双)", "").trim()
        val out = mutableListOf<Pair<Int, Int>>()
        for (seg in clean.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }) {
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
            if (root["kbList"] is JsonArray) 90 else 0
        }.getOrDefault(0)
    }

    override fun matchedFeatures(): List<String> {
        val out = mutableListOf<String>()
        if (runCatching { json.parseToJsonElement(source).jsonObject["kbList"] is JsonArray }
                .getOrDefault(false)) {
            out += "kbList"
        }
        return out
    }
}

private fun JsonObject.str(key: String): String =
    (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.trim().orEmpty()
