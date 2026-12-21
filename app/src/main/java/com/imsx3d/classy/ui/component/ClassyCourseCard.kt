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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.util.*

internal val LocalCourseCompositionObserver = staticCompositionLocalOf<((Long) -> Unit)?> { null }
internal val LocalCourseGridReadOnly = staticCompositionLocalOf { false }

@Composable
internal fun ClassyCourseCard(course: CourseEntity, source: Color, appearance: CourseAppearance, dark: Boolean,
    completed: Boolean, holiday: Boolean, modifier: Modifier, scale: Float, cornerRatio: Float, onClick: () -> Unit,
    groupRows: List<CourseEntity> = listOf(course), subInfoOverride: String? = null,
    fixedCell: androidx.compose.ui.unit.IntSize? = null) {
    val context = LocalContext.current
    val readOnly = LocalCourseGridReadOnly.current
    val knownHoliday = LocalCourseHoliday.current(course)
    val gridMode = LocalCompletedGridMode.current(course)
    val skin = rememberCourseCardSkin(appearance, source, course, dark,
        completed || (holiday && !knownHoliday),
        holiday && knownHoliday, groupRows)
    val scene = com.imsx3d.classy.ui.classy.background.LocalScheduleScenePreview.current
    if (LocalCourseGridPage.current != null && scene == null) {
        GridCourseCard(course,skin,appearance,dark,knownHoliday,modifier,scale,cornerRatio,onClick,subInfoOverride,fixedCell)
        return
    }
    LocalCourseCompositionObserver.current?.let { observer -> SideEffect { observer(course.id) } }
    val progress = LocalCourseProgress.current(course)
    val scenePaint = if (gridMode == CompletedGridMode.Off) scene?.card(course.id,
        CourseColorUtil.colorSeed(course).hashCode(), skin, progress) else null
    val foreground = scenePaint?.ink ?: skin.ink
    val shape = ClassyShapes.rounded((12f * cornerRatio.coerceIn(0f, 2f) * scale).dp)
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val visible = !pressed || LocalMainTabVisible.current
    val reduced = !visible || LocalClassyGlass.current?.reducedMotion == true
    val press by animateFloatAsState(if (pressed && !reduced) 1.025f else 1f,
        if (visible) spring(.75f, 500f) else androidx.compose.animation.core.snap(), label = "course press")
    val isNext = LocalNextCourseId.current == course.id
    val anchors = LocalCourseDetailAnchors.current
    val windowWidth = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
    val windowWidthDp = with(androidx.compose.ui.platform.LocalDensity.current) { windowWidth.toDp().value.toInt() }
    BoxWithConstraints(modifier.hideCompletedGrid(gridMode).traceMeasure("ClassyCourseCard").courseDetailAnchor(course.id).padding((1.5f * scale).dp)
        .graphicsLayer { scaleX = press; scaleY = press; alpha = if (reduced && pressed) .94f else 1f }
        .clip(shape).then(scenePaint?.surface ?: Modifier.courseCardSurface(skin, shape, shareBacking = { press == 1f }))
        .then(if (readOnly) Modifier else Modifier.clickable(interactionSource = interactions, indication = null) {
            anchors?.select(course.id); onClick()
        })) {
        NavigationTrace.begin("ClassyCourseCard.constraintsContent")
        val density = androidx.compose.ui.platform.LocalDensity.current
        val startPadding = GridTextPolicy.cardStartPadding(maxWidth.value, appearance == CourseAppearance.BAR).dp * scale
        val contentWidth = (maxWidth - startPadding - 3.dp * scale).coerceAtLeast(0.dp)
        val typeScale = scale * GridTextPolicy.courseTypeScale(contentWidth.value, windowWidthDp)
        val name = CourseDisplayUtil.displayName(course, AppPrefs.isGridUseAlias(context))
        val subInfo = subInfoOverride ?: AppPrefs.getGridSubInfo(context)
        val room = if (knownHoliday) androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.course_holiday) else course.room
        val (primary, secondary) = GridCourseInfo.from(subInfo).fields(room, course.teacher)
        val times = ScheduleMoment.lesson(course, LocalCourseTimeJson.current)
        val timeKind = ScheduleTimeLabels.courseLine(AppPrefs.getCourseTimeMode(context), progress != null, isNext, times != null)
        val time = when (timeKind) {
            ScheduleTimeLabels.CourseLine.Until -> androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.course_time_until, times!!.end.toString())
            ScheduleTimeLabels.CourseLine.Starts -> androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.course_time_starts, times!!.start.toString())
            ScheduleTimeLabels.CourseLine.Range -> androidx.compose.ui.res.stringResource(com.imsx3d.classy.R.string.course_time_range, times!!.start.toString(), times.end.toString())
            null -> null
        }
        val decoration = if (knownHoliday && AppPrefs.getHolidayStyle(context) == "strikethrough")
            androidx.compose.ui.text.style.TextDecoration.LineThrough else null
        val titleStyle = ClassyType.caption.copy(fontSize = (12 * typeScale).sp, lineHeight = (16 * typeScale).sp,
            fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, textDecoration = decoration)
        val infoStyle = ClassyType.caption.copy(fontSize = (10 * typeScale).sp, lineHeight = (13 * typeScale).sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, textDecoration = decoration)
        val timeStyle = ClassyType.caption.copy(fontSize = (11 * typeScale).sp,
            fontWeight = if (timeKind == ScheduleTimeLabels.CourseLine.Starts) FontWeight.Bold else FontWeight.Normal)
        val request = with(density) { GridCourseTextRequest(name, primary, secondary, time,
            maxWidth.roundToPx(), maxHeight.roundToPx(), startPadding.roundToPx(), (3.dp * scale).roundToPx(), (4.dp * scale).roundToPx(),
            titleStyle, infoStyle, timeStyle, if (course.step == 1) 2 else 6,
            AppPrefs.isCourseTitleCentered(context), dark,
            fittedWidth = contentWidth.roundToPx()) }
        val measurer = LocalCourseTextMeasurer.current ?: androidx.compose.ui.text.rememberTextMeasurer(cacheSize = 128)
        val plan = remember(request, measurer) { layoutGridCourseText(request, measurer) }
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            plan.runs.forEach { drawText(it.layout, color = foreground, topLeft = it.offset) }
        }
        plan.runs.forEach { run ->
            Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(run.offset.x.toInt(), run.offset.y.toInt()) }
                .size(with(density) { run.layout.size.width.toDp() }, with(density) { run.layout.size.height.toDp() })
                .then(if (readOnly) Modifier.testTag("studio-course-text") else Modifier)
                .semantics {
                    text = androidx.compose.ui.text.AnnotatedString(run.semanticText)
                    getTextLayoutResult { it.add(run.layout); true }
                })
        }
        NavigationTrace.end()
    }
}
