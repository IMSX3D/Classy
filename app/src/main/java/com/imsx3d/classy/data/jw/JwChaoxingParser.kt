package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwChaoxingParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun stripHtml(s: String): String =
        if (s.contains('<')) s.replace(Regex("<[^>]*>"), "").trim() else s.trim()

    private fun expandWeeks(zcstr: String): List<Int> {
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
        return weeks.sorted()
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

    override fun generateCourseList(): List<JwCourse> {
        val root = runCatching { json.parseToJsonElement(source).jsonObject }.getOrNull()
            ?: return emptyList()
        val rows = runCatching { root["rows"]!!.jsonArray }.getOrNull() ?: return emptyList()

        data class Row(
            val name: String, val day: Int, val node: Int,
            val weeks: List<Int>, val room: String, val teacher: String
        )

        val parsed = mutableListOf<Row>()
        for (el in rows) {
            val o = runCatching { el.jsonObject }.getOrNull() ?: continue
            fun str(k: String): String =
                o[k]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.trim().orEmpty()

            val name = stripHtml(str("kcmc"))
            if (name.isBlank()) continue

            val day = str("xingqi").toIntOrNull()
                ?: str("rqxl").toIntOrNull()?.div(100)
                ?: continue
            if (day !in 1..7) continue

            val node = str("xjc").toIntOrNull()
                ?: str("rqxl").toIntOrNull()?.let { if (it > 99) it % 100 else it }
                ?: continue

            val weeks = expandWeeks(str("zcstr"))
            if (weeks.isEmpty()) continue

            parsed.add(
                Row(
                    name = name, day = day, node = node, weeks = weeks,
                    room = stripHtml(str("croommc")), teacher = stripHtml(str("tmc"))
                )
            )
        }

        val sorted = parsed.sortedWith(compareBy({ it.day }, { it.node }, { it.name }))
        val result = mutableListOf<JwCourse>()
        var i = 0
        while (i < sorted.size) {
            val cur = sorted[i]
            var endNode = cur.node
            var j = i + 1
            while (j < sorted.size &&
                sorted[j].name == cur.name && sorted[j].day == cur.day &&
                sorted[j].room == cur.room && sorted[j].teacher == cur.teacher &&
                sorted[j].weeks == cur.weeks && sorted[j].node == endNode + 1
            ) {
                endNode = sorted[j].node
                j++
            }
            val weeks = cur.weeks
            for ((sw, ew, type) in weekRuns(weeks)) {
                result.add(
                    JwCourse(
                        name = cur.name, room = cur.room, teacher = cur.teacher,
                        day = cur.day, startNode = cur.node, endNode = endNode,
                        startWeek = sw, endWeek = ew,
                        type = type
                    )
                )
            }
            i = j
        }
        return result
    }
}
