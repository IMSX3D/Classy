package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun ClassyFormRow(label: String, value: String, modifier: Modifier = Modifier,
    supporting: String? = null, error: String? = null, enabled: Boolean = true, onClick: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().then(if (onClick != null && enabled) Modifier.noRippleClickable(onClick) else Modifier)
        .padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val labelStyle = ClassyType.callout
            val valueStyle = ClassyType.body
            val icon = 24.dp
            val gap = 12.dp
            val textWidth = maxWidth - if (onClick == null) gap else icon + gap * 2
            val measurer = rememberTextMeasurer()
            val sideBySide = with(LocalDensity.current) {
                measurer.measure(label, labelStyle, softWrap = false, maxLines = 1).size.width.toDp() <= textWidth / 3 &&
                    measurer.measure(value, valueStyle, softWrap = false, maxLines = 1).size.width.toDp() <= textWidth * 2 / 3
            }
            val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
            if (sideBySide) {
                Row(Modifier.heightIn(min = icon), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(gap)) {
                    Text(label, style = labelStyle, color = labelColor, modifier = Modifier.weight(1f).alignByBaseline())
                    Text(value, style = valueStyle, modifier = Modifier.weight(2f).alignByBaseline())
                    if (onClick != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = labelColor)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label, style = labelStyle, color = labelColor)
                    Row(Modifier.heightIn(min = icon), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(gap)) {
                        Text(value, style = valueStyle, modifier = Modifier.weight(1f))
                        if (onClick != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = labelColor)
                    }
                }
            }
        }
        supporting?.let { SupportingText(it) }
        error?.let { Text(it, style = ClassyType.callout, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
fun ClassyFormInput(label: String, value: String, onValueChange: (String) -> Unit,
    enabled: Boolean = true, error: String? = null) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = ClassyType.callout, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextField(value, onValueChange, enabled = enabled, singleLine = true, isError = error != null,
            modifier = Modifier.fillMaxWidth(), shape = SleepyTheme.fieldShape, colors = SleepyTheme.fieldColors())
        error?.let { Text(it, style = ClassyType.callout, color = MaterialTheme.colorScheme.error) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassyDateFormRow(label: String, value: String, onValueChange: (String) -> Unit,
    supporting: String? = null, enabled: Boolean = true, error: String? = null) {
    var open by rememberSaveable { mutableStateOf(false) }
    ClassyFormRow(label, value, supporting = supporting, enabled = enabled, error = error, onClick = { open = true })
    if (open) ClassyDateValueDialog(
        initialMillis = runCatching { LocalDate.parse(value).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull(),
        onDismiss = { open = false },
        onConfirm = { onValueChange(java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) })
}
