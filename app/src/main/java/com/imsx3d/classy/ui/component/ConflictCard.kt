package com.imsx3d.classy.ui.component

import com.imsx3d.classy.ui.classy.ClassyShapes
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.glasenseM3Scheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.GridCourseInfo
import com.imsx3d.classy.util.ConflictCluster
import com.imsx3d.classy.util.ConflictLayoutEngine
import com.imsx3d.classy.util.ConflictVariant
import com.imsx3d.classy.util.CourseColorUtil
import com.imsx3d.classy.util.CourseDisplayUtil
import com.imsx3d.classy.util.CompletedGridMode
import com.imsx3d.classy.util.LaidOutCourse

fun layoutFor(
    courses: List<CourseEntity>,
    style: String,
    topOverrideId: Long? = null
): List<LaidOutCourse> =
    ConflictLayoutEngine.findClusters(courses).flatMap { cluster ->
        ConflictLayoutEngine.layoutCluster(cluster, style, topOverrideId)
    }

sealed class CourseDrawItem {
    data class Card(val laid: LaidOutCourse) : CourseDrawItem()
    data class Mark(val hiddenCourseId: Long, val variant: ConflictVariant) : CourseDrawItem()
}

private data class ConflictTitleProbe(val name: String,val sub: String,val width: Int,val height: Int)


private const val MARK_SQUARE_DP = 16f

private const val MARK_HIT_PAD_DP = 20f

internal const val STACK_OFFSET_DP = 8f

private const val FOLD_SIZE_DP = 16f

private const val FOLD_FLAP_CORNER_DP = 6f

internal const val RAIL_INSET_DP = 10f

private const val BADGE_SIZE_DP = 14f
private const val BADGE_FONT_SP = 8

private const val CARD_CORNER_DP = 12f

private const val CARD_BORDER_DP = 1f

private const val DASH_LEN_DP = 4f
private const val DASH_GAP_DP = 3f

internal fun conflictBorderColor(base: Color): Color =
    if (base.luminance() > 0.5f) lerp(base, Color.Black, 0.35f)
    else lerp(base, Color.White, 0.45f)

internal fun conflictTitleNeedsSummary(name: String, visibleEnd: Int): Boolean =
    name.codePointCount(0, visibleEnd.coerceIn(0, name.length)) <
        minOf(4, name.codePointCount(0, name.length))

private fun foldFlapColor(topColor: Color): Color = lerp(topColor, Color.Black, 0.28f)

private class FoldCutShape(
    private val fold: Dp,
    private val corner: Dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val f = with(density) { fold.toPx() }
        val r = with(density) { corner.toPx() }
        val outline = Path().apply {
            addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r, r)))
        }
        val cut = Path().apply {
            moveTo(size.width - f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, f)
            close()
        }
        outline.op(outline, cut, PathOperation.Difference)
        return Outline.Generic(outline)
    }
}

fun markHitArea(
    variant: ConflictVariant,
    cardWidth: Float,
    cardHeight: Float,
    railWidth: Float = RAIL_INSET_DP,
    railSegmentHeight: Float = cardHeight
): Pair<Float, Float> = when (variant) {
    ConflictVariant.STACK, ConflictVariant.FOLD, ConflictVariant.RAIL -> {
        val side = (MARK_SQUARE_DP + MARK_HIT_PAD_DP)
            .coerceAtMost(cardWidth).coerceAtMost(cardHeight)
        side to side
    }
    ConflictVariant.NONE -> 0f to 0f
}

internal fun foldSwitchHitArea(
    variant: ConflictVariant,
    cardWidth: Float,
    cardHeight: Float,
    foldSize: Float = FOLD_SIZE_DP
): Pair<Float, Float> = when (variant) {
    ConflictVariant.FOLD -> {
        val side = (foldSize + MARK_HIT_PAD_DP)
            .coerceAtMost(cardWidth).coerceAtMost(cardHeight)
        side to side
    }
    else -> 0f to 0f
}

internal fun clusterForm(
    style: String,
    firstHiddenVariant: ConflictVariant?,
    foldEligible: Boolean = false
): ConflictVariant = when {
    firstHiddenVariant != null -> firstHiddenVariant
    style == "rail" -> ConflictVariant.RAIL
    style == "fold" && foldEligible -> ConflictVariant.FOLD
    else -> ConflictVariant.STACK
}

internal data class ConflictRect(val x: Dp, val y: Dp, val width: Dp, val height: Dp)

internal fun conflictShowBadge(layerCount: Int, hiddenCount: Int): Boolean =
    layerCount >= 3 && hiddenCount > 0

internal fun conflictCardRect(
    startNode: Int,
    ownRows: Int,
    isTop: Boolean,
    form: ConflictVariant,
    colW: Dp,
    rowH: Dp,
    gapH: Dp,
    minStart: Int,
    topInset: Dp = AppPrefs.CONFLICT_TOP_INSET_DEFAULT.dp
): ConflictRect {
    val ownH = rowH * ownRows.coerceAtLeast(1) - gapH
    val y = rowH * (startNode - minStart)
    return conflictCardRectFrac(
        startRowFrac = startNode.toFloat(),
        ownRowsFrac = ownRows.coerceAtLeast(1).toFloat(),
        isTop = isTop, form = form,
        colW = colW, rowH = rowH, gapH = gapH, minStartRow = minStart.toFloat(),
        topInset = topInset
    )
}

internal fun conflictCardRectFrac(
    startRowFrac: Float,
    ownRowsFrac: Float,
    isTop: Boolean,
    form: ConflictVariant,
    colW: Dp,
    rowH: Dp,
    gapH: Dp,
    minStartRow: Float,
    topInset: Dp = AppPrefs.CONFLICT_TOP_INSET_DEFAULT.dp,
    spanDpOf: ((fromRow: Float, toRow: Float) -> Dp)? = null
): ConflictRect {
    val ownSpanDp = (spanDpOf?.invoke(startRowFrac, startRowFrac + ownRowsFrac) ?: rowH * ownRowsFrac)
        .coerceAtLeast(rowH * 0.3f)
    val ownH = ownSpanDp - gapH
    val y = spanDpOf?.invoke(minStartRow, startRowFrac) ?: rowH * (startRowFrac - minStartRow)
    return when {
        isTop && form == ConflictVariant.STACK ->
            ConflictRect(0.dp, y, colW - topInset, ownH - topInset)
        isTop && form == ConflictVariant.RAIL ->
            ConflictRect(0.dp, y, colW - topInset, ownH)
        !isTop && form == ConflictVariant.STACK -> {
            val h = ownH - topInset
            ConflictRect(topInset, y + ownH - h, colW - topInset, h)
        }
        else -> ConflictRect(0.dp, y, colW, ownH)
    }
}

internal fun conflictMarkRect(
    startNode: Int,
    ownRows: Int,
    form: ConflictVariant,
    colW: Dp,
    rowH: Dp,
    gapH: Dp,
    minStart: Int,
    clusterH: Dp,
    topInset: Dp = AppPrefs.CONFLICT_TOP_INSET_DEFAULT.dp
): ConflictRect = conflictMarkRectFrac(
    startRowFrac = startNode.toFloat(),
    ownRowsFrac = ownRows.coerceAtLeast(1).toFloat(),
    form = form,
    colW = colW, rowH = rowH, gapH = gapH, minStartRow = minStart.toFloat(),
    clusterH = clusterH, topInset = topInset
)

internal fun conflictMarkRectFrac(
    startRowFrac: Float,
    ownRowsFrac: Float,
    form: ConflictVariant,
    colW: Dp,
    rowH: Dp,
    gapH: Dp,
    minStartRow: Float,
    clusterH: Dp,
    @Suppress("UNUSED_PARAMETER") topInset: Dp = AppPrefs.CONFLICT_TOP_INSET_DEFAULT.dp,
    spanDpOf: ((fromRow: Float, toRow: Float) -> Dp)? = null
): ConflictRect {
    val ownH = (spanDpOf?.invoke(startRowFrac, startRowFrac + ownRowsFrac) ?: rowH * ownRowsFrac)
        .coerceAtLeast(rowH * 0.3f) - gapH
    val y = spanDpOf?.invoke(minStartRow, startRowFrac) ?: rowH * (startRowFrac - minStartRow)
    return when (form) {
        ConflictVariant.STACK, ConflictVariant.RAIL -> {
            val side = (MARK_SQUARE_DP.dp + MARK_HIT_PAD_DP.dp)
                .coerceAtMost(colW).coerceAtMost(ownH)
            ConflictRect(colW - side, y + ownH - side, side, side)
        }
        else -> ConflictRect(0.dp, 0.dp, 0.dp, 0.dp)
    }
}

fun overlayMarkOrder(laid: List<LaidOutCourse>): List<CourseDrawItem> {
    if (laid.isEmpty()) return emptyList()
    val top = laid.firstOrNull { it.zRank == 0 } ?: laid.first()
    val others = laid.filter { it !== top }.sortedByDescending { it.zRank }
    val marks = laid.filter { it.hidden }.sortedBy { it.zRank }
        .map { CourseDrawItem.Mark(it.course.id, it.variant) }
    return others.map { CourseDrawItem.Card(it) } +
        listOf(CourseDrawItem.Card(top)) + marks
}

@Composable
fun ConflictClusterCard(
    cluster: ConflictCluster,
    style: String,
    topOverrideId: Long?,
    onPickTop: (Long?) -> Unit,
    onCourseClick: (CourseEntity) -> Unit,
    courseGesture: (CourseEntity) -> Modifier = { Modifier },
    colW: Dp,
    rowH: Dp,
    maxNode: Int,
    timeW: Dp,
    gapW: Dp,
    gapH: Dp,
    timeSlots: List<com.imsx3d.classy.ui.component.TimeSlot> = emptyList(),
    spanDpOf: ((Float, Float) -> Dp)? = null,
    isGrey: Boolean,
    rotationStep: Int? = null,
    onRotate: () -> Unit = {},
    onPickFromBadge: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    previewViewport: ClosedRange<Dp>? = null,
) {
    val palette = SleepyTheme.palette
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val cardShape = SleepyTheme.shapes.medium
    val switchSources = remember(cluster.courses.map { it.id }) {
        cluster.courses.associate { it.id to MutableInteractionSource() }
    }
    val foldSwitchSource = remember { MutableInteractionSource() }
    val foldPressed by foldSwitchSource.collectIsPressedAsState()


    val baselineOrderIds: List<Long> = remember(cluster, topOverrideId) {
        ConflictLayoutEngine.overrideAwareLayerOrder(cluster.courses, topOverrideId)
    }
    val layerRepIdOfCourse: Map<Long, Long> = remember(cluster) {
        ConflictLayoutEngine.memberToLayerRep(cluster.courses)
    }
    val clusterLayerCount = baselineOrderIds.size
    val rotationActive = clusterLayerCount >= 3 && rotationStep != null && rotationStep > 0
    val rotationLayerOrder: List<Long>? = if (rotationActive) {
        ConflictLayoutEngine.applyLayerRotation(baselineOrderIds, rotationStep)
    } else null

    val laid = ConflictLayoutEngine.layoutCluster(
        cluster, style, topOverrideId, maxNode, layerOrderOverride = rotationLayerOrder
    )

    val slotIndexOfCached: (Int) -> Int = if (timeSlots.isEmpty()) {
        { node -> if (node in 1..maxNode) node - 1 else -1 }
    } else {
        { node -> timeSlots.indexOfFirst { it.nodeStart == node } }
    }
    val drawList = laid.filter { slotIndexOfCached(it.course.startNode) >= 0 }
    if (drawList.isEmpty()) return

    val layerCount = clusterLayerCount
    val rotationSource = remember { MutableInteractionSource() }
    fun switchSourceOf(id: Long) = if (layerCount >= 3) rotationSource else switchSources.getValue(id)
    val hiddenLayerN = ConflictLayoutEngine.hiddenLayerCount(layerCount)
    val showBadge = conflictShowBadge(layerCount, hiddenLayerN)
    var showPicker by rememberSaveable { mutableStateOf(false) }

    val drawOrder = overlayMarkOrder(drawList)

    val topLaid = drawList.firstOrNull { it.zRank == 0 } ?: drawList.first()
    val topCourse = topLaid.course
    val hiddenItems = drawList.filter { it.hidden }
    val railOthers = drawList.filter { it.zRank != 0 }

    val topLayer = remember(cluster) {
        ConflictLayoutEngine.chainGroups(cluster.courses).firstOrNull() ?: emptyList()
    }
    val foldEligible = drawList.isNotEmpty() && topLayer.size >= 2
    val form = clusterForm(style, hiddenItems.firstOrNull()?.variant, foldEligible)

    val groupRowsForCard = cluster.courses
    val slots = com.imsx3d.classy.util.LocalCourseColorSlots.current
    val appearance = AppPrefs.getCourseAppearance(context)
    val dark = CourseColorUtil.isPaletteDark(palette)
    val gridModes = LocalCompletedGridMode.current
    val courseSkins = groupRowsForCard.associate { course ->
        val knownHoliday = LocalCourseHoliday.current(course)
        val source = courseCardSource(course,groupRowsForCard,appearance,dark,slots[CourseColorUtil.colorSeed(course)])
        course.id to rememberCourseCardSkin(appearance,source,course,dark,
            isGrey && !knownHoliday,
            isGrey && knownHoliday,groupRowsForCard)
    }
    fun courseColorOf(course: CourseEntity): Color = courseSkins.getValue(course.id).fill
    val courseById = drawList.associateBy { it.course.id }

    val fracRowsOf: Map<Long, Pair<Float, Float>?> = remember(drawList, timeSlots) {
        drawList.associate { laidItem ->
            val c = laidItem.course
            c.id to (if (c.ownTime && c.startTime.isNotBlank() && c.endTime.isNotBlank()) {
                com.imsx3d.classy.util.TimeTableUtils.timeToFractionalRows(c.startTime, c.endTime, timeSlots)
            } else null)
        }
    }
    val rowGeomOf: Map<Long, Pair<Float, Float>> = drawList.associate { laidItem ->
        val c = laidItem.course
        val frac = fracRowsOf[c.id]
        if (frac != null) {
            c.id to (frac.first to (frac.second - frac.first))
        } else {
            val sIdx = slotIndexOfCached(c.startNode)
            val maxStep = if (sIdx < 0) c.step.coerceAtLeast(1)
                else (timeSlots.size - sIdx).coerceAtLeast(1)
            val rows = c.step.coerceAtLeast(1).coerceAtMost(maxStep)
            c.id to (sIdx.toFloat() to rows.toFloat())
        }
    }

    val baseRowFrac = rowGeomOf[cluster.courses.first().id]?.first
        ?: slotIndexOfCached(cluster.courses.first().startNode).coerceAtLeast(0).toFloat()
    val minStartRow = drawList.minOf { rowGeomOf[it.course.id]?.first ?: 0f }
    val maxEndRow = drawList.maxOf {
        val g = rowGeomOf[it.course.id] ?: (0f to 1f)
        g.first + g.second
    }
    val clusterH = (spanDpOf?.invoke(minStartRow, maxEndRow) ?: rowH * (maxEndRow - minStartRow)) - gapH
    val clusterYOffset = spanDpOf?.invoke(minStartRow, baseRowFrac) ?: rowH * (minStartRow - baseRowFrac)
    if (previewViewport != null && (clusterYOffset < previewViewport.start ||
            clusterYOffset + clusterH > previewViewport.endInclusive)) return

    fun cardYOf(course: CourseEntity) = spanDpOf?.invoke(
        minStartRow, rowGeomOf[course.id]?.first ?: 0f
    ) ?: rowH * ((rowGeomOf[course.id]?.first ?: 0f) - minStartRow)
    fun cardHOf(courseId: Long): Dp {
        val g = rowGeomOf[courseId] ?: (0f to 1f)
        return (spanDpOf?.invoke(g.first, g.first + g.second) ?: rowH * g.second)
            .coerceAtLeast(rowH * 0.3f) - gapH
    }

    val topInset = when (form) {
        ConflictVariant.RAIL -> AppPrefs.getConflictRailInset(context)
        else -> AppPrefs.getConflictStackInset(context)
    }.dp
    val foldSize = AppPrefs.getConflictFoldSize(context)
    val foldSizeDp = foldSize.dp

    val layerOfId: Map<Long, Int> = remember(cluster) {
        ConflictLayoutEngine.chainGroups(cluster.courses)
            .flatMapIndexed { gi, g -> g.map { it.id to gi } }.toMap()
    }
    val layerRepId: Map<Int, Long> = remember(cluster) {
        ConflictLayoutEngine.chainGroups(cluster.courses)
            .mapIndexed { gi, g -> gi to (layerRepIdOfCourse[g.first().id] ?: g.first().id) }
            .toMap()
    }
    fun layerRepOf(courseId: Long): Long? =
        layerOfId[courseId]?.let { gi -> layerRepId[gi] }

    fun switchTap() = onRotate()

    val chainStripActive = topLaid.chainFront

    fun rectOf(course: CourseEntity, isFront: Boolean): ConflictRect {
        val g = rowGeomOf[course.id] ?: (0f to 1f)
        return conflictCardRectFrac(
            startRowFrac = g.first,
            ownRowsFrac = g.second,
            isTop = isFront,
            form = form,
            colW = colW, rowH = rowH, gapH = gapH, minStartRow = minStartRow,
            topInset = topInset,
            spanDpOf = spanDpOf
        )
    }

    val cellH = clusterH

    val measurer = LocalCourseTextMeasurer.current ?: rememberTextMeasurer()
    val density = LocalDensity.current
    val titleStyle = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.SemiBold, lineHeight = 15.sp)
    val alias = AppPrefs.isGridUseAlias(context)
    val subInfo = AppPrefs.getGridSubInfo(context)
    val summaryInputs=drawList.map {item ->
        val rect = rectOf(item.course, item.chainFront || item.zRank == 0)
        val width = with(density) { (rect.width - 12.dp).roundToPx() }.coerceAtLeast(0)
        val height = with(density) { (rect.height - 12.dp).roundToPx() }.coerceAtLeast(0)
        val name = CourseDisplayUtil.displayName(item.course, alias)
        val sub = GridCourseInfo.from(subInfo).fields(item.course.room, item.course.teacher).first
        ConflictTitleProbe(name,sub,width,height)
    }
    val infoStyle=MaterialTheme.typography.labelSmall
    val summaryLayout:(androidx.compose.ui.text.TextMeasurer)->Boolean = { worker -> summaryInputs.any { (name,sub,width,height) ->
        val subHeight = if (sub.isBlank()) 0 else worker.measure(AnnotatedString(sub),
            infoStyle, maxLines = 2, overflow = TextOverflow.Ellipsis,
            constraints = Constraints(maxWidth = width, maxHeight = height)).size.height
        val title = worker.measure(AnnotatedString(name), titleStyle, maxLines = 6,
            overflow = TextOverflow.Ellipsis,
            constraints = Constraints(maxWidth = width, maxHeight = (height - subHeight).coerceAtLeast(0)))
        val visibleEnd = if (title.size.height == 0 || title.lineCount == 0) 0
            else title.getLineEnd(title.lineCount - 1, visibleEnd = true)
        conflictTitleNeedsSummary(name, visibleEnd)
    } }
    val summary: Boolean? = if(LocalCourseGridPage.current!=null) {
        val result by rememberGridPageText(Triple(summaryInputs,titleStyle,infoStyle),summaryLayout)
        result
    } else summaryLayout(measurer)
    var showSummaryDetails by rememberSaveable { mutableStateOf(false) }
    val readOnly = LocalCourseGridReadOnly.current
    if(summary==null) return
    if (summary) {
        val review = if (com.imsx3d.classy.BuildConfig.DEBUG) LocalConflictReview.current else null
        if (review != null && review != ConflictReview.MainCourse) ConflictReviewCard(review, drawList.map { it.course }, courseSkins,
            modifier.width(colW).height(clusterH).offset(y = clusterYOffset), isGrey,
            onClick = { if (!readOnly) showSummaryDetails = true })
        else MainConflictCourseCard(drawList.map { it.course }, groupRowsForCard, courseSkins,
            modifier.width(colW).height(clusterH).offset(y = clusterYOffset), isGrey,
            onClick = { if (!readOnly) showSummaryDetails = true })
        if (!readOnly && showSummaryDetails) ConflictCoursePickerDialog(
            courses = drawList.map { it.course }, layerRepIdOfCourse = layerRepIdOfCourse,
            topRepId = -1L, details = true,
            onDismiss = { showSummaryDetails = false },
            onPick = { id ->
                showSummaryDetails = false
                drawList.firstOrNull { it.course.id == id }?.let { onCourseClick(it.course) }
            })
        return
    }

    Box(
        modifier = modifier
            .width(colW)
            .height(clusterH)
            .offset(y = clusterYOffset)
            .hideCompletedGrid(if (cluster.courses.all { gridModes(it) == CompletedGridMode.Hide })
                CompletedGridMode.Hide else CompletedGridMode.Off)
    ) {
        drawOrder.forEach { item ->
            when (item) {
                is CourseDrawItem.Card -> {
                    val course = item.laid.course
                    val isFrontCard = item.laid.chainFront || item.laid.zRank == 0
                    val cardIsFolded = form == ConflictVariant.FOLD &&
                        (item.laid.chainFront || item.laid.zRank == 0)
                    val memberShape = if (cardIsFolded && item.laid.hidden.not()) {
                        remember(foldSizeDp) { FoldCutShape(foldSizeDp, CARD_CORNER_DP.dp) }
                    } else cardShape

                    if (gridModes(course) == CompletedGridMode.Hide) {
                        val r = rectOf(course, isFrontCard)
                        Box(Modifier.offset(r.x, r.y).size(r.width, r.height)
                            .noRippleClickable { onCourseClick(course) }
                            .semantics { contentDescription = CourseDisplayUtil.displayName(course, alias) })
                        return@forEach
                    }

                    if (isFrontCard) {
                        val topRect = rectOf(course, isFront = true)
                        ConflictCourseCard(
                            course = course,
                            onClick = { onCourseClick(course) },
                            modifier = Modifier
                                .offset(x = topRect.x, y = topRect.y)
                                .width(topRect.width)
                                .height(topRect.height)
                                .then(courseGesture(course)),
                            isGrey = isGrey,
                            shape = memberShape,
                            groupRows = groupRowsForCard
                        )
                    } else {
                        val r = rectOf(course, isFront = false)
                        if (form == ConflictVariant.FOLD && item.laid.hidden) {
                            Box(
                                modifier = Modifier
                                    .offset(x = r.x, y = r.y)
                                    .width(r.width)
                                    .height(r.height)
                                    .padding(2.dp)
                                    .clip(cardShape)
                                    .conflictSwitchClickable(foldSwitchSource, paint = true) {
                                        if (layerCount >= 3) switchTap() else onPickTop(layerRepOf(course.id) ?: course.id)
                                    }
                            )
                            return@forEach
                        }
                        Box(
                            modifier = Modifier
                                .offset(x = r.x, y = r.y)
                                .width(r.width)
                                .height(r.height)
                        ) {
                            ConflictCourseCard(
                                course = course,
                                onClick = { if (layerCount >= 3) switchTap() else onPickTop(layerRepOf(course.id) ?: course.id) },
                                modifier = Modifier.fillMaxSize().then(courseGesture(course)),
                                isGrey = isGrey,
                                shape = cardShape,
                                switchSource = switchSourceOf(course.id),
                                groupRows = groupRowsForCard
                            )
                        }
                    }
                }
                is CourseDrawItem.Mark -> {
                    val hiddenCourse = courseById[item.hiddenCourseId]?.course ?: return@forEach
                    if (gridModes(hiddenCourse) == CompletedGridMode.Hide) return@forEach
                    if (item.variant == ConflictVariant.NONE) return@forEach
                    when (item.variant) {
                        ConflictVariant.STACK -> {
                            val g = rowGeomOf[hiddenCourse.id] ?: (0f to 1f)
                            val hit = conflictMarkRectFrac(
                                startRowFrac = g.first,
                                ownRowsFrac = g.second,
                                form = ConflictVariant.STACK,
                                colW = colW, rowH = rowH, gapH = gapH,
                                minStartRow = minStartRow, clusterH = cellH,
                                topInset = topInset,
                                spanDpOf = spanDpOf
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = hit.x, y = hit.y)
                                    .width(hit.width)
                                    .height(hit.height)
                                    .conflictSwitchClickable(switchSourceOf(hiddenCourse.id)) {
                                        if (layerCount >= 3) switchTap() else onPickTop(layerRepOf(item.hiddenCourseId) ?: item.hiddenCourseId)
                                    }
                            )
                        }
                        ConflictVariant.FOLD -> {
                            val hit = foldSwitchHitArea(
                                ConflictVariant.FOLD, colW.value, cellH.value, foldSize
                            ).let { (w, h) -> w.dp.coerceAtMost(colW) to h.dp.coerceAtMost(cellH) }
                            Box(
                                modifier = Modifier
                                    .offset(x = colW - hit.first, y = cardYOf(topCourse))
                                    .width(hit.first)
                                    .height(hit.second)
                                    .conflictSwitchClickable(foldSwitchSource) {
                                        if (layerCount >= 3) switchTap() else onPickTop(layerRepOf(item.hiddenCourseId) ?: item.hiddenCourseId)
                                    }
                            )
                        }
                        ConflictVariant.RAIL -> {
                            val g = rowGeomOf[hiddenCourse.id] ?: (0f to 1f)
                            val hit = conflictMarkRectFrac(
                                startRowFrac = g.first,
                                ownRowsFrac = g.second,
                                form = ConflictVariant.STACK,
                                colW = colW, rowH = rowH, gapH = gapH,
                                minStartRow = minStartRow, clusterH = cellH,
                                topInset = topInset,
                                spanDpOf = spanDpOf
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = hit.x, y = hit.y)
                                    .width(hit.width)
                                    .height(hit.height)
                                    .conflictSwitchClickable(switchSourceOf(hiddenCourse.id)) {
                                        if (layerCount >= 3) switchTap() else onPickTop(layerRepOf(item.hiddenCourseId) ?: item.hiddenCourseId)
                                    }
                            )
                        }
                        ConflictVariant.NONE -> Unit
                    }
                }
            }
        }

        if (form == ConflictVariant.FOLD) {
            val flapHosts: List<CourseEntity> = if (chainStripActive) {
                drawList.filter { (it.chainFront && !it.hidden) || it.zRank == 0 }.map { it.course }
            } else listOf(topCourse)
            val nextLayerIndex = layerRepId.keys.sorted().getOrNull(1)
            val switchTarget = nextLayerIndex?.let { layerRepId[it] }
            val markPresent = hiddenItems.isNotEmpty()
            flapHosts.forEach { host ->
                if(gridModes(host)!=CompletedGridMode.Hide) GridPageCanvas(
                    pass = 1,
                    inputs = listOf(courseColorOf(host), foldPressed),
                    modifier = Modifier
                        .offset(
                            x = colW - foldSizeDp - 2.dp,
                            y = cardYOf(host) + 2.dp
                        )
                        .size(foldSizeDp).hideCompletedGrid(gridModes(host))
                ) {
                    val f = size.width
                    val c = FOLD_FLAP_CORNER_DP.dp.toPx()
                    val flap = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(f, f)
                        lineTo(c, f)
                        quadraticTo(0f, f, 0f, f - c)
                        close()
                    }
                    drawPath(flap, foldFlapColor(courseColorOf(host)))
                    if (foldPressed) {
                        drawPath(flap, colors.onSurface.copy(alpha = if (foldPressed) 0.08f else 0.06f))
                    }
                }
                if (!markPresent && switchTarget != null && gridModes(host) != CompletedGridMode.Hide) {
                    val hit = foldSwitchHitArea(
                        ConflictVariant.FOLD, colW.value, cellH.value, foldSize
                    ).let { (w, h) -> w.dp.coerceAtMost(colW) to h.dp.coerceAtLeast(0.dp).coerceAtMost(cellH) }
                    Box(
                        modifier = Modifier
                            .offset(
                                x = colW - hit.first,
                                y = cardYOf(host)
                            )
                            .width(hit.first)
                            .height(hit.second)
                            .conflictSwitchClickable(foldSwitchSource) { if (layerCount >= 3) switchTap() else onPickTop(switchTarget) }
                    )
                }
            }
        }

        if (form == ConflictVariant.FOLD) {
            hiddenItems.forEach { hid ->
                if(gridModes(hid.course)==CompletedGridMode.Hide) return@forEach
                val hidH = cardHOf(hid.course.id)
                DashOutline(
                    color = conflictBorderColor(courseColorOf(hid.course)),
                    modifier = Modifier
                        .offset(
                            x = 2.dp,
                            y = cardYOf(hid.course) + 2.dp
                        )
                        .size(width = colW - 4.dp, height = hidH - 4.dp).hideCompletedGrid(gridModes(hid.course))
                )
            }
        }


        if (showBadge && cluster.courses.any {gridModes(it)!=CompletedGridMode.Hide}) {
            val styleIsFold = form == ConflictVariant.FOLD
            ConflictBadge(
                hiddenCount = hiddenLayerN,
                onClick = { if (!readOnly) showPicker = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(
                        x = if (styleIsFold) -(foldSizeDp + 4.dp) else -2.dp,
                        y = 2.dp
                    )
            )
        }
    }

    if (showPicker) {
        ConflictCoursePickerDialog(
            courses = drawList.map { it.course },
            layerRepIdOfCourse = layerRepIdOfCourse,
            topRepId = (rotationLayerOrder ?: baselineOrderIds).first(),
            onDismiss = { showPicker = false },
            onPick = { id ->
                showPicker = false
                if (clusterLayerCount >= 3) {
                    val repId = layerRepIdOfCourse[id] ?: id
                    val target = baselineOrderIds.indexOf(repId)
                    if (target >= 0) onPickFromBadge(target)
                } else {
                    onPickTop(id)
                }
            }
        )
    }
}

@Composable
private fun DashOutline(color: Color, modifier: Modifier = Modifier) {
    GridPageCanvas(modifier = modifier, inputs = color, pass = 2) {
        val r = CARD_CORNER_DP.dp.toPx()
        val path = Path().apply {
            addRoundRect(
                RoundRect(0f, 0f, size.width, size.height, CornerRadius(r, r))
            )
        }
        drawPath(
            path,
            color = color,
            style = Stroke(
                width = CARD_BORDER_DP.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(DASH_LEN_DP.dp.toPx(), DASH_GAP_DP.dp.toPx())
                )
            )
        )
    }
}

@Composable
private fun ConflictCourseCard(
    course: CourseEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isGrey: Boolean = false,
    shape: Shape = SleepyTheme.shapes.medium,
    switchSource: MutableInteractionSource? = null,
    groupRows: List<CourseEntity> = listOf(course)
) {
    val palette = SleepyTheme.palette
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val dark = CourseColorUtil.isPaletteDark(palette)
    val appearance = AppPrefs.getCourseAppearance(context)
    val source = courseCardSource(course,groupRows,appearance,dark,
        com.imsx3d.classy.util.LocalCourseColorSlots.current[CourseColorUtil.colorSeed(course)])
    val knownHoliday = LocalCourseHoliday.current(course)
    val gridMode = LocalCompletedGridMode.current(course)
    val skin = rememberCourseCardSkin(appearance,source,course,dark,
        isGrey && !knownHoliday,isGrey && knownHoliday,groupRows)
    val scenePaint = if (gridMode == CompletedGridMode.Off) com.imsx3d.classy.ui.classy.background.LocalScheduleScenePreview.current?.card(
        course.id,CourseColorUtil.colorSeed(course).hashCode(),skin,LocalCourseProgress.current(course))
        else null
    val effectiveBg = skin.fill
    val effectiveFg = scenePaint?.ink ?: skin.ink
    val titleAlignment = if (AppPrefs.isCourseTitleCentered(context)) Alignment.Center else Alignment.TopCenter
    val holidayStyle = AppPrefs.getHolidayStyle(context)
    val textDecoration = if (isGrey && holidayStyle == "strikethrough") TextDecoration.LineThrough else null
    val subInfo = AppPrefs.getGridSubInfo(context)
    val subText = GridCourseInfo.from(subInfo).fields(course.room, course.teacher).first
    val name = CourseDisplayUtil.displayName(course, AppPrefs.isGridUseAlias(context))

    if(LocalCourseGridPage.current!=null && scenePaint==null) {
        GridConflictCard(name,subText,skin,shape,
            MaterialTheme.typography.labelSmall.copy(fontWeight=FontWeight.SemiBold,lineHeight=15.sp,textDecoration=textDecoration),
            MaterialTheme.typography.labelSmall.copy(textDecoration=textDecoration,textAlign=TextAlign.Center),
            AppPrefs.isCourseTitleCentered(context),gridMode,switchSource,modifier,LocalCourseProgress.current(course),onClick)
        return
    }

    Box(
        modifier = modifier
            .hideCompletedGrid(gridMode)
            .padding(2.dp)
            .clip(shape)
            .then(scenePaint?.surface ?: Modifier.courseCardSurface(skin,shape))
            .border(CARD_BORDER_DP.dp, conflictBorderColor(effectiveBg), shape)
            .then(if (switchSource == null) Modifier.noRippleClickable(onClick)
                else Modifier.conflictSwitchClickable(switchSource, paint = true, onClick = onClick))
            .padding(4.dp)
    ) {
        if (subText.isBlank()) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 15.sp,
                    textDecoration = textDecoration
                ),
                color = effectiveFg,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().align(titleAlignment)
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = titleAlignment) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 15.sp,
                            textDecoration = textDecoration
                        ),
                        color = effectiveFg,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall.copy(textDecoration = textDecoration),
                    color = effectiveFg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}


@Composable
private fun ConflictBadge(hiddenCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val single = hiddenCount in 0..9
    val label = stringResource(R.string.conflict_choose_visible)
    if(LocalCourseGridPage.current!=null) {
        GridPageBadge("+$hiddenCount",colors.surface,colors.onSurface,
            MaterialTheme.typography.labelSmall.copy(fontSize=BADGE_FONT_SP.sp),ClassyShapes.capsule,
            modifier.then(if(single) Modifier.size(BADGE_SIZE_DP.dp)
                else Modifier.height(BADGE_SIZE_DP.dp).width(BADGE_SIZE_DP.dp*1.7f))
                .semantics {contentDescription=label;role=Role.Button},onClick)
        return
    }
    Box(
        modifier = modifier
            .then(
                if (single) Modifier.size(BADGE_SIZE_DP.dp)
                else Modifier.height(BADGE_SIZE_DP.dp).width(BADGE_SIZE_DP.dp * 1.7f)
            )
            .clip(ClassyShapes.capsule)
            .then(if(LocalCourseGridPage.current!=null) Modifier.gridPagePaint(inputs=colors.surface,shape=ClassyShapes.capsule) {drawRect(colors.surface)}
                else Modifier.background(colors.surface))
            .semantics { contentDescription = label; role = Role.Button }
            .noRippleClickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        GridPageLabel(
            text = "+$hiddenCount",
            modifier = Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.labelSmall.copy(fontSize = BADGE_FONT_SP.sp),
            color = colors.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun ConflictCoursePickerDialog(
    courses: List<CourseEntity>,
    layerRepIdOfCourse: Map<Long, Long>,
    topRepId: Long,
    details: Boolean = false,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ConflictDetailCarrier(stringResource(R.string.import_conflicts),onDismiss) { closeThen ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                courses.forEach { course ->
                    val repId = layerRepIdOfCourse[course.id] ?: course.id
                    val isTopLayer = repId == topRepId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics {
                                if (!details) selected = isTopLayer
                                role = if (details) Role.Button else Role.RadioButton
                            }
                            .clip(SleepyTheme.shapes.small)
                            .background(if (isTopLayer) colors.primaryContainer else colors.surfaceContainer)
                            .noRippleClickable { closeThen {onPick(course.id)} }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = course.courseName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isTopLayer) colors.onPrimaryContainer else colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (repId == course.id && isTopLayer) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
    }
}

@Composable private fun ConflictDetailCarrier(title: String,onDismiss: () -> Unit,
    content: @Composable (((() -> Unit) -> Unit)) -> Unit) {
    val progress=remember {androidx.compose.animation.core.Animatable(0f)}
    val scope=androidx.compose.runtime.rememberCoroutineScope()
    val reduced=com.imsx3d.classy.ui.classy.glass.LocalClassyGlass.current?.reducedMotion==true ||
        !android.animation.ValueAnimator.areAnimatorsEnabled()
    var closing by remember {mutableStateOf(false)}
    fun closeThen(action: () -> Unit) {
        if(closing)return
        closing=true
        scope.launch {
            progress.animateTo(0f,if(reduced)androidx.compose.animation.core.tween(com.imsx3d.classy.ui.classy.ClassyMotion.fadeMillis)
                else com.imsx3d.classy.ui.classy.ClassyMotion.sheet.spec())
            onDismiss();action()
        }
    }
    CourseDetailCarrier(requested = true, onDismiss = { closeThen {} }) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            progress.animateTo(1f,if(reduced)androidx.compose.animation.core.tween(com.imsx3d.classy.ui.classy.ClassyMotion.fadeMillis)
                else com.imsx3d.classy.ui.classy.ClassyMotion.sheet.spec())
        }
        CourseDetailSurface(progress.value,reduced,{closeThen {}}) {
            Column(Modifier.fillMaxWidth().padding(horizontal=24.dp).padding(bottom=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                com.imsx3d.classy.ui.classy.ClassyOverlayTitle(title)
                content {action ->closeThen(action)}
            }
        }
    }
}

@Composable
private fun Modifier.conflictSwitchClickable(
    source: MutableInteractionSource,
    paint: Boolean = false,
    onClick: () -> Unit,
): Modifier {
    val pressed by source.collectIsPressedAsState()

    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val label = stringResource(R.string.conflict_switch_visible)
    val feedback=if(LocalCourseGridPage.current!=null && paint)
        Modifier.gridPagePaint(inputs=listOf(color, pressed),shape=ClassyShapes.rounded(CARD_CORNER_DP.dp)) {
            if(pressed) drawRect(color)
        } else Modifier.drawWithContent {
            drawContent()
            if (paint && pressed) drawRect(color)
        }
    return semantics { if (!paint) contentDescription = label }.then(feedback)
        .clickable(interactionSource = source, indication = null,
            role = Role.Button, onClickLabel = label, onClick = onClick)
}


@Composable
private fun MainConflictCourseCard(ordered: List<CourseEntity>, groupRows: List<CourseEntity>, skins: Map<Long,CourseCardSkin>,
    modifier: Modifier, isGrey: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val progress = LocalCourseProgress.current
    val primary = reviewPrimaryCourse(ordered) { progress(it) != null }
    val label = stringResource(R.string.conflict_course_count, ordered.size)
    val colors = glasenseM3Scheme()
    val skin = skins.getValue(primary.id)
    val sceneAccent = com.imsx3d.classy.ui.classy.LocalSceneAccent.current
    val badge = remember(colors.primary, colors.primaryContainer, skin, sceneAccent) {
        val surfaces = listOf(skin.fill, skin.progressFill).flatMap { fill ->
            listOf(fill, Color(com.imsx3d.classy.ui.classy.background.BackgroundContrast.over(
                androidx.compose.ui.graphics.Color.White.toArgb(), skin.gradient?.firstOrNull()?.alpha ?: 0f, fill.toArgb())))
        }
        if (sceneAccent != null) {
            val fill = sceneAccent.color(com.imsx3d.classy.ui.classy.AccentRole.Selection,surfaces,3.1f,name="conflict.mark").color
            fill to reviewSurfaceInk(fill)
        } else conflictBadgeColors(colors.primary, colors.primaryContainer, surfaces)
    }
    Box(modifier.hideCompletedGrid(LocalCompletedGridMode.current(primary))) {
        CourseOverlayCard(primary, onClick, Modifier.fillMaxSize().semantics { contentDescription = label },
            isGrey, AppPrefs.getGridScale(context), AppPrefs.getGridCornerRatio(context), groupRows)
        if(LocalCourseGridPage.current!=null && LocalCompletedGridMode.current(primary)!=CompletedGridMode.Hide) {
            val anchors=LocalCourseDetailAnchors.current
            GridPageBadge(ordered.size.toString(),badge.first,badge.second,
                MaterialTheme.typography.bodyLarge.copy(fontSize=10.sp,lineHeight=12.sp,fontWeight=FontWeight.Bold),
                ClassyShapes.capsule,Modifier.align(Alignment.TopEnd).padding(3.dp).size(16.dp).clearAndSetSemantics {}) {
                anchors?.select(primary.id);onClick()
            }
        } else if(LocalCourseGridPage.current==null) Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(16.dp)
            .clip(ClassyShapes.capsule).background(badge.first)
            .clearAndSetSemantics {},
            contentAlignment = Alignment.Center) {
            GridPageLabel(ordered.size.toString(), color = badge.second,
                style=MaterialTheme.typography.bodyLarge.copy(fontSize=10.sp,lineHeight=12.sp,fontWeight=FontWeight.Bold),
                maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun ConflictReviewCard(review: ConflictReview, ordered: List<CourseEntity>,
    skins: Map<Long,CourseCardSkin>, modifier: Modifier, isGrey: Boolean, onClick: () -> Unit) {
    val dark = CourseColorUtil.isPaletteDark(SleepyTheme.palette)
    val surface = reviewNeutralSurface(skins.values.map { it.fill },dark)
    val ink = if (com.imsx3d.classy.ui.classy.background.BackgroundContrast.ratio(Color.Black.toArgb(),surface.toArgb()) >= 4.5f)
        Color.Black else Color.White
    val label = stringResource(R.string.conflict_course_count,ordered.size)
    val slots = com.imsx3d.classy.util.LocalCourseColorSlots.current
    val fills = ordered.map { course ->
        val source = courseCardSource(course,ordered,com.imsx3d.classy.util.CourseAppearance.FILL,dark,
            slots[CourseColorUtil.colorSeed(course)])
        rememberCourseCardSkin(com.imsx3d.classy.util.CourseAppearance.FILL,source,course,dark,
            false,LocalCourseHoliday.current(course),ordered).fill
    }
    Box(modifier) {
            Box(Modifier.fillMaxSize().padding(1.5.dp).clip(SleepyTheme.shapes.medium)
                .background(surface).noRippleClickable(onClick).semantics { contentDescription=label;role=Role.Button }) {
                if (review == ConflictReview.Bands) Row(Modifier.fillMaxSize()) {
                    fills.forEach { fill -> Box(Modifier.weight(1f).fillMaxSize().background(fill)) }
                } else Row(Modifier.align(Alignment.BottomCenter).padding(4.dp).fillMaxWidth().height(3.dp)) {
                    ordered.forEach { course -> Box(Modifier.weight(1f).fillMaxSize().background(
                        CourseColorUtil.softenedIndicator(skins.getValue(course.id).stripe ?: skins.getValue(course.id).fill,surface))) }
                }
                Column(Modifier.align(Alignment.Center).then(if(review==ConflictReview.Bands)
                    Modifier.clip(ClassyShapes.capsule).background(surface).padding(horizontal=5.dp,vertical=2.dp) else Modifier),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(ordered.size.toString(),color=ink,fontSize=20.sp,lineHeight=24.sp,
                        fontWeight=FontWeight.Bold,maxLines=1,softWrap=false)
                    if(review==ConflictReview.Neutral) Text(stringResource(R.string.conflict_course_unit),color=ink,
                        style=MaterialTheme.typography.labelSmall, maxLines=1,softWrap=false)
                }
            }
    }
}
