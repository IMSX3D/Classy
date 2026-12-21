package com.imsx3d.classy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.classy.glass.*

@Composable
fun MaterialSettingsPreview(material: ClassyMaterial, tint: Boolean, clarity: Float,
    frostedFinish: FrostedFinish = FrostedFinish.WhiteFog) {
    val glass = rememberClassyGlass(material, tint, clarity = clarity, reducedMotionOverride = true,
        frostedFinish = frostedFinish)
    androidx.compose.runtime.SideEffect {
        if (com.imsx3d.classy.diagnostics.GlassRenderDiagnostics.enabled)
            com.imsx3d.classy.diagnostics.GlassRenderDiagnostics.previewMaterial = glass.material.key
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
        .height(88.dp).clip(ClassyShapes.md).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        ClassyGlassContent(glass = glass, edgeHeight = 0.dp, modifier = Modifier.matchParentSize()) {
            Row(Modifier.fillMaxSize()) {
                listOf(Color(0xFF97B5D8), Color(0xFFCDABD9), Color(0xFFE1B698)).forEach { color ->
                    Box(Modifier.weight(1f).fillMaxHeight().background(color))
                }
            }
        }
        CompositionLocalProvider(LocalClassyGlass provides glass) {
            ClassyGlassCapsule(stringResource(R.string.background_preview), onClick = {}, expandable = false)
        }
    }
}
