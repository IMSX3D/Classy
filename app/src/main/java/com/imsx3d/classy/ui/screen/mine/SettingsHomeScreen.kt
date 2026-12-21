package com.imsx3d.classy.ui.screen.mine

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.SettingsFamilyScaffold
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette

@Composable
fun SettingsHomeScreen(
    onBack: () -> Unit,
    onOpenScheduleDisplay: () -> Unit,
    onOpenGeneral: () -> Unit,
) {
    SettingsFamilyScaffold(
        title = stringResource(R.string.settings_home_title),
        onBack = onBack,
    ) { defaultUi ->
        item {
            SettingsGroupCard {
                SettingsTopic(R.string.schedule_display_title, onOpenScheduleDisplay, defaultUi)
                SettingsRowDivider()
                SettingsTopic(R.string.mine_general, onOpenGeneral, defaultUi)
            }
        }
    }
}

@Composable
private fun SettingsTopic(title: Int, onClick: () -> Unit, defaultUi: Boolean) {
    SettingsGroupRow(
        title = stringResource(title),
        onClick = onClick,
        modifier = Modifier.semantics { role = Role.Button },
        trailing = {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = if (defaultUi) LocalDefaultUiPalette.current?.secondaryText ?: LocalContentColor.current
                    else LocalContentColor.current,
            )
        },
    )
}
