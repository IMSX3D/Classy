// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

import org.jsoup.Jsoup

class JwHnustParser(source: String, internal val oldQzType: Int = 0) : JwParser(source) {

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
                    val style = div.attr("style").replace(" ", "").lowercase()
                    if (div.text().isBlank()) continue
                    if (oldQzType == 0) {
                        if (style != "display:none;") continue
                    } else {
                        if (style == "display:none;") continue
                    }

                    val split = div.html().split("<br>").map { it.trim() }
                    var preIndex = -1

                    for (i in split.indices) {
                        if (WEEK_PATTERN2.containsMatchIn(split[i])) {
                            if (preIndex != -1) toCourse(split, preIndex, div, day, courseList)
                            preIndex = i
                        }
                        if (i == split.size - 1) toCourse(split, preIndex, div, day, courseList)
                    }
                }
            }
        }
        return courseList
    }

    private fun toCourse(
        split: List<String>, preIndex: Int, div: org.jsoup.nodes.Element,
        day: Int, out: MutableList<JwCourse>
    ) {
        if (preIndex == -1) return
        if (preIndex - 1 < 0 || preIndex + 1 >= split.size) return
        val courseName = Jsoup.parse(split[0]).text().trim()
        val room = Jsoup.parse(split[preIndex + 1]).text().trim()
        val teacher = Jsoup.parse(split[preIndex - 1]).text().trim()

        val timeInfo = Jsoup.parse(split[preIndex]).text().trim().split(",")
        for (t in timeInfo) {
            val s = t.trim()
            if (s.isBlank()) continue
            val weekStr = s.substringBefore('周').trim()
            if (weekStr.isBlank()) continue
            val startWeek: Int
            val endWeek: Int
            if (weekStr.contains('-')) {
                startWeek = weekStr.substringBefore('-').filter { it.isDigit() }.toIntOrNull() ?: continue
                endWeek = weekStr.substringAfter('-').filter { it.isDigit() }.toIntOrNull() ?: startWeek
            } else {
                startWeek = weekStr.filter { it.isDigit() }.toIntOrNull() ?: continue
                endWeek = startWeek
            }
            val nodeIdx = div.attr("id").split('-').firstOrNull()
                ?.filter { it.isDigit() }?.toIntOrNull() ?: continue
            val startNode = nodeIdx * 2 - 1
            out += JwCourse(
                name = courseName, teacher = teacher, room = room,
                day = day.coerceIn(1, 7),
                startNode = startNode.coerceAtLeast(1),
                endNode = (startNode + 1).coerceAtLeast(startNode),
                startWeek = startWeek.coerceAtLeast(1),
                endWeek = endWeek.coerceAtLeast(startWeek),
                type = 0
            )
        }
    }

    companion object {
        private val WEEK_PATTERN2 = Regex("""\d{1,2}周""")
    }

    override fun confidence(): Int = try {
        val doc = org.jsoup.Jsoup.parse(source)
        val kbtable = doc.getElementById("kbtable") ?: return 0
        val hiddenDivs = doc.getElementsByAttribute("style")
        val hasIdDiv = doc.select("div[id]").isNotEmpty()
        when {
            hiddenDivs.isNotEmpty() && hasIdDiv -> 100
            hiddenDivs.isNotEmpty() -> 80
            else -> 60
        }
    } catch (e: Exception) { 0 }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("kbtable")) add("id=kbtable")
        if (source.contains("display:none") || source.contains("display: none")) add("div[style=display:none]")
        if (Regex("""div[^>]+id="\d+-\d+"""").containsMatchIn(source)) add("div id=N-M")
    }
}
