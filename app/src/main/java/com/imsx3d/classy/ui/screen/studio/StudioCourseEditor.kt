package com.imsx3d.classy.ui.screen.studio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.R
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.ui.classy.*
import com.imsx3d.classy.ui.component.SVPanel
import com.imsx3d.classy.ui.component.SupportingText
import com.imsx3d.classy.util.CourseColorInput

@Composable
internal fun StudioSelectedCourseEditor(draft: StudioDraft, selected: CourseEntity, courses: List<CourseEntity>,
    enabled: Boolean, change: (String, Boolean) -> Unit, scope: (StudioCourseScope) -> Unit,
    reset: () -> Unit, finishGesture: () -> Unit) {
    val preview = draft.previewCourses(courses).first { it.id == selected.id && it.tableId == selected.tableId }
    val parsed = CourseColorInput.parse(preview.color)
    val source = parsed?.takeUnless { preview.colorMode == com.imsx3d.classy.data.entity.CourseColorMode.AUTO } ?: run {
        val group = courses.filter { it.tableId == selected.tableId && it.groupId == selected.groupId }
        com.imsx3d.classy.util.CourseColorUtil.pickCourseColorIntWithGroupRows(
            selected, group, com.nevoit.glasense.theme.GlasenseTheme.darkTheme, 0xFF808080.toInt())
    }
    val hsv = remember(source) { FloatArray(3).also { android.graphics.Color.colorToHSV(source, it) } }
    var lastHue by remember(selected.id) { mutableFloatStateOf(hsv[0]) }
    val hue = if (hsv[1] == 0f) lastHue else hsv[0]
    fun select(h: Float, s: Float, v: Float) {
        lastHue = h
        change(CourseColorInput.format(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))), true)
    }
    Text(selected.courseName, style = ClassyType.headline, modifier = Modifier.testTag("studio-selected-course"))
    StudioChoices(buildList {
        add(StudioCourseScope.Course.name to stringResource(R.string.studio_scope_course))
        if (selected.groupId.isNotBlank()) add(StudioCourseScope.Group.name to stringResource(R.string.studio_scope_group))
    }, draft.courseScope.name, enabled) { scope(StudioCourseScope.valueOf(it)) }
    SupportingText(stringResource(if (draft.courseScope == StudioCourseScope.Group) R.string.studio_scope_group_detail
        else R.string.studio_scope_course_detail))
    Text(CourseColorInput.format(source), style = ClassyType.calloutEmphasized,
        modifier = Modifier.testTag("studio-course-current-value"))
    if (enabled) SVPanel(hue, hsv[1], hsv[2], { s, v -> select(hue, s, v) },
        Modifier.fillMaxWidth().height(128.dp).testTag("studio-course-sv").pointerInput(selected.id) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                try { while (true) {
                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                    if (event.changes.none { it.pressed }) break
                } }
                finally { finishGesture() }
            }
        })
    ClassySlider(value = hue, onValueChange = { select(it, hsv[1], hsv[2]) }, valueRange = 0f..360f,
        onValueChangeFinished = finishGesture, enabled = enabled,
        spectrum = remember { (0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) } })
    var input by remember(selected.id, source) { mutableStateOf(CourseColorInput.format(source)) }
    TextField(value = input, onValueChange = { input = it; CourseColorInput.parse(it)?.let { argb ->
        change(CourseColorInput.format(argb), false)
    } }, enabled = enabled, singleLine = true, isError = CourseColorInput.parse(input) == null,
        label = { Text(stringResource(R.string.course_color_hex)) }, modifier = Modifier.fillMaxWidth())
    val whiteInk = com.imsx3d.classy.util.CourseColorMath.whiteInk(StudioPreferences.courseParams(draft.value.courseColors).preset,
        com.nevoit.glasense.theme.GlasenseTheme.darkTheme)
    if (CourseColorInput.contrast(source, whiteInk) < 4.5f) {
        SupportingText(stringResource(R.string.course_color_source_warning))
        TextButton(onClick = { change(CourseColorInput.format(CourseColorInput.repair(source, whiteInk)), false) },
            enabled = enabled) { Text(stringResource(R.string.studio_preview_repair)) }
    }
    TextButton(onClick = reset, enabled = enabled && draft.resetSelectedCourse(courses) != draft) {
        Text(stringResource(R.string.studio_restore_course))
    }
}
