// Algorithm references: WakeupSchedule_Kotlin (ImportViewModel) and shiguang_warehouse (hunnu, uestc, hpu).
package com.imsx3d.classy.data.jw

class JwClassicEamsParser(source: String) : JwParser(source) {

    private data class Task(
        val teacher: String,
        val name: String,
        val room: String,
        val weeks: List<Int>,
        val blockStart: Int,
        val nameExpr: String?,
    )

    override fun generateCourseList(): List<JwCourse> {
        if (source.contains("newActivity(") && source.contains("addActivityByTime(")) {
            return timeActivities()
        }
        val unitCount = unitCountFromPage() ?: return emptyList()
        val out = mutableListOf<JwCourse>()

        for ((task, indexPairs) in blocks(unitCount)) {
            if (task.teacher == "-1" || task.teacher.isBlank()) continue
            if (task.room == "停课") continue
            val resolvedName = resolveCourseName(task)
            if (resolvedName.isBlank()) continue

            val (day, startNode, endNode) = mergeConsecutiveNodes(indexPairs)
            for (week in task.weeks) {
                out += JwCourse(
                    name = resolvedName,
                    room = task.room,
                    teacher = task.teacher,
                    day = day,
                    startNode = startNode,
                    endNode = endNode,
                    startWeek = week,
                    endWeek = week,
                    type = 0,
                )
            }
        }
        return out
    }

    private data class TimeActivity(
        val teacher: String,
        val name: String,
        val room: String,
        val weeks: List<Int>,
    )

    private fun timeActivities(): List<JwCourse> {
        val links = Regex("""addActivityByTime\(activity\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)""").findAll(source).toList()
        return links.mapNotNull { link ->
            val activityStart = source.substring(0, link.range.first).lastIndexOf("newActivity(")
            if (activityStart < 0) return@mapNotNull null
            val args = splitArgs(source, activityStart + "newActivity(".length).first
            if (args.size < 8) return@mapNotNull null
            val activity = TimeActivity(
                teacher = unquote(args[1]),
                name = unquote(args[3]),
                room = unquote(args[5]),
                weeks = bitmapToWeeks(args[7].trim()),
            )
            val day = link.groupValues[1].toIntOrNull() ?: return@mapNotNull null
            val start = timeToNode(link.groupValues[2].toIntOrNull() ?: return@mapNotNull null)
            val end = timeToNode(link.groupValues[3].toIntOrNull() ?: return@mapNotNull null)
            activity.weeks.map { week -> JwCourse(activity.name, activity.room, activity.teacher, day, start, end, week, week) }
        }.flatten()
    }

    private fun timeToNode(minutes: Int): Int = when {
        minutes <= 900 -> 1
        minutes <= 1010 -> 3
        minutes <= 1170 -> 5
        minutes <= 1330 -> 7
        minutes <= 1450 -> 9
        minutes <= 1615 -> 11
        else -> 13
    }

    private fun unitCountFromPage(): Int? =
        Regex("""\bvar\s+unitCount\s*=\s*(\d+)\s*;""").find(source)?.groupValues?.get(1)?.toIntOrNull()

    private fun blocks(unitCount: Int): List<Pair<Task, List<Pair<Int, Int>>>> {
        val result = mutableListOf<Pair<Task, List<Pair<Int, Int>>>>()
        val actRe = Regex("""new\s+TaskActivity\(""")
        val matches = actRe.findAll(source).toList()

        for ((i, m) in matches.withIndex()) {
            val argStart = m.range.last + 1
            val (args, _) = splitArgs(source, argStart)
            if (args.size < 7) continue

            val nameArgRaw = args[1].trim()
            val teacher = if (nameArgRaw.startsWith("\"") || nameArgRaw.startsWith("'")) {
                unquote(nameArgRaw)
            } else if (nameArgRaw.contains("join(")) {
                resolveTeachersFromActTeachers(m.range.first)
            } else {
                unquote(nameArgRaw)
            }
            val nameArg = args[3]
            val room = unquote(args[5])
            val bitmap = unquote(args[6])
            val weeks = bitmapToWeeks(bitmap)
            if (weeks.isEmpty()) continue

            val task = Task(
                teacher = teacher.trim(),
                name = if (nameArg.startsWith("\"")) unquote(nameArg) else "",
                room = room.trim(),
                weeks = weeks,
                blockStart = m.range.first,
                nameExpr = if (nameArg.startsWith("\"")) null else nameArg.trim(),
            )

            val blockEnd = if (i + 1 < matches.size) matches[i + 1].range.first else source.length
            val tail = source.substring(m.range.last + 1, blockEnd)
            val indexPairs = mutableListOf<Pair<Int, Int>>()
            val idxRe = Regex("""index\s*=\s*(?:(\d+)\s*\*\s*(?:unitCount|\d+)\s*\+\s*(\d+)|(\d+))\s*;""")
            for (im in idxRe.findAll(tail)) {
                val d = im.groupValues[1]
                val p = im.groupValues[2]
                if (d.isNotEmpty() && p.isNotEmpty()) {
                    indexPairs += d.toInt() to p.toInt()
                } else if (im.groupValues[3].isNotEmpty()) {
                    val linear = im.groupValues[3].toIntOrNull() ?: continue
                    indexPairs += linear / unitCount to linear % unitCount
                }
            }
            if (indexPairs.isNotEmpty()) result += task to indexPairs
        }
        return result
    }

    private fun splitArgs(src: String, start: Int): Pair<List<String>, Int> {
        val args = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuote = false
        var depth = 0
        var i = start
        var closed = -1
        while (i < src.length) {
            val ch = src[i]
            when {
                ch == '"' && !isEscaped(src, i) -> { inQuote = !inQuote; cur.append(ch) }
                ch == '(' && !inQuote -> { depth++; cur.append(ch) }
                ch == ')' && !inQuote -> {
                    if (depth == 0) { closed = i; break }
                    depth--; cur.append(ch)
                }
                ch == ',' && !inQuote && depth == 0 -> { args += cur.toString().trim(); cur.clear() }
                else -> cur.append(ch)
            }
            i++
        }
        if (cur.isNotBlank() || args.isNotEmpty()) args += cur.toString().trim()
        return args to closed
    }

    private fun isEscaped(src: String, i: Int): Boolean {
        var back = 0
        var j = i - 1
        while (j >= 0 && src[j] == '\\') { back++; j-- }
        return back % 2 == 1
    }

    private fun resolveTeachersFromActTeachers(blockStart: Int): String {
        val segStart = (blockStart - 2500).coerceAtLeast(0)
        val seg = source.substring(segStart, blockStart)
        val arrayRe = Regex("""var\s+actTeachers\s*=\s*\[([^\]]*)\]\s*;""")
        val arr = arrayRe.findAll(seg).lastOrNull()?.groupValues?.get(1) ?: return ""
        val nameRe = Regex("""name\s*:\s*"([^"]*)"""")
        return nameRe.findAll(arr).mapNotNull { it.groupValues.getOrNull(1) }
            .filter { it.isNotBlank() }
            .joinToString("/")
    }

    private fun resolveCourseName(task: Task): String {
        task.name.takeIf { it.isNotBlank() }?.let { return it }
        val expr = task.nameExpr ?: return ""
        if (!expr.contains("courseNameLessonNo")) return ""
        val re = Regex("""var\s+courseNameLessonNo\s*=\s*"([^"]*)"\s*;""")
        return re.find(source)?.groupValues?.get(1).orEmpty()
    }

    private fun bitmapToWeeks(bitmap: String): List<Int> {
        if (bitmap.length > 20 && bitmap.any { it == '8' || it == '9' }) {
            val value = bitmap.toLongOrNull() ?: return emptyList()
            return (1..63).filter { value and (1L shl (it - 1)) != 0L }
        }
        return bitmap.mapIndexedNotNull { i, ch -> if (i >= 1 && ch == '1') i else null }
    }

    private fun mergeConsecutiveNodes(pairs: List<Pair<Int, Int>>): Triple<Int, Int, Int> {
        val sorted = pairs.sortedWith(compareBy({ it.first }, { it.second }))
        val day = sorted.first().first + 1
        val nodes = sorted.map { it.second + 1 }.distinct().sorted()
        var start = nodes.first()
        var end = nodes.first()
        for (n in nodes.drop(1)) {
            if (n == end + 1) end = n else break
        }
        return Triple(day, start, end)
    }

    private fun unquote(arg: String): String {
        val t = arg.trim()
        if (t.length >= 2 && ((t.first() == '"' && t.last() == '"') || (t.first() == '\'' && t.last() == '\''))) {
            return t.substring(1, t.length - 1)
        }
        return t
    }

    override fun confidence(): Int = when {
        source.contains("manualArrangeCourseTable") &&
            source.contains("new TaskActivity(") &&
            Regex("""\bvar\s+unitCount\s*=\s*\d+\s*;""").containsMatchIn(source) -> 95
        source.contains("manualArrangeCourseTable") && source.contains("new TaskActivity(") -> 90
        source.contains("new TaskActivity(") -> when {
            Regex("""\bvar\s+unitCount\s*=\s*\d+\s*;""").containsMatchIn(source) -> 70
            else -> 55
        }
        else -> 0
    }

    override fun matchedFeatures(): List<String> = buildList {
        if (source.contains("manualArrangeCourseTable")) add("table#manualArrangeCourseTable")
        if (source.contains("new TaskActivity(")) add("new TaskActivity(...)")
        if (Regex("""\bvar\s+unitCount\s*=\s*\d+\s*;""").containsMatchIn(source)) add("var unitCount = N")
        if (source.contains("marshalTable")) add("table0.marshalTable")
        if (source.contains("courseTableForStd")) add("courseTableForStd")
    }
}
