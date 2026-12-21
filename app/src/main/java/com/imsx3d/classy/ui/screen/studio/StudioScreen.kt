package com.imsx3d.classy.ui.screen.studio

import com.imsx3d.classy.ui.component.checkedReset
import com.imsx3d.classy.ui.component.SettingsResetFeedback
import com.imsx3d.classy.ui.component.ResetResult
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.ScheduleBackgroundStore
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.classy.background.LocalBackgroundDraft
import com.imsx3d.classy.ui.classy.glass.*
import com.imsx3d.classy.ui.component.*
import com.imsx3d.classy.ui.nav.CompactNavigationWithAdd
import com.imsx3d.classy.ui.nav.MainAddMenu
import com.imsx3d.classy.ui.nav.showCompactNavigationAddButton
import com.imsx3d.classy.ui.screen.schedule.ScheduleState
import com.imsx3d.classy.ui.theme.*
import com.imsx3d.classy.util.*
import kotlinx.coroutines.launch
import java.time.DayOfWeek

@Composable
internal fun studioViewModel(initialPage: StudioPage): StudioViewModel {
    val context = LocalContext.current
    return viewModel(factory = remember(context, initialPage) { object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST") override fun <T : ViewModel> create(modelClass: Class<T>): T = StudioViewModel(context, initialPage) as T
    } })
}

@Composable
internal fun StudioScreen(initialPage: StudioPage, schedule: ScheduleState, onBack: () -> Unit) {
    val context = LocalContext.current
    val vm = studioViewModel(initialPage)
    remember(vm) { vm.enter(initialPage); true }
    val state by vm.state.collectAsState()
    val entryPalette = rememberDefaultUiPalette(forScheduleDisplay = true)
    val defaultPalette = remember { entryPalette }
    val draft = state.draft
    var pickingFor by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val session = pickingFor
        if (session != null && uri != null) vm.acceptImage(session, uri)
        pickingFor = null
    }
    fun resetDraft(transform: (StudioDraft) -> StudioDraft) {
        val current = vm.state.value.draft ?: return
        val expected = transform(current)
        val result = checkedReset(
            read = { vm.state.value.draft },
            write = { vm.edit { if (it == current) expected else it } },
            accepted = { it == expected },
        )
        SettingsResetFeedback.show(context, result, draft = true)
    }
    fun resetCourse() = resetDraft { it.resetSelectedCourse(schedule.courses) }
    fun chooseImage() {
        if (vm.state.value.busy || vm.state.value.comparing || pickingFor != null) return
        val session = vm.state.value.draft?.sessionId ?: return
        pickingFor = session
        try { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        catch (_: RuntimeException) {
            vm.imagePickerFailed(session)
            pickingFor = null
        }
    }
    val blocked = state.busy || pickingFor != null
    val scope = rememberCoroutineScope()
    val exit = remember { ClassyOverlayState("exit") }
    val confirmation = rememberStudioSchemeConfirmation()
    fun leave() {
        if (vm.state.value.comparing) {
            vm.compare(false)
            return
        }
        if (blocked || confirmation.isOpen || state.completionPending) return
        if (draft?.dirty == true) exit.open()
        else if (vm.leaveClean()) onBack()
    }
    BackHandler(enabled = state.completionPending || blocked || confirmation.isOpen || state.comparing || draft?.dirty == true) { leave() }
    if (draft == null) {
        val canvas = defaultPalette?.surfaces?.base ?: ClassyTheme.colors.page
        Column(Modifier.fillMaxSize().background(canvas).safeDrawingPadding().padding(16.dp)) {
            ClassyNavigationBack(::leave, surface = defaultPalette?.navigationControlSurface)
            if (state.error) {
                Text(stringResource(R.string.studio_load_failed))
                TextButton(onClick = vm::retryLoad, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.studio_retry))
                }
            } else CircularProgressIndicator()
        }
        return
    }
    val dark = com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val appliedActionColors = primaryActionColors()
    val displayed = if (state.comparing) draft.baseline else draft.value
    val editingBlocked = blocked || state.comparing || state.completionPending
    val source = remember(displayed.theme, dark) {
        val t = displayed.theme
        if (t.custom != null) CustomSchemeDeriver.derive(com.imsx3d.classy.data.CustomTheme("preview", "", t.custom.primary,
            t.custom.secondary,t.custom.tertiary,t.custom.surfaceHue,t.custom.surfaceChroma,0), dark)
        else resolveTheme(context, StudioPreferences.themeKey(t), dark).source
    }
    CompositionLocalProvider(LocalThemeSchemePreview provides source, LocalCustomPreview provides (displayed.theme.custom != null),
        LocalCourseColorPreview provides StudioPreferences.courseParams(displayed.courseColors),
        LocalSceneAccentReview provides SceneAccentStyle.fromKey(displayed.accent.style),
        LocalBackgroundDraft provides StudioPreferences.backgroundDraft(displayed.background)) {
    SleepyThemeProvider(darkTheme = dark) {
    SceneAccentProvider {
        val previewCanvas = ClassyTheme.colors.page
        val toolsSurface = defaultPalette?.surfaces?.card ?: ClassyTheme.colors.elevated
        val material = displayed.material
        val choice = StudioPreferences.materialChoice(material)
        val background = displayed.background
        val photo = remember(context, background.params.localRef) {
            ScheduleBackgroundStore.resolveImage(context, background.params.localRef)
        }
        val hasBackground = background.mode != "none" && (background.mode != "image" || photo != null)
        val draftPhoto = remember(context, draft.value.background.params.localRef) {
            ScheduleBackgroundStore.resolveImage(context, draft.value.background.params.localRef)
        }
        val clarity = StudioPreferences.materialClarity(material)
        val navigationGlass = rememberClassyGlass(choice.requested(hasBackground),
            clarity = clarity, themeTint = material.legacyTint ?: false,
            frostedFinish = choice.finish(StudioPreferences.materialFinish(material)),
            reduceTransparencyOverride = material.reduceTransparency)
        val surfaceGlass = if (choice == ClassyMaterialChoice.Liquid) {
            rememberClassyGlass(ClassyMaterialChoice.Auto.requested(hasBackground),
                themeTint = material.legacyTint ?: false, reduceTransparencyOverride = material.reduceTransparency)
        } else navigationGlass
        val viewport = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        val density = LocalDensity.current
        val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
        val compactNavigation = configuration.screenWidthDp < 600
        val photoCapture = if (compactNavigation && CompactLiquidNavigationPolicy.canCapture(null, navigationGlass.requested,
            navigationGlass.material, !schedule.loading, configuration.screenHeightDp, viewport)) {
            remember(viewport, configuration.screenWidthDp, configuration.screenHeightDp,
                density.density, density.fontScale, direction) { CompactLiquidPhotoCapture(viewport) }
        } else null
        CompositionLocalProvider(LocalClassyGlass provides surfaceGlass, LocalDefaultUiPalette provides defaultPalette,
            LocalContentColor provides ClassyTheme.colors.contentPrimary) {
        BoxWithConstraints(Modifier.fillMaxSize().background(previewCanvas).safeDrawingPadding().testTag("studio")) {
            val shortWindow = maxHeight < 420.dp
            val inspectorWidth = if (shortWindow) (maxWidth * .47f).coerceIn(264.dp, 400.dp)
                else (maxWidth * .44f).coerceIn(340.dp, 480.dp)
            val wide = maxWidth >= inspectorWidth + if (shortWindow) 280.dp else 360.dp
            val panel = rememberClassyDetentPanelState(draft.detent)
            val tabs = rememberLazyListState(initialFirstVisibleItemIndex = draft.page.ordinal)
            val pageStates = rememberSaveableStateHolder()
            LaunchedEffect(panel.detent) {
                if (panel.detent != state.draft?.detent) vm.edit { it.copy(detent = panel.detent) }
            }
            val previewSchedule = remember(schedule, draft.courseEdits, state.comparing) {
            schedule.copy(courses = draft.previewCourses(schedule.courses, state.comparing))
        }
        val selectPreviewCourse: (CourseEntity) -> Unit = { course ->
            if (!editingBlocked) { vm.selectCourse(course); panel.moveTo(0) }
        }
        val header: @Composable () -> Unit = {
                StudioInspectorHeader(draft.page, draft.dirty, !editingBlocked, toolsSurface, tabs,
                    onSelect = vm::selectPage,
                    onFinish = {
                        if (!confirmation.isOpen && !vm.state.value.comparing) {
                            if (draft.dirty) scope.launch { runCatching { vm.finish() }.onSuccess { onBack() } }
                            else if (vm.leaveClean()) onBack()
                        }
                    })
            }
            val body: @Composable ColumnScope.() -> Unit = {
                val bodyModifier = Modifier.weight(1f)
                pageStates.SaveableStateProvider(draft.page.name) {
                    val scroll = rememberScrollState()
                    val scrollingBody = if (draft.page == StudioPage.Material) bodyModifier
                        else bodyModifier.classyFadingEdges(scroll)
                    Column(scrollingBody.verticalScroll(scroll).padding(top = 14.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (state.restored && (wide || panel.detent != 0)) Text(stringResource(R.string.studio_restored), style = ClassyType.callout,
                            modifier = Modifier)
                        StudioPageContent(draft, state.copy(busy = editingBlocked), compact = !wide && panel.detent == 0,
                            appliedActionColors = appliedActionColors,
                            courses = schedule.courses,
                            onCourseColor = { hex, continuous -> vm.edit(continuous) { it.withCourseColor(schedule.courses, hex) } },
                            onCourseScope = { scope -> vm.edit { it.copy(courseScope = scope) } },
                            onResetCourse = ::resetCourse,
                            onResetMesh = {
                                resetDraft { current ->
                                    val background = current.value.background
                                    val preset = background.copy(params = background.params.copy(customMesh = null))
                                    current.copy(value = current.value.copy(background = preset))
                                }
                            },
                            onResetImage = {
                                resetDraft { current ->
                                    val background = current.value.background
                                    val image = com.imsx3d.classy.ui.classy.background.ImageBackgroundSettings()
                                    val updated = StudioPreferences.backgroundDraft(background).copy(image = image)
                                    current.copy(value = current.value.copy(
                                        background = StudioPreferences.background(updated, background.params.localRef)))
                                }
                            },
                            hasPhoto = draftPhoto != null, onPickPhoto = ::chooseImage, onRemovePhoto = vm::removeImage,
                            onPreviewScheme = { scheme ->
                                vm.edit { it.copy(value = scheme) }
                            }, onConfirmScheme = confirmation::open, navigationGlass = navigationGlass,
                            finishGesture = vm::finishGesture,
                            change = { value, continuous ->
                                if (pickingFor == null && !vm.state.value.busy) {
                                    vm.edit(continuous) { it.copy(value = value) }
                                }
                            })
                        if (state.error) {
                            Text(stringResource(if (state.completionPending) R.string.studio_completion_pending else R.string.studio_save_failed),
                                color = MaterialTheme.colorScheme.error)
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        runCatching { vm.finish() }.onSuccess { onBack() }
                                    }
                                },
                                enabled = !blocked,
                                modifier = Modifier.testTag("studio-retry-save"),
                            ) {
                                Text(stringResource(R.string.studio_retry))
                            }
                            if (state.completionPending) TextButton(onClick = {
                                scope.launch { runCatching { vm.cancelPendingCompletion() }.onSuccess { canceled -> if (canceled) onBack() } }
                            }, enabled = !blocked) { Text(stringResource(R.string.studio_cancel_completion)) }
                        }
                    }
                }
                StudioHistoryBar(
                    enabled = !blocked && !state.completionPending && !confirmation.isOpen && !exit.isOpen,
                    comparing = state.comparing,
                    canCompare = draft.dirty,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    canReset = if (draft.page == StudioPage.Courses && draft.selectedCourseId != null)
                        draft.resetSelectedCourse(schedule.courses) != draft else draft.pageDefaults(state.schemes) != draft.value,
                    onCompare = vm::compare,
                    onUndo = vm::undo,
                    onRedo = vm::redo,
                    onReset = {
                        if (draft.page == StudioPage.Courses && draft.selectedCourseId != null) resetCourse()
                        else resetDraft { it.copy(value = it.pageDefaults(vm.state.value.schemes)) }
                    },
                )
            }
            CompositionLocalProvider(LocalCompactLiquidPhotoCapture provides photoCapture) {
            if (wide) Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    StudioScheduleBackground(vm, state.previewTarget) {
                        StudioPreview(previewSchedule, compactNavigation, choice, navigationGlass, surfaceGlass, ::leave,
                            onCourse = selectPreviewCourse, selectedCourseId = draft.selectedCourseId,
                            onPage = { page -> if (!editingBlocked) vm.selectPage(page) })
                    }
                }
                VerticalDivider(Modifier.fillMaxHeight(), thickness = Dp.Hairline,
                    color = studioInspectorDivider())
                Column(Modifier.width(inspectorWidth).fillMaxHeight().background(toolsSurface)
                    .testTag("studio-inspector").padding(start = 20.dp, top = 16.dp, end = 20.dp)) { header(); body() }
            } else {
                val availableHeight = maxHeight
                val fontScale = LocalDensity.current.fontScale
                val collapsed = (availableHeight * .29f)
                    .coerceAtLeast(if (fontScale >= 1.3f) 200.dp else 174.dp)
                    .coerceAtMost(availableHeight * .65f)
                val middle = if (availableHeight > 0.dp) (collapsed / availableHeight + .09f).coerceIn(.52f, .74f) else .52f
                val expanded = if (availableHeight > 0.dp) (1f - 48.dp / availableHeight).coerceIn(middle + .04f, .85f) else .85f
                StudioScheduleBackground(vm, state.previewTarget) {
                    Layout(modifier = Modifier.fillMaxSize(), content = {
                        Box(Modifier.clipToBounds()) {
                            StudioPreview(previewSchedule, compactNavigation, choice, navigationGlass, surfaceGlass, ::leave,
                            onCourse = selectPreviewCourse, selectedCourseId = draft.selectedCourseId,
                            onPage = { page -> if (!editingBlocked) vm.selectPage(page) })
                        }
                        ClassyDetentPanel(availableHeight, Modifier.fillMaxWidth().testTag("studio-panel"),
                            collapsed = collapsed, fractions = listOf(middle, expanded), state = panel, gesturesEnabled = !editingBlocked,
                            innerPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            header = { header() }, contentScrollsInternally = false, solidSurfaceColor = toolsSurface, content = body)
                    }) { children, constraints ->
                        val sheet = children[1].measure(constraints.copy(minHeight = 0))
                        val previewHeight = constraints.maxHeight - sheet.height
                        val preview = children[0].measure(Constraints.fixed(constraints.maxWidth, previewHeight))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            preview.placeRelative(0, 0)
                            sheet.placeRelative(0, previewHeight)
                        }
                    }
                }
            }
            }
        }
        StudioSchemeDialog(confirmation, state.schemes, state.busy) { action ->
            if (action.kind != StudioSchemeAction.Reset) vm.confirmSchemeAction(action)
            else {
                val before = vm.state.value.draft
                val success = vm.confirmSchemeAction(action)
                if (success) {
                    val result = if (before == vm.state.value.draft) ResetResult.Unchanged else ResetResult.Restored
                    SettingsResetFeedback.show(context, result, draft = true)
                }
                success
            }
        }
        }
        ClassyDialog(exit, title = stringResource(R.string.studio_discard_title),
            body = stringResource(R.string.studio_discard_body), confirmLabel = stringResource(R.string.studio_save),
            cancelLabel = stringResource(R.string.studio_discard), secondaryDestructive = true,
            confirmEnabled = !blocked, dismissEnabled = !blocked,
            onConfirm = { vm.finish() }, onSecondary = { vm.discard() },
            onClosedWithReason = { if (it != ClassyDialogCloseReason.Dismiss) onBack() })
    }
    }
    }
}

@Composable
internal fun StudioHistoryBar(
    enabled: Boolean,
    comparing: Boolean,
    canCompare: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    canReset: Boolean,
    onCompare: (Boolean) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
) {
    val compareEnabled = enabled && canCompare
    val compare by rememberUpdatedState(onCompare)
    val textStyle = ClassyType.footnote
    val compareShape = ClassyShapes.rounded(12.dp)
    val feedback = MaterialTheme.colorScheme.onSurface.copy(alpha = TOUCH_FEEDBACK_ALPHA)
    val enabledInk = MaterialTheme.colorScheme.primary
    val disabledInk = MaterialTheme.colorScheme.onSurface.copy(alpha = .38f)
    val compareAction: @Composable RowScope.() -> Unit = {
        Box(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(compareShape)
                .then(if (comparing) Modifier.background(feedback) else Modifier)
                .testTag("studio-compare").semantics { role = Role.Button; if (!compareEnabled) disabled() }
                .pointerInput(compareEnabled) {
                    if (!compareEnabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        compare(true)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val touch = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!touch.pressed || touch.isConsumed || event.changes.any { it.id != down.id && it.pressed } ||
                                    touch.position.x < 0f || touch.position.x >= size.width ||
                                    touch.position.y < 0f || touch.position.y >= size.height) break
                                touch.consume()
                            }
                        } finally {
                            compare(false)
                        }
                    }
                }.padding(horizontal = 2.dp, vertical = 4.dp), contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.studio_compare), style = textStyle, textAlign = TextAlign.Center,
                color = if (compareEnabled) enabledInk else disabledInk)
        }
    }
    val regularAction: @Composable RowScope.(Int, Boolean, String, () -> Unit) -> Unit = { label, available, tag, action ->
        TextButton(onClick = action, enabled = enabled && !comparing && available,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(tag),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)) {
            Text(stringResource(label), style = textStyle, textAlign = TextAlign.Center)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("studio-history")) {
        val scale = LocalDensity.current.fontScale
        if (maxWidth < maxOf(192.dp, 180.dp * scale)) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    compareAction()
                    regularAction(R.string.studio_reset_page, canReset, "studio-reset-page", onReset)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    regularAction(R.string.studio_undo, canUndo, "studio-undo", onUndo)
                    regularAction(R.string.studio_redo, canRedo, "studio-redo", onRedo)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                compareAction()
                regularAction(R.string.studio_undo, canUndo, "studio-undo", onUndo)
                regularAction(R.string.studio_redo, canRedo, "studio-redo", onRedo)
                regularAction(R.string.studio_reset_page, canReset, "studio-reset-page", onReset)
            }
        }
    }
}

@Composable
private fun StudioScheduleBackground(vm: StudioViewModel, target: StudioPreviewTarget?, content: @Composable () -> Unit) {
    val host = remember(vm) { Any() }
    DisposableEffect(vm, host) {
        vm.previewAttached(host, target)
        onDispose { vm.previewDisposed(host) }
    }
    ScheduleBackground(captureForHeader = true, draftImageGeneration = target, onDraftImageSettled = {
        if (target != null) vm.imagePreviewSettled(host, target)
    }, content = content)
}

@Composable
private fun studioInspectorDivider() = LocalDefaultUiPalette.current?.divider ?: MaterialTheme.colorScheme.outlineVariant

@Composable
internal fun StudioInspectorHeader(
    page: StudioPage,
    dirty: Boolean,
    enabled: Boolean,
    toolsSurface: Color,
    tabs: LazyListState,
    onSelect: (StudioPage) -> Unit,
    onFinish: () -> Unit,
) {
    val tabInk = (LocalSceneAccent.current ?: rememberSceneAccent())
        .color(AccentRole.Selection, listOf(toolsSurface), name = "studio.inspector.tab").color
    val density = LocalDensity.current
    val tabHeight = with(density) { ClassyType.callout.lineHeight.toDp() + 14.dp }.coerceAtLeast(48.dp)
    val indicatorHeight = 3.dp
    val indicatorInset = 9.dp
    val indicatorShape = ClassyShapes.capsule
    val feedbackHeight = with(density) { indicatorHeight.roundToPx().toDp() }
    val feedbackTop = with(density) {
        (tabHeight.roundToPx() - indicatorHeight.roundToPx() - indicatorInset.roundToPx()).toDp()
    }
    val title = stringResource(R.string.studio_inspector_title)
    val applyLabel = stringResource(R.string.studio_apply_changes)
    val doneLabel = stringResource(R.string.studio_done)
    val titleStyle = ClassyType.headline
    val actionStyle = ClassyType.calloutEmphasized
    val measurer = rememberTextMeasurer()
    val titleWidth = with(density) { measurer.measure(title, titleStyle, maxLines = 1).size.width.toDp() }
    val actionWidth = with(density) {
        maxOf(
            measurer.measure(applyLabel, actionStyle, maxLines = 1).size.width,
            measurer.measure(doneLabel, actionStyle, maxLines = 1).size.width,
        ).toDp() + 20.dp
    }.coerceAtLeast(56.dp)
    val heading: @Composable (Modifier) -> Unit = { modifier ->
        Text(title, modifier.semantics { heading() }, style = titleStyle)
    }
    val action: @Composable (Modifier) -> Unit = { modifier ->
        ClassyEditorAction(
            label = if (dirty) applyLabel else doneLabel,
            onClick = onFinish, enabled = enabled, busy = !enabled,
            modifier = modifier.testTag("studio-done"),
        )
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (titleWidth + actionWidth + 8.dp <= maxWidth) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                heading(Modifier.weight(1f))
                action(Modifier)
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                heading(Modifier.fillMaxWidth())
                action(Modifier.align(Alignment.End))
            }
        }
    }
    LazyRow(Modifier.fillMaxWidth().testTag("studio-tabs").selectableGroup(), state = tabs) {
        items(StudioPage.entries, key = { it.name }) { option ->
            val selected = option == page
            Box(Modifier.height(tabHeight).widthIn(min = 48.dp)
                .then(if (enabled) Modifier.noRippleClickable(feedbackShape = indicatorShape,
                    feedbackHeight = feedbackHeight, feedbackTop = feedbackTop,
                    feedbackInset = indicatorInset, onClick = { onSelect(option) }) else Modifier)
                .semantics { this.selected = selected; role = Role.Tab; if (!enabled) disabled() }
                .testTag("studio-tab-${option.name}")) {
                if (selected) Box(Modifier.matchParentSize().padding(horizontal = indicatorInset)
                    .wrapContentHeight(Alignment.Bottom).height(indicatorHeight)
                    .background(tabInk, indicatorShape))
                Text(stringResource(option.label), modifier = Modifier.align(Alignment.Center).padding(horizontal = 10.dp),
                    style = ClassyType.callout, maxLines = 1,
                    color = if (selected) tabInk else ClassyTheme.colors.contentSecondary)
            }
        }
    }
    HorizontalDivider(thickness = Dp.Hairline, color = studioInspectorDivider())
}

@Composable
private fun studioTabColors(carrier: Color) = selectedSurfaceColors(carrier)

internal val StudioPage.label get() = when(this) {
    StudioPage.Schemes -> R.string.studio_schemes; StudioPage.Background -> R.string.studio_background
    StudioPage.Theme -> R.string.studio_theme; StudioPage.Courses -> R.string.studio_courses; StudioPage.Material -> R.string.studio_material
}

internal enum class StudioSchemeAction { Save, Rename, Copy, Delete, Reset }

internal data class StudioSchemeActionDraft(val kind: StudioSchemeAction, val schemeId: String = "", val name: String = "")

private val StudioSchemeActionDraftSaver = listSaver<StudioSchemeActionDraft, String>(
    save = { listOf(it.kind.name, it.schemeId, it.name) },
    restore = { StudioSchemeActionDraft(StudioSchemeAction.valueOf(it[0]), it[1], it[2]) },
)

@Composable
internal fun rememberStudioSchemeConfirmation() =
    rememberClassyOverlayState(StudioSchemeActionDraft(StudioSchemeAction.Save), StudioSchemeActionDraftSaver)

@Composable
internal fun StudioSchemeDialog(confirmation: ClassyOverlayState<StudioSchemeActionDraft>, schemes: List<StudioScheme>,
    busy: Boolean, confirm: suspend (StudioSchemeActionDraft) -> Boolean) {
    val action = confirmation.draft
    val naming = action.kind in setOf(StudioSchemeAction.Save, StudioSchemeAction.Rename, StudioSchemeAction.Copy)
    val validName = if (naming) runCatching {
        StudioDocuments.validateName(action.name, schemes, action.schemeId.takeIf { action.kind == StudioSchemeAction.Rename })
    } else null
    val title = when (action.kind) {
        StudioSchemeAction.Delete -> R.string.studio_delete_scheme_title
        StudioSchemeAction.Reset -> R.string.studio_reset_all_title
        else -> R.string.studio_scheme_name_title
    }
    val label = when (action.kind) {
        StudioSchemeAction.Delete -> R.string.studio_delete_scheme
        StudioSchemeAction.Reset -> R.string.studio_defaults
        else -> R.string.studio_save
    }
    val body = when (action.kind) {
        StudioSchemeAction.Delete -> stringResource(R.string.studio_delete_scheme_body)
        StudioSchemeAction.Reset -> stringResource(R.string.studio_reset_all_body)
        else -> null
    }
    ClassyDialog(confirmation, title = stringResource(title), body = body, confirmLabel = stringResource(label),
        destructive = action.kind == StudioSchemeAction.Delete,
        failureMessage = stringResource(R.string.studio_library_action_failed),
        confirmEnabled = !busy && (!naming || validName?.isSuccess == true), dismissEnabled = !busy,
        onConfirm = { submitted -> check(confirm(submitted)) }) {
        if (naming) {
            val input = action.name.trim()
            val error = if (!confirmation.dirty || validName?.isFailure != true) null else when {
                input.isEmpty() -> stringResource(R.string.studio_scheme_name_empty)
                input.codePointCount(0, input.length) > 12 -> stringResource(R.string.studio_scheme_name_long)
                else -> stringResource(R.string.studio_scheme_name_duplicate)
            }
            TextField(value = action.name, onValueChange = { confirmation.edit(action.copy(name = it)) },
                enabled = confirmation.isOpen && !confirmation.busy && !busy, singleLine = true,
                label = { Text(stringResource(R.string.studio_scheme_name_hint)) },
                isError = error != null, supportingText = error?.let { message -> { Text(message) } },
                modifier = Modifier.fillMaxWidth().testTag("studio-scheme-name"),
                shape = SleepyTheme.fieldShape, colors = SleepyTheme.fieldColors())
        }
    }
}

@Composable
private fun StudioPageContent(draft: StudioDraft, state: StudioState, compact: Boolean,
    appliedActionColors: PrimaryActionColors,
    courses: List<CourseEntity>, onCourseColor: (String, Boolean) -> Unit,
    onCourseScope: (StudioCourseScope) -> Unit, onResetCourse: () -> Unit, onResetImage: () -> Unit, onResetMesh: () -> Unit,
    hasPhoto: Boolean, onPickPhoto: () -> Unit, onRemovePhoto: () -> Unit,
    onPreviewScheme: (StudioScheme) -> Unit,
    onConfirmScheme: (StudioSchemeActionDraft) -> Unit, navigationGlass: ClassyGlassState,
    finishGesture: () -> Unit, change: (StudioScheme, Boolean) -> Unit) {
    val v = draft.value
    fun change(value: StudioScheme) = change(value, false)
    fun adjusting(value: StudioScheme) = change(value, true)
    val dark = com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val context = LocalContext.current
    val enabled = !state.busy
    when(draft.page) {
        StudioPage.Schemes -> {
            val classic = remember { StudioScheme().appearance() }
            val appearance = v.appearance()
            val previewScheme = state.schemes.firstOrNull { v.origin == "user" && it.id == v.id && it.appearance() == appearance }
            StudioAppearanceStatus(draft, classic, previewScheme?.name)
            SupportingText(stringResource(R.string.studio_scheme_scope))
            SettingsGroupCard {
                StudioSchemeRow(stringResource(R.string.studio_entry_scheme), appearance == draft.baseline.appearance(), enabled,
                    onApply = { onPreviewScheme(draft.baseline) }, actions = {})
                SettingsRowDivider()
                StudioSchemeRow(stringResource(R.string.studio_classic), appearance == classic, enabled,
                    onApply = { onPreviewScheme(StudioScheme()) }, actions = {})
            }
            SettingsTitledGroup(stringResource(R.string.studio_my_schemes)) {
                state.schemes.forEach { scheme ->
                    key(scheme.id) {
                        StudioSchemeRow(scheme.name, previewScheme?.id == scheme.id, enabled,
                            onApply = { onPreviewScheme(scheme) }, actions = { ink ->
                                StudioSchemeActions(scheme.name, enabled, ink,
                                    onRename = { onConfirmScheme(StudioSchemeActionDraft(StudioSchemeAction.Rename, scheme.id, scheme.name)) },
                                    onCopy = { onConfirmScheme(StudioSchemeActionDraft(StudioSchemeAction.Copy, scheme.id, scheme.name)) },
                                    onDelete = { onConfirmScheme(StudioSchemeActionDraft(StudioSchemeAction.Delete, scheme.id)) })
                            })
                        SettingsRowDivider()
                    }
                }
                SettingsGroupRow(title = stringResource(R.string.studio_save_scheme),
                    onClick = if (enabled) ({ onConfirmScheme(StudioSchemeActionDraft(StudioSchemeAction.Save)) }) else null,
                    leading = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    modifier = Modifier.testTag("studio-save-scheme").semantics { role = Role.Button; if (!enabled) disabled() })
            }
            if (appearance != classic) {
                SettingsGroupRow(title = stringResource(R.string.studio_reset_all),
                    onClick = if (enabled) ({ onConfirmScheme(StudioSchemeActionDraft(StudioSchemeAction.Reset)) }) else null,
                    leading = { Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    modifier = Modifier.testTag("studio-classic").semantics { role = Role.Button; if (!enabled) disabled() })
            }
        }
        StudioPage.Courses -> {
            val selectedCourse = courses.firstOrNull { it.id == draft.selectedCourseId }
            if (selectedCourse != null) {
                StudioSelectedCourseEditor(draft, selectedCourse, courses, enabled,
                    onCourseColor, onCourseScope, onResetCourse, finishGesture)
            } else {
            SupportingText(stringResource(R.string.studio_scope_all_courses))
            val p = StudioPreferences.courseParams(v.courseColors)
            val appearance = AppPrefs.getCourseAppearance(LocalContext.current)
            CourseColorControls(appearance, p, enabled, { next ->
                adjusting(v.copy(courseColors = StudioCourseColors(next.preset.name.lowercase(),next.depth,next.richness,next.uniform)))
            }, onCommit = finishGesture, compact = compact, showPreview = false, studio = true)
            }
        }
        StudioPage.Background -> {
            SupportingText(stringResource(R.string.studio_scope_background))
            var advanced by rememberSaveable { mutableStateOf(false) }
            var choosingMode by remember { mutableStateOf(false) }
            val keys = listOf("none", "mesh", "image", "style")
            SettingsGroupCard {
                SettingsChoiceRow(
                    title = stringResource(R.string.studio_background_mode),
                    options = stringArrayResource(R.array.bg_modes).asList(),
                    selectedKey = keys.indexOf(v.background.mode),
                    onSelect = { index ->
                        val mode = keys[index]
                        if (mode == "image" && !hasPhoto) onPickPhoto()
                        else if (mode != v.background.mode) change(v.copy(background = v.background.copy(mode = mode)))
                    },
                    expanded = choosingMode,
                    onExpandedChange = { choosingMode = it },
                    enabled = enabled,
                )
            }
            if (v.background.mode == "image") {
                SettingsGroupCard {
                    SettingsGroupRow(title = stringResource(if (hasPhoto) R.string.studio_replace_photo else R.string.studio_choose_photo),
                        onClick = onPickPhoto.takeIf { enabled },
                        leading = { Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        modifier = Modifier.testTag("studio-choose-photo").semantics { role = Role.Button; if (!enabled) disabled() })
                    if (v.background.params.localRef != null) {
                        SettingsRowDivider()
                        SettingsGroupRow(title = stringResource(R.string.background_remove), onClick = onRemovePhoto.takeIf { enabled },
                            modifier = Modifier.testTag("studio-remove-photo").semantics { role = Role.Button; if (!enabled) disabled() })
                    }
                }
            }
            val imageError = when (state.imageError) {
                StudioImageError.Picker -> R.string.studio_photo_picker_failed
                StudioImageError.Save -> R.string.studio_save_failed
                StudioImageError.Read -> R.string.background_failed
                null -> if (v.background.mode == "image" && !hasPhoto) R.string.studio_photo_missing else null
            }
            if (imageError != null) {
                Text(stringResource(imageError),
                    style = ClassyType.callout, color = MaterialTheme.colorScheme.error)
            }
            if (!compact && v.background.mode != "none" && (v.background.mode != "image" || hasPhoto)) {
                TextButton(onClick = { advanced = !advanced }, enabled = enabled) { Text(stringResource(R.string.settings_advanced)) }
            }
            if (!compact && advanced) when (v.background.mode) {
                "mesh" -> {
                    val names = stringArrayResource(R.array.bg_mesh_names)
                    val keys = com.imsx3d.classy.ui.classy.background.ScheduleBackgroundSettings.MeshKeys
                    StudioChoices(keys.mapIndexed { index, key -> key to names[index] },
                        if (v.background.params.customMesh == null) v.background.params.mesh else null, enabled) { key ->
                        change(v.copy(background = v.background.copy(params = v.background.params.copy(mesh = key, customMesh = null))))
                    }
                    if (!compact && advanced) com.imsx3d.classy.ui.screen.mine.MeshBackgroundControls(
                        StudioPreferences.backgroundDraft(v.background).settings, enabled, { settings ->
                            val current = StudioPreferences.backgroundDraft(v.background)
                            adjusting(v.copy(background = StudioPreferences.background(current.copy(settings = settings), v.background.params.localRef)))
                        }, finishGesture, onResetMesh)
                }
                "style" -> {
                    val names = stringArrayResource(R.array.bg_style_names)
                    val styles = com.imsx3d.classy.ui.classy.background.BackgroundStyle.entries
                    StudioChoices(styles.mapIndexed { index, style -> style.key to names[index] }, v.background.params.style, enabled) { key ->
                        change(v.copy(background = v.background.copy(params = v.background.params.copy(style = key))))
                    }
                    if (!compact) {
                        val params = v.background.params
                        SettingsSliderRow(stringResource(R.string.bg_vivid), "${(params.vivid * 100).toInt()}%", params.vivid,
                            { value -> adjusting(v.copy(background = v.background.copy(params = params.copy(vivid = value)))) },
                            0f..1f, onValueChangeFinished = finishGesture, enabled = enabled)
                        StudioChoices((1..3).map { it.toString() to stringResource(R.string.bg_composition, it) },
                            params.composition.toString(), enabled) { composition ->
                            change(v.copy(background = v.background.copy(params = params.copy(composition = composition.toInt()))))
                        }
                    }
                }
                "image" -> if (!compact && hasPhoto) com.imsx3d.classy.ui.screen.mine.ImageBackgroundControls(
                    StudioPreferences.backgroundDraft(v.background).image,
                    { image ->
                        val current = StudioPreferences.backgroundDraft(v.background)
                        adjusting(v.copy(background = StudioPreferences.background(current.copy(image = image), v.background.params.localRef)))
                    }, finishGesture, enabled, onResetImage)
            }
        }
        StudioPage.Theme -> {
            val options = ThemePresets.selectable.map { it.key to stringResource(it.nameRes) } +
                if (android.os.Build.VERSION.SDK_INT >= 31) listOf(ThemePresets.KEY_SYSTEM to stringResource(R.string.theme_system))
                else emptyList()
            val selected = if (v.theme.source == "custom") null else StudioPreferences.themeKey(v.theme)
            val name = options.firstOrNull { it.first == selected }?.second
                ?: stringResource(if (selected == null) R.string.studio_custom_label else R.string.theme_name_classic)
            val swatches = remember(context, dark, androidx.compose.ui.platform.LocalConfiguration.current) {
                options.associate { (key, _) -> key to resolveTheme(context, key, dark).source.primary }
            }
            var pickingPrimary by rememberSaveable { mutableStateOf(false) }
            val custom = v.theme.custom
            val displayedHex = ClassyTheme.colors.accent.toHex()
            val primaryHex = custom?.primary ?: displayedHex
            SettingsGroupRow(
                title = stringResource(R.string.studio_current_accent, name),
                subtitle = if (displayedHex == primaryHex) displayedHex
                    else stringResource(R.string.studio_seed_value, primaryHex, displayedHex),
                onClick = if (enabled) ({ pickingPrimary = true }) else null,
                modifier = Modifier.testTag("studio-custom-primary"),
                trailing = { Text(stringResource(R.string.studio_custom_primary), color = ClassyTheme.colors.accent) }
            )
            StudioChoices(options, selected, enabled, swatches = swatches) { key ->
                change(v.withChosenTheme(if (key == ThemePresets.KEY_SYSTEM) StudioTheme("system", null)
                    else StudioTheme(presetKey = key)))
            }
            Text(stringResource(R.string.studio_accent_effect), style = ClassyType.callout)
            if (!compact) {
                var advanced by rememberSaveable { mutableStateOf(custom != null) }
                SettingsDisclosureRow(stringResource(R.string.settings_advanced), advanced,
                    { if (enabled) advanced = !advanced }) {}
                if (advanced) {
                    Text(stringResource(R.string.settings_scene_accent), style = ClassyType.callout)
                    StudioChoices(listOf("mixed" to stringResource(R.string.scene_accent_mixed),
                        "theme" to stringResource(R.string.scene_accent_theme), "ink" to stringResource(R.string.scene_accent_ink)),
                        v.accent.style, enabled) { style -> change(v.copy(accent = v.accent.copy(style = style))) }
                    val seed = remember(primaryHex) { customThemeFromPrimary(primaryHex) }
                    val intensity = (custom?.surfaceChroma ?: 8.0).toFloat().coerceIn(4f, 12f)
                    val intensityName = when {
                        intensity < 6f -> R.string.studio_intensity_subtle
                        intensity > 10f -> R.string.studio_intensity_rich
                        else -> R.string.studio_intensity_balanced
                    }
                    Column(Modifier.fillMaxWidth().testTag("studio-custom-intensity")) {
                        SettingsSliderRow(
                            title = stringResource(R.string.studio_intensity),
                            valueText = stringResource(intensityName),
                            value = intensity,
                            onValueChange = { value -> adjusting(v.withChosenTheme(StudioTheme("custom", null,
                                studioThemeAtIntensity(custom ?: seed, value)))) },
                            valueRange = 4f..12f,
                            onValueChangeFinished = finishGesture,
                            enabled = enabled
                        )
                    }
                }
            }
            if (pickingPrimary) {
                CompositionLocalProvider(LocalPrimaryActionColors provides appliedActionColors) {
                    ColorPickerDialog(
                        initialHex = primaryHex,
                        onConfirm = { hex ->
                            val next = customThemeFromPrimary(hex).copy(
                                surfaceChroma = (custom?.surfaceChroma ?: 8.0).coerceIn(4.0, 12.0)
                            )
                            change(v.withChosenTheme(StudioTheme("custom", null, next)))
                            pickingPrimary = false
                        },
                        onDismiss = { pickingPrimary = false },
                        title = stringResource(R.string.studio_custom_primary_dialog)
                    )
                }
            }
        }
        StudioPage.Material -> {
            val material = v.material
            val choice = StudioPreferences.materialChoice(material)
            val selected = when (choice) {
                ClassyMaterialChoice.Auto -> "auto"
                ClassyMaterialChoice.Solid -> "solid"
                ClassyMaterialChoice.Frosted -> "frosted"
                ClassyMaterialChoice.Liquid -> "liquid"
            }
            StudioChoices(
                listOf("auto" to stringResource(R.string.material_auto),
                    "solid" to stringResource(R.string.material_solid),
                    "liquid" to stringResource(R.string.material_liquid)),
                selected, enabled && !material.reduceTransparency
            ) { mode ->
                if (mode != selected) change(v.copy(material = StudioPreferences.selectMaterialMode(material, mode)))
            }
            val effective = when (navigationGlass.material) {
                ClassyMaterial.Solid -> R.string.material_solid
                ClassyMaterial.Frosted -> R.string.material_frosted
                ClassyMaterial.Liquid -> R.string.material_liquid
            }
            if (choice == ClassyMaterialChoice.Auto || choice == ClassyMaterialChoice.Frosted || material.reduceTransparency) {
                SupportingText(stringResource(R.string.studio_dock_effective, stringResource(effective)))
            } else if (navigationGlass.material != navigationGlass.requested) {
                SupportingText(stringResource(R.string.settings_material_fallback, stringResource(effective)))
            }
            if (selected == "liquid") {
                com.imsx3d.classy.ui.screen.mine.ClarityRow(
                    value = StudioPreferences.materialClarity(material),
                    onChange = { next -> adjusting(v.copy(material = StudioPreferences.selectClarity(material, next))) },
                    onCommit = { finishGesture() },
                    enabled = enabled && !material.reduceTransparency,
                )
            }
            SettingsGroupCard {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_reduce_transparency),
                    subtitle = stringResource(R.string.settings_reduce_transparency_desc),
                    checked = material.reduceTransparency,
                    onCheckedChange = { change(v.copy(material = material.copy(reduceTransparency = it))) },
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun StudioAppearanceStatus(draft: StudioDraft, classic: StudioScheme, previewSchemeName: String?) {
    val classicName = stringResource(R.string.studio_classic)
    val applied = if (draft.baseline.appearance() == classic) classicName else stringResource(R.string.studio_current)
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        .semantics(mergeDescendants = true) { },
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SupportingText(stringResource(R.string.studio_applied_appearance, applied), Modifier.testTag("studio-applied-appearance"))
        if (draft.dirty) {
            val preview = previewSchemeName ?: if (draft.value.appearance() == classic) classicName
                else stringResource(R.string.studio_unapplied_appearance)
            Text(stringResource(R.string.studio_preview_appearance, preview), Modifier.testTag("studio-preview-appearance"),
                style = ClassyType.calloutEmphasized)
        }
    }
}

@Composable
private fun StudioSchemeRow(name: String, selected: Boolean, enabled: Boolean, onApply: () -> Unit,
    actions: @Composable (Color) -> Unit) {
    val selection = selectedSurfaceColors(LocalFieldHost.current ?: MaterialTheme.colorScheme.surfaceContainer)
    val ink = if (selected) selection.content else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .then(if (selected) Modifier.background(selection.container) else Modifier)
            .then(if (enabled) Modifier.noRippleClickable(feedbackShape = RectangleShape, onClick = onApply) else Modifier)
            .semantics { this.selected = selected; role = Role.Button; if (!enabled) disabled() },
        verticalAlignment = Alignment.CenterVertically) {
        SettingsGroupRow(title = name, modifier = Modifier.weight(1f), titleColor = ink,
            trailing = {
                if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = selection.content,
                    modifier = Modifier.size(18.dp))
            })
        actions(ink)
    }
}

@Composable
private fun StudioSchemeActions(name: String, enabled: Boolean, ink: Color, onRename: () -> Unit, onCopy: () -> Unit, onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        val shape = SleepyTheme.shapes.medium
        Box(Modifier.size(48.dp).then(if (enabled) Modifier.noRippleClickable(feedbackShape = shape,
            feedbackWidth = 40.dp, feedbackHeight = 40.dp, feedbackTop = 4.dp, onClick = { expanded = true })
        else Modifier.semantics { disabled() }).semantics { role = Role.Button }, contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.MoreHoriz, stringResource(R.string.studio_scheme_actions, name), tint = ink)
        }
        ClassyAnchoredMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            ClassyMenuAction(stringResource(R.string.studio_rename_scheme), enabled = enabled,
                onClick = { expanded = false; onRename() })
            ClassyMenuAction(stringResource(R.string.studio_copy_scheme), enabled = enabled,
                onClick = { expanded = false; onCopy() })
            ClassyMenuGroupDivider()
            ClassyMenuAction(stringResource(R.string.studio_delete_scheme), enabled = enabled, destructive = true,
                onClick = { expanded = false; onDelete() })
        }
    }
}

internal fun StudioScheme.withChosenTheme(value: StudioTheme): StudioScheme =
    copy(theme = value, accent = StudioAccent(SceneAccentStyle.Theme.key))

internal fun customThemeFromPrimary(hex: String): StudioCustomTheme {
    val argb = com.imsx3d.classy.util.CourseColorInput.parse(hex)
        ?: throw IllegalArgumentException("Invalid primary color")
    val color = Color(argb)
    val hue = CustomSchemeDeriver.normalizeHue(
        CustomSchemeDeriver.rgbToHsv(color.red, color.green, color.blue).first.toDouble()
    ).toDouble()
    return StudioCustomTheme(
        primary = color.toHex(),
        secondary = studioHexAtHue(hue + 40.0, .45, .45),
        tertiary = studioHexAtHue(hue - 40.0, .55, .50),
        surfaceHue = hue,
        surfaceChroma = 8.0
    )
}

internal fun studioThemeAtIntensity(theme: StudioCustomTheme, intensity: Float): StudioCustomTheme =
    theme.copy(surfaceChroma = intensity.coerceIn(4f, 12f).toDouble())

private fun studioHexAtHue(hue: Double, saturation: Double, value: Double): String =
    CustomSchemeDeriver.hsvToColor(hue.toFloat(), saturation.toFloat(), value.toFloat()).toHex()

private fun Color.toHex(): String = "#%02X%02X%02X".format(
    java.util.Locale.ROOT, (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()
)

@Composable
internal fun StudioChoices(options: List<Pair<String, String>>, selected: String?, enabled: Boolean,
    available: (String) -> Boolean = { true }, swatches: Map<String, Color> = emptyMap(), onSelect: (String) -> Unit) {
    if (swatches.isEmpty() && options.size <= 4) {
        SegmentedSwitcher(options, selected, onSelect, Modifier.fillMaxWidth(), enabled = enabled,
            carrierColor = LocalDefaultUiPalette.current?.surfaces?.card ?: ClassyTheme.colors.elevated, available = available)
        return
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (key, label) ->
            val active = key == selected
            val selectable = enabled && available(key)
            val shape = SleepyTheme.shapes.medium
            val colors = studioTabColors(LocalDefaultUiPalette.current?.surfaces?.card ?: ClassyTheme.colors.elevated)
            Row(Modifier.heightIn(min = 48.dp).clip(shape)
                .then(if (active) Modifier.background(colors.container) else Modifier)
                .then(if (selectable) Modifier.noRippleClickable(feedbackShape = shape, onClick = { onSelect(key) }) else Modifier)
                .semantics { this.selected = active; role = Role.RadioButton; if (!selectable) disabled() }
                .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                swatches[key]?.let { color ->
                    Box(Modifier.size(14.dp).background(color, ClassyShapes.capsule))
                }
                Text(label, style = ClassyType.callout, maxLines = 1, overflow = TextOverflow.Clip,
                    color = if (!selectable) ClassyTheme.colors.contentTertiary else if (active) colors.content else ClassyTheme.colors.contentPrimary)
            }
        }
    }
}

@Composable
internal fun StudioPreview(state: ScheduleState, compact: Boolean, materialChoice: ClassyMaterialChoice,
    navigationGlass: ClassyGlassState, surfaceGlass: ClassyGlassState, onBack: () -> Unit,
    onCourse: (CourseEntity) -> Unit = {}, selectedCourseId: Long? = null,
    onPage: (StudioPage) -> Unit = {}) {
    val now = rememberCourseClock()
    val today = now.toLocalDate()
    val table = state.effectiveCurrentTable
    val week = table?.let { DateUtils.currentWeek(it.startDate, today) } ?: 1
    val courses = remember(state.courses, state.transfers, week, table) {
        table?.let { CourseDateResolver.displayWeek(week, it.startDate, it.maxWeek, state.courses, state.transfers)
            .map { course -> course.normalizeNode(it.timeJson) } }.orEmpty()
    }
    val sample = !state.loading && courses.isEmpty()
    val sampleName = stringResource(R.string.theme_editor_preview_card_title)
    val sampleRoom = stringResource(R.string.theme_editor_preview_card_room)
    val rows = if (!sample) courses else remember(sampleName, sampleRoom, today.dayOfWeek) {
        val todayNumber = today.dayOfWeek.value
        val slots = (1..5).filter { it != todayNumber }.map { day -> day to (1 + day % 3 * 2) } +
            listOf(1, 3, 5).map { todayNumber to it }
        slots.mapIndexed { index, (day, node) ->
            CourseEntity(id = -(index + 1L), groupId = "studio-sample-$index", tableId = -1, courseName = sampleName,
                room = sampleRoom, day = day, startNode = node, step = 2, startWeek = 1, endWeek = 1, color = "AUTO")
        }
    }
    val context = LocalContext.current
    val start = if (sample) today.with(DayOfWeek.MONDAY).toString() else table?.startDate.orEmpty()
    val times = if (sample) TimeTableUtils.DEFAULT_TIME_JSON else table?.timeJson ?: TimeTableUtils.DEFAULT_TIME_JSON
    val previewWeek = if (sample) 1 else week
    val allCourses = if (sample) rows else state.courses
    val transfers = if (sample) emptyList() else state.transfers
    val holidays = remember(sample, state.holidaySnapshot, transfers) {
        if (sample) emptySet() else state.holidaySnapshot.courseHolidays(transfers)
    }
    val moment = remember(allCourses, start, table?.maxWeek, transfers, now, times, holidays, sample) {
        ScheduleMoment.onDate(allCourses, start, if (sample) 1 else table?.maxWeek ?: 1, transfers, now, times, holidays)
    }
    val selectPage by rememberUpdatedState(onPage)
    Box(Modifier.fillMaxSize().testTag("studio-preview-shell").pointerInput(Unit) {
        detectTapGestures(onTap = { selectPage(StudioPage.Background) })
    }) {
        val navigationInset = if (compact) {
            ClassyTabBarSpec.floatingOccupied + ClassyTabBarSpec.tailClearance
        } else 84.dp
        Column(
            Modifier.fillMaxSize().padding(
                start = if (compact) 0.dp else navigationInset,
                bottom = if (compact) navigationInset else 0.dp,
            )
        ) {
            ClassyCenteredHeader(Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                leading = { ClassyNavigationBack(onBack, Modifier.testTag("studio-preview-back")) },
                trailing = { if (sample) Text(stringResource(R.string.studio_sample), style = ClassyType.footnote) }) {
                Text(stringResource(R.string.studio_week, week), Modifier.testTag("studio-preview-week")
                    .noRippleClickable(feedbackShape = ClassyShapes.capsule, onClick = { onPage(StudioPage.Theme) }),
                    style = ClassyType.headline, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (state.loading) CircularProgressIndicator(Modifier.padding(16.dp))
            else CompositionLocalProvider(LocalCourseColorSlots provides CourseColorUtil.slotsFor(allCourses),
                LocalCourseClockOverride provides now, LocalNextCourseId provides moment.next?.course?.id) {
                CourseCompletionProvider(start, previewWeek, times, holidays) {
                    CardsGridView(rows, allCourses = allCourses, timeSlots = TimeTableUtils.timeSlotsFor(times),
                        visibleDays = AppPrefs.getVisibleDays(context, rows.map { it.day }.toSet()), showDate = true,
                        startDate = start, currentWeek = previewWeek, todayDate = today,
                        onCourseClick = onCourse, onDayClick = { onPage(StudioPage.Theme) }, timeJson = times, rowHeightScale = AppPrefs.getGridRowScale(context),
                        userInputEnabled = false, previewViewport = true,
                        previewFocusCourseId = selectedCourseId ?: (moment.current ?: moment.next)?.course?.id,
                        previewFocusAnyDay = selectedCourseId != null)
                }
            }
        }
        var selectedTab by rememberSaveable { mutableIntStateOf(1) }
        val navigationItems = com.imsx3d.classy.ui.classy.classyNavigationItems()
        val navigationState = remember { ClassyTabBarState() }
        val photoCapture = LocalCompactLiquidPhotoCapture.current
        val density = LocalDensity.current
        val withAdd = showCompactNavigationAddButton()
        val bar: @Composable (Modifier) -> Unit = { modifier ->
            val removeCastShadow = (materialChoice == ClassyMaterialChoice.Solid || materialChoice == ClassyMaterialChoice.Liquid) &&
                compact && navigationGlass.material != ClassyMaterial.Frosted
            val castShadow = LocalClassyShadowEnabled.current && !removeCastShadow
            CompositionLocalProvider(LocalClassyShadowEnabled provides castShadow) {
                ClassyTabBar(
                    items = navigationItems,
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it; onPage(StudioPage.Material) },
                    modifier = modifier,
                    style = ClassyTabBarStyle.Floating,
                    state = navigationState,
                    glass = navigationGlass,
                    reserveOuterPadding = !withAdd,
                    fullFloatingInk = true,
                    compactPhoto = if (navigationGlass.material == ClassyMaterial.Liquid) ({ shell ->
                        photoCapture?.backdropFor(shell, with(density) { 8.dp.toPx() })
                    }) else null,
                    compactLiquidTint = CompactLiquidNavigationPolicy.tintForClarity(navigationGlass.clarity),
                    compactPhotoShellHeight = if (withAdd) CompactLiquidNavigationPolicy.shellHeight
                        else CompactLiquidNavigationPolicy.standaloneShellHeight,
                    compactHasAction = withAdd &&
                        (navigationGlass.material == ClassyMaterial.Liquid || navigationGlass.material == ClassyMaterial.Solid),
                    compactPhotoSourceSurfaces = photoCapture?.let { it::sourceSurfaces },
                    compactPhotoReference = photoCapture?.let { it::referenceFor },
                )
            }
        }
        if (withAdd) {
            CompactNavigationWithAdd(Modifier.align(Alignment.BottomCenter), navigationItems.size, navigationState, bar, committedIndex = selectedTab, navigationItems = navigationItems) { modifier ->
                MainAddMenu(
                    canRefresh = false,
                    onAddCourse = {},
                    onImport = {},
                    onRefresh = {},
                    modifier = modifier,
                    lightPalette = rememberDefaultNavigationUiPalette().lightNavigationPalette(),
                    compactGlass = navigationGlass,
                    compactPhoto = photoCapture,
                    compactLiquidTint = CompactLiquidNavigationPolicy.tintForClarity(navigationGlass.clarity),
                )
            }
        } else {
            CompactNavigationWithAdd(Modifier.align(Alignment.BottomCenter), navigationItems.size,
                navigationState, bar, committedIndex = selectedTab, navigationItems = navigationItems, showAction = false, addMenu = {})
        }
    }
}
