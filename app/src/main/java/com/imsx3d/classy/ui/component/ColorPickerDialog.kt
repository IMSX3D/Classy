package com.imsx3d.classy.ui.component

import com.imsx3d.classy.ui.classy.ClassyShapes
import androidx.core.graphics.toColorInt
import androidx.compose.foundation.Canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.imsx3d.classy.R
import androidx.compose.ui.unit.dp
import com.imsx3d.classy.ui.theme.SleepyTheme
import kotlin.math.roundToInt

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerDialog(
    initialHex: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    coursePreview: Boolean = false,
    title: String? = null
) {
    val colors = MaterialTheme.colorScheme

    val initialHSV = remember {
        val hsv = FloatArray(3)
        val rgb = runCatching { initialHex.toColorInt() }
            .getOrDefault(colors.primary.toArgb())
        android.graphics.Color.colorToHSV(rgb, hsv)
        hsv
    }

    var hue by rememberSaveable { mutableStateOf(initialHSV[0]) }
    var saturation by rememberSaveable { mutableStateOf(initialHSV[1]) }
    var value by rememberSaveable { mutableStateOf(initialHSV[2]) }

    val currentColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)))
    val currentHex = String.format("#%08X", android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)))
    var hexInput by rememberSaveable { mutableStateOf(currentHex) }
    val parsed = com.imsx3d.classy.util.CourseColorInput.parse(hexInput)
    fun select(h: Float, s: Float, v: Float) {
        hue = h; saturation = s; value = v
        hexInput = com.imsx3d.classy.util.CourseColorInput.format(android.graphics.Color.HSVToColor(floatArrayOf(h,s,v)))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(title ?: stringResource(R.string.course_color), color = colors.onSurface)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SVPanel(
                    hue = hue,
                    saturation = saturation,
                    value = value,
                    onSVChange = { s, v ->
                        select(hue,s,v)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(SleepyTheme.shapes.large)
                )

                HueSlider(
                    hue = hue,
                    onHueChange = { select(it,saturation,value) },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(ClassyShapes.capsule)
                            .background(currentColor)
                    )
                    Text(
                        text = currentHex,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant
                    )
                }

                TextField(value=hexInput, onValueChange={ input ->
                    hexInput = input
                    com.imsx3d.classy.util.CourseColorInput.parse(input)?.let { argb ->
                        val hsv = FloatArray(3)
                        android.graphics.Color.colorToHSV(argb,hsv)
                        hue=hsv[0]; saturation=hsv[1]; value=hsv[2]
                    }
                }, label={ Text(stringResource(R.string.course_color_hex)) }, singleLine=true,
                    isError=parsed==null, modifier=Modifier.fillMaxWidth(),
                    shape=SleepyTheme.fieldShape, colors=SleepyTheme.fieldColors())

                if (coursePreview) {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val appearance = com.imsx3d.classy.util.AppPrefs.getCourseAppearance(context)
                    val params = com.imsx3d.classy.util.AppPrefs.getCourseColorParams(context)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        for (dark in listOf(false,true)) Column(Modifier.weight(1f)) {
                            Text(stringResource(if(dark) R.string.theme_mode_dark else R.string.theme_mode_light))
                            CourseSkinPreview(appearance,params,dark,source=parsed?.let { Color(it) } ?: currentColor)
                        }
                    }
                    val whiteInk = com.imsx3d.classy.util.CourseColorMath.whiteInk(params.preset,
                        com.nevoit.glasense.theme.GlasenseTheme.darkTheme)
                    if (parsed != null && com.imsx3d.classy.util.CourseColorInput.contrast(parsed,whiteInk)<4.5f) {
                        SupportingText(stringResource(R.string.course_color_source_warning))
                        TextButton(onClick={
                            val fixed = com.imsx3d.classy.util.CourseColorInput.repair(parsed,whiteInk)
                            val hsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(fixed,hsv)
                            select(hsv[0],hsv[1],hsv[2])
                        }) { Text(stringResource(R.string.course_color_repair)) }
                    }
                }

            }
        },
        confirmButton = {
            DialogActionButtons(
                confirmText = stringResource(R.string.ok),
                onConfirm = { parsed?.let { onConfirm(com.imsx3d.classy.util.CourseColorInput.format(it)) } },
                confirmEnabled = parsed != null,
                dismissText = stringResource(R.string.cancel),
                onDismiss = onDismiss
            )
        },
        dismissButton = {}
    )
}

@Composable
fun SVPanel(
    hue: Float,
    saturation: Float,
    value: Float,
    onSVChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnSVChange by rememberUpdatedState(onSVChange)
    val pureHue = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { change, _ ->
                        change.consume()
                        val x = (change.position.x / size.width).coerceIn(0f, 1f)
                        val y = (change.position.y / size.height).coerceIn(0f, 1f)
                        currentOnSVChange(x, 1f - y)
                    }
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { offset ->
                        val x = (offset.x / size.width).coerceIn(0f, 1f)
                        val y = (offset.y / size.height).coerceIn(0f, 1f)
                        currentOnSVChange(x, 1f - y)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(pureHue)
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    colors = listOf(Color.White, Color.Transparent)
                )
            )
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black)
                )
            )
            val cx = saturation * size.width
            val cy = (1f - value) * size.height
            drawCircle(Color.White, radius = 10f, center = androidx.compose.ui.geometry.Offset(cx, cy))
            drawCircle(
                Color.Black.copy(alpha = SleepyTheme.Alpha.hairline),
                radius = 10f,
                center = androidx.compose.ui.geometry.Offset(cx, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
            )
        }
    }
}

@Composable
private fun HueSlider(
    hue: Float,
    onHueChange: (Float) -> Unit,
) {
    val label = stringResource(R.string.bg_hue)
    com.imsx3d.classy.ui.classy.ClassySlider(
        value = hue, onValueChange = onHueChange, valueRange = 0f..360f,
        spectrum = remember { (0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) } },
        modifier = Modifier.semantics {
            contentDescription = label
            stateDescription = "${hue.roundToInt()}°"
        },
    )
}
