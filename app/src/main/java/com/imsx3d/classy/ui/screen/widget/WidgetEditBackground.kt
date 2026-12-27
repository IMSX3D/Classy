package com.imsx3d.classy.ui.screen.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.ClassyShapes
import com.imsx3d.classy.ui.classy.ClassySlider
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsGroupRow
import com.imsx3d.classy.ui.component.SupportingText
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.widget.WidgetEditCore
import com.imsx3d.classy.widget.resolveSchemePublic
import kotlin.math.roundToInt

@Composable
internal fun WidgetEditBackground(widgetId: Int, saved: Int, onSave: (Int) -> Unit) {
    var percent by remember(widgetId, saved) { mutableIntStateOf(saved) }
    val title = stringResource(R.string.widget_background_transparency)
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val scheme = remember(context, systemDark, MaterialTheme.colorScheme) {
        resolveSchemePublic(context, AppPrefs.getThemeKey(context), AppPrefs.isDarkMode(context, systemDark))
    }
    val wallpaper = remember(scheme.isDark) {
        Brush.linearGradient(if (scheme.isDark) listOf(Color(0xff173c50), Color(0xff584569))
            else listOf(Color(0xffa9dfeb), Color(0xfff8d2bd)))
    }
    SettingsGroupCard {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp)) {
            Row {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text("$percent%", style = MaterialTheme.typography.bodyLarge)
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)
                .background(wallpaper, ClassyShapes.md).padding(12.dp)) {
                val fill = Color(WidgetEditCore.backgroundArgb(scheme.bg.toArgb(), percent))
                Column(Modifier.fillMaxWidth().background(fill, ClassyShapes.md).padding(12.dp)) {
                    Text(stringResource(R.string.theme_editor_preview_card_title), color = scheme.onSurface,
                        style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.theme_editor_preview_card_room), color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            SupportingText(stringResource(R.string.widget_background_example))
            ClassySlider(
                value = percent.toFloat(),
                valueRange = 0f..100f,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = title },
                onValueChange = { percent = it.roundToInt() },
                onValueChangeFinished = { onSave(percent) },
            )
        }
        SettingsGroupRow(title = stringResource(R.string.settings_restore_group), onClick = {
            percent = 0
            onSave(0)
        })
    }
}
