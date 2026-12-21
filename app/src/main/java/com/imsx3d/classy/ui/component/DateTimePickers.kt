package com.imsx3d.classy.ui.component

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.TextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyHeaderIconButton
import com.imsx3d.classy.ui.classy.ClassySpace
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.classy.ClassyU13Metrics
import com.imsx3d.classy.ui.classy.LocalClassyDialogCompactInput
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.imsx3d.classy.ui.theme.primaryFilledButtonColors
import com.imsx3d.classy.ui.component.GlasenseIconButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = SleepyTheme.fieldShape,
    isError: Boolean = false,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val fieldColors = SleepyTheme.fieldColors()

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextField(
            value = value,
            enabled = enabled,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            shape = shape,
            isError = isError,
            colors = fieldColors
        )
        GlasenseIconButton(
            icon = Icons.Outlined.CalendarMonth,
            enabled = enabled,
            contentDescription = stringResource(R.string.select_date),
            onClick = { showPicker = true },
            modifier = Modifier.padding(start = 4.dp),
            tint = colors.primary)
    }

    if (showPicker) ClassyDateValueDialog(
        initialMillis = PickerInitialValues.dateMillis(value),
        yearRange = PickerInitialValues.dateYears,
        onDismiss = { showPicker = false },
        onConfirm = { millis ->
            onValueChange(Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC)
                .toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE))
        })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = SleepyTheme.fieldShape,
    valueStyle: androidx.compose.ui.text.TextStyle = androidx.compose.material3.LocalTextStyle.current,
    inlineRow: Boolean = false,
    emptyTime: LocalTime? = null,
) {
    val colors = MaterialTheme.colorScheme
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val fieldColors = SleepyTheme.fieldColors(enabledProxy = true, inlineRow = inlineRow)

    val clickable = Modifier.noRippleClickable { showPicker = true }.semantics {
        text = androidx.compose.ui.text.AnnotatedString(value)
        contentDescription = label
        role = Role.Button
    }
    if (inlineRow) {
        Row(modifier.clip(shape).then(clickable).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clearAndSetSemantics { }) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = fieldColors.disabledLabelColor)
                Text(value.ifBlank { "--:--" }, style = valueStyle, color = fieldColors.disabledTextColor)
            }
            Icon(Icons.Outlined.AccessTime, contentDescription = null, tint = fieldColors.disabledLabelColor)
        }
    } else {
        Box(modifier = modifier.clip(shape)) {
            TextField(value = value, onValueChange = {}, label = { Text(label) }, textStyle = valueStyle,
                enabled = false, singleLine = true, modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
                shape = shape, colors = fieldColors)
            Box(Modifier.matchParentSize().then(clickable))
        }
    }

    if (showPicker) ClassyTimeValueDialog(
        initial = if (value.isBlank() && emptyTime != null) emptyTime else PickerInitialValues.time(value), onDismiss = { showPicker = false },
        onConfirm = { onValueChange(it.format(DateTimeFormatter.ofPattern("HH:mm"))) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClassyDateValueDialog(initialMillis: Long?, onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit, yearRange: IntRange = 1900..2100) {
    val state = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
    val picker = rememberDatePickerState(initialSelectedDateMillis = initialMillis,
        initialDisplayedMonthMillis = initialMillis, yearRange = yearRange)
    val window = LocalWindowInfo.current.containerDpSize
    val fontScale = LocalDensity.current.fontScale
    val usableHeight = window.height - WindowInsets.statusBars.asPaddingValues().calculateTopPadding() -
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val compactCalendar = window.width >= 354.dp && usableHeight < 570.dp + 48.dp * (fontScale - 1f).coerceAtLeast(0f)
    val calendarAllowed = compactCalendar || window.width - ClassyU13Metrics.dialogInset * 2 >= 306.dp
    val calendar = calendarAllowed && picker.displayMode == DisplayMode.Picker
    var choosingYear by rememberSaveable { mutableStateOf(false) }
    val modeToggle: (@Composable () -> Unit)? = if (calendarAllowed) ({
        val keyboard = LocalSoftwareKeyboardController.current
        val focus = LocalFocusManager.current
        ClassyHeaderIconButton(
            icon = if (calendar) Icons.Outlined.Keyboard else Icons.Outlined.CalendarMonth,
            label = stringResource(if (calendar) R.string.date_picker_show_input else R.string.date_picker_show_calendar),
            onClick = {
                choosingYear = false
                if (!calendar) {
                    keyboard?.hide()
                    focus.clearFocus()
                }
                picker.displayMode = if (calendar) DisplayMode.Input else DisplayMode.Picker
            })
    }) else null
    val yearAction: (@Composable (Modifier) -> Unit)? = if (calendar) ({ placement ->
        DateCalendarYearAction(choosingYear, placement) { choosingYear = !choosingYear }
    }) else null
    com.imsx3d.classy.ui.classy.ClassyDialog(state, title = stringResource(R.string.select_date),
        confirmLabel = stringResource(R.string.ok), confirmEnabled = picker.selectedDateMillis != null,
        contentEdgeToEdge = true, pinActions = true, compactForIme = true,
        titleAction = modeToggle, compactLayout = compactCalendar, pinTitleActionForIme = !calendar,
        titleContent = yearAction,
        onConfirm = { onConfirm(requireNotNull(picker.selectedDateMillis)) }, onClosed = onDismiss) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val scale = (maxWidth / 360.dp).coerceAtMost(1f)
            val compact = scale < .85f
            val inputState = remember(picker) {
                object : androidx.compose.material3.DatePickerState by picker {
                    override var displayMode: androidx.compose.material3.DisplayMode
                        get() = androidx.compose.material3.DisplayMode.Input
                        set(value) = Unit
                }
            }
            val selectedDate = picker.selectedDateMillis?.let {
                Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
            }
            val today = LocalDate.now()
            if (calendar) {
                ClassyDateCalendar(picker, selectedDate, today,
                    cellHeight = if (compactCalendar) 37.dp else 48.dp * scale,
                    choosingYear = choosingYear, onYearChosen = { choosingYear = false })
            } else DatePicker(if (calendarAllowed) picker else inputState, title = null, headline = null,
                showModeToggle = false,
                colors = DatePickerDefaults.colors(dateTextFieldColors = SleepyTheme.fieldColors()),
                modifier = if (compact || scale == 1f) Modifier else Modifier.layout { measurable, constraints ->
                    val width = (360.dp.roundToPx())
                    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width,
                        minHeight = 0, maxHeight = (constraints.maxHeight / scale).toInt()))
                    layout((placeable.width * scale).toInt(), (placeable.height * scale).toInt()) {
                        placeable.placeWithLayer(0, 0) {
                            scaleX = scale; scaleY = scale
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                        }
                    }
                })
        }
    }
}

@Composable
internal fun datePickerTodayLabel(today: LocalDate, selected: LocalDate?): String {
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) {
        DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMd"), locale)
    }
    return stringResource(if (today == selected) R.string.date_picker_selected_today else R.string.date_picker_today,
        today.format(dateFormat))
}

@Composable
internal fun ClassyTimeValueDialog(initial: LocalTime, onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit, title: String = stringResource(R.string.select_time)) {
    val state = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
    val hours = rememberLazyListState(initialFirstVisibleItemIndex = initial.hour)
    val minutes = rememberLazyListState(initialFirstVisibleItemIndex = initial.minute)
    val window = LocalWindowInfo.current.containerDpSize
    val density = LocalDensity.current
    val extraFontScale = (density.fontScale - 1f).coerceAtLeast(0f)
    val rowHeightPx = with(density) { (48.dp + 24.dp * extraFontScale).roundToPx() }
    val wheelFits = window.width >= 320.dp && window.height >= 520.dp + 96.dp * extraFontScale
    var manualRequested by rememberSaveable { mutableStateOf(false) }
    var hourDraft by rememberSaveable { mutableStateOf<String?>(null) }
    var minuteDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val manual = !wheelFits || manualRequested
    val wheelHour = hours.centeredTimeValue(23, rowHeightPx)
    val wheelMinute = minutes.centeredTimeValue(59, rowHeightPx)
    val hourText = hourDraft ?: wheelHour.timeWheelText()
    val minuteText = minuteDraft ?: wheelMinute.timeWheelText()
    val hour = if (manual) hourText.toIntOrNull()?.takeIf { it in 0..23 } else wheelHour
    val minute = if (manual) minuteText.toIntOrNull()?.takeIf { it in 0..59 } else wheelMinute
    val selected = if (hour != null && minute != null) LocalTime.of(hour, minute) else null
    val titleAction: @Composable () -> Unit = {
        val keyboard = LocalSoftwareKeyboardController.current
        val focus = LocalFocusManager.current
        if (wheelFits) ClassyHeaderIconButton(
            icon = if (manual) Icons.Outlined.UnfoldMore else Icons.Outlined.Keyboard,
            label = stringResource(if (manual) R.string.time_picker_show_wheel else R.string.time_picker_show_input),
            enabled = !manual || selected != null,
            onClick = {
                if (manual) {
                    val time = selected ?: return@ClassyHeaderIconButton
                    hours.requestScrollToItem(time.hour)
                    minutes.requestScrollToItem(time.minute)
                    hourDraft = null
                    minuteDraft = null
                    keyboard?.hide()
                    focus.clearFocus()
                } else {
                    hourDraft = hourText
                    minuteDraft = minuteText
                }
                manualRequested = !manual
            })
    }
    com.imsx3d.classy.ui.classy.ClassyDialog(state, title = title,
        confirmLabel = stringResource(R.string.ok),
        confirmEnabled = selected != null && (manual || (!hours.isScrollInProgress && !minutes.isScrollInProgress)),
        pinActions = true, compactForIme = true, titleAction = titleAction, pinTitleActionForIme = true,
        onConfirm = { onConfirm(requireNotNull(selected)) }, onClosed = onDismiss) {
        if (manual) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ClassySpace.groupGap),
                verticalAlignment = Alignment.Top) {
                val retainInput = Modifier.weight(1f).onFocusChanged { if (it.isFocused) manualRequested = true }
                ClassyTimeInputField(hourText, { hourDraft = it; manualRequested = true }, R.string.time_picker_hour,
                    R.string.time_picker_hour_range, hour == null, ImeAction.Next, retainInput)
                ClassyTimeInputField(minuteText, { minuteDraft = it; manualRequested = true }, R.string.time_picker_minute,
                    R.string.time_picker_minute_range, minute == null, ImeAction.Done, retainInput)
            }
        } else {
            ClassyTimeWheel(hours, minutes, with(density) { rowHeightPx.toDp() }, wheelHour, wheelMinute)
        }
    }
}

@Composable
private fun ClassyTimeInputField(value: String, onValueChange: (String) -> Unit, label: Int,
    rangeError: Int, invalid: Boolean, imeAction: ImeAction, modifier: Modifier = Modifier) {
    val showError = invalid && value.isNotEmpty()
    TextField(
        value = value,
        onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) onValueChange(it) },
        modifier = modifier,
        label = { Text(stringResource(label)) },
        singleLine = true,
        textStyle = ClassyType.body,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction),
        isError = showError,
        supportingText = if (showError) ({ Text(stringResource(rangeError)) }) else null,
        shape = SleepyTheme.fieldShape,
        colors = SleepyTheme.fieldColors(),
    )
}
