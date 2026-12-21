package com.imsx3d.classy.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.imsx3d.classy.R
import com.imsx3d.classy.util.AppFontSize
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.NavigationPosition
import com.imsx3d.classy.util.PreferenceGroup

@Composable
internal fun AppearanceAdvanced() {
    val context = LocalContext.current
    val font = AppPrefs.getAppFontSize(context)
    val navigationPosition = AppPrefs.getNavigationPosition(context)
    var expanded by rememberSaveable { mutableStateOf(false) }
    var openChoice by remember { mutableStateOf<AdvancedChoice?>(null) }
    fun setChoice(choice: AdvancedChoice, open: Boolean) {
        if (open) openChoice = choice
        else if (openChoice == choice) openChoice = null
    }
    SettingsGroupCard {
        SettingsGroupFold(
            title = stringResource(R.string.settings_advanced),
            expanded = expanded,
            onToggle = {
                expanded = !expanded
                if (!expanded) openChoice = null
            },
        ) {
            SettingsChoiceRow(
                title = stringResource(R.string.settings_navigation_position),
                options = listOf(stringResource(R.string.settings_navigation_left), stringResource(R.string.settings_navigation_right)),
                selectedKey = navigationPosition.ordinal,
                onSelect = { if (it != navigationPosition.ordinal) AppPrefs.setNavigationPosition(context, NavigationPosition.entries[it]) },
                subtitle = stringResource(R.string.settings_navigation_position_hint),
                expanded = openChoice == AdvancedChoice.NavigationPosition,
                onExpandedChange = { setChoice(AdvancedChoice.NavigationPosition, it) },
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = stringResource(R.string.settings_navigation_show_add),
                subtitle = stringResource(R.string.settings_navigation_show_add_hint),
                checked = AppPrefs.isShowNavigationAddButton(context),
                onCheckedChange = { AppPrefs.setShowNavigationAddButton(context, it) },
            )
            SettingsRowDivider()
            val fontMode = if (font.custom) 1 else 0
            SettingsChoiceRow(
                title = stringResource(R.string.settings_font_size),
                options = listOf(stringResource(R.string.theme_system), stringResource(R.string.settings_font_custom)),
                selectedKey = fontMode,
                onSelect = { if (it != fontMode) AppPrefs.setAppFontSize(context, font.copy(custom = it == 1)) },
                expanded = openChoice == AdvancedChoice.FontMode,
                onExpandedChange = { setChoice(AdvancedChoice.FontMode, it) },
            )
            if (font.custom) SettingsSliderRow(
                stringResource(R.string.settings_font_size),
                "%.2f×".format(font.scale), font.scale,
                { AppPrefs.setAppFontSize(context, font.copy(scale = it)) }, .8f..1.4f,
            )
            if (font != AppFontSize()) SettingsResetRow {
                SettingsResetFeedback.preferences(context, PreferenceGroup.FontSize) {
                    AppPrefs.resetGroup(context, PreferenceGroup.FontSize)
                }
            }
        }
    }
}

private enum class AdvancedChoice { NavigationPosition, FontMode }
