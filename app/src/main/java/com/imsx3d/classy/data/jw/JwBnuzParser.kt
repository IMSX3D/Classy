// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

import org.jsoup.Jsoup

class JwBnuzParser(source: String) : JwParser(source) {

    override fun generateCourseList(): List<JwCourse> {
        val result = arrayListOf<JwCourse>()
        val doc = Jsoup.parse(source)
        val table1 = doc.getElementById("table1") ?: return result
        val trs = table1.getElementsByTag("tr")

        var node = 0
        for (tr in trs) {
            var countFlag = false
            var countDay = 1
            val tds = tr.getElementsByTag("td")
            for (td in tds) {
                val courseValue = td.text().trim()
                if (courseValue in OTHER_HEADER) continue
                if (courseValue.isEmpty()) { if (countFlag) countDay++; continue }
                if (NODE_PATTERN.matches(courseValue)) { node = courseValue.toInt(); countFlag = true; continue }

                val tdHtml = td.html()
                if (!tdHtml.contains("</span>")) { countDay++; continue }
                val infos = tdHtml.substringAfter("</span>")
                    .substringBeforeLast("<br>")
                    .split("<br>")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                if (infos.isEmpty()) { countDay++; continue }
                val courseName = infos[0]

                var i = 1
                while (i < infos.size) {
                    if (i + 1 >= infos.size) break
                    val teacherAndWeek = infos[i]
                    val roomStr = infos[i + 1]
                    if (!teacherAndWeek.contains('{') || !teacherAndWeek.contains('}')) { i += 2; continue }

                    val teacher = teacherAndWeek.substringBefore('{').trim()
                    val weekStr = teacherAndWeek.substringAfter('{').substringBefore('}').trim()

                    val step = roomStr.substringAfterLast('(').substringBeforeLast('节')
                        .trim().toIntOrNull()
                    if (step == null) { i += 2; continue }
                    val room = roomStr.substringBeforeLast('(').trim()

                    for (wp in weekStr.split(',')) {
                        val item = wp.trim()
                        if (item.isEmpty()) continue
                        val type = when {
                            item.contains('单') -> 1
                            item.contains('双') -> 2
                            else -> 0
                        }
                        val startWeek: Int
                        val endWeek: Int
                        if (item.contains('-')) {
                            startWeek = item.substringBefore('-').filter { it.isDigit() }.toIntOrNull() ?: continue
                            endWeek = item.substringAfter('-').filter { it.isDigit() }.toIntOrNull() ?: startWeek
                        } else {
                            startWeek = item.filter { it.isDigit() }.toIntOrNull() ?: continue
                            endWeek = startWeek
                        }
                        result += JwCourse(
                            name = courseName, room = room, teacher = teacher,
                            day = countDay.coerceIn(1, 7),
                            startNode = node, endNode = node + step - 1,
                            startWeek = startWeek.coerceAtLeast(1),
                            endWeek = endWeek.coerceAtLeast(startWeek),
                            type = type
                        )
                    }
                    i += 2
                }
                countDay++
            }
        }
        return result
    }

    companion object {
        private val NODE_PATTERN = Regex("""\d+""")
        private val OTHER_HEADER = setOf(
            "时间", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日",
            "早晨", "上午", "下午", "晚上"
        )
    }

    override fun confidence(): Int = try {
        val doc = org.jsoup.Jsoup.parse(source)
        val table1 = doc.getElementById("table1")
        when {
            table1 != null && source.contains("</span>") -> 100
            source.contains("es.bnuz") -> 90
            table1 != null -> 70
            else -> 0
        }
    } catch (e: Exception) { 0 }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("table1")) add("id=table1")
        if (source.contains("</span>")) add("<span>课程名</span>")
        if (source.contains("es.bnuz")) add("URL=es.bnuz")
        if (source.contains("{") && source.contains("周")) add("{N-M周}")
    }
}
