package com.imsx3d.classy.ui.classy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.theme.ClassyLayout
import com.imsx3d.classy.ui.theme.DefaultUiPalette
import com.imsx3d.classy.ui.theme.LocalDefaultUiPalette
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.nevoit.glasense.theme.GlasenseTheme

private val LightHeaderPalette by lazy { DefaultUiPalette.create(dark = false) }
private val DarkHeaderPalette by lazy { DefaultUiPalette.create(dark = true) }

@Composable
internal fun NavigationControlButton(
    icon: ImageVector,
    label: String,
    diameter: Dp,
    iconSize: Dp,
    fill: Color,
    outline: Color?,
    ink: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    surfaceModifier: Modifier = Modifier,
    enabled: Boolean = true,
    outlineWidth: Dp = .75.dp,
) {
    val target = maxOf(ClassyLayout.minimumTouchTarget, diameter)
    val shape = ClassyShapes.capsule
    Box(modifier.size(target).then(if (enabled) Modifier.noRippleClickable(
        feedbackShape = shape, feedbackHeight = diameter, feedbackWidth = diameter,
        feedbackTop = (target - diameter) / 2, onClick = onClick,
    ) else Modifier).semantics {
        role = Role.Button
        contentDescription = label
        if (!enabled) disabled()
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(diameter).background(fill, shape)
            .then(if (outline != null) Modifier.border(outlineWidth, outline, shape) else Modifier)
            .then(surfaceModifier),
            contentAlignment = Alignment.Center) {
            ClassyIcon(icon, tint = if (enabled) ink else ink.copy(alpha = .38f), size = iconSize)
        }
    }
}

@Composable
internal fun ClassyHeaderIconButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    surface: Color? = null,
    surfaceModifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalDefaultUiPalette.current ?: if (GlasenseTheme.darkTheme) DarkHeaderPalette else LightHeaderPalette
    NavigationControlButton(
        icon = icon,
        label = label,
        diameter = 40.dp,
        iconSize = iconSize,
        fill = surface ?: if (active) palette.navigationControlActive else palette.navigationControlSurface,
        outline = palette.navigationControlOutline,
        ink = palette.text,
        modifier = modifier,
        surfaceModifier = surfaceModifier,
        enabled = enabled,
        outlineWidth = .5.dp,
        onClick = onClick,
    )
}
