package com.imsx3d.classy.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

internal fun lightMarkerOverlay(alpha: Float = 0f): Color = Color.Black.copy(alpha=alpha.coerceIn(0f,.08f))
internal fun lightMarkerSurface(carrier: Color, alpha: Float = 0f): Color = lightMarkerOverlay(alpha).compositeOver(carrier)
