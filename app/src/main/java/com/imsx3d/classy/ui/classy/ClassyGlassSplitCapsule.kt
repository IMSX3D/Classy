package com.imsx3d.classy.ui.classy

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass

@Composable
fun ClassyGlassSplitCapsule(
    split: Boolean,
    onClick: () -> Unit,
    returnLabel: String,
    onReturn: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (ClassyColors) -> Unit
) {
    val pageVisible = com.imsx3d.classy.ui.component.LocalMainTabVisible.current
    val reduced = !pageVisible || LocalClassyGlass.current?.reducedMotion == true
    val fraction = animateFloatAsState(if (split) 1f else 0f,
        if (!pageVisible) tween(0) else if (reduced) tween(ClassyMotion.fadeMillis) else ClassyMotion.droplet.spec(),
        label = "week return capsule")
    val visible by remember { derivedStateOf { fraction.value > .001f } }
    BoxWithConstraints(modifier) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val iconOnly = maxWidth < (300 * density.fontScale).dp
        val satelliteWidth = if (iconOnly) 44.dp else 132.dp
        val gap = 6.dp
        val mainWidth = (maxWidth - satelliteWidth - gap).coerceAtLeast(44.dp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap)) {
            ClassyGlassCapsuleContent(onClick, Modifier.width(mainWidth), content = content)
            if (split || visible) {
                ClassyGlassCapsuleContent(
                    { if (split) onReturn() },
                    Modifier.width(satelliteWidth).height(44.dp).graphicsLayer {
                        val p = fraction.value
                        alpha = p.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0f, .5f)
                        scaleX = if (reduced) 1f else .25f + .75f * p
                        scaleY = scaleX
                    }.semantics { contentDescription = returnLabel }
                ) { foreground ->
                    if (iconOnly) ClassyIcon(Icons.Outlined.Restore, tint = foreground.contentPrimary, size = 22.dp)
                    else ClassyText(returnLabel, style = ClassyType.calloutEmphasized,
                        color = foreground.contentPrimary, maxLines = 1)
                }
            }
        }
    }
}
