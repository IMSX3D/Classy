package com.imsx3d.classy.ui.screen.mine

import com.imsx3d.classy.ui.component.SettingsResetFeedback
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsNoteRow
import com.imsx3d.classy.ui.component.SettingsResetRow
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.component.SettingsFamilyScaffold
import com.imsx3d.classy.ui.component.SettingsSwitchRow
import com.imsx3d.classy.ui.theme.SleepyTheme
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.ScheduleMoment
import com.imsx3d.classy.widget.notification.BeforeClassNotificationPolicy
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.TimeTableUtils
import com.imsx3d.classy.widget.WidgetTableResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private enum class DailyReminderTimeTarget { Today, Tomorrow }

private data class ReminderSchedulePreview(
    val today: ReminderDayPreview,
    val tomorrow: ReminderDayPreview,
    val nextClass: ReminderCoursePreview?
)

private data class ReminderDayPreview(
    val date: LocalDate,
    val courses: List<CourseEntity>,
    val firstCourse: ReminderCoursePreview?
)

private data class ReminderCoursePreview(
    val date: LocalDate,
    val course: CourseEntity,
    val startTime: String
)

private suspend fun loadReminderSchedulePreview(): ReminderSchedulePreview? = withContext(Dispatchers.IO) {
    val table = runCatching { WidgetTableResolver.resolveCurrentTable() }.getOrNull() ?: return@withContext null
    val allCourses = runCatching {
        SleepyApp.get().repository.getCourses(table.id)
    }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return@withContext null
    val timeJson = table.timeJson
    val today = LocalDate.now()

    fun coursesOn(date: LocalDate): List<CourseEntity> {
        if (DateUtils.semesterStatus(table.startDate, table.maxWeek, date) != DateUtils.SemesterStatus.IN_RANGE) {
            return emptyList()
        }
        val week = DateUtils.currentWeek(table.startDate, date)
        return allCourses
            .filter { it.day == DateUtils.todayDayOfWeek(date) && it.inWeek(week) }
            .sortedWith(compareBy<CourseEntity> { courseStartTime(it, timeJson) ?: LocalTime.MAX }.thenBy { it.startNode })
    }

    fun dayPreview(date: LocalDate): ReminderDayPreview {
        val courses = coursesOn(date)
        val first = courses.firstOrNull()?.let { course ->
            ReminderCoursePreview(
                date = date,
                course = course,
                startTime = courseStartTime(course, timeJson)?.format(PREVIEW_TIME_FORMAT) ?: "--:--"
            )
        }
        return ReminderDayPreview(date = date, courses = courses, firstCourse = first)
    }

    var nextClass: ReminderCoursePreview? = null
    val searchDays = table.maxWeek.coerceAtLeast(1) * 7 + 7
    for (offset in 0..searchDays) {
        val date = today.plusDays(offset.toLong())
        val candidate = coursesOn(date)
            .mapNotNull { course ->
                val start = courseStartTime(course, timeJson) ?: return@mapNotNull null
                if (offset == 0 && !start.isAfter(LocalTime.now())) return@mapNotNull null
                ReminderCoursePreview(date, course, start.format(PREVIEW_TIME_FORMAT))
            }
            .minByOrNull { it.startTime }
        if (candidate != null) {
            nextClass = candidate
            break
        }
    }

    ReminderSchedulePreview(
        today = dayPreview(today),
        tomorrow = dayPreview(today.plusDays(1)),
        nextClass = nextClass
    )
}

private fun courseStartTime(course: CourseEntity, timeJson: String): LocalTime? =
    ScheduleMoment.lesson(course, timeJson)?.start

private val PREVIEW_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun buildDailyPreviewText(
    context: Context,
    day: ReminderDayPreview,
    dateLabelRes: Int
): String {
    val dateLabel = context.getString(
        dateLabelRes,
        DateUtils.shortDateSlash(day.date),
        DateUtils.localizedDay(day.date.dayOfWeek.value, context)
    )
    val first = day.firstCourse ?: return context.getString(
        R.string.reminder_daily_preview_dynamic_no_course,
        dateLabel
    )
    val courseName = first.course.courseName.ifBlank { context.getString(R.string.default_course_name) }
    return context.getString(R.string.reminder_preview_count, dateLabel, day.courses.size) + "\n" +
        com.imsx3d.classy.widget.notification.NotificationCopy.firstClass(courseName, first.startTime, first.course.room)

}

private fun buildBeforeClassPreviewText(
    context: Context,
    preview: ReminderSchedulePreview,
    minutes: Int,
    surface: BeforeClassNotificationPolicy.Surface
): String {
    val next = preview.nextClass ?: return context.getString(R.string.reminder_before_class_preview_dynamic_no_course)
    val dateLabel = context.getString(
        R.string.reminder_preview_date,
        DateUtils.shortDateSlash(next.date),
        DateUtils.localizedDay(next.date.dayOfWeek.value, context)
    )
    val courseName = next.course.courseName.ifBlank { context.getString(R.string.default_course_name) }
    return "$dateLabel\n$courseName\n" + com.imsx3d.classy.widget.notification.NotificationCopy.beforeClassPreview(
        context, minutes, next.startTime, next.course.room, surface)

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var resetVersion by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val setupDialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState()
    fun offerBackgroundSetup(manualEnable: Boolean) {
        if (!setupDialog.isOpen && com.imsx3d.classy.widget.notification.ReminderDeliveryLog.claimSetup(context, manualEnable))
            setupDialog.open()
    }
    LaunchedEffect(Unit) {
        if (AppPrefs.isReminderEnabled(context) && (AppPrefs.isDailyReminderEnabled(context) || BeforeClassNotificationPolicy.enabled(context)))
            offerBackgroundSetup(false)
    }
    ReminderSetupDialog(setupDialog)

    var masterEnabled by remember(resetVersion) { mutableStateOf(AppPrefs.isReminderEnabled(context)) }
    var dailyEnabled by remember(resetVersion) { mutableStateOf(AppPrefs.isDailyReminderEnabled(context)) }
    var todayEnabled by remember(resetVersion) { mutableStateOf(AppPrefs.isTodayReminderEnabled(context)) }
    var dailyTime by remember(resetVersion) { mutableStateOf(AppPrefs.getDailyReminderTime(context)) }
    var tomorrowEnabled by remember(resetVersion) { mutableStateOf(AppPrefs.isTomorrowReminderEnabled(context)) }
    var tomorrowTime by remember(resetVersion) { mutableStateOf(AppPrefs.getTomorrowReminderTime(context)) }
    var beforeClassEnabled by remember(resetVersion) { mutableStateOf(BeforeClassNotificationPolicy.enabled(context)) }
    var beforeClassMinutes by remember(resetVersion) { mutableStateOf(AppPrefs.getBeforeClassMinutes(context)) }
    var afterStartMinutes by remember(resetVersion) { mutableStateOf(AppPrefs.getAfterStartMinutes(context)) }
    var timePickerTarget by rememberSaveable { mutableStateOf<DailyReminderTimeTarget?>(null) }
    var minutesDialog by rememberSaveable { mutableStateOf(false) }
    var minutesInput by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(beforeClassMinutes.toString())) }
    var fluidEnabled by remember(resetVersion) { mutableStateOf(BeforeClassNotificationPolicy.liveEnabled(context)) }
    val showReset = remember(resetVersion, masterEnabled, dailyEnabled, todayEnabled, dailyTime,
        tomorrowEnabled, tomorrowTime, beforeClassEnabled, beforeClassMinutes, afterStartMinutes, fluidEnabled) {
        AppPrefs.hasNonDefaultReminderSettings(context)
    }
    var promotionAllowed by remember { mutableStateOf(BeforeClassNotificationPolicy.promotionAllowed(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                promotionAllowed = BeforeClassNotificationPolicy.promotionAllowed(context)
                com.imsx3d.classy.diagnostics.DiagnosticReminderGates.observe(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var schedulePreview by remember { mutableStateOf<ReminderSchedulePreview?>(null) }

    LaunchedEffect(Unit) {
        schedulePreview = loadReminderSchedulePreview()
    }

    val todayPreviewText = schedulePreview?.let {
        buildDailyPreviewText(context, it.today, R.string.reminder_preview_today_date)
    } ?: stringResource(R.string.reminder_daily_preview)
    val tomorrowPreviewText = schedulePreview?.let {
        buildDailyPreviewText(context, it.tomorrow, R.string.reminder_preview_tomorrow_date)
    } ?: stringResource(R.string.reminder_tomorrow_preview)
    val previewSurface = BeforeClassNotificationPolicy.select(Build.VERSION.SDK_INT, fluidEnabled, promotionAllowed)
    val beforeClassPreviewText = schedulePreview?.let {
        buildBeforeClassPreviewText(context, it, beforeClassMinutes, previewSurface)
    } ?: stringResource(R.string.notification_before_class_preview,
        com.imsx3d.classy.widget.notification.NotificationCopy.beforeClassPreview(
            context, beforeClassMinutes, "10:00", "A101", previewSurface))

    fun setMinutesInput(text: String) {
        val digits = text.filter { it.isDigit() }.take(3)
        minutesInput = TextFieldValue(digits, selection = TextRange(digits.length))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        com.imsx3d.classy.diagnostics.DiagnosticReminderGates.observe(context)
        if (granted) {
            masterEnabled = true
            AppPrefs.setReminderEnabled(context, true)
            offerBackgroundSetup(true)
            SleepyApp.get().notificationScheduler.scheduleAll()
        } else {
            masterEnabled = false
            AppPrefs.setReminderEnabled(context, false)
        }
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            masterEnabled = true
            AppPrefs.setReminderEnabled(context, true)
            offerBackgroundSetup(true)
            SleepyApp.get().notificationScheduler.scheduleAll()
        }
    }

    fun onMasterToggle(on: Boolean) {
        if (on) {
            val alreadyGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true

            if (alreadyGranted) {
                masterEnabled = true
                AppPrefs.setReminderEnabled(context, true)
            offerBackgroundSetup(true)
                SleepyApp.get().notificationScheduler.scheduleAll()
            } else {
                requestNotificationPermission()
            }
        } else {
            masterEnabled = false
            AppPrefs.setReminderEnabled(context, false)
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                SleepyApp.get().notificationScheduler.cancelAll()
            }
        }
    }

    LaunchedEffect(Unit) {
        if (masterEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission()
        }
    }

    fun resetReminders() {
        if (!SettingsResetFeedback.preferences(context, com.imsx3d.classy.util.PreferenceGroup.Reminders) {
            AppPrefs.resetGroup(context, com.imsx3d.classy.util.PreferenceGroup.Reminders)
        }) return
        resetVersion++
        timePickerTarget = null
        minutesDialog = false
        minutesInput = TextFieldValue(AppPrefs.getBeforeClassMinutes(context).toString())
        SleepyApp.get().notificationScheduler.scheduleAll()
    }

    SettingsFamilyScaffold(
        title = stringResource(R.string.reminder_title),
        onBack = onBack,
    ) { defaultUi ->
        if (!defaultUi) item(key = "reminder-delivery") { ReminderDeliveryStatus() }
        item {
            SettingsGroupCard {
                SettingsSwitchRow(
                    title = stringResource(R.string.reminder_master_title),
                    subtitle = if (defaultUi) null else stringResource(R.string.reminder_master_sub),
                    checked = masterEnabled,
                    onCheckedChange = { onMasterToggle(it) }
                )
            }
        }
        if (defaultUi) item(key = "reminder-delivery") { ReminderDeliveryStatus() }
        if (masterEnabled) {
            item {
                SettingsGroupCard {
                    SettingsSwitchRow(
                        title = stringResource(R.string.reminder_daily_title),
                        subtitle = stringResource(R.string.reminder_daily_sub),
                        checked = dailyEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !dailyEnabled) offerBackgroundSetup(true)
                            dailyEnabled = enabled
                            AppPrefs.setDailyReminderEnabled(context, enabled)
                            SleepyApp.get().notificationScheduler.scheduleAll()
                        }
                    )
                    if (dailyEnabled) {
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            title = stringResource(R.string.reminder_daily_today_toggle_title),
                            checked = todayEnabled,
                            onCheckedChange = { enabled ->
                                todayEnabled = enabled
                                AppPrefs.setTodayReminderEnabled(context, enabled)
                                SleepyApp.get().notificationScheduler.scheduleAll()
                            }
                        )
                        SettingsRowDivider()
                        SettingsTimeValueRow(
                            label = stringResource(R.string.reminder_daily_time_label),
                            time = dailyTime,
                            defaultUi = defaultUi,
                            onClick = { timePickerTarget = DailyReminderTimeTarget.Today }
                        )
                        SettingsNoteRow(todayPreviewText)
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            title = stringResource(R.string.reminder_tomorrow_toggle_title),
                            checked = tomorrowEnabled,
                            onCheckedChange = { enabled ->
                                tomorrowEnabled = enabled
                                AppPrefs.setTomorrowReminderEnabled(context, enabled)
                                SleepyApp.get().notificationScheduler.scheduleAll()
                            }
                        )
                        SettingsRowDivider()
                        SettingsTimeValueRow(
                            label = stringResource(R.string.reminder_tomorrow_time_label),
                            time = tomorrowTime,
                            defaultUi = defaultUi,
                            onClick = { timePickerTarget = DailyReminderTimeTarget.Tomorrow }
                        )
                        SettingsNoteRow(tomorrowPreviewText)
                    }
                }
            }

            item {
                SettingsGroupCard {
                    SettingsSwitchRow(
                        title = stringResource(R.string.reminder_before_class_title),
                        checked = beforeClassEnabled,
                        onCheckedChange = { on ->
                            if (on && !beforeClassEnabled) offerBackgroundSetup(true)
                            beforeClassEnabled = on
                            BeforeClassNotificationPolicy.setEnabled(context, on)
                            SleepyApp.get().notificationScheduler.scheduleAll()
                        }
                    )
                    if (beforeClassEnabled) {
                        SettingsRowDivider()
                        SettingsGroupRow(
                            title = stringResource(R.string.reminder_before_minutes_label),
                            onClick = {
                                val t = beforeClassMinutes.toString()
                                minutesInput = TextFieldValue(t, selection = TextRange(t.length))
                                minutesDialog = true
                            },
                            trailing = {
                                ReminderEditableValue(
                                    "${beforeClassMinutes} ${stringResource(R.string.reminder_before_minutes_unit)}",
                                    defaultUi,
                                )
                            }
                        )
                        SettingsNoteRow(beforeClassPreviewText)
                        SettingsRowDivider()
                        var retentionOpen by remember(resetVersion) { mutableStateOf(false) }
                        val unit = stringResource(R.string.reminder_before_minutes_unit)
                        val off = stringResource(R.string.reminder_after_start_off)
                        com.imsx3d.classy.ui.component.SettingsChoiceRow(
                            title = stringResource(R.string.reminder_after_start_title),
                            subtitle = stringResource(R.string.reminder_after_start_hint),
                            options = AppPrefs.afterStartOptions.map { if (it == 0) off else "$it $unit" },
                            selectedKey = AppPrefs.afterStartOptions.indexOf(afterStartMinutes),
                            expanded = retentionOpen,
                            onExpandedChange = { retentionOpen = it },
                            onSelect = { index ->
                                val minutes = AppPrefs.afterStartOptions[index]
                                if (minutes != afterStartMinutes) {
                                    AppPrefs.setAfterStartMinutes(context, minutes)
                                    afterStartMinutes = minutes
                                    SleepyApp.get().notificationScheduler.scheduleAll()
                                }
                            },
                        )
                        if (BeforeClassNotificationPolicy.showLiveCardSetting(Build.VERSION.SDK_INT)) {
                            SettingsRowDivider()
                            SettingsSwitchRow(
                                title = stringResource(R.string.notification_live_title),
                                subtitle = stringResource(R.string.notification_live_summary),
                                checked = fluidEnabled,
                                onCheckedChange = {
                                    fluidEnabled = it
                                    BeforeClassNotificationPolicy.setLiveEnabled(context, it)
                                    SleepyApp.get().notificationScheduler.scheduleAll()
                                }
                            )
                        }
                    }
                }
            }
        }
        if (showReset) item(key = "reminder-reset") {
            SettingsResetRow(secondary = true) { resetReminders() }
        }
    }

    timePickerTarget?.let { target ->
        val selected = if (target == DailyReminderTimeTarget.Today) dailyTime else tomorrowTime
        com.imsx3d.classy.ui.component.ClassyTimeValueDialog(
            initial = runCatching { LocalTime.parse(selected) }.getOrDefault(
                if (target == DailyReminderTimeTarget.Today) LocalTime.of(7, 0) else LocalTime.of(22, 0)),
            title = stringResource(R.string.reminder_pick_time),
            onDismiss = { timePickerTarget = null }, onConfirm = { time ->
                val value = time.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                when (target) {
                    DailyReminderTimeTarget.Today -> { dailyTime = value; AppPrefs.setDailyReminderTime(context, value) }
                    DailyReminderTimeTarget.Tomorrow -> { tomorrowTime = value; AppPrefs.setTomorrowReminderTime(context, value) }
                }
                SleepyApp.get().notificationScheduler.scheduleAll()
            })
    }

    if (minutesDialog) {
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(
            beforeClassMinutes.toString(), initiallyOpen = true)
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.reminder_before_minutes_label),
            confirmLabel = stringResource(R.string.action_confirm),
            confirmEnabled = dialog.draft.toIntOrNull() in 1..999,
            onClosed = { minutesDialog = false }, onConfirm = { draft ->
                val minutes = draft.toInt()
                check(minutes in 1..999)
                beforeClassMinutes = minutes
                setMinutesInput(minutes.toString())
                AppPrefs.setBeforeClassMinutes(context, minutes)
                SleepyApp.get().notificationScheduler.scheduleAll()
            }) {
            TextField(value = dialog.draft, onValueChange = { dialog.edit(it.filter(Char::isDigit).take(3)) },
                enabled = !dialog.busy, modifier = Modifier.fillMaxWidth(), shape = SleepyTheme.fieldShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                suffix = { Text(stringResource(R.string.reminder_before_minutes_unit)) }, colors = SleepyTheme.fieldColors())
        }
    }
}

@Composable
internal fun SettingsTimeValueRow(label: String, time: String, defaultUi: Boolean, onClick: () -> Unit) {
    SettingsGroupRow(title = label, onClick = onClick, trailing = { ReminderEditableValue(time, defaultUi) })
}

@Composable
private fun ReminderEditableValue(value: String, defaultUi: Boolean) {
    val colors = MaterialTheme.colorScheme
    if (defaultUi) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            Icon(Icons.Outlined.Edit, contentDescription = null,
                tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    } else Text(value, style = MaterialTheme.typography.bodyLarge, color = colors.primary)
}
