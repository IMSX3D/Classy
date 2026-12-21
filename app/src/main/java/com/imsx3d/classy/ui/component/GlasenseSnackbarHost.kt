package com.imsx3d.classy.ui.component

import com.imsx3d.classy.ui.classy.ClassyShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.theme.noRippleClickable
import com.imsx3d.classy.util.CourseColorUtil
import com.nevoit.glasense.core.component.HGap
import com.nevoit.glasense.core.component.Text
import com.nevoit.glasense.theme.GlasenseTheme

@Composable
fun GlasenseSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    leading: (@Composable (SnackbarData, Color, Color, Color) -> Unit)? = null,
) {
    val g = GlasenseTheme.colors
    val shape = ClassyShapes.rounded(12.dp)
    val dark = GlasenseTheme.darkTheme
    val container = if (dark) g.elevatedCardBackground else g.content
    val contentColor = if (dark) g.content else g.pageBackground
    val actionColor = snackbarActionColor(g.primary, contentColor, container)
    val dockExtra = LocalNavExtraBottomPadding.current

    SnackbarHost(
        hostState = hostState,
        modifier = modifier.padding(bottom = dockExtra + 8.dp)
    ) { data: SnackbarData ->
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .shadow(8.dp, shape)
                .clip(shape)
                .background(container)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            leading?.invoke(data, contentColor, container, actionColor)
            Text(
                text = data.visuals.message,
                style = GlasenseTheme.type.footnoteEmphasized,
                color = contentColor,
                modifier = Modifier.weight(1f, fill = false)
            )
            val action = data.visuals.actionLabel
            if (action != null) {
                HGap(16.dp)
                Text(
                    text = action,
                    style = GlasenseTheme.type.footnoteEmphasized,
                    color = actionColor,
                    modifier = Modifier
                        .noRippleClickable { data.performAction() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

internal fun snackbarActionColor(accent: Color, content: Color, container: Color): Color =
    if (CourseColorUtil.contrastRatio(accent.compositeOver(container), container) >= 4.5f) accent else content
