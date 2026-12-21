package com.imsx3d.classy.ui.screen.mine

import com.imsx3d.classy.ui.classy.ClassyShapes
import android.os.Build
import androidx.compose.animation.animateContentSize
import com.imsx3d.classy.ui.component.sleepyContentSizeSpec
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.School
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.launch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.CustomThemeStore
import com.imsx3d.classy.ui.classy.ClassyButton
import com.imsx3d.classy.ui.classy.ClassyButtonStyle
import com.imsx3d.classy.ui.classy.ClassyNavigationBack
import com.imsx3d.classy.ui.classy.ClassySpace
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.component.SettingsSection
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsDisclosureRow
import com.imsx3d.classy.ui.component.settingsCard
import com.imsx3d.classy.ui.screen.studio.StudioPreferences
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.SleepyThemeProvider
import com.imsx3d.classy.ui.theme.ThemePresets
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.CourseColorUtil
import com.imsx3d.classy.util.CourseDimming
import com.nevoit.glasense.theme.GlasenseTheme

@Composable
fun GuideWelcomeScreen(onBack: () -> Unit, onImport: () -> Unit, showBack: Boolean = false) {
    val context = LocalContext.current
    val key by AppPrefs.themeKeyFlow(context).collectAsState(initial = AppPrefs.getThemeKey(context))
    val dark = GlasenseTheme.darkTheme
    SleepyThemeProvider(darkTheme = dark, themeKey = key) {
        val palette = rememberDefaultUiPalette(forScheduleDisplay = true)
        CompositionLocalProvider(LocalDefaultUiPalette provides palette) {
            MaterialTheme(colorScheme = palette?.appearanceSettingsScheme(MaterialTheme.colorScheme)
                ?: MaterialTheme.colorScheme) {
                WelcomeContent(onBack, onImport, showBack, key, dark)
            }
        }
    }
}

@Composable
private fun WelcomeContent(onBack: () -> Unit, onImport: () -> Unit, showBack: Boolean, key: String, dark: Boolean) {
    val colors = MaterialTheme.colorScheme
    val bodyScroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding()) {
        val wide = maxWidth >= 600.dp
        val short = maxHeight < 420.dp
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 560.dp)
                .fillMaxSize().padding(horizontal = ClassyLayout.pagePadding),
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(bodyScroll)
                    .padding(top = if (short) 8.dp else 24.dp, bottom = 4.dp)
                    .testTag("guide_welcome_body_scroll"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showBack) ClassyNavigationBack(onBack)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.guide_welcome), Modifier.semantics { heading() },
                        style = ClassyType.scheduleTitle, color = colors.onSurface)
                    Text(stringResource(R.string.guide_welcome_body), style = ClassyType.body,
                        color = colors.onSurfaceVariant)
                }
                WelcomeSchedulePreview()
                WelcomeThemeChoices(key, dark)
            }
            val importLabel = stringResource(R.string.guide_import)
            val skipLabel = stringResource(R.string.guide_skip)
            if (wide && short) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ClassyButton(importLabel, onImport, Modifier.weight(1f), prominent = true)
                    ClassyButton(skipLabel, onBack, Modifier.weight(1f), style = ClassyButtonStyle.Text)
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(vertical = if (short) 6.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ClassyButton(importLabel, onImport, Modifier.fillMaxWidth(), prominent = true)
                    ClassyButton(skipLabel, onBack, Modifier.fillMaxWidth(), style = ClassyButtonStyle.Text)
                }
            }
        }
    }
}

@Composable
private fun WelcomeSchedulePreview() {
    val colors = MaterialTheme.colorScheme
    val surface = colors.surfaceContainerLow
    Column(Modifier.fillMaxWidth().settingsCard(surface, ClassyShapes.card).padding(14.dp)
        .semantics(mergeDescendants = true) {}.testTag("guide_welcome_preview"),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.guide_welcome_sample), style = ClassyType.calloutEmphasized,
            color = colors.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(width = 3.dp, height = 32.dp).clip(ClassyShapes.capsule)
                .background(CourseColorUtil.softenedIndicator(colors.primary, surface)))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.guide_welcome_course), style = ClassyType.headline, color = colors.onSurface)
                Text(stringResource(R.string.guide_welcome_course_time), style = ClassyType.callout,
                    color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun WelcomeThemeChoices(key: String, dark: Boolean) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val system = key == ThemePresets.KEY_SYSTEM && Build.VERSION.SDK_INT >= 31
    val custom = remember(context, key) {
        key.takeIf { it.startsWith(ThemePresets.CUSTOM_KEY_PREFIX) }
            ?.removePrefix(ThemePresets.CUSTOM_KEY_PREFIX)
            ?.let { StudioPreferences.inlineTheme(context, it) ?: CustomThemeStore.getById(context, it) }
    }
    val preset = if (system || custom != null) null else ThemePresets.byKey(key)
    val current = when {
        system -> stringResource(R.string.theme_system)
        custom != null -> custom.name
        else -> stringResource(requireNotNull(preset).nameRes)
    }
    SettingsGroupCard {
        SettingsDisclosureRow(
            title = stringResource(R.string.guide_theme_choices),
            subtitle = current,
            expanded = expanded,
            onToggle = { expanded = !expanded },
        ) { active ->
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)) {
                Text(stringResource(R.string.guide_theme_immediate), style = ClassyType.callout,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(Modifier.fillMaxWidth().selectableGroup().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ThemePresets.selectable.forEach { choice ->
                        val name = stringResource(choice.nameRes)
                        val chosen = preset?.key == choice.key
                        val sample = if (dark) choice.dark else choice.light
                        val feedback = if (active) {
                            Modifier.noRippleClickable(feedbackShape = ClassyShapes.capsule,
                                feedbackHeight = 36.dp, feedbackWidth = 36.dp, feedbackTop = 6.dp) {
                                AppPrefs.setThemeKey(context, choice.key)
                            }
                        } else Modifier
                        Box(Modifier.size(ClassyLayout.minimumTouchTarget).then(feedback).semantics {
                            contentDescription = name
                            role = Role.RadioButton
                            selected = chosen
                        }, contentAlignment = Alignment.Center) {
                            Box(Modifier.size(36.dp).background(sample.primary, ClassyShapes.capsule),
                                contentAlignment = Alignment.Center) {
                                if (chosen) Icon(Icons.Outlined.Check, null,
                                    tint = sample.onPrimary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GuideScreen(onBack: () -> Unit, onTopic: (Int) -> Unit, onWelcome: () -> Unit) {
    var usageOpen by rememberSaveable { mutableStateOf(false) }
    if (usageOpen) com.imsx3d.classy.ui.component.ScheduleUsageDialog({ usageOpen = false })
    val titles = stringArrayResource(R.array.guide_topics)
    val subtitles = stringArrayResource(R.array.guide_topic_subtitles)
    ClassyScrollingPage(title = stringResource(R.string.guide_title), onBack = onBack,
        groupedSpacing = true, defaultAppearanceContent = true) {
        item(key = "guide-navigation") {
            Column(verticalArrangement = Arrangement.spacedBy(ClassySpace.sectionBottom)) {
                Text(stringResource(R.string.guide_subtitle), style = ClassyType.body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SettingsSection(stringResource(R.string.guide_navigation)) {
                    SettingsGroupCard {
                        SettingsGroupRow(title = stringResource(R.string.guide_replay), onClick = onWelcome)
                        SettingsGroupRow(title = stringResource(R.string.schedule_usage_title), onClick = { usageOpen = true })
                    }
                }
            }
        }
        item(key = "guide-timetable") {
            SettingsSection(stringResource(R.string.guide_group_timetable)) {
                SettingsGroupCard {
                    (0..2).forEach { index ->
                        SettingsGroupRow(title = titles[index], subtitle = subtitles[index], onClick = { onTopic(index) })
                    }
                }
            }
        }
        item(key = "guide-appearance") {
            SettingsSection(stringResource(R.string.guide_group_appearance)) {
                SettingsGroupCard {
                    (3..4).forEach { index ->
                        SettingsGroupRow(title = titles[index], subtitle = subtitles[index], onClick = { onTopic(index) })
                    }
                }
            }
        }
        item(key = "guide-planning") {
            SettingsSection(stringResource(R.string.guide_group_planning)) {
                SettingsGroupCard {
                    (5..7).forEach { index ->
                        SettingsGroupRow(title = titles[index], subtitle = subtitles[index], onClick = { onTopic(index) })
                    }
                }
            }
        }
    }
}

@Composable
fun GuideTopicScreen(topic: Int, onBack: () -> Unit, onOpen: () -> Unit, onDone: () -> Unit = onBack) {
    val index = topic.coerceIn(0, 7)
    val titles = stringArrayResource(R.array.guide_topics)
    val steps = stringArrayResource(R.array.guide_steps)
    val bodies = stringArrayResource(R.array.guide_bodies)
    var step by rememberSaveable(index) { mutableIntStateOf(0) }
    val offset = index * 3 + step
    val importTopic = index == 1
    val showImportExample = importTopic && step == 0
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    fun moveStep(next: Int) {
        step = next
        scope.launch { listState.scrollToItem(0) }
    }
    val palette = rememberDefaultUiPalette(forScheduleDisplay = true)
    val colors = MaterialTheme.colorScheme
    val topicText = palette?.text ?: colors.onBackground
    ClassyScrollingPage(title = titles[index], onBack = onBack, listState = listState,
        groupedSpacing = true,
        containerColor = palette?.surfaces?.base ?: colors.background) {
        item {
            Column {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.guide_step, step + 1, 3), color = MaterialTheme.colorScheme.primary)
                    Text(steps[offset], style = MaterialTheme.typography.titleLarge, color = topicText)
                    Text(bodies[offset], style = MaterialTheme.typography.bodyLarge, color = topicText)
                }
                if (showImportExample) {
                    Spacer(Modifier.height(ClassySpace.sectionBottom))
                    ImportSourcesExample()
                }
            }
        }
        if (!importTopic) item { Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.guide_sample), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                when (index) {
                    0 -> ReadExample()
                    2 -> EditExample()
                    3 -> AppearanceExample()
                    4 -> WidgetExample()
                    5 -> ReminderExample()
                    6 -> SemesterExample()
                    7 -> RoutineExample()
                }
            }
        } }
        item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ClassyButton(stringResource(if (step < 2) R.string.guide_next else R.string.guide_done),
                { if (step < 2) moveStep(step + 1) else onDone() }, Modifier.fillMaxWidth())
            if (step > 0) ClassyButton(stringResource(R.string.guide_previous), { moveStep(step - 1) },
                Modifier.fillMaxWidth(), style = ClassyButtonStyle.Text)
            if (!importTopic || step < 2) ClassyButton(
                stringResource(if (importTopic) R.string.import_title else R.string.guide_open),
                onOpen, Modifier.fillMaxWidth(), style = ClassyButtonStyle.Secondary,
            )
        } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, text -> FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(text) }) }
    }
}

@Composable
private fun ExampleCourse(name: String = stringResource(R.string.guide_example_course), bar: Boolean = false,
    centered: Boolean = true, completed: Boolean = false, expanded: Boolean = false, onClick: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val shape = ClassyShapes.rounded(16.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.surface)
        .then(if (onClick != null) Modifier.noRippleClickable(onClick) else Modifier)
        .animateContentSize(animationSpec = sleepyContentSizeSpec()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().alpha(CourseDimming.opacity(completed)).heightIn(min = 140.dp)
            .clip(ClassyShapes.rounded(12.dp)).background(if (bar) colors.surface else colors.primaryContainer)) {
            if (bar) Box(Modifier.padding(top = 12.dp, bottom = 12.dp).width(3.dp).height(116.dp)
                .clip(ClassyShapes.rounded(2.dp)).background(colors.primary))
            Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth().heightIn(min = 64.dp), contentAlignment = if (centered) Alignment.Center else Alignment.TopCenter) {
                    Text(name, style = MaterialTheme.typography.titleMedium,
                        color = if (bar) colors.onSurface else colors.onPrimaryContainer)
                }
                Text(stringResource(R.string.guide_example_room), style = MaterialTheme.typography.bodyMedium,
                    color = if (bar) colors.onSurfaceVariant else colors.onPrimaryContainer)
            }
        }
        if (expanded) {
            Text(stringResource(R.string.guide_detail), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.guide_example_time))
            Text(stringResource(R.string.guide_example_room))
        }
    }
}

@Composable
private fun ReadExample() {
    var week by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var ended by rememberSaveable { mutableStateOf(false) }
    Choices(listOf(stringResource(R.string.guide_week, 1), stringResource(R.string.guide_week, 2)), week) { week = it }
    Text(stringResource(R.string.guide_week, week + 1), style = MaterialTheme.typography.titleSmall)
    Text(stringResource(R.string.guide_tap_course), style = MaterialTheme.typography.bodyMedium)
    ExampleCourse(expanded = expanded, completed = ended, onClick = { expanded = !expanded })
    TextButton(onClick = { ended = !ended }) { Text(stringResource(if (ended) R.string.guide_normal else R.string.guide_ended)) }
}

@Composable
private fun ImportSourcesExample() {
    SettingsGroupCard {
        SettingsGroupRow(title = stringResource(R.string.import_jw),
            subtitle = stringResource(R.string.tc_import_jw_help),
            leading = { Icon(Icons.Outlined.School, contentDescription = null) })
        SettingsGroupRow(title = stringResource(R.string.import_paste),
            subtitle = stringResource(R.string.tc_import_paste_help),
            leading = { Icon(Icons.Outlined.Description, contentDescription = null) })
        SettingsGroupRow(title = stringResource(R.string.import_file),
            subtitle = stringResource(R.string.tc_import_file_help),
            leading = { Icon(Icons.Outlined.FileUpload, contentDescription = null) })
    }
}

@Composable
private fun EditExample() {
    val sample = stringResource(R.string.guide_example_course)
    var draft by rememberSaveable { mutableStateOf(sample) }
    var saved by rememberSaveable { mutableStateOf(sample) }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    ExampleCourse(name = saved)
    TextField(value = draft, onValueChange = { draft = it.take(80); confirmed = false },
        label = { Text(stringResource(R.string.guide_example_title)) }, modifier = Modifier.fillMaxWidth(), maxLines = 3,
        shape = com.imsx3d.classy.ui.theme.SleepyTheme.fieldShape,
        colors = com.imsx3d.classy.ui.theme.SleepyTheme.fieldColors())
    OutlinedButton(onClick = { saved = draft.trim(); confirmed = true }, enabled = draft.isNotBlank()) { Text(stringResource(R.string.guide_save)) }
    if (confirmed) Text(stringResource(R.string.guide_saved), color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun AppearanceExample() {
    var style by rememberSaveable { mutableIntStateOf(0) }
    var position by rememberSaveable { mutableIntStateOf(1) }
    ExampleCourse(bar = style == 1, centered = position == 1)
    Choices(listOf(stringResource(R.string.guide_fill), stringResource(R.string.guide_bar)), style) { style = it }
    Choices(listOf(stringResource(R.string.guide_top), stringResource(R.string.guide_center)), position) { position = it }
}

@Composable
private fun WidgetExample() {
    var choice by rememberSaveable { mutableIntStateOf(0) }
    val labels = listOf(R.string.guide_widget_small, R.string.guide_widget_today, R.string.guide_widget_two).map { stringResource(it) }
    val selected = choice.coerceIn(labels.indices)
    Choices(labels, selected) { choice = it }
    Text(labels[selected], style = MaterialTheme.typography.titleMedium)
    when (selected) {
        0 -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.guide_example_course), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.guide_notice_body))
        }
        1 -> ExampleCourse(bar = true, expanded = true)
        2 -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(R.string.guide_today, R.string.guide_tomorrow).forEach { day ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(day), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.guide_example_course), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.guide_notice_body))
                }
            }
        }
    }
    Text(stringResource(R.string.guide_widget_hint), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun ReminderExample() {
    var minutes by rememberSaveable { mutableIntStateOf(0) }
    val values = listOf(5, 10, 15)
    Choices(values.map { stringResource(R.string.guide_notify, it) }, minutes) { minutes = it }
    Surface(shape = ClassyShapes.rounded(16.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.guide_notify, values[minutes]), style = MaterialTheme.typography.labelMedium)
            Text(stringResource(R.string.guide_notice), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.guide_notice_body))
        }
    }
}

@Composable
private fun SemesterExample() {
    var week by rememberSaveable { mutableIntStateOf(0) }
    Text(stringResource(R.string.guide_week_pattern))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(4) { i -> Box(Modifier.weight(1f).height(28.dp).clip(ClassyShapes.rounded(6.dp))
            .background(if (i == week) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer)) }
    }
    Choices((1..4).map { stringResource(R.string.guide_week, it) }, week) { week = it }
    Text(stringResource(R.string.guide_pattern_date, 1 + week * 7), color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun RoutineExample() {
    var alternative by rememberSaveable { mutableStateOf(false) }
    ExampleCourse()
    Text(stringResource(if (alternative) R.string.guide_period_alt else R.string.guide_period), style = MaterialTheme.typography.titleMedium)
    OutlinedButton(onClick = { alternative = !alternative }) { Text(stringResource(R.string.guide_switch_period)) }
}
