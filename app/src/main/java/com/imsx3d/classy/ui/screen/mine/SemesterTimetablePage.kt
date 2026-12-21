package com.imsx3d.classy.ui.screen.mine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.component.*
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.*
import com.imsx3d.classy.util.hct.Hct
import java.text.BreakIterator
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass

internal fun semesterLabelSkin(skin: CourseCardSkin): CourseCardSkin {
    val lightInk = skin.ink.luminance() > .5f
    val target = if (lightInk) Color.Black else Color.White
    fun contrast(candidate: CourseCardSkin): Float {
        val surfaces = listOf(candidate.fill, candidate.progressFill).flatMap { fill ->
            listOf(fill) + candidate.gradient.orEmpty().map { it.compositeOver(fill) }
        }
        fun channel(read: (Color) -> Float) = if (lightInk) surfaces.maxOf(read) else surfaces.minOf(read)
        val envelope = Color(channel { it.red }, channel { it.green }, channel { it.blue })
        return CourseColorUtil.contrastRatio(candidate.ink, envelope)
    }
    if (contrast(skin) >= 7.6f) return skin
    for (step in 1..200) {
        val candidate = skin.copy(fill = lerp(skin.fill, target, step / 200f),
            progressFill = lerp(skin.progressFill, target, step / 200f))
        if (contrast(candidate) >= 7.6f) return candidate.copy(correctionAmount = maxOf(
            skin.correctionAmount, CourseColorMath.deltaE(skin.fill, candidate.fill),
            CourseColorMath.deltaE(skin.progressFill, candidate.progressFill)))
    }
    return skin
}

internal fun semesterProgressColor(source: Color, surface: Color): Color {
    if (CourseColorUtil.contrastRatio(source,surface) >= 3f) return source
    val hct=Hct.fromInt(source.toArgb())
    return (0..100).sortedBy { abs(it-hct.tone) }.asSequence()
        .map { Color(Hct.from(hct.hue,hct.chroma,it.toDouble()).toInt()) }
        .first { CourseColorUtil.contrastRatio(it,surface) >= 3f }
}

@Composable
internal fun SemesterTimetablePage(table: TimeTableEntity, groups: List<SemesterCourse>, query: String,
    onQuery: (String) -> Unit, onBack: () -> Unit, onCalendar: (Long) -> Unit, onWeek: (Int) -> Unit,
    onOpenTermSettings: (() -> Unit)? = null, onImport: (() -> Unit)? = null) {
    val colors=ClassyTheme.colors
    val defaultPalette=LocalDefaultUiPalette.current
    val canvasColor=defaultPalette?.surfaces?.base ?: colors.page
    val dark=com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val now=rememberCourseClock()
    val current=SemesterTimetable.week(table,now.toLocalDate())
    var mode by rememberSaveable(table.id) { mutableIntStateOf(0) }
    var week by rememberSaveable(table.id) { mutableIntStateOf(0) }
    val weekScroll = key(table.id) { rememberLazyListState() }
    var sheetId by rememberSaveable(table.id) { mutableStateOf<Long?>(null) }
    var choiceKeys by rememberSaveable(table.id) { mutableStateOf(arrayListOf<String>()) }
    val choices = remember(groups, table, choiceKeys) {
        SemesterTimetable.slots(groups, table).flatMap { it.courses }.filter { it.key in choiceKeys }
    }
    val filtered=remember(groups,query) { groups.filter { it.name.contains(query,true) || it.teacher.contains(query,true) } }
    val list=rememberLazyListState()
    val scene=remember(colors.accent,dark) { SceneAccent(SceneAccentStyle.Mixed,colors.accent,dark) }
    val timeAccent=scene.color(AccentRole.Time,listOf(colors.page,colors.card),3f).color
    val selectedGroup=groups.firstOrNull { it.id==sheetId }
    val density=LocalDensity.current
    val headerHeight=WindowInsets.statusBars.asPaddingValues().calculateTopPadding() +
        classyHeaderExpandedHeight(ClassyPageHeaderKind.Browse, with(density) { ClassyType.pageTitle.lineHeight.toDp() })
    val collapseDistance=with(density) { ClassyU13Metrics.collapseDistance.toPx() }
    val collapse = { if (list.firstVisibleItemIndex > 0) 1f
        else (list.firstVisibleItemScrollOffset / collapseDistance).coerceIn(0f,1f) }
    CompositionLocalProvider(LocalSceneAccent provides scene) {
        BoxWithConstraints(Modifier.fillMaxSize().background(canvasColor).navigationBarsPadding(),
            contentAlignment=Alignment.TopCenter) {
            val columns=semesterListColumns(maxWidth.value)
            Box(Modifier.widthIn(max=1040.dp).fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize().testTag("semester-content"),state=list,
                    contentPadding=PaddingValues(start=ClassyLayout.pagePadding,end=ClassyLayout.pagePadding,
                        top=headerHeight+12.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    item("search") { ClassySearchField(query,onQuery,stringResource(R.string.semester_schedule_search),
                        Modifier.fillMaxWidth().testTag("semester-search")) }
                    item("summary") { Column(verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        if(table.name.isNotBlank()) Text(table.name,style=ClassyType.callout,color=colors.contentSecondary)
                        SemesterSummary(table,groups,now,timeAccent,canvasColor,onOpenTermSettings)
                    } }
                    item("segments") { ContentViewTabs(listOf(0 to stringResource(R.string.semester_tab_grid),
                        1 to stringResource(R.string.semester_tab_courses)),mode,{ mode=it },canvasColor,
                        Modifier.testTag("semester-segments")) }
                    if (groups.isEmpty()) item("empty") { Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        SupportingText(stringResource(R.string.semester_no_courses))
                        ClassyButton(stringResource(R.string.semester_import_courses),enabled=onImport!=null,
                            onClick={ onImport?.invoke() })
                    } } else if(filtered.isEmpty()) item("no-results") {
                        SupportingText(stringResource(R.string.semester_search_no_results,query))
                    } else if (mode==0) {
                        item("weeks") { SemesterWeekFilters(table.maxWeek,current,week,{ week=it },weekScroll) }
                        item("grid") { Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.TopCenter) {
                            Box(Modifier.widthIn(max=960.dp).fillMaxWidth()) {
                                SemesterGrid(table,filtered,week,now,{ entry,absent ->
                                    if (week==0 || absent || !SemesterTimetable.hasStartDate(table)) sheetId=entry.group.id else onWeek(week)
                                },{ members -> if(week==0 || !SemesterTimetable.hasStartDate(table)) choiceKeys=ArrayList(members.map { it.key }) else onWeek(week) })
                            }
                        } }
                    } else {
                        items(SemesterTimetable.sort(filtered,table,now).chunked(columns),key={ it.first().id }) { pair ->
                            Row(Modifier.fillMaxWidth().testTag("semester-course-columns-$columns"),
                                horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                                pair.forEach { group -> Box(Modifier.weight(1f)) {
                                    SemesterCourseRow(group,table,now) { sheetId=group.id }
                                } }
                                if(pair.size<columns) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                ClassyPageHeader(stringResource(R.string.semester_schedule_title),ClassyPageHeaderKind.Browse,
                    collapse,onBack=onBack,canvasColor=canvasColor,
                    scrolled={ list.firstVisibleItemIndex>0 || list.firstVisibleItemScrollOffset>0 })
            }
        }
        if (choices.isNotEmpty()) SemesterDetailPanel(onDismiss={ choiceKeys=arrayListOf() }) { closeThen ->
                Text(stringResource(R.string.import_conflicts),style=ClassyType.title,color=colors.contentPrimary)
                    choices.distinctBy { it.group.id }.forEach { entry ->
                        Text(entry.group.name,Modifier.fillMaxWidth().heightIn(min=48.dp)
                            .testTag("semester-choice-${entry.group.id}")
                            .noRippleClickable { closeThen { sheetId=entry.group.id } }.padding(vertical=12.dp),
                            color=colors.contentPrimary,style=ClassyType.body)
                    }
        }
        if (selectedGroup != null) SemesterCourseSheet(selectedGroup,table,now,current,timeAccent,
            onDismiss={ sheetId=null },onCalendar=onCalendar,onWeek=onWeek)
    }
}

internal fun semesterListColumns(widthDp: Float): Int = if(widthDp >= 600f) 2 else 1

@Composable
private fun SemesterSummary(table: TimeTableEntity, groups: List<SemesterCourse>, now: LocalDateTime, accent: Color, canvasColor: Color,
    onOpenTermSettings: (() -> Unit)?) {
    val c=ClassyTheme.colors
    val p=remember(groups,table,now) { SemesterTimetable.progress(groups.flatMap { it.occurrences },table,now) }
    val week=SemesterTimetable.week(table,now.toLocalDate())
    val label=when {
        !SemesterTimetable.hasStartDate(table) -> stringResource(R.string.semester_start_missing)
        week<1 -> stringResource(R.string.semester_summary_start,
            java.time.LocalDate.parse(table.startDate).format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
                .withLocale(LocalConfiguration.current.locales[0])),table.maxWeek)
        week>table.maxWeek -> stringResource(R.string.semester_summary_finished,p.completed)
        else -> stringResource(R.string.semester_summary_current,week,table.maxWeek)
    }
    Column(Modifier.fillMaxWidth().testTag("semester-summary"),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(label,modifier=Modifier.semantics { heading() },style=ClassyType.headline,color=c.contentPrimary)
        if(!SemesterTimetable.hasStartDate(table)) {
            ClassyButton(stringResource(R.string.semester_set_start),enabled=onOpenTermSettings!=null,
                onClick={ onOpenTermSettings?.invoke() })
            return@Column
        }
        LinearProgressIndicator(progress={ ((week-1).toFloat()/table.maxWeek).coerceIn(0f,1f) },
            modifier=Modifier.fillMaxWidth().height(2.dp),color=semesterProgressColor(accent,canvasColor),
            trackColor=c.fill,gapSize=0.dp,drawStopIndicator={})
        if(week<=table.maxWeek) Text(stringResource(R.string.semester_summary_lessons,p.completed,p.remaining),
            style=ClassyType.callout,color=c.contentSecondary)
        if (p.outsideTerm>0) Text(stringResource(R.string.semester_outside_count,p.outsideTerm),
            style=ClassyType.footnote,color=c.contentSecondary)
    }
}

@Composable
internal fun SemesterWeekFilters(
    count: Int, current: Int, selectedWeek: Int, onSelect: (Int) -> Unit,
    scroll: LazyListState = rememberLazyListState()
) {
    val colors = ClassyTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false } }
    LazyRow(
        Modifier.fillMaxWidth().testTag("semester-weeks").selectableGroup(), state = scroll,
        flingBehavior = rememberSnapFlingBehavior(scroll)
    ) {
        items(count + 1, key = { it }) { week ->
            val chosen = week == selectedWeek
            val isCurrent = week > 0 && week == current
            val label = if (week == 0) stringResource(R.string.semester_all_weeks) else numbers.format(week)
            val currentLabel = if (isCurrent) stringResource(R.string.semester_current_week) else null
            val interactions = remember { MutableInteractionSource() }
            val pressed by interactions.collectIsPressedAsState()

            Box(
                Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("semester-week-$week")
                    .selectable(selected = chosen, interactionSource = interactions, indication = null,
                        role = Role.Tab, onClick = { onSelect(week) }),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, style = ClassyType.callout, color = if (chosen) colors.contentPrimary else colors.contentSecondary,
                        maxLines = 1)
                    if (currentLabel != null) {
                        Text(currentLabel, style = ClassyType.footnote, color = colors.contentSecondary, maxLines = 1)
                    }
                }
                if (chosen || pressed) {
                    val marker = if (pressed) colors.contentSecondary else colors.contentPrimary
                    Canvas(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(16.dp, 2.dp)) {
                        val radius = size.height / 2f
                        drawLine(marker, Offset(radius, center.y), Offset(size.width - radius, center.y),
                            strokeWidth = size.height, cap = StrokeCap.Round)
                    }
                }
            }
        }
    }
}

@Composable
private fun weekText(weeks: Set<Int>, maxWeek: Int, compact: Boolean = false): String {
    if(weeks.isEmpty()) return stringResource(R.string.semester_outside_short)
    val ranges=SemesterTimetable.weekRanges(weeks)
    val parity=SemesterTimetable.parity(weeks)
    if(weeks==(1..maxWeek step 2).toSet()) return stringResource(if(compact) R.string.semester_odd_weeks_compact else R.string.semester_odd_weeks)
    if(weeks==(2..maxWeek step 2).toSet()) return stringResource(if(compact) R.string.semester_even_weeks_compact else R.string.semester_even_weeks)
    return stringResource(if(compact) R.string.semester_week_ranges_compact else R.string.semester_week_ranges,ranges) + when(parity) {
        1 -> (if(compact) "\n" else " · ")+stringResource(if(compact) R.string.semester_odd_weeks_compact else R.string.semester_odd_weeks)
        2 -> (if(compact) "\n" else " · ")+stringResource(if(compact) R.string.semester_even_weeks_compact else R.string.semester_even_weeks)
        else -> ""
    }
}

@Composable
private fun SemesterGrid(table: TimeTableEntity, groups: List<SemesterCourse>, week: Int, now: LocalDateTime,
    onCourse: (SemesterSlotCourse,Boolean) -> Unit, onMultiple: (List<SemesterSlotCourse>) -> Unit) {
    val c=ClassyTheme.colors
    val slots=remember(groups,table) { SemesterTimetable.slots(groups,table) }
    val first=minOf(1,slots.minOfOrNull { it.start } ?: 1)
    val last=maxOf(table.nodesPerDay,slots.maxOfOrNull { it.end } ?: table.nodesPerDay)
    val locale=LocalConfiguration.current.locales[0]
    val density=LocalDensity.current
    val measurer=rememberTextMeasurer()
    val labels=slots.flatMap { it.courses }.associate { it.key to weekText(it.weeks,table.maxWeek) }
    val compactLabels=slots.flatMap { it.courses }.associate { it.key to weekText(it.weeks,table.maxWeek,compact=true) }
    val absentLabel=stringResource(R.string.semester_not_this_week)
    val compactAbsentLabel=stringResource(R.string.semester_outside_short)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val baseRowHeight=if(maxWidth<600.dp) 58.dp else 68.dp
    val contentPixels=with(density) { ((maxWidth-24.dp)/7-9.dp).roundToPx() }.coerceAtLeast(1)
    val titleStyle = ClassyType.footnoteEmphasized
    val subtitleStyle = ClassyType.caption
    val titleLines = remember(slots, locale, contentPixels, measurer, titleStyle) {
        slots.flatMap { it.courses }.associate { entry ->
            val firstBreak = semesterFirstTitleBreak(entry.group.name, locale)
            val fitsFirstPart = firstBreak != null && measurer.measure(entry.group.name.trim().take(firstBreak).trimEnd(),
                titleStyle, maxLines = 1, softWrap = false).size.width <= contentPixels
            entry.key to if (fitsFirstPart) 2 else 1
        }
    }
    val displaySubtitles = remember(labels, compactLabels, absentLabel, compactAbsentLabel, contentPixels, measurer, subtitleStyle) {
        labels.map { (key, label) -> label to compactLabels.getValue(key) }.plus(absentLabel to compactAbsentLabel)
            .associate { (full, compact) ->
                full to if (measurer.measure(full, subtitleStyle, maxLines = 1, softWrap = false).size.width <= contentPixels)
                    full else compact
            }
    }
    val heights=remember(slots,week,baseRowHeight,contentPixels,measurer,titleStyle,subtitleStyle,labels,titleLines,absentLabel,displaySubtitles) {
        val result=MutableList(last-first+1) { baseRowHeight }
        slots.forEach { slot ->
            val available=if(week==0) slot.courses else slot.courses.filter { week in it.weeks }
            val absent=available.isEmpty();val entries=if(absent) slot.courses else available
            val layers=if(entries.size>3) listOf(entries) else SemesterTimetable.layers(entries,table)
            val needed=layers.sumOf { members -> members.maxOf { entry ->
                val lines=titleLines.getValue(entry.key)
                val subtitle = if (absent) absentLabel else labels.getValue(entry.key)
                measurer.measure(entry.group.name,titleStyle,maxLines=lines,
                    softWrap=lines>1,overflow=TextOverflow.Ellipsis,
                    constraints=Constraints(maxWidth=contentPixels)).size.height +
                    measurer.measure(displaySubtitles.getValue(subtitle),subtitleStyle,maxLines=2,
                        softWrap=true,constraints=Constraints(maxWidth=contentPixels)).size.height
            } } + with(density) { (30.dp*layers.size+3.dp*(layers.size-1)+3.dp).roundToPx() }
            val perRow=with(density) { needed.toDp()/(slot.end-slot.start+1) }
            (slot.start..slot.end).forEach { node -> result[node-first]=maxOf(result[node-first],perRow) }
        }
        result
    }
    fun topOf(node: Int)=heights.take(node-first).fold(0.dp) { sum,h -> sum+h }
    val gridHeight=heights.fold(0.dp) { sum,h -> sum+h }
    Column(Modifier.fillMaxWidth().testTag("semester-grid")) {
        Row(Modifier.fillMaxWidth().height(36.dp),verticalAlignment=Alignment.CenterVertically) {
            Spacer(Modifier.width(24.dp))
            (1..7).forEach { day -> Text(java.time.DayOfWeek.of(day).getDisplayName(TextStyle.SHORT,locale),
                Modifier.weight(1f),textAlign=TextAlign.Center,style=ClassyType.footnoteEmphasized,color=c.contentPrimary) }
        }
        Box(Modifier.fillMaxWidth().height(gridHeight).testTag("semester-grid-body")) {
            Column(Modifier.fillMaxSize()) {
                (first..last).forEach { node ->
                    Row(Modifier.fillMaxWidth().height(heights[node-first]),verticalAlignment=Alignment.CenterVertically) {
                        Text(node.toString(),Modifier.width(24.dp),style=ClassyType.caption,color=c.contentSecondary,
                            textAlign=TextAlign.Center)
                        (1..7).forEach { day -> Box(Modifier.weight(1f).fillMaxHeight()
                            .testTag("semester-empty-$day-$node")) }
                    }
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                val axis=24.dp.toPx();val col=(size.width-axis)/7
                for(index in 0..last-first+1) {
                    val y=heights.take(index).fold(0.dp) { sum,h -> sum+h }.toPx()
                    drawLine(c.separator,androidx.compose.ui.geometry.Offset(axis,y),
                        androidx.compose.ui.geometry.Offset(size.width,y),1.dp.toPx())
                }
                for(day in 0..7) drawLine(c.separator,androidx.compose.ui.geometry.Offset(axis+day*col,0f),
                    androidx.compose.ui.geometry.Offset(axis+day*col,size.height),.5.dp.toPx())
            }
            Row(Modifier.fillMaxSize().padding(start=24.dp)) {
                (1..7).forEach { day ->
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        slots.filter { it.day==day }.forEach { slot ->
                            val available=if(week==0) slot.courses else slot.courses.filter { week in it.weeks }
                            val absent=available.isEmpty()
                            val entries=if(absent) slot.courses else available
                            val layers=remember(entries,table) { SemesterTimetable.layers(entries,table) }
                            val paintLayers=if(entries.size>3) listOf(entries) else layers
                            Column(Modifier.fillMaxWidth().offset(y=topOf(slot.start))
                                .height(topOf(slot.end+1)-topOf(slot.start)).padding(1.5.dp),
                                verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                paintLayers.forEach { members ->
                                    val primary=SemesterTimetable.primary(members,table,now)
                                    val weeksLabel = labels.getValue(primary.key)
                                    val subtitle = if (absent) absentLabel else weeksLabel
                                    SemesterGridCourse(primary,members.size,entries.size>3,absent,titleLines.getValue(primary.key),
                                        weeksLabel, displaySubtitles.getValue(subtitle), absentLabel,
                                        Modifier.fillMaxWidth().weight(1f).testTag("semester-card-${primary.key}")) {
                                        if(members.size>1 && !absent) onMultiple(members) else onCourse(primary,absent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

private fun semesterFirstTitleBreak(name: String, locale: Locale): Int? {
    val title=name.trim()
    val lineBreaks=BreakIterator.getLineInstance(locale)
    lineBreaks.setText(title)
    return lineBreaks.next().takeIf { it in 1 until title.length }
}

@Composable
private fun SemesterGridCourse(entry: SemesterSlotCourse, count: Int, overflow: Boolean, absent: Boolean, titleLines: Int,
    weeksLabel: String, visibleSubtitle: String?, absentLabel: String, modifier: Modifier, onClick: () -> Unit) {
    val c=ClassyTheme.colors;val dark=com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val appearance=AppPrefs.getCourseAppearance(LocalContext.current)
    val source=courseCardSource(entry.course,entry.group.rows,appearance,dark,
        LocalCourseColorSlots.current[CourseColorUtil.colorSeed(entry.course)])
    val sharedSkin=rememberCourseCardSkin(appearance,source,entry.course,dark,false,false,entry.group.rows)
    val skin=remember(sharedSkin) { semesterLabelSkin(sharedSkin) }
    val shape=ClassyShapes.sm
    val ink=if(absent) c.contentPrimary else skin.ink
    val surface=if(absent) Modifier.border(1.dp,c.separator,shape) else Modifier.courseCardSurface(skin,shape)
    Box(modifier.clip(shape).then(surface).noRippleClickable(feedbackShape=shape,onClick=onClick)
        .semantics {
            role=Role.Button
            contentDescription = "${entry.group.name} · $weeksLabel"
            if (absent) stateDescription = absentLabel
        },contentAlignment=Alignment.Center) {
        Column(Modifier.fillMaxWidth().padding(start=3.dp,end=3.dp,top=20.dp,bottom=6.dp),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(entry.group.name,Modifier.fillMaxWidth().testTag("semester-card-title"),style=ClassyType.footnoteEmphasized,
                color=ink,textAlign=TextAlign.Center,maxLines=titleLines,softWrap=titleLines>1,overflow=TextOverflow.Ellipsis)
            if (visibleSubtitle != null) Text(visibleSubtitle,
                Modifier.fillMaxWidth().testTag("semester-card-week-label").clearAndSetSemantics {},
                style=ClassyType.caption,color=ink,textAlign=TextAlign.Center,maxLines=2,softWrap=true,
                overflow=TextOverflow.Ellipsis)
        }
        if(count>1 && !absent) Box(Modifier.align(Alignment.TopEnd).padding(1.dp).heightIn(min=16.dp)
            .widthIn(min=16.dp).clip(ClassyShapes.capsule).background(c.contentPrimary).padding(horizontal=2.dp)
            .testTag("semester-conflict-${entry.group.id}"),contentAlignment=Alignment.Center) {
            Text(if(overflow) "+${count-1}" else "$count",color=c.page,style=ClassyType.caption,
                maxLines=1,softWrap=false)
        }
    }
}

@Composable
private fun SemesterCourseRow(group: SemesterCourse, table: TimeTableEntity, now: LocalDateTime, onClick: () -> Unit) {
    val c=ClassyTheme.colors;val dark=com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val progress=SemesterTimetable.progress(group.occurrences,table,now)
    val row=group.rows.first()
    val source=courseCardSource(row,group.rows,CourseAppearance.FILL,dark,
        LocalCourseColorSlots.current[CourseColorUtil.colorSeed(row)])
    val skin=rememberCourseCardSkin(CourseAppearance.FILL,source,row,dark,false,false,group.rows)
    val color=remember(skin.fill,c.card) { semesterProgressColor(skin.fill,c.card) }
    val dated=SemesterTimetable.hasStartDate(table)
    val counts=stringResource(R.string.semester_course_counts,progress.completed,progress.total)
    val lastWeek=group.occurrences.maxOfOrNull { SemesterTimetable.week(table,it.date) } ?: 0
    val remaining=if(progress.remaining==0) stringResource(R.string.semester_course_finished) else
        stringResource(R.string.semester_course_remaining,progress.remaining,lastWeek)
    Column(Modifier.fillMaxWidth().clip(ClassyShapes.card).background(c.card)
        .testTag("semester-course-${group.id}").noRippleClickable(feedbackShape=ClassyShapes.card,onClick=onClick)
        .semantics { role = Role.Button }
        .padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Box(metadataOpticalCenter(ClassyType.headline).size(7.dp).background(color,ClassyShapes.capsule))
            Text(group.name,Modifier.weight(1f).alignByBaseline(),style=ClassyType.headline,color=c.contentPrimary,maxLines=2,
                overflow=TextOverflow.Ellipsis)
            if(dated && LocalDensity.current.fontScale<1.3f) Text(counts,Modifier.alignByBaseline(),style=ClassyType.footnote,color=c.contentSecondary)
        }
        if(dated) {
            if(LocalDensity.current.fontScale>=1.3f) Text(counts,style=ClassyType.footnote,color=c.contentSecondary)
            LinearProgressIndicator(progress={ progress.fraction },modifier=Modifier.fillMaxWidth().height(3.dp),
                color=color,trackColor=c.fill)
            Text(remaining,style=ClassyType.footnote,color=c.contentSecondary)
        }
    }
}

@Composable
private fun SemesterCourseSheet(group: SemesterCourse, table: TimeTableEntity, now: LocalDateTime, current: Int,
    accent: Color, onDismiss: () -> Unit, onCalendar: (Long) -> Unit, onWeek: (Int) -> Unit) {
    val c=ClassyTheme.colors;val dark=com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val progress=SemesterTimetable.progress(group.occurrences,table,now)
    val row=group.rows.first()
    val source=courseCardSource(row,group.rows,CourseAppearance.FILL,dark,
        LocalCourseColorSlots.current[CourseColorUtil.colorSeed(row)])
    val skin=rememberCourseCardSkin(CourseAppearance.FILL,source,row,dark,false,false,group.rows)
    val color=remember(skin.fill,c.card) { semesterProgressColor(skin.fill,c.card) }
    val byWeek=remember(group,table) { group.occurrences.groupBy { SemesterTimetable.week(table,it.date) } }
    SemesterDetailPanel(onDismiss,tag="semester-course-sheet") { closeThen ->
            Text(group.name,style=ClassyType.courseDetailTitle,color=c.contentPrimary)
        if(SemesterTimetable.hasStartDate(table)) {
            Text(stringResource(R.string.semester_remaining_big,progress.remaining),style=ClassyType.emphasizedValue,
                color=c.contentPrimary)
            LinearProgressIndicator(progress={ progress.fraction },modifier=Modifier.fillMaxWidth().height(4.dp),
                color=color,trackColor=c.fill)
            Text(stringResource(R.string.semester_course_counts,progress.completed,progress.total),
                style=ClassyType.callout,color=c.contentSecondary)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("semester-sheet-weeks")) {
                (1..table.maxWeek).forEach { week ->
                    val dated=byWeek[week].orEmpty()
                    val finished=dated.isNotEmpty() && dated.all { SemesterTimetable.finished(it,table,now) }
                    val label=stringResource(R.string.semester_week_ranges,week.toString())
                    Column(Modifier.width(30.dp).heightIn(min=48.dp).testTag("semester-sheet-week-$week")
                        .then(if(dated.isNotEmpty()) Modifier.noRippleClickable { closeThen { onWeek(week) } } else Modifier)
                        .semantics { contentDescription=label; if(dated.isEmpty()) disabled() else role=Role.Button },
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(week.toString(),style=ClassyType.caption,color=c.contentPrimary)
                        Box(Modifier.size(24.dp,8.dp).clip(ClassyShapes.xs)
                            .background(if(finished) color else color.copy(alpha=if(dated.isNotEmpty()) .2f else .04f)))
                        Box(Modifier.width(16.dp).height(3.dp).background(if(week==current) accent else Color.Transparent,
                            ClassyShapes.capsule))
                    }
                }
            }
            val locale=LocalConfiguration.current.locales[0]
            val dateFormat=remember(locale) { DateTimeFormatter.ofPattern("MM-dd EEE",locale) }
            val next=SemesterTimetable.next(group,table,now)
            next.forEach { occurrence ->
                Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text(occurrence.date.format(dateFormat)+" · "+(occurrence.time ?: stringResource(R.string.semester_schedule_time_missing)),
                        style=ClassyType.calloutEmphasized,color=c.contentPrimary)
                    if(occurrence.course.room.isNotBlank()) Text(occurrence.course.room,style=ClassyType.callout,color=c.contentSecondary)
                }
            }
            val teachers=group.rows.map { it.teacher }.filter { it.isNotBlank() }.distinct().joinToString(" · ")
            if(teachers.isNotBlank()) Text(teachers,style=ClassyType.callout,color=c.contentSecondary)
            if(progress.outsideTerm>0) Text(stringResource(R.string.semester_outside_count,progress.outsideTerm),
                style=ClassyType.footnote,color=c.contentSecondary)
            if(progress.unknownTime>0) Text(stringResource(R.string.semester_unknown_time,progress.unknownTime),
                style=ClassyType.footnote,color=c.contentSecondary)
            TextButton(onClick={ closeThen { onCalendar(group.id) } },
                modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("semester-open-calendar")) {
                Text(stringResource(R.string.semester_view_calendar),color=c.contentPrimary)
            }
        } else {
            Text(stringResource(R.string.semester_start_missing),style=ClassyType.callout,color=c.contentSecondary)
            group.rows.forEach { entry ->
                Text(weekText((1..table.maxWeek).filter(entry::inWeek).toSet(),table.maxWeek),
                    style=ClassyType.callout,color=c.contentPrimary)
            }
        }
    }
}

@Composable private fun SemesterDetailPanel(onDismiss: () -> Unit, tag: String = "semester-conflict-sheet",
    content: @Composable ColumnScope.((() -> Unit) -> Unit) -> Unit) {
    val progress=remember { Animatable(0f) }
    val scope=rememberCoroutineScope()
    val reduced=LocalClassyGlass.current?.reducedMotion==true || !android.animation.ValueAnimator.areAnimatorsEnabled()
    var closing by remember { mutableStateOf(false) }
    fun closeThen(action: () -> Unit) {
        if(closing) return
        closing=true
        scope.launch {
            progress.animateTo(0f,if(reduced) tween(ClassyMotion.fadeMillis) else ClassyMotion.sheet.spec())
            onDismiss()
            action()
        }
    }
    CourseDetailCarrier(requested = true, onDismiss = { closeThen {} }) {
        LaunchedEffect(Unit) { progress.animateTo(1f,if(reduced) tween(ClassyMotion.fadeMillis) else ClassyMotion.sheet.spec()) }
        CourseDetailSurface(progress.value,reduced,onDismiss={ closeThen {} }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal=24.dp).padding(bottom=24.dp).testTag(tag),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                content { action -> closeThen(action) }
            }
        }
    }
}
