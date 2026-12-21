// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

import org.jsoup.Jsoup

class JwPekingParser(source: String) : JwParser(source) {

    override fun generateCourseList(): List<JwCourse> {
        val result = arrayListOf<JwCourse>()
        val doc = Jsoup.parse(source)
        val table = doc.selectFirst("table[class=datagrid]") ?: return result
        val tbody = table.selectFirst("tbody") ?: return result

        var teacher = ""
        for (tr in tbody.getElementsByTag("tr")) {
            val tds = tr.getElementsByTag("td")
            if (tds.size < 11) continue
            if (tds[8].text().contains('未')) continue

            val courseName = tds[0].text().trim()
            teacher = tds[4].text().trim()

            var startWeek = 1; var endWeek = 16
            var startNode = 1; var endNode = 2
            var type = 0; var day = 7

            val timeBlocks = tds[7].html().split("<br>")
            for (block in timeBlocks) {
                val timeInfo = Jsoup.parse(block).text().trim().split(' ').filter { it.isNotBlank() }
                if (timeInfo.size < 2) continue

                val token0 = timeInfo[0]
                if (token0.contains('~')) {
                    token0.substringBefore('~').filter { it.isDigit() }.toIntOrNull()?.let { startWeek = it }
                    token0.substringAfter('~').substringBefore('周').filter { it.isDigit() }
                        .toIntOrNull()?.let { endWeek = it }
                }
                type = when {
                    timeInfo[1].contains('单') -> 1
                    timeInfo[1].contains('双') -> 2
                    else -> 0
                }
                for ((index, s) in CHINESE_WEEK_LIST.withIndex()) {
                    if (index != 0 && timeInfo[1].contains(s)) { day = index; break }
                }
                NODE_PATTERN1.find(timeInfo[1])?.let { m ->
                    val v = m.value
                    v.substringBefore('~').filter { ch -> ch.isDigit() }.toIntOrNull()?.let { startNode = it }
                    v.substringAfter('~').substringBefore('节').filter { ch -> ch.isDigit() }
                        .toIntOrNull()?.let { endNode = it }
                }
                val room = if (timeInfo.size >= 3) timeInfo[2]
                           else timeInfo[1].substringAfter('(').substringBefore(')')

                result += JwCourse(
                    name = courseName, day = day,
                    startNode = startNode.coerceAtLeast(1),
                    endNode = endNode.coerceAtLeast(startNode),
                    startWeek = startWeek.coerceAtLeast(1),
                    endWeek = endWeek.coerceAtLeast(startWeek),
                    type = type, teacher = teacher, room = room
                )
            }
        }
        return result
    }

    companion object {
        private val NODE_PATTERN1 = Regex("""\d{1,2}[~]*\d*节""")
        private val CHINESE_WEEK_LIST = arrayOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")
    }

    override fun confidence(): Int = try {
        val doc = org.jsoup.Jsoup.parse(source)
        when {
            doc.selectFirst("table[class=datagrid]") != null -> 100
            source.contains("elective.pku") -> 90
            else -> 0
        }
    } catch (e: Exception) { 0 }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("datagrid")) add("class=datagrid")
        if (source.contains("elective.pku")) add("URL=elective.pku")
    }
}
