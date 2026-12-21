package com.imsx3d.classy.ui.screen.mine

import androidx.activity.compose.BackHandler
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import com.imsx3d.classy.ui.theme.AdaptiveContentPolicy
import com.imsx3d.classy.ui.theme.noRippleClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.component.MetadataItem
import com.imsx3d.classy.ui.component.SettingsFamilyScaffold
import androidx.compose.material3.HorizontalDivider
import com.imsx3d.classy.ui.classy.ClassyHeaderIconButton
import com.imsx3d.classy.ui.classy.ClassyType
import androidx.compose.foundation.border
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.screen.schedule.ScheduleState
import com.imsx3d.classy.ui.screen.schedule.ScheduleViewModel
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.ui.component.settingsCard
import com.imsx3d.classy.ui.nav.CourseDetailTransitionDuration
import com.imsx3d.classy.ui.nav.opaqueChildPageTransform

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseListScreen(
    onBack: () -> Unit,
    onAddCourse: () -> Unit,
    viewModel: ScheduleViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val motionEnabled = !com.imsx3d.classy.ui.classy.glass.rememberSystemReducedMotion()
    CourseListContent(state, motionEnabled, onBack, onAddCourse)
}

@Composable
internal fun CourseListContent(
    state: ScheduleState,
    motionEnabled: Boolean,
    onBack: () -> Unit,
    onAddCourse: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val defaultPalette = rememberDefaultUiPalette(forScheduleDisplay = true)
    val logicalEndSign = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val pageSurface = defaultPalette?.surfaces?.base ?: colors.background
    val tableId = state.selectedTableId
    val loading = state.isCourseListLoading()
    val tableName = state.currentTable?.takeUnless { loading }?.name

    val grouped: List<CourseGroup> = remember(loading, state.courses) {
        if (loading) emptyList() else state.courses
            .groupBy { it.courseName.ifBlank { it.groupId } to it.teacher.trim() }
            .map { (key, rows) ->
                CourseGroup(
                    name = rows.first().courseName.ifBlank { key.first },
                    teacher = rows.first().teacher,
                    locations = rows.groupBy { it.room.trim() }
                        .map { (room, locationRows) -> CourseLocation(room, locationRows) }
                        .sortedBy { it.room }
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectionSourceId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(tableId, loading) {
        if (!loading && selectionSourceId != tableId) {
            selectedId = null
            selectionSourceId = tableId
        }
    }
    val onSelect: (Long) -> Unit = { id ->
        selectionSourceId = tableId
        selectedId = id
    }
    val selected = if (!loading && selectionSourceId == tableId) {
        grouped.firstOrNull { group ->
            group.locations.any { location -> location.rows.any { it.id == selectedId } }
        }
    } else null
    val hasSelectedCourse by rememberUpdatedState(selected != null)
    val listState = rememberLazyListState()
    val detailState = rememberSaveable(selectedId, saver = androidx.compose.foundation.lazy.LazyListState.Saver) {
        androidx.compose.foundation.lazy.LazyListState()
    }
    BackHandler(enabled = selected != null) { selectedId = null }

    BoxWithConstraints(Modifier.fillMaxSize().background(pageSurface)) {
        val density = LocalDensity.current
        val horizontalInsets = WindowInsets.safeDrawing.getLeft(density, androidx.compose.ui.unit.LayoutDirection.Ltr) +
            WindowInsets.safeDrawing.getRight(density, androidx.compose.ui.unit.LayoutDirection.Ltr)
        val verticalInsets = WindowInsets.safeDrawing.getTop(density) + WindowInsets.safeDrawing.getBottom(density)
        val wide = AdaptiveContentPolicy.showCourseDetailPane(
            maxWidth.value - with(density) { horizontalInsets.toDp().value },
            maxHeight.value - with(density) { verticalInsets.toDp().value }, density.fontScale
        )
        key(tableId, loading) {
            Row(Modifier.fillMaxSize()) {
                if (wide) {
                    Box(Modifier.width(320.dp * density.fontScale.coerceAtLeast(1f))) {
                        CourseMasterPane(grouped, selected, tableName, listState, loading = loading,
                            onSelect = onSelect,
                            onBack = { if (selected != null) selectedId = null else onBack() },
                            onAddCourse = onAddCourse)
                    }
                }
                val timeJson = if (selected != null) state.effectiveCurrentTable?.timeJson.orEmpty() else ""
                androidx.compose.animation.AnimatedContent(
                    targetState = CourseDetailScene(selected, detailState, timeJson),
                    modifier = Modifier.weight(1f).fillMaxSize().clipToBounds(),
                    transitionSpec = {
                        if (!wide) {
                            val entering = targetState.group != null
                            val page = opaqueChildPageTransform(entering, logicalEndSign, motionEnabled)
                            if (entering && motionEnabled) {
                                ContentTransform(
                                    targetContentEnter = page.targetContentEnter,
                                    initialContentExit = ExitTransition.KeepUntilTransitionsFinished,
                                    targetContentZIndex = page.targetContentZIndex,
                                    sizeTransform = page.sizeTransform,
                                )
                            } else page
                        } else if (!motionEnabled) {
                            androidx.compose.animation.ContentTransform(
                                androidx.compose.animation.EnterTransition.None,
                                androidx.compose.animation.ExitTransition.None,
                            )
                        } else androidx.compose.animation.ContentTransform(
                            targetContentEnter = androidx.compose.animation.fadeIn(
                                androidx.compose.animation.core.tween(
                                    durationMillis = CourseDetailTransitionDuration / 2,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing,
                                )
                            ),
                            initialContentExit = androidx.compose.animation.fadeOut(
                                androidx.compose.animation.core.tween(
                                    durationMillis = CourseDetailTransitionDuration,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing,
                                )
                            ),
                            targetContentZIndex = 1f,
                        )
                    },
                    contentKey = { it.group?.id },
                    label = "course-detail"
                ) { scene ->
                    val group = scene.group
                    if (group != null) {
                        SettingsFamilyScaffold(
                            title = group.name,
                            onBack = { selectedId = null },
                            listState = scene.scrollState,
                            verticalSpacing = 12.dp,
                        ) {
                            if (group.teacher.isNotBlank()) item(key = "teacher") {
                                MetaRow(Icons.Outlined.Person, group.teacher, MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            group.locations.forEach { location ->
                                if (location.room.isNotBlank()) item(key = "room-${location.room}") {
                                    MetaRow(Icons.Outlined.LocationOn, location.room, heading = true)
                                }
                                item(key = "times-${location.room}") {
                                    CourseLocationSchedule(location, scene.timeJson)
                                }
                            }
                        }
                    } else if (wide) {
                        if (grouped.isNotEmpty()) {
                            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
                                contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.course_list_select_hint), color = colors.onSurfaceVariant)
                            }
                        }
                    } else {
                        CourseMasterPane(grouped, null, tableName, listState, loading = loading,
                            onSelect = { if (!hasSelectedCourse) onSelect(it) },
                            onBack = { if (!hasSelectedCourse) onBack() },
                            onAddCourse = { if (!hasSelectedCourse) onAddCourse() })
                    }
                }
            }
        }
    }
}

internal fun ScheduleState.isCourseListLoading(): Boolean = loading ||
    (selectedTableId != null && currentTable == null) ||
    courses.any { it.tableId != selectedTableId }

private data class CourseDetailScene(
    val group: CourseGroup?,
    val scrollState: androidx.compose.foundation.lazy.LazyListState,
    val timeJson: String,
)

@Composable
private fun CourseMasterPane(
    grouped: List<CourseGroup>,
    selectedGroup: CourseGroup?,
    tableName: String?,
    listState: androidx.compose.foundation.lazy.LazyListState,
    loading: Boolean,
    onSelect: (Long) -> Unit,
    onBack: () -> Unit,
    onAddCourse: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    SettingsFamilyScaffold(
        title = stringResource(R.string.course_list_title),
        onBack = onBack,
        actions = {
            ClassyHeaderIconButton(
                Icons.Outlined.Add, stringResource(R.string.manage_manual_add), onClick = onAddCourse,
            )
        },
        listState = listState,
        verticalSpacing = 12.dp,
    ) {
        if (loading) {
            item { CourseListLoading() }
        } else if (grouped.isEmpty()) {
            item { Text(stringResource(R.string.course_list_empty), color = colors.onSurfaceVariant) }
        } else {
            if (!tableName.isNullOrBlank()) item {
                Text(tableName, color = MaterialTheme.colorScheme.onSurfaceVariant, style = ClassyType.callout)
            }
            items(grouped, key = { it.id }) { group ->
                val isSelected = group.id == selectedGroup?.id
                val palette = LocalDefaultUiPalette.current
                val rowColors = MaterialTheme.colorScheme
                val foreground = if (isSelected && palette == null) rowColors.onPrimaryContainer else rowColors.onSurface
                val cardSurface = palette?.surfaces?.card
                    ?: if (isSelected) rowColors.primaryContainer else rowColors.surfaceContainer
                Row(
                    Modifier.fillMaxWidth()
                        .settingsCard(cardSurface)
                        .then(if (palette != null) Modifier.border(.5.dp, palette.groupOutline, ClassyShapes.xl) else Modifier)
                        .noRippleClickable(feedbackShape = ClassyShapes.xl) { onSelect(group.id) }
                        .semantics(mergeDescendants = true) { selected = isSelected }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(group.name, style = ClassyType.headline, color = foreground)
                        val count = stringResource(R.string.course_list_arrangements, group.locations.sumOf { it.rows.size })
                        Text(listOf(group.teacher.takeIf { it.isNotBlank() }, count).filterNotNull().joinToString(" · "),
                            style = ClassyType.callout,
                            color = if (isSelected && palette == null) foreground else rowColors.onSurfaceVariant)
                    }
                    Icon(
                        if (isSelected) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (isSelected) foreground else rowColors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseListLoading() {
    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun CourseLocationSchedule(location: CourseLocation, timeJson: String) {
    Column(Modifier.fillMaxWidth()) {
        location.rows.forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider(thickness = androidx.compose.ui.unit.Dp.Hairline,
                color = LocalDefaultUiPalette.current?.divider ?: MaterialTheme.colorScheme.outlineVariant)
            ArrangementRow(row, timeJson)
        }
    }
}

@Composable
private fun MetaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    foreground: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    heading: Boolean = false,
) {
    MetadataItem(text, icon, foreground, if (heading) ClassyType.headline else ClassyType.callout,
        modifier = Modifier.fillMaxWidth(),
        textModifier = if (heading) Modifier.semantics { heading() } else Modifier,
        iconGap = 6.dp)
}

@Composable
private fun ArrangementRow(row: CourseEntity, timeJson: String) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val dayLabel = stringResource(
        when (row.day) {
            1 -> R.string.day_short_1
            2 -> R.string.day_short_2
            3 -> R.string.day_short_3
            4 -> R.string.day_short_4
            5 -> R.string.day_short_5
            6 -> R.string.day_short_6
            7 -> R.string.day_short_7
            else -> R.string.day_short_1
        }
    )
    val lesson = com.imsx3d.classy.util.ScheduleMoment.lesson(row, timeJson)
    val timeLabel = lesson?.let { "${it.start.toString().take(5)}–${it.end.toString().take(5)}" }
        ?: if ((row.ownTime || row.isIrregularTime) && row.startTime.isNotBlank() && row.endTime.isNotBlank()) {
            "${row.startTime}–${row.endTime}"
        } else row.shortNodeString(context)
    val weekQualifier = when (row.type) {
        1 -> stringResource(R.string.week_odd)
        2 -> stringResource(R.string.week_even)
        else -> null
    }
    val weekRange = if (row.startWeek == row.endWeek) {
        stringResource(R.string.slot_summary_week_single, row.startWeek)
    } else {
        stringResource(R.string.semester_week_ranges, "${row.startWeek}–${row.endWeek}")
    }
    val weekLabel = weekRange +
        (weekQualifier?.let { " · $it" } ?: "")
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "$dayLabel · $timeLabel",
            style = ClassyType.body,
            color = colors.onSurface
        )
        Text(
            text = weekLabel,
            style = ClassyType.callout,
            color = colors.onSurfaceVariant
        )
    }
}

private data class CourseGroup(
    val name: String,
    val teacher: String,
    val locations: List<CourseLocation>
) {
    val id: Long get() = locations.first().rows.first().id
}

private data class CourseLocation(
    val room: String,
    val rows: List<CourseEntity>
)
