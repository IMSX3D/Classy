package com.imsx3d.classy.data.parser

import com.imsx3d.classy.data.entity.CourseEntity
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

internal object SleepyNativeParser {

    fun parse(trimmed: String, defaultTableId: Long, defaultColor: String): ScheduleParser.ParseResult {
        val lines = trimmed.lineSequence().map { it.trimEnd('\r') }.toList()
        val dropped = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        var tSeen = false
        var tableName = ""
        var startDateStr = ""
        var maxWeekRaw: Int? = null
        var nodesPerDayRaw: Int? = null
        var declaredCount: Int? = null
        var bodyStart = 0
        var foundMagic = false

        for ((idx, raw) in lines.withIndex()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (!foundMagic) {
                if (SleepyNativeFormat.detectVersion(line) in 1..Int.MAX_VALUE && idx < 32) {
                }
                if (isMagicLine(line)) { foundMagic = true; bodyStart = idx + 1 }
                continue
            }
            if (!tSeen && line.uppercase().startsWith("T") && !line.uppercase().startsWith("ND")) {
                tSeen = true
                val cols = splitCols(line, 1, dropped, warnings)
                if (cols != null) {
                    tableName = unescapeCol(cols.getOrNull(0)) ?: ""
                    startDateStr = cols.getOrNull(1)?.trim() ?: ""
                    maxWeekRaw = cols.getOrNull(2)?.trim()?.toIntOrNull()
                    nodesPerDayRaw = cols.getOrNull(3)?.trim()?.toIntOrNull()
                    for (kv in cols.drop(4)) {
                        val eq = kv.indexOf('=')
                        if (eq > 0) {
                            val k = kv.substring(0, eq).trim()
                            val v = kv.substring(eq + 1).trim()
                            if (k == "n") declaredCount = v.toIntOrNull()
                        }
                    }
                }
            }
        }
        if (!foundMagic) throw IllegalArgumentException("内部错误: sleepy-v1 解析器被无 magic 文本调用")

        val startDate: String = when {
            startDateStr.isEmpty() -> todayMonday()
            else -> SleepyNativeFormat.parseDate(startDateStr) ?: run {
                warnings.add("开始日期「$startDateStr」无法解析，已使用今天")
                todayMonday()
            }
        }
        val maxWeekClamped = clampField(maxWeekRaw, 20, 1, 60, "总周数", warnings)
        val declaredNodes = clampField(nodesPerDayRaw, null, 1, 30, "每天节数", warnings)

        val courses = mutableListOf<CourseEntity>()
        val nodeTimes = sortedMapOf<Int, Pair<LocalTime, LocalTime>>()
        val ndApplied = mutableSetOf<Int>()
        var ndSeen = false
        var pdSeen = false
        val periodHeaders = mutableListOf<PeriodHeaderInfo>()
        val periodNodeTimes = sortedMapOf<Int, Pair<LocalTime, LocalTime>>()
        val seenExactLines = mutableSetOf<String>()
        var seenCourseLines = false
        var secondTableHeader = false
        var chkExpected: String? = null
        var chkLine: String? = null

        for (raw in lines.drop(bodyStart)) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#")) {
                if (isMagicLine(line)) {
                    dropped.add(shorten(line))
                    secondTableHeader = true
                    continue
                }
                continue
            }
            if (isMagicLine(line)) {
                dropped.add(shorten(line))
                secondTableHeader = true
                continue
            }
            if (seenExactLines.contains(line)) { dropped.add(shorten(line)); continue }
            val prefix = line.substring(0, 1).uppercase()

            when (prefix) {
                "T" -> {
                    if (tSeen) continue
                    dropped.add(shorten(line))
                }
                "Z" -> {
                    chkLine = line
                }
                "N" -> {
                    if (line.length >= 2 && (line[1] == 'd' || line[1] == 'D')) {
                        ndSeen = true
                    } else {
                        seenExactLines.add(line)
                        parseNodeLine(line, nodeTimes, dropped)
                    }
                }
                "P" -> {
                    if (line.length >= 2 && (line[1] == 'd' || line[1] == 'D')) {
                        pdSeen = true
                    } else if (line.length >= 3 && (line[1] == 'n' || line[1] == 'N') && line[2] !in "|\\") {
                        parsePeriodNodeLine(line.substring(2), periodNodeTimes, dropped)
                    } else if (line.contains('|')) {
                        parsePeriodHeader(line, periodHeaders, dropped, warnings)
                    } else {
                        dropped.add(shorten(line))
                    }
                }
                "C" -> {
                    seenCourseLines = true
                    seenExactLines.add(line)
                    parseCourseLine(
                        line, defaultTableId, defaultColor, tableName, courses, dropped
                    )
                }
                else -> {
                    dropped.add(shorten(line))
                }
            }
        }

        if (ndSeen) {
            for (i in SleepyNativeFormat.ND_PRESET.indices) {
                val node = i + 1
                if (!nodeTimes.containsKey(node) && node !in ndApplied) {
                    nodeTimes[node] = SleepyNativeFormat.ND_PRESET[i]
                }
            }
        }

        if (pdSeen && periodHeaders.isNotEmpty()) {
            for (i in SleepyNativeFormat.ND_PRESET.indices) {
                val node = i + 1
                if (!periodNodeTimes.containsKey(node)) {
                    periodNodeTimes[node] = SleepyNativeFormat.ND_PRESET[i]
                }
            }
        }
        val periodTable: ScheduleParser.ParsedPeriodTable? = periodHeaders.firstOrNull()?.let { h ->
            if (periodNodeTimes.isEmpty()) null else ScheduleParser.ParsedPeriodTable(
                sourceId = h.sourceId,
                name = h.name,
                nodesPerDay = h.nodesPerDay,
                timeJson = periodNodeTimes.entries.joinToString(",", "[", "]") { (node, se) ->
                    """{"node":$node,"start":"${SleepyNativeFormat.fmtTime(se.first)}","end":"${SleepyNativeFormat.fmtTime(se.second)}"}"""
                }
            )
        }

        if (chkLine != null) {
            val m = Regex("""chk=([a-z0-9]+):([0-9a-fA-F]{8})""").find(chkLine!!)
            if (m != null) {
                val algo = m.groupValues[1]
                if (algo == "crc32") {
                    val zIdx = lines.indexOfFirst { it.trim() == chkLine }
                    if (zIdx > bodyStart - 1) {
                        val bodyToChk = lines.subList(0, zIdx).joinToString("\n")
                        val actual = SleepyNativeFormat.crc32(bodyToChk.toByteArray(Charsets.UTF_8))
                        if (!actual.equals(m.groupValues[2], ignoreCase = true)) {
                            warnings.add("完整性校验不符，文件可能被截断或修改")
                        }
                    }
                } else {
                    warnings.add("未知校验算法 $algo，已跳过校验")
                }
                chkExpected = m.groupValues[2]
            }
        }

        if (declaredCount != null && declaredCount != courses.size) {
            warnings.add("课程行计数 n=$declaredCount 与实际 ${courses.size} 不符，文件可能被截断")
        }
        if (secondTableHeader) {
            warnings.add("检测到第 2 张表头，其课程已并入当前表")
        }

        val courseReach = courses.maxOfOrNull { it.startNode + it.step - 1 } ?: 0
        var nodesPerDay = declaredNodes ?: maxOf(12, nodeTimes.keys.maxOrNull() ?: 0)
        if (declaredNodes == null && nodeTimes.isEmpty() && courses.isNotEmpty()) {
            nodesPerDay = maxOf(12, courseReach)
        }
        if (courseReach > nodesPerDay) {
            nodesPerDay = courseReach
            warnings.add("课程到达第 $courseReach 节，超过声明的每天节数，已自动扩展")
        }

        val timeJson = if (nodeTimes.isEmpty()) "" else {
            nodeTimes.entries.joinToString(",", "[", "]") { (node, se) ->
                """{"node":$node,"start":"${SleepyNativeFormat.fmtTime(se.first)}","end":"${SleepyNativeFormat.fmtTime(se.second)}"}"""
            }
        }

        assignFinalGroupIds(courses, tableName)

        if (seenCourseLines && courses.isEmpty()) {
            throw IllegalArgumentException(
                "未能解析任何课程（${dropped.size} 行没进去）：${dropped.take(3).joinToString(" / ")}"
            )
        }

        return ScheduleParser.ParseResult(
            tableName = tableName.ifBlank { "" },
            startDate = startDate,
            courses = courses,
            timeJson = timeJson,
            nodesPerDay = nodesPerDay,
            droppedLines = dropped,
            warnings = warnings,
            maxWeek = maxWeekClamped ?: 20,
            groupIdsAuthoritative = true,
            periodTable = periodTable
        )
    }

    private fun isMagicLine(line: String): Boolean =
        SleepyNativeFormat.detectVersion(line) >= 1

    private fun splitCols(line: String, prefixLen: Int, dropped: MutableList<String>, warnings: MutableList<String>): List<String>? {
        val body = line.substring(prefixLen)
        val cols = splitRespectingEscape(body)
        return cols
    }

    private fun splitRespectingEscape(body: String): List<String> {
        val cols = mutableListOf<String>()
        val sb = StringBuilder()
        var i = 0
        while (i < body.length) {
            val c = body[i]
            when {
                c == '\\' && i + 1 < body.length -> { sb.append(c).append(body[i + 1]); i += 2 }
                c == '|' -> { cols.add(sb.toString()); sb.clear(); i++ }
                else -> { sb.append(c); i++ }
            }
        }
        cols.add(sb.toString())
        return cols
    }

    private fun unescapeCol(col: String?): String? = col?.let { SleepyNativeFormat.unescape(it.trim()) }

    private fun todayMonday(): String =
        LocalDate.now().with(java.time.DayOfWeek.MONDAY).toString()

    private fun clampField(raw: Int?, default: Int?, lo: Int, hi: Int, label: String, warnings: MutableList<String>): Int? {
        if (raw == null) return default
        if (raw < lo) { warnings.add("${label} $raw 低于下限，已调整为 $lo"); return lo }
        if (raw > hi) { warnings.add("${label} $raw 超过上限，已调整为 $hi"); return hi }
        return raw
    }


    private fun parseNodeLine(
        line: String,
        nodeTimes: MutableMap<Int, Pair<LocalTime, LocalTime>>,
        dropped: MutableList<String>
    ) {
        val body = line.substring(1)
        val cols = splitRespectingEscape(body)
        val nodeNo = cols.getOrNull(0)?.trim()?.toIntOrNull()
        val start = cols.getOrNull(1)?.let { SleepyNativeFormat.parseClock(it) }
        val end = cols.getOrNull(2)?.let { SleepyNativeFormat.parseClock(it) }
        val ok = nodeNo != null && nodeNo > 0 && start != null && end != null && start.isBefore(end)
        if (!ok) {
            dropped.add(shorten(line))
            return
        }
        if (nodeTimes.containsKey(nodeNo)) {
            dropped.add(shorten(line))
            return
        }
        nodeTimes[nodeNo!!] = start!! to end!!
    }


    private data class PeriodHeaderInfo(
        val name: String,
        val sourceId: Long,
        val nodesPerDay: Int
    )

    private fun parsePeriodHeader(
        line: String,
        into: MutableList<PeriodHeaderInfo>,
        dropped: MutableList<String>,
        warnings: MutableList<String>
    ) {
        if (into.isNotEmpty()) { dropped.add(shorten(line)); return }
        val body = line.substring(1)
        val cols = splitRespectingEscape(body)
        val name = SleepyNativeFormat.unescape(cols.getOrNull(0)?.trim() ?: "")
        val id = cols.getOrNull(1)?.trim()?.toLongOrNull()
        val npd = cols.getOrNull(2)?.trim()?.toIntOrNull()
        if (name.isEmpty() || id == null || id < 1) {
            dropped.add(shorten(line))
            warnings.add("时间节次表区块无法解析，已退回课程表内作息")
            return
        }
        into.add(PeriodHeaderInfo(name, id, npd ?: 12))
    }

    private fun parsePeriodNodeLine(
        body: String,
        nodeTimes: MutableMap<Int, Pair<LocalTime, LocalTime>>,
        dropped: MutableList<String>
    ) {
        val cols = splitRespectingEscape(body)
        val nodeNo = cols.getOrNull(0)?.trim()?.toIntOrNull()
        val start = cols.getOrNull(1)?.let { SleepyNativeFormat.parseClock(it) }
        val end = cols.getOrNull(2)?.let { SleepyNativeFormat.parseClock(it) }
        val ok = nodeNo != null && nodeNo > 0 && start != null && end != null && start.isBefore(end)
        if (!ok) {
            dropped.add(shorten("Pn$body"))
            return
        }
        if (nodeTimes.containsKey(nodeNo)) {
            dropped.add(shorten("Pn$body"))
            return
        }
        nodeTimes[nodeNo!!] = start!! to end!!
    }


    private fun parseCourseLine(
        line: String,
        defaultTableId: Long,
        defaultColor: String,
        tableName: String,
        courses: MutableList<CourseEntity>,
        dropped: MutableList<String>
    ) {
        var cols = splitRespectingEscape(line.substring(1))
        if (cols.size < 10 && cols.none { it.contains('|') }) {
            val alt = splitRespectingEscape(line.substring(1).replace('｜', '|'))
            if (alt.size == 10 || alt.size == 11) cols = alt
        }

        fun col(i: Int): String = cols.getOrNull(i)?.trim() ?: ""
        fun text(i: Int): String = SleepyNativeFormat.unescape(col(i))

        val name = text(0)
        if (name.isEmpty()) { dropped.add(shorten(line)); return }
        if (name.contains('�')) { dropped.add(shorten(line)); return }

        val dayRaw = col(1)
        val dayParsed = SleepyNativeFormat.parseDay(dayRaw)
        val day = when {
            dayRaw.isEmpty() -> 1
            dayParsed == null -> { dropped.add(shorten(line)); return }
            dayParsed < 1 || dayParsed > 7 -> dayParsed.coerceIn(1, 7).also { markClamped(line, dropped) }
            else -> dayParsed
        }

        val spanRaw = col(2)
        val span = when {
            spanRaw.isEmpty() -> 1 to 1
            else -> SleepyNativeFormat.parseNodeSpan(spanRaw) ?: run { dropped.add(shorten(line)); return }
        }
        var (nodeStart, nodeEnd) = span
        if (nodeEnd < nodeStart) { val t = nodeStart; nodeStart = nodeEnd; nodeEnd = t; markClamped(line, dropped) }
        if (nodeStart < 1) { nodeStart = 1; markClamped(line, dropped) }
        val step = nodeEnd - nodeStart + 1

        val weekRaw = col(3)
        val weekParsed = when {
            weekRaw.isEmpty() -> SleepyNativeFormat.WeekSpec(1, 16, 3)
            else -> SleepyNativeFormat.parseWeekSpec(weekRaw) ?: run { dropped.add(shorten(line)); return }
        }
        var (wStart, wEnd) = weekParsed.start to weekParsed.end
        if (wEnd < wStart) { val t = wStart; wStart = wEnd; wEnd = t; markClamped(line, dropped) }
        if (wStart < 1) { wStart = 1; markClamped(line, dropped) }
        if (wEnd > 300) { wEnd = 300; markClamped(line, dropped) }

        val teacher = text(4)
        val room = text(5)

        val colorRaw = col(6)
        val color = when {
            colorRaw.isEmpty() || colorRaw == "0" -> defaultColor.ifBlank { SleepyNativeFormat.AUTO_COLOR }
            else -> SleepyNativeFormat.colorFromToken(colorRaw).let {
                if (colorRaw.toIntOrNull() != null && colorRaw.toIntOrNull()!! > 9) markClamped(line, dropped)
                it
            }
        }

        val note = text(7)

        val timeRaw = col(8)
        var ownTime = false
        var startTime = ""
        var endTime = ""
        if (timeRaw.isNotEmpty()) {
            val parts = timeRaw.split('-', '～', '~')
            if (parts.size == 2) {
                val st = SleepyNativeFormat.parseClock(parts[0])
                val et = SleepyNativeFormat.parseClock(parts[1])
                if (st != null && et != null && st.isBefore(et)) {
                    ownTime = true
                    startTime = SleepyNativeFormat.fmtTime(st)
                    endTime = SleepyNativeFormat.fmtTime(et)
                } else {
                    markClamped(line, dropped)
                }
            } else {
                markClamped(line, dropped)
            }
        }

        val token = text(9)

        val alias = if (cols.size >= 11) text(10) else ""

        courses.add(
            CourseEntity(
                id = 0,
                groupId = "",
                tableId = defaultTableId,
                courseName = name,
                alias = alias,
                teacher = teacher,
                room = room,
                note = note,
                day = day,
                startNode = nodeStart,
                step = step,
                startWeek = wStart,
                endWeek = wEnd,
                type = weekParsed.type,
                color = color,
                colorRenderVersion = text(11).ifBlank { "legacy" },
                colorMode = text(12).toIntOrNull() ?: 0,
                ownTime = ownTime,
                startTime = startTime,
                endTime = endTime
            )
        )
        tokenByIndex[courses.size - 1] = token
    }

    private val tokenByIndex = mutableMapOf<Int, String>()

    private fun markClamped(line: String, dropped: MutableList<String>) {
        dropped.add(shorten(line))
    }

    private fun shorten(line: String): String = line.take(40)

    private fun assignFinalGroupIds(courses: MutableList<CourseEntity>, tableName: String) {
        val tokenGroups = mutableMapOf<String, String>()
        val nameGroups = mutableMapOf<String, String>()
        val size = courses.size
        for (idx in 0 until size) {
            val c = courses[idx]
            val token = tokenByIndex[idx] ?: ""
            val gid = if (token.isNotEmpty()) {
                tokenGroups.getOrPut(token) {
                    UUID.nameUUIDFromBytes((tableName + "|" + token).toByteArray()).toString()
                }
            } else {
                val key = c.courseName.trim().replace(Regex("\\s+"), " ").lowercase()
                nameGroups.getOrPut(key) {
                    UUID.nameUUIDFromBytes((tableName + "|" + key).toByteArray()).toString()
                }
            }
            courses[idx] = c.copy(groupId = gid)
        }
        tokenByIndex.clear()
    }
}

private class MetadataToken(val token: String)
