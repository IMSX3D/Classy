package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwChaoxingKbParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun expandWeeks(zcstr: String): Set<Int> {
        val weeks = mutableSetOf<Int>()
        for (part in zcstr.split(',', '，')) {
            val t = part.trim()
            if (t.isEmpty()) continue
            if (t.contains('-') || t.contains('～') || t.contains('~')) {
                val se = t.split('-', '～', '~').map { it.trim().toIntOrNull() }
                if (se.size == 2 && se[0] != null && se[1] != null && se[0]!! <= se[1]!!) {
                    for (w in se[0]!!..se[1]!!) weeks.add(w)
                }
            } else {
                t.toIntOrNull()?.let { weeks.add(it) }
            }
        }
        return weeks
    }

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

    private fun JsonObject.str(key: String): String =
        this[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.trim().orEmpty()

    private fun JsonObject.int(key: String): Int? =
        this[key]?.let {
            runCatching { it.jsonPrimitive.contentOrNull?.trim()?.toIntOrNull() }.getOrNull()
        }

    private fun resolveEarlyMorningOffset(curriculum: JsonObject?): Int {
        if (curriculum == null) return 0
        val raw = curriculum.int("earlyMorningSection") ?: 0
        if (raw <= 0) return 0
        val maxLength = curriculum.int("maxLength") ?: 0
        val configSize = runCatching {
            curriculum["lessonTimeConfigArray"]?.jsonArray?.size ?: 0
        }.getOrDefault(0)
        return if (maxLength > 0 && configSize >= maxLength + raw) raw else 0
    }

    override fun generateCourseList(): List<JwCourse> {
        val root = runCatching { json.parseToJsonElement(source).jsonObject }.getOrNull()
            ?: return emptyList()
        val curriculum = runCatching { root["curriculum"]?.jsonObject }.getOrNull()
        val buckets = runCatching { root["weeks"]?.jsonArray }.getOrNull() ?: return emptyList()

        val maxWeek = curriculum?.int("maxWeek") ?: 0
        val offset = resolveEarlyMorningOffset(curriculum)

        data class Arrangement(
            val name: String,
            val day: Int,
            val startNode: Int,
            val endNode: Int,
            val room: String,
            val teacher: String,
        )

        val weeksByArrangement = linkedMapOf<Arrangement, MutableSet<Int>>()

        for (bucketEl in buckets) {
            val bucket = runCatching { bucketEl.jsonObject }.getOrNull() ?: continue
            val bucketWeek = bucket.int("week")
            val rows = runCatching { bucket["rows"]?.jsonArray }.getOrNull() ?: continue
            for (rowEl in rows) {
                val row = runCatching { rowEl.jsonObject }.getOrNull() ?: continue

                val name = row.str("name").ifBlank { row.str("courseName") }
                if (name.isBlank()) continue

                val day = row.int("dayOfWeek") ?: row.int("day") ?: continue
                if (day !in 1..7) continue

                val beginNumber = row.int("beginNumber") ?: row.int("begin") ?: continue
                if (beginNumber < 1) continue
                val length = (row.int("length") ?: 1).coerceAtLeast(1)
                val startNode = beginNumber + offset
                val endNode = startNode + length - 1

                val room = row.str("location").ifBlank { row.str("onlineLocation") }
                val teacher = row.str("teacherName").ifBlank { row.str("teacher") }

                val weeks = expandWeeks(row.str("weeks")).ifEmpty {
                    bucketWeek?.let { setOf(it) } ?: emptySet()
                }
                if (weeks.isEmpty()) continue

                val arrangement = Arrangement(
                    name = name,
                    day = day,
                    startNode = startNode,
                    endNode = endNode,
                    room = room,
                    teacher = teacher,
                )
                weeksByArrangement.getOrPut(arrangement) { mutableSetOf() }.addAll(weeks)
            }
        }

        val courses = mutableListOf<JwCourse>()
        for ((arrangement, weekSet) in weeksByArrangement) {
            val weeks = weekSet.filter { maxWeek <= 0 || it in 1..maxWeek }.sorted()
            if (weeks.isEmpty()) continue
            for ((startWeek, endWeek, type) in weekRuns(weeks)) {
                courses += JwCourse(
                    name = arrangement.name,
                    room = arrangement.room,
                    teacher = arrangement.teacher,
                    day = arrangement.day,
                    startNode = arrangement.startNode,
                    endNode = arrangement.endNode,
                    startWeek = startWeek,
                    endWeek = endWeek,
                    type = type,
                )
            }
        }
        return courses.sortedWith(
            compareBy({ it.day }, { it.startNode }, { it.name }, { it.startWeek }, { it.type })
        )
    }
}
