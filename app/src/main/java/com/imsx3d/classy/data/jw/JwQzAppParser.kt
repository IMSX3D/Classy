package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwQzAppParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override fun generateCourseList(): List<JwCourse> {
        val root = json.parseToJsonElement(source).jsonObject
        val grids = extractGrids(root)
        val seen = mutableSetOf<String>()
        val result = mutableListOf<JwCourse>()
        for (grid in grids) {
            val rows = (grid["courses"] as? kotlinx.serialization.json.JsonArray) ?: continue
            for (el in rows) {
                if (el !is kotlinx.serialization.json.JsonObject) continue
                val dedupKey = el.toString()
                if (!seen.add(dedupKey)) continue
                val o = el
                fun str(k: String): String = o[k]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

                val name = str("courseName")
                if (name.isBlank()) continue
                val teacher = str("teacherName")
                val room = sequenceOf(str("classroomNub"), str("classroomName"), str("location"))
                    .firstOrNull { it.isNotBlank() } ?: ""
                val timeSpecs = parseClassTime(str("classTime"))
                if (timeSpecs.isEmpty()) continue
                val weeks = parseWeekSpec(str("classWeek").ifBlank { str("classWeekDetails") })

                for ((day, startNode, endNode) in timeSpecs) {
                    for ((sw, ew, type) in weekRuns(weeks)) {
                        result += JwCourse(
                            name = name,
                            room = room,
                            teacher = teacher,
                            day = day,
                            startNode = startNode,
                            endNode = endNode,
                            startWeek = sw,
                            endWeek = ew,
                            type = type,
                        )
                    }
                }
            }
        }
        return result
    }

    private fun extractGrids(root: kotlinx.serialization.json.JsonObject): List<kotlinx.serialization.json.JsonObject> {
        val weeks = root["weeks"] as? kotlinx.serialization.json.JsonArray
        if (weeks != null) {
            return weeks.mapNotNull { it as? kotlinx.serialization.json.JsonObject }
                .mapNotNull { (it["data"] as? kotlinx.serialization.json.JsonArray) }
                .flatMap { data -> data.mapNotNull { it as? kotlinx.serialization.json.JsonObject } }
        }
        val data = root["data"] as? kotlinx.serialization.json.JsonArray ?: return emptyList()
        return data.mapNotNull { it as? kotlinx.serialization.json.JsonObject }
    }

    internal fun parseClassTime(v: String): List<Triple<Int, Int, Int>> {
        if (v.isEmpty() || v.any { it < '0' || it > '9' }) return emptyList()
        val day = v[0] - '0'
        if (day !in 1..7) return emptyList()
        val rest = v.substring(1)
        if (rest.length % 2 != 0) return emptyList()
        if (rest.isEmpty()) return emptyList()
        val specs = mutableListOf<Triple<Int, Int, Int>>()
        var i = 0
        while (i < rest.length) {
            val start = rest.substring(i, i + 2).toIntOrNull() ?: return emptyList()
            val end = if (i + 4 <= rest.length) {
                rest.substring(i + 2, i + 4).toIntOrNull() ?: return emptyList()
            } else {
                start
            }
            if (start < 1 || end < start) return emptyList()
            specs += Triple(day, start, end)
            i += 4
        }
        return specs
    }

    internal fun parseWeekSpec(spec: String): List<Int> {
        val weeks = sortedSetOf<Int>()
        val weekToken = Regex("^(\\d+)-(\\d+)$")
        val single = Regex("^(\\d+)$")
        for (token in spec.split(',')) {
            val t = token.trim()
            if (t.isEmpty()) continue
            val r = weekToken.find(t)
            if (r != null) {
                val lo = r.groupValues[1].toIntOrNull() ?: continue
                val hi = r.groupValues[2].toIntOrNull() ?: continue
                if (lo in 1..30 && hi in lo..30) {
                    for (w in lo..hi) weeks += w
                }
            } else {
                val one = single.find(t)?.groupValues?.get(1)?.toIntOrNull() ?: continue
                if (one in 1..30) weeks += one
            }
        }
        return weeks.toList()
    }

    internal fun weekRuns(weeks: List<Int>): List<Triple<Int, Int, Int>> {
        if (weeks.isEmpty()) return emptyList()
        val runs = mutableListOf<Pair<Int, Int>>()
        var start = weeks[0]
        var prev = weeks[0]
        for (w in weeks.drop(1)) {
            if (w == prev + 1) {
                prev = w
            } else {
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

    override fun confidence(): Int = when {
        source.contains("\"classWeekDetails\"") && source.contains("\"classTime\"") -> 90
        source.contains("\"classWeek\"") && source.contains("\"classTime\"") -> 85
        else -> 0
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("\"classWeekDetails\"")) add("classWeekDetails")
        if (source.contains("\"classTime\"")) add("classTime")
        if (source.contains("\"courses\":[")) add("courses[]")
        if (source.contains("\"code\"") && source.contains("\"Msg\"")) add("code/Msg envelope")
    }
}
