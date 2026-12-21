package com.imsx3d.classy.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.theme.SurfaceLadder
import com.nevoit.glasense.theme.GlasenseTheme

private val LightInactive = SurfaceLadder.neutral(52.0)
private val LightActive = SurfaceLadder.neutral(21.0)
private val DarkInactive = SurfaceLadder.neutral(48.0)
private val DarkActive = SurfaceLadder.neutral(59.0)

@Composable
internal fun SettingsSwitchIndicator(checked: Boolean, enabled: Boolean, pressed: Boolean) {
    val dark = GlasenseTheme.darkTheme
    val position by animateFloatAsState(if (checked) 1f else 0f, sleepyIndicatorSpec(), label = "switch thumb")
    val stretch by animateFloatAsState(if (enabled && pressed) 1f else 0f, sleepyIndicatorSpec(), label = "switch press")
    val foregroundAlpha = if (enabled) 1f else .38f
    Canvas(Modifier.size(42.dp, 24.dp)) {
        val trackRadius = size.height / 2f
        val progress = position.coerceIn(0f, 1f)
        val direction = if (layoutDirection == LayoutDirection.Ltr) progress else 1f - progress
        val track = lerp(if (dark) DarkInactive else LightInactive, if (dark) DarkActive else LightActive, progress)
        val pressAmount = stretch.coerceIn(0f, 1f)
        val shadedTrack = lerp(track, Color.Black, .14f * pressAmount)
        drawRoundRect(shadedTrack.copy(alpha = foregroundAlpha), cornerRadius = CornerRadius(trackRadius))
        val thumbHeight = 18.dp.toPx()
        val thumbWidth = thumbHeight + 3.dp.toPx() * pressAmount
        val left = 3.dp.toPx() + (size.width - 6.dp.toPx() - thumbWidth) * direction
        drawRoundRect(
            color = Color.White.copy(alpha = foregroundAlpha),
            topLeft = Offset(left, (size.height - thumbHeight) / 2f),
            size = Size(thumbWidth, thumbHeight),
            cornerRadius = CornerRadius(thumbHeight / 2f),
        )
    }
}
