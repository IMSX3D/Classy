package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwCquParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override fun generateCourseList(): List<JwCourse> {
        val rows = runCatching {
            json.parseToJsonElement(source).jsonObject["classTimetableVOList"]?.jsonArray
        }.getOrNull() ?: return emptyList()

        val result = mutableListOf<JwCourse>()
        for (el in rows) {
            val o = runCatching { el.jsonObject }.getOrNull() ?: continue
            fun str(k: String): String =
                o[k]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.trim().orEmpty()
            fun int(k: String): Int? = str(k).toIntOrNull()

            val name = str("courseName")
            if (name.isBlank()) continue

            val teacherRaw = str("instructorName")
            val teacher = if (teacherRaw.isBlank()) "" else teacherRaw.substringBefore('-').trim()

            val room = str("position").ifBlank { str("roomName") }

            val day = int("weekDay") ?: continue

            val pf = str("periodFormat")
            val startNode = if (pf.contains('-')) pf.substringBefore('-').trim().toIntOrNull() ?: continue
            else pf.trim().toIntOrNull() ?: continue
            val endNode = if (pf.contains('-')) pf.substringAfter('-').trim().toIntOrNull() ?: startNode
            else startNode

            for ((sw, ew, type) in weekRuns(str("teachingWeek"))) {
                result += JwCourse(
                    name = name,
                    room = room,
                    teacher = teacher,
                    day = day.coerceIn(1, 7),
                    startNode = startNode.coerceAtLeast(1),
                    endNode = endNode.coerceAtLeast(startNode),
                    startWeek = sw,
                    endWeek = ew,
                    type = type
                )
            }
        }
        return result
    }

    internal fun weekRuns(bitmap: String): List<Triple<Int, Int, Int>> {
        val weeks = bitmap.mapIndexedNotNull { i, c -> if (c == '1') i + 1 else null }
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

        if (runs.size == 1) {
            return listOf(Triple(runs[0].first, runs[0].second, 0))
        }
        if (weeks.size >= 2 && (1 until weeks.size).all { weeks[it] - weeks[it - 1] == 2 }) {
            val type = if (weeks.first() % 2 == 1) 1 else 2
            return listOf(Triple(weeks.first(), weeks.last(), type))
        }
        return runs.map { Triple(it.first, it.second, 0) }
    }

    override fun confidence(): Int = when {
        source.contains("classTimetableVOList") -> 90
        source.contains("my-table-detail") -> 80
        else -> 0
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("classTimetableVOList")) add("classTimetableVOList.rows")
        if (source.contains("my-table-detail")) add("my-table-detail")
    }
}
