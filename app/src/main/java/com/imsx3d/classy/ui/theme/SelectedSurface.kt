package com.imsx3d.classy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.nevoit.glasense.theme.GlasenseTheme

@Immutable
data class SelectedSurfaceColors(
    val container: Color,
    val content: Color,
    val inner: Color,
    val isDark: Boolean
) {
    companion object {
        fun innerIsTransparent(inner: Color, container: Color): Boolean = inner == container
    }
}

@Composable
fun selectedSurfaceColors(carrier: Color = MaterialTheme.colorScheme.surface): SelectedSurfaceColors {
    val dark = GlasenseTheme.darkTheme
    val container = raisedSelectionSurface(carrier.compositeOver(MaterialTheme.colorScheme.surface), dark)
    val scene = com.imsx3d.classy.ui.classy.LocalSceneAccent.current
        ?: com.imsx3d.classy.ui.classy.rememberSceneAccent()
    val content = scene.color(com.imsx3d.classy.ui.classy.AccentRole.Selection,
        listOf(container), name="selection.shared").color
    return SelectedSurfaceColors(container,content,container,dark)
}
@Composable
fun primaryFilledButtonColors(): androidx.compose.material3.ButtonColors {
    val action = primaryActionColors()
    return androidx.compose.material3.ButtonDefaults.buttonColors(
        containerColor = action.container,
        contentColor = action.content
    )
}
