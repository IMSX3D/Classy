package com.imsx3d.classy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.SelectionStyle
import com.imsx3d.classy.ui.theme.noRippleClickable

@Composable
internal fun CompactScheduleChoice(
    label: String,
    active: Boolean,
    role: Role,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
) {
    val inset = SelectionStyle.Inset
    val shape = SelectionStyle.Shape
    val colors = ClassyTheme.colors
    Box(
        modifier.heightIn(min = ClassyLayout.minimumTouchTarget)
            .then(if (enabled) Modifier.noRippleClickable(feedbackShape = shape, feedbackInset = inset, onClick = onClick)
                else Modifier)
            .semantics(mergeDescendants = true) {
                this.role = role
                if (role == Role.Checkbox) toggleableState = ToggleableState(active) else selected = active
                if (description != null) contentDescription = description
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (active) Box(Modifier.matchParentSize().padding(inset).background(colors.fill, shape))
        Text(label, color = if (enabled) colors.contentPrimary else colors.contentSecondary,
            style = MaterialTheme.typography.labelLarge)
    }
}
