// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

import org.jsoup.Jsoup

class JwOldQzParser(source: String) : JwParser(source) {

    override fun generateCourseList(): List<JwCourse> {
        val courseList = arrayListOf<JwCourse>()
        val doc = Jsoup.parse(source)
        val kbtable = doc.getElementById("kbtable") ?: return courseList
        val trs = kbtable.getElementsByTag("tr")

        for (tr in trs) {
            val tds = tr.getElementsByTag("td")
            if (tds.isEmpty()) continue

            var day = -1

            for (td in tds) {
                day++
                val divs = td.getElementsByTag("div")
                for (div in divs) {
                    if (div.attr("style").replace(" ", "") == "display:none;") continue
                    if (div.text().isBlank()) continue

                    val split = div.html().split("<br>")
                    var preIndex = -1

                    fun toCourse() {
                        if (preIndex == -1) return
                        val courseName = Jsoup.parse(split[0]).text().trim()
                        val room = Jsoup.parse(split[preIndex + 1]).text().trim()
                        val teacher = Jsoup.parse(split[preIndex - 1]).text().trim()
                        val timeInfo = Jsoup.parse(split[preIndex]).text().trim().split("周[")
                        val startWeek = if (timeInfo[0].contains('-')) {
                            timeInfo[0].split('-')[0].toInt()
                        } else timeInfo[0].toInt()
                        val endWeek = if (timeInfo[0].contains('-')) {
                            timeInfo[0].split('-')[1].toInt()
                        } else timeInfo[0].toInt()
                        val startNode = timeInfo[1].split('-')[0].toInt()
                        val endNode = timeInfo[1].split('-')[1].substringBefore('节').toInt()

                        courseList.add(
                            JwCourse(
                                name = courseName,
                                room = room,
                                teacher = teacher,
                                day = day,
                                startNode = startNode,
                                endNode = endNode,
                                startWeek = startWeek,
                                endWeek = endWeek,
                                type = 0
                            )
                        )
                    }

                    for (i in split.indices) {
                        if (split[i].contains('[') && split[i].contains(']') &&
                            split[i].contains('节') && split[i].contains('周')
                        ) {
                            if (preIndex != -1) toCourse()
                            preIndex = i
                        }
                        if (i == split.size - 1) toCourse()
                    }
                }
            }
        }
        return courseList
    }

    override fun confidence(): Int {
        val doc = org.jsoup.Jsoup.parse(source)
        val kbtable = doc.getElementById("kbtable") ?: return 0
        val hasTimeToken = source.contains("[") && source.contains("]") &&
            source.contains("周") && source.contains("节")
        return if (hasTimeToken) 100 else 50
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("kbtable")) add("id=kbtable")
        if (source.contains("[") && source.contains("周") && source.contains("节")) add("单元格含[周][节]")
    }
}
