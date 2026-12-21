package com.imsx3d.classy.ui.classy.glass

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.ui.classy.ClassyColors
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.imsx3d.classy.ui.classy.classyGlasenseColors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

internal val LocalGlassLuminanceSource = androidx.compose.runtime.compositionLocalOf<Any?> { null }

object GlassLuminancePolicy {
    const val TO_LIGHT = 0.60f
    const val TO_DARK = 0.40f
    const val MAX_TINT_BOOST = 0.6f
    const val AMBIENT_SHADOW_MIX = 0.35f
    const val SETTLE_MILLIS = 250L

    fun luma(r: Float, g: Float, b: Float): Float = 0.2126f * r + 0.7152f * g + 0.0722f * b

    fun perceived(backdrop: Float, surface: Float, tint: Float, whiteFog: Float = 0f): Float {
        val t = tint.coerceIn(0f, 1f)
        val base = backdrop * (1f - t) + surface * t
        val fog = whiteFog.coerceIn(0f, 1f)
        return base * (1f - fog) + fog
    }

    fun lightBackground(previous: Boolean?, perceived: Float): Boolean = when (previous) {
        null -> perceived >= 0.5f
        true -> perceived > TO_DARK
        false -> perceived >= TO_LIGHT
    }

    fun largeLightBackground(previous: Boolean?, perceived: Float): Boolean = when (previous) {
        null -> perceived >= .5f
        true -> perceived > .46f
        false -> perceived >= .54f
    }

    fun tintScale(backdrop: Float, darkTheme: Boolean): Float {
        val mismatch = if (darkTheme) backdrop else 1f - backdrop
        val k = ((mismatch - 0.5f) / 0.5f).coerceIn(0f, 1f)
        return 1f + MAX_TINT_BOOST * k
    }
}

@Stable
class GlassLuminance internal constructor(
    private val layer: GraphicsLayer,
    val thickness: GlassThickness,
    private val finalLayer: GraphicsLayer
) {
    private var armed = false
    private var surfaceArmed = false
    internal var samplesFinal = false
    internal var observesRedraws = true
    internal var sampledSource = false
    private var capturedSize = androidx.compose.ui.geometry.Size.Zero
    private var capturedRegion: androidx.compose.ui.geometry.Rect? = null
    private var pending: CompletableDeferred<Unit>? = null
    private val request = mutableIntStateOf(0)
    internal val dirty = Channel<Unit>(Channel.CONFLATED)

    internal fun requestResample() { dirty.trySend(Unit) }

    internal fun sourceRegion(region: androidx.compose.ui.geometry.Rect) {
        if (capturedRegion == region) return
        capturedRegion = region
        sampledSource = false
        requestResample()
    }

    var lightBackground by mutableStateOf<Boolean?>(null)
        internal set
    var tintScale by mutableFloatStateOf(1f)
        internal set
    var average by mutableStateOf(Color.Unspecified)
        internal set
    var surfaceAverage by mutableStateOf(Color.Unspecified)
        internal set
    private var surfaceSamples by mutableStateOf(emptyList<Color>())

    internal fun surfaceRegion(x: Float, y: Float, rx: Float, ry: Float): List<Color> {
        if (surfaceSamples.isEmpty()) return listOf(surfaceAverage).filter { it != Color.Unspecified }
        val region = surfaceSamples.filterIndexed { i, _ ->
            kotlin.math.abs((i % FINAL_W + .5f) / FINAL_W - x) <= rx &&
                kotlin.math.abs((i / FINAL_W + .5f) / FINAL_H - y) <= ry
        }
        return region.ifEmpty { listOf(surfaceAverage) }
    }

    internal fun capture(scope: DrawScope, draw: DrawScope.() -> Unit) {
        if (capturedSize != scope.size) {
            capturedSize = scope.size
            sampledSource = false
            com.imsx3d.classy.util.NavigationTrace.observer?.invoke(
                "GlassLuminance.invalidate.size state=${System.identityHashCode(this)} size=${scope.size}")
        }
        request.intValue
        if (armed) {
            armed = false
            with(scope) { layer.record { draw() } }
            if (!surfaceArmed) pending?.complete(Unit)
        } else if (pending == null && (observesRedraws || !sampledSource)) {
            dirty.trySend(Unit)
        }
    }

    internal fun captureSurface(scope: DrawScope, draw: DrawScope.() -> Unit) {
        request.intValue
        if (surfaceArmed) {
            surfaceArmed = false
            with(scope) { finalLayer.record { draw() } }
            if (!armed) pending?.complete(Unit)
        }
    }

    internal suspend fun sampleOnce(): Triple<Float, Color, Color>? {
        val done = CompletableDeferred<Unit>()
        pending = done
        armed = true
        surfaceArmed = samplesFinal
        request.intValue++
        val recorded = try { withTimeoutOrNull(500) { done.await() } } finally {
            pending = null
            armed = false
            surfaceArmed = false
        }
        if (recorded == null) {
            armed = false
            surfaceArmed = false
            return null
        }
        return runCatching {
            suspend fun average(recordedLayer: GraphicsLayer): Color {
            val image = recordedLayer.toImageBitmap().asAndroidBitmap()
            val software = if (image.config == Bitmap.Config.HARDWARE) {
                com.imsx3d.classy.util.NavigationTrace.section("GlassLuminance.readback") {
                    image.copy(Bitmap.Config.ARGB_8888, false)
                }
            } else image
            val height = if (recordedLayer === finalLayer) FINAL_H else SAMPLE_H
            val width = if (recordedLayer === finalLayer) FINAL_W else SAMPLE_W
            val small = Bitmap.createScaledBitmap(software, width, height, true)
            val px = IntArray(width * height)
            small.getPixels(px, 0, width, 0, 0, width, height)
            if (recordedLayer === finalLayer) surfaceSamples = px.map { Color(it) }
            if (small !== software) small.recycle()
            if (software !== image) software.recycle()
            var r = 0f; var g = 0f; var b = 0f
            for (c in px) {
                r += (c shr 16 and 0xFF) / 255f
                g += (c shr 8 and 0xFF) / 255f
                b += (c and 0xFF) / 255f
            }
            val n = px.size.toFloat()
            r /= n; g /= n; b /= n
            return Color(r, g, b)
            }
            val raw = average(layer)
            Triple(GlassLuminancePolicy.luma(raw.red, raw.green, raw.blue), raw,
                if (samplesFinal) average(finalLayer) else Color.Unspecified).also { sampledSource = true }
        }.getOrNull()
    }

    private companion object {
        const val SAMPLE_W = 8
        const val SAMPLE_H = 2
        const val FINAL_W = 32
        const val FINAL_H = 16
    }
}

@Composable
fun rememberGlassLuminance(glass: ClassyGlassState?, thickness: GlassThickness): GlassLuminance? {
    if (glass == null || !glass.material.samples) return null
    val layer = rememberGraphicsLayer()
    val finalLayer = rememberGraphicsLayer()
    val state = remember(layer, finalLayer, thickness) {
        GlassLuminance(layer, thickness, finalLayer).also {
            com.imsx3d.classy.util.NavigationTrace.observer?.invoke("GlassLuminance.created state=${System.identityHashCode(it)}")
        }
    }
    state.samplesFinal = glass.material == ClassyMaterial.Frosted
    val surface = classyGlassSurfaceColor(glass)
    val surfaceLuma = remember(surface) {
        val argb = surface.toArgb()
        GlassLuminancePolicy.luma((argb shr 16 and 0xFF) / 255f, (argb shr 8 and 0xFF) / 255f, (argb and 0xFF) / 255f)
    }
    val spec = glass.spec(thickness)
    val tint = spec.tintAlpha
    val whiteFog = spec.whiteFogAlpha
    val dark = glass.dark
    val visible = com.imsx3d.classy.ui.component.LocalMainTabVisible.current
    val source = LocalGlassLuminanceSource.current
    state.observesRedraws = source == null
    androidx.compose.runtime.DisposableEffect(state, source, surfaceLuma, spec, dark) {
        com.imsx3d.classy.util.NavigationTrace.observer?.invoke(
            "GlassLuminance.invalidate.source state=${System.identityHashCode(state)} source=${System.identityHashCode(source)} optics=${spec.hashCode()}")
        state.sampledSource = false
        state.requestResample()
        onDispose {
            com.imsx3d.classy.util.NavigationTrace.observer?.invoke("GlassLuminance.sourceDisposed state=${System.identityHashCode(state)}")
        }
    }
    LaunchedEffect(state, surfaceLuma, tint, whiteFog, dark, visible, source) {
        if (!visible) return@LaunchedEffect
        if (state.observesRedraws || !state.sampledSource) state.requestResample()
        for (signal in state.dirty) {
            while (withTimeoutOrNull(GlassLuminancePolicy.SETTLE_MILLIS) { state.dirty.receive() } != null) Unit
            if (!state.observesRedraws && state.sampledSource) continue
            val (luma, avg, sampledSurface) = state.sampleOnce() ?: continue
            state.tintScale = if (thickness == GlassThickness.Large) GlassLuminancePolicy.tintScale(luma, dark) else 1f
            val finalSurface = if (sampledSurface != Color.Unspecified) sampledSurface else Color.White.copy(alpha = whiteFog).compositeOver(
                Color.Black.copy(alpha = spec.dimAlpha).compositeOver(
                    surface.copy(alpha = (tint * state.tintScale).coerceIn(0f, 1f)).compositeOver(avg)))
            val perceived = GlassLuminancePolicy.luma(finalSurface.red, finalSurface.green, finalSurface.blue)
            state.lightBackground = if (thickness == GlassThickness.Large)
                GlassLuminancePolicy.largeLightBackground(state.lightBackground, perceived)
                else GlassLuminancePolicy.lightBackground(state.lightBackground, perceived)
            state.surfaceAverage = finalSurface
            state.average = avg
        }
    }
    return state
}

@Composable
fun glassContentColors(luminance: GlassLuminance?, glass: ClassyGlassState? = LocalClassyGlass.current): ClassyColors {
    val colors = ClassyTheme.colors
    val light = luminance?.lightBackground
    val dark = glass?.dark ?: return colors
    if (glass.material == ClassyMaterial.Frosted && luminance != null) {
        val average = luminance.surfaceAverage
        if (average == Color.Unspecified) return colors
        val primary = if (luminance.thickness == GlassThickness.Large) {
            if (light == true) Color.Black else Color.White
        } else GlassForegroundPolicy.primary(average)
        return colors.copy(contentPrimary = primary,
            contentSecondary = GlassForegroundPolicy.secondary(primary, average),
            contentTertiary = primary.copy(alpha = .6f))
    }
    val flip = luminance != null && luminance.thickness != GlassThickness.Large && light != null && light == dark
    if (!flip) return colors
    val opposite = remember(dark) { ClassyColors.from(classyGlasenseColors(!dark), !dark) }
    return colors.copy(
        contentPrimary = opposite.contentPrimary,
        contentSecondary = opposite.contentSecondary,
        contentTertiary = opposite.contentTertiary
    )
}
