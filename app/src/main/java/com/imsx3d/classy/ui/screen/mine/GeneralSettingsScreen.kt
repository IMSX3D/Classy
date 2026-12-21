package com.imsx3d.classy.ui.screen.mine

import com.imsx3d.classy.ui.component.preferenceReset
import com.imsx3d.classy.ui.component.ResetResult
import com.imsx3d.classy.ui.component.SettingsResetFeedback
import android.app.Activity
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.SectionHeader
import com.imsx3d.classy.ui.component.SettingsChoiceRow
import com.imsx3d.classy.ui.component.SettingsFamilyScaffold
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupFold
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsResetRow
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.component.SettingsSwitchRow
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.PreferenceGroup
import com.imsx3d.classy.util.SupportedLanguages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneralSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val title = stringResource(R.string.mine_general)
    val languageTitle = stringResource(R.string.settings_language)
    var resetVersion by remember { mutableIntStateOf(0) }
    var language by remember(resetVersion) { mutableStateOf(AppPrefs.getLanguage(context)) }
    var hapticsEnabled by remember(resetVersion) { mutableStateOf(AppPrefs.isHapticsEnabled(context)) }
    var highRefresh by remember(resetVersion) { mutableStateOf(AppPrefs.isHighRefresh(context)) }

    val languages = listOf(
        "zh-CN" to "简体中文",
        "en" to "English"
    )

    var languageExpanded by rememberSaveable { mutableStateOf(false) }
    var languageMenuExpanded by rememberSaveable { mutableStateOf(false) }
    val widgetScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

    fun selectLanguage(code: String) {
        languageExpanded = false
        languageMenuExpanded = false
        if (language == code) return
        language = code
        AppPrefs.setLanguage(context, code)
        val applicationContext = context.applicationContext
        widgetScope.launch { com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(applicationContext) }
        (context as? Activity)?.recreate()
    }

    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    fun performReset() {
        val outcome = preferenceReset(context, null) { AppPrefs.resetSettings(context) }
        check(outcome != ResetResult.Failed)
        runCatching { com.imsx3d.classy.SleepyApp.get().notificationScheduler.scheduleAll() }
        runCatching { com.imsx3d.classy.util.UpdateNotifier.clearCache() }
        widgetScope.launch { com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(context) }
        SettingsResetFeedback.show(context, outcome)
    }

    SettingsFamilyScaffold(
        title = title,
        onBack = onBack,
    ) { defaultUi ->
        item {
            SettingsGroupCard {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_haptics),
                    checked = hapticsEnabled,
                    onCheckedChange = { enabled ->
                        hapticsEnabled = enabled
                        AppPrefs.setHapticsEnabled(context, enabled)
                    }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_high_refresh),
                    subtitle = stringResource(R.string.settings_high_refresh_hint),
                    checked = highRefresh,
                    onCheckedChange = { on ->
                        highRefresh = on
                        AppPrefs.setHighRefresh(context, on)
                        val activity = context as? Activity
                        if (activity == null) {
                            Log.w("GeneralSettings", "high refresh toggle: context is not Activity, apply skipped")
                            return@SettingsSwitchRow
                        }
                        com.imsx3d.classy.util.HighRefreshRate.apply(activity, on)
                    }
                )
                if (!hapticsEnabled || !highRefresh) {
                    SettingsResetRow(
                        secondary = defaultUi,
                        actionLabel = stringResource(R.string.settings_reset_feedback_refresh),
                    ) {
                        if (!SettingsResetFeedback.preferences(context, PreferenceGroup.General) {
                            AppPrefs.resetGroup(context, PreferenceGroup.General)
                        }) return@SettingsResetRow
                        resetVersion++
                        (context as? Activity)?.let { com.imsx3d.classy.util.HighRefreshRate.apply(it, AppPrefs.isHighRefresh(context)) }
                    }
                }
            }
        }
        if (!defaultUi) item {
            SectionHeader(title = languageTitle, topSpacing = 12.dp)
        }

        item {
            SettingsGroupCard {
                if (defaultUi) {
                    SettingsChoiceRow(
                        title = languageTitle,
                        options = languages.map { it.second },
                        selectedKey = languages.indexOfFirst { it.first == language },
                        expanded = languageMenuExpanded,
                        onExpandedChange = { languageMenuExpanded = it },
                        onSelect = { index -> selectLanguage(languages[index].first) },
                    )
                } else {
                    val colors = MaterialTheme.colorScheme
                    val currentLabel = languages.firstOrNull { it.first == language }?.second ?: language
                    SettingsGroupFold(
                        title = currentLabel,
                        expanded = languageExpanded,
                        onToggle = { languageExpanded = !languageExpanded }
                    ) {
                        Column(Modifier.selectableGroup()) {
                            languages.forEach { (code, label) ->
                                val selected = language == code
                                Row(
                                    modifier = Modifier.fillMaxWidth().selectable(
                                        selected = selected,
                                        enabled = languageExpanded,
                                        role = Role.RadioButton,
                                        onClick = { if (languageExpanded) selectLanguage(code) },
                                    ).heightIn(min = ClassyLayout.minimumTouchTarget).padding(vertical = 10.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = if (selected) colors.primary else colors.onSurface)
                                    if (selected) Icon(Icons.Outlined.Check, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                                }
                                if (code != languages.last().first) SettingsRowDivider()
                            }
                        }
                    }
                }
                if (language != SupportedLanguages.normalize(null)) {
                    SettingsResetRow(
                        secondary = defaultUi,
                        actionLabel = stringResource(R.string.settings_reset_language),
                    ) {
                        if (!SettingsResetFeedback.preferences(context, PreferenceGroup.Language) {
                            AppPrefs.resetGroup(context, PreferenceGroup.Language)
                        }) return@SettingsResetRow
                        widgetScope.launch { com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(context) }
                        (context as? Activity)?.recreate()
                    }
                }
            }
        }

        if (!defaultUi) item {
            SectionHeader(
                title = stringResource(R.string.settings_reset_group),
                topSpacing = 12.dp
            )
        }
        item {
            SettingsGroupCard {
                SettingsGroupRow(
                    title = stringResource(R.string.settings_reset_all),
                    subtitle = stringResource(R.string.settings_reset_all_sub),
                    onClick = { showResetDialog = true },
                    titleColor = MaterialTheme.colorScheme.error
                )
            }
        }

    }

    if (showResetDialog) {
        val dialog = com.imsx3d.classy.ui.classy.rememberClassyOverlayState(initiallyOpen = true)
        var reset by rememberSaveable { mutableStateOf(false) }
        com.imsx3d.classy.ui.classy.ClassyDialog(dialog,
            title = stringResource(R.string.settings_reset_confirm_title),
            body = stringResource(R.string.settings_reset_confirm_body), destructive = true,
            failureMessage = stringResource(R.string.reset_action_failed),
            confirmLabel = stringResource(R.string.settings_reset_confirm_ok),
            onConfirm = { performReset(); reset = true }, onClosed = {
                showResetDialog = false
                if (reset) (context as? Activity)?.recreate()
            })
    }
}
