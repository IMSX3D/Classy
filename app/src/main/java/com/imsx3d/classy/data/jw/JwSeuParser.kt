package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwSeuParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override fun generateCourseList(): List<JwCourse> {
        val root = runCatching {
            json.parseToJsonElement(source.trim())
        }.getOrNull() ?: return emptyList()

        val arr: JsonArray = when (root) {
            is JsonArray -> root
            is JsonObject -> root["data"] as? JsonArray ?: return emptyList()
            else -> return emptyList()
        }

        val out = mutableListOf<JwCourse>()
        for (el in arr) {
            val o = runCatching { el.jsonObject }.getOrNull() ?: continue

            val name = o["KCM"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.trim().orEmpty()
            if (name.isBlank()) continue

            val teacher = o["SKJS"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?.trim().orEmpty().cleanNull()
            val room = o["JASMC"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                ?.trim().orEmpty().cleanNull()

            val day = o["SKXQ"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: continue
            val startNode = o["KSJC"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: continue
            val endNode = o["JSJC"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.toIntOrNull()
                ?: startNode
            val zcmc = o["ZCMC"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }.orEmpty()

            for ((sw, ew, type) in parseWeekRanges(zcmc)) {
                out += JwCourse(
                    name = name,
                    room = room,
                    teacher = teacher,
                    day = day.coerceIn(1, 7),
                    startNode = startNode.coerceAtLeast(1),
                    endNode = endNode.coerceAtLeast(startNode),
                    startWeek = sw,
                    endWeek = ew,
                    type = type,
                )
            }
        }
        return out
    }

    internal fun parseWeekRanges(zcmc: String): List<Triple<Int, Int, Int>> {
        if (zcmc.isBlank()) return emptyList()
        val out = mutableListOf<Triple<Int, Int, Int>>()

        val clean = zcmc.replace("周", "").replace("（", "(").replace("）", ")")
        val segments = clean.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }

        for (seg in segments) {
            val typeInt = when {
                seg.contains("单") -> 1
                seg.contains("双") -> 2
                else -> 0
            }
            val bare = seg.replace("(单)", "").replace("(双)", "")
            if (bare.contains("-")) {
                val parts = bare.split("-", limit = 2).map { it.trim() }
                val a = parts.getOrNull(0)?.toIntOrNull() ?: continue
                val b = parts.getOrNull(1)?.toIntOrNull() ?: a
                val (sw, ew) = JwParity.adjustedRange(a, b, typeInt)
                out += Triple(sw, ew, typeInt)
            } else {
                val v = bare.toIntOrNull() ?: continue
                out += Triple(v, v, 0)
            }
        }
        return out
    }

    private fun String.cleanNull(): String =
        if (this.lowercase() == "null") "" else this

    override fun confidence(): Int = when {
        source.contains("\"KCM\"") && source.contains("\"ZCMC\"") -> 90
        source.contains("KCM") && source.contains("ZCMC") -> 70
        else -> 0
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("\"KCM\"")) add("KCM")
        if (source.contains("\"ZCMC\"")) add("ZCMC")
        if (source.contains("\"SKXQ\"")) add("SKXQ")
    }
}
