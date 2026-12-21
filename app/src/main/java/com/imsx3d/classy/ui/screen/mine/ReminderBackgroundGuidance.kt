package com.imsx3d.classy.ui.screen.mine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.widget.notification.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal fun openReminderAppSettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VivoReminderBackgroundNotice(manufacturer: String = Build.MANUFACTURER, brand: String = Build.BRAND) {
    val context = LocalContext.current
    if (!ReminderDeliveryPolicy.isVivo(manufacturer, brand)) return
    var configured by remember { mutableStateOf(ReminderDeliveryLog.vivoConfigured(context)) }
    DisposableEffect(context) {
        val prefs = context.getSharedPreferences("reminder_delivery_log", Context.MODE_PRIVATE)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            configured = ReminderDeliveryLog.vivoConfigured(context)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    if (!configured) Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ClassyText(stringResource(R.string.reminder_background_notice_title), style = ClassyType.headline,
            color = ClassyTheme.colors.accent)
        ClassyText(stringResource(R.string.reminder_background_vivo), style = ClassyType.body)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClassyButton(stringResource(R.string.reminder_go_settings), { openReminderAppSettings(context) })
            ClassyButton(stringResource(R.string.reminder_already_configured), {
                ReminderDeliveryLog.confirmVivoConfigured(context)
            }, style = ClassyButtonStyle.Text)
        }
    }
}

@Composable
internal fun ReminderSetupDialog(state: ClassyOverlayState<String>) {
    val context = LocalContext.current
    ClassyDialog(state, stringResource(R.string.reminder_background_notice_title),
        confirmLabel = stringResource(R.string.reminder_go_settings),
        onConfirm = { openReminderAppSettings(context) },
        body = stringResource(R.string.reminder_background_vivo),
        cancelLabel = stringResource(R.string.reminder_understood))
}

@Composable
internal fun ReminderDeliveryPromptHost() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val state = rememberClassyOverlayState()
    DisposableEffect(context, lifecycle) {
        fun refresh() { scope.launch {
            if (!state.isOpen) {
                val receipt = withContext(Dispatchers.IO) { ReminderDeliveryLog.claimMissed(context) }
                if (receipt != null) state.open("${receipt.kind.name}|${receipt.dueMs}")
            }
        } }
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) refresh()
        val prefs = context.getSharedPreferences("sleepy_prefs", Context.MODE_PRIVATE)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key in setOf(com.imsx3d.classy.util.AppPrefs.KEY_REMINDER,
                com.imsx3d.classy.util.AppPrefs.KEY_DAILY_ENABLED, com.imsx3d.classy.util.AppPrefs.KEY_TODAY_REMINDER_ENABLED,
                com.imsx3d.classy.util.AppPrefs.KEY_TOMORROW_REMINDER_ENABLED, com.imsx3d.classy.util.AppPrefs.KEY_BEFORE_CLASS_ENABLED))
                ReminderDeliveryLog.observeGates(context)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { lifecycle.removeObserver(observer); prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val parts = state.draft.split('|')
    val kind = parts.firstOrNull()?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() }
    val due = parts.getOrNull(1)?.toLongOrNull()
    val description = if (kind != null && due != null) {
        val date = Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault())
        val label = stringResource(when (kind) {
            ReminderKind.BeforeClass -> R.string.reminder_missed_before_class
            ReminderKind.Today -> R.string.reminder_missed_daily
            ReminderKind.Tomorrow -> R.string.reminder_missed_tomorrow
        })
        val day = if (date.toLocalDate() == LocalDate.now()) stringResource(R.string.reminder_missed_today)
            else date.format(DateTimeFormatter.ofPattern("M/d"))
        stringResource(R.string.reminder_missed_description, day, date.format(DateTimeFormatter.ofPattern("HH:mm")), label)
    } else ""
    ClassyDialog(state, stringResource(R.string.reminder_missed_title),
        confirmLabel = stringResource(R.string.reminder_go_settings),
        onConfirm = { openReminderAppSettings(context) },
        body = description + "\n" + stringResource(if (ReminderDeliveryPolicy.isVivo(Build.MANUFACTURER, Build.BRAND))
            R.string.reminder_missed_vivo_help else R.string.reminder_missed_generic_help),
        cancelLabel = stringResource(R.string.reminder_understood))
}
