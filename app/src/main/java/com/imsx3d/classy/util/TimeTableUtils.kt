package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.BreakOption
import com.imsx3d.classy.data.entity.DurationOption
import com.imsx3d.classy.data.entity.SmartPeriodConfig
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.component.TimeSlot
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.time.temporal.ChronoUnit

object TimeTableUtils {

    val DEFAULT_TIME_JSON: String = """[
            {"node":1,"start":"08:00","end":"08:45"},
            {"node":2,"start":"08:55","end":"09:40"},
            {"node":3,"start":"10:00","end":"10:45"},
            {"node":4,"start":"10:55","end":"11:40"},
            {"node":5,"start":"14:00","end":"14:45"},
            {"node":6,"start":"14:55","end":"15:40"},
            {"node":7,"start":"16:00","end":"16:45"},
            {"node":8,"start":"16:55","end":"17:40"},
            {"node":9,"start":"19:00","end":"19:45"},
            {"node":10,"start":"19:55","end":"20:40"},
            {"node":11,"start":"20:50","end":"21:35"},
            {"node":12,"start":"21:45","end":"22:30"}
        ]"""

    internal data class NodeTime(val node: Int, val start: LocalTime, val end: LocalTime)

    private val nodeCache = object : LinkedHashMap<String,List<NodeTime>>(16,.75f,true) {}
    private val rowCache = object : LinkedHashMap<String,List<TimeSlotRow>>(16,.75f,true) {}

    internal fun parseNodes(timeJson: String): List<NodeTime> = synchronized(nodeCache) {
        nodeCache.getOrPut(timeJson) { parseNodesUncached(timeJson) }.also {
            if (nodeCache.size > 32) nodeCache.remove(nodeCache.keys.first())
        }
    }

    private fun parseNodesUncached(timeJson: String): List<NodeTime> = try {
        val arr = JSONArray(timeJson)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            NodeTime(
                node = o.optInt("node", i + 1),
                start = LocalTime.parse(o.getString("start")),
                end = LocalTime.parse(o.getString("end"))
            )
        }.sortedBy { it.node }
    } catch (e: Exception) {
        emptyList()
    }

    fun timeSlotsFor(timeJson: String): List<TimeSlot> {
        val nodes = parseNodes(timeJson)
        if (nodes.isEmpty()) return emptyList()

        return nodes.map { n ->
            TimeSlot(
                label = "${n.node}",
                start = n.start,
                end = n.end,
                displayStart = formatTime(n.start),
                displayEnd = formatTime(n.end),
                nodeStart = n.node,
                nodeEnd = n.node
            )
        }
    }

    fun courseTimeString(courseStartNode: Int, courseStep: Int, timeJson: String, ownTime: Boolean = false, startTime: String = "", endTime: String = ""): String? {
        val parts = courseTimeParts(courseStartNode, courseStep, timeJson, ownTime, startTime, endTime)
        return parts?.let { "${it.first}-${it.second}" }
    }

    fun courseTimeParts(courseStartNode: Int, courseStep: Int, timeJson: String, ownTime: Boolean = false, startTime: String = "", endTime: String = ""): Pair<String, String>? {
        if (ownTime && startTime.isNotBlank() && endTime.isNotBlank()) {
            return Pair(startTime, endTime)
        }
        val nodes = parseNodes(timeJson)
        if (nodes.isEmpty()) return null
        val endNode = courseStartNode + courseStep - 1
        val first = nodes.find { it.node == courseStartNode } ?: return null
        val last = nodes.find { it.node == endNode } ?: return null
        return Pair(formatTime(first.start), formatTime(last.end))
    }

    private fun formatTime(t: LocalTime): String =
        String.format("%02d:%02d", t.hour, t.minute)

    fun timeToNode(startTime: String, endTime: String, timeJson: String): Pair<Int, Int>? {
        val nodes = parseNodes(timeJson)
        if (nodes.isEmpty()) return null
        val st = runCatching { LocalTime.parse(startTime) }.getOrNull() ?: return null
        val et = runCatching { LocalTime.parse(endTime) }.getOrNull() ?: return null

        val startIdx = nodes.indexOfLast { it.start <= st }
        val sIdx = if (startIdx >= 0) startIdx else 0
        var endIdx = sIdx
        var i = sIdx + 1
        while (i < nodes.size && nodes[i].start < et) {
            endIdx = i
            i++
        }

        val startNode = nodes[sIdx].node
        val endNode = nodes[endIdx].node
        if (endNode < startNode) return null
        return Pair(startNode, endNode - startNode + 1)
    }


    fun timeToFractionalRows(startTime: String, endTime: String, slots: List<TimeSlot>): Pair<Float, Float>? {
        if (slots.isEmpty()) return null
        val st = runCatching { LocalTime.parse(startTime) }.getOrNull() ?: return null
        val et = runCatching { LocalTime.parse(endTime) }.getOrNull() ?: return null
        if (et <= st) return null
        fun pos(t: LocalTime): Float = when {
            t <= slots.first().start -> 0f
            t >= slots.last().end -> slots.size.toFloat()
            else -> {
                val i = slots.indexOfFirst { t >= it.start && t <= it.end }
                if (i >= 0) {
                    val dur = ChronoUnit.MINUTES.between(slots[i].start, slots[i].end).coerceAtLeast(1)
                    i + ChronoUnit.MINUTES.between(slots[i].start, t).toFloat() / dur
                } else {
                    slots.indexOfFirst { it.start > t }.toFloat()
                }
            }
        }
        val startFrac = pos(st)
        val endFrac = pos(et)
        if (endFrac <= startFrac) return null
        return startFrac to endFrac
    }

    fun timeToFractionalRows(startTime: String, endTime: String, timeJson: String): Pair<Float, Float>? =
        timeToFractionalRows(startTime, endTime, timeSlotsFor(timeJson))


    const val PLACEHOLDER_MIN_WEIGHT = 0.36f

    fun placeholderTextFits(rowWeight: Float, rowHeightDp: Float, gapDp: Float, requiredTextHeightDp: Float): Boolean =
        rowHeightDp * rowWeight - gapDp >= requiredTextHeightDp

    fun placeholderExpandedWeight(rowHeightDp: Float, gapDp: Float, requiredTextHeightDp: Float): Float =
        ((requiredTextHeightDp + gapDp) / rowHeightDp).coerceAtMost(0.99f)

    data class RenderSlotPlan(val slots: List<TimeSlot>, val slotWeights: List<Float>? = null)

    fun buildRenderSlotPlan(courses: List<com.imsx3d.classy.data.entity.CourseEntity>, timeJson: String): RenderSlotPlan =
        buildRenderSlotPlan(courses, timeJson, timeSlotsFor(timeJson))

    fun buildRenderSlotPlan(
        courses: List<com.imsx3d.classy.data.entity.CourseEntity>,
        timeJson: String,
        baseSlots: List<TimeSlot>
    ): RenderSlotPlan {
        val base = baseSlots
        if (base.isEmpty()) return RenderSlotPlan(base)

        data class Gap(val leftEnd: LocalTime, val rightStart: LocalTime)

        val gaps = (0 until base.size - 1).map { i ->
            Gap(base[i].end, base[i + 1].start)
        }
        val placeholderByGap = HashMap<Int, Pair<LocalTime, LocalTime>>()
        for (c in courses) {
            if (!c.ownTime) continue
            val st = runCatching { LocalTime.parse(c.startTime) }.getOrNull() ?: continue
            val et = runCatching { LocalTime.parse(c.endTime) }.getOrNull() ?: continue
            if (et <= st) continue
            for ((gi, g) in gaps.withIndex()) {
                if (et > g.leftEnd && et <= g.rightStart) {
                    val lo = g.leftEnd
                    val cur = placeholderByGap[gi]
                    placeholderByGap[gi] = if (cur == null) lo to et
                    else minOf(cur.first, lo) to maxOf(cur.second, et)
                }
            }
        }
        if (placeholderByGap.isEmpty()) return RenderSlotPlan(base)

        val out = mutableListOf<TimeSlot>()
        val weights = mutableListOf<Float>()
        fun minutes(a: LocalTime, b: LocalTime): Long = ChronoUnit.MINUTES.between(a, b).coerceAtLeast(1)
        for ((i, slot) in base.withIndex()) {
            out.add(slot)
            weights.add(1f)
            placeholderByGap[i]?.let { (lo, hi) ->
                out.add(
                    TimeSlot(
                        label = "",
                        start = lo,
                        end = hi,
                        displayStart = formatTime(lo),
                        displayEnd = formatTime(hi),
                        nodeStart = slot.nodeEnd,
                        nodeEnd = slot.nodeEnd
                    )
                )
                weights.add(
                    (minutes(lo, hi).toFloat() / minutes(slot.start, slot.end).toFloat())
                        .coerceAtLeast(PLACEHOLDER_MIN_WEIGHT)
                )
            }
        }
        return RenderSlotPlan(out, weights)
    }

    fun timeSlotsFor(table: TimeTableEntity?): List<TimeSlot> =
        if (table == null) emptyList() else timeSlotsFor(table.timeJson)


    data class TimeSlotRow(
        val node: Int,
        val start: String,
        val end: String,
        val edgeClass: EdgeClass? = null
    )

    fun inferSmartPeriodConfig(
        rows: List<TimeSlotRow>,
        previous: SmartPeriodConfig? = null
    ): SmartPeriodConfig? {
        val standard = rows.filter { it.edgeClass == null }.sortedBy { it.node }
        if (standard.isEmpty() || standard.first().node != 1 ||
            standard.map { it.node } != (1..standard.size).toList()
        ) return null

        data class ParsedRow(val row: TimeSlotRow, val start: LocalTime, val end: LocalTime, val duration: Int)
        val parsed = standard.map { row ->
            val start = runCatching { LocalTime.parse(row.start.trim()) }.getOrNull() ?: return null
            val end = runCatching { LocalTime.parse(row.end.trim()) }.getOrNull() ?: return null
            if (end <= start) return null
            ParsedRow(row, start, end, ChronoUnit.MINUTES.between(start, end).toInt())
        }
        for (i in 1 until parsed.size) {
            if (parsed[i].start < parsed[i - 1].end) return null
        }

        fun <T> mode(values: List<T>): T = values
            .groupingBy { it }.eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<T, Int>> { it.value }
                .thenBy { values.indexOf(it.key) })
            .first().key

        val primaryMinutes = mode(parsed.map { it.duration })
        val durationMinutes = parsed.map { it.duration }.distinct().filter { it != primaryMinutes }
        val previousDurationByMinutes = previous?.durations.orEmpty().associateBy { it.minutes }
        val durations = durationMinutes.map { minutes ->
            previousDurationByMinutes[minutes] ?: DurationOption(
                minutes = minutes,
                isLong = minutes > primaryMinutes
            )
        }
        val durationIndex = durations.withIndex().associate { it.value.minutes to it.index }
        val periodAssignments = parsed.map { row -> durationIndex[row.duration] }

        val transitionMinutes = (1 until parsed.size).map { i ->
            ChronoUnit.MINUTES.between(parsed[i - 1].end, parsed[i].start).toInt()
        }
        val breakMinutes = transitionMinutes.filter { it > 0 }.distinct()
        val previousBreakByMinutes = previous?.breaks.orEmpty().associateBy { it.minutes }
        val breaks = breakMinutes.map { minutes ->
            previousBreakByMinutes[minutes] ?: BreakOption(
                minutes = minutes,
                isLong = minutes > (breakMinutes.minOrNull() ?: minutes)
            )
        }
        val breakIndex = breaks.withIndex().associate { it.value.minutes to it.index }
        val transitionAssignments = transitionMinutes.map { breakIndex[it] }

        return SmartPeriodConfig(
            startTime = parsed.first().start.toString().substring(0, 5),
            periodMinutes = primaryMinutes,
            totalPeriods = parsed.size,
            breaks = breaks,
            transitionAssignments = transitionAssignments,
            durations = durations,
            periodAssignments = periodAssignments
        )
    }

    fun parseTimeSlotRows(timeJson: String): List<TimeSlotRow> = synchronized(rowCache) {
        rowCache.getOrPut(timeJson) { parseTimeSlotRowsUncached(timeJson) }.also {
            if (rowCache.size > 32) rowCache.remove(rowCache.keys.first())
        }
    }

    private fun parseTimeSlotRowsUncached(timeJson: String): List<TimeSlotRow> = try {
        val arr = JSONArray(timeJson)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val node = o.optInt("node", i + 1)
            TimeSlotRow(
                node = node,
                start = o.optString("start", smartStartDefault(node)),
                end = o.optString("end", smartEndDefault(node)),
                edgeClass = parseEdgeClass(o.optString("edge", ""))
            )
        }
    } catch (_: Exception) {
        (1..12).map { node -> TimeSlotRow(node, smartStartDefault(node), smartEndDefault(node)) }
    }

    fun buildTimeJsonFromRows(rows: List<TimeSlotRow>): String {
        val arr = JSONArray()
        rows.forEach { row ->
            val obj = JSONObject()
            obj.put("node", row.node)
            obj.put("start", row.start)
            obj.put("end", row.end)
            if (row.edgeClass != null) {
                obj.put("edge", row.edgeClass.name.lowercase())
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseEdgeClass(s: String): EdgeClass? = when (s.lowercase()) {
        "before" -> EdgeClass.Before
        "after" -> EdgeClass.After
        else -> null
    }

    fun removeAndRenumber(rows: List<TimeSlotRow>, node: Int): List<TimeSlotRow> =
        rows.filter { it.node != node }
            .mapIndexed { idx, r -> r.copy(node = idx + 1) }

    fun extendTimeJsonWith(currentJson: String, incomingJson: String): String {
        val currentRows = parseTimeSlotRows(currentJson)
        val incomingRows = parseTimeSlotRows(incomingJson)
        val currentMaxNode = currentRows.maxOfOrNull { it.node } ?: 0
        val newRows = incomingRows.filter { it.node > currentMaxNode }
        if (newRows.isEmpty()) return currentJson
        val merged = currentRows + newRows.mapIndexed { idx, r -> r.copy(node = currentMaxNode + idx + 1) }
        return buildTimeJsonFromRows(merged)
    }

    fun mergeMostComplete(currentJson: String, incomingJson: String, requiredNodeCount: Int = 0): String {
        val currentRows = currentJson.takeIf { it.isNotBlank() }?.let { parseTimeSlotRows(it) } ?: emptyList()
        val incomingRows = incomingJson.takeIf { it.isNotBlank() }?.let { parseTimeSlotRows(it) } ?: emptyList()
        val cur = currentRows.associateBy { it.node }
        val inc = incomingRows.associateBy { it.node }
        val declared = maxOf(
            currentRows.maxOfOrNull { it.node } ?: 0,
            incomingRows.maxOfOrNull { it.node } ?: 0
        )
        if (declared == 0 && requiredNodeCount <= 0) return DEFAULT_TIME_JSON
        val count = maxOf(declared, requiredNodeCount).coerceAtLeast(1)
        val rows = (1..count).map { node ->
            val i = inc[node]
            val c = cur[node]
            TimeSlotRow(
                node = node,
                start = i?.start?.takeIf { it.isNotBlank() } ?: c?.start?.takeIf { it.isNotBlank() } ?: smartStartDefault(node),
                end = i?.end?.takeIf { it.isNotBlank() } ?: c?.end?.takeIf { it.isNotBlank() } ?: smartEndDefault(node)
            )
        }
        return buildTimeJsonFromRows(rows)
    }

    fun remapCourseNodes(
        startNode: Int,
        step: Int,
        oldTimeJson: String,
        newTimeJson: String
    ): Pair<Int, Int> {
        if (startNode < 1 || step < 1) return startNode to step
        val oldRows = parseTimeSlotRows(oldTimeJson).sortedBy { it.node }
        val newRows = parseTimeSlotRows(newTimeJson).sortedBy { it.node }
        val oldStart = oldRows.firstOrNull { it.node == startNode }?.start.orEmpty()
        val oldEnd = oldRows.firstOrNull { it.node == startNode + step - 1 }?.end.orEmpty()
        if (oldStart.isBlank() || oldEnd.isBlank()) return startNode to step
        val firstIdx = newRows.indexOfFirst { it.end > oldStart }
        if (firstIdx < 0) return startNode to step
        val lastIdx = newRows.indexOfLast { it.start < oldEnd }
        if (lastIdx < firstIdx) return startNode to step
        val firstNode = newRows[firstIdx].node
        val lastNode = newRows[lastIdx].node
        return firstNode to (lastNode - firstNode + 1).coerceAtLeast(1)
    }

    fun appendEmptyRow(rows: List<TimeSlotRow>): List<TimeSlotRow> {
        val nextNode = (rows.maxOfOrNull { it.node } ?: 0) + 1
        return rows + TimeSlotRow(nextNode, "", "")
    }

    fun importedPeriodRows(maxCourseNode: Int, periods: List<Triple<Int, String, String>>): List<TimeSlotRow> {
        val valid = periods.filter { it.first in 1..48 }
        val lastNode = maxOf(maxCourseNode, valid.maxOfOrNull { it.first } ?: 0)
        val byNode = valid.associate { it.first to (it.second to it.third) }
        return (1..lastNode).map { node ->
            val time = byNode[node]
            TimeSlotRow(node, time?.first.orEmpty(), time?.second.orEmpty())
        }
    }

    fun effectiveRowsForConfirm(
        manualRows: List<TimeSlotRow>,
        bindId: Long?,
        tables: List<Pair<Long, String>>
    ): List<TimeSlotRow> {
        val id = bindId ?: return manualRows
        if (id <= 0) return manualRows
        val json = tables.firstOrNull { it.first == id }?.second ?: return manualRows
        return parseTimeSlotRows(json)
    }


    enum class EdgeClass { Before, After }

    private fun maxContiguousFromOne(rows: List<TimeSlotRow>): Int {
        val standardNodes = rows.filter { it.edgeClass == null }.map { it.node }.toHashSet()
        if (1 !in standardNodes) return 0
        var n = 1
        while ((n + 1) in standardNodes) n++
        return n
    }

    fun insertEdgeNode(timeJson: String, edgeClass: EdgeClass, start: String, end: String): String {
        val rows = parseTimeSlotRows(timeJson)
        val newNode = when (edgeClass) {
            EdgeClass.Before -> {
                val existingBefore = rows.filter { it.edgeClass == EdgeClass.Before }
                if (existingBefore.isEmpty()) 0 else (existingBefore.minOf { it.node }) - 1
            }
            EdgeClass.After -> {
                val maxStd = maxContiguousFromOne(rows)
                val existingAfter = rows.filter { it.edgeClass == EdgeClass.After }
                if (existingAfter.isEmpty()) maxStd + 1 else (existingAfter.maxOf { it.node }) + 1
            }
        }
        return buildTimeJsonFromRows(rows + TimeSlotRow(newNode, start, end, edgeClass))
    }

    fun removeEdgeNodeIfUnused(timeJson: String, edgeNode: Int, usedNodes: Set<Int>): String {
        val rows = parseTimeSlotRows(timeJson)
        val target = rows.firstOrNull { it.node == edgeNode } ?: return timeJson
        if (target.edgeClass == null) return timeJson
        if (edgeNode in usedNodes) return timeJson
        return buildTimeJsonFromRows(rows.filter { it.node != edgeNode })
    }

    fun reclaimUnusedEdgeNodes(timeJson: String, usedNodes: Set<Int>): String {
        var json = timeJson
        edgeNodesOf(json, EdgeClass.Before).forEach { n ->
            json = removeEdgeNodeIfUnused(json, n, usedNodes)
        }
        edgeNodesOf(json, EdgeClass.After).forEach { n ->
            json = removeEdgeNodeIfUnused(json, n, usedNodes)
        }
        return json
    }

    fun edgeNodesOf(timeJson: String, edgeClass: EdgeClass): List<Int> {
        val nodes = parseTimeSlotRows(timeJson)
            .filter { it.edgeClass == edgeClass }
            .map { it.node }
        return when (edgeClass) {
            EdgeClass.Before -> nodes.sortedDescending()
            EdgeClass.After -> nodes.sorted()
        }
    }


    fun effectiveCourseTime(
        isIrregularTime: Boolean,
        startTime: String,
        endTime: String,
        startNode: Int,
        step: Int,
        timeJson: String
    ): Pair<String, String>? {
        if (isIrregularTime) {
            val s = runCatching { LocalTime.parse(startTime.trim()) }.getOrNull() ?: return null
            val e = runCatching { LocalTime.parse(endTime.trim()) }.getOrNull() ?: return null
            return s.toString() to e.toString()
        }
        val rows = parseTimeSlotRows(timeJson)
        val first = rows.firstOrNull { it.node == startNode } ?: return null
        val last = rows.firstOrNull { it.node == startNode + step - 1 } ?: return null
        return first.start to last.end
    }

    fun maxStandardNode(timeJson: String): Int = maxContiguousFromOne(parseTimeSlotRows(timeJson))


    data class EdgeCandidate(
        val node: Int,
        val start: String,
        val end: String,
        val exists: Boolean
    ) {
        val edgeClass: EdgeClass
            get() = if (node <= 0) EdgeClass.Before else EdgeClass.After
    }

    fun edgeCandidates(timeJson: String): List<EdgeCandidate> {
        val rows = parseTimeSlotRows(timeJson)
        val beforeSlots = rows.filter { it.edgeClass == EdgeClass.Before }.sortedBy { it.node }
        val afterSlots = rows.filter { it.edgeClass == EdgeClass.After }.sortedBy { it.node }
        val maxStd = maxContiguousFromOne(rows)
        val newBefore = (beforeSlots.minOfOrNull { it.node } ?: 1) - 1
        val newAfter = (afterSlots.maxOfOrNull { it.node } ?: maxStd) + 1
        val beforeGroup = listOf(EdgeCandidate(newBefore, "", "", false)) +
            beforeSlots.map { EdgeCandidate(it.node, it.start, it.end, true) }
        val afterGroup = afterSlots.map { EdgeCandidate(it.node, it.start, it.end, true) } +
            EdgeCandidate(newAfter, "", "", false)
        return beforeGroup + afterGroup
    }

    fun updateEdgeNodeTimes(timeJson: String, node: Int, start: String, end: String): String {
        val rows = parseTimeSlotRows(timeJson)
        val target = rows.firstOrNull { it.node == node } ?: return timeJson
        if (target.edgeClass == null) return timeJson
        return buildTimeJsonFromRows(
            rows.map { if (it.node == node) it.copy(start = start, end = end) else it }
        )
    }


    data class CourseTimeChange(
        val courseId: Long,
        val courseName: String,
        val startNode: Int,
        val step: Int,
        val oldTime: String?,
        val newTime: String?,
        val changedNodes: List<Int> = emptyList()
    )

    data class PeriodTablePreview(
        val changedCourses: List<CourseTimeChange>,
        val unchangedCount: Int
    )

    fun previewPeriodTableChange(
        oldTimeJson: String,
        newTimeJson: String,
        courses: List<com.imsx3d.classy.data.entity.CourseEntity>
    ): PeriodTablePreview {
        val changed = mutableListOf<CourseTimeChange>()
        var unchanged = 0
        val oldNodes = parseNodes(oldTimeJson)
        val newNodes = parseNodes(newTimeJson)
        fun nodeTime(nodes: List<NodeTime>, n: Int): Pair<String, String>? =
            nodes.find { it.node == n }?.let { Pair(formatTime(it.start), formatTime(it.end)) }
        for (c in courses) {
            if (c.ownTime || c.isIrregularTime) continue
            val endNode = c.startNode + c.step - 1
            val changedNodes = (c.startNode..endNode).mapNotNull { n ->
                val o = nodeTime(oldNodes, n)
                val w = nodeTime(newNodes, n)
                if (o != w) n else null
            }
            val oldParts = courseTimeParts(c.startNode, c.step, oldTimeJson)
            val newParts = courseTimeParts(c.startNode, c.step, newTimeJson)
            if (changedNodes.isEmpty()) {
                unchanged++
            } else {
                changed.add(
                    CourseTimeChange(
                        courseId = c.id,
                        courseName = c.courseName,
                        startNode = c.startNode,
                        step = c.step,
                        oldTime = oldParts?.let { "${it.first}-${it.second}" },
                        newTime = newParts?.let { "${it.first}-${it.second}" },
                        changedNodes = changedNodes
                    )
                )
            }
        }
        return PeriodTablePreview(changed, unchanged)
    }

    private val defaultPeriodTimes by lazy {
        val rows = JSONArray(DEFAULT_TIME_JSON)
        (0 until rows.length()).map { index -> rows.getJSONObject(index).let {
            LocalTime.parse(it.getString("start")) to LocalTime.parse(it.getString("end"))
        } }
    }

    private fun extendedDefaultMinutes(node: Int): Int? {
        val index = (node - 1).coerceAtLeast(0)
        val start = defaultPeriodTimes.last().second.toSecondOfDay() / 60L +
            10L + (index - defaultPeriodTimes.size) * 55L
        return start.takeIf { it >= 0 && it + 45 <= 23 * 60 + 59 }?.toInt()
    }

    private fun smartStartDefault(node: Int): String {
        val index = (node - 1).coerceAtLeast(0)
        return if (index < defaultPeriodTimes.size) defaultPeriodTimes[index].first.toString()
        else extendedDefaultMinutes(node)?.let { LocalTime.of(it / 60, it % 60).toString() }.orEmpty()
    }

    private fun smartEndDefault(node: Int): String {
        val index = (node - 1).coerceAtLeast(0)
        return if (index < defaultPeriodTimes.size) defaultPeriodTimes[index].second.toString()
        else extendedDefaultMinutes(node)?.plus(45)?.let { LocalTime.of(it / 60, it % 60).toString() }.orEmpty()
    }


    fun isTableNameTaken(
        name: String,
        courseTableNames: List<String>,
        periodTableNames: List<String>,
        excludeCourseTableId: Long? = null,
        courseTableNamesById: Map<Long, String> = emptyMap(),
        excludePeriodTableId: Long? = null,
        periodTableNamesById: Map<Long, String> = emptyMap()
    ): Boolean {
        if (name.isBlank()) return false
        val courseHit = if (excludeCourseTableId != null) {
            courseTableNames.count { it == name } >
                (if (courseTableNamesById[excludeCourseTableId] == name) 1 else 0)
        } else courseTableNames.contains(name)
        val periodHit = if (excludePeriodTableId != null) {
            periodTableNames.count { it == name } >
                (if (periodTableNamesById[excludePeriodTableId] == name) 1 else 0)
        } else periodTableNames.contains(name)
        return courseHit || periodHit
    }

    fun suggestUniqueName(
        base: String,
        courseTableNames: List<String>,
        periodTableNames: List<String>,
        defaultName: String = ""
    ): String {
        val effective = base.ifBlank { defaultName }
        if (!isTableNameTaken(effective, courseTableNames, periodTableNames)) return effective
        var index = 2
        while (isTableNameTaken("$effective$index", courseTableNames, periodTableNames) ||
            isTableNameTaken("$effective($index)", courseTableNames, periodTableNames)
        ) index++
        return "$effective$index"
    }
}
