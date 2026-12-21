package com.imsx3d.classy.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.util.*
import com.nevoit.glasense.theme.GlasenseTheme

@Composable
internal fun CourseColorSettings(appearance: CourseAppearance, onCommit: () -> Unit) {
    val context = LocalContext.current
    val params = AppPrefs.getCourseColorParams(context)
    CourseColorControls(appearance, params, onChange = { AppPrefs.setCourseColorParams(context,it) }, onCommit = onCommit)
}

@Composable
internal fun CourseColorControls(appearance: CourseAppearance, params: CourseColorParams, editable: Boolean = true,
    onChange: (CourseColorParams) -> Unit, onCommit: () -> Unit = {}, compact: Boolean = false, showPreview: Boolean = true,
    studio: Boolean = false) {
    val enabled = editable && appearance != CourseAppearance.NEUTRAL
    val dark = GlasenseTheme.darkTheme
    val range = CourseColorMath.depthRange(dark,params.preset)
    fun change(next: CourseColorParams, commit: Boolean = false) {
        if (!enabled) return
        onChange(next)
        if (commit) onCommit()
    }
    if (compact || studio) {
        SegmentedSwitcher(CourseColorPreset.entries.map { it to stringResource(when(it) {
            CourseColorPreset.Soft -> R.string.course_preset_soft
            CourseColorPreset.Vivid -> R.string.course_preset_vivid
            CourseColorPreset.Mono -> R.string.course_preset_mono
            CourseColorPreset.Theme -> R.string.course_preset_theme
        }) }, params.preset, { change(params.copy(preset = it), true) }, Modifier.fillMaxWidth(), enabled = enabled)
        if (studio && !compact) {
            SettingsSliderRow(stringResource(R.string.studio_intensity), "%.2f×".format(params.richness),
                params.richness, { change(params.copy(richness = it)) }, 0f..2.5f,
                onValueChangeFinished = onCommit, enabled = enabled)
            var advanced by rememberSaveable { mutableStateOf(false) }
            SettingsDisclosureRow(stringResource(R.string.settings_advanced), advanced,
                { if (editable) advanced = !advanced }) { interactive ->
                SettingsSliderRow(stringResource(R.string.settings_color_depth), "%.1f".format(params.normalized(dark).depth),
                    params.normalized(dark).depth, { change(params.copy(depth = it)) }, range,
                    onValueChangeFinished = onCommit, enabled = enabled && interactive)
                SettingsSwitchRow(stringResource(R.string.settings_color_uniform), checked = params.uniform,
                    onCheckedChange = { change(params.copy(uniform = it), true) }, enabled = enabled && interactive)
            }
        }
        return
    }
    SettingsGroupCard {
        if (showPreview) Column(Modifier.padding(16.dp)) {
            SectionHeader(stringResource(R.string.settings_course_colors))
            CourseSkinPreview(appearance,params,dark)
        }
        Column(Modifier.alpha(if(enabled) 1f else .38f)) {
            SettingsSegmentedRow(stringResource(R.string.settings_color_preset),
                listOf(stringResource(R.string.course_preset_soft),stringResource(R.string.course_preset_vivid),
                    stringResource(R.string.course_preset_mono),stringResource(R.string.course_preset_theme)),
                params.preset.ordinal, { change(params.copy(preset=CourseColorPreset.entries[it]),true) }, enabled=enabled)
            SettingsSliderRow(stringResource(R.string.settings_color_depth), "%.1f".format(params.normalized(dark).depth),
                params.normalized(dark).depth, { change(params.copy(depth=it)) }, range,
                onValueChangeFinished=onCommit, enabled=enabled)
            SettingsSliderRow(stringResource(R.string.settings_color_richness), "%.2f×".format(params.richness),
                params.richness, { change(params.copy(richness=it)) }, 0f..2.5f,
                onValueChangeFinished=onCommit, enabled=enabled)
            SettingsSwitchRow(stringResource(R.string.settings_color_uniform), checked=params.uniform,
                onCheckedChange={ change(params.copy(uniform=it),true) }, enabled=enabled)
        }
        if (!params.isFactory) SettingsResetRow {
            onChange(CourseColorParams())
            onCommit()
        }
    }
}
