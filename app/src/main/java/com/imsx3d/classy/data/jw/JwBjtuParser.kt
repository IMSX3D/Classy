package com.imsx3d.classy.data.jw

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

class JwBjtuParser(source: String) : JwParser(source) {
    companion object {
        const val TYPE_DEFAULT = 0
        const val TYPE_ODD = 1
        const val TYPE_EVEN = 2

        const val DOC_MARKER_PREFIX = "<!--sleepy-bjtu-doc:"

        const val PATH_STUSCHEDULE = "/course_selection/courseselect/stuschedule/"
        const val PATH_SCHEDULE = "/course_selection/courseselecttask/schedule/"

        const val HOST_SUFFIX = "bjtu.edu.cn"

        const val PERIOD_LABEL_RE_SRC = "第\\s*(\\d+)\\s*节"
        const val PERIOD_TIME_RE_SRC = "(\\d{1,2}:\\d{2})\\s*[-–—~至]\\s*(\\d{1,2}:\\d{2})"

        private val PERIOD_LABEL_RE = Regex(PERIOD_LABEL_RE_SRC)
        private val PERIOD_TIME_RE = Regex(PERIOD_TIME_RE_SRC)

        private val WEEK_FORM_RE =
            Regex("""第[\d,，、\s\-~—–－至到]+?周(?:\s*[（(]\s*(单|双)\s*[）)])?""")

        private val WEEK_NUM_RE = Regex("""(\d{1,2})(?:\s*[-~—–－至到]\s*(\d{1,2}))?""")

        private val FOREIGN_ANCHOR_RE = Regex("""jwglxt|xskbcx|zftal|default2\.aspx|xs_main|jqGrid""")

        private val LOGIN_PAGE_RE = Regex("""/client/login/|csrfmiddlewaretoken""")

        private const val DAY_ANCHOR = "星期一"

        private val DAY_HEADER_NAMES = linkedMapOf(
            "一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5, "六" to 6, "日" to 7, "天" to 7
        )

        private const val MAX_WEEK = 30

        internal fun sections(source: String): List<Pair<String, String>> {
            if (!source.contains(DOC_MARKER_PREFIX)) return listOf("plain" to source)
            val out = mutableListOf<Pair<String, String>>()
            var idx = source.indexOf(DOC_MARKER_PREFIX)
            while (idx >= 0) {
                val labelStart = idx + DOC_MARKER_PREFIX.length
                val arrow = source.indexOf("-->", labelStart)
                if (arrow < 0) break
                val label = source.substring(labelStart, arrow).trim()
                val bodyStart = arrow + 3
                val next = source.indexOf(DOC_MARKER_PREFIX, bodyStart)
                val bodyEnd = if (next >= 0) next else source.length
                out += label to source.substring(bodyStart, bodyEnd)
                idx = next
            }
            return out
        }

        internal fun parseWeekRuns(text: String): List<WeekRun> {
            val out = mutableListOf<WeekRun>()
            for (form in WEEK_FORM_RE.findAll(text)) {
                val nums = mutableListOf<Pair<Int, Int?>>()
                for (m in WEEK_NUM_RE.findAll(form.value)) {
                    val a = m.groupValues[1].toIntOrNull() ?: continue
                    val b = m.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull()
                    nums += a to b
                }
                if (nums.isEmpty()) continue
                val parity = when (form.groupValues[1]) {
                    "单" -> 1
                    "双" -> 0
                    else -> -1
                }
                val weeks = sortedSetOf<Int>()
                for ((a, b) in nums) {
                    for (w in a..(b ?: a)) if (w in 1..MAX_WEEK) weeks += w
                }
                val filtered = if (parity >= 0) weeks.filter { it % 2 == parity } else weeks.toList()
                if (filtered.isEmpty()) continue
                var runStart = 0
                var prev = 0
                var step = 0
                for (w in filtered) {
                    when {
                        runStart == 0 -> { runStart = w; prev = w; step = 0 }
                        w == prev + 1 && step != 2 -> { prev = w; step = 1 }
                        w == prev + 2 && step != 1 -> { prev = w; step = 2 }
                        else -> { out += mkRun(runStart, prev, step); runStart = w; prev = w; step = 0 }
                    }
                }
                out += mkRun(runStart, prev, step)
            }
            return out.distinct()
        }

        private fun mkRun(startWeek: Int, endWeek: Int, step: Int): WeekRun = WeekRun(
            startWeek = startWeek,
            endWeek = endWeek,
            type = when {
                step == 2 && startWeek % 2 == 1 -> TYPE_ODD
                step == 2 -> TYPE_EVEN
                else -> TYPE_DEFAULT
            }
        )

        internal fun dayOfWeek(text: String): Int {
            val t = text.trim()
            if (t.isEmpty() || t.length > 4) return 0
            for ((suffix, day) in DAY_HEADER_NAMES) {
                if (t == "星期$suffix" || t == "礼拜$suffix" || t == "周$suffix") return day
            }
            return 0
        }

        internal fun hasTableAnchors(s: String): Boolean =
            s.contains(DAY_ANCHOR) &&
                PERIOD_LABEL_RE.containsMatchIn(s) &&
                s.contains("周") &&
                !FOREIGN_ANCHOR_RE.containsMatchIn(s)

        internal fun isLoginLike(body: String): Boolean =
            LOGIN_PAGE_RE.containsMatchIn(body) && !body.contains(DAY_ANCHOR)
    }

    internal data class WeekRun(val startWeek: Int, val endWeek: Int, val type: Int)

    private data class BlockInfo(
        val name: String,
        val day: Int,
        val node: Int,
        val weeksText: String,
        val teacher: String,
        val room: String,
    )

    override fun generateCourseList(): List<JwCourse> {
        if (!source.contains(DOC_MARKER_PREFIX) && FOREIGN_ANCHOR_RE.containsMatchIn(source)) {
            return emptyList()
        }
        data class Candidate(val label: String, val courses: List<JwCourse>)
        val candidates = mutableListOf<Candidate>()
        for ((label, body) in sections(source)) {
            if (isLoginLike(body)) continue
            val courses = parseTable(body) ?: continue
            if (courses.isEmpty()) continue
            candidates += Candidate(label, courses)
        }
        return candidates.maxWithOrNull(
            compareBy<Candidate>({ it.courses.size }, { sectionPriority(it.label) })
        )?.courses ?: emptyList()
    }

    override fun confidence(): Int = when {
        source.contains(DOC_MARKER_PREFIX) -> 95
        hasTableAnchors(source) -> 92
        else -> 0
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains(DOC_MARKER_PREFIX)) add("bjtu:combined-doc")
        for (label in sections(source).map { it.first }) {
            if (label == "stuschedule") add("path:stuschedule")
            if (label == "schedule") add("path:schedule")
        }
        if (source.contains(DAY_ANCHOR)) add("th:星期一")
        if (PERIOD_LABEL_RE.containsMatchIn(source)) add("cell:第N节")
        if (PERIOD_TIME_RE.containsMatchIn(source)) add("cell:[HH:MM-HH:MM]")
        if (LOGIN_PAGE_RE.containsMatchIn(source)) add("guard:login-page")
        if (!source.contains(DOC_MARKER_PREFIX) && FOREIGN_ANCHOR_RE.containsMatchIn(source)) {
            add("guard:foreign-anchor")
        }
    }

    private fun sectionPriority(label: String): Int = when (label) {
        "schedule" -> 2
        "stuschedule" -> 1
        else -> 0
    }

    private fun parseTable(html: String): List<JwCourse>? {
        val doc = Jsoup.parse(html)
        var dayStartCol = -1
        for (tr in doc.select("tr")) {
            val cells = tableCells(tr)
            val firstDayCol = cells.withIndex().firstOrNull { dayOfWeek(it.value.text()) > 0 }
            if (cells.size - (firstDayCol?.index ?: cells.size) >= 5 && firstDayCol != null) {
                dayStartCol = firstDayCol.index
                break
            }
        }
        if (dayStartCol < 0) return null

        val infos = mutableListOf<BlockInfo>()
        for (tr in doc.select("tr")) {
            val cells = tableCells(tr)
            if (cells.isEmpty()) continue
            val node = PERIOD_LABEL_RE.find(cells.first().text())
                ?.groupValues?.get(1)?.toIntOrNull() ?: continue
            for (col in dayStartCol until minOf(dayStartCol + 7, cells.size)) {
                val day = col - dayStartCol + 1
                for (block in cellBlocks(cells[col])) {
                    val name = courseNameOf(block)
                    if (name.isBlank()) continue
                    for ((weeksText, teacher) in partsOf(block)) {
                        infos += BlockInfo(
                            name = name,
                            day = day,
                            node = node,
                            weeksText = weeksText,
                            teacher = teacher,
                            room = roomOf(block),
                        )
                    }
                }
            }
        }

        val courses = mutableListOf<JwCourse>()
        val groups = linkedMapOf<String, MutableList<BlockInfo>>()
        for (b in infos) {
            groups.getOrPut("${b.name}|${b.weeksText}|${b.room}|${b.day}") { mutableListOf() } += b
        }
        for (members in groups.values) {
            val first = members.first()
            val runs = parseWeekRuns(first.weeksText)
            if (runs.isEmpty()) continue
            val segments = mutableListOf<Pair<Int, Int>>()
            for (n in members.map { it.node }.distinct().sorted()) {
                val last = segments.lastOrNull()
                if (last != null && n == last.second + 1) segments[segments.lastIndex] = last.first to n
                else segments += n to n
            }
            for (seg in segments) {
                for (run in runs) {
                    courses += JwCourse(
                        name = first.name,
                        room = first.room,
                        teacher = first.teacher,
                        day = first.day,
                        startNode = seg.first,
                        endNode = seg.second,
                        startWeek = run.startWeek,
                        endWeek = run.endWeek,
                        type = run.type,
                    )
                }
            }
        }
        return courses
    }

    private fun tableCells(tr: Element): List<Element> =
        tr.children().filter { it.tagName() == "th" || it.tagName() == "td" }

    private fun cellBlocks(cell: Element): List<Element> =
        cell.select("> div").filter { it.text().isNotBlank() }.ifEmpty { listOf(cell) }

    private fun courseNameOf(block: Element): String {
        val span = block.select("span")
            .firstOrNull { !it.hasClass("text-muted") && it.text().isNotBlank() }
        if (span != null) return span.text().trim()
        val text = block.text().trim()
        val bracket = text.indexOf(']')
        if (bracket in 0 until text.lastIndex) return text.substring(bracket + 1).trim()
        return text
    }

    private fun partsOf(block: Element): List<Pair<String, String>> {
        val title = block.attr("title")
        if (title.contains("周")) {
            return listOf(title to teacherOf(block))
        }
        val parts = mutableListOf<Pair<String, String>>()
        for (d in block.children()) {
            if (d.tagName() != "div") continue
            val t = d.text()
            if (t.contains("周")) {
                val teacher = d.select("i").map { it.text().trim() }.filter { it.isNotBlank() }
                    .distinct().joinToString(",")
                parts += t to teacher
            }
        }
        return parts.distinctBy { it.first }
    }

    private fun teacherOf(block: Element): String =
        block.select("i").map { it.text().trim() }.filter { it.isNotBlank() }
            .distinct().joinToString(",")

    private fun roomOf(block: Element): String =
        block.select("span.text-muted").map { it.text().trim() }
            .firstOrNull { it.isNotBlank() }.orEmpty()
}
