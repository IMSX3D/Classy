package com.imsx3d.classy.data.jw

import org.jsoup.Jsoup

internal class JwCellGridParser(source: String) : JwParser(source) {
    companion object {
        private val cellId = Regex("""Cell([1-7])([1-9]\d?)""")
        private val teacherWeeks = Regex("""(.*?)\s*(\d[\d,，()（）单双\-]*)周""")
        private val range = Regex("""(\d{1,2})(?:-(\d{1,2}))?(?:[(（]([单双])[)）])?""")
        private val separator = Regex("""<br>\s*<br>""")

        private val clock = Regex("""(\d{1,2})\(\1~\1\)\[([01]\d|2[0-3]):([0-5]\d)~([01]\d|2[0-3]):([0-5]\d)]""")

        fun periods(html: String): List<Triple<Int, String, String>> =
            Jsoup.parse(html).select("td.cell[sid][id^=Cell]").mapNotNull { cell ->
                val match = clock.matchEntire(cell.attr("sid")) ?: return@mapNotNull null
                val (node, h1, m1, h2, m2) = match.destructured
                if (cellId.matchEntire(cell.id())?.groupValues?.get(2) != node || "$h1:$m1" >= "$h2:$m2")
                    return@mapNotNull null
                Triple(node.toInt(), "$h1:$m1", "$h2:$m2")
            }.distinct().groupBy { it.first }.values.mapNotNull { it.singleOrNull() }.sortedBy { it.first }

        fun matches(html: String) = html.contains("星期一") && html.contains("节次") &&
            html.contains("thtext") && html.contains("Cell") && html.contains("sid=") &&
            Regex("""<td\b[^>]*\bid=["']Cell[1-7][1-9]\d?["'][^>]*>""").containsMatchIn(html)
    }

    override fun confidence() = if (matches(source)) 100 else 0

    override fun generateCourseList(): List<JwCourse> {
        if (!matches(source)) return emptyList()
        val doc = Jsoup.parse(source)
        doc.outputSettings().prettyPrint(false)
        val table = doc.select("table").firstOrNull { table ->
            val headers = table.select("th.thtext").eachText()
            "节次" in headers && "星期一" in headers && table.selectFirst("td.cell[sid][id^=Cell]") != null
        } ?: return emptyList()
        return table.select("td.cell[sid]").flatMap { cell ->
            if (!cell.hasText()) return@flatMap emptyList()
            val (_, day, node) = requireNotNull(cellId.matchEntire(cell.id())).groupValues
            require(cell.attr("sid").startsWith("$node("))
            val span = cell.attr("rowspan").ifBlank { "1" }.toInt()
            require(span in 1..30)
            separator.split(cell.html()).filter { it.isNotBlank() }.flatMap { block ->
                val lines = block.split("<br>").map { Jsoup.parseBodyFragment(it).text() }
                val name = lines.first().removeSuffix("（理论）").removeSuffix("（实践）").trim()
                require(name.isNotEmpty())
                val (teacher, weeks) = requireNotNull(teacherWeeks.matchEntire(lines[1])).destructured
                val room = lines.drop(2).firstOrNull { '|' in it }?.substringAfter('|').orEmpty().trim()
                weeks.split(',', '，').map { part ->
                    val (first, last, parity) = requireNotNull(range.matchEntire(part)).destructured
                    val start = first.toInt()
                    val end = last.ifEmpty { first }.toInt()
                    require(start in 1..end)
                    val type = when (parity) { "单" -> 1; "双" -> 2; else -> 0 }
                    JwCourse(name, room, teacher.trim(), day.toInt(), node.toInt(), node.toInt() + span - 1, start, end, type)
                }
            }
        }.distinct()
    }
}
