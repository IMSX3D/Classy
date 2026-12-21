package com.imsx3d.classy.ui.component

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.imsx3d.classy.R
import com.imsx3d.classy.ui.classy.glass.LocalClassyGlass
import com.imsx3d.classy.util.ScheduleMoment
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

internal enum class PaperMood { Curious, Focused, Sleepy, Proud, Quiet }

internal fun ScheduleMoment.Now?.paperMood() = when {
    this == null -> PaperMood.Quiet
    resumeAt != null -> PaperMood.Sleepy
    current != null -> PaperMood.Focused
    next != null -> PaperMood.Curious
    hasToday -> PaperMood.Proud
    else -> PaperMood.Quiet
}

// Measure the heading first. A long table name or a large font always gets its original width.
@Composable
internal fun PaperHeader(mood: PaperMood?, modifier: Modifier, active: Boolean, title: @Composable () -> Unit) {
    SubcomposeLayout(modifier) { constraints ->
        val loose = constraints.copy(minWidth = 0)
        val heading = subcompose("heading", title).single().measure(loose)
        val width = constraints.maxWidth
        val paper = if (mood != null && width - heading.width >= 56.dp.roundToPx()) {
            subcompose("paper") { PaperCompanion(mood, active) }.single().measure(loose)
        } else null
        layout(width, heading.height) {
            heading.placeRelative(0, 0)
            paper?.placeRelative(width - paper.width, (heading.height - paper.height) / 2)
        }
    }
}

private enum class Gesture(val millis: Int) {
    Blink(230), Look(1880), Drowse(2680), Flutter(1050), Wink(1120), Leap(990), Peek(1330)
}

@Composable
private fun PaperCompanion(mood: PaperMood, active: Boolean) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val visible = active && LocalMainTabVisible.current
    val reduced = LocalClassyGlass.current?.reducedMotion == true || !ValueAnimator.areAnimatorsEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed = interaction.collectIsPressedAsState()
    var taps by remember(visible, mood) { mutableIntStateOf(0) }
    var gesture by remember { mutableStateOf(Gesture.Blink) }
    val phase = remember { Animatable(1f) }
    var previousMood by remember { mutableStateOf(mood) }
    var handled by remember(visible, mood) { mutableIntStateOf(0) }
    val label = stringResource(R.string.paper_greet)
    LaunchedEffect(lifecycle, visible, reduced, mood, taps) {
        phase.snapTo(1f)
        val changed = previousMood != mood
        previousMood = mood
        if (!visible) return@LaunchedEffect
        var react = changed && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            phase.snapTo(1f)
            if (reduced || !ValueAnimator.areAnimatorsEnabled()) return@repeatOnLifecycle
            suspend fun play(action: Gesture) {
                gesture = action
                phase.snapTo(0f)
                phase.animateTo(1f, tween(action.millis, easing = LinearEasing))
            }
            if (react) {
                react = false
                play(when (mood) {
                    PaperMood.Focused -> Gesture.Peek
                    PaperMood.Proud -> Gesture.Leap
                    PaperMood.Sleepy -> Gesture.Drowse
                    else -> Gesture.Flutter
                })
            } else if (taps != handled) {
                handled = taps
                play(when (taps % 3) {
                    1 -> Gesture.Leap
                    2 -> Gesture.Wink
                    else -> Gesture.Peek
                })
            }
            val idle = when (mood) {
                PaperMood.Focused -> listOf(Gesture.Blink, Gesture.Peek, Gesture.Look)
                PaperMood.Proud -> listOf(Gesture.Flutter, Gesture.Look)
                else -> listOf(Gesture.Look, Gesture.Flutter, Gesture.Blink, Gesture.Drowse)
            }
            var previous = gesture
            while (true) {
                val pause = if (mood == PaperMood.Focused || Random.nextInt(4) == 0)
                    Random.nextLong(5800, 9500) else Random.nextLong(1600, 3900)
                delay(pause)
                if (!ValueAnimator.areAnimatorsEnabled()) break
                val action = idle.filter { it != previous }.random()
                play(action)
                previous = action
            }
        }
    }
    Canvas(Modifier.size(48.dp).semantics { contentDescription = label }
        .clickable(interactionSource = interaction, indication = null, role = Role.Button) { taps++ }) {
        val scale = size.minDimension / 52f
        withTransform({ scale(scale, scale, Offset.Zero) }) {
            drawCompanion(mood, gesture, if (reduced || !visible) 1f else phase.value,
                pressed.value || (reduced && taps % 2 == 1))
        }
    }
}

private fun DrawScope.drawCompanion(mood: PaperMood, action: Gesture, t: Float, pressed: Boolean) {
    fun ease(a: Float, b: Float): Float {
        val u = ((t - a) / (b - a)).coerceIn(0f, 1f)
        return u * u * (3 - 2 * u)
    }
    fun beat(start: Float, peak: Float, hold: Float, end: Float) = ease(start, peak) - ease(hold, end)
    val blink = if (action == Gesture.Blink) beat(0f,.42f,.55f,1f) else 0f
    val nap = if (action == Gesture.Drowse) beat(0f,.46f,.72f,.79f) else 0f
    val wake = if (action == Gesture.Drowse) beat(.72f,.81f,.87f,1f) else 0f
    val glance = if (action == Gesture.Look) beat(0f,.12f,.37f,.52f) - beat(.36f,.53f,.78f,1f) else 0f
    val lean = if (action == Gesture.Look) beat(.08f,.24f,.39f,.6f) - beat(.48f,.64f,.82f,1f) else 0f
    val nod = if (action == Gesture.Drowse) beat(.17f,.58f,.74f,.85f) else 0f
    val wink = if (action == Gesture.Wink) beat(0f,.18f,.66f,1f) else 0f
    val leap = if (action == Gesture.Leap) beat(.13f,.36f,.4f,.68f) else 0f
    val peek = if (action == Gesture.Peek) beat(0f,.22f,.62f,1f) else 0f
    val squash = if (pressed) 1f else if (action == Gesture.Leap)
        beat(0f,.09f,.13f,.27f) + .6f * beat(.56f,.68f,.69f,.9f) else 0f
    val flutter = if (action == Gesture.Flutter) sin(5f * PI.toFloat() * t) * (1f - t) else 0f
    val rebound = when (action) {
        Gesture.Drowse -> beat(.77f,.84f,.85f,.92f) - .45f * beat(.89f,.94f,.95f,1f)
        Gesture.Leap -> beat(.54f,.71f,.72f,.84f) - .5f * beat(.8f,.89f,.9f,1f)
        Gesture.Wink -> beat(.12f,.29f,.34f,.59f)
        else -> 0f
    }
    val rest = if (mood == PaperMood.Sleepy) .78f * (1 - wake) else 0f
    val tilt = when (mood) {
        PaperMood.Focused -> 3f
        PaperMood.Quiet -> -12f
        else -> -7f
    } + 9 * lean + 13 * nod - 9 * wake + 19 * wink + 10 * leap + 3 * flutter
    val fold = 11f + 6 * flutter + 4 * peek - 4 * leap + 2 * nod + 4 * rebound
    val top = 8f + 4 * squash + 3 * nod - wake
    val curl = 2 * flutter + 3 * wink - 2 * nod + rebound
    withTransform({
        translate(0f, -6 * leap - 3 * wake)
        rotate(tilt, Offset(26f, 27f))
    }) {
        val sheet = Path().apply {
            moveTo(15f, top)
            quadraticTo(26f, top + curl, 43 - fold, top)
            lineTo(43f, top + fold)
            lineTo(43f, 38f)
            quadraticTo(43f, 44f, 37f, 44f)
            quadraticTo(26f, 44f - curl, 15f, 44f)
            quadraticTo(9f, 44f, 9f, 38f)
            lineTo(9f, top + 6f)
            quadraticTo(9f, top, 15f, top)
            close()
        }
        drawPath(sheet, Color(0xff1967cc))
        drawPath(Path().apply {
            moveTo(43 - fold, top)
            quadraticTo(43 - fold + flutter * 4, top + fold, 47 - fold, top + fold)
            lineTo(43f, top + fold)
            close()
        }, Color(0xffb4d8ff))
        val dx = 3.6f * glance + 2 * peek + if (mood == PaperMood.Focused) 1.5f else 0f
        val dy = 4 * nap + 2 * squash - 3 * peek - wake + if (mood == PaperMood.Focused) 2f else 0f
        for (side in -1..1 step 2) {
            val x = 26 + side * 5.6f + dx
            val y = 28f + dy
            val smile = when {
                pressed -> 1f
                mood == PaperMood.Proud -> 1f - if (side < 0) wink else 0f
                side > 0 -> max(leap, wink)
                else -> leap
            }
            val closed = maxOf(smile, nap, blink, rest)
            val half = (2.35f + 1.5f * wake) * (1 - closed)
            drawPath(Path().apply {
                moveTo(x - 2.6f * closed, y - half)
                quadraticTo(x, y - 5f * smile + nap * 2, x + 2.6f * closed, y + half)
            }, Color.White, style = Stroke(3.4f, cap = StrokeCap.Round))
        }
    }
    val spark = max(wink, leap)
    if (spark > 0f) {
        val center = Offset(6f, 11f - 4 * spark)
        drawLine(Color(0xffffb540), center - Offset(4 * spark,0f), center + Offset(4 * spark,0f), 2f, StrokeCap.Round)
        drawLine(Color(0xffffb540), center - Offset(0f,5 * spark), center + Offset(0f,5 * spark), 2f, StrokeCap.Round)
    }
}
