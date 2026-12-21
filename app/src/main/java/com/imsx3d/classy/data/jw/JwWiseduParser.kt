package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

open class JwWiseduParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    protected open val moduleNames: List<String> = listOf("xskcb")

    protected open fun mapSection(dm: Int): Int = dm

    override fun generateCourseList(): List<JwCourse> {
        val root = json.parseToJsonElement(source).jsonObject
        val rows = root["datas"]?.jsonObject
            ?.let { datas ->
                moduleNames.firstNotNullOfOrNull { datas[it]?.jsonObject }
            }
            ?.get("rows")?.jsonArray
            ?: return emptyList()

        val result = mutableListOf<JwCourse>()
        for (el in rows) {
            val o = el.jsonObject
            fun str(k: String): String = o[k]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            fun int(k: String): Int? = str(k).toIntOrNull()

            val name = str("KCM")
            if (name.isBlank()) continue
            val teacher = str("SKJS")
            val room = str("JASMC")
            val day = int("SKXQ") ?: continue
            val startNode = int("KSJC")?.let { mapSection(it) } ?: continue
            val endNode = int("JSJC")?.let { mapSection(it) } ?: startNode
            val skzc = str("SKZC")

            for ((sw, ew, type) in weekRuns(skzc)) {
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

    private fun weekRuns(skzc: String): List<Triple<Int, Int, Int>> {
        val weeks = skzc.mapIndexedNotNull { i, c -> if (c == '1') i + 1 else null }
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
        source.contains("/jwapp/sys/wdkb/") -> 100
        source.contains("xskcb.do") -> 90
        source.contains("datas.xskcb") -> 80
        else -> 0
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("/jwapp/sys/wdkb/")) add("jwapp/sys/wdkb")
        if (source.contains("xskcb.do")) add("xskcb.do")
        if (source.contains("datas.xskcb")) add("datas.xskcb.rows")
    }
}
