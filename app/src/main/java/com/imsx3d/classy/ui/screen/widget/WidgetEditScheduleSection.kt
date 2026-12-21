package com.imsx3d.classy.ui.screen.widget

import androidx.compose.foundation.selection.selectableGroup
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.theme.noRippleClickable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette

object WidgetEditScheduleSection : WidgetEditSection {
    override val titleRes: Int = R.string.widget_edit_section_schedule

    @Composable
    override fun Content(scope: WidgetEditScope) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.padding(top = 8.dp))
            SettingsGroupCard {
                Column(modifier = Modifier.selectableGroup()) {
                    TableRow(
                        tableName = stringResource(R.string.widget_edit_default_label),
                        selected = scope.currentBinding == null,
                        onClick = { scope.onSelectTable(null) }
                    )
                    scope.availableTables.forEach { table ->
                        if (LocalDefaultUiPalette.current != null) SettingsRowDivider()
                        TableRow(
                            tableName = table.name,
                            selected = scope.currentBinding == table.id,
                            onClick = { scope.onSelectTable(table.id) }
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun TableRow(tableName: String, selected: Boolean, onClick: () -> Unit) {
        val defaultUi = LocalDefaultUiPalette.current != null
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .noRippleClickable(onClick = onClick)
                .semantics { this.selected = selected; role = Role.RadioButton }
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = if (defaultUi) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tableName,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = LocalDefaultUiPalette.current?.text ?: MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            } else Spacer(Modifier.width(32.dp).height(24.dp))
        }
    }
}
