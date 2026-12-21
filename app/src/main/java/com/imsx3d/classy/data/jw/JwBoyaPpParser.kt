package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwBoyaPpParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override fun confidence(): Int =
        if (source.contains("\"rows\"") && source.contains("\"courseName\"")) 90 else 0

    override fun matchedFeatures(): List<String> {
        val hits = mutableListOf<String>()
        if (source.contains("\"rows\"")) hits += "boya_pp:rows"
        if (source.contains("\"courseName\"")) hits += "boya_pp:courseName"
        if (source.contains("\"whichWeek\"")) hits += "boya_pp:whichWeek"
        if (source.contains("\"lessonNumber\"")) hits += "boya_pp:lessonNumber"
        return hits
    }

    private fun str(o: kotlinx.serialization.json.JsonObject, k: String): String =
        o[k]?.let { (it as? JsonPrimitive)?.contentOrNull }?.trim().orEmpty()

    private fun intOf(o: kotlinx.serialization.json.JsonObject, vararg keys: String): Int? {
        for (k in keys) {
            val el = o[k] ?: continue
            val n = when (el) {
                is JsonPrimitive -> el.intOrNull ?: el.contentOrNull?.trim()?.toIntOrNull()
                is kotlinx.serialization.json.JsonArray ->
                    (el.firstOrNull() as? JsonPrimitive)?.intOrNull
                else -> null
            }
            if (n != null) return n
        }
        return null
    }

    override fun generateCourseList(): List<JwCourse> {
        val rows = extractRows() ?: return emptyList()

        data class Prim(
            val name: String, val day: Int, val node: Int, val week: Int,
            val room: String, val teacher: String
        )

        val prims = mutableListOf<Prim>()
        for (el in rows) {
            val o = runCatching { el.jsonObject }.getOrNull() ?: continue

            if ((o["suspension"] as? JsonPrimitive)?.contentOrNull == "true") continue
            if ((o["deleted"] as? JsonPrimitive)?.contentOrNull == "true") continue

            val name = str(o, "courseName")
            if (name.isBlank()) continue

            val day = intOf(o, "week") ?: continue
            if (day !in 1..7) continue

            val node = intOf(o, "lessonNumber") ?: continue
            if (node < 1) continue

            val week = intOf(o, "whichWeek", "originWhichWeek") ?: continue

            val room = str(o, "classroomName").ifBlank { str(o, "classroomCode") }
            val teacher = runCatching {
                (o["courseTeacher"]?.jsonArray ?: kotlinx.serialization.json.JsonArray(emptyList()))
                    .mapNotNull { t ->
                        (t as? kotlinx.serialization.json.JsonObject)?.get("name")
                            ?.let { n -> (n as? JsonPrimitive)?.contentOrNull?.trim() }
                            ?.takeIf { it.isNotBlank() }
                    }
                    .distinct().sorted().joinToString("、")
            }.getOrDefault("")

            prims.add(Prim(name, day, node, week, room, teacher))
        }
        if (prims.isEmpty()) return emptyList()

        val grouped = LinkedHashMap<Triple<String, Int, Pair<String, String>>, MutableMap<Int, MutableSet<Int>>>()
        for (p in prims) {
            val key = Triple(p.name, p.day, p.room to p.teacher)
            grouped.getOrPut(key) { LinkedHashMap() }
                .getOrPut(p.node) { mutableSetOf() }.add(p.week)
        }

        val result = mutableListOf<JwCourse>()
        for ((key, nodeWeeks) in grouped) {
            val (name, day, roomTeacher) = key
            val nodes = nodeWeeks.keys.sorted()
            var i = 0
            while (i < nodes.size) {
                var j = i
                while (j + 1 < nodes.size &&
                    nodes[j + 1] == nodes[j] + 1 &&
                    nodeWeeks[nodes[j + 1]] == nodeWeeks[nodes[j]]
                ) j++
                val startNode = nodes[i]
                val endNode = nodes[j]
                val weeks = nodeWeeks[nodes[i]]!!.sorted()
                for ((sw, ew, type) in weekRuns(weeks)) {
                    result.add(
                        JwCourse(
                            name = name,
                            room = roomTeacher.first,
                            teacher = roomTeacher.second,
                            day = day,
                            startNode = startNode,
                            endNode = endNode,
                            startWeek = sw,
                            endWeek = ew,
                            type = type
                        )
                    )
                }
                i = j + 1
            }
        }
        return result
    }

    private fun extractRows() = runCatching {
        val root = json.parseToJsonElement(source)
        when {
            root is kotlinx.serialization.json.JsonArray -> root
            root is kotlinx.serialization.json.JsonObject -> when (val r = root["rows"]) {
                is kotlinx.serialization.json.JsonArray -> r
                else -> when (val d = root["data"]) {
                    is kotlinx.serialization.json.JsonArray -> d
                    is kotlinx.serialization.json.JsonObject -> d["rows"] as? kotlinx.serialization.json.JsonArray
                    else -> null
                }
            }
            else -> null
        }
    }.getOrNull()

    private fun weekRuns(weeks: List<Int>): List<Triple<Int, Int, Int>> {
        if (weeks.isEmpty()) return emptyList()
        val runs = mutableListOf<Pair<Int, Int>>()
        var start = weeks[0]
        var prev = weeks[0]
        for (w in weeks.drop(1)) {
            if (w == prev + 1) prev = w
            else {
                runs += start to prev
                start = w
                prev = w
            }
        }
        runs += start to prev
        if (runs.size == 1) return listOf(Triple(runs[0].first, runs[0].second, 0))
        if (weeks.size >= 2 && (1 until weeks.size).all { weeks[it] - weeks[it - 1] == 2 }) {
            val type = if (weeks.first() % 2 == 1) 1 else 2
            return listOf(Triple(weeks.first(), weeks.last(), type))
        }
        return runs.map { Triple(it.first, it.second, 0) }
    }
}
