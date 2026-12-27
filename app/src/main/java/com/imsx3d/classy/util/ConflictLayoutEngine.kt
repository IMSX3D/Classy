package com.imsx3d.classy.util

import com.imsx3d.classy.data.entity.CourseEntity
import java.time.LocalTime

data class ConflictCluster(val day: Int, val courses: List<CourseEntity>)

private data class LayerSortKey(val a: Int, val b: Int, val c: Long) : Comparable<LayerSortKey> {
    override fun compareTo(other: LayerSortKey): Int {
        val x = a.compareTo(other.a); if (x != 0) return x
        val y = b.compareTo(other.b); if (y != 0) return y
        return c.compareTo(other.c)
    }
}

enum class ConflictVariant { NONE, STACK, FOLD, RAIL }

data class LaidOutCourse(
    val course: CourseEntity,
    val zRank: Int,
    val hidden: Boolean,
    val variant: ConflictVariant,
    val chainFront: Boolean = false
)

object ConflictLayoutEngine {

    fun findClusters(courses: List<CourseEntity>, timeJson: String? = null): List<ConflictCluster> {
        return courses.groupBy { it.day }
            .toSortedMap()
            .flatMap { (day, dayCourses) ->
                val sorted = dayCourses.sortedWith(compareBy({ it.startNode }, { it.step }, { it.id }))
                if (timeJson != null) {
                    mergeOverlappingByTime(sorted, timeJson)
                        .filter { it.size >= 2 }
                        .map { ConflictCluster(day, it.sortedWith(primaryComparator)) }
                } else {
                    mergeOverlapping(sorted)
                        .filter { it.size >= 2 }
                        .map { ConflictCluster(day, it.sortedWith(primaryComparator)) }
                }
            }
    }

    private fun mergeOverlappingByTime(sorted: List<CourseEntity>, timeJson: String): List<List<CourseEntity>> {
        if (sorted.isEmpty()) return emptyList()
        val intervals = sorted.map { c -> realIntervalOf(c, timeJson) }
        val clusters = mutableListOf<MutableList<CourseEntity>>(mutableListOf(sorted[0]))
        var currentEnd = intervals[0]?.second ?: (sorted[0].startNode + sorted[0].step - 1).toLong()
        var currentEndIsTime = intervals[0] != null
        for (i in 1 until sorted.size) {
            val c = sorted[i]
            val iv = intervals[i]
            val start: Long
            val end: Long
            val isTime: Boolean
            if (iv != null) {
                start = iv.first; end = iv.second; isTime = true
            } else {
                start = c.startNode.toLong()
                end = (c.startNode + c.step - 1).toLong()
                isTime = false
            }
            val overlaps = if (currentEndIsTime && iv != null) {
                start < currentEnd
            } else if (!currentEndIsTime && iv == null) {
                start <= currentEnd
            } else {
                false
            }
            if (overlaps) {
                clusters.last().add(c)
                if (end > currentEnd) { currentEnd = end; currentEndIsTime = isTime }
            } else {
                clusters.add(mutableListOf(c))
                currentEnd = end
                currentEndIsTime = isTime
            }
        }
        return clusters
    }

    private fun realIntervalOf(c: CourseEntity, timeJson: String): Pair<Long, Long>? {
        val eff = TimeTableUtils.effectiveCourseTime(
            c.isIrregularTime || c.ownTime,
            c.startTime, c.endTime,
            c.startNode, c.step, timeJson
        ) ?: return null
        val s = runCatching { LocalTime.parse(eff.first) }.getOrNull() ?: return null
        val e = runCatching { LocalTime.parse(eff.second) }.getOrNull() ?: return null
        if (!e.isAfter(s)) return null
        return s.toSecondOfDay().toLong() to e.toSecondOfDay().toLong()
    }

    fun primaryOrder(courses: List<CourseEntity>): List<CourseEntity> =
        courses.sortedWith(primaryComparator)

    fun layoutCluster(
        cluster: ConflictCluster,
        style: String,
        topOverrideId: Long? = null,
        maxNode: Int? = null,
        layerOrderOverride: List<Long>? = null
    ): List<LaidOutCourse> {
        val ordered = primaryOrder(cluster.courses)

        val layers = chainGroups(cluster.courses)
        val layerOfId: Map<Long, List<CourseEntity>> =
            layers.flatMap { g -> g.map { it.id to g } }.toMap()
        val hasChainLayer = layers.any { it.size >= 2 }

        val defaultLayerOrder: List<List<CourseEntity>> = layers.sortedBy { g: List<CourseEntity> ->
            val top: CourseEntity = g.maxWith(primaryComparator)
            LayerSortKey(-top.step, top.startNode, top.id)
        }
        val orderedLayers: List<List<CourseEntity>> = when {
            layerOrderOverride != null -> {
                val byRep = defaultLayerOrder.associateBy { g -> g.maxWith(primaryComparator).id }
                val seen = HashSet<Long>()
                val front = layerOrderOverride
                    .mapNotNull { byRep[it] }
                    .filter { seen.add(it.maxWith(primaryComparator).id) }
                    .toMutableList()
                for (g in defaultLayerOrder) if (front.none { it === g }) front.add(g)
                front
            }
            topOverrideId != null && layerOfId.containsKey(topOverrideId) -> {
                val front = layerOfId.getValue(topOverrideId)
                listOf(front) + defaultLayerOrder.filter { it !== front }
            }
            else -> defaultLayerOrder
        }
        val zOrdered: List<CourseEntity> = orderedLayers.flatMap { g -> g.sortedBy { it.startNode } }

        fun nodesOf(course: CourseEntity): IntRange {
            if (maxNode == null) return course.startNode..(course.startNode + course.step - 1)
            val start = maxOf(course.startNode, 1)
            val endIncl = (course.startNode + course.step - 1).coerceAtMost(maxNode)
            return if (start > endIncl) IntRange.EMPTY else start..endIncl
        }

        return zOrdered.mapIndexed { rank, course ->
            val ownNodes = nodesOf(course)
            val ownLayer: List<CourseEntity>? = layerOfId[course.id]
            val isFrontLayer = ownLayer != null && orderedLayers.firstOrNull() === ownLayer
            val foldSinkToDash = style == "fold" &&
                ownLayer != null && !isFrontLayer
            val hidden = if (foldSinkToDash) {
                true
            } else if (hasChainLayer) {
                ownNodes.isEmpty()
            } else if (ownNodes.isEmpty()) {
                true
            } else if (rank == 0) {
                false
            } else {
                val covered = zOrdered.take(rank)
                    .flatMap { nodesOf(it) }
                    .toSet()
                ownNodes.all { it in covered }
            }
            val chainFront = hasChainLayer && ownLayer != null && ownLayer.size >= 2 && isFrontLayer

            val layerCount = layers.size
            LaidOutCourse(
                course = course,
                zRank = rank,
                hidden = hidden,
                variant = if (!hidden) ConflictVariant.NONE
                else variantFor(
                    style, layerCount,
                    chainMode = hasChainLayer && ownLayer!!.size >= 2
                ),
                chainFront = chainFront
            )
        }
    }

    private fun variantFor(
        style: String,
        @Suppress("UNUSED_PARAMETER") clusterSize: Int,
        chainMode: Boolean = false
    ): ConflictVariant = when {
        style == "rail" -> ConflictVariant.RAIL
        chainMode -> if (style == "fold") ConflictVariant.FOLD else ConflictVariant.STACK
        style == "fold" -> ConflictVariant.FOLD
        else -> ConflictVariant.STACK
    }

    fun chainGroups(courses: List<CourseEntity>): List<List<CourseEntity>> {
        if (courses.isEmpty()) return emptyList()

        val remaining = courses.toMutableList()
        val layers = mutableListOf<List<CourseEntity>>()

        while (remaining.isNotEmpty()) {
            val sorted = remaining.sortedWith(compareBy({ it.startNode }, { it.step }, { it.id }))
            val layer = mutableListOf<CourseEntity>()
            var currentEnd = -1
            for (c in sorted) {
                val start = c.startNode
                val inclEnd = c.startNode + c.step - 1
                if (start > currentEnd) {
                    layer.add(c)
                    currentEnd = inclEnd
                }
            }
            layers.add(layer.sortedBy { it.startNode })
            remaining.removeAll { c -> layer.any { it.id == c.id } }
        }

        return layers
    }

    private val primaryComparator =
        compareByDescending<CourseEntity> { it.step }
            .thenBy { it.startNode }
            .thenBy { it.id }

    internal fun mergeOverlapping(sorted: List<CourseEntity>): List<List<CourseEntity>> {
        if (sorted.isEmpty()) return emptyList()
        val clusters = mutableListOf<MutableList<CourseEntity>>(mutableListOf(sorted[0]))
        var currentEnd = sorted[0].startNode + sorted[0].step - 1
        for (c in sorted.drop(1)) {
            if (c.startNode <= currentEnd) {
                clusters.last().add(c)
                currentEnd = maxOf(currentEnd, c.startNode + c.step - 1)
            } else {
                clusters.add(mutableListOf(c))
                currentEnd = c.startNode + c.step - 1
            }
        }
        return clusters
    }


    data class WeekLaneSegment(
        val course: CourseEntity,
        val lane: Int,
        val laneCount: Int
    )

    fun weekLaneSegments(courses: List<CourseEntity>): List<WeekLaneSegment> {
        if (courses.isEmpty()) return emptyList()
        val out = mutableListOf<WeekLaneSegment>()

        for ((day, dayCourses) in courses.groupBy { it.day }) {
            val sorted = dayCourses.sortedWith(compareBy({ it.startNode }, { it.step }, { it.id }))
            val regions = mergeOverlapping(sorted)
            for (region in regions) {
                if (region.size < 2) {
                    for (c in region) out.add(WeekLaneSegment(c, 0, 1))
                    continue
                }
                val lanes = chainGroups(region)
                for ((laneIdx, lane) in lanes.withIndex()) {
                    for (c in lane) out.add(WeekLaneSegment(c, laneIdx, lanes.size))
                }
            }
        }
        return out
    }

    data class WeekLaneRow(
        val courses: List<CourseEntity>,
        val laneOf: Map<Long, Int>,
        val laneCount: Int
    )

    fun weekLaneRows(courses: List<CourseEntity>): List<WeekLaneRow> =
        weekLaneRows(courses, null)

    fun weekLaneRows(courses: List<CourseEntity>, timeJson: String?): List<WeekLaneRow> {
        if (courses.isEmpty()) return emptyList()
        val prepared = if (timeJson == null) courses else courses.map { it.normalizeNode(timeJson) }
        val rows = mutableListOf<WeekLaneRow>()

        for ((day, dayCourses) in prepared.groupBy { it.day }) {
            val sorted = dayCourses.sortedWith(compareBy({ it.startNode }, { it.step }, { it.id }))
            val regions = if (timeJson != null) {
                mergeOverlappingByTime(sorted, timeJson)
            } else {
                mergeOverlapping(sorted)
            }
            for (region in regions) {
                if (region.size < 2) {
                    for (c in region) rows.add(WeekLaneRow(listOf(c), emptyMap(), 1))
                    continue
                }
                val lanes = chainGroups(region)
                val laneOf = HashMap<Long, Int>(region.size)
                for ((laneIdx, lane) in lanes.withIndex()) {
                    for (c in lane) laneOf[c.id] = laneIdx
                }
                rows.add(WeekLaneRow(region.sortedBy { it.startNode }, laneOf, lanes.size))
            }
        }
        return rows.sortedBy { it.courses.first().startNode }
    }


    data class GridLaneRect(
        val course: CourseEntity,
        val laneStartFraction: Float,
        val laneWidthFraction: Float
    )

    fun gridDayLanes(courses: List<CourseEntity>): List<GridLaneRect> =
        gridDayLanes(courses, null)

    fun gridDayLanes(courses: List<CourseEntity>, timeJson: String?): List<GridLaneRect> {
        if (courses.isEmpty()) return emptyList()
        val out = mutableListOf<GridLaneRect>()
        val prepared = if (timeJson == null) courses else courses.map { it.normalizeNode(timeJson) }
        val sorted = prepared.sortedWith(compareBy({ it.startNode }, { it.step }, { it.id }))
        val regions = if (timeJson != null) mergeOverlappingByTime(sorted, timeJson) else mergeOverlapping(sorted)
        for (region in regions) {
            if (region.size < 2) {
                for (c in region) out.add(GridLaneRect(c, 0f, 1f))
                continue
            }
            val lanes = chainGroups(region)
            val w = 1f / lanes.size
            for ((laneIdx, lane) in lanes.withIndex()) {
                for (c in lane) out.add(GridLaneRect(c, laneIdx * w, w))
            }
        }
        return out.sortedBy { it.course.startNode }
    }

    fun daysExceedingTwoLanes(courses: List<CourseEntity>): Set<Int> {
        return courses.groupBy { it.day }.filterValues { dayCourses ->
            val sorted = dayCourses.sortedBy { it.startNode }
            val weeks = sorted.minOf { it.startWeek }..sorted.maxOf { it.endWeek }
            weeks.any { week -> hasThreeConcurrentCourses(sorted, week) }
        }.keys
    }

    private fun hasThreeConcurrentCourses(sorted: List<CourseEntity>, week: Int): Boolean {
        val activeEnds = mutableListOf<Long>()
        for (course in sorted) {
            if (!course.inWeek(week) || course.step <= 0) continue
            // End nodes are exclusive. Keep duplicate ends for distinct unsaved courses.
            activeEnds.removeAll { it <= course.startNode }
            if (activeEnds.size == 2) return true
            activeEnds.add(course.startNode.toLong() + course.step)
        }
        return false
    }

    fun conflictClusterKey(anchor: CourseEntity): String =
        "${anchor.day}:${anchor.startNode}:${anchor.step}"


    fun defaultLayerIdOrder(courses: List<CourseEntity>): List<Long> =
        orderedDefaultLayers(courses).map { it.maxWith(primaryComparator).id }

    private fun orderedDefaultLayers(courses: List<CourseEntity>): List<List<CourseEntity>> =
        chainGroups(courses)
            .sortedBy { g -> g.maxWith(primaryComparator).let { LayerSortKey(-it.step, it.startNode, it.id) } }

    fun overrideAwareLayerOrder(courses: List<CourseEntity>, topRepId: Long?): List<Long> {
        val defaultOrder = defaultLayerIdOrder(courses)
        if (topRepId == null || topRepId !in defaultOrder) return defaultOrder
        return listOf(topRepId) + defaultOrder.filter { it != topRepId }
    }

    fun hiddenLayerCount(layerCount: Int): Int = (layerCount - 2).coerceAtLeast(0)

    fun memberToLayerRep(courses: List<CourseEntity>): Map<Long, Long> {
        val out = HashMap<Long, Long>(courses.size)
        for (layer in orderedDefaultLayers(courses)) {
            val rep = layer.maxWith(primaryComparator).id
            for (c in layer) out[c.id] = rep
        }
        return out
    }

    fun applyLayerRotation(baselineOrder: List<Long>, steps: Int): List<Long> {
        if (baselineOrder.size < 2 || steps % baselineOrder.size == 0) return baselineOrder
        val k = ((steps % baselineOrder.size) + baselineOrder.size) % baselineOrder.size
        return baselineOrder.drop(k) + baselineOrder.take(k)
    }

    fun conflictClusterKey(cluster: ConflictCluster): String =
        conflictClusterKey(cluster.courses.first())

    fun pruneConflictDefaultTop(
        stored: Map<String, Long>,
        currentCourses: List<CourseEntity>,
        timeJson: String? = null
    ): Map<String, Long> {
        if (stored.isEmpty() || currentCourses.isEmpty()) return emptyMap()
        val liveIds = currentCourses.map { it.id }.toSet()
        val liveKeys = findClusters(currentCourses, timeJson).mapTo(mutableSetOf()) { conflictClusterKey(it) }
        return stored.filterKeys { key -> key in liveKeys }
            .filterValues { repId -> repId in liveIds }
    }
}