package com.imsx3d.classy.ui.component

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.flow.first

internal val LocalWeekPageOffsetFraction = staticCompositionLocalOf<(() -> Float)?> { null }
internal val LocalWeekPagerObserver = staticCompositionLocalOf<((PagerState) -> Unit)?> { null }

@Composable
internal fun RetainedWeekPager(
    state: PagerState,
    selectedPage: Int,
    userScrollEnabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pageVisible = LocalMainTabVisible.current
    LocalWeekPagerObserver.current?.let { observer -> SideEffect { observer(state) } }
    val fling = PagerDefaults.flingBehavior(state)
    val overscroll = rememberOverscrollEffect()
    var gestureAnchor by remember(state, selectedPage) { mutableIntStateOf(selectedPage) }
    val anchor = gestureAnchor.coerceIn(0, (state.pageCount - 1).coerceAtLeast(0))
    val pendingSelection = remember(state, selectedPage) {
        mutableStateOf(selectedPage.takeIf { it != state.settledPage })
    }
    val latestPendingSelection = rememberUpdatedState(pendingSelection)
    LaunchedEffect(pendingSelection) {
        val target = pendingSelection.value ?: return@LaunchedEffect
        snapshotFlow { state.currentPage == target && state.currentPageOffsetFraction == 0f }
            .first { it }
        pendingSelection.value = null
    }
    val pages = remember(anchor, state.pageCount) {
        ((anchor - 1).coerceAtLeast(0)..(anchor + 1).coerceAtMost(state.pageCount - 1)).toList()
    }
    Box(modifier.clipToBounds()
        .pointerInput(state, pendingSelection, userScrollEnabled) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (userScrollEnabled) gestureAnchor = pendingSelection.value ?: state.currentPage
            }
        }
        .then(if (overscroll == null) Modifier else Modifier.overscroll(overscroll))
        .scrollable(
        state = state,
        orientation = Orientation.Horizontal,
        enabled = userScrollEnabled,
        reverseDirection = !rtl,
        flingBehavior = fling,
        overscrollEffect = overscroll,
    )) {
        HorizontalPager(state = state, userScrollEnabled = false,
            modifier = Modifier.fillMaxSize().clearAndSetSemantics { }) {
            Spacer(Modifier.fillMaxSize())
        }
        pages.forEach { page -> key(page) {
            val offset = remember(state, page) { {
                page - (latestPendingSelection.value.value?.toFloat()
                    ?: (state.currentPage + state.currentPageOffsetFraction))
            } }
            Box(Modifier.fillMaxSize().graphicsLayer {
                translationX = offset() * size.width * if (rtl) -1f else 1f
            }
                .then(if (page == selectedPage) Modifier else Modifier.clearAndSetSemantics { })) {
                CompositionLocalProvider(LocalMainTabVisible provides (pageVisible && page == selectedPage),
                    LocalWeekPageOffsetFraction provides offset) {
                    content(page)
                }
            }
        } }
    }
}
