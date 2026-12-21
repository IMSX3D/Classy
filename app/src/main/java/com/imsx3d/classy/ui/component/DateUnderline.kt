package com.imsx3d.classy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.ClassyShapes

@Composable
internal fun DateUnderline(ink: Color, modifier: Modifier = Modifier, edgeInk: Color? = null) {
    Box(modifier.width(16.dp).height(2.dp).background(ink, ClassyShapes.capsule)
        .then(if (edgeInk != null && edgeInk.alpha > 0f) Modifier.border(.5.dp, edgeInk, ClassyShapes.capsule) else Modifier))
}
