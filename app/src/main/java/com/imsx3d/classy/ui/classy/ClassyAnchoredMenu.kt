package com.imsx3d.classy.ui.classy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBoxScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette

private object AnchoredMenuTokens {
    val shape = ClassyShapes.md
    val tonal = 0.dp
    val shadow = 2.dp

    val surface @Composable get() =
        LocalDefaultUiPalette.current?.surfaces?.floating ?: MaterialTheme.colorScheme.surfaceContainer
    val border @Composable get() = LocalDefaultUiPalette.current?.let { BorderStroke(.5.dp, it.divider) }
}

@Composable
internal fun ClassyAnchoredMenu(expanded: Boolean, onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier, offset: DpOffset = DpOffset.Zero, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest,
        modifier = modifier.widthIn(min = 200.dp, max = 320.dp), offset = offset,
        shape = AnchoredMenuTokens.shape,
        containerColor = AnchoredMenuTokens.surface,
        tonalElevation = AnchoredMenuTokens.tonal, shadowElevation = AnchoredMenuTokens.shadow,
        border = AnchoredMenuTokens.border, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExposedDropdownMenuBoxScope.ClassyExposedAnchoredMenu(expanded: Boolean, onDismissRequest: () -> Unit,
    shape: Shape, containerColor: Color,
    content: @Composable ColumnScope.() -> Unit) {
    ExposedDropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest,
        shape = shape,
        containerColor = containerColor,
        tonalElevation = AnchoredMenuTokens.tonal, shadowElevation = AnchoredMenuTokens.shadow,
        content = content)
}

@Composable
internal fun ClassyMenuAction(label: String, onClick: () -> Unit, icon: ImageVector? = null,
    enabled: Boolean = true, destructive: Boolean = false, contentColor: Color = Color.Unspecified) {
    val colors = MaterialTheme.colorScheme
    val ink = if (destructive) colors.error else if (contentColor != Color.Unspecified) contentColor else colors.onSurface
    val iconInk = if (destructive) colors.error else colors.onSurfaceVariant
    DropdownMenuItem(text = { Text(label, style = MaterialTheme.typography.bodyLarge) }, onClick = onClick,
        leadingIcon = icon?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(20.dp)) } },
        enabled = enabled, colors = MenuDefaults.itemColors(textColor = ink, leadingIconColor = iconInk))
}

@Composable
internal fun ClassyMenuGroupDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), thickness = Dp.Hairline,
        color = LocalDefaultUiPalette.current?.divider ?: MaterialTheme.colorScheme.outlineVariant)
}
