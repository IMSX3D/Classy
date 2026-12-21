package com.imsx3d.classy.data.parser

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.TimeTableUtils
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.LocalTime
import java.util.TreeMap

object ScheduleParser {

    internal enum class UnsupportedFormat {
        NewerClassyVersion,
        ExcelFrameset
    }

    internal class UnsupportedFormatException(val format: UnsupportedFormat) :
        IllegalArgumentException(format.name)

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }


    private val timeTableRegex = Regex(
        """^\s*(?:时间表|节次|第)?\s*(\d{1,2})(?:\s*[-–]\s*(\d{1,2}))?\s*节?\s*[\s:：]*\s*(\d{1,2}):(\d{2})\s*[-–~～至\s]+\s*(\d{1,2}):(\d{2})\s*$"""
    )

    private fun timeMarkerRegex(kind: String): Regex {
        val k = kind.lowercase()
        return Regex("(?i)[<{(]{2,4}\\s*SLEEPY\\s*[-_ ]?\\s*TIME\\s*[-_ ]?\\s*$k\\s*[>})]{2,4}")
    }

    private fun extractTimeBlock(text: String): Pair<String, String> {
        val beginM = timeMarkerRegex("begin").find(text) ?: return text to ""
        val afterBegin = text.substring(beginM.range.last + 1)
        val endM = timeMarkerRegex("end").find(afterBegin)
        if (endM != null) {
            val block = afterBegin.substring(0, endM.range.first)
            val rest = afterBegin.substring(endM.range.last + 1)
            return rest to block
        }
        val lines = afterBegin.lines()
        var i = 0
        while (i < lines.size) {
            val l = lines[i]
            if (l.isBlank() || timeTableRegex.matches(l.trim())) i++ else break
        }
        return lines.drop(i).joinToString("\n") to lines.take(i).filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun parseTimeRange(s: String): Pair<LocalTime, LocalTime>? {
        val m = Regex("""(\d{1,2}):(\d{2})\s*[-–~～至\s]+\s*(\d{1,2}):(\d{2})""").find(s) ?: return null
        val st = runCatching { LocalTime.of(m.groupValues[1].toInt(), m.groupValues[2].toInt()) }.getOrNull() ?: return null
        val et = runCatching { LocalTime.of(m.groupValues[3].toInt(), m.groupValues[4].toInt()) }.getOrNull() ?: return null
        return if (st.isBefore(et)) st to et else null
    }

    fun parse(text: String, defaultTableId: Long, defaultColor: String = "#FF6750A4"): Result<ParseResult> {
        val raw = text.trim()
        if (raw.isEmpty()) {
            com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.IMPORT,
                com.imsx3d.classy.diagnostics.DiagnosticField.STEP to "parse",
                com.imsx3d.classy.diagnostics.DiagnosticField.FORMAT to "empty",
                com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to "failure")
            return Result.failure(IllegalArgumentException("空内容"))
        }
        val trimmed = extractMarkedBody(normalizeFullWidth(raw))

        val body = if (!trimmed.startsWith("{") && trimmed.contains("{")) {
            trimmed.substring(trimmed.indexOf("{"))
        } else trimmed

        var format = "text"
        return runCatching {
            when {
                SleepyNativeFormat.detectVersion(trimmed) > 1 ->
                    run { format="native"; throw UnsupportedFormatException(UnsupportedFormat.NewerClassyVersion) }
                SleepyNativeFormat.detectVersion(trimmed) == 1 ->
                    run { format="native"; SleepyNativeParser.parse(trimmed, defaultTableId, defaultColor) }
                isExcelFrameset(trimmed) -> run { format="html"; throw UnsupportedFormatException(UnsupportedFormat.ExcelFrameset) }
                body.contains("\"courseDetailJson\"") -> run { format="wakeup_share"; parseWakeUpShareText(body, defaultTableId) }
                body.startsWith("{") && (body.contains("\"courses\"") || body.contains("\"tableInfo\"")) -> run { format="json"; parseWakeUpJson(body, defaultTableId, defaultColor) }
                body.startsWith("BEGIN:VCALENDAR") || body.startsWith("BEGIN:VEVENT") -> run { format="ics"; parseIcs(body, defaultTableId, defaultColor) }
                startsWithAnyTag(trimmed, "html", "body", "table", "div", "section", "article") -> run { format="html"; parseHtml(trimmed, defaultTableId, defaultColor) }
                isLikelyCsv(trimmed) -> run { format="csv"; parseCsv(trimmed, defaultTableId, defaultColor) }
                else -> parseSimpleText(trimmed, defaultTableId, defaultColor)
            }
        }.also { outcome ->
            com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.IMPORT,
                com.imsx3d.classy.diagnostics.DiagnosticField.STEP to "parse",
                com.imsx3d.classy.diagnostics.DiagnosticField.FORMAT to format,
                com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to if(outcome.isSuccess) "success" else "failure",
                com.imsx3d.classy.diagnostics.DiagnosticField.COUNT to (outcome.getOrNull()?.courses?.size ?: 0),
                com.imsx3d.classy.diagnostics.DiagnosticField.FAILED_COUNT to (outcome.getOrNull()?.droppedLines?.size ?: 0))
        }
    }

    private fun startsWithAnyTag(s: String, vararg tags: String): Boolean {
        val t = s.trim().lowercase()
        if (t.startsWith("<!doctype") || t.startsWith("<?xml")) return true
        return tags.any { tag -> t.startsWith("<$tag") }
    }

    fun isExcelFrameset(html: String): Boolean {
        val lower = html.lowercase()
        if (!lower.contains("<frameset")) return false
        return lower.contains("excel workbook frameset") ||
            Regex("""\.files/sheet\d+\.html""").containsMatchIn(lower)
    }

    fun excelSheetRef(html: String): String {
        val shLink = Regex("""(?i)<link[^>]*id\s*=\s*"?shLink"?[^>]*>""").find(html) ?: Regex("""(?i)<frame[^>]*src\s*=\s*"?([^">]*)"?"?[^>]*>""").find(html)
        val m = shLink?.value?.let { Regex("""(?i)href\s*=\s*"?([^">\s]+)"?""").find(it) }
            ?: shLink?.value?.let { Regex("""(?i)src\s*=\s*"?([^">\s]+)"?""").find(it) }
        return m?.groupValues?.get(1)?.trim().orEmpty()
    }

    private fun extractMarkedBody(text: String): String {
        // 匹配 <<< / {{ / (( 等 2-4 个任意括号 + CLASSY/SLEEPY[- ]?(BEGIN|END) + 对应右括号, 大小写不敏感
        fun markerRegex(kind: String): Regex {
            val k = kind.lowercase()
            return Regex("(?i)[<{(]{2,4}\\s*(?:SLEEPY|CLASSY)\\s*[-_ ]?\\s*$k\\s*[>})]{2,4}")
        }
        val beginM = markerRegex("begin").find(text)
        val endM = markerRegex("end").find(text)
        return when {
            beginM != null && endM != null && endM.range.first > beginM.range.last ->
                text.substring(beginM.range.last + 1, endM.range.first)
            beginM != null -> text.substring(beginM.range.last + 1)
            endM != null -> text.substring(0, endM.range.first)
            else -> text
        }.trim()
    }

    private fun normalizeFullWidth(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            sb.append(
                when (c) {
                    in '０'..'９' -> ('0' + (c - '０'))
                    in 'ａ'..'ｚ' -> ('a' + (c - 'ａ'))
                    in 'Ａ'..'Ｚ' -> ('A' + (c - 'Ａ'))
                    '－', '—', '―', '﹣' -> '-'
                    '～', '～' -> '~'
                    '　' -> ' '
                    else -> c
                }
            )
        }
        return sb.toString()
    }

    private fun isLikelyCsv(s: String): Boolean {
        if (s.count { it == '\n' } < 1) return false
        val firstLine = s.lineSequence().firstOrNull()?.lowercase() ?: return false
        if (!firstLine.contains(',')) return false
        val hasCourse = firstLine.contains("课程") || firstLine.contains("course") || firstLine.contains("name")
        val hasTeacher = firstLine.contains("教师") || firstLine.contains("老师") || firstLine.contains("teacher")
        val hasDay = firstLine.contains("星期") || firstLine.contains("周几") || firstLine.contains("day") || firstLine.contains("周次")
        return hasCourse && (hasTeacher || hasDay)
    }

    private fun parseWakeUpShareText(text: String, defaultTableId: Long): ParseResult {
        val jsonStart = text.indexOf("{")
        if (jsonStart < 0) throw IllegalArgumentException("找不到 JSON")
        val jsonStr = text.substring(jsonStart)

        val root = json.parseToJsonElement(jsonStr).jsonObject
        val name = root["name"]?.jsonPrimitive?.content ?: "导入的课表"
        val startDate = root["startDate"]?.jsonPrimitive?.content
            ?: root["tableInfo"]?.jsonObject?.get("startDate")?.jsonPrimitive?.content
            ?: java.time.LocalDate.now().toString()

        val courseDetailJsonStr = root["courseDetailJson"]?.jsonPrimitive?.content
        val courses: List<CourseEntity> = if (courseDetailJsonStr != null) {
            val decoded = java.net.URLDecoder.decode(courseDetailJsonStr, "UTF-8")
            parseCourseJsonArray(decoded, defaultTableId)
        } else {
            val arr = root["courses"]?.jsonArray
                ?: root["tableInfo"]?.jsonObject?.get("courses")?.jsonArray
                ?: throw IllegalArgumentException("找不到 courses 字段")
            parseCourseJsonArrayRaw(arr, defaultTableId)
        }

        val harvested = harvestTimeFromTableInfo(root, name)

        return lossless(name, startDate, courses, harvested.timeJson, harvested.nodesPerDay, harvested.periodTable)
    }

    private fun lossless(
        tableName: String,
        startDate: String,
        courses: List<CourseEntity>,
        timeJson: String,
        declaredNodes: Int,
        periodTable: ParsedPeriodTable? = null
    ): ParseResult {
        val courseReach = courses.maxOfOrNull { it.startNode + it.step - 1 } ?: 0
        return ParseResult(
            tableName = tableName,
            startDate = startDate,
            courses = courses,
            timeJson = timeJson,
            nodesPerDay = maxOf(declaredNodes, courseReach),
            droppedLines = emptyList(),
            periodTable = periodTable
        )
    }

    private data class HarvestedTime(
        val timeJson: String,
        val nodesPerDay: Int,
        val periodTable: ParsedPeriodTable?
    )

    private fun harvestTimeFromTableInfo(root: kotlinx.serialization.json.JsonObject, tableName: String): HarvestedTime {
        val tableInfo = root["tableInfo"]?.jsonObject ?: return HarvestedTime("", 0, null)
        val declared = tableInfo["nodesPerDay"]?.jsonPrimitive?.intOrNull ?: 0
        tableInfo["time"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
            val nodes = TimeTableUtils.parseNodes(it)
            if (nodes.isNotEmpty()) {
                val nodesPerDay = maxOf(nodes.last().node, declared)
                return HarvestedTime(
                    it, nodesPerDay,
                    ParsedPeriodTable(sourceId = 0, name = tableName, nodesPerDay = nodesPerDay, timeJson = it)
                )
            }
        }
        val timeList = tableInfo["timeList"]?.jsonArray ?: return HarvestedTime("", declared, null)
        val nodeTimes = TreeMap<Int, Pair<LocalTime, LocalTime>>()
        for (el in timeList) {
            val o = el.jsonObject
            val node = o["node"]?.jsonPrimitive?.intOrZero() ?: continue
            val st = o["startTime"]?.jsonPrimitive?.content?.let { parseHmLenient(it) } ?: continue
            val et = o["endTime"]?.jsonPrimitive?.content?.let { parseHmLenient(it) } ?: continue
            if (node >= 1 && st.isBefore(et)) nodeTimes[node] = st to et
        }
        if (nodeTimes.isEmpty()) return HarvestedTime("", declared, null)
        val builtJson = buildTimeJson(nodeTimes)
        val nodesPerDay = maxOf(nodeTimes.lastKey(), declared)
        return HarvestedTime(
            builtJson, nodesPerDay,
            ParsedPeriodTable(sourceId = 0, name = tableName, nodesPerDay = nodesPerDay, timeJson = builtJson)
        )
    }

    private fun harvestTimeJsonFromTableInfo(root: kotlinx.serialization.json.JsonObject): Pair<String, Int> {
        val h = harvestTimeFromTableInfo(root, "")
        return h.timeJson to h.nodesPerDay
    }

    private fun parseHmLenient(s: String): LocalTime? {
        val m = Regex("""(\d{1,2}):?(\d{2})""").find(s.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val mi = m.groupValues[2].toIntOrNull() ?: return null
        return if (h in 0..23 && mi in 0..59) LocalTime.of(h, mi) else null
    }

    private fun parseWakeUpJson(text: String, defaultTableId: Long, defaultColor: String): ParseResult {
        val root = json.parseToJsonElement(text).jsonObject
        val name = root["name"]?.jsonPrimitive?.content ?: "导入的课表"
        val startDate = root["startDate"]?.jsonPrimitive?.content
            ?: java.time.LocalDate.now().toString()
        val arr = root["courses"]?.jsonArray
            ?: if (root["tableInfo"]?.jsonObject?.get("timeList")?.jsonArray?.isNotEmpty() == true) {
                emptyList()
            } else {
                throw IllegalArgumentException("找不到 courses 数组")
            }

        val courses = arr.map { el ->
            val obj = el.jsonObject
            CourseEntity(
                id = 0,
                groupId = "",
                tableId = defaultTableId,
                courseName = obj["name"]?.jsonPrimitive?.content
                    ?: obj["courseName"]?.jsonPrimitive?.content
                    ?: "未命名",
                teacher = obj["teacher"]?.jsonPrimitive?.content ?: "",
                room = obj["position"]?.jsonPrimitive?.content
                    ?: obj["room"]?.jsonPrimitive?.content
                    ?: "",
                note = obj["note"]?.jsonPrimitive?.content ?: "",
                day = obj["day"]?.jsonPrimitive?.intOrZero() ?: 1,
                startNode = obj["startNode"]?.jsonPrimitive?.intOrZero() ?: 1,
                step = obj["step"]?.jsonPrimitive?.intOrZero() ?: 1,
                startWeek = obj["startWeek"]?.jsonPrimitive?.intOrZero() ?: 1,
                endWeek = obj["endWeek"]?.jsonPrimitive?.intOrZero() ?: 16,
                type = obj["type"]?.jsonPrimitive?.intOrZero() ?: 0,
                color = obj["color"]?.jsonPrimitive?.content ?: defaultColor,
                colorMode = obj["colorMode"]?.jsonPrimitive?.intOrZero() ?: 0,
                colorRenderVersion = obj["colorRenderVersion"]?.jsonPrimitive?.content ?: "legacy"
            )
        }

        val harvested = harvestTimeFromTableInfo(root, name)
        return lossless(name, startDate, courses, harvested.timeJson, harvested.nodesPerDay, harvested.periodTable)
    }

    private fun parseCourseJsonArray(jsonStr: String, tableId: Long): List<CourseEntity> {
        val arr = json.parseToJsonElement(jsonStr).jsonArray
        return parseCourseJsonArrayRaw(arr, tableId)
    }

    private fun parseCourseJsonArrayRaw(arr: kotlinx.serialization.json.JsonArray, tableId: Long): List<CourseEntity> {
        return arr.map { el ->
            val obj = el.jsonObject
            CourseEntity(
                id = 0,
                groupId = "",
                tableId = tableId,
                courseName = obj["name"]?.jsonPrimitive?.content
                    ?: obj["courseName"]?.jsonPrimitive?.content
                    ?: "未命名",
                teacher = obj["teacher"]?.jsonPrimitive?.content ?: "",
                room = obj["position"]?.jsonPrimitive?.content ?: "",
                note = "",
                day = obj["day"]?.jsonPrimitive?.intOrZero() ?: 1,
                startNode = obj["startNode"]?.jsonPrimitive?.intOrZero() ?: 1,
                step = obj["step"]?.jsonPrimitive?.intOrZero() ?: 1,
                startWeek = obj["startWeek"]?.jsonPrimitive?.intOrZero() ?: 1,
                endWeek = obj["endWeek"]?.jsonPrimitive?.intOrZero() ?: 16,
                type = obj["type"]?.jsonPrimitive?.intOrZero() ?: 0,
                color = obj["color"]?.jsonPrimitive?.content ?: "#FF6750A4",
                colorMode = obj["colorMode"]?.jsonPrimitive?.intOrZero() ?: 0,
                colorRenderVersion = obj["colorRenderVersion"]?.jsonPrimitive?.content ?: "legacy"
            )
        }
    }

    private fun parseIcs(text: String, defaultTableId: Long, defaultColor: String): ParseResult {
        data class Event(
            val name: String, val day: Int, val startNode: Int, val step: Int,
            val teacher: String, val room: String,
            val firstDate: java.time.LocalDate, val lastDate: java.time.LocalDate, val interval: Int
        )

        val events = mutableListOf<Event>()
        val isNeuIcs = Regex("(?im)^PRODID:.*NEU_Wisedu2Wakeup").containsMatchIn(text)
        val neuBlocks = if (isNeuIcs) analyzeNeuBlocks(text) else emptyList()
        val nodeTimes = TreeMap<Int, Pair<LocalTime, LocalTime>>()
        for (raw in text.split("BEGIN:VEVENT").drop(1)) {
            val end = raw.indexOf("END:VEVENT")
            val block = if (end > 0) raw.substring(0, end) else raw

            val summary = extractIcsField(block, "SUMMARY") ?: continue
            val location = extractIcsField(block, "LOCATION") ?: ""
            val description = extractIcsField(block, "DESCRIPTION") ?: ""
            val descLines = description.split("\\n")

            val teacher = when {
                descLines.size >= 3 -> descLines[2].trim()
                description.startsWith("老师：") -> description.substringAfter("老师：").trim()
                description.startsWith("老师:") -> description.substringAfter("老师:").trim()
                else -> ""
            }
            val room = when {
                descLines.size >= 2 && descLines[1].isNotBlank() -> descLines[1].trim()
                location.isNotBlank() && teacher.isNotBlank() && location.endsWith(teacher) ->
                    location.removeSuffix(teacher).trim()
                else -> location
            }

            val day = extractIcsDayOfWeek(block) ?: continue
            val dtstart = extractIcsDate(block) ?: continue
            val explicitNode = extractIcsNode(description)
            val inferredNode = explicitNode
                ?: (if (isNeuIcs) neuSpanFor(neuBlocks, block)
                else extractIcsTime(block))
                ?: continue
            val (startNode, step) = inferredNode

            if (!isNeuIcs) harvestNodeTimes(block, startNode, step, nodeTimes)

            val rrule = extractIcsField(block, "RRULE") ?: ""
            val interval = if (rrule.contains("INTERVAL=2")) 2 else 1
            val untilDate = Regex("UNTIL=(\\d{8})").find(rrule)?.groupValues?.get(1)
                ?.let { parseIcsDate(it) } ?: dtstart
            val deltaDays = java.time.temporal.ChronoUnit.DAYS.between(dtstart, untilDate).toInt()
            val lastOccurrence = dtstart.plusDays((deltaDays - deltaDays % 7).toLong())

            events += Event(summary, day, startNode, step, teacher, room, dtstart, lastOccurrence, interval)
        }

        if (events.isEmpty()) {
            return ParseResult("导入的 ICS 课表", java.time.LocalDate.now().toString(), emptyList())
        }

        val anchor = events.minOf { it.firstDate }.with(java.time.DayOfWeek.MONDAY)

        fun weekOf(d: java.time.LocalDate): Int =
            (java.time.temporal.ChronoUnit.DAYS.between(anchor, d) / 7).toInt() + 1

        data class SlotKey(val name: String, val day: Int, val node: Int, val step: Int, val teacher: String)

        val groups = LinkedHashMap<SlotKey, MutableList<Triple<Int, Int, String>>>()
        val groupInterval = HashMap<SlotKey, Int>()
        for (e in events) {
            val key = SlotKey(e.name, e.day, e.startNode, e.step, e.teacher)
            groups.getOrPut(key) { mutableListOf() }.add(Triple(weekOf(e.firstDate), weekOf(e.lastDate), e.room))
            groupInterval[key] = e.interval
        }

        val courses = mutableListOf<CourseEntity>()
        for ((key, chunks) in groups) {
            val sorted = chunks.sortedWith(compareBy({ it.first }, { it.second }, { it.third }))
            val interval = groupInterval[key] ?: 1

            fun emit(startWeek: Int, endWeek: Int, type: Int, room: String) {
                courses += CourseEntity(
                    id = 0,
                    groupId = "",
                    tableId = defaultTableId,
                    courseName = key.name,
                    teacher = key.teacher,
                    room = room,
                    note = "",
                    day = key.day,
                    startNode = key.node,
                    step = key.step,
                    startWeek = startWeek,
                    endWeek = endWeek,
                    type = type,
                    color = defaultColor,
                    colorRenderVersion = "same-tone-v1"
                )
            }

            val spans = sorted.map { it.first to it.second }

            fun contiguous() = spans.zipWithNext().all { (a, b) -> b.first - a.second == 1 }
            fun allSingleSameParitySpaced2(): Boolean {
                if (spans.any { it.first != it.second }) return false
                val starts = spans.map { it.first }
                if (starts.map { it % 2 }.toSet().size != 1) return false
                return starts.zipWithNext().all { (a, b) -> b - a == 2 }
            }

            when {
                spans.size == 1 ->
                    emit(spans[0].first, spans[0].second, 0, sorted[0].third)
                contiguous() ->
                    emit(spans.first().first, spans.last().second, 0, sorted[0].third)
                interval == 2 || allSingleSameParitySpaced2() -> {
                    val startW = spans.first().first
                    emit(startW, spans.last().first, if (startW % 2 == 1) 1 else 2, sorted[0].third)
                }
                else -> {
                    var curRoom: String? = null
                    var curStart = 0; var curEnd = 0
                    for ((a, b, r) in sorted) {
                        if (r == curRoom && a <= curEnd + 1) {
                            curEnd = maxOf(curEnd, b)
                        } else {
                            if (curRoom != null) emit(curStart, curEnd, 0, curRoom)
                            curRoom = r; curStart = a; curEnd = b
                        }
                    }
                    if (curRoom != null) emit(curStart, curEnd, 0, curRoom)
                }
            }
        }

        val timeMap = if (isNeuIcs) buildNeuTimetable(neuBlocks) else nodeTimes
        return lossless(
            "导入的 ICS 课表",
            anchor.toString(),
            courses,
            buildTimeJson(timeMap),
            if (timeMap.isEmpty()) 0 else timeMap.lastKey()
        )
    }

    private fun harvestNodeTimes(
        block: String, startNode: Int, step: Int,
        out: TreeMap<Int, Pair<LocalTime, LocalTime>>
    ) {
        val dtstart = extractIcsField(block, "DTSTART") ?: return
        val dtend = extractIcsField(block, "DTEND") ?: return
        val start = runCatching { parseIcsTimeOfDay(dtstart.substringAfter("T").take(6)) }.getOrNull() ?: return
        val end = runCatching { parseIcsTimeOfDay(dtend.substringAfter("T").take(6)) }.getOrNull() ?: return
        if (!start.isBefore(end)) return

        val endNode = startNode + step - 1
        if (step <= 2) {
            for (n in startNode..endNode) {
                val s = if (n == startNode) start else null
                val e = if (n == endNode) end else null
                val prev = out[n]
                out[n] = (s ?: prev?.first ?: start) to (e ?: prev?.second ?: end)
            }
        } else {
            val prevFirst = out[startNode]
            val prevLast = out[endNode]
            out[startNode] = start to (prevFirst?.second ?: end)
            out[endNode] = (prevLast?.first ?: start) to end
        }
    }

    private fun buildTimeJson(nodeTimes: TreeMap<Int, Pair<LocalTime, LocalTime>>): String {
        if (nodeTimes.isEmpty()) return ""
        val sb = StringBuilder("[")
        for ((n, t) in nodeTimes) {
            if (sb.length > 1) sb.append(',')
            sb.append("""{"node":$n,"start":"${t.first}","end":"${t.second}"}""")
        }
        sb.append(']')
        return sb.toString()
    }

    private fun parseIcsDate(s: String): java.time.LocalDate? = try {
        java.time.LocalDate.of(s.substring(0, 4).toInt(), s.substring(4, 6).toInt(), s.substring(6, 8).toInt())
    } catch (_: Exception) { null }

    private fun extractIcsDate(block: String): java.time.LocalDate? {
        val dtstart = extractIcsField(block, "DTSTART") ?: return null
        return parseIcsDate(dtstart.substringBefore("T").take(8))
    }

    private fun extractIcsNode(description: String): Pair<Int, Int>? {
        val m = Regex("第\\s*(\\d+)\\s*[-–]\\s*(\\d+)\\s*节").find(description) ?: return null
        val a = m.groupValues[1].toInt()
        val b = m.groupValues[2].toInt()
        if (a < 1 || b < a) return null
        return a to (b - a + 1)
    }

    private fun extractIcsField(block: String, name: String): String? {
        val regex = Regex("(?m)^$name(?:;[^:]*)?:(.*(?:\\n .*)*)")
        return regex.find(block)?.groupValues?.get(1)
            ?.replace(Regex("\\n "), "")
            ?.trim()
    }

    private data class NeuBlock(
        val start: LocalTime,
        val end: LocalTime,
        val nodeCount: Int,
        val firstNode: Int
    ) {
        val lastNode: Int get() = firstNode + nodeCount - 1
    }

    private fun analyzeNeuBlocks(text: String): List<NeuBlock> {
        val shapes = text.split("BEGIN:VEVENT").drop(1).mapNotNull { raw ->
            val endIdx = raw.indexOf("END:VEVENT")
            val block = if (endIdx > 0) raw.substring(0, endIdx) else raw
            val start = extractIcsField(block, "DTSTART")?.substringAfter("T")?.take(6)
                ?.let { runCatching { parseIcsTimeOfDay(it) }.getOrNull() }
            val finish = extractIcsField(block, "DTEND")?.substringAfter("T")?.take(6)
                ?.let { runCatching { parseIcsTimeOfDay(it) }.getOrNull() }
            if (start == null || finish == null || !start.isBefore(finish)) null else start to finish
        }
        val startTimes = shapes.map { it.first }.distinct().sorted()
        var acc = 1
        return startTimes.mapIndexed { i, s ->
            val end = shapes.filter { it.first == s }.minOf { it.second }
            val nodeCount = Math.round(java.time.Duration.between(s, end).toMinutes() / 50.0)
                .toInt().coerceAtLeast(1)
            NeuBlock(s, end, nodeCount, acc).also { acc += nodeCount }
        }
    }

    private fun neuSpanFor(blocks: List<NeuBlock>, block: String): Pair<Int, Int>? {
        val dtstart = extractIcsField(block, "DTSTART") ?: return null
        val dtend = extractIcsField(block, "DTEND") ?: return null
        val start = runCatching {
            parseIcsTimeOfDay(dtstart.substringAfter("T").take(6))
        }.getOrNull() ?: return null
        val end = runCatching {
            parseIcsTimeOfDay(dtend.substringAfter("T").take(6))
        }.getOrNull() ?: return null
        val i = blocks.indexOfFirst { it.start == start }
        if (i < 0) return null
        val b = blocks[i]
        val j = blocks.indexOfFirst { it.end == end }
        if (j > i) return b.firstNode to (blocks[j].lastNode - b.firstNode + 1)
        val perNode = java.time.Duration.between(b.start, b.end).toMinutes().toDouble() / b.nodeCount
        val step = Math.round(java.time.Duration.between(start, end).toMinutes() / perNode)
            .toInt().coerceAtLeast(1)
        return b.firstNode to step
    }

    private fun buildNeuTimetable(blocks: List<NeuBlock>): TreeMap<Int, Pair<LocalTime, LocalTime>> {
        val out = TreeMap<Int, Pair<LocalTime, LocalTime>>()
        for (b in blocks) {
            val startSec = b.start.toSecondOfDay()
            val endSec = b.end.toSecondOfDay()
            val perNodeSec = (endSec - startSec).toDouble() / b.nodeCount
            for (k in 0 until b.nodeCount) {
                val s = LocalTime.ofSecondOfDay(Math.round(startSec + k * perNodeSec).toLong())
                    .truncatedTo(java.time.temporal.ChronoUnit.MINUTES)
                val e = LocalTime.ofSecondOfDay(Math.round(startSec + (k + 1) * perNodeSec).toLong())
                    .truncatedTo(java.time.temporal.ChronoUnit.MINUTES)
                out[b.firstNode + k] = s to e
            }
        }
        return out
    }

    private fun extractIcsTime(block: String): Pair<Int, Int>? {
        val dtstart = extractIcsField(block, "DTSTART") ?: return null
        val dtend = extractIcsField(block, "DTEND") ?: return null
        return try {
            val start = parseIcsTimeOfDay(dtstart.substringAfter("T").take(6))
            val end = parseIcsTimeOfDay(dtend.substringAfter("T").take(6))
            val startMin = start.hour * 60 + start.minute
            val endMin = end.hour * 60 + end.minute
            val duration = endMin - startMin
            val startNode = ((startMin - 480 + 10) / 50).toInt() + 1
            val step = Math.round(duration / 50.0).toInt().coerceAtLeast(1)
            Pair(startNode.coerceAtLeast(1), step)
        } catch (e: Exception) { null }
    }

    private fun parseIcsTimeOfDay(s: String): java.time.LocalTime =
        java.time.LocalTime.of(s.substring(0, 2).toInt(), s.substring(2, 4).toInt())

    private fun extractIcsDayOfWeek(block: String): Int? {
        val dtstart = extractIcsField(block, "DTSTART")
        if (dtstart != null) {
            val dateStr = dtstart.substringBefore("T").take(8)
            if (dateStr.length == 8) {
                try {
                    val date = java.time.LocalDate.of(
                        dateStr.substring(0, 4).toInt(),
                        dateStr.substring(4, 6).toInt(),
                        dateStr.substring(6, 8).toInt()
                    )
                    val dow = date.dayOfWeek.value
                    if (dow in 1..7) return dow
                } catch (_: Exception) {}
            }
        }
        val rrule = extractIcsField(block, "RRULE") ?: return null
        val match = Regex("BYDAY=([A-Z]{2})").find(rrule) ?: return null
        return when (match.groupValues[1]) {
            "MO" -> 1; "TU" -> 2; "WE" -> 3; "TH" -> 4
            "FR" -> 5; "SA" -> 6; "SU" -> 7
            else -> null
        }
    }

    private fun parseSimpleText(text: String, defaultTableId: Long, defaultColor: String): ParseResult {
        val courses = mutableListOf<CourseEntity>()
        val dropped = mutableListOf<String>()
        val nodeTimes = TreeMap<Int, Pair<LocalTime, LocalTime>>()

        val (courseText, timeBlock) = extractTimeBlock(text)
        val timeBlockDropped = mutableListOf<String>()
        for (tl in timeBlock.lines()) {
            if (tl.isBlank()) continue
            val tt = timeTableRegex.find(tl) ?: run { timeBlockDropped += tl.trim().take(40); continue }
            val startNode = tt.groupValues[1].toIntOrNull()
            val endNode = tt.groupValues[2].toIntOrNull() ?: startNode
            val st = runCatching { LocalTime.of(tt.groupValues[3].toInt(), tt.groupValues[4].toInt()) }.getOrNull()
            val et = runCatching { LocalTime.of(tt.groupValues[5].toInt(), tt.groupValues[6].toInt()) }.getOrNull()
            if (startNode != null && endNode != null && endNode >= startNode && st != null && et != null && st.isBefore(et)) {
                for (node in startNode..endNode) nodeTimes[node] = st to et
            } else {
                timeBlockDropped += tl.trim().take(40)
            }
        }

        val lines = courseText.lines().filter { it.isNotBlank() && !it.startsWith("#") }

        for (raw in lines) {
            val tt = timeTableRegex.find(raw)
            if (tt != null) {
                val startNode = tt.groupValues[1].toIntOrNull() ?: continue
                val endNode = tt.groupValues[2].toIntOrNull() ?: startNode
                val st = runCatching { LocalTime.of(tt.groupValues[3].toInt(), tt.groupValues[4].toInt()) }.getOrNull()
                val et = runCatching { LocalTime.of(tt.groupValues[5].toInt(), tt.groupValues[6].toInt()) }.getOrNull()
                if (endNode >= startNode && st != null && et != null && st.isBefore(et)) {
                    for (node in startNode..endNode) nodeTimes[node] = st to et
                }
                continue
            }
            var line = raw.trim()
            if (Regex("^\\|?[\\s|:-]+\\|?$").matches(line)) continue
            if (line.startsWith("|") || line.endsWith("|")) {
                line = line.trim('|').replace(Regex("\\s*\\|\\s*"), "\t")
            }
            line = line.replace("**", "").replace("`", "").trim()

            val parts = line
                .split(Regex("\\s+|，"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (parts.size < 6) {
                if (line.isNotEmpty()) dropped += line.take(40)
                continue
            }

            val name = parts[0]
            val teacher = parts[1]
            val room = parts[2]
            val day = (parts[3].trim().toIntOrNull() ?: parseDay(parts[3]))
                ?.coerceIn(1, 7) ?: run {
                dropped += line.take(40); continue
            }
            val (nodeStart, nodeEnd) = parseRange(parts[4])?.let { sortRange(it) } ?: run {
                dropped += line.take(40); continue
            }
            val step = (nodeEnd - nodeStart + 1).coerceAtLeast(1)
            val (startWeek, endWeek) = parseRange(parts[5])?.let { sortRange(it) } ?: run {
                dropped += line.take(40); continue
            }
            val type = parts.getOrNull(6)?.let { parseType(it) } ?: 3

            courses += CourseEntity(
                id = 0,
                groupId = "",
                tableId = defaultTableId,
                courseName = name,
                teacher = teacher,
                room = room,
                day = day,
                startNode = nodeStart,
                step = step,
                startWeek = startWeek,
                endWeek = endWeek,
                type = type,
                color = defaultColor,
                    colorRenderVersion = "same-tone-v1"
            )
        }

        if (courses.isEmpty()) throw IllegalArgumentException("未能解析任何课程")

        val result = lossless(
            "导入的课表",
            java.time.LocalDate.now().toString(),
            courses,
            buildTimeJson(TreeMap(nodeTimes)),
            if (nodeTimes.isEmpty()) 0 else nodeTimes.lastKey()
        )
        return result.copy(droppedLines = dropped + timeBlockDropped)
    }

    private fun sortRange(p: Pair<Int, Int>): Pair<Int, Int> =
        if (p.first <= p.second) p else p.second to p.first

    private fun parseRange(s: String): Pair<Int, Int>? {
        val parts = s.split('-', '~', '至')
        if (parts.size == 1) {
            val n = parts[0].trim().toIntOrNull() ?: return null
            return n to n
        }
        if (parts.size != 2) return null
        val start = parts[0].toIntOrNull() ?: return null
        val end = parts[1].toIntOrNull() ?: return null
        return start to end
    }

    private fun parseCsv(text: String, defaultTableId: Long, defaultColor: String): ParseResult {
        val rows = parseCsvRows(text)
        if (rows.size < 2) throw IllegalArgumentException("CSV 至少需要表头 + 1 行数据")

        val header = rows[0].map { it.trim().lowercase() }

        fun findCol(vararg keys: String): Int? {
            for (k in keys) {
                val idx = header.indexOfFirst { it.contains(k.lowercase()) }
                if (idx >= 0) return idx
            }
            return null
        }

        val nameIdx = findCol("课程名", "课程", "名称", "course", "name")
            ?: throw IllegalArgumentException("找不到课程名列")
        val teacherIdx = findCol("教师", "老师", "teacher")
        val roomIdx = findCol("教室", "位置", "地点", "room", "position")
        val timeStartIdx = findCol("开始时间", "上课时间", "start time", "starttime")
        val timeEndIdx = findCol("结束时间", "下课时间", "end time", "endtime")
        val dayIdx = findCol("星期", "周几", "day")
            ?: throw IllegalArgumentException("找不到星期列")
        val nodeStartIdx = findCol("开始节数", "开始节次", "起节", "节次起", "start node", "start period")
        val nodeEndIdx = findCol("结束节数", "结束节次", "止节", "节次止", "end node", "end period")
        val nodeIdx = if (nodeStartIdx == null && nodeEndIdx == null) {
            findCol("节次", "节点", "上课节次", "node", "period", "节", "class")
        } else null
        val weekIdx = findCol("周次", "周数", "weeks", "week")
            ?: throw IllegalArgumentException("找不到周次列")
        val typeIdx = findCol("类型", "type", "周类型")
        val noteIdx = findCol("备注", "note", "remark")

        if (nodeStartIdx == null && nodeEndIdx == null && nodeIdx == null) {
            throw IllegalArgumentException("找不到节次列（需要 '节次' 或 '开始节数'+'结束节数'）")
        }

        val courses = mutableListOf<CourseEntity>()
        val nodeTimes = TreeMap<Int, Pair<LocalTime, LocalTime>>()
        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.isEmpty() || row.all { it.isBlank() }) continue

            fun cell(idx: Int?): String = idx?.let { row.getOrNull(it)?.trim() ?: "" } ?: ""

            val name = cell(nameIdx)
            if (name.isBlank()) continue

            val dayRaw = cell(dayIdx)
            val day = parseDay(dayRaw) ?: continue

            val (nodeStart, nodeEnd) = if (nodeStartIdx != null && nodeEndIdx != null) {
                val s = cell(nodeStartIdx).toIntOrNull()
                val e = cell(nodeEndIdx).toIntOrNull()
                if (s == null || e == null) continue
                Pair(s, e)
            } else {
                parseRange(cell(nodeIdx)) ?: continue
            }
            val step = (nodeEnd - nodeStart + 1).coerceAtLeast(1)

            if (timeStartIdx != null && timeEndIdx != null) {
                parseTimeRange(cell(timeStartIdx) + "-" + cell(timeEndIdx))?.let { (st, et) ->
                    nodeTimes[nodeStart] = (nodeTimes[nodeStart]?.first ?: st) to
                        if (nodeEnd == nodeStart) et else (nodeTimes[nodeStart]?.second ?: et)
                    if (nodeEnd != nodeStart) {
                        nodeTimes[nodeEnd] = (nodeTimes[nodeEnd]?.first ?: st) to et
                    }
                }
            }

            val weekRanges = parseWeekRanges(cell(weekIdx))
            if (weekRanges.isEmpty()) continue

            val teacher = cell(teacherIdx)
            val room = cell(roomIdx)
            val note = cell(noteIdx)
            val type = cell(typeIdx).let { parseType(it) }

            for ((startWeek, endWeek) in weekRanges) {
                courses += CourseEntity(
                    id = 0,
                    groupId = "",
                    tableId = defaultTableId,
                    courseName = name,
                    teacher = teacher,
                    room = room,
                    note = note,
                    day = day,
                    startNode = nodeStart,
                    step = step,
                    startWeek = startWeek,
                    endWeek = endWeek,
                    type = type,
                    color = defaultColor,
                    colorRenderVersion = "same-tone-v1"
                )
            }
        }

        if (courses.isEmpty()) throw IllegalArgumentException("未能解析任何课程")

        return lossless(
            "导入的 CSV 课表",
            java.time.LocalDate.now().toString(),
            courses,
            buildTimeJson(nodeTimes),
            if (nodeTimes.isEmpty()) 0 else nodeTimes.lastKey()
        )
    }

    private fun parseWeekRanges(s: String): List<Pair<Int, Int>> {
        if (s.isBlank()) return emptyList()
        val result = mutableListOf<Pair<Int, Int>>()
        s.split(',', '，', ';', '；').forEach { part ->
            val t = part.trim()
            if (t.isEmpty()) return@forEach
            val pair = parseRange(t) ?: return@forEach
            result += pair
        }
        return result
    }

    private fun parseCsvRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var cur = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            if (inQuotes) {
                when {
                    c == '"' && i + 1 < n && text[i + 1] == '"' -> { sb.append('"'); i += 2; continue }
                    c == '"' -> { inQuotes = false; i++; continue }
                    else -> { sb.append(c); i++ }
                }
            } else {
                when (c) {
                    '"' -> { inQuotes = true; i++ }
                    ',' -> { cur.add(sb.toString()); sb.setLength(0); i++ }
                    '\n' -> { cur.add(sb.toString()); sb.setLength(0); rows.add(cur); cur = mutableListOf(); i++ }
                    '\r' -> { i++; continue }
                    else -> { sb.append(c); i++ }
                }
            }
        }
        if (sb.isNotEmpty() || cur.isNotEmpty()) {
            cur.add(sb.toString())
            rows.add(cur)
        }
        return rows
    }

    private fun parseDay(s: String): Int? {
        val t = s.trim().lowercase()
        if (t.isEmpty()) return null
        t.toIntOrNull()?.let { if (it in 1..7) return it }
        if (t.contains("周")) {
            val map = mapOf("一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5, "六" to 6, "日" to 7, "天" to 7)
            for ((k, v) in map) if (t.contains(k)) return v
        }
        val enMap = mapOf("mon" to 1, "tue" to 2, "wed" to 3, "thu" to 4, "fri" to 5, "sat" to 6, "sun" to 7)
        for ((k, v) in enMap) if (t.startsWith(k)) return v
        return null
    }

    private fun parseType(s: String): Int {
        val t = s.trim().lowercase()
        if (t.isEmpty()) return 3
        if (t == "0" || t == "每周" || t == "每周都上") return 0
        if (t.contains("单") || t == "1" || t == "odd") return 1
        if (t.contains("双") || t == "2" || t == "even") return 2
        if (t == "3" || t.contains("自定义") || t.contains("按周次")) return 3
        return 3
    }

    private fun parseRangeOrNode(s: String): Pair<Int, Int>? {
        val t = s.trim().replace("节", "").replace("第", "")
        parseRange(t)?.let { return it }
        val nums = t.split(',', ' ', '/').mapNotNull { it.toIntOrNull() }.sorted()
        if (nums.isNotEmpty()) {
            val start = nums.first()
            val end = nums.last()
            return start to (end - start + 1)
        }
        return null
    }

    private fun parseHtml(text: String, defaultTableId: Long, defaultColor: String): ParseResult {
        val tables = extractHtmlTables(text)
        if (tables.isEmpty()) throw IllegalArgumentException("HTML 中未找到表格")

        val courses = mutableListOf<CourseEntity>()
        for (rows in tables) {
            if (rows.isEmpty()) continue
            courses += parseHtmlTableRows(rows, defaultTableId, defaultColor)
        }

        if (courses.isEmpty()) throw IllegalArgumentException("HTML 中未能解析出任何课程")

        return lossless("导入的 HTML 课表", java.time.LocalDate.now().toString(), courses, "", 0)
    }

    private fun extractHtmlTables(html: String): List<List<List<String>>> {
        val tables = mutableListOf<List<List<String>>>()
        val tableRegex = Regex("(?is)<table[^>]*>(.*?)</table>")
        val trRegex = Regex("(?is)<tr[^>]*>(.*?)</tr>")
        val cellRegex = Regex("(?is)<(td|th)[^>]*>(.*?)</\\1>")
        val tagRegex = Regex("(?is)<[^>]+>")

        for (tMatch in tableRegex.findAll(html)) {
            val tableBody = tMatch.groupValues[1]
            val rows = mutableListOf<List<String>>()
            for (trMatch in trRegex.findAll(tableBody)) {
                val trBody = trMatch.groupValues[1]
                val cells = cellRegex.findAll(trBody).map { cell ->
                    tagRegex.replace(cell.groupValues[2], "")
                        .replace("&nbsp;", " ")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&quot;", "\"")
                        .trim()
                }.toList()
                if (cells.isNotEmpty()) rows.add(cells)
            }
            if (rows.isNotEmpty()) tables.add(rows)
        }
        return tables
    }

    private fun parseHtmlTableRows(rows: List<List<String>>, defaultTableId: Long, defaultColor: String): List<CourseEntity> {
        val headerIdx = rows.indexOfFirst { row ->
            val t = row.joinToString(" ").lowercase()
            t.contains("课程") || t.contains("course") || t.contains("name")
        }
        if (headerIdx < 0) {
            val text = rows.flatten().joinToString("\n")
            return runCatching { parseSimpleText(text, defaultTableId, defaultColor).courses }
                .getOrElse { emptyList() }
        }
        val header = rows[headerIdx].map { it.trim().lowercase() }
        fun findCol(vararg keys: String): Int? {
            for (k in keys) {
                val idx = header.indexOfFirst { it.contains(k.lowercase()) }
                if (idx >= 0) return idx
            }
            return null
        }
        val nameIdx = findCol("课程", "course", "name") ?: return emptyList()
        val teacherIdx = findCol("教师", "老师", "teacher")
        val roomIdx = findCol("教室", "位置", "room", "position", "地点")
        val dayIdx = findCol("星期", "周几", "day")
        val nodeStartIdx = findCol("开始节数", "开始节次", "起节", "节次起", "start node", "start period")
        val nodeEndIdx = findCol("结束节数", "结束节次", "止节", "节次止", "end node", "end period")
        val nodeIdx = if (nodeStartIdx == null && nodeEndIdx == null) {
            findCol("节次", "节点", "node", "period", "上课节次")
        } else null
        val weekIdx = findCol("周次", "周数", "weeks", "week")
        val typeIdx = findCol("类型", "type")
        val noteIdx = findCol("备注", "note")

        if (nodeStartIdx == null && nodeEndIdx == null && nodeIdx == null) {
            return emptyList()
        }
        if (weekIdx == null) {
            return emptyList()
        }

        val courses = mutableListOf<CourseEntity>()
        for (i in (headerIdx + 1) until rows.size) {
            val row = rows[i]
            if (row.isEmpty() || row.all { it.isBlank() }) continue
            fun cell(idx: Int?): String = idx?.let { row.getOrNull(it)?.trim() ?: "" } ?: ""

            val name = cell(nameIdx)
            if (name.isBlank()) continue

            val day = parseDay(cell(dayIdx))
            if (day == null) continue
            val (nodeStart, nodeEnd) = if (nodeStartIdx != null && nodeEndIdx != null) {
                val s = cell(nodeStartIdx).toIntOrNull()
                val e = cell(nodeEndIdx).toIntOrNull()
                if (s == null || e == null) continue
                Pair(s, e)
            } else {
                parseRange(cell(nodeIdx)) ?: continue
            }
            val step = (nodeEnd - nodeStart + 1).coerceAtLeast(1)
            val weekRanges = parseWeekRanges(cell(weekIdx))
            if (weekRanges.isEmpty()) continue
            val type = parseType(cell(typeIdx))

            val teacher = cell(teacherIdx)
            val room = cell(roomIdx)
            val note = cell(noteIdx)
            for ((startWeek, endWeek) in weekRanges) {
                courses += CourseEntity(
                    id = 0,
                    groupId = "",
                    tableId = defaultTableId,
                    courseName = name,
                    teacher = teacher,
                    room = room,
                    note = note,
                    day = day,
                    startNode = nodeStart,
                    step = step,
                    startWeek = startWeek,
                    endWeek = endWeek,
                    type = type,
                    color = defaultColor,
                    colorRenderVersion = "same-tone-v1"
                )
            }
        }
        return courses
    }


    private fun kotlinx.serialization.json.JsonPrimitive.intOrZero(): Int =
        content.toIntOrNull() ?: 0

    private fun kotlinx.serialization.json.JsonPrimitive.longOrZero(): Long =
        content.toLongOrNull() ?: 0L

    data class ParseResult(
        val tableName: String,
        val startDate: String,
        val courses: List<CourseEntity>,
        val timeJson: String = "",
        val nodesPerDay: Int = 0,
        val droppedLines: List<String> = emptyList(),
        val warnings: List<String> = emptyList(),
        val maxWeek: Int = 0,
        val groupIdsAuthoritative: Boolean = false,
        val periodTable: ParsedPeriodTable? = null
    )

    data class ParsedPeriodTable(
        val sourceId: Long,
        val name: String,
        val nodesPerDay: Int,
        val timeJson: String
    )
}
