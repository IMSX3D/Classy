package com.imsx3d.classy.ui.screen.mine

import com.imsx3d.classy.ui.component.SettingsResetFeedback
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.draw.alpha

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalTonalElevationEnabled
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

import com.imsx3d.classy.ui.component.SettingsSwitchRow
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.component.SettingsRowSegmented
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.SectionHeader
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsChoiceRow
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import com.imsx3d.classy.ui.component.CourseSkinPreview
import com.imsx3d.classy.ui.component.LocalCourseGridReadOnly
import com.imsx3d.classy.ui.nav.opaqueChildPageTransform
import com.imsx3d.classy.ui.theme.CustomSchemeDeriver
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.DefaultUiPalette
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.LocalHasCustomTheme
import com.imsx3d.classy.ui.theme.LocalPrimaryActionColors
import com.imsx3d.classy.ui.theme.LocalResolvedMaterialScheme
import com.imsx3d.classy.ui.theme.LocalSurfaceLadder
import com.imsx3d.classy.ui.theme.PrimaryActionColors
import com.imsx3d.classy.ui.theme.SurfaceLadder
import com.imsx3d.classy.ui.theme.primaryActionColors
import com.nevoit.glasense.theme.GlasenseColors
import com.nevoit.glasense.theme.GlasenseTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.theme.ThemePreset
import com.imsx3d.classy.ui.theme.ThemePresets
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.data.CustomThemeStore
import com.imsx3d.classy.ui.component.sleepyExpandEnter
import com.imsx3d.classy.ui.component.sleepyExpandExit
import com.imsx3d.classy.util.CourseAppearance
import com.imsx3d.classy.ui.component.LocalCourseContrastPreview
import com.imsx3d.classy.ui.component.SettingsSliderRow
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.ui.classy.ClassyGroup
import com.imsx3d.classy.ui.classy.ClassyIcon
import com.imsx3d.classy.ui.classy.ClassyRow
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassySpace
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.classy.glass.ClassyMaterial
import com.imsx3d.classy.ui.classy.glass.ClassyMaterialChoice
import com.imsx3d.classy.ui.classy.glass.ClassyMaterialPolicy
import com.imsx3d.classy.ui.classy.glass.rememberPowerSaveMode
import com.imsx3d.classy.ui.classy.glass.rememberSystemReducedMotion
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    themeMode: String = AppPrefs.THEME_MODE_SYSTEM,
    onThemeModeChange: (String) -> Unit = {},
    dockMaterial: ClassyMaterialChoice = ClassyMaterialChoice.Auto,
    onDockMaterialChange: (ClassyMaterialChoice) -> Unit = {},
    dockThemeTint: Boolean = false,
    onDockThemeTintChange: (Boolean) -> Unit = {},
    dockClarity: Float = com.imsx3d.classy.ui.classy.glass.ClassyGlassTokens.DEFAULT_CLARITY,
    onDockClarityChange: (Float) -> Unit = {},
    onOpenBackground: () -> Unit = {},
    onOpenStudio: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var resetVersion by remember { mutableIntStateOf(0) }
    var courseAppearance by remember(resetVersion) { mutableStateOf(AppPrefs.getCourseAppearance(context)) }
    var showCurrentCourse by remember(resetVersion) { mutableStateOf(AppPrefs.getShowCurrentCourse(context)) }
    val colors = MaterialTheme.colorScheme
    val currentKey by remember(context) { AppPrefs.themeKeyFlow(context) }
        .collectAsState(initial = AppPrefs.getThemeKey(context))
    val selectedMode = themeMode
    val defaultPalette = rememberDefaultUiPalette(forScheduleDisplay = true)
    var expandedChoice by remember { mutableStateOf<String?>(null) }

    var themeLibraryExpanded by rememberSaveable { mutableStateOf(false) }
    val customThemeVersion by remember(context) { CustomThemeStore.changes(context) }.collectAsState(initial = "")
    val customThemes = remember(context, customThemeVersion) { CustomThemeStore.getAll(context) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingThemeId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingTheme = remember(context, editingThemeId) {
        editingThemeId?.let { CustomThemeStore.getById(context, it) }
    }
    val editorVisible = showEditor && (editingThemeId == null || editingTheme != null)
    val editorTransition = updateTransition(editorVisible, label = "Custom theme editor")
    val editorMounted = editorVisible || editorTransition.currentState ||
        editorTransition.targetState || editorTransition.isRunning
    val editorExiting = editorMounted && !editorVisible
    val editorMotionEnabled = !rememberSystemReducedMotion()
    val editorDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val editorEnter = remember(editorDirection, editorMotionEnabled) {
        opaqueChildPageTransform(true, editorDirection, editorMotionEnabled).targetContentEnter
    }
    val editorExit = remember(editorDirection, editorMotionEnabled) {
        opaqueChildPageTransform(false, editorDirection, editorMotionEnabled).initialContentExit
    }

    fun openEditor(id: String?) {
        if (editorTransition.currentState || editorTransition.targetState || editorTransition.isRunning) return
        if (showEditor && (editingThemeId == null || editingTheme != null)) return
        editingThemeId = id
        showEditor = true
    }

    val widgetScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    fun refreshWidgets() {
        widgetScope.launch { com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(context) }
    }

    fun selectTheme(key: String) {
        if (AppPrefs.getThemeKey(context) == key) return
        AppPrefs.setThemeKey(context, key)
        refreshWidgets()
    }

    fun reset(group: com.imsx3d.classy.util.PreferenceGroup) {
        if (!SettingsResetFeedback.preferences(context, group) {
            AppPrefs.resetGroup(context, group)
        }) return
        resetVersion++
        if (group == com.imsx3d.classy.util.PreferenceGroup.Material) {
            onDockMaterialChange(AppPrefs.getDockMaterialChoice(context))
            onDockThemeTintChange(AppPrefs.isDockThemeTint(context))
            onDockClarityChange(AppPrefs.getDockClarity(context))
        }
        if (group == com.imsx3d.classy.util.PreferenceGroup.Theme) onThemeModeChange(AppPrefs.getThemeMode(context))
        refreshWidgets()
    }
    @Composable
    fun AppearanceChoice(
        key: String,
        title: String,
        options: List<String>,
        selectedKey: Int,
        onSelect: (Int) -> Unit,
        subtitle: String? = null,
    ) {
        SettingsChoiceRow(
            title = title,
            options = options,
            selectedKey = selectedKey,
            onSelect = { if (it != selectedKey) onSelect(it) },
            subtitle = subtitle,
            expanded = expandedChoice == key,
            onExpandedChange = { open ->
                if (open) expandedChoice = key
                else if (expandedChoice == key) expandedChoice = null
            },
        )
    }
    ClassyScrollingPage(
        title = stringResource(R.string.mine_appearance),
        onBack = onBack,
        verticalSpacing = 12.dp,
        groupedSpacing = defaultPalette != null,
        containerColor = defaultPalette?.surfaces?.base ?: colors.background,
        headerSurface = defaultPalette?.navigationControlSurface,
        defaultAppearanceContent = defaultPalette != null,
    ) {

        item(key = "appearance-theme-library") {
            SettingsGroupCard {
                com.imsx3d.classy.ui.component.SettingsGroupRow(
                    title = stringResource(R.string.studio_title),
                    onClick = { onOpenStudio("Schemes") },
                    trailing = if (defaultPalette == null) null else {{ AppearanceNavigationArrow() }},
                )
                SettingsRowDivider()
                com.imsx3d.classy.ui.component.SettingsGroupRow(
                    title = stringResource(R.string.studio_theme),
                    onClick = { onOpenStudio("Theme") },
                    trailing = if (defaultPalette == null) null else {{ AppearanceNavigationArrow() }},
                )
                SettingsRowDivider()
                com.imsx3d.classy.ui.component.SettingsGroupRow(
                    title = stringResource(R.string.theme_library),
                    onClick = { themeLibraryExpanded = !themeLibraryExpanded },
                    trailing = {
                        Icon(
                            if (themeLibraryExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
            AnimatedVisibility(themeLibraryExpanded, enter = sleepyExpandEnter(), exit = sleepyExpandExit()) {
                ThemeLibrary(
                    customThemes = customThemes,
                    currentKey = currentKey,
                    usingMissingCustomFallback = currentKey.startsWith(ThemePresets.CUSTOM_KEY_PREFIX) &&
                        !LocalHasCustomTheme.current && customThemes.none {
                            currentKey == ThemePresets.CUSTOM_KEY_PREFIX + it.id
                        },
                    onSelect = ::selectTheme,
                    onEdit = { id -> openEditor(id) },
                )
            }
        }

        item {
            SettingsGroupCard {
                AppearanceChoice(
                    key = "theme-mode",
                    title = stringResource(R.string.theme_mode_row),
                    options = listOf(
                        stringResource(R.string.theme_system),
                        stringResource(R.string.theme_mode_light),
                        stringResource(R.string.theme_mode_dark),
                    ),
                    selectedKey = when (selectedMode) {
                        AppPrefs.THEME_MODE_LIGHT -> 1
                        AppPrefs.THEME_MODE_DARK -> 2
                        else -> 0
                    },
                    onSelect = { index ->
                        val mode = when (index) {
                            1 -> AppPrefs.THEME_MODE_LIGHT
                            2 -> AppPrefs.THEME_MODE_DARK
                            else -> AppPrefs.THEME_MODE_SYSTEM
                        }
                        if (mode != selectedMode) {
                            AppPrefs.setThemeMode(context, mode)
                            onThemeModeChange(mode)
                            refreshWidgets()
                        }
                    },
                )
                if (defaultPalette != null) {
                    com.imsx3d.classy.ui.component.SettingsResetRow(secondary = false, modifier = Modifier.testTag("appearance-reset-Theme")) { reset(com.imsx3d.classy.util.PreferenceGroup.Theme) }
                }
            }
        }
        if (defaultPalette == null) item { SettingsGroupCard {
            com.imsx3d.classy.ui.component.SettingsResetRow(secondary = false, modifier = Modifier.testTag("appearance-reset-Theme")) { reset(com.imsx3d.classy.util.PreferenceGroup.Theme) }
        } }

        item {
            SettingsGroupCard {
                CourseAppearanceChoices(
                    selected = courseAppearance,
                    onSelect = {
                        courseAppearance = it
                        AppPrefs.setCourseAppearance(context, it)
                        refreshWidgets()
                    }
                )
                SettingsRowDivider()
                SettingsSwitchRow(title = stringResource(R.string.settings_show_current_course),
                    checked = showCurrentCourse, onCheckedChange = {
                        showCurrentCourse = it
                        AppPrefs.setShowCurrentCourse(context, it)
                    })
                SettingsRowDivider()
                AppearanceChoice(
                    key = "period-axis",
                    title = stringResource(R.string.settings_period_axis),
                    options = androidx.compose.ui.res.stringArrayResource(R.array.period_axis_styles).toList(),
                    selectedKey = AppPrefs.getPeriodAxisStyle(context).ordinal,
                    onSelect = { AppPrefs.setPeriodAxisStyle(context, com.imsx3d.classy.util.PeriodAxisStyle.entries[it]) },
                )
                SettingsRowDivider()
                AppearanceChoice(
                    key = "course-time",
                    title = stringResource(R.string.settings_course_time),
                    options = androidx.compose.ui.res.stringArrayResource(R.array.course_time_modes).toList(),
                    selectedKey = AppPrefs.getCourseTimeMode(context).ordinal,
                    onSelect = { AppPrefs.setCourseTimeMode(context, com.imsx3d.classy.util.CourseTimeMode.entries[it]) })
                SettingsRowDivider()
                AppearanceChoice(
                    key = "grid-divider",
                    title = stringResource(R.string.settings_grid_divider),
                    options = androidx.compose.ui.res.stringArrayResource(R.array.grid_divider_modes).toList(),
                    selectedKey = AppPrefs.getGridDividerMode(context).ordinal,
                    onSelect = { AppPrefs.setGridDividerMode(context, com.imsx3d.classy.util.GridDividerMode.entries[it]) },
                )
                SettingsRowDivider()
                SettingsSwitchRow(title = stringResource(R.string.settings_collapse_completed),
                    subtitle = stringResource(R.string.settings_collapse_completed_hint),
                    checked = AppPrefs.isCollapseCompleted(context), onCheckedChange = {
                        AppPrefs.setCollapseCompleted(context, it)
                        refreshWidgets()
                    })
                SettingsRowDivider()
                AppearanceChoice(
                    key = "completed-grid",
                    title = stringResource(R.string.settings_completed_grid),
                    subtitle = stringResource(R.string.settings_completed_grid_hint),
                    options = androidx.compose.ui.res.stringArrayResource(R.array.completed_grid_modes).toList(),
                    selectedKey = AppPrefs.getCompletedGridMode(context).ordinal,
                    onSelect = {
                        AppPrefs.setCompletedGridMode(context, com.imsx3d.classy.util.CompletedGridMode.entries[it])
                        refreshWidgets()
                    })
                com.imsx3d.classy.ui.component.SettingsResetRow(secondary = false, modifier = Modifier.testTag("appearance-reset-CourseDisplay")) { reset(com.imsx3d.classy.util.PreferenceGroup.CourseDisplay) }
            }
        }
        item {
            SettingsGroupCard {
                com.imsx3d.classy.ui.component.SettingsGroupRow(title = stringResource(R.string.settings_course_colors),
                    onClick = { onOpenStudio("Courses") },
                    trailing = if (defaultPalette == null) null else {{ AppearanceNavigationArrow() }})
                SettingsRowDivider()
                com.imsx3d.classy.ui.component.SettingsGroupRow(title = stringResource(R.string.studio_material),
                    onClick = { onOpenStudio("Material") },
                    trailing = if (defaultPalette == null) null else {{ AppearanceNavigationArrow() }})
                if (defaultPalette == null) {
                    SettingsRowDivider()
                    com.imsx3d.classy.ui.component.SettingsGroupRow(title = stringResource(R.string.settings_scene_accent),
                        onClick = { onOpenStudio("Theme") })
                }
            }
        }

        item {
            if (defaultPalette == null) {
                com.imsx3d.classy.ui.component.ScheduleBackgroundSettings(onOpenBackground)
            } else {
                SettingsGroupCard {
                    com.imsx3d.classy.ui.component.SettingsGroupRow(
                        title = stringResource(R.string.background_title),
                        onClick = onOpenBackground,
                        trailing = { AppearanceNavigationArrow() },
                    )
                }
            }
        }

        if (com.imsx3d.classy.BuildConfig.DEBUG) {
            item {
                SettingsGroupCard {
                    com.imsx3d.classy.ui.component.SettingsGroupRow(
                        title = stringResource(R.string.glass_sample_entry),
                        onClick = {
                            context.startActivity(android.content.Intent().setClassName(context, "com.imsx3d.classy.debug.GlassSampleActivity"))
                        }
                    )
                    com.imsx3d.classy.ui.component.SettingsGroupRow(
                        title = stringResource(R.string.schedule_proto_entry),
                        onClick = {
                            context.startActivity(android.content.Intent().setClassName(context, "com.imsx3d.classy.debug.ScheduleProtoActivity"))
                        }
                    )
                }
            }
        }

        item {
            com.imsx3d.classy.ui.component.AppearanceAdvanced()
        }
    }

    if (editorMounted) {
        Box(
            Modifier.fillMaxSize().zIndex(if (editorExiting) 1f else 0f).pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
        )
    }
    editorTransition.AnimatedVisibility(
        visible = { it },
        modifier = Modifier.fillMaxSize().clipToBounds(),
        enter = editorEnter,
        exit = editorExit,
    ) {
        val editorTheme = remember { editingTheme }
        val livePalette = ThemeEditorPalette(
            material = MaterialTheme.colorScheme,
            glasense = GlasenseTheme.colors,
            dark = GlasenseTheme.darkTheme,
            ladder = LocalSurfaceLadder.current,
            actions = primaryActionColors(),
            defaultUi = LocalDefaultUiPalette.current,
            resolvedMaterial = LocalResolvedMaterialScheme.current,
            tonalElevationEnabled = LocalTonalElevationEnabled.current
        )
        var exitingPalette by remember { mutableStateOf<ThemeEditorPalette?>(null) }
        fun retainEditorPaletteForExit() {
            if (exitingPalette == null) exitingPalette = livePalette
        }
        fun closeEditor() {
            retainEditorPaletteForExit()
            showEditor = false
            editingThemeId = null
        }
        (exitingPalette ?: livePalette).Provide {
            CustomThemeEditorScreen(
                editing = editorTheme,
                nextThemeNumber = remember { customThemes.size + 1 },
                isSelectedTheme = editorTheme != null && currentKey == ThemePresets.CUSTOM_KEY_PREFIX + editorTheme.id,
                onBack = { closeEditor() },
                onSaved = { saved ->
                    if (showEditor && exitingPalette == null) {
                        retainEditorPaletteForExit()
                        try {
                            CustomThemeStore.save(context, saved)
                            AppPrefs.setThemeKey(context, ThemePresets.CUSTOM_KEY_PREFIX + saved.id)
                            refreshWidgets()
                            closeEditor()
                        } finally {
                            if (showEditor) exitingPalette = null
                        }
                    }
                },
                onDeleted = { id ->
                    retainEditorPaletteForExit()
                    try {
                        CustomThemeStore.delete(context, id)
                        refreshWidgets()
                    } catch (failure: Exception) {
                        exitingPalette = null
                        throw failure
                    }
                },
                onDeletionClosed = { closeEditor() }
            )
        }
    }
    if (editorExiting) BackHandler { }
}

private data class ThemeEditorPalette(
    val material: ColorScheme,
    val glasense: GlasenseColors,
    val dark: Boolean,
    val ladder: SurfaceLadder?,
    val actions: PrimaryActionColors,
    val defaultUi: DefaultUiPalette?,
    val resolvedMaterial: ColorScheme?,
    val tonalElevationEnabled: Boolean
) {
    @Composable
    fun Provide(content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalSurfaceLadder provides ladder,
            LocalPrimaryActionColors provides actions,
            LocalDefaultUiPalette provides defaultUi,
            LocalResolvedMaterialScheme provides resolvedMaterial,
            LocalTonalElevationEnabled provides tonalElevationEnabled
        ) {
            GlasenseTheme(darkTheme = dark, colors = glasense) {
                MaterialTheme(colorScheme = material, content = content)
            }
        }
    }
}

@Composable
private fun AppearanceNavigationArrow() {
    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
}

private sealed interface ThemeGridCell {
    data class Preset(val preset: ThemePreset) : ThemeGridCell
    data class Custom(val theme: com.imsx3d.classy.data.CustomTheme) : ThemeGridCell
}

@Composable
private fun ThemeLibrary(
    customThemes: List<com.imsx3d.classy.data.CustomTheme>,
    currentKey: String,
    usingMissingCustomFallback: Boolean,
    onSelect: (String) -> Unit,
    onEdit: (String?) -> Unit,
) {
    val selectedPreset = ThemePresets.selectedBuiltin(currentKey, android.os.Build.VERSION.SDK_INT,
        hasCustom = !usingMissingCustomFallback)
    val cells = remember(customThemes) {
        buildList {
            ThemePresets.selectable.forEach { add(ThemeGridCell.Preset(it)) }
            customThemes.forEach { add(ThemeGridCell.Custom(it)) }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        val columns = ((maxWidth + 8.dp) / 208.dp).toInt().coerceIn(1, 3)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (usingMissingCustomFallback) {
                com.imsx3d.classy.ui.component.SupportingText(
                    text = stringResource(R.string.theme_library_missing_custom_fallback),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                SystemThemeCard(currentKey == ThemePresets.KEY_SYSTEM) { onSelect(ThemePresets.KEY_SYSTEM) }
            }
            cells.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { cell ->
                        Box(Modifier.weight(1f)) {
                            when (cell) {
                                is ThemeGridCell.Preset -> PresetThemeCard(cell.preset, selectedPreset?.key == cell.preset.key) {
                                    onSelect(cell.preset.key)
                                }
                                is ThemeGridCell.Custom -> {
                                    val key = ThemePresets.CUSTOM_KEY_PREFIX + cell.theme.id
                                    CustomThemeCard(cell.theme, currentKey == key, { onSelect(key) }, { onEdit(cell.theme.id) })
                                }
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            NewThemeAction { onEdit(null) }
        }
    }
}

private fun Modifier.themeCard(key: String, isSelected: Boolean, onClick: () -> Unit): Modifier =
    fillMaxWidth().testTag("theme-card:$key").semantics {
        role = Role.RadioButton
        selected = isSelected
    }.noRippleClickable(onClick)

@Composable
private fun SystemThemeCard(selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val palette = LocalDefaultUiPalette.current
    val bgColor = palette?.surfaces?.card ?: colors.surfaceContainer
    Surface(
        modifier = Modifier.clip(SleepyTheme.shapes.large).themeCard(ThemePresets.KEY_SYSTEM, selected, onClick),
        color = bgColor, shape = SleepyTheme.shapes.large
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(SleepyTheme.shapes.large).background(colors.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.theme_system), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Spacer(Modifier.height(2.dp))
                com.imsx3d.classy.ui.component.SupportingText(stringResource(R.string.theme_system_desc))
            }
            if (selected) Icon(Icons.Outlined.Check, null, tint = palette?.text ?: colors.primary, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun PresetThemeCard(preset: ThemePreset, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scheme = if (com.nevoit.glasense.theme.GlasenseTheme.darkTheme) preset.dark else preset.light
    val palette = LocalDefaultUiPalette.current
    val bgColor = palette?.surfaces?.card ?: colors.surfaceContainer
    Surface(
        modifier = Modifier.clip(SleepyTheme.shapes.large).themeCard(preset.key, selected, onClick),
        color = bgColor, shape = SleepyTheme.shapes.large
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorSwatch(scheme.primary)
                ColorSwatch(scheme.secondary)
                ColorSwatch(scheme.tertiary)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(preset.nameRes), style = MaterialTheme.typography.titleSmall, color = colors.onSurface, modifier = Modifier.weight(1f))
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    if (selected) Icon(Icons.Outlined.Check, null, tint = palette?.text ?: colors.primary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(color: Color) {
    Box(Modifier.size(28.dp).clip(SleepyTheme.shapes.small).background(color))
}

@Composable
private fun NewThemeAction(onClick: () -> Unit) {
    val ink = ClassyTheme.colors.contentPrimary
    Row(
        modifier = Modifier
            .heightIn(min = ClassyLayout.minimumTouchTarget)
            .semantics { role = Role.Button }
            .noRippleClickable(feedbackShape = ClassyShapes.capsule, feedbackInk = ink, onClick = onClick)
            .padding(horizontal = ClassySpace.cardInset, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Add, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        Text(stringResource(R.string.theme_new), color = ink, style = ClassyType.calloutEmphasized)
    }
}

@Composable
private fun CustomThemeCard(
    theme: com.imsx3d.classy.data.CustomTheme,
    selected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isDark = com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val scheme = remember(theme, isDark) { CustomSchemeDeriver.derive(theme, isDark) }
    val palette = LocalDefaultUiPalette.current
    val bgColor = palette?.surfaces?.card ?: colors.surfaceContainer
    Surface(
        modifier = Modifier.clip(SleepyTheme.shapes.large)
            .themeCard(ThemePresets.CUSTOM_KEY_PREFIX + theme.id, selected, onClick),
        color = bgColor, shape = SleepyTheme.shapes.large
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorSwatch(scheme.primary)
                ColorSwatch(scheme.secondary)
                ColorSwatch(scheme.tertiary)
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(SleepyTheme.shapes.small)
                        .background(palette?.selection ?: colors.surfaceContainerHighest)
                        .noRippleClickable(onEdit),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.theme_custom_edit),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    theme.name.ifBlank { stringResource(R.string.theme_new) },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    if (selected) {
                        Icon(
                            Icons.Outlined.Check,
                            null,
                            tint = palette?.text ?: colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

private enum class CourseColorPlacement(val label: Int, val appearance: CourseAppearance) {
    None(R.string.course_card_color_none, CourseAppearance.NEUTRAL),
    Stripe(R.string.course_card_color_stripe, CourseAppearance.BAR),
    Background(R.string.course_card_color_background, CourseAppearance.FILL),
}

private enum class CourseColorMenu { Placement, Background }

@Composable
internal fun CourseAppearanceChoices(selected: CourseAppearance, onSelect: (CourseAppearance) -> Unit) {
    val context = LocalContext.current
    val dark = com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val placement = when (selected) {
        CourseAppearance.NEUTRAL -> CourseColorPlacement.None
        CourseAppearance.BAR -> CourseColorPlacement.Stripe
        CourseAppearance.FILL, CourseAppearance.VIVID, CourseAppearance.GLASS -> CourseColorPlacement.Background
    }
    val fills = listOf(
        CourseAppearance.FILL to stringResource(R.string.course_card_background_soft),
        CourseAppearance.VIVID to stringResource(R.string.course_card_background_vivid),
        CourseAppearance.GLASS to stringResource(R.string.course_card_background_glossy),
    )
    var menu by rememberSaveable { mutableStateOf<CourseColorMenu?>(null) }
    fun openMenu(choice: CourseColorMenu, expanded: Boolean) {
        if (expanded) menu = choice else if (menu == choice) menu = null
    }
    SettingsChoiceRow(
        title = stringResource(R.string.course_card_color_placement),
        options = CourseColorPlacement.entries.map { stringResource(it.label) },
        selectedKey = placement.ordinal,
        onSelect = { index ->
            val next = CourseColorPlacement.entries[index]
            if (next != placement) onSelect(next.appearance)
        },
        expanded = menu == CourseColorMenu.Placement,
        onExpandedChange = { openMenu(CourseColorMenu.Placement, it) },
    )
    if (placement == CourseColorPlacement.Background) {
        SettingsRowDivider()
        SettingsChoiceRow(
            title = stringResource(R.string.course_card_background_style),
            options = fills.map { it.second },
            selectedKey = fills.indexOfFirst { it.first == selected },
            onSelect = { index ->
                val next = fills[index].first
                if (next != selected) onSelect(next)
            },
            expanded = menu == CourseColorMenu.Background,
            onExpandedChange = { openMenu(CourseColorMenu.Background, it) },
        )
    }
    val saved = AppPrefs.getCourseContrast(context)
    var contrast by remember(saved, selected) { mutableStateOf(saved) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalCourseGridReadOnly provides true, LocalCourseContrastPreview provides contrast) {
            CourseSkinPreview(selected, AppPrefs.getCourseColorParams(context), dark,
                modifier = Modifier.clip(SleepyTheme.shapes.medium).testTag("course-card-color-preview"))
        }
    }
    if (selected != CourseAppearance.NEUTRAL) {
        val title = stringResource(R.string.bg_contrast_amount)
        SettingsSliderRow(title, "%+.1f%%".format(contrast * 100f), contrast,
            onValueChange = { contrast = it }, valueRange = -1f..1f,
            onValueChangeFinished = { if (contrast != saved) AppPrefs.setCourseContrast(context, contrast) })
        if (saved != 0f) {
            com.imsx3d.classy.ui.component.SettingsResetRow(secondary = true, groupTitle = title,
                modifier = Modifier.testTag("course-contrast-reset")) {
                AppPrefs.setCourseContrast(context, 0f)
            }
        }
    }
}

@Composable
internal fun DockMaterialGroup(
    selected: ClassyMaterialChoice,
    onSelect: (ClassyMaterialChoice) -> Unit,
    themeTint: Boolean,
    onThemeTintChange: (Boolean) -> Unit,
    clarity: Float,
    onClarityChange: (Float) -> Unit,
    onClarityCommit: (Float) -> Unit,
    onReset: () -> Unit
) {
    val view = LocalView.current
    val context = LocalContext.current
    val frostedFinish by remember(context) { AppPrefs.frostedFinishFlow(context) }
        .collectAsState(initial = AppPrefs.getFrostedFinish(context))
    val powerSave = rememberPowerSaveMode()
    val reduceTransparency = com.imsx3d.classy.ui.classy.glass.rememberReduceTransparency()
    val requested = selected.requested(com.imsx3d.classy.ui.classy.glass.rememberHasScheduleBackground())
    val effective = ClassyMaterialPolicy.resolve(
        requested, android.os.Build.VERSION.SDK_INT, view.isHardwareAccelerated, powerSave, reduceTransparency
    )
    val footer = if (reduceTransparency) {
        stringResource(R.string.settings_reduce_transparency_active)
    } else if (effective != requested) {
        stringResource(R.string.settings_material_fallback, stringResource(materialLabel(effective)))
    } else null
    ClassyGroup(title = stringResource(R.string.settings_material), footer = footer, topSpacing = 0.dp) {
        com.imsx3d.classy.ui.component.MaterialSettingsPreview(effective, themeTint, clarity, selected.finish(frostedFinish))
        listOf(
            ClassyMaterialChoice.Auto,
            ClassyMaterialChoice.Solid,
            ClassyMaterialChoice.Liquid,
        ).forEachIndexed { i, m ->
            val isSelected = m == selected
            ClassyRow(
                title = stringResource(materialLabel(m)),
                subtitle = stringResource(materialDescription(m)),
                modifier = Modifier.then(if (reduceTransparency) Modifier.alpha(.38f) else Modifier)
                    .semantics { this.selected = isSelected; if (reduceTransparency) disabled() },
                onClick = if (reduceTransparency) null else ({ if (!isSelected) onSelect(m) }),
                showDivider = i > 0,
                chevron = false,
                trailing = if (isSelected) {
                    { ClassyIcon(Icons.Outlined.Check, tint = ClassyTheme.colors.accent, size = 20.dp) }
                } else null
            )
        }
        if (selected == ClassyMaterialChoice.Frosted) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                com.imsx3d.classy.ui.classy.ClassyText(stringResource(R.string.settings_frosted_finish))
                val finishes = listOf(com.imsx3d.classy.ui.classy.glass.FrostedFinish.WhiteFog,
                    com.imsx3d.classy.ui.classy.glass.FrostedFinish.Enhanced)
                SettingsRowSegmented(
                    options = listOf(stringResource(R.string.frosted_white_fog), stringResource(R.string.frosted_enhanced)),
                    selectedKey = finishes.indexOf(frostedFinish),
                    onSelect = { if (!reduceTransparency) AppPrefs.setFrostedFinish(context, finishes[it]) },
                    enabled = !reduceTransparency,
                )
            }
        }
        com.imsx3d.classy.ui.component.SettingsSwitchRow(
            title = stringResource(R.string.settings_reduce_transparency),
            subtitle = stringResource(R.string.settings_reduce_transparency_desc),
            checked = reduceTransparency,
            onCheckedChange = { AppPrefs.setReduceTransparency(context, it) }
        )
        if (selected == ClassyMaterialChoice.Liquid && (effective == ClassyMaterial.Liquid || reduceTransparency)) {
            ClarityRow(clarity, onClarityChange, onClarityCommit, enabled = !reduceTransparency)
        }
        if (requested != ClassyMaterial.Solid) {
            com.imsx3d.classy.ui.classy.ClassyDivider(Modifier.padding(start = 16.dp))
            SettingsSwitchRow(
                title = stringResource(R.string.settings_material_tint),
                subtitle = stringResource(R.string.settings_material_tint_desc),
                checked = themeTint,
                onCheckedChange = onThemeTintChange,
            )
        }
        com.imsx3d.classy.ui.component.SettingsResetRow(onReset)
    }
}

@Composable
internal fun ClarityRow(value: Float, onChange: (Float) -> Unit, onCommit: (Float) -> Unit,
    enabled: Boolean = true, clearFirst: Boolean = true) {
    val colors = ClassyTheme.colors
    val title = stringResource(R.string.settings_material_clarity)
    val dense = stringResource(R.string.settings_material_clarity_dense)
    val clear = stringResource(R.string.settings_material_clarity_clear)
    val latest = remember { mutableStateOf<Float?>(null) }
    val valueLabel = java.text.NumberFormat.getPercentInstance(
        androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    ).format(value)
    com.imsx3d.classy.ui.classy.ClassyDivider(Modifier.padding(start = 16.dp))
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            com.imsx3d.classy.ui.classy.ClassyText(title, style = com.imsx3d.classy.ui.classy.ClassyType.body)
            com.imsx3d.classy.ui.classy.ClassyText(valueLabel,
                style = com.imsx3d.classy.ui.classy.ClassyType.callout, color = colors.contentSecondary)
        }
        com.imsx3d.classy.ui.classy.LiquidGlassClaritySlider(
            value = if (clearFirst) 1f - value else value, valueRange = 0f..1f, enabled = enabled,
            onValueChange = { next ->
                val clarity = (if (clearFirst) 1f - next else next).coerceIn(0f, 1f)
                latest.value = clarity
                onChange(clarity)
            },
            onValueChangeFinished = {
                latest.value?.let(onCommit)
                latest.value = null
            },
            modifier = Modifier.testTag("glass-clarity-slider").semantics {
                contentDescription = title
                stateDescription = valueLabel
            }.widthIn(max = 280.dp).align(Alignment.CenterHorizontally),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (if (clearFirst) listOf(clear, dense) else listOf(dense, clear)).forEach { label ->
                com.imsx3d.classy.ui.classy.ClassyText(label,
                    style = com.imsx3d.classy.ui.classy.ClassyType.callout, color = colors.contentSecondary)
            }
        }
    }
}

private fun materialLabel(m: ClassyMaterial): Int = when (m) {
    ClassyMaterial.Solid -> R.string.material_solid
    ClassyMaterial.Frosted -> R.string.material_frosted
    ClassyMaterial.Liquid -> R.string.material_liquid
}

private fun materialLabel(m: ClassyMaterialChoice): Int = m.manual?.let(::materialLabel) ?: R.string.material_auto

private fun materialDescription(m: ClassyMaterialChoice): Int = m.manual?.let(::materialDescription) ?: R.string.material_auto_desc

private fun materialDescription(m: ClassyMaterial): Int = when (m) {
    ClassyMaterial.Solid -> R.string.material_solid_desc
    ClassyMaterial.Frosted -> R.string.material_frosted_desc
    ClassyMaterial.Liquid -> R.string.material_liquid_desc
}
