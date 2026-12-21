// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

import org.jsoup.Jsoup

open class JwQzParser(source: String) : JwParser(source) {

    open val tableName: String = "kbcontent"

    open fun parseCourseName(infoStr: String): String {
        return try {
            Jsoup.parse(infoStr.substringBefore("<font").trim()).text()
        } catch (e: Exception) {
            infoStr.substringBefore("<font").trim()
        }
    }

    open fun convert(day: Int, nodeCount: Int, infoStr: String, courseList: MutableList<JwCourse>) {
        val node = nodeCount * 2 - 1
        val courseHtml = Jsoup.parse(infoStr)
        val courseName = parseCourseName(infoStr)
        val teacher = courseHtml.getElementsByAttributeValue("title", "老师").text().trim()
            .ifEmpty {
                courseHtml.getElementsByAttributeValue("title", "教师").text().trim()
            }
        val room = courseHtml.getElementsByAttributeValue("title", "教室").text().trim() +
            courseHtml.getElementsByAttributeValue("title", "分组").text().trim()
        val weekStr = courseHtml.getElementsByAttributeValue("title", "周次(节次)")
            .text().substringBefore("(周)").trim()
        val weekList = weekStr.split(',')

        var startWeek = 0
        var endWeek = 0
        var type = 0

        weekList.forEach { weekItem ->
            if (weekItem.contains('-')) {
                val weeks = weekItem.split('-')
                if (weeks.isNotEmpty()) startWeek = weeks[0].toIntOrNull() ?: 1
                if (weeks.size > 1) {
                    type = when {
                        weeks[1].contains('单') -> 1
                        weeks[1].contains('双') -> 2
                        else -> 0
                    }
                    endWeek = weeks[1]
                        .replace("周", "")
                        .replace("(", "")
                        .replace(")", "")
                        .replace("单", "")
                        .replace("双", "")
                        .trim()
                        .filter { it.isDigit() }
                        .toIntOrNull() ?: startWeek
                }
            } else {
                type = when {
                    weekItem.contains('单') -> 1
                    weekItem.contains('双') -> 2
                    else -> 0
                }
                val v = weekItem.replace("周", "").replace("单", "").replace("双", "")
                    .substringBefore('(').trim().filter { it.isDigit() }.toIntOrNull() ?: 1
                startWeek = v
                endWeek = v
            }
            courseList.add(
                JwCourse(
                    name = courseName,
                    room = room,
                    teacher = teacher,
                    day = day,
                    startNode = node,
                    endNode = node + 1,
                    startWeek = startWeek,
                    endWeek = endWeek,
                    type = type
                )
            )
        }
    }

    override fun generateCourseList(): List<JwCourse> {
        val courseList = arrayListOf<JwCourse>()
        val doc = Jsoup.parse(source)
        val kbTable = doc.getElementById("kbtable")
            ?: throw JwParseException(
                "页面缺少 #kbtable，可能未到达课表页/选错教务类型",
                attempts = listOf(
                    JwParserRegistry.ParserAttempt(
                        parserName = "JwQzParser",
                        type = JwProtocol.TYPE_QZ,
                        courseCount = 0,
                        confidence = confidence(),
                        matchedFeatures = matchedFeatures(),
                        exception = "NO_TABLE_CONTAINER_MARKER",
                    )
                ),
            )
        val trs = kbTable.getElementsByTag("tr")

        var nodeCount = 0
        for (tr in trs) {
            val tds = tr.getElementsByTag("td")
            if (tds.isEmpty()) {
                continue
            }
            nodeCount++

            var day = 0
            for (td in tds) {
                day++
                val divs = td.getElementsByTag("div")
                for (div in divs) {
                    val courseElements = div.getElementsByClass(tableName)
                    if (courseElements.text().isBlank()) continue
                    val courseHtml = courseElements.html()
                    var startIndex = 0
                    var splitIndex = courseHtml.indexOf("-----")
                    while (splitIndex != -1) {
                        convert(day, nodeCount, courseHtml.substring(startIndex, splitIndex), courseList)
                        startIndex = courseHtml.indexOf("<br>", splitIndex) + 4
                        splitIndex = courseHtml.indexOf("-----", startIndex)
                    }
                    convert(
                        day,
                        nodeCount,
                        courseHtml.substring(startIndex, courseHtml.length),
                        courseList
                    )
                }
            }
        }
        return courseList
    }

    override fun confidence(): Int {
        return try {
            val doc = Jsoup.parse(source)
            val kbtable = doc.getElementById("kbtable") ?: return 0
            val fontCount = doc.getElementsByAttributeValue("title", "老师").size +
                doc.getElementsByAttributeValue("title", "教师").size +
                doc.getElementsByAttributeValue("title", "教室").size +
                doc.getElementsByAttributeValue("title", "周次(节次)").size
            when {
                fontCount >= 3 -> 100
                kbtable.getElementsByClass(tableName).isNotEmpty() -> 70
                else -> 30
            }
        } catch (e: Exception) { 0 }
    }

    override fun matchedFeatures(): List<String> = try {
        val doc = Jsoup.parse(source)
        buildList {
            if (doc.getElementById("kbtable") != null) add("id=kbtable")
            if (doc.getElementsByClass(tableName).isNotEmpty()) add("class=$tableName")
            if (doc.getElementsByAttributeValue("title", "老师").isNotEmpty()) add("title=老师")
            if (doc.getElementsByAttributeValue("title", "教师").isNotEmpty()) add("title=教师")
            if (doc.getElementsByAttributeValue("title", "教室").isNotEmpty()) add("title=教室")
            if (doc.getElementsByAttributeValue("title", "周次(节次)").isNotEmpty()) add("title=周次(节次)")
        }
    } catch (e: Exception) { emptyList() }
}
