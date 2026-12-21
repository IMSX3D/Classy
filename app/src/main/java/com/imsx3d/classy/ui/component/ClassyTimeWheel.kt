package com.imsx3d.classy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassySpace
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.theme.noRippleClickable
import kotlinx.coroutines.launch

internal fun LazyListState.centeredTimeValue(lastValue: Int, rowHeightPx: Int): Int =
    (firstVisibleItemIndex + if (firstVisibleItemScrollOffset * 2 >= rowHeightPx) 1 else 0)
        .coerceAtMost(lastValue)

internal fun Int.timeWheelText(): String = toString().padStart(2, '0')

@Composable
internal fun ClassyTimeWheel(hours: LazyListState, minutes: LazyListState, rowHeight: Dp,
    hour: Int, minute: Int) {
    val colors = ClassyTheme.colors
    val shape = ClassyTheme.shapes.md
    Box(
        Modifier
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.widthIn(min = 144.dp, max = 220.dp).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)
            ) {
                Text(stringResource(R.string.time_picker_hour), Modifier.weight(1f),
                    style = ClassyType.callout, color = colors.contentSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(stringResource(R.string.time_picker_minute), Modifier.weight(1f),
                    style = ClassyType.callout, color = colors.contentSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            Box(
                Modifier.fillMaxWidth().height(rowHeight * 3),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.fillMaxWidth().height(rowHeight).testTag("time-wheel-band")
                        .background(colors.accentSoft, shape)
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ClassySpace.groupGap)
                ) {
                    TimeWheelColumn(hours, hour, 24, rowHeight, "time-hour", Modifier.weight(1f))
                    TimeWheelColumn(minutes, minute, 60, rowHeight, "time-minute", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TimeWheelColumn(state: LazyListState, value: Int, count: Int, rowHeight: Dp,
    tag: String, modifier: Modifier) {
    val colors = ClassyTheme.colors
    val shape = ClassyTheme.shapes.md
    val scope = rememberCoroutineScope()
    LazyColumn(
        modifier = modifier.fillMaxWidth().height(rowHeight * 3).testTag(tag),
        state = state,
        contentPadding = PaddingValues(vertical = rowHeight),
        flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Center),
        overscrollEffect = null,
    ) {
        items(count) { index ->
            Box(
                Modifier.fillMaxWidth().height(rowHeight).testTag("$tag-$index")
                    .semantics { selected = index == value }
                    .noRippleClickable(feedbackShape = shape) {
                        scope.launch { state.animateScrollToItem(index) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(index.timeWheelText(), style = ClassyType.title.copy(fontFeatureSettings = "tnum"),
                    color = if (index == value) colors.contentPrimary else colors.contentSecondary,
                    maxLines = 1)
            }
        }
    }
}
