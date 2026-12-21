// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

import org.json.JSONArray
import org.jsoup.Jsoup

class JwNewZfParser(source: String) : JwParser(source) {

    override fun generateCourseList(): List<JwCourse> {
        parseEmbeddedJson().takeIf { it.isNotEmpty() }?.let { return it }

        return parseHtmlTable()
    }


    private val JSON_MARKERS = listOf("\"kbList\"", "\"xskbcx_json\"", "\"kbxx\"")

    private fun parseEmbeddedJson(): List<JwCourse> {
        for (marker in JSON_MARKERS) {
            val idx = findJsonKeyIndex(source, marker) ?: continue
            val jsonStr = extractBalanced(source, idx) ?: continue
            val courses = parseCourseJsonArray(jsonStr)
            if (courses.isNotEmpty()) return courses
        }
        for (name in listOf("kbList", "xskbcx_json", "kbxx")) {
            val idx = findJsonVarIndex(source, name) ?: continue
            val jsonStr = extractBalanced(source, idx) ?: continue
            val courses = parseCourseJsonArray(jsonStr)
            if (courses.isNotEmpty()) return courses
        }

        val trimmed = source.trim()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val courses = parseCourseJsonArray(trimmed)
            if (courses.isNotEmpty()) return courses
        }

        return emptyList()
    }

    private fun findJsonKeyIndex(s: String, quotedKey: String): Int? {
        var from = 0
        while (true) {
            val idx = s.indexOf(quotedKey, from)
            if (idx < 0) return null
            val after = idx + quotedKey.length
            if (after >= s.length) return null
            var p = after
            while (p < s.length && s[p].isWhitespace()) p++
            if (p < s.length && s[p] == ':') {
                p++
                while (p < s.length && s[p].isWhitespace()) p++
            }
            if (p >= s.length) { from = idx + 1; continue }
            when (s[p]) {
                '{', '[' -> return p
                else -> { from = idx + 1; continue }
            }
        }
    }

    private fun findJsonVarIndex(s: String, name: String): Int? {
        val marker = "var $name"
        var from = 0
        while (true) {
            val idx = s.indexOf(marker, from)
            if (idx < 0) return null
            var p = idx + marker.length
            while (p < s.length && s[p].isWhitespace()) p++
            if (p < s.length && s[p] == '=') {
                p++
                while (p < s.length && s[p].isWhitespace()) p++
                if (p < s.length && (s[p] == '{' || s[p] == '[')) return p
            }
            from = idx + 1
        }
    }

    private fun extractBalanced(s: String, start: Int): String? {
        if (start >= s.length) return null
        val open = s[start]
        val close = when (open) {
            '[' -> ']'
            '{' -> '}'
            else -> return null
        }
        var depth = 0
        var inStr = false
        var esc = false
        for (i in start until s.length) {
            val c = s[i]
            if (esc) { esc = false; continue }
            if (c == '\\') { esc = true; continue }
            if (c == '"') { inStr = !inStr; continue }
            if (inStr) continue
            when (c) {
                open -> depth++
                close -> { depth--; if (depth == 0) return s.substring(start, i + 1) }
            }
        }
        return null
    }

    private fun parseCourseJsonArray(jsonStr: String): List<JwCourse> {
        val result = mutableListOf<JwCourse>()
        try {
            val arr: JSONArray = when (jsonStr[0]) {
                '[' -> JSONArray(jsonStr)
                '{' -> {
                    val obj = org.json.JSONObject(jsonStr)
                    findKbListArray(obj) ?: return emptyList()
                }
                else -> return emptyList()
            }

            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue

                if (o.has("teaxms") || o.has("jxcdmcs") || o.has("jcdm2") || o.has("zcs")) continue

                val name = firstStr(o, "kcmc", "kcm", "kc_mc", "courseName", "rlkcmc", "jxbmc")
                if (name.isBlank()) continue

                val teacher = firstStr(o, "xm", "jsxm", "teacher", "attendClassTeacher", "skjs")

                val room = firstStr(o, "cdmc", "classroomName", "jxcd", "jsmc", "jxlh", "jasdm")

                val day = firstInt(o, "xqj", "kcxq", "xq", "classDay", "skxq")
                    ?: xqjmcToInt(o) ?: continue

                val jcStr = firstStr(o, "jcs", "jc", "classSessions", "ksjcsd", "ksjc")
                if (jcStr.isBlank()) continue

                val zcStr = firstStr(o, "zcd", "kkzc", "zc", "classWeek", "skzc")
                val ranges = parseWeekStr(zcStr)

                for (node in parseSectionRanges(jcStr)) {
                    for (r in ranges) {
                        result += JwCourse(
                            name = name,
                            room = room,
                            teacher = teacher,
                            day = day.coerceIn(1, 7),
                            startNode = node.first.coerceAtLeast(1),
                            endNode = node.second.coerceAtLeast(node.first),
                            startWeek = r.first,
                            endWeek = r.second,
                            type = r.third
                        )
                    }
                }
            }
        } catch (e: Exception) {
        }
        return result
    }

    private fun findKbListArray(obj: org.json.JSONObject, depth: Int = 0): JSONArray? {
        if (depth > 4) return null
        for (key in listOf("kbList", "kbxx", "tmp_list")) {
            val v = obj.optJSONArray(key)
            if (v != null) return v
        }
        for (key in obj.keys()) {
            val v = obj.optJSONObject(key)
            if (v != null) {
                findKbListArray(v, depth + 1)?.let { return it }
                continue
            }
            val arr = obj.optJSONArray(key)
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val inner = arr.optJSONObject(i) ?: continue
                    findKbListArray(inner, depth + 1)?.let { return it }
                }
            }
        }
        return null
    }

    private fun parseSectionRanges(s: String): List<Pair<Int, Int>> {
        if (s.isBlank()) return emptyList()
        val out = mutableListOf<Pair<Int, Int>>()
        s.split(",", "，", ";", "；").forEach { seg ->
            val t = seg.trim().removeSuffix("节").trim()
            if (t.isEmpty()) return@forEach
            if (t.contains("-")) {
                val parts = t.split("-", limit = 2).map { it.trim() }
                val a = parts.getOrNull(0)?.toIntOrNull()
                val b = parts.getOrNull(1)?.toIntOrNull()
                if (a != null && b != null && a in 1..16 && b in 1..16) {
                    out += a to b
                }
                return@forEach
            }
            val digits = t.filter { it.isDigit() }
            if (digits.isEmpty()) return@forEach
            if (digits.length >= 2 && digits.length % 2 == 0 && digits.startsWith("0")) {
                var i = 0
                var ok = true
                val nums = mutableListOf<Int>()
                while (i + 1 < digits.length) {
                    val v = digits.substring(i, i + 2).toIntOrNull()
                    if (v == null || v !in 1..16) { ok = false; break }
                    nums += v
                    i += 2
                }
                if (ok && nums.size >= 2) {
                    var k = 0
                    while (k + 1 < nums.size) {
                        out += nums[k] to nums[k + 1]
                        k += 2
                    }
                } else if (ok && nums.size == 1) {
                    out += nums[0] to nums[0]
                }
                return@forEach
            }
            val v = digits.toIntOrNull()
            if (v != null && v in 1..16) out += v to v
        }
        return out
    }

    private fun xqjmcToInt(o: org.json.JSONObject): Int? {
        val s = o.optString("xqjmc", "").trim()
        if (s.isEmpty()) return null
        val zh = charArrayOf('一', '二', '三', '四', '五', '六', '日', '天')
        for (c in s) {
            val idx = zh.indexOf(c)
            if (idx >= 0) {
                return if (idx >= 6) 7 else idx + 1
            }
        }
        return null
    }

    private fun firstStr(o: org.json.JSONObject, vararg keys: String): String {
        for (k in keys) {
            val v = o.optString(k, "").trim()
            if (v.isNotBlank()) return v
        }
        return ""
    }

    private fun firstInt(o: org.json.JSONObject, vararg keys: String): Int? {
        for (k in keys) {
            val v = o.optString(k, "").trim()
            if (v.isNotBlank()) return v.toIntOrNull()
        }
        return null
    }

    private fun parseWeekStr(s0: String): List<Triple<Int, Int, Int>> {
        val s = s0.replace("{", "").replace("}", "").replace("第", "").trim()
        if (s.isBlank()) return listOf(Triple(1, 16, 0))
        val result = mutableListOf<Triple<Int, Int, Int>>()

        if (s.length >= 10 && s.all { it == '0' || it == '1' }) {
            val weeks = s.mapIndexedNotNull { i, c -> if (c == '1') i + 1 else null }
            return bitsToRanges(weeks)
        }

        s.split(",", "，", ";", "；").forEach { part0 ->
            val part = part0.trim()
            if (part.isEmpty()) return@forEach
            val type = when {
                part.contains("(单)") || part.contains("(单周)") || part.endsWith("单") || part.endsWith("单周") -> 1
                part.contains("(双)") || part.contains("(双周)") || part.endsWith("双") || part.endsWith("双周") -> 2
                else -> 0
            }
            val cleaned = part
                .replace("周", "")
                .replace("(", "").replace(")", "")
                .replace("（", "").replace("）", "")
                .trim()
            if (cleaned.contains("-")) {
                val parts = cleaned.split("-", limit = 2)
                val start = parts.getOrNull(0)?.filter { it.isDigit() }?.takeIf { it.isNotEmpty() }?.toIntOrNull()
                val end = parts.getOrNull(1)?.filter { it.isDigit() }?.takeIf { it.isNotEmpty() }?.toIntOrNull()
                if (start != null && end != null) result += Triple(start, end, type)
            } else {
                val v = cleaned.filter { it.isDigit() }.takeIf { it.isNotEmpty() }?.toIntOrNull()
                if (v != null) result += Triple(v, v, type)
            }
        }
        return if (result.isEmpty()) listOf(Triple(1, 16, 0)) else result
    }

    private fun bitsToRanges(weeks: List<Int>): List<Triple<Int, Int, Int>> {
        if (weeks.isEmpty()) return emptyList()
        val result = mutableListOf<Triple<Int, Int, Int>>()
        var i = 0
        while (i < weeks.size) {
            val start = weeks[i]
            var end = start
            if (i + 1 < weeks.size && weeks[i + 1] - start == 2) {
                end = weeks[i + 1]
                var k = i + 1
                while (k + 1 < weeks.size && weeks[k + 1] - weeks[k] == 2) { k++; end = weeks[k] }
                val type = if (start % 2 == 1) 1 else 2
                result += Triple(start, end, type)
                i = k + 1
            } else if (i + 1 < weeks.size && weeks[i + 1] - start == 1) {
                end = weeks[i + 1]
                var k = i + 1
                while (k + 1 < weeks.size && weeks[k + 1] - weeks[k] == 1) { k++; end = weeks[k] }
                result += Triple(start, end, 0)
                i = k + 1
            } else {
                result += Triple(start, end, 0)
                i++
            }
        }
        return result
    }


    private val NODE_PATTERN = Regex("""\(\d{1,2}[-]*\d*节""")

    private fun parseHtmlTable(): List<JwCourse> {
        val doc = Jsoup.parse(source)

        val table1 = doc.getElementById("table1")
        if (table1 != null && table1.selectFirst("td.festival") != null) {
            val result = parseTable1FestivalView(table1)
            if (result.isNotEmpty()) return result
        }

        val gridTable = doc.getElementById("kbgrid_table_0")
        if (gridTable != null) {
            val result = parseKbgridTable0(gridTable)
            if (result.isNotEmpty()) return result
        }

        val listTable = doc.getElementById("kblist_table")
        if (listTable != null) {
            val result = parseKblistTable(listTable)
            if (result.isNotEmpty()) return result
        }

        val container = doc.getElementById("kbtable")
            ?: doc.getElementById("kbgrid")
            ?: doc.selectFirst("table.el-table__body")
            ?: doc.selectFirst(".kbcapi-table")
            ?: doc.selectFirst("[id*=kb]")
        if (container != null) {
            val result = parseKbcontentContainer(container)
            if (result.isNotEmpty()) return result
        }

        return parseHtmlTableFromQz()
    }

    private fun parseTable1FestivalView(table: org.jsoup.nodes.Element): List<JwCourse> {
        val result = mutableListOf<JwCourse>()
        val trs = table.getElementsByTag("tr")
        for (tr in trs) {
            val nodeStr = tr.getElementsByClass("festival").text().trim()
            if (nodeStr.isEmpty()) continue
            val rowNode = nodeStr.toIntOrNull() ?: continue

            val tds = tr.getElementsByTag("td")
            for (td in tds) {
                val tdId = td.attr("id")
                if (tdId.isEmpty()) continue
                val day = tdId[0].toString().toIntOrNull() ?: continue
                if (day !in 1..7) continue

                val divs = td.getElementsByTag("div")
                for (div in divs) {
                    val courseText = div.text().trim()
                    if (courseText.length <= 1) continue
                    val courseName = div.getElementsByClass("title").text().trim()
                    if (courseName.isEmpty()) continue

                    var teacher = ""
                    var room = ""
                    var timeStr = ""
                    val pList = div.getElementsByTag("p")
                    for (p in pList) {
                        when (p.attr("title")) {
                            "教师" -> teacher = p.text().trim()
                            "上课地点" -> room = p.text().trim()
                            "节/周", "周/节" -> timeStr = p.text().trim()
                        }
                    }
                    if (timeStr.isEmpty()) continue

                    val nodeInfo = NODE_PATTERN.find(timeStr)?.value ?: continue
                    val nodes = nodeInfo.substring(1).removeSuffix("节").split("-")
                    var startNode = nodes.getOrNull(0)?.toIntOrNull() ?: continue
                    val endNode = nodes.getOrNull(1)?.toIntOrNull() ?: startNode
                    if (startNode <= 0) startNode = rowNode

                    val weekList = NODE_PATTERN.replace(timeStr, "").split(",")
                    for (weekPart in weekList) {
                        val trimmed = weekPart.trim()
                        if (trimmed.isEmpty()) continue
                        val ranges = parseWeekStr(trimmed)
                        for (r in ranges) {
                            result += JwCourse(
                                name = courseName,
                                room = room,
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
            }
        }
        return result
    }

    private fun parseKbgridTable0(table: org.jsoup.nodes.Element): List<JwCourse> {
        val result = mutableListOf<JwCourse>()
        val trs = table.getElementsByTag("tr")
        for (tr in trs) {
            val tds = tr.getElementsByTag("td")
            for (td in tds) {
                val tdId = td.attr("id")
                if (tdId.isEmpty()) continue
                val day = tdId.split("-").getOrNull(0)?.toIntOrNull() ?: continue
                if (day !in 1..7) continue

                val timetableCons = td.getElementsByClass("timetable_con")
                for (tc in timetableCons) {
                    val titleDiv = tc.getElementsByClass("title").firstOrNull()
                    val name = titleDiv?.text()?.trim().orEmpty()
                    if (name.isEmpty()) continue

                    val pList = tc.getElementsByTag("p")
                    if (pList.size < 3) continue
                    val infoStr = pList[0].text().trim()
                    val position = pList[1].text().trim()
                    val teacher = pList[2].text().trim()

                    val nodeMatch = NODE_PATTERN.find(infoStr) ?: continue
                    val nodes = nodeMatch.value.substring(1).removeSuffix("节").split("-")
                    val startNode = nodes.getOrNull(0)?.toIntOrNull() ?: continue
                    val endNode = nodes.getOrNull(1)?.toIntOrNull() ?: startNode

                    val weekStr = NODE_PATTERN.replace(infoStr, "").trim()
                    val ranges = parseWeekStr(weekStr)
                    if (ranges.isEmpty()) continue

                    for (r in ranges) {
                        result += JwCourse(
                            name = name,
                            room = position,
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
        }
        return result
    }

    private fun parseKblistTable(table: org.jsoup.nodes.Element): List<JwCourse> {
        val result = mutableListOf<JwCourse>()
        val tbodies = table.getElementsByTag("tbody")
        for ((index, tbody) in tbodies.withIndex()) {
            if (index == 0) continue
            if (index > 7) break
            val day = index

            val trs = tbody.getElementsByTag("tr")
            for (tr in trs) {
                val tds = tr.getElementsByTag("td")
                if (tds.size < 2) continue
                val sectionStr = tds[0].text().trim()
                if (sectionStr.isEmpty()) continue
                val nodes = sectionStr.split("-", limit = 2)
                val startNode = nodes.getOrNull(0)?.trim()?.toIntOrNull() ?: continue
                val endNode = nodes.getOrNull(1)?.trim()?.toIntOrNull() ?: startNode

                val titleDiv = tds[1].getElementsByClass("title").firstOrNull()
                val name = titleDiv?.text()?.trim().orEmpty()
                if (name.isEmpty()) continue

                val allText = tds[1].text()
                val weekMatch = Regex("""周数\s*[：:]\s*(.+?)(?=上课地点|教师|$)""").find(allText)
                val roomMatch = Regex("""上课地点\s*[：:]\s*(.+?)(?=教师|$)""").find(allText)
                val teacherMatch = Regex("""教师[\s　]*[：:]\s*(.+?)$""").find(allText)

                val weekStr = weekMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val room = roomMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val teacher = teacherMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()

                if (weekStr.isEmpty()) continue
                val ranges = parseWeekStr(weekStr)
                if (ranges.isEmpty()) continue

                for (r in ranges) {
                    result += JwCourse(
                        name = name,
                        room = room,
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

    private fun parseKbcontentContainer(container: org.jsoup.nodes.Element): List<JwCourse> {
        val result = mutableListOf<JwCourse>()
        val trs = container.getElementsByTag("tr")
        var nodeCount = 0
        for (tr in trs) {
            val tds = tr.getElementsByTag("td")
            if (tds.isEmpty()) continue
            val firstCellText = tds.firstOrNull()?.text()?.trim().orEmpty()
            val isSectionHeader = firstCellText.contains("节") &&
                tds.none { it.getElementsByClass("kbcontent").isNotEmpty() }
            if (isSectionHeader) continue
            nodeCount++
            var day = 0
            for (td in tds) {
                day++
                val cells = td.getElementsByClass("kbcontent")
                if (cells.isEmpty()) continue
                for (cell in cells) {
                    val html = cell.html()
                    if (html.isBlank()) continue
                    val parts = html.split("-----")
                    for (part in parts) {
                        result += parseCell(part.trim(), day, nodeCount)
                    }
                }
            }
        }
        return result
    }

    private fun parseCell(html: String, day: Int, nodeCount: Int): List<JwCourse> {
        val cellDoc = Jsoup.parse(html)
        val name = try {
            Jsoup.parse(html.substringBefore("<font").trim()).text()
        } catch (e: Exception) {
            html.substringBefore("<font").trim()
        }
        if (name.isBlank()) return emptyList()

        val teacher = cellDoc.getElementsByAttributeValue("title", "老师").text().trim()
        val room = cellDoc.getElementsByAttributeValue("title", "教室").text().trim()
        val weekStr = cellDoc.getElementsByAttributeValue("title", "周次(节次)")
            .text().substringBefore("(周)")

        val ranges = parseWeekStr(weekStr)
        val node = nodeCount * 2 - 1

        return ranges.map { r ->
            JwCourse(
                name = name,
                room = room,
                teacher = teacher,
                day = day,
                startNode = node,
                endNode = node + 1,
                startWeek = r.first,
                endWeek = r.second,
                type = r.third
            )
        }
    }

    private fun parseHtmlTableFromQz(): List<JwCourse> {
        return try {
            JwQzParser(source).generateCourseList()
        } catch (e: JwParseException) {
            emptyList()
        }
    }

    override fun confidence(): Int {
        val lower = source.lowercase()
        return when {
            lower.contains("zftal-ui-") || lower.contains("\"kblist\"") -> 100
            lower.contains("kblist_table") -> 80
            lower.contains("kbtable") || lower.contains("kbgrid") -> 70
            else -> 0
        }
    }

    override fun matchedFeatures(): List<String> {
        val lower = source.lowercase()
        return buildList {
            if (lower.contains("\"kblist\"")) add("kbList")
            if (lower.contains("kbgrid_table_0")) add("kbgrid_table_0")
            if (lower.contains("kblist_table")) add("kblist_table")
        }
    }
}
