package com.imsx3d.classy.data.jw

import org.json.JSONArray
import org.json.JSONObject

class JwNewUrpParser(source: String) : JwParser(source) {

    override fun generateCourseList(): List<JwCourse> {
        val result = arrayListOf<JwCourse>()

        val jsonText = extractJsonFromHtml(source) ?: return result

        val root = try {
            JSONObject(jsonText)
        } catch (e: Exception) {
            return result
        }
        val dateList = root.optJSONArray("dateList") ?: return result
        if (dateList.length() == 0) return result

        val firstDate = dateList.getJSONObject(0)
        val courseList = firstDate.optJSONArray("selectCourseList") ?: return result

        for (i in 0 until courseList.length()) {
            val course = courseList.getJSONObject(i)
            val name = course.optString("courseName", "").trim()
            val teacher = course.optString("attendClassTeacher", "").trim()
            val timeAndPlaceList = course.optJSONArray("timeAndPlaceList") ?: continue

            for (j in 0 until timeAndPlaceList.length()) {
                val tp = timeAndPlaceList.getJSONObject(j)
                val day = tp.optInt("classDay", 1)
                val startNode = tp.optInt("classSessions", 1)
                val continuing = tp.optInt("continuingSession", 1)
                val endNode = startNode + continuing - 1
                val classWeek = tp.optString("classWeek", "")
                val campus = tp.optString("campusName", "")
                val building = tp.optString("teachingBuildingName", "")
                val room = tp.optString("classroomName", "")
                val fullRoom = (campus + building + room).trim()

                val weekBits = parseWeekBits(classWeek)
                if (weekBits.isEmpty()) continue

                val ranges = weekBitsToRanges(weekBits)
                for (r in ranges) {
                    result += JwCourse(
                        name = name,
                        room = fullRoom,
                        teacher = teacher,
                        day = day,
                        startNode = startNode,
                        endNode = endNode,
                        startWeek = r.first,
                        endWeek = r.second,
                        type = r.third
                    )
                }
            }
        }
        return result
    }

    fun extractJsonForTest(html: String): String? = extractJsonFromHtml(html)

    private fun extractJsonFromHtml(html: String): String? {
        val marker = "dateList"
        val idx = html.indexOf(marker)
        if (idx < 0) return null

        var start = idx
        while (start > 0 && html[start] != '{') start--
        if (html[start] != '{') return null

        var depth = 0
        var inString = false
        var escape = false
        var end = start
        for (i in start until html.length) {
            val c = html[i]
            if (escape) { escape = false; continue }
            if (c == '\\') { escape = true; continue }
            if (c == '"' && !escape) { inString = !inString; continue }
            if (inString) continue
            when (c) {
                '{' -> depth++
                '}' -> { depth--; if (depth == 0) { end = i; break } }
            }
        }
        if (depth != 0) return null
        return html.substring(start, end + 1)
    }

    private fun parseWeekBits(s: String): List<Int> {
        val out = arrayListOf<Int>()
        for (i in s.indices) {
            if (s[i] == '1') out.add(i + 1)
        }
        return out
    }

    private fun weekBitsToRanges(weeks: List<Int>): List<Triple<Int, Int, Int>> {
        if (weeks.isEmpty()) return emptyList()
        val result = mutableListOf<Triple<Int, Int, Int>>()
        var i = 0
        while (i < weeks.size) {
            val start = weeks[i]
            var end = start
            var step = 1
            if (i + 1 < weeks.size) {
                val gap = weeks[i + 1] - start
                when (gap) {
                    1 -> { step = 1; end = weeks[i + 1]; var k = i + 1; while (k + 1 < weeks.size && weeks[k + 1] - weeks[k] == 1) { k++; end = weeks[k] }; i = k + 1 }
                    2 -> {
                        step = 2
                        var k = i + 1
                        while (k + 1 < weeks.size && weeks[k + 1] - weeks[k] == 2) { k++; end = weeks[k] }
                        val type = if (start % 2 != 0) 1 else 2
                        i = k + 1
                        result += Triple(start, end, type)
                        continue
                    }
                    else -> { i++; result += Triple(start, end, 0); continue }
                }
                val type = if (step == 1) 0 else if (start % 2 != 0) 1 else 2
                result += Triple(start, end, type)
            } else {
                result += Triple(start, end, 0)
                i++
            }
        }
        return result
    }

    override fun confidence(): Int {
        val hasDate = source.contains("dateList")
        val hasSelect = source.contains("selectCourseList")
        val hasTime = source.contains("timeAndPlaceList")
        return when {
            hasDate && hasSelect && hasTime -> 100
            hasDate && hasSelect -> 80
            hasDate -> 50
            else -> 0
        }
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("dateList")) add("dateList")
        if (source.contains("selectCourseList")) add("selectCourseList")
        if (source.contains("timeAndPlaceList")) add("timeAndPlaceList")
        if (source.contains("classWeek")) add("classWeek")
    }
}
