package com.imsx3d.classy.data.parser

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.util.TimeTableUtils

object SleepyNativeExporter {

    fun exportFile(
        tableName: String,
        startDate: String,
        maxWeek: Int,
        nodesPerDay: Int,
        timeJson: String,
        courses: List<CourseEntity>,
        periodTable: PeriodTableExport? = null
    ): String {
        val body = buildBody(tableName, startDate, maxWeek, nodesPerDay, timeJson, courses, periodTable)
        val withChk = body + "\nz|chk=crc32:" + SleepyNativeFormat.crc32(body.toByteArray(Charsets.UTF_8))
        return withChk
    }

    fun exportShareText(
        tableName: String,
        startDate: String,
        maxWeek: Int,
        nodesPerDay: Int,
        timeJson: String,
        courses: List<CourseEntity>,
        periodTable: PeriodTableExport? = null
    ): String {
        val body = buildBody(tableName, startDate, maxWeek, nodesPerDay, timeJson, courses, periodTable)
        return SleepyNativeFormat.SHARE_HEADER_COURSE +
            SleepyNativeFormat.BEGIN_MARKER + "\n" + body + "\n" + SleepyNativeFormat.END_MARKER
    }

    private fun buildBody(
        tableName: String,
        startDate: String,
        maxWeek: Int,
        nodesPerDay: Int,
        timeJson: String,
        courses: List<CourseEntity>,
        periodTable: PeriodTableExport? = null
    ): String {
        val sb = StringBuilder()
        sb.append(SleepyNativeFormat.MAGIC).append('\n')

        sb.append("T")
        sb.append(SleepyNativeFormat.escape(tableName.ifBlank { "导入的课表" }))
        sb.append('|').append(startDate)
        sb.append('|').append(maxWeek)
        sb.append('|').append(nodesPerDay)
        val hasSameNameMultiGroup = hasSameNameMultipleGroups(courses)
        sb.append('|').append("n=").append(courses.size)
        sb.append('\n')

        periodTable?.let { pt ->
            sb.append("P")
            sb.append(SleepyNativeFormat.escape(pt.name))
            sb.append('|').append(pt.id)
            sb.append('|').append(pt.nodesPerDay)
            sb.append('\n')
            if (SleepyNativeFormat.matchesNdPreset(pt.timeJson)) {
                sb.append("Pd\n")
            } else if (pt.timeJson.isNotBlank()) {
                for (n in TimeTableUtils.parseNodes(pt.timeJson)) {
                    sb.append("Pn").append(n.node)
                    sb.append('|').append(SleepyNativeFormat.fmtTime(n.start))
                    sb.append('|').append(SleepyNativeFormat.fmtTime(n.end))
                    sb.append('\n')
                }
            }
        }

        if (SleepyNativeFormat.matchesNdPreset(timeJson)) {
            sb.append("Nd\n")
        } else if (timeJson.isNotBlank()) {
            val nodes = TimeTableUtils.parseNodes(timeJson)
            for (n in nodes) {
                sb.append('N').append(n.node)
                sb.append('|').append(SleepyNativeFormat.fmtTime(n.start))
                sb.append('|').append(SleepyNativeFormat.fmtTime(n.end))
                sb.append('\n')
            }
        }

        for (line in exportCourses(courses, hasSameNameMultiGroup)) {
            sb.append(line).append('\n')
        }

        val s = sb.toString().trimEnd('\n')
        return s
    }

    data class PeriodTableExport(
        val id: Long,
        val name: String,
        val nodesPerDay: Int,
        val timeJson: String
    )

    fun exportPeriodTableShareText(pt: com.imsx3d.classy.data.entity.PeriodTableEntity): String {
        val body = buildPeriodOnlyBody(pt)
        return SleepyNativeFormat.SHARE_HEADER_PERIOD +
            SleepyNativeFormat.BEGIN_MARKER + "\n" + body + "\n" + SleepyNativeFormat.END_MARKER
    }

    fun exportPeriodTableJson(pt: com.imsx3d.classy.data.entity.PeriodTableEntity): String {
        val nodes = TimeTableUtils.parseNodes(pt.timeJson)
        val timeArr = nodes.joinToString(",", "[", "]") { n ->
            """{"node":${n.node},"startTime":"${SleepyNativeFormat.fmtTime(n.start)}","endTime":"${SleepyNativeFormat.fmtTime(n.end)}"}"""
        }
        return """{"name":${jsonQuote(pt.name)},"tableInfo":{"nodesPerDay":${pt.nodesPerDay.coerceAtLeast(1)},"timeList":$timeArr}}"""
    }

    private fun jsonQuote(s: String): String {
        val sb = StringBuilder("\"")
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch < ' ') sb.append("\\u%04x".format(ch.code)) else sb.append(ch)
            }
        }
        sb.append("\"")
        return sb.toString()
    }

    private fun buildPeriodOnlyBody(pt: com.imsx3d.classy.data.entity.PeriodTableEntity): String {
        val sb = StringBuilder()
        sb.append(SleepyNativeFormat.MAGIC).append('\n')
        sb.append("P")
        sb.append(SleepyNativeFormat.escape(pt.name))
        sb.append('|').append(pt.id)
        sb.append('|').append(pt.nodesPerDay.coerceAtLeast(1))
        sb.append('\n')
        if (SleepyNativeFormat.matchesNdPreset(pt.timeJson)) {
            sb.append("Pd\n")
        } else {
            for (n in TimeTableUtils.parseNodes(pt.timeJson)) {
                sb.append("Pn").append(n.node)
                sb.append('|').append(SleepyNativeFormat.fmtTime(n.start))
                sb.append('|').append(SleepyNativeFormat.fmtTime(n.end))
                sb.append('\n')
            }
        }
        return sb.toString().trimEnd('\n')
    }

    private fun exportCourses(courses: List<CourseEntity>, forceToken: Boolean): List<String> {
        val sorted = courses.sortedWith(compareBy({ it.groupId }, { it.courseName }))
        val tokenMap = mutableMapOf<String, String>()
        val out = mutableListOf<String>()
        for (c in sorted) {
            val token = when {
                c.groupId.isBlank() -> ""
                forceToken -> tokenMap.getOrPut(c.groupId) { (tokenMap.size + 1).toString() }
                else -> {
                    val sameGroupCount = sorted.count { it.groupId == c.groupId }
                    val sameNameCount = sorted.count { it.courseName.trim() == c.courseName.trim() }
                    if (sameGroupCount > 0 && sameNameCount > 1) tokenMap.getOrPut(c.groupId) { (tokenMap.size + 1).toString() } else ""
                }
            }
            out.add(buildCourseLine(c, token))
        }
        return out
    }

    private fun buildCourseLine(c: CourseEntity, token: String): String {
        val sb = StringBuilder()
        sb.append("C").append(SleepyNativeFormat.escape(c.courseName))
        sb.append('|').append(c.day)
        sb.append('|').append(c.startNode).append('-').append(c.startNode + c.step - 1)
        sb.append('|').append(SleepyNativeFormat.weekSpecToToken(c.startWeek, c.endWeek, c.type))
        sb.append('|').append(SleepyNativeFormat.escape(c.teacher))
        sb.append('|').append(SleepyNativeFormat.escape(c.room))
        sb.append('|').append(SleepyNativeFormat.colorToToken(c.color))
        sb.append('|').append(SleepyNativeFormat.escape(c.note))
        if (c.ownTime && c.startTime.isNotBlank() && c.endTime.isNotBlank()) {
            sb.append('|').append(c.startTime).append('-').append(c.endTime)
        } else {
            sb.append('|')
        }
        sb.append('|').append(token)
        if (c.alias.isNotBlank() || c.colorRenderVersion != "legacy" || c.colorMode != 0) {
            sb.append('|').append(SleepyNativeFormat.escape(c.alias.trim()))
        }
        if (c.colorRenderVersion != "legacy" || c.colorMode != 0) {
            sb.append('|').append(SleepyNativeFormat.escape(c.colorRenderVersion))
            sb.append('|').append(c.colorMode)
        }
        return sb.toString()
    }

    private fun hasSameNameMultipleGroups(courses: List<CourseEntity>): Boolean {
        val byName = courses.groupBy { it.courseName.trim() }
        return byName.values.any { it.map { it.groupId }.distinct().size > 1 }
    }

}
