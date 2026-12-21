package com.imsx3d.classy.ui.classy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.ui.theme.primaryActionColors

private val EditorControlVisual = 32.dp

@Composable
internal fun classyEditorToolbarHeight(): Dp = with(LocalDensity.current) {
    maxOf(ClassyU13Metrics.toolbar, ClassyType.title.lineHeight.toDp() * 2)
}

@Composable
internal fun ClassyCenteredHeader(
    modifier: Modifier,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    titleFits: ((constraints: Constraints, requireUnbrokenWords: Boolean) -> Boolean)? = null,
    title: @Composable () -> Unit,
) {
    Layout(modifier = modifier, content = {
        Box { leading() }
        Box { trailing() }
        Box(contentAlignment = Alignment.Center) { title() }
    }) { children, constraints ->
        val width = constraints.maxWidth
        val slotConstraints = constraints.copy(minWidth = 0, minHeight = 0, maxWidth = ((width - 48.dp.roundToPx()) / 2).coerceAtLeast(0))
        val start = children[0].measure(slotConstraints)
        val end = children[1].measure(slotConstraints)
        val gap = ClassySpace.groupGap.roundToPx()
        val reserve = maxOf(start.width, end.width) + gap
        val titleConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        var titleWidth = (width - reserve * 2).coerceAtLeast(0)
        var titleStart = 0
        if (titleFits != null && start.width > 0 && end.width == 0 && end.height == 0 &&
            !titleFits(titleConstraints.copy(maxWidth = titleWidth), false)) {
            val centeredWidth = width - 2 * start.width
            val openStart = start.width + gap
            val openWidth = width - openStart
            if (centeredWidth > titleWidth && titleFits(titleConstraints.copy(maxWidth = centeredWidth), true)) {
                titleWidth = centeredWidth
            } else if (openWidth > titleWidth && titleFits(titleConstraints.copy(maxWidth = openWidth), true)) {
                titleStart = openStart
                titleWidth = openWidth
            }
        }
        val name = children[2].measure(titleConstraints.copy(maxWidth = titleWidth))
        val height = maxOf(constraints.minHeight, start.height, end.height, name.height)
        layout(width, height) {
            start.placeRelative(0, (height - start.height) / 2)
            end.placeRelative(width - end.width, (height - end.height) / 2)
            name.placeRelative(titleStart + (width - titleStart - name.width) / 2, (height - name.height) / 2)
        }
    }
}

@Composable
internal fun ClassyEditorHeaderRow(title: String, modifier: Modifier, onBack: () -> Unit,
    backEnabled: Boolean, actions: List<@Composable () -> Unit>) {
    ClassyCenteredHeader(modifier.padding(horizontal = 8.dp),
        leading = { ClassyNavigationBack(onBack, Modifier.testTag("u13_back_row"), enabled = backEnabled) },
        trailing = { Row(verticalAlignment = Alignment.CenterVertically) { actions.forEach { it() } } }) {
        ClassyText(title, Modifier.testTag("u13_page_title").semantics { heading() },
            style = ClassyType.title, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun ClassyNavigationBack(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    surface: Color? = null,
    description: String = stringResource(R.string.back),
) {
    ClassyHeaderIconButton(Icons.AutoMirrored.Outlined.ArrowBack, description, modifier,
        enabled = enabled, surface = surface, iconSize = 21.dp, onClick = onBack)
}

@Composable
internal fun ClassyEditorAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    val style = ClassyType.calloutEmphasized
    val density = LocalDensity.current
    val visual = with(density) { (style.lineHeight.toDp() + 6.dp).coerceAtLeast(EditorControlVisual) }
    val height = (visual + 16.dp).coerceAtLeast(ClassySpace.rowMin)
    val colors = primaryActionColors()
    val working = if (busy) stringResource(R.string.editor_working) else null
    EditorControl(modifier.widthIn(min = 56.dp), visual, Dp.Unspecified, height,
        if (enabled && !busy) colors.container else Color.Transparent, enabled && !busy, working, onClick,
        feedbackInk = colors.content) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = ClassyTheme.colors.contentSecondary, strokeWidth = 2.dp)
        else ClassyText(label, Modifier.padding(horizontal = 10.dp), style,
            color = if (enabled) colors.content else ClassyTheme.colors.contentTertiary, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EditorControl(
    modifier: Modifier,
    visualHeight: Dp,
    visualWidth: Dp,
    hitHeight: Dp,
    fill: Color,
    enabled: Boolean,
    description: String?,
    onClick: () -> Unit,
    feedbackInk: Color,
    content: @Composable () -> Unit,
) {
    val shape = ClassyShapes.capsule
    val offset = with(LocalDensity.current) { ((hitHeight.roundToPx() - visualHeight.roundToPx() + 1) / 2).toDp() }
    Box(modifier.height(hitHeight).semantics {
        role = Role.Button
        if (description != null) contentDescription = description
        if (!enabled) disabled()
    }.then(if (enabled) Modifier.noRippleClickable(shape, visualHeight, visualWidth, offset, feedbackInk = feedbackInk, onClick = onClick)
        else Modifier), contentAlignment = Alignment.Center) {
        Box(Modifier.height(visualHeight).then(if (visualWidth == Dp.Unspecified) Modifier.widthIn(min = 56.dp) else Modifier.width(visualWidth))
            .background(fill, shape), contentAlignment = Alignment.Center) { content() }
    }
}
