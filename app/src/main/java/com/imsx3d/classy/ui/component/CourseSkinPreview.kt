package com.imsx3d.classy.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.CourseColorMode
import com.imsx3d.classy.util.*

@Composable
internal fun CourseSkinPreview(appearance: CourseAppearance, params: CourseColorParams,
    dark: Boolean, modifier: Modifier = Modifier, source: Color? = null) {
    val name = stringResource(R.string.theme_editor_preview_card_title)
    val room = stringResource(R.string.theme_editor_preview_card_room)
    val label = stringResource(R.string.settings_sample_preview)
    val context = LocalContext.current
    val themeKey = AppPrefs.getThemeKey(context)
    val scheme = remember(context, themeKey, dark, params) {
        com.imsx3d.classy.widget.resolveSchemePublic(context, themeKey, dark)
    }
    val hue = remember(scheme.primary) { com.imsx3d.classy.util.hct.Hct.fromInt(scheme.primary.toArgb()).hue }
    val count = if (source == null) 3 else 1
    val courses = remember(name, room, source, count) {
        (0 until count).map { slot -> CourseEntity(id = -101L-slot, groupId = "color-preview-$slot", tableId = -1,
            courseName = name, room = room, day = slot+1, startNode = 1, step = 2,
            startWeek = 1, endWeek = 20, color = source?.let { "#%08X".format(it.toArgb()) } ?: "#6750A4",
            colorMode = if (source == null) CourseColorMode.GROUP else CourseColorMode.CUSTOM,
            colorRenderVersion = "same-tone-v1") }
    }
    CompositionLocalProvider(LocalCourseColorPreview provides params, LocalCoursePreviewHue provides hue) {
        Row(modifier.fillMaxWidth().height(112.dp).background(scheme.bg).clearAndSetSemantics { contentDescription = label },
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((slot,course) in courses.withIndex()) {
                val fillSource = source ?: CourseColorUtil.paletteFor("",false,slot).let { (h,s,l) -> CourseColorUtil.hslToColor(h,s,l) }
                CompositionLocalProvider(LocalCourseColorSlots provides mapOf(CourseColorUtil.colorSeed(course) to slot)) {
                  ClassyCourseCard(course, fillSource, appearance, dark, false, false,
                    Modifier.weight(1f).fillMaxHeight(), .9f, AppPrefs.getGridCornerRatio(LocalContext.current), {})
                }
            }
        }
    }
}
