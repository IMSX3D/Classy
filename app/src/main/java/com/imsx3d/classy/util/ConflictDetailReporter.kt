package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity

object ConflictDetailReporter {

    data class ConflictDetail(
        val existingName: String,
        val draftName: String,
        val day: Int,
        val dayText: String,
        val nodeRangeText: String,
        val weekText: String
    )

    private fun normalizedForCompare(c: CourseEntity, timeJson: String): CourseEntity =
        if (!c.ownTime) c else c.normalizeNode(timeJson)

    fun draftConflictDetails(
        drafts: List<CourseEntity>,
        stored: List<CourseEntity>,
        dayNames: Array<String>,
        timeJson: String = TimeTableUtils.DEFAULT_TIME_JSON
    ): List<ConflictDetail> {
        if (drafts.isEmpty() || stored.isEmpty()) return emptyList()
        val normalizedDrafts = drafts.map { normalizedForCompare(it, timeJson) }
        val normalizedStored = stored.map { normalizedForCompare(it, timeJson) }
        val out = mutableListOf<ConflictDetail>()
        val byDay = normalizedStored.groupBy { it.day }
        for ((idx, draft) in drafts.withIndex()) {
            val nDraft = normalizedDrafts[idx]
            val candidates = byDay[nDraft.day] ?: continue
            val hits = mutableListOf<Pair<CourseEntity, Pair<IntRange, Int?>>>()
            for (s in candidates) {
                val commonWeeks = commonWeeks(nDraft, s) ?: continue
                if (coursesOverlap(nDraft, s, timeJson)) hits.add(s to commonWeeks)
            }
            hits.sortBy { it.first.startNode }
            for ((s, weeks) in hits) {
                out.add(
                    ConflictDetail(
                        existingName = s.courseName,
                        draftName = draft.courseName,
                        day = draft.day,
                        dayText = dayNames.getOrElse(draft.day - 1) { "" },
                        nodeRangeText = nodeRangeText(nDraft, s),
                        weekText = weekText(weeks)
                    )
                )
            }
        }
        return out
    }

    fun formatDetail(d: ConflictDetail, template: String): String =
        template.format(d.dayText, d.nodeRangeText, d.weekText, d.existingName)


    private fun nodesOverlap(a: CourseEntity, b: CourseEntity): Boolean {
        val aEnd = a.startNode + a.step - 1
        val bEnd = b.startNode + b.step - 1
        return a.startNode <= bEnd && b.startNode <= aEnd
    }

    private fun coursesOverlap(a: CourseEntity, b: CourseEntity, timeJson: String): Boolean {
        val ivA = realIntervalOf(a, timeJson)
        val ivB = realIntervalOf(b, timeJson)
        if (ivA != null && ivB != null) {
            return ivA.first < ivB.second && ivB.first < ivA.second
        }
        return nodesOverlap(a, b)
    }

    private fun realIntervalOf(c: CourseEntity, timeJson: String): Pair<Long, Long>? {
        val eff = TimeTableUtils.effectiveCourseTime(
            c.isIrregularTime || c.ownTime,
            c.startTime, c.endTime,
            c.startNode, c.step, timeJson
        ) ?: return null
        val s = runCatching { java.time.LocalTime.parse(eff.first) }.getOrNull() ?: return null
        val e = runCatching { java.time.LocalTime.parse(eff.second) }.getOrNull() ?: return null
        if (!e.isAfter(s)) return null
        return s.toSecondOfDay().toLong() to e.toSecondOfDay().toLong()
    }

    private fun nodeIntersection(a: CourseEntity, b: CourseEntity): IntRange? {
        val lo = maxOf(a.startNode, b.startNode)
        val hi = minOf(a.startNode + a.step - 1, b.startNode + b.step - 1)
        return if (lo > hi) null else lo..hi
    }

    private fun commonWeeks(a: CourseEntity, b: CourseEntity): Pair<IntRange, Int?>? {
        val lo = maxOf(a.startWeek, b.startWeek)
        val hi = minOf(a.endWeek, b.endWeek)
        if (lo > hi) return null
        fun hits(week: Int, type: Int): Boolean = when (type) {
            1 -> week % 2 == 1
            2 -> week % 2 == 0
            else -> true
        }
        val parity: Int? = when {
            a.type == 1 || b.type == 1 -> 1
            a.type == 2 || b.type == 2 -> 2
            else -> null
        }
        var first = -1
        var last = -1
        for (week in lo..hi) {
            if (hits(week, a.type) && hits(week, b.type)) {
                if (first < 0) first = week
                last = week
            }
        }
        if (first < 0) return null
        return first..last to parity
    }

    private fun nodeRangeText(draft: CourseEntity, s: CourseEntity): String {
        val r = nodeIntersection(draft, s) ?: return ""
        return if (r.first == r.last) "${r.first}" else "${r.first}-${r.last}"
    }

    private fun weekText(weeks: Pair<IntRange, Int?>): String {
        val (r, parity) = weeks
        val range = if (r.first == r.last) "${r.first}" else "${r.first}-${r.last}"
        val prefix = when (parity) {
            1 -> "单周 "
            2 -> "双周 "
            else -> ""
        }
        return "${prefix}第${range}周"
    }
}
