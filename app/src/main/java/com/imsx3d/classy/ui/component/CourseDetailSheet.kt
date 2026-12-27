package com.imsx3d.classy.ui.component

import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.screen.schedule.OccurrenceDeletion
import com.imsx3d.classy.ui.screen.schedule.OccurrenceFeedback
import com.imsx3d.classy.data.undo.UndoSnapshot
import com.imsx3d.classy.ui.screen.schedule.ScheduleState
import com.imsx3d.classy.ui.classy.ClassyDialog
import com.imsx3d.classy.ui.classy.rememberClassyOverlayState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.CoroutineScope
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import com.imsx3d.classy.ui.classy.ClassyTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.ConflictCluster
import com.imsx3d.classy.util.ConflictLayoutEngine
import com.imsx3d.classy.util.CourseDetailProgress
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun CourseDetailSheet(
    course: CourseEntity?,
    allCourses: List<CourseEntity> = emptyList(),
    onDismiss: () -> Unit,
    onEdit: ((CourseEntity) -> Boolean)? = null,
    onDefaultTopChanged: ((clusterKey: String, layerRepId: Long?) -> Unit)? = null,
    timeJson: String? = null,
    progress: CourseDetailProgress.Display? = null,
    date: LocalDate? = null,
    deletion: OccurrenceDeletion? = null,
    readState: (() -> ScheduleState)? = null,
    onDeleted: (OccurrenceFeedback) -> Unit = {},
    deleteMeeting: suspend (OccurrenceDeletion) -> UndoSnapshot? = { target ->
        com.imsx3d.classy.SleepyApp.get().repository.deleteCourseWeek(
            target.original, target.week, target.table, target.transfers
        )
    },
) {
    var preparedCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var preparedProgress by remember { mutableStateOf<CourseDetailProgress.Display?>(null) }
    var preparedDate by remember { mutableStateOf<LocalDate?>(null) }
    var editSnapshot by remember { mutableStateOf<CourseDetailEditSnapshot?>(null) }
    val handoff = LocalCourseEditHandoff.current
    val warmCandidate = preparedCourse?.let { cached -> allCourses.firstOrNull { it.id == cached.id } }
        ?: allCourses.firstOrNull()
    val canPrepare = LocalMainTabVisible.current && LocalCourseDetailWindowHost.current == null
    val idleReady = com.imsx3d.classy.ui.classy.rememberClassyModalIdlePreparation(
        course == null && canPrepare,
        warmCandidate)
    if (course != null) androidx.compose.runtime.SideEffect {
        preparedCourse = course
        preparedProgress = progress
        preparedDate = date
    }
    val renderedCourse = editSnapshot?.course ?: course ?: warmCandidate?.takeIf {
        canPrepare && (idleReady || it.id == preparedCourse?.id)
    }
    val renderedProgress = if (editSnapshot != null) editSnapshot?.progress
        else if (course != null) progress
        else preparedProgress.takeIf { renderedCourse?.id == preparedCourse?.id }
    val renderedDate = if (editSnapshot != null) editSnapshot?.date
        else if (course != null) date else preparedDate.takeIf { renderedCourse?.id == preparedCourse?.id }
    val renderedTimeJson = if (editSnapshot != null) editSnapshot?.timeJson else timeJson
    val renderedAllCourses = editSnapshot?.allCourses ?: allCourses
    val expansion = remember(renderedCourse?.id) { androidx.compose.animation.core.Animatable(0f) }
    val reduced = com.imsx3d.classy.ui.classy.glass.LocalClassyGlass.current?.reducedMotion ?: false
    val sheetMotion = if (reduced) tween<Float>(com.imsx3d.classy.ui.classy.ClassyMotion.fadeMillis)
        else com.imsx3d.classy.ui.classy.ClassyMotion.sheet.spec()
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun dismiss() {
        if (closing) return
        closing = true
        scope.launch {
            try {
                expansion.animateTo(0f, sheetMotion)
                onDismiss()
            } finally { closing = false }
        }
    }
    fun edit(displayed: CourseEntity) {
        if (closing || course == null || onEdit == null) return
        val request = handoff?.begin(displayed.id)
        if (handoff != null && request == null) return
        closing = true
        editSnapshot = CourseDetailEditSnapshot(displayed, progress, date, timeJson, allCourses)
        scope.launch {
            try {
                if (onEdit(displayed)) {
                    request?.contentPlaced?.await()
                    if (reduced) expansion.snapTo(0f)
                    else expansion.animateTo(0f, tween(CourseEditHandoffExitMillis))
                } else {
                    expansion.animateTo(0f, sheetMotion)
                    onDismiss()
                }
            } finally {
                if (request != null) handoff?.finish(request)
                editSnapshot = null
                closing = false
            }
        }
    }

    CourseDetailCarrier(course != null || editSnapshot != null, prewarm = true, prepareContent = renderedCourse != null,
        onDismiss = ::dismiss) { active ->
    androidx.compose.runtime.LaunchedEffect(renderedCourse?.id, active) {
        if (active) {
            if (!closing) expansion.animateTo(1f, sheetMotion)
        }
        else expansion.snapTo(0f)
    }
    if (renderedCourse != null) {
        val course = renderedCourse
        val clusterInfo: ConflictCluster? = remember(course, renderedAllCourses, renderedTimeJson) {
            val sameDay = renderedAllCourses.filter { it.day == course.day }
                .let { list -> if (renderedTimeJson == null) list else list.map { it.normalizeNode(renderedTimeJson) } }
            ConflictLayoutEngine.findClusters(sameDay, renderedTimeJson)
                .firstOrNull { it.courses.any { c -> c.id == course.id } }
                ?.takeIf { it.courses.size >= 2 }
        }

        CourseDetailSurface(expansion.value, reduced, onDismiss = ::dismiss) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                val detailTimes = com.imsx3d.classy.util.ScheduleMoment.lesson(course, renderedTimeJson.orEmpty())
                val days = androidx.compose.ui.res.stringArrayResource(R.array.day_names)
                val day = if (renderedDate != null) localizedScheduleDate(renderedDate) else days[(course.day - 1).coerceIn(0, 6)]
                val period = course.detailPeriodRange()?.let { stringResource(R.string.course_period_detail, it) }
                val clock = detailTimes?.let { "${it.start}–${it.end}" }
                val times = listOfNotNull(clock, period).joinToString(" · ")
                val scroll = androidx.compose.runtime.key(active, course.id, renderedDate) { rememberScrollState() }
                Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(scroll)
                    .padding(start = 24.dp, end = 24.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Event, null, Modifier.size(18.dp), tint = ClassyTheme.colors.accent)
                            Text(day, style = ClassyType.calloutEmphasized, color = ClassyTheme.colors.contentSecondary)
                        }
                        Text(course.courseName.ifBlank { stringResource(R.string.course_detail_title) },
                            Modifier.fillMaxWidth().semantics { heading() }, style = ClassyType.courseDetailTitle.copy(fontSize = ClassyType.scheduleTitle.fontSize, lineHeight = ClassyType.scheduleTitle.lineHeight))
                    }
                    val weekRange = if (course.startWeek == course.endWeek) {
                        stringResource(R.string.slot_summary_week_single, course.startWeek)
                    } else {
                        stringResource(R.string.slot_summary_week_range, course.startWeek, course.endWeek)
                    }
                    val repetition = when (course.type) {
                        1 -> stringResource(R.string.week_odd)
                        2 -> stringResource(R.string.week_even)
                        else -> null
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (times.isNotEmpty() || course.room.isNotBlank()) MeetingDetails(clock, period, course.room)
                        CourseDetailFacts(listOfNotNull(weekRange, repetition).joinToString(" · "),
                            course.teacher, renderedProgress, course.note)
                    }

                    if (clusterInfo != null) {
                        DefaultTopPickerSection(
                            cluster = clusterInfo,
                            onDefaultTopChanged = onDefaultTopChanged,
                            enabled = !closing
                        )
                    }

                }
                val canDelete = active && deletion != null && readState != null &&
                    deletion.original.id == course.id && deletion.original.tableId == course.tableId &&
                    renderedDate == deletion.occurrence.date
                if (onEdit != null || canDelete) {
                    val editAction: @Composable (Modifier) -> Unit = { modifier ->
                        if (onEdit != null) Button(onClick = { edit(course) }, enabled = !closing,
                            modifier = modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 14.dp),
                            shape = ClassyShapes.capsule,
                            colors = ButtonDefaults.buttonColors(containerColor = ClassyTheme.colors.contentPrimary,
                                contentColor = MaterialTheme.colorScheme.surface)) {
                            Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp))
                            Text(stringResource(R.string.course_detail_edit_course), Modifier.padding(start = 8.dp))
                        }
                    }
                    val deleteAction: @Composable () -> Unit = {
                        if (canDelete) {
                            androidx.compose.runtime.key(deletion) {
                                DeleteOccurrenceAction(deletion, day, times, readState, deleteMeeting, onDeleted, onDismiss, scope, !closing)
                            }
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                        val measure = rememberTextMeasurer()
                        val labels = listOf(stringResource(R.string.delete_this_meeting), stringResource(R.string.course_detail_edit_course))
                        val labelWidth = labels.sumOf { measure.measure(it, MaterialTheme.typography.labelLarge,
                            softWrap = false).size.width }
                        if (onEdit != null && canDelete && constraints.maxWidth >= labelWidth + with(LocalDensity.current) { 130.dp.roundToPx() }) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                deleteAction()
                                editAction(Modifier.weight(1f))
                            }
                        } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            editAction(Modifier.fillMaxWidth())
                            deleteAction()
                        }
                    }
                }
            }
        }
    }
    }
}

private const val CourseEditHandoffExitMillis = 150

private data class CourseDetailEditSnapshot(
    val course: CourseEntity,
    val progress: CourseDetailProgress.Display?,
    val date: LocalDate?,
    val timeJson: String?,
    val allCourses: List<CourseEntity>,
)

internal fun CourseEntity.detailPeriodRange(): String? = when {
    startNode < 1 || step < 1 -> null
    step == 1 -> startNode.toString()
    else -> "$startNode–${startNode + step - 1}"
}

@Composable
internal fun localizedScheduleDate(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EMMMd")
    return remember(date, locale, pattern) { date.format(DateTimeFormatter.ofPattern(pattern, locale)) }
}

@Composable
private fun DefaultTopPickerSection(
    cluster: ConflictCluster,
    onDefaultTopChanged: ((clusterKey: String, layerRepId: Long?) -> Unit)?,
    enabled: Boolean
) {
    val context = LocalContext.current
    val g = com.nevoit.glasense.theme.GlasenseTheme.colors

    val clusterKey = ConflictLayoutEngine.conflictClusterKey(cluster)

    val layers = remember(cluster) { ConflictLayoutEngine.chainGroups(cluster.courses) }
    if (layers.size < 2) return

    val defaultTopMap by AppPrefs.conflictDefaultTopFlow(context).collectAsState(initial = AppPrefs.getConflictDefaultTop(context))
    val savedRepId: Long? = defaultTopMap[clusterKey]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = stringResource(R.string.conflict_default_top_title),
            style = com.nevoit.glasense.theme.GlasenseTheme.type.subHeadlineEmphasized,
            color = g.content,
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
        )

        val automaticLabel = stringResource(R.string.conflict_default_top_auto)
        val choices = listOf(null to automaticLabel) + layers.map { layer ->
            layer.first().id to layer.joinToString("、") { it.courseName.ifBlank { "—" } }
        }
        val effectiveSavedRepId = savedRepId?.takeIf { id -> layers.any { it.first().id == id } }
        for ((layerRepId, label) in choices) {
            val selected = effectiveSavedRepId == layerRepId

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        onClick = {
                            if (selected) return@selectable
                            val rep = layerRepId
                            if (onDefaultTopChanged != null) {
                                onDefaultTopChanged(clusterKey, rep)
                            } else {
                                AppPrefs.putConflictDefaultTop(context, clusterKey, rep)
                            }
                        },
                        role = Role.RadioButton
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                com.imsx3d.classy.ui.component.GlasenseRadio(selected = selected)
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = g.content,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MeetingDetails(clock: String?, period: String?, room: String) {
    val colors = ClassyTheme.colors
    val density = LocalDensity.current
    val measure = rememberTextMeasurer()
    val large = ClassyType.title.copy(fontFeatureSettings = "tnum")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val timeWidth = clock?.let { measure.measure(it, large, softWrap = false).size.width } ?: 0
        val periodWidth = period?.let { measure.measure(it, ClassyType.callout, softWrap = false).size.width } ?: 0
        val roomWidth = measure.measure(room, ClassyType.headline, softWrap = false).size.width
        val fitsClock = timeWidth + with(density) { 32.dp.roundToPx() } <= constraints.maxWidth
        val timeColumn = maxOf(timeWidth, periodWidth) + with(density) { 36.dp.roundToPx() }
        val paired = clock != null && room.isNotBlank() &&
            timeColumn <= (constraints.maxWidth - with(density) { 20.dp.roundToPx() }) * .54f &&
            roomWidth + with(density) { 36.dp.roundToPx() } <= (constraints.maxWidth - with(density) { 20.dp.roundToPx() }) * .46f
        if (paired) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Box(Modifier.weight(.54f)) {
                    DetailRow(DetailIcon.Clock, stringResource(R.string.detail_meeting_time), large) {
                        Column {
                            Text(clock.orEmpty(), style = large)
                            if (period != null) Text(period, style = ClassyType.callout, color = colors.contentSecondary)
                        }
                    }
                }
                Box(Modifier.weight(.46f)) { MeetingRoom(room) }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (clock != null || period != null) {
                    val clockStyle = if (fitsClock) large else ClassyType.importantTime
                    val firstStyle = if (clock == null) ClassyType.headline else clockStyle
                    DetailRow(DetailIcon.Clock, stringResource(R.string.detail_meeting_time), firstStyle) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (clock != null) Text(clock, Modifier.alignByBaseline(),
                                style = clockStyle)
                            if (period != null) Text(period, Modifier.alignByBaseline(),
                                style = if (clock == null) ClassyType.headline else ClassyType.callout,
                                color = if (clock == null) colors.contentPrimary else colors.contentSecondary)
                        }
                    }
                }
                if (room.isNotBlank()) MeetingRoom(room)
            }
        }
    }
}

@Composable
private fun MeetingRoom(room: String) {
    val style = ClassyType.headline.copy(lineHeight = ClassyType.title.lineHeight)
    DetailRow(DetailIcon.Room, stringResource(R.string.course_field_room), style) {
        Text(room, Modifier.fillMaxWidth(), style = style)
    }
}

private enum class DetailIcon { Clock, Room, Teacher, Weeks, Note, Progress }

@Composable
private fun DetailRow(
    icon: DetailIcon,
    label: String?,
    firstStyle: TextStyle = ClassyType.body,
    fraction: Float = 0f,
    completed: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = ClassyTheme.colors
    val tint = when (icon) {
        DetailIcon.Clock, DetailIcon.Room, DetailIcon.Progress -> colors.accent
        else -> colors.contentSecondary
    }
    // Center on the first line's visible capitals and digits, independent of line spacing.
    val halfCap = with(LocalDensity.current) { (firstStyle.fontSize * .37f).roundToPx() }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.size(22.dp).alignBy { it.measuredHeight / 2 + halfCap }
            .semantics { if (label != null) contentDescription = label }) {
            val stroke = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun line(x: Float, y: Float, endX: Float, endY: Float) =
                drawLine(tint, Offset(x, y), Offset(endX, endY), stroke.width, StrokeCap.Round)
            fun outline(block: Path.() -> Unit) = drawPath(Path().apply(block), tint, style = stroke)
            scale(size.width / 22f, pivot = Offset.Zero) {
                when (icon) {
                    DetailIcon.Clock -> {
                        drawCircle(tint, 8.4f, Offset(11f, 11f), style = stroke)
                        outline { moveTo(11f, 6f); lineTo(11f, 11f); lineTo(14.5f, 13f) }
                    }
                    DetailIcon.Room -> {
                        outline {
                            moveTo(11f, 20f)
                            cubicTo(9f, 18f, 4f, 13.5f, 4f, 9f)
                            cubicTo(4f, -.2f, 18f, -.2f, 18f, 9f)
                            cubicTo(18f, 13.5f, 13f, 18f, 11f, 20f)
                            close()
                        }
                        drawCircle(tint, 2.4f, Offset(11f, 9f), style = stroke)
                    }
                    DetailIcon.Teacher -> {
                        drawCircle(tint, 3.6f, Offset(11f, 6.6f), style = stroke)
                        outline {
                            moveTo(3.4f, 19f)
                            cubicTo(3.4f, 10.8f, 18.6f, 10.8f, 18.6f, 19f)
                            close()
                        }
                    }
                    DetailIcon.Weeks -> {
                        drawRoundRect(tint, Offset(3f, 4f), Size(16f, 15f), CornerRadius(2f), style = stroke)
                        line(7f, 2.5f, 7f, 5.5f)
                        line(15f, 2.5f, 15f, 5.5f)
                        line(3f, 8.5f, 19f, 8.5f)
                    }
                    DetailIcon.Note -> {
                        drawRoundRect(tint, Offset(4f, 2.5f), Size(14f, 17f), CornerRadius(2f), style = stroke)
                        line(7.5f, 8f, 14.5f, 8f)
                        line(7.5f, 12f, 12f, 12f)
                    }
                    DetailIcon.Progress -> {
                        drawCircle(tint.copy(alpha = .16f), 8.4f, Offset(11f, 11f), style = stroke)
                        drawArc(tint, -90f, 360f * fraction, false, Offset(2.6f, 2.6f), Size(16.8f, 16.8f), style = stroke)
                        if (completed) outline { moveTo(7f, 11f); lineTo(10f, 14f); lineTo(15f, 8.5f) }
                    }
                }
            }
        }
        Box(Modifier.weight(1f).alignBy(FirstBaseline)) { content() }
    }
}

@Composable
internal fun CourseDetailFacts(weeks: String, teacher: String, progress: CourseDetailProgress.Display?, note: String) {
    val colors = ClassyTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val person: @Composable () -> Unit = {
            DetailRow(DetailIcon.Teacher, stringResource(R.string.course_field_teacher)) {
                Text(teacher, Modifier.fillMaxWidth(), color = colors.contentSecondary, style = ClassyType.body)
            }
        }
        val dates: @Composable () -> Unit = {
            DetailRow(DetailIcon.Weeks, stringResource(R.string.course_field_week)) {
                Text(weeks, Modifier.fillMaxWidth(), color = colors.contentSecondary, style = ClassyType.body)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val measure = rememberTextMeasurer()
            val available = constraints.maxWidth - with(LocalDensity.current) { 20.dp.roundToPx() }
            val inset = with(LocalDensity.current) { 36.dp.roundToPx() }
            fun fits(text: String, share: Float) =
                measure.measure(text, ClassyType.body, softWrap = false).size.width + inset <= available * share
            if (teacher.isNotBlank() && fits(teacher, .54f) && fits(weeks, .46f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Box(Modifier.weight(.54f)) { person() }
                    Box(Modifier.weight(.46f)) { dates() }
                }
            } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (teacher.isNotBlank()) person()
                dates()
            }
        }
        if (progress != null) Box(Modifier.padding(top = 8.dp)) { SessionProgress(progress) }
        if (note.isNotBlank()) DetailRow(DetailIcon.Note, stringResource(R.string.course_field_note)) {
            Text(note, Modifier.fillMaxWidth(), color = colors.contentSecondary, style = ClassyType.body)
        }
    }
}

@Composable
private fun SessionProgress(progress: CourseDetailProgress.Display) {
    val (ordinal, total, remaining) = progress.position
    val completed = progress.completedTotal
    val text = when {
        completed != null -> stringResource(R.string.schedule_occurrence_completed, completed)
        ordinal !in 1..total -> return
        remaining == 0 -> stringResource(R.string.schedule_occurrence_position, ordinal, total)
        else -> stringResource(R.string.schedule_occurrence, ordinal, total, remaining)
    }
    val colors = ClassyTheme.colors
    val fraction = if (completed != null) 1f else ordinal.toFloat() / total
    DetailRow(DetailIcon.Progress, null, ClassyType.calloutEmphasized, fraction, completed != null) {
        Text(text, Modifier.fillMaxWidth(), style = ClassyType.calloutEmphasized, color = colors.contentPrimary)
    }
}

@Composable
private fun DeleteOccurrenceAction(
    target: OccurrenceDeletion, day: String, times: String, readState: () -> ScheduleState,
    deleteMeeting: suspend (OccurrenceDeletion) -> UndoSnapshot?, onDeleted: (OccurrenceFeedback) -> Unit,
    dismiss: () -> Unit, sheetScope: CoroutineScope, enabled: Boolean,
) {
    val dialog = rememberClassyOverlayState("occurrence")
    val label = stringResource(R.string.delete_this_meeting)
    val row = target.original
    val message = stringResource(R.string.deleted_this_meeting, row.courseName, "$day $times".trimEnd())
    androidx.compose.material3.TextButton(onClick = { dialog.open() }, enabled = enabled && !dialog.busy,
        modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
        Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        Text(label, Modifier.padding(start = 6.dp), color = MaterialTheme.colorScheme.error)
    }
    ClassyDialog(dialog, title = stringResource(R.string.confirm_delete), confirmLabel = label, destructive = true,
        body = stringResource(R.string.delete_this_meeting_body, row.courseName, day, times, target.week),
        failureMessage = stringResource(R.string.course_delete_failed),
        onConfirm = {
            // Room may remove this action and its dialog before deleteMeeting returns.
            // Keep the confirmed write on the sheet, returning failures to the dialog for retry.
            sheetScope.async {
                runCatching {
                    check(target.matches(readState()))
                    val receipt = deleteMeeting(target)
                    onDeleted(OccurrenceFeedback(message, target, receipt))
                    dismiss()
                }
            }.await().getOrThrow()
        })
}
