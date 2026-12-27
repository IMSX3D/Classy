package com.imsx3d.classy.ui.screen.widget

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.LayoutInflater
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.imsx3d.classy.ui.classy.ClassyButton
import com.imsx3d.classy.ui.classy.ClassyButtonStyle
import com.imsx3d.classy.ui.component.SettingsDisclosureRow
import com.imsx3d.classy.ui.component.SettingsGroupCard
import com.imsx3d.classy.ui.component.SettingsRowDivider
import com.imsx3d.classy.ui.component.SupportingText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.imsx3d.classy.R
import com.imsx3d.classy.widget.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun CoursePaper(state: PaperState) {
    val image = remember(state) { paperMark(state).asImageBitmap() }
    val tilt = remember { Animatable(0f) }
    LaunchedEffect(state) {
        tilt.snapTo(0f)
        if (state == PaperState.Complete || state == PaperState.Reading) {
            tilt.animateTo(0f, keyframes {
                durationMillis = 340
                (if (state == PaperState.Complete) -10f else 9f) at 110
                (if (state == PaperState.Complete) 6f else 2f) at 230
            })
        }
    }
    Image(image, contentDescription = null, modifier = Modifier.size(24.dp).graphicsLayer {
        rotationZ = tilt.value
    })
}

@Composable
private fun WidgetFeedback(state: PaperState, text: String) {
    Row(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        CoursePaper(state)
        Text(text, modifier = Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun WidgetAddPanel(onRefresh: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<WidgetDiscoverySnapshot?>(null) }
    var status by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf(PaperState.Ready) }
    var lastRequest by remember { mutableStateOf("none") }
    var busy by remember { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val diagnosticsVisible by rememberUpdatedState(expanded)
    var choicesExpanded by rememberSaveable { mutableStateOf(false) }
    var inspection by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun refresh() {
        inspection?.cancel()
        snapshot = null
        inspection = scope.launch {
            snapshot = withContext(Dispatchers.IO) {
                runCatching { WidgetDiscovery.inspect(context.applicationContext) }.getOrElse {
                    WidgetDiscoverySnapshot(WidgetDiscoveryState.UNKNOWN, "queryError=${it.javaClass.simpleName}")
                }
            }
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (diagnosticsVisible) refresh()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    SettingsGroupCard {
        WidgetPanelDisclosure(
            title = stringResource(R.string.widget_add_title),
            expanded = choicesExpanded,
            onToggle = { choicesExpanded = !choicesExpanded }
        ) { interactive ->
            SupportingText(stringResource(R.string.widget_add_help))
            ALL_WIDGET_VARIANTS.forEach { variant ->
                val name = stringResource(variant.displayNameRes)
                key(variant.previewLayoutRes) {
                    AndroidView(
                        factory = { context ->
                            LayoutInflater.from(context).inflate(variant.previewLayoutRes, null)
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                            .widthIn(max = if (variant.previewLayoutRes == R.layout.widget_preview_twoday) 348.dp else 158.dp)
                            .fillMaxWidth().aspectRatio(when (variant.previewLayoutRes) {
                                R.layout.widget_preview_today_small -> 3f
                                R.layout.widget_preview_twoday -> 352f / 170f
                                else -> 1f
                            })
                    )
                }
                ClassyButton(
                    text = stringResource(R.string.widget_add_variant, name),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    style = ClassyButtonStyle.Text,
                    enabled = interactive && !busy,
                    onClick = {
                        if (!choicesExpanded || busy) return@ClassyButton
                        busy = true
                        val result = WidgetDiscovery.requestPin(context, variant)
                        lastRequest = "${variant.receiverClass.simpleName}: $result"
                        feedback = if (result == WidgetPinResult.REQUESTED) PaperState.Waiting else PaperState.Attention
                        status = context.getString(when (result) {
                            WidgetPinResult.REQUESTED -> R.string.widget_pin_requested
                            WidgetPinResult.UNSUPPORTED -> R.string.widget_pin_unsupported
                            WidgetPinResult.REJECTED, WidgetPinResult.ERROR -> R.string.widget_pin_failed
                        })
                        if (result == WidgetPinResult.REQUESTED) scope.launch {
                            delay(700)
                            busy = false
                        } else busy = false
                        onRefresh()
                        if (expanded) refresh()
                    }
                )
            }
        }
        if (status.isNotEmpty()) Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { WidgetFeedback(feedback, status) }
        SettingsRowDivider()
        WidgetPanelDisclosure(
            title = stringResource(R.string.widget_diagnostics),
            expanded = expanded,
            onToggle = { expanded = !expanded; if (expanded) refresh() }
        ) { interactive ->
            SupportingText(stringResource(R.string.widget_manual_help))
            WidgetFeedback(
                when (snapshot?.state) {
                    null -> PaperState.Reading
                    WidgetDiscoveryState.REGISTERED -> PaperState.Complete
                    else -> PaperState.Attention
                },
                stringResource(when (snapshot?.state) {
                    WidgetDiscoveryState.REGISTERED -> R.string.widget_system_registered
                    WidgetDiscoveryState.MISSING -> R.string.widget_system_missing
                    WidgetDiscoveryState.UNKNOWN -> R.string.widget_system_unknown
                    null -> R.string.loading
                })
            )
            TextButton(onClick = {
                val report = snapshot?.report ?: return@TextButton
                if (!expanded) return@TextButton
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Classy widget diagnostics",
                    report + "\nlastPin=$lastRequest"))
                feedback = PaperState.Complete
                status = context.getString(R.string.widget_diagnostics_copied)
            }, enabled = interactive && snapshot != null) { Text(stringResource(R.string.widget_copy_diagnostics)) }
            TextButton(onClick = { if (expanded) refresh() }, enabled = interactive) {
                Text(stringResource(R.string.widget_refresh_diagnostics))
            }
        }
    }
}

@Composable
private fun WidgetPanelDisclosure(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable (Boolean) -> Unit,
) {
    SettingsDisclosureRow(title, expanded, onToggle) { interactive ->
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) { content(interactive) }
    }
}
