package com.imsx3d.classy.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.util.*

internal data class GridTextRun(val layout: TextLayoutResult, val offset: Offset, val semanticText: String)
internal data class GridCourseTextPlan(val runs: List<GridTextRun>)

internal data class GridCourseTextRequest(
    val name: String, val primary: String, val secondary: String, val time: String?,
    val width: Int, val height: Int, val startPadding: Int, val endPadding: Int, val verticalPadding: Int,
    val titleStyle: TextStyle, val infoStyle: TextStyle, val timeStyle: TextStyle,
    val titleLines: Int,
    val centered: Boolean, val dark: Boolean,
    val fittedWidth: Int=width-startPadding-endPadding,
)

internal fun layoutGridCourseText(request: GridCourseTextRequest, measurer: TextMeasurer): GridCourseTextPlan {
    with(request) {
        val contentWidth = (width - startPadding - endPadding).coerceAtLeast(1)
        val title = layoutCourseTitle(name, titleStyle, fittedWidth.coerceAtLeast(1), titleLines,
            measurer, systemHyphens = true)
        fun line(text: String, style: TextStyle) = measurer.measure(text,
            style.copy(textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis,
            constraints = Constraints(minWidth = contentWidth, maxWidth = contentWidth))
        val firstTitleHeight = kotlin.math.ceil(title.layout.getLineBottom(0)).toInt()
        val preferredTitleHeight = kotlin.math.ceil(title.layout.getLineBottom(
            minOf(title.layout.lineCount, 2) - 1)).toInt()
        val firstInfo = primary.takeIf { it.isNotBlank() }?.let { line(it, infoStyle) }
        val needed = firstTitleHeight + (firstInfo?.size?.height ?: 0)
        val inset = minOf(verticalPadding, ((height - needed) / 2).coerceAtLeast(verticalPadding / 2))
        var remaining = (height - inset * 2).coerceAtLeast(0)
        val info = mutableListOf<Pair<String, TextLayoutResult>>()
        fun addField(text: String, layout: TextLayoutResult) {
            if (remaining >= firstTitleHeight + layout.size.height) {
                info += text to layout
                remaining -= layout.size.height
            }
        }
        if (firstInfo != null) {
            addField(primary, firstInfo)
            if (secondary.isNotBlank() && remaining >= firstTitleHeight + firstInfo.size.height) {
                addField(secondary, line(secondary, infoStyle))
            }
        }
        val timeLayout = time?.let { measurer.measure(it, timeStyle, softWrap = false, maxLines = 1) }
        if (timeLayout != null && ScheduleTimeLabels.lineFits(timeLayout.size.width.toFloat(),
                contentWidth.toFloat(), timeLayout.size.height.toFloat(),
                (remaining - preferredTitleHeight).toFloat())) {
            val timeText = checkNotNull(time)
            info.add(0, timeText to line(timeText, timeStyle))
            remaining -= info.first().second.size.height
        }
        val visibleTitleLines = (0 until title.layout.lineCount).count {
            title.layout.getLineBottom(it) <= remaining + .5f
        }
        if (visibleTitleLines == 0) return GridCourseTextPlan(emptyList())
        val fittedTitle = measurer.measure(title.text, title.style.copy(textAlign = TextAlign.Center),
            maxLines = visibleTitleLines, overflow = TextOverflow.Ellipsis,
            constraints = Constraints(minWidth = contentWidth, maxWidth = contentWidth))
        var top = inset + remaining
        val runs = buildList {
            add(GridTextRun(fittedTitle, Offset(startPadding.toFloat(), inset.toFloat() +
                if (centered) kotlin.math.floor((remaining - fittedTitle.size.height) / 2f + .5f) else 0f), name))
            info.forEach { (text, layout) ->
                add(GridTextRun(layout, Offset(startPadding.toFloat(), top.toFloat()), text))
                top += layout.size.height
            }
        }
        return GridCourseTextPlan(runs.filter { run ->
            val paragraph = run.layout
            paragraph.lineCount > 0 && paragraph.getLineBottom(paragraph.lineCount - 1) <= paragraph.size.height + .5f &&
                run.offset.y >= inset && run.offset.y + paragraph.size.height <= height - inset
        })
    }
}

@Composable
internal fun GridCellBounds(modifier: Modifier, fixedCell: IntSize?, inset: Dp,
    content: @Composable (Dp, Dp) -> Unit) {
    val padded = modifier.padding(inset)
    if (fixedCell == null) {
        BoxWithConstraints(padded) { content(maxWidth, maxHeight) }
    } else {
        val density = LocalDensity.current
        val paddingPx = with(density) { inset.roundToPx() } * 2
        val w = with(density) { (fixedCell.width - paddingPx).coerceAtLeast(0).toDp() }
        val h = with(density) { (fixedCell.height - paddingPx).coerceAtLeast(0).toDp() }
        Box(padded) { content(w, h) }
    }
}

@Composable
internal fun GridCourseCard(course: CourseEntity, skin: CourseCardSkin, appearance: CourseAppearance,
    dark: Boolean, holiday: Boolean, modifier: Modifier, scale: Float, cornerRatio: Float, onClick: () -> Unit,
    subInfoOverride: String? = null, fixedCell: IntSize? = null) {
    LocalCourseCompositionObserver.current?.let { observer -> SideEffect { observer(course.id) } }
    val context=LocalContext.current
    val density=LocalDensity.current
    val gridMode=LocalCompletedGridMode.current(course)
    val readOnly = LocalCourseGridReadOnly.current
    val progress=LocalCourseProgress.current(course)
    val isNext=LocalNextCourseId.current==course.id
    val interactions=remember {MutableInteractionSource()}
    val pressed by interactions.collectIsPressedAsState()
    val visible = !pressed || LocalMainTabVisible.current
    val reduced=!visible || LocalClassyGlass.current?.reducedMotion==true
    val press by animateFloatAsState(if(pressed && !reduced) 1.025f else 1f,
        if(visible) spring(.75f,500f) else androidx.compose.animation.core.snap(),label="course press")
    val anchors=LocalCourseDetailAnchors.current
    val windowWidth=with(density) {LocalWindowInfo.current.containerSize.width.toDp().value.toInt()}
    val shape=ClassyShapes.rounded((12f*cornerRatio.coerceIn(0f,2f)*scale).dp)
    val borderCache=remember {GridCourseBorder()}
    val name=CourseDisplayUtil.displayName(course,AppPrefs.isGridUseAlias(context))
    val subInfo=subInfoOverride ?: AppPrefs.getGridSubInfo(context)
    val room=if(holiday) androidx.compose.ui.res.stringResource(R.string.course_holiday) else course.room
    val (primary, secondary) = GridCourseInfo.from(subInfo).fields(room, course.teacher)
    val times=ScheduleMoment.lesson(course,LocalCourseTimeJson.current)
    val timeKind=ScheduleTimeLabels.courseLine(AppPrefs.getCourseTimeMode(context),progress!=null,isNext,times!=null)
    val time=when(timeKind) {
        ScheduleTimeLabels.CourseLine.Until -> androidx.compose.ui.res.stringResource(R.string.course_time_until,times!!.end.toString())
        ScheduleTimeLabels.CourseLine.Starts -> androidx.compose.ui.res.stringResource(R.string.course_time_starts,times!!.start.toString())
        ScheduleTimeLabels.CourseLine.Range -> androidx.compose.ui.res.stringResource(R.string.course_time_range,times!!.start.toString(),times.end.toString())
        null -> null
    }
    val decoration=if(holiday && AppPrefs.getHolidayStyle(context)=="strikethrough") TextDecoration.LineThrough else null
    GridCellBounds(modifier.hideCompletedGrid(gridMode).courseDetailAnchor(course.id), fixedCell,
        (1.5f * scale).dp) { maxWidth, maxHeight ->
        val start=GridTextPolicy.cardStartPadding(maxWidth.value,appearance==CourseAppearance.BAR).dp*scale
        val contentWidth=(maxWidth-start-3.dp*scale).coerceAtLeast(0.dp)
        val typeScale=scale*GridTextPolicy.courseTypeScale(contentWidth.value,windowWidth)
        val titleStyle=ClassyType.caption.copy(fontSize=(12*typeScale).sp,lineHeight=(16*typeScale).sp,
            fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center,textDecoration=decoration)
        val infoStyle=ClassyType.caption.copy(fontSize=(10*typeScale).sp,lineHeight=(13*typeScale).sp,textAlign=TextAlign.Center,textDecoration=decoration)
        val timeStyle=ClassyType.caption.copy(fontSize=(11*typeScale).sp,
            fontWeight=if(timeKind==ScheduleTimeLabels.CourseLine.Starts) FontWeight.Bold else FontWeight.Normal)
        val request=with(density) {GridCourseTextRequest(name,primary,secondary,time,
            maxWidth.roundToPx(),maxHeight.roundToPx(),start.roundToPx(),(3.dp*scale).roundToPx(),(4.dp*scale).roundToPx(),
            titleStyle,infoStyle,timeStyle,if(course.step==1) 2 else 6,
            AppPrefs.isCourseTitleCentered(context),dark,
            fittedWidth=contentWidth.roundToPx())}
        val plan by rememberGridPageText(request) {layoutGridCourseText(request,it)}
        val alpha=if(reduced && pressed) .94f else 1f
        Box(Modifier.fillMaxSize()
            .gridPagePaint(inputs=listOf(skin, plan, gridMode, alpha),shape=shape,frost=if(gridMode==CompletedGridMode.Hide) null else skin.frost,skin=skin,progress=progress,scale=press) {
            if(gridMode!=CompletedGridMode.Hide) {
                if(alpha!=1f) drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero,size),
                    Paint().apply { this.alpha = alpha })
                drawGridCourseSurface(skin,shape,borderCache,drawBorder=false,sharedBacking=press==1f)
                plan?.runs?.forEach {drawText(it.layout,color=skin.ink,topLeft=it.offset)}
                skin.outline?.let { borderCache.draw(this, shape, it, .5f) }
                if(alpha!=1f) drawContext.canvas.restore()
            }
        }.graphicsLayer {scaleX=press;scaleY=press}
            .then(if (readOnly) Modifier else Modifier.clickable(interactionSource=interactions,indication=null) {
                anchors?.select(course.id);onClick()
            })) {
            val titleRun=plan?.runs?.firstOrNull()
            val textMarker = if (readOnly) Modifier.testTag("studio-course-text") else Modifier
            Box(Modifier.then(if(titleRun==null) Modifier.fillMaxSize() else Modifier
                .offset {IntOffset(titleRun.offset.x.toInt(),titleRun.offset.y.toInt())}
                .size(with(density){titleRun.layout.size.width.toDp()},with(density){titleRun.layout.size.height.toDp()}).then(textMarker))
                .semantics {text=AnnotatedString(name);getTextLayoutResult {results ->
                    titleRun?.let {results.add(it.layout);true} ?: false
                }})
            plan?.runs?.drop(1)?.forEach { run ->
                Box(Modifier.offset {IntOffset(run.offset.x.toInt(),run.offset.y.toInt())}
                    .size(with(density){run.layout.size.width.toDp()},with(density){run.layout.size.height.toDp()})
                    .then(textMarker)
                    .semantics {text=AnnotatedString(run.semanticText);getTextLayoutResult {it.add(run.layout);true}})
            }
        }
    }
}
