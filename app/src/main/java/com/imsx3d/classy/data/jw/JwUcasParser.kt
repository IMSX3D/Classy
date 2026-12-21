package com.imsx3d.classy.data.jw

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup

class JwUcasParser(source: String) : JwParser(source) {
    companion object {
        const val PROVISIONAL_START_WEEK = 1
        const val PROVISIONAL_END_WEEK = 16

        const val DETAIL_MARKER_OPEN = "<!--sleepy-ucas-detail:"
        const val DETAIL_MARKER_CLOSE = "<!--/sleepy-ucas-detail-->"

        const val DETAIL_HOST = "https://xkcts.ucas.ac.cn:8443"

        val DAY_BITS: Map<String, Int> = linkedMapOf(
            "10" to 1,
            "11" to 1,
            "100" to 2,
            "110" to 3,
            "1000" to 4,
            "1010" to 5,
            "1100" to 6,
            "1110" to 7
        );

        const val TYPE_DEFAULT = 0
        const val TYPE_ODD = 1
        const val TYPE_EVEN = 2


        private val DETAIL_URL_ABS = Regex("""https?://[^\s"'<>]+/course/coursetime/\d+""")

        private val DETAIL_URL_REL = Regex("""["'\s](/course/coursetime/\d+)""")

        fun extractDetailUrls(gridHtml: String): List<String> {
            val found = LinkedHashSet<String>()
            found += DETAIL_URL_ABS.findAll(gridHtml).map { it.value }
            for (m in DETAIL_URL_REL.findAll(gridHtml)) {
                found += DETAIL_HOST + m.groupValues[1]
            }
            return found.toList()
        }

        internal fun detailSections(source: String): List<String> =
            DETAIL_SECTION_RE.findAll(source).map { it.groupValues[2] }.toList()

        private val DETAIL_SECTION_RE = Regex(
            Regex.escape(DETAIL_MARKER_OPEN) + "(.*?)" + Regex.escape("-->") +
                "(.*?)" + Regex.escape(DETAIL_MARKER_CLOSE),
            RegexOption.DOT_MATCHES_ALL
        )

        private const val LABEL_NAME = "课程名称"
        private const val LABEL_TIME = "上课时间"
        private const val LABEL_PLACE = "上课地点"
        private const val LABEL_WEEKS = "上课周次"

        private val DAY_NAMES = linkedMapOf(
            "一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5, "六" to 6, "日" to 7, "天" to 7
        )

        private val DETAIL_TIME_RE =
            Regex("""星期\s*([一二三四五六日天])\s*[：:]\s*第?\s*([\d、，,\s\-–—~至]+?)\s*节""")

        private val DETAIL_NAME_RE = Regex("""课程名称\s*[：:]\s*([^<\r\n]+?)\s*<""")

        private val HTML_COMMENT_RE = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)

        private val NUM_TOKEN = Regex("""(\d+)\s*(?:[-–—~至]\s*(\d+))?""")

        internal fun parseNumberList(text: String): List<Int> {
            val out = mutableListOf<Int>()
            for (m in NUM_TOKEN.findAll(text)) {
                val a = m.groupValues[1].toIntOrNull() ?: continue
                val b = m.groupValues[2].toIntOrNull()
                if (b == null) {
                    out += a
                } else {
                    for (w in a..b) out += w
                }
            }
            return out
        }

        internal fun splitWeekRuns(weeks: List<Int>): List<WeekRun> {
            val sorted = weeks.filter { it > 0 }.distinct().sorted()
            if (sorted.isEmpty()) return emptyList()
            val runs = mutableListOf<WeekRun>()
            var runStart = 0
            var prev = 0
            var step = 0
            fun flush() {
                if (runStart == 0) return
                val type = if (step == 2) {
                    if (runStart % 2 == 1) TYPE_ODD else TYPE_EVEN
                } else TYPE_DEFAULT
                runs += WeekRun(runStart, prev, type)
            }
            for (w in sorted) {
                when {
                    runStart == 0 -> { runStart = w; prev = w; step = 0 }
                    w == prev + 1 && step != 2 -> { prev = w; step = 1 }
                    w == prev + 2 && step != 1 -> { prev = w; step = 2 }
                    else -> { flush(); runStart = w; prev = w; step = 0 }
                }
            }
            flush()
            return runs
        }

        internal fun parseDetailPage(html: String): DetailPage? {
            val doc = Jsoup.parse(html)
            val name = DETAIL_NAME_RE.find(HTML_COMMENT_RE.replace(html, ""))?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
                ?: doc.select("tr").firstNotNullOfOrNull { tr ->
                    if (tr.selectFirst("th")?.text()?.trim() == LABEL_NAME) {
                        tr.selectFirst("td")?.text()?.trim()
                    } else null
                }
            if (name.isNullOrBlank()) return null

            val blocks = mutableListOf<DetailBlock>()
            var pendingDay = 0
            var pendingNodes: List<Int> = emptyList()
            var pendingRoom = ""
            var pendingValid = false
            for (tr in doc.select("tr")) {
                val th = tr.selectFirst("th")?.text()?.trim()
                val td = tr.selectFirst("td")?.text()?.trim().orEmpty()
                when (th) {
                    LABEL_TIME -> {
                        val m = DETAIL_TIME_RE.find(td)
                        val nodes = m?.let { parseNumberList(it.groupValues[2]) }.orEmpty()
                        pendingDay = m?.let { DAY_NAMES[it.groupValues[1]] } ?: 0
                        pendingNodes = nodes
                        pendingRoom = ""
                        pendingValid = pendingDay > 0 && nodes.isNotEmpty()
                    }
                    LABEL_PLACE -> if (pendingValid) pendingRoom = td
                    LABEL_WEEKS -> {
                        if (pendingValid) {
                            val weeks = parseNumberList(td).filter { it > 0 }
                            if (weeks.isNotEmpty() && pendingNodes.isNotEmpty()) {
                                blocks += DetailBlock(
                                    day = pendingDay,
                                    startNode = pendingNodes.first(),
                                    endNode = pendingNodes.last(),
                                    room = pendingRoom,
                                    weeks = weeks
                                )
                            }
                        }
                        pendingValid = false
                    }
                }
            }
            if (blocks.isEmpty()) return null
            return DetailPage(name, blocks)
        }
    }

    override fun generateCourseList(): List<JwCourse> {
        return parseJson() ?: parseHtml()
    }

    override fun confidence(): Int = when {
        source.contains("\"courseTimeList\"") &&
            source.contains("\"selectedCourse\"") -> 95
        source.contains("个人课表") &&
            source.contains("/course/coursetime/") -> 90
        else -> 0
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("\"courseTimeList\"")) add("json:courseTimeList")
        if (source.contains("\"selectedCourse\"")) add("json:selectedCourse")
        if (source.contains("个人课表")) add("title:个人课表")
        if (source.contains("/course/coursetime/")) add("href:/course/coursetime/")
    }

    private fun parseJson(): List<JwCourse>? {
        val courseTimeList = extractCourseTimeList(source) ?: return null
        val result = mutableListOf<JwCourse>()
        for (index in 0 until courseTimeList.length()) {
            val item = courseTimeList.optJSONObject(index) ?: continue
            val name = item.optString("courseName").trim()
            val place = item.optString("coursePlace").trim()
            val weekInt = item.optIntOrNull("courseWeek") ?: continue
            val timeInt = item.optIntOrNull("courseTime") ?: continue
            if (name.isBlank()) continue

            val weeks = decodeWeeks(weekInt)
            if (weeks.isEmpty()) continue
            val decodedTime = decodeTime(timeInt) ?: continue
            val (day, startNode, endNode) = decodedTime

            for (run in splitWeekRuns(weeks)) {
                result += JwCourse(
                    name = name,
                    room = place,
                    day = day,
                    startNode = startNode,
                    endNode = endNode,
                    startWeek = run.startWeek,
                    endWeek = run.endWeek,
                    type = run.type
                )
            }
        }
        return result
    }

    private fun extractCourseTimeList(raw: String): JSONArray? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val objStart = trimmed.indexOf('{')
        val arrStart = trimmed.indexOf('[')
        val jsonStart = when {
            objStart >= 0 -> objStart
            arrStart >= 0 -> arrStart
            else -> return null
        }
        val jsonBody = trimmed.substring(jsonStart)
        return try {
            when (jsonBody.first()) {
                '{' -> {
                    val obj = JSONObject(jsonBody)
                    obj.optJSONArray("courseTimeList")
                        ?: obj.optJSONObject("data")?.optJSONArray("courseTimeList")
                }
                '[' -> JSONArray(jsonBody)
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun decodeWeeks(weekInt: Int): List<Int> {
        if (weekInt <= 0) return emptyList()
        val weeks = mutableListOf<Int>()
        var bit = 0
        var n = weekInt
        while (n > 0) {
            if (n and 1 == 1) weeks += bit + 1
            bit++
            n = n ushr 1
        }
        return weeks
    }

    private fun decodeTime(timeInt: Int): Triple<Int, Int, Int>? {
        if (timeInt <= 0) return null
        val binary = java.lang.Integer.toBinaryString(timeInt)
        if (binary.length <= 12) return null
        val dayBits = binary.substring(0, binary.length - 12)
        val day = DAY_BITS[dayBits] ?: return null

        val nodeBits = binary.substring(binary.length - 12).reversed()
        val nodes = mutableListOf<Int>()
        for ((idx, c) in nodeBits.withIndex()) {
            if (c == '1') nodes += idx + 1
        }
        if (nodes.isEmpty()) return null
        return Triple(day, nodes.first(), nodes.last())
    }

    private fun weeksToType(weeks: List<Int>): Int = when {
        weeks.all { it % 2 == 1 } -> TYPE_ODD
        weeks.all { it % 2 == 0 } -> TYPE_EVEN
        else -> TYPE_DEFAULT
    }

    private fun parseHtml(): List<JwCourse> {
        val table = Jsoup.parse(source).select("table").firstOrNull { table ->
            table.select("thead th").any { it.text().contains("节次/星期") } &&
                table.select("a[href*=/course/coursetime/]").isNotEmpty()
        } ?: return emptyList()

        val entries = mutableListOf<Triple<String, Int, Int>>()
        table.select("tbody tr").forEach { row ->
            val node = row.selectFirst("th")?.text()?.trim()?.toIntOrNull() ?: return@forEach
            row.select("> td").forEachIndexed { index, cell ->
                val day = index + 1
                cell.select("a[href*=/course/coursetime/]").map { it.text().trim() }
                    .filter { it.isNotBlank() }.distinct().forEach { name ->
                        entries += Triple(name, day, node)
                    }
            }
        }

        val allBlocks = detailSections(source)
            .mapNotNull { parseDetailPage(it) }
            .flatMap { page -> page.blocks.map { page.courseName to it } }

        fun blockIndexFor(name: String, day: Int, node: Int): Int? {
            allBlocks.forEachIndexed { i, (bname, b) ->
                if (bname == name && b.day == day && node in b.startNode..b.endNode) return i
            }
            return null
        }

        val grouped = entries.groupBy { (name, day, node) ->
            Triple(name, day, blockIndexFor(name, day, node))
        }
        val result = mutableListOf<JwCourse>()
        for ((key, group) in grouped) {
            val (name, day, blockIdx) = key
            val block = blockIdx?.let { allBlocks[it].second }
            val room = block?.room.orEmpty()
            val runs = block?.weeks?.let { splitWeekRuns(it) }
                ?: listOf(WeekRun(PROVISIONAL_START_WEEK, PROVISIONAL_END_WEEK, TYPE_DEFAULT))

            val segments = mutableListOf<Pair<Int, Int>>()
            for (n in group.map { it.third }.sorted()) {
                val last = segments.lastOrNull()
                if (last != null && n == last.second + 1) segments[segments.lastIndex] = last.first to n
                else segments += n to n
            }
            for (seg in segments) {
                for (run in runs) {
                    result += JwCourse(
                        name = name,
                        room = room,
                        day = day,
                        startNode = seg.first,
                        endNode = seg.second,
                        startWeek = run.startWeek,
                        endWeek = run.endWeek,
                        type = run.type
                    )
                }
            }
        }
        return result
    }

    internal data class DetailPage(val courseName: String, val blocks: List<DetailBlock>)

    internal data class DetailBlock(
        val day: Int,
        val startNode: Int,
        val endNode: Int,
        val room: String = "",
        val weeks: List<Int> = emptyList()
    )

    internal data class WeekRun(val startWeek: Int, val endWeek: Int, val type: Int)

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)
}