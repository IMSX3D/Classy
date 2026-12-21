package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.theme.AdaptiveContentPolicy
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdaptiveTimeRangeFields(
    start: String,
    end: String,
    startLabel: String,
    endLabel: String,
    onStartChange: (String) -> Unit,
    onEndChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    previousEnd: String? = null,
    valueStyle: androidx.compose.ui.text.TextStyle = androidx.compose.material3.LocalTextStyle.current,
) {
    val suggestedStart = if (start.isBlank() && !previousEnd.isNullOrBlank()) {
        runCatching { LocalTime.parse(previousEnd) }.getOrNull()?.let {
            it.plusMinutes(10).takeIf { next -> next > it && next < LocalTime.of(23, 59) } ?: it
        }
    } else null
    val suggestedEnd = if (end.isBlank()) {
        (suggestedStart ?: runCatching { LocalTime.parse(start) }.getOrNull())?.let {
            it.plusMinutes(45).takeIf { next -> next > it } ?: LocalTime.of(23, 59)
        }
    } else null
    AdaptiveEditorFields(modifier, minimumFieldWidth = 136.dp) {
        TimePickerField(start, onStartChange, startLabel, Modifier.weight(1f), valueStyle = valueStyle, inlineRow = true, emptyTime = suggestedStart)
        TimePickerField(end, onEndChange, endLabel, Modifier.weight(1f), valueStyle = valueStyle, inlineRow = true, emptyTime = suggestedEnd)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdaptiveEditorFields(
    modifier: Modifier = Modifier,
    minimumFieldWidth: androidx.compose.ui.unit.Dp = 168.dp,
    content: @Composable FlowRowScope.() -> Unit
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = if (AdaptiveContentPolicy.showTimeFieldsSideBySide(
                maxWidth.value, LocalDensity.current.fontScale, minimumFieldWidth.value)) 2 else 1
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = columns,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}
