package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassyType
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.noRippleClickable

@Composable
fun SettingsResetRow(onReset: () -> Unit) = SettingsResetRow(secondary = false, onReset = onReset)

@Composable
fun SettingsResetRow(
    secondary: Boolean,
    groupTitle: String? = null,
    inline: Boolean = false,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onReset: () -> Unit,
) {
    val label = actionLabel ?: stringResource(R.string.settings_restore_group)
    val scopeLabel = if (actionLabel == null) {
        groupTitle?.let { stringResource(R.string.u16_restore_group_scope, it) }
    } else {
        null
    }
    if (!secondary) {
        SettingsRowDivider()
        SettingsGroupRow(title = label, onClick = onReset, modifier = modifier.semantics {
            if (scopeLabel != null) contentDescription = scopeLabel
        })
        return
    }
    Box(modifier.then(if (inline) Modifier.wrapContentWidth() else Modifier.fillMaxWidth()),
        contentAlignment = Alignment.CenterEnd) {
        Box(
            Modifier.heightIn(min = ClassyLayout.minimumTouchTarget)
                .semantics {
                    role = Role.Button
                    if (scopeLabel != null) contentDescription = scopeLabel
                }
                .noRippleClickable(ClassyShapes.sm, onClick = onReset)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, modifier = if (scopeLabel == null) Modifier else Modifier.clearAndSetSemantics { },
                style = ClassyType.callout, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
