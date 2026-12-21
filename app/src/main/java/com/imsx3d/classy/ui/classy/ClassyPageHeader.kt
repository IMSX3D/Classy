package com.imsx3d.classy.ui.classy

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.theme.ClassyLayout

enum class ClassyPageHeaderKind { Primary, Browse, Task, Editor }

internal val LocalClassyU13CompositionObserver = staticCompositionLocalOf<((String) -> Unit)?> { null }

fun classyHeaderCollapse(kind: ClassyPageHeaderKind, scrollPx: Float, distancePx: Float): Float =
    if (kind == ClassyPageHeaderKind.Task || kind == ClassyPageHeaderKind.Editor) 1f
    else (scrollPx / distancePx.coerceAtLeast(1f)).coerceIn(0f, 1f)

internal class HeaderFade(page: Color, density: androidx.compose.ui.unit.Density) {
    private val dark = page.luminance() < .35f
    val length = with(density) { (if (dark) 12.dp else 16.dp).toPx() }
    val brush = Brush.verticalGradient(
        listOf(page.copy(alpha = if (dark) .32f else .52f), page.copy(alpha = 0f)), endY = length)
}

internal fun classyHeaderExpandedHeight(kind: ClassyPageHeaderKind, titleLine: Dp): Dp = when (kind) {
    ClassyPageHeaderKind.Primary -> ClassyU13Metrics.headerTop + titleLine + ClassySpace.sectionBottom
    ClassyPageHeaderKind.Browse -> ClassyU13Metrics.backRow + ClassyU13Metrics.backTitleGap + titleLine + ClassySpace.sectionBottom
    ClassyPageHeaderKind.Task, ClassyPageHeaderKind.Editor -> ClassyU13Metrics.toolbar
}

@Composable
fun ClassyPageScaffold(title: String, kind: ClassyPageHeaderKind, scroll: ScrollState,
    modifier: Modifier = Modifier, onBack: () -> Unit = {}, actions: List<@Composable () -> Unit> = emptyList(),
    content: @Composable ColumnScope.() -> Unit) {
    val density = LocalDensity.current
    val observer = LocalClassyU13CompositionObserver.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val expanded = if (kind == ClassyPageHeaderKind.Editor || kind == ClassyPageHeaderKind.Task) classyEditorToolbarHeight()
        else classyHeaderExpandedHeight(kind, with(density) { ClassyType.pageTitle.lineHeight.toDp() })
    val collapse = remember(kind, scroll, density) {
        { classyHeaderCollapse(kind, scroll.value.toFloat(), with(density) { ClassyU13Metrics.collapseDistance.toPx() }) }
    }
    Box(modifier.fillMaxSize().background(ClassyTheme.colors.page).navigationBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(top = top + expanded)) {
            if (observer != null) SideEffect { observer("page-content") }
            content()
        }
        ClassyPageHeader(title, kind, collapse, onBack = onBack, actions = actions,
            scrolled = { scroll.value > 0 })
    }
}

@Composable
fun ClassyPageHeader(title: String, kind: ClassyPageHeaderKind, collapse: Float,
    modifier: Modifier = Modifier, onBack: () -> Unit = {}, actions: List<@Composable () -> Unit> = emptyList(),
    canvasColor: Color = ClassyTheme.colors.page, scrolled: () -> Boolean = { false }, editorBackEnabled: Boolean = true) =
    ClassyPageHeader(title, kind, { collapse }, modifier, onBack, actions, scrolled, canvasColor, editorBackEnabled)

@Composable
internal fun ClassyAdaptiveTaskHeader(
    title: String,
    canvasColor: Color,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    iconActions: List<@Composable () -> Unit>,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val control = with(density) { ClassyLayout.minimumTouchTarget.roundToPx() }
        val inset = with(density) { ClassySpace.sectionBottom.roundToPx() }
        val gap = with(density) { ClassySpace.groupGap.roundToPx() }
        val actionsWidth = control * maxOf(1, iconActions.size)
        val centeredTitleWidth = constraints.maxWidth - 2 * (inset + actionsWidth + gap)
        val fits = centeredTitleWidth > 0 && !textMeasurer.measure(
            text = title,
            style = ClassyType.title,
            maxLines = 2,
            constraints = Constraints(maxWidth = centeredTitleWidth),
        ).hasVisualOverflow
        if (fits) {
            ClassyPageHeader(title, ClassyPageHeaderKind.Task, 1f, onBack = onBack,
                actions = iconActions, canvasColor = canvasColor)
        } else {
            val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Column(Modifier.fillMaxWidth().background(canvasColor).padding(top = status)
                .padding(horizontal = ClassySpace.sectionBottom)
                .padding(bottom = ClassyU13Metrics.headerEdgeExtension)
                .testTag("u13_header_frame"), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().height(ClassyU13Metrics.toolbar),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    ClassyNavigationBack(onBack, Modifier.testTag("u13_back_row"),
                        description = stringResource(R.string.u13_back))
                    Row(verticalAlignment = Alignment.CenterVertically) { iconActions.forEach { it() } }
                }
                ClassyTaskTitle(title)
            }
        }
    }
}

@Composable
private fun ClassyTaskTitle(title: String) {
    ClassyText(title, Modifier.testTag("u13_page_title").semantics { heading() },
        style = ClassyType.title, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
fun ClassyPageHeader(title: String, kind: ClassyPageHeaderKind, collapse: () -> Float,
    modifier: Modifier = Modifier, onBack: () -> Unit = {}, actions: List<@Composable () -> Unit> = emptyList(),
    scrolled: () -> Boolean = { collapse() > 0f }, canvasColor: Color = ClassyTheme.colors.page,
    editorBackEnabled: Boolean = true) {
    require(actions.size <= 2)
    val observer = LocalClassyU13CompositionObserver.current
    if (observer != null) SideEffect { observer("header") }
    val density = LocalDensity.current
    val browse = kind == ClassyPageHeaderKind.Browse
    val editor = kind == ClassyPageHeaderKind.Editor
    val task = kind == ClassyPageHeaderKind.Task
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val titleLine = with(density) { ClassyType.pageTitle.lineHeight.toDp() }
    val expanded = if (editor || task) classyEditorToolbarHeight() else classyHeaderExpandedHeight(kind, titleLine)
    val baseTop = when { browse -> ClassyU13Metrics.backRow + ClassyU13Metrics.backTitleGap
        else -> ClassyU13Metrics.headerTop }
    val baseStart = ClassySpace.sectionTop
    val ratio = ClassyType.title.fontSize.value / ClassyType.pageTitle.fontSize.value
    val toolbar = classyEditorToolbarHeight()
    val compactTop = (toolbar - titleLine * ratio) / 2
    val compactTitleTop = (toolbar - with(density) { ClassyType.title.lineHeight.toDp() }) / 2
    val page = canvasColor
    val fade = remember(page, density) { HeaderFade(page, density) }
    Box(modifier.fillMaxWidth().height(status + expanded + ClassyU13Metrics.headerEdgeExtension).drawBehind {
        val p = if (task || editor) 1f else collapse().coerceIn(0f, 1f)
        val visual = status.toPx() + if (editor || task) expanded.toPx() else
            expanded.toPx() * (1f - p) + toolbar.toPx() * p
        drawRect(page, size = Size(size.width, visual))
        if (scrolled()) {
            translate(top = visual) { drawRect(fade.brush, size = Size(size.width, fade.length)) }
        }
    }) {
        if (editor) {
            ClassyEditorHeaderRow(title, Modifier.fillMaxWidth().padding(top = status).height(expanded)
                .testTag("u13_header_frame"), onBack, editorBackEnabled, actions)
        } else if (task) {
            ClassyCenteredHeader(Modifier.fillMaxWidth().padding(top = status).height(expanded)
                .padding(horizontal = ClassySpace.sectionBottom).testTag("u13_header_frame"),
                leading = { ClassyNavigationBack(onBack, Modifier.testTag("u13_back_row"),
                    description = stringResource(R.string.u13_back)) },
                trailing = { Row(verticalAlignment = Alignment.CenterVertically) { actions.forEach { it() } } }) {
                ClassyTaskTitle(title)
            }
        } else if (browse) {
            ClassyCenteredHeader(Modifier.fillMaxWidth().padding(top = status).height(expanded)
                .padding(horizontal = ClassySpace.sectionBottom).testTag("u13_header_frame"),
                leading = { Box(Modifier.height(expanded), contentAlignment = Alignment.TopStart) {
                    ClassyNavigationBack(onBack,
                        Modifier.testTag("u13_back_row").graphicsLayer {
                            translationY = (toolbar - ClassyU13Metrics.backRow).toPx() / 2
                        }, description = stringResource(R.string.u13_back))
                } }, trailing = { Box(Modifier.height(expanded), contentAlignment = Alignment.TopEnd) {
                    Row(Modifier.height(toolbar), verticalAlignment = Alignment.CenterVertically) { actions.forEach { it() } }
                } }) {
                Box(Modifier.height(expanded), contentAlignment = Alignment.TopCenter) {
                    ClassyText(title, Modifier.offset(y = baseTop).graphicsLayer {
                        val progress = collapse().coerceIn(0f, 1f)
                        alpha = ((1f - progress) / .15f).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(.5f, 0f)
                        scaleX = 1f + (ratio - 1f) * progress; scaleY = scaleX
                        translationY = (compactTop - baseTop).toPx() * progress
                    }.testTag("u13_page_title").semantics { heading() }, style = ClassyType.pageTitle,
                        textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    ClassyText(title, Modifier.offset(y = compactTitleTop).graphicsLayer {
                        alpha = ((collapse().coerceIn(0f, 1f) - .85f) / .15f).coerceIn(0f, 1f)
                    }.clearAndSetSemantics {}, style = ClassyType.title,
                        textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
        Box(Modifier.fillMaxWidth().padding(top = status).height(expanded).testTag("u13_header_frame")) {
            ClassyText(title, Modifier.padding(start = baseStart,
                end = if (actions.isEmpty()) ClassySpace.sectionTop else ClassyU13Metrics.headerActionsReserve)
                .offset(y = baseTop).graphicsLayer {
                    val p = collapse().coerceIn(0f, 1f)
                    alpha = ((1f - p) / .15f).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = 1f + (ratio - 1f) * p; scaleY = scaleX
                    translationY = (compactTop - baseTop).toPx() * p
                }.testTag("u13_page_title").semantics { heading() },
                style = ClassyType.pageTitle,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            ClassyCenteredHeader(Modifier.fillMaxWidth().height(toolbar)
                .padding(horizontal = ClassySpace.sectionBottom),
                leading = {},
                trailing = { Row { actions.forEach { Box(Modifier.size(ClassyLayout.minimumTouchTarget)) } } }) {
                ClassyText(title, Modifier.graphicsLayer {
                    alpha = ((collapse().coerceIn(0f, 1f) - .85f) / .15f).coerceIn(0f, 1f)
                }.clearAndSetSemantics {}, style = ClassyType.title,
                    textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.align(Alignment.TopEnd).padding(end = ClassySpace.sectionBottom).height(toolbar),
                verticalAlignment = Alignment.CenterVertically) { actions.forEach { it() } }
        }
        }
    }
}
