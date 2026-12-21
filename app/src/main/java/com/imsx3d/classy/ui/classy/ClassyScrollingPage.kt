package com.imsx3d.classy.ui.classy

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import com.imsx3d.classy.ui.component.SupportingText
import com.imsx3d.classy.ui.component.traceMeasure
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.rememberDefaultUiPalette

@Composable
internal fun ClassyScrollingPage(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    verticalSpacing: Dp = ClassyLayout.sectionSpacing,
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    bottomCTA: (@Composable () -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.background,
    horizontalPadding: Dp = ClassyLayout.pagePadding,
    maxContentWidth: Dp = ClassyLayout.readingWidth,
    listState: LazyListState = rememberLazyListState(),
    headerSurface: Color? = LocalDefaultUiPalette.current?.navigationControlSurface,
    groupedSpacing: Boolean = false,
    defaultAppearanceContent: Boolean = false,
    itemGapOverride: Dp? = null,
    bottomPadding: Dp = ClassyLayout.pagePadding,
    content: LazyListScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val contentPalette = if (defaultAppearanceContent) rememberDefaultUiPalette(forScheduleDisplay = true) else null
    val pageColor = contentPalette?.surfaces?.base ?: containerColor
    val toolbar = classyEditorToolbarHeight()
    Scaffold(
        modifier = Modifier.traceMeasure("Page/$title").fillMaxSize().background(pageColor)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).imePadding(),
        containerColor = pageColor,
        snackbarHost = snackbarHost,
        topBar = {
            Box(Modifier.fillMaxWidth().windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                contentAlignment = Alignment.TopCenter) {
                CompositionLocalProvider(LocalDefaultUiPalette provides (contentPalette ?: LocalDefaultUiPalette.current)) {
                    ClassyScrollingTitle(title, onBack, headerSurface, actions, listState, toolbar,
                        subtitle,
                        Modifier.widthIn(max = maxContentWidth).fillMaxWidth().padding(horizontal = horizontalPadding)
                            .testTag("settings-compact-header"))
                }
            }
        },
        bottomBar = {
            if (bottomCTA != null) {
                Box(Modifier.fillMaxWidth().background(pageColor).navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = maxContentWidth).fillMaxWidth()) { bottomCTA() }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(
                start = padding.calculateLeftPadding(LayoutDirection.Ltr),
                end = padding.calculateRightPadding(LayoutDirection.Ltr),
                top = toolbar,
                bottom = padding.calculateBottomPadding()
            ),
            contentAlignment = Alignment.TopCenter
        ) {
            val titlePadding = (padding.calculateTopPadding() - toolbar).coerceAtLeast(0.dp) + 16.dp
            @Composable
            fun PageList() {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.traceMeasure("Page/list/$title").widthIn(max = maxContentWidth).fillMaxSize()
                        .drawWithCache {
                            val fade = HeaderFade(pageColor, this)
                            val length = fade.length
                            val distance = (titlePadding - 16.dp).toPx()
                            onDrawWithContent {
                                drawContent()
                                val strength = ((listState.titleOffset() - distance) / length).coerceIn(0f, 1f)
                                if (strength > 0f) drawRect(fade.brush, size = Size(size.width, length),
                                    alpha = strength)
                            }
                        },
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        top = titlePadding,
                        end = horizontalPadding,
                        bottom = bottomPadding,
                    ),
                    verticalArrangement = if (itemGapOverride != null) Arrangement.spacedBy(itemGapOverride)
                        else Arrangement.spacedBy(if (groupedSpacing) 24.dp else verticalSpacing)
                ) {
                    if (subtitle != null && onBack != null) item { SupportingText(text = subtitle) }
                    content()
                }
            }
            if (contentPalette == null) {
                PageList()
            } else {
                CompositionLocalProvider(LocalDefaultUiPalette provides contentPalette) {
                    MaterialTheme(colorScheme = contentPalette.appearanceSettingsScheme(colors)) {
                        PageList()
                    }
                }
            }
        }
    }
}

// A short first row can leave the logical viewport while still inside the top padding.
private fun LazyListState.titleOffset(): Float {
    if (firstVisibleItemIndex == 0) return firstVisibleItemScrollOffset.toFloat()
    val first = layoutInfo.visibleItemsInfo.firstOrNull()
    return if (first?.index == 0) -first.offset.toFloat() else Float.POSITIVE_INFINITY
}

@Composable
private fun ClassyScrollingTitle(
    title: String,
    onBack: (() -> Unit)?,
    headerSurface: Color?,
    actions: @Composable RowScope.() -> Unit,
    list: LazyListState,
    toolbar: Dp,
    subtitle: String?,
    modifier: Modifier,
) {
    val ratio = ClassyType.title.fontSize.value / ClassyType.pageTitle.fontSize.value
    val settledOffset = remember(list) { Animatable(0f) }
    var collapseDistance by remember { mutableIntStateOf(1) }
    LaunchedEffect(list) {
        snapshotFlow { Triple(list.isScrollInProgress, list.titleOffset(), collapseDistance) }
            .collectLatest { (scrolling, offset, distance) ->
                val remaining = if (!scrolling && offset > 0f) (distance - offset).coerceAtLeast(0f) else 0f
                settledOffset.animateTo(remaining, tween(180))
            }
    }
    Layout(modifier = modifier, content = {
        Box { if (onBack != null) ClassyNavigationBack(onBack, surface = headerSurface) }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        Text(title, Modifier.semantics { heading() }, color = LocalDefaultUiPalette.current?.text
            ?: MaterialTheme.colorScheme.onSurface, style = ClassyType.pageTitle, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(title, Modifier.clearAndSetSemantics {}, color = LocalDefaultUiPalette.current?.text
            ?: MaterialTheme.colorScheme.onSurface, style = ClassyType.title, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        Box { if (onBack == null && subtitle != null) SupportingText(subtitle) }
    }) { children, bounds ->
        val width = bounds.maxWidth
        val bar = toolbar.roundToPx()
        val slot = bounds.copy(minWidth = 0, minHeight = 0, maxWidth = (width - 48.dp.roundToPx()).coerceAtLeast(0) / 2)
        val back = children[0].measure(slot)
        val buttons = children[1].measure(slot)
        val room = width - 2 * (maxOf(back.width, buttons.width) + ClassySpace.groupGap.roundToPx())
        val label = children[2].measure(slot.copy(maxWidth = (room / ratio).toInt().coerceIn(1, width.coerceAtLeast(1))))
        val compact = children[3].measure(bounds.copy(minWidth = 0, minHeight = 0,
            maxWidth = room.coerceAtLeast(0), maxHeight = bar))
        val details = children[4].measure(slot.copy(maxWidth = width))
        val root = onBack == null
        val titleTop = if (root) 18.dp.roundToPx() else bar + 6.dp.roundToPx()
        val detailsTop = titleTop + label.height + 4.dp.roundToPx()
        val distance = (detailsTop + details.height - bar).coerceAtLeast(1)
        collapseDistance = distance
        val center = (width - label.width) / 2
        val start = if (layoutDirection == LayoutDirection.Ltr) -center else center
        layout(width, (bar + distance).coerceAtMost(bounds.maxHeight)) {
            back.placeRelative(0, (bar - back.height) / 2)
            buttons.placeRelative(width - buttons.width, (bar - buttons.height) / 2)
            val t = ((list.titleOffset() + settledOffset.value) / distance).coerceIn(0f, 1f)
            label.placeRelativeWithLayer(center, titleTop) {
                alpha = ((1f - t) / .15f).coerceIn(0f, 1f)
                scaleX = 1f + (ratio - 1f) * t
                scaleY = scaleX
                translationX = if (root) start * (1f - t) else 0f
                translationY = (bar / 2f - titleTop - label.height / 2f) * t
            }
            compact.placeRelativeWithLayer((width - compact.width) / 2, (bar - compact.height) / 2) {
                alpha = ((t - .85f) / .15f).coerceIn(0f, 1f)
            }
            if (details.width > 0 && details.height > 0) details.placeRelativeWithLayer(
                0, detailsTop
            ) {
                alpha = 1f - t
                translationY = -distance * t
            }
        }
    }
}
