// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

import org.jsoup.Jsoup

class JwQzWithNodeParser(source: String) : JwQzParser(source) {

    override fun convert(day: Int, nodeCount: Int, infoStr: String, courseList: MutableList<JwCourse>) {
        val courseHtml = Jsoup.parse(infoStr)
        val courseName = Jsoup.parse(
            infoStr.substringBefore("<font").substringBefore("<span>").trim()
        ).text()
        val teacher = courseHtml.getElementsByAttributeValue("title", "老师").text().trim()
        val room = courseHtml.getElementsByAttributeValue("title", "教室").text().trim() +
            courseHtml.getElementsByAttributeValue("title", "分组").text().trim()
        val tempStr = courseHtml.getElementsByAttributeValue("title", "周次(节次)").text()

        val weekStr = when {
            tempStr.contains(' ') -> courseHtml.getElementsByAttributeValue("title", "周次(节次)").text().split(' ')[0]
            tempStr.isBlank() -> courseHtml.getElementsByAttributeValue("title", "周次").text()
            else -> courseHtml.getElementsByAttributeValue("title", "周次(节次)").text().substringBefore(')')
        }
        val nodeList = when {
            tempStr.contains(' ') -> courseHtml.getElementsByAttributeValue("title", "周次(节次)").text()
                .split(' ')[1].removeSurrounding("[", "]").split('-')
            tempStr.isBlank() -> courseHtml.getElementsByAttributeValue("title", "节次").text()
                .substringAfter(')').removeSurrounding("[", "]").split('-')
            else -> courseHtml.getElementsByAttributeValue("title", "周次(节次)").text()
                .substringAfter(')').removeSurrounding("[", "]").split('-')
        }

        val weekList = weekStr.split(',')
        var startWeek = 0
        var endWeek = 0
        var type = 0

        weekList.forEach { item ->
            if (item.contains('-')) {
                val weeks = item.split('-')
                if (weeks.isNotEmpty()) startWeek = weeks[0].toInt()
                if (weeks.size > 1) {
                    type = when {
                        weeks[1].contains('单') -> 1
                        weeks[1].contains('双') -> 2
                        else -> 0
                    }
                    endWeek = weeks[1].substringBefore('(').toInt()
                }
            } else {
                startWeek = item.substringBefore('(').toInt()
                endWeek = item.substringBefore('(').toInt()
            }
            courseList.add(
                JwCourse(
                    name = courseName,
                    teacher = teacher,
                    room = room,
                    day = day,
                    startNode = nodeList.first().substringBefore('节').toInt(),
                    endNode = nodeList.last().substringBefore('节').toInt(),
                    startWeek = startWeek,
                    endWeek = endWeek,
                    type = type
                )
            )
        }
    }

    override fun matchedFeatures(): List<String> {
        val base = super.matchedFeatures()
        val jsoup = org.jsoup.Jsoup.parse(source)
        val withNode = jsoup.getElementsByAttributeValue("title", "周次(节次)")
        return base + when {
            withNode.any { it.text().contains(' ') } -> listOf("title=周次(节次)空格")
            jsoup.getElementsByAttributeValue("title", "周次").isNotEmpty() -> listOf("title=周次独立", "title=节次独立")
            else -> emptyList()
        }
    }
}
