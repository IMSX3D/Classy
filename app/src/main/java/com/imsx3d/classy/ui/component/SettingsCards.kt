package com.imsx3d.classy.ui.component

import com.imsx3d.classy.ui.classy.ClassyShapes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import com.imsx3d.classy.ui.classy.ClassyScrollingPage
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Shape
import com.imsx3d.classy.ui.theme.ClassyLayout
import androidx.compose.foundation.lazy.LazyListScope
import com.imsx3d.classy.ui.classy.ClassySpace
import com.imsx3d.classy.ui.classy.ClassyNavigationBack
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.classy.ClassyAnchoredMenu
import com.imsx3d.classy.ui.theme.LocalFieldHost
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette
import com.imsx3d.classy.ui.theme.noRippleClickable
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.BoxWithConstraints
import com.imsx3d.classy.ui.classy.ClassyType


@Composable
fun SectionHeader(title: String, subtitle: String? = null, topSpacing: Dp = 20.dp) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = topSpacing, bottom = ClassySpace.sectionBottom)) {
        Text(
            title,
            style = ClassyType.settingsSection,
            color = colors.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        if (subtitle != null) {
            Spacer(Modifier.height(ClassySpace.labelGap))
            SupportingText(subtitle)
        }
    }
}

@Composable
internal fun SettingsSection(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        SectionHeader(title, subtitle, topSpacing = 0.dp)
        content()
        if (footer != null) SupportingText(footer, Modifier.padding(top = ClassySpace.sectionBottom))
    }
}

@Composable
internal fun SettingsTitledGroup(title: String?, content: @Composable ColumnScope.() -> Unit) {
    if (title == null) {
        SettingsGroupCard(content)
    } else {
        Column {
            Box(Modifier.fillMaxWidth().padding(horizontal = SettingsGroupRowInset)) {
                SectionHeader(title, topSpacing = 0.dp)
            }
            SettingsGroupCard(content)
        }
    }
}

@Composable
fun SettingsPageHeader(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val g = com.nevoit.glasense.theme.GlasenseTheme
    Column(
        modifier = Modifier.traceMeasure("Settings/header")
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ClassyNavigationBack(onBack)
            Spacer(Modifier.weight(1f))
            actions()
        }
        Spacer(Modifier.height(14.dp))
        Text(text = title, modifier = Modifier.fillMaxWidth().semantics { heading() },
            style = g.type.largeTitleEmphasized, textAlign = TextAlign.Center,
            color = LocalDefaultUiPalette.current?.text ?: g.colors.content)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            SupportingText(text = subtitle)
        }
    }
}

@Composable
internal fun SettingsFamilyScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    verticalSpacing: Dp = ClassyLayout.sectionSpacing,
    bottomCTA: (@Composable () -> Unit)? = null,
    itemGapOverride: Dp? = null,
    content: LazyListScope.(defaultUi: Boolean) -> Unit,
) {
    val palette = rememberDefaultUiPalette(forScheduleDisplay = true)
    val inherited = MaterialTheme.colorScheme
    if (palette == null) {
        ClassyScrollingPage(title = title, onBack = onBack, actions = actions, listState = listState,
            verticalSpacing = verticalSpacing, bottomCTA = bottomCTA, itemGapOverride = itemGapOverride) { content(false) }
    } else {
        val colors = remember(inherited, palette) { palette.scheduleDisplayScheme(inherited) }
        CompositionLocalProvider(LocalDefaultUiPalette provides palette) {
            MaterialTheme(colorScheme = colors) {
                ClassyScrollingPage(
                    title = title,
                    onBack = onBack,
                    actions = actions,
                    groupedSpacing = true,
                    containerColor = palette.surfaces.base,
                    listState = listState,
                    verticalSpacing = verticalSpacing,
                    bottomCTA = bottomCTA,
                    itemGapOverride = itemGapOverride,
                ) { content(true) }
            }
        }
    }
}

private val GroupRowMinHeight = ClassyLayout.minimumTouchTarget
private val SettingsGroupRowInset = 16.dp

@Composable
fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalDefaultUiPalette.current
    val shape = ClassyShapes.xl
    val container = palette?.surfaces?.card ?: MaterialTheme.colorScheme.surfaceContainer
    Column(
        modifier = Modifier.traceMeasure("Settings/group").fillMaxWidth()
            .settingsCard(container, shape)
            .then(if (palette == null) Modifier else Modifier.border(.5.dp, palette.groupOutline, shape))
    ) {
        CompositionLocalProvider(LocalFieldHost provides container) { content() }
    }
}

@Composable
fun Modifier.settingsCard(
    containerColor: Color,
    shape: Shape = ClassyShapes.xl
): Modifier = this.clip(shape).background(containerColor)

@Composable
fun SettingsGroupRow(
    title: String,
    subtitle: String? = null,
    titleBadge: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    titleStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = SettingsGroupRowInset,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.traceMeasure("Settings/row/$title")
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.noRippleClickable(onClick = onClick) else Modifier)
            .heightIn(min = GroupRowMinHeight)
            .padding(horizontal = horizontalPadding, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f)) {
            if (titleBadge == null) {
                Text(text = title, style = titleStyle, color = titleColor)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = titleStyle,
                        color = titleColor,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = titleBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        modifier = Modifier
                            .clip(ClassyShapes.capsule)
                            .background(colors.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                SupportingText(text = subtitle)
            }
        }
        trailing?.invoke(this)
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    titleBadge: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    horizontalPadding: Dp = SettingsGroupRowInset,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    SettingsGroupRow(
        title = title,
        subtitle = subtitle,
        titleBadge = titleBadge,
        horizontalPadding = horizontalPadding,
        modifier = Modifier.toggleable(
            value = checked,
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        trailing = { SettingsSwitchIndicator(checked, enabled, pressed) },
    )
}

@Composable
fun SettingsGroupFold(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = sleepyIndicatorSpec(),
        label = "group-fold-arrow"
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .noRippleClickable(onClick = onToggle)
                .heightIn(min = GroupRowMinHeight)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp).rotate(rotation)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = sleepyExpandEnter(),
            exit = sleepyExpandExit()
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) { content() }
        }
    }
}

@Composable
internal fun SettingsDisclosureRow(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    subtitle: String? = null,
    content: @Composable (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val hint = stringResource(if (expanded) com.imsx3d.classy.R.string.collapse else com.imsx3d.classy.R.string.expand)
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, sleepyIndicatorSpec(), label = "settings disclosure")
    val modifier = Modifier.semantics { role = Role.Button; stateDescription = hint; onClick(label = hint, action = null) }
    val arrow: @Composable () -> Unit = {
        Icon(Icons.Outlined.ExpandMore, null, Modifier.size(20.dp).rotate(rotation), tint = colors.onSurfaceVariant)
    }
    Column(Modifier.fillMaxWidth()) {
        SettingsGroupRow(title, subtitle = subtitle, onClick = onToggle, trailing = { arrow() }, modifier = modifier)
        AnimatedVisibility(expanded, enter = sleepyExpandEnter(), exit = sleepyExpandExit()) {
            Column(Modifier.fillMaxWidth().then(if (expanded) Modifier else Modifier.semantics { hideFromAccessibility() })) {
                SettingsRowDivider()
                content(expanded)
            }
        }
    }
}

@Composable
internal fun SettingsChoiceRow(
    title: String,
    options: List<String>,
    selectedKey: Int,
    onSelect: (Int) -> Unit,
    subtitle: String? = null,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    inlineActionLabel: String? = null,
    inlineAction: (@Composable (Modifier) -> Unit)? = null,
    enabled: Boolean = true,
    fallbackAction: (@Composable () -> Unit)? = null,
) {
    val menuOpen = expanded && enabled
    LaunchedEffect(expanded, enabled) {
        if (expanded && !enabled) onExpandedChange(false)
    }
    val colors = MaterialTheme.colorScheme
    val value = options.getOrNull(selectedKey)
    val valueStyle = MaterialTheme.typography.bodyMedium
    val titleStyle = MaterialTheme.typography.bodyLarge
    val hint = stringResource(if (menuOpen) com.imsx3d.classy.R.string.collapse else com.imsx3d.classy.R.string.expand)
    val arrowRotation by animateFloatAsState(if (menuOpen) 180f else 0f, sleepyIndicatorSpec(), label = "settings choice arrow")
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val rowPadding = SettingsGroupRowInset
    val arrowSize = 20.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val inlineActionWidth = inlineActionLabel?.let {
            with(density) {
                maxOf(ClassyLayout.minimumTouchTarget,
                    measurer.measure(it, ClassyType.callout, softWrap = false, maxLines = 1).size.width.toDp() + 24.dp)
            }
        }
        val reserveInlineAction = inlineAction != null && inlineActionWidth != null
        val menuTextWidth = with(density) {
            options.maxOf { measurer.measure(it, titleStyle, softWrap = false, maxLines = 1).size.width }.toDp()
        }
        val inline = value != null && with(density) {
            val titleWidth = measurer.measure(title, titleStyle, softWrap = false, maxLines = 1).size.width.toDp()
            val valueWidth = measurer.measure(value, valueStyle, softWrap = false, maxLines = 1).size.width.toDp()
            val rowChrome = rowPadding * 2 + 8.dp * 2 + arrowSize
            val actionChrome = if (reserveInlineAction) inlineActionWidth!! + 8.dp else 0.dp
            titleWidth + valueWidth + rowChrome + actionChrome <= maxWidth
        }
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val triggerMenuWidth = minOf(maxWidth, (menuTextWidth + 72.dp).coerceAtLeast(200.dp).coerceAtMost(320.dp))
                        SettingsGroupRow(
                            title = title,
                            subtitle = value.takeUnless { inline },
                            onClick = if (enabled) ({ onExpandedChange(!menuOpen) }) else null,
                            horizontalPadding = rowPadding,
                            modifier = Modifier.semantics {
                                role = Role.Button
                                stateDescription = hint
                                if (enabled) onClick(label = hint, action = null) else disabled()
                            },
                            trailing = {
                                if (inline) Text(value, style = valueStyle, color = colors.onSurfaceVariant)
                                Icon(Icons.Outlined.ExpandMore, null,
                                    Modifier.size(arrowSize).rotate(arrowRotation).testTag(
                                        if (menuOpen) "settings-choice-arrow-expanded" else "settings-choice-arrow-collapsed"),
                                    tint = colors.onSurfaceVariant)
                            },
                        )
                        ClassyAnchoredMenu(
                            expanded = menuOpen,
                            onDismissRequest = { onExpandedChange(false) },
                            modifier = Modifier.width(triggerMenuWidth),
                            offset = DpOffset(x = if (layoutDirection == LayoutDirection.Ltr) maxWidth - triggerMenuWidth else 0.dp, y = 0.dp),
                        ) {
                            Column(Modifier.fillMaxWidth().selectableGroup()
                                .then(if (menuOpen) Modifier else Modifier.semantics { hideFromAccessibility() })) {
                                if (subtitle != null) SupportingText(subtitle, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                                options.forEachIndexed { index, option ->
                                    val chosen = index == selectedKey
                                    SettingsGroupRow(
                                        title = option,
                                        onClick = if (menuOpen) ({ onExpandedChange(false); onSelect(index) }) else null,
                                        modifier = Modifier.semantics { role = Role.RadioButton; selected = chosen },
                                        trailing = {
                                            if (chosen) Icon(Icons.Outlined.Check, null, tint = colors.onSurface, modifier = Modifier.size(20.dp))
                                            else Spacer(Modifier.size(20.dp))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                if (inline && inlineAction != null) {
                    Spacer(Modifier.width(8.dp))
                    inlineAction(Modifier.width(inlineActionWidth!!))
                }
            }
            if (!inline) fallbackAction?.invoke()
        }
    }
}

@Composable
fun SettingsRowDivider() {
    val colors = MaterialTheme.colorScheme
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        thickness = androidx.compose.ui.unit.Dp.Hairline,
        color = LocalDefaultUiPalette.current?.divider ?: colors.outlineVariant.copy(alpha = SleepyTheme.Alpha.hairline)
    )
}

@Composable
fun SettingsNoteRow(text: String, topPadding: Dp = 0.dp, bottomPadding: Dp = 12.dp) {
    SupportingText(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = topPadding, bottom = bottomPadding)
    )
}

@Composable
fun SettingsSegmentedRow(
    title: String,
    options: List<String>,
    selectedKey: Int,
    onSelect: (Int) -> Unit,
    subtitle: String? = null,
    height: Dp = ClassyLayout.minimumTouchTarget,
    enabled: Boolean = true
) {
    @Composable
    fun StackedContent() {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                if (subtitle != null) {
                    Spacer(Modifier.height(4.dp))
                    SupportingText(subtitle)
                }
                Spacer(Modifier.height(6.dp))
                SettingsRowSegmented(
                    options = options, selectedKey = selectedKey, onSelect = onSelect,
                    height = height, modifier = Modifier.fillMaxWidth(), enabled = enabled
                )
            }
    }
    if (subtitle != null) {
        StackedContent()
        return
    }
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val titleWidth = with(density) {
        textMeasurer.measure(AnnotatedString(title), MaterialTheme.typography.bodyLarge).size.width.toDp()
    }
    val controlWidth = segmentedTabWidth(options)
    BoxWithConstraints(modifier = Modifier.traceMeasure("Settings/segmented/$title").fillMaxWidth()) {
        val available = maxWidth - 32.dp
        if (titleWidth + 8.dp + controlWidth > available) {
            StackedContent()
        } else {
            SettingsGroupRow(
                title = title, subtitle = subtitle,
                trailing = {
                    SettingsRowSegmented(
                        options = options, selectedKey = selectedKey, onSelect = onSelect, height = height, enabled = enabled
                    )
                }
            )
        }
    }
}

@Composable
fun SettingsRowSegmented(
    options: List<String>,
    selectedKey: Int,
    onSelect: (Int) -> Unit,
    height: Dp = ClassyLayout.minimumTouchTarget,
    modifier: Modifier? = null,
    enabled: Boolean = true
) {
    SegmentedSwitcher(
        options = options.mapIndexed { index, label -> index to label },
        selected = selectedKey,
        onSelect = onSelect,
        modifier = modifier ?: Modifier.width(segmentedTabWidth(options)),
        carrierColor = MaterialTheme.colorScheme.surfaceContainer,
        minimumHeight = height,
        enabled = enabled,
    )
}

@Composable
fun DisplayModeOption(label: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).noRippleClickable(onClick).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = if (selected) colors.primary else colors.onSurface)
            if (subtitle.isNotEmpty()) {
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        if (selected) Icon(Icons.Outlined.Check, null, tint = colors.primary, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun GlasenseIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    compact: Boolean = false
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(if (compact) 32.dp else 40.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
            modifier = Modifier.size(if (compact) 18.dp else 20.dp)
        )
    }
}

@Composable
fun GlasenseButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    cta: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val colors = if (primary) com.imsx3d.classy.ui.theme.primaryFilledButtonColors()
    else androidx.compose.material3.ButtonDefaults.filledTonalButtonColors()
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        modifier = modifier
            .fillMaxWidth()
            .height(if (cta) SleepyTheme.Buttons.ctaHeight else SleepyTheme.Buttons.regularHeight),
        shape = SleepyTheme.Buttons.shape
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SettingsSliderRow(
    title: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    subtitle: String? = null,
    onValueChangeFinished: () -> Unit = {},
    enabled: Boolean = true
) {
    val colors = com.imsx3d.classy.ui.classy.ClassyTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f).alignByBaseline()) {
                Text(text = title, style = com.imsx3d.classy.ui.classy.ClassyType.body, color = colors.contentPrimary)
                if (subtitle != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(text = subtitle, style = com.imsx3d.classy.ui.classy.ClassyType.callout, color = colors.contentSecondary)
                }
            }
            Text(
                text = valueText,
                modifier = Modifier.alignByBaseline(),
                style = com.imsx3d.classy.ui.classy.ClassyType.callout.copy(fontFeatureSettings = "tnum"),
                color = colors.contentPrimary
            )
        }
        com.imsx3d.classy.ui.classy.ClassySlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = valueText
            },
        )
    }
}

@Composable
fun BoxScope.StatusBarScrim(containerColor: Color) {
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(statusBarHeight)
            .background(containerColor)
    )
}

@Composable
fun GlasenseRadio(selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(ClassyShapes.capsule)
                .border(2.dp, if (selected) colors.primary else colors.outline, ClassyShapes.capsule)
        )
        if (selected) {
            Box(modifier = Modifier.size(8.dp).clip(ClassyShapes.capsule).background(colors.primary))
        }
    }
}

@Composable
fun GlasenseProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    thickness: Dp = 4.dp
) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier = modifier.fillMaxWidth().height(thickness)) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = colors.surfaceVariant, size = size, cornerRadius = radius)
        drawRoundRect(
            color = colors.primary,
            size = Size(size.width * progress.coerceIn(0f, 1f), size.height),
            cornerRadius = radius
        )
    }
}

@Composable
fun GlasenseSpinner(modifier: Modifier = Modifier, size: Dp = 18.dp, strokeWidth: Dp = 2.dp) {
    val action = com.imsx3d.classy.ui.theme.primaryActionColors()
    val transition = rememberInfiniteTransition(label = "glasense-spinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = SleepySpinMillis, easing = LinearEasing)),
        label = "glasense-spinner-angle"
    )
    Canvas(modifier = modifier.size(size)) {
        val stroke = strokeWidth.toPx()
        drawArc(
            color = action.container,
            startAngle = angle,
            sweepAngle = 100f,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(this.size.width - stroke, this.size.height - stroke)
        )
    }
}
