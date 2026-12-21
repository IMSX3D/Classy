package com.imsx3d.classy.data.jw

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwYethanParser(source: String) : JwParser(source) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    internal val classTimeRegex = Regex("""^([0-9、\-]+)周\s*星期(.)\s*([0-9\-]+)节$""")

    private val dayCharToNumber = mapOf(
        '一' to 1, '二' to 2, '三' to 3, '四' to 4,
        '五' to 5, '六' to 6, '日' to 7, '天' to 7,
    )

    override fun generateCourseList(): List<JwCourse> {
        val rows = runCatching {
            json.parseToJsonElement(source).jsonObject["data"]?.jsonArray
        }.getOrNull() ?: return emptyList()

        val result = mutableListOf<JwCourse>()
        for (el in rows) {
            val o = runCatching { el.jsonObject }.getOrNull() ?: continue
            fun str(k: String): String =
                o[k]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.trim().orEmpty()

            val name = str("courseName")
            if (name.isBlank()) continue
            val teacher = str("staffName")

            for (i in 1..40) {
                val timeRaw = str("classTime$i")
                if (timeRaw.isBlank()) continue
                val place = roomOf(str("classPlace$i"))
                val m = classTimeRegex.matchEntire(timeRaw) ?: continue

                val dayChar = m.groupValues[2].firstOrNull() ?: continue
                val day = dayCharToNumber[dayChar] ?: continue
                val nodeStr = m.groupValues[3]
                val startNode = if (nodeStr.contains('-')) {
                    nodeStr.substringBefore('-').trim().toIntOrNull() ?: continue
                } else nodeStr.trim().toIntOrNull() ?: continue
                val endNode = if (nodeStr.contains('-')) {
                    nodeStr.substringAfter('-').trim().toIntOrNull() ?: startNode
                } else startNode

                for ((sw, ew) in weekRuns(m.groupValues[1])) {
                    result += JwCourse(
                        name = name,
                        room = place,
                        teacher = teacher,
                        day = day.coerceIn(1, 7),
                        startNode = startNode.coerceAtLeast(1),
                        endNode = endNode.coerceAtLeast(startNode),
                        startWeek = sw,
                        endWeek = ew,
                        type = 0
                    )
                }
            }
        }
        return result
    }

    internal fun weekRuns(weekList: String): List<Pair<Int, Int>> {
        val runs = mutableListOf<Pair<Int, Int>>()
        for (part in weekList.split('、')) {
            val p = part.trim()
            if (p.isBlank()) continue
            if (p.contains('-')) {
                val s = p.substringBefore('-').trim().toIntOrNull() ?: continue
                val e = p.substringAfter('-').trim().toIntOrNull() ?: continue
                if (s in 1..30 && e in s..30) runs += s to e
            } else {
                val w = p.toIntOrNull() ?: continue
                if (w in 1..30) runs += w to w
            }
        }
        return runs
    }

    internal fun roomOf(place: String): String {
        val p = place.trim()
        if (p.isBlank()) return ""
        val openCount = p.count { it == '(' || it == '（' }
        if (openCount >= 2) {
            val lastOpen = p.lastIndexOf('(').let { if (it < 0) p.lastIndexOf('（') else it }
            if (lastOpen > 0) return p.substring(0, lastOpen).trim()
        }
        if (p.startsWith("Online", ignoreCase = true)) return "Online"
        val single = Regex("""^([A-Za-z0-9]+)\s*\(([^()]+)\)$""").matchEntire(p)
        if (single != null && single.groupValues[2].none { it in '一'..'鿿' }) {
            return single.groupValues[1].trim()
        }
        return p
    }

    override fun confidence(): Int = when {
        source.contains("student-course-schedule") || source.contains("\"code\":\"00000\"") &&
            source.contains("\"courseName\"") -> 90
        source.contains("classTime1") || source.contains("classPlace1") -> 80
        source.contains("\"code\":\"A0422\"") || source.contains("\"code\":\"A0230\"") ||
            source.contains("yhxt") -> 60
        else -> 0
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("student-course-schedule")) add("student-course-schedule")
        if (source.contains("\"code\":\"00000\"")) add("code.00000")
        if (source.contains("classTime1")) add("classTime1..40")
        if (source.contains("classPlace1")) add("classPlace1..40")
        if (source.contains("staffName")) add("staffName")
    }
}
