package com.imsx3d.classy.ui.classy.glass
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawWithCache

import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContentResolver
import android.net.Uri
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import com.imsx3d.classy.ui.classy.ClassyShapes
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.imsx3d.classy.ui.classy.ClassyTheme
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.nevoit.glasense.theme.GlasenseTheme

@Stable
class ClassyGlassState internal constructor(
    val requested: ClassyMaterial,
    val material: ClassyMaterial,
    val backdrop: LayerBackdrop?,
    val dark: Boolean,
    val themeTint: Boolean,
    val reducedMotion: Boolean,
    val tuning: GlassTuning,
    val clarity: Float = ClassyGlassTokens.DEFAULT_CLARITY,
    val frostedFinish: FrostedFinish = FrostedFinish.WhiteFog,
    val highContrast: Boolean = false
) {
    val motion: GlassMotion get() = tuning.motion

    fun spec(thickness: GlassThickness): GlassSpec =
        tuning.overrides[thickness] ?: ClassyGlassTokens.spec(material, thickness, dark, clarity, frostedFinish)
}

val LocalClassyGlass = staticCompositionLocalOf<ClassyGlassState?> { null }

val LocalClassyHeaderBackdrop = staticCompositionLocalOf<Backdrop?> { null }
val LocalClassyBackdropOverride = staticCompositionLocalOf<Backdrop?> { null }
val LocalClassyInnerShadowEnabled = staticCompositionLocalOf { true }
val LocalClassyShadowEnabled = staticCompositionLocalOf { true }
val LocalClassyHeaderShadowEnabled = staticCompositionLocalOf { true }
val LocalClassyCompactShadow = staticCompositionLocalOf { false }

@Composable
fun rememberGlassPageBackdrop(color: Color = ClassyTheme.colors.page): Backdrop {
    val draw: DrawScope.() -> Unit = remember(color) { { drawRect(color) } }
    return rememberCanvasBackdrop(draw)
}

const val THEME_TINT_FRACTION = 0.10f

@Composable
fun rememberClassyGlass(
    requested: ClassyMaterial,
    themeTint: Boolean = false,
    tuning: GlassTuning = GlassTuning.Default,
    reducedMotionOverride: Boolean? = null,
    clarity: Float = ClassyGlassTokens.DEFAULT_CLARITY,
    frostedFinish: FrostedFinish = FrostedFinish.WhiteFog,
    reduceTransparencyOverride: Boolean? = null,
): ClassyGlassState {
    val powerSave = rememberPowerSaveMode()
    val view = LocalView.current
    val reduceTransparency = reduceTransparencyOverride ?: rememberReduceTransparency()
    val material = ClassyMaterialPolicy.resolve(requested, Build.VERSION.SDK_INT, view.isHardwareAccelerated, powerSave, reduceTransparency)
    val backdrop = if (material.samples) rememberLayerBackdrop() else null
    val dark = GlasenseTheme.darkTheme
    val reduced = reducedMotionOverride ?: rememberSystemReducedMotion()
    val highContrast = rememberSystemHighContrast()
    return remember(requested, material, backdrop, dark, themeTint, reduced, tuning, clarity, frostedFinish, highContrast) {
        ClassyGlassState(requested, material, backdrop, dark, themeTint, reduced, tuning, clarity, frostedFinish, highContrast)
    }
}

@Composable
internal fun rememberReduceTransparency(): Boolean {
    val context = LocalContext.current
    val enabled by remember(context) { com.imsx3d.classy.util.AppPrefs.reduceTransparencyFlow(context) }
        .collectAsState(initial = com.imsx3d.classy.util.AppPrefs.isReduceTransparency(context))
    return enabled
}

@Composable
fun Modifier.classyGlassSource(
    glass: ClassyGlassState? = LocalClassyGlass.current,
    pageColor: Color = ClassyTheme.colors.page
): Modifier {
    val backdrop = glass?.backdrop ?: return this
    return this.layerBackdrop(backdrop).background(pageColor)
}

@Composable
fun rememberGlassLayer(): LayerBackdrop = rememberLayerBackdrop()

@Composable
fun rememberGlassLayer(shape: Shape): LayerBackdrop = rememberLayerBackdrop(onDraw = {
    val recorder=this
    val outline=shape.createOutline(size,layoutDirection,recorder)
    val path=Path().apply { addOutline(outline) }
    clipPath(path) { recorder.drawContent() }
})

fun Modifier.glassLayer(layer: LayerBackdrop): Modifier = this.layerBackdrop(layer)

@Composable
fun rememberGlassCombined(first: Backdrop, second: Backdrop): Backdrop = rememberCombinedBackdrop(first, second)

private val One: () -> Float = { 1f }

@Composable
fun classyGlassSurfaceColor(glass: ClassyGlassState? = LocalClassyGlass.current): Color {
    val colors = ClassyTheme.colors
    val dark = glass?.dark ?: GlasenseTheme.darkTheme
    val base = if (dark) colors.elevated else colors.card
    return if (glass?.themeTint == true) lerp(base, colors.accent, THEME_TINT_FRACTION) else base
}

@Composable
fun classyGlassSurfaceFill(thickness: GlassThickness, glass: ClassyGlassState? = LocalClassyGlass.current): Color {
    val surface = classyGlassSurfaceColor(glass)
    val material = glass?.material ?: ClassyMaterial.Solid
    if (!material.samples || glass == null) return surface
    val spec = glass.spec(thickness)
    return Color.White.copy(alpha = spec.whiteFogAlpha)
        .compositeOver(surface.copy(alpha = spec.tintAlpha.coerceIn(0f, 1f)))
}

@Composable
fun Modifier.classyGlass(
    shape: Shape,
    thickness: GlassThickness,
    glass: ClassyGlassState? = LocalClassyGlass.current,
    backdrop: Backdrop? = LocalClassyBackdropOverride.current ?: glass?.backdrop,
    spec: GlassSpec? = null,
    condense: () -> Float = One,
    blurScale: () -> Float = One,
    refractionScale: () -> Float = One,
    tintScale: () -> Float = One,
    effectAlpha: () -> Float = One,
    exportTo: LayerBackdrop? = null,
    luminance: GlassLuminance? = null,
    condenseScale: Boolean = true,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    onDrawFront: (DrawScope.() -> Unit)? = null,
    shapeProvider: (() -> Shape)? = null,
    refractionEffect: (com.kyant.backdrop.BackdropEffectScope.() -> Unit)? = null,
    highlightScale: () -> Float = One,
    compactShadowOpacityScale: Float = 1f,
    evidenceId: String = "",
    solidFillOverride: Color = Color.Unspecified,
    sampledSurfaceTint: Color = Color.Unspecified,
): Modifier {
    val material = glass?.material ?: ClassyMaterial.Solid
    val innerShadowEnabled = LocalClassyInnerShadowEnabled.current
    val opticalProbe = LocalDropletProbe.current
    val shadowEnabled = LocalClassyShadowEnabled.current
    val compactShadow = LocalClassyCompactShadow.current
    val dark = glass?.dark ?: GlasenseTheme.darkTheme
    val s = spec ?: glass?.spec(thickness) ?: ClassyGlassTokens.spec(ClassyMaterial.Solid, thickness, dark)
    val front: (DrawScope.() -> Unit)? = if (glass?.highContrast == true) {{
        onDrawFront?.invoke(this)
        drawOutline((shapeProvider?.invoke() ?: shape).createOutline(size, layoutDirection, this),
            if (dark) Color.White else Color.Black, style = Stroke(2.dp.toPx()))
    }} else onDrawFront
    val shadowRadius = if (compactShadow) 7.dp else s.shadowRadius
    val shadowAlpha = if (compactShadow) {
        val clarity = glass?.clarity ?: ClassyGlassTokens.DEFAULT_CLARITY
        val light = ClassyGlassTokens.spec(material, thickness, false, clarity).shadowAlpha
        val multiplier = if (dark && light > 0f)
            ClassyGlassTokens.spec(material, thickness, true, clarity).shadowAlpha / light else 1f
        0.045f * multiplier * compactShadowOpacityScale
    } else s.shadowAlpha
    val shadowOffset = if (compactShadow) DpOffset(0.dp, 2.dp) else DpOffset(0.dp, shadowRadius / 6f)
    val surface = sampledSurfaceTint.takeIf { material.samples && backdrop != null && it.isSpecified }
        ?: classyGlassSurfaceColor(glass)
    val opaqueFill = if (material == ClassyMaterial.Solid && solidFillOverride.isSpecified) solidFillOverride else surface
    val combinedLayer: GraphicsLayerScope.() -> Unit = {
        val k = condense()
        if (condenseScale && k < 1f) {
            val scale = 0.9f + 0.1f * k
            scaleX = scale
            scaleY = scale
        }
        layerBlock?.invoke(this)
    }

    if (compactShadow && RenderIsolation.HeaderGlass in LocalRenderIsolation.current)
        return this.graphicsLayer(combinedLayer)

    if (backdrop == null || !material.samples) {
        if (compactShadow) {
            val shadowShape = if (shapeProvider == null) shape else remember(shapeProvider) {
                object : Shape {
                    override fun createOutline(size: androidx.compose.ui.geometry.Size,
                        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                        density: androidx.compose.ui.unit.Density) =
                        shapeProvider().createOutline(size, layoutDirection, density)
                }
            }
            return this
            .graphicsLayer(combinedLayer)
            .then(if (shadowEnabled) Modifier.dropShadow(shape = shadowShape) {
                radius = shadowRadius.toPx()
                offset = androidx.compose.ui.geometry.Offset(shadowOffset.x.toPx(), shadowOffset.y.toPx())
                color = Color.Black.copy(alpha = shadowAlpha)
                alpha = (effectAlpha() * condense()).coerceIn(0f, 1f)
            } else Modifier)
            .clip(shadowShape)
            .background(opaqueFill)
            .then(if (front != null) Modifier.drawWithContent { drawContent(); front() } else Modifier)
        }
        if (shapeProvider != null) return this
            .graphicsLayer(combinedLayer)
            .graphicsLayer {
                this.shape = shapeProvider()
                shadowElevation = if (shadowEnabled) 10.dp.toPx() else 0f
                clip = true
            }
            .background(opaqueFill)
            .then(if (front != null) Modifier.drawWithContent { drawContent(); front() } else Modifier)
        return this
            .graphicsLayer(combinedLayer)
            .shadow(elevation = if (shadowEnabled) 10.dp else 0.dp, shape = shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(opaqueFill)
            .then(if (front != null) Modifier.drawWithContent { drawContent(); front() } else Modifier)
    }

    val sampledSurface = if (luminance?.samplesFinal == true) rememberGlassLayer() else null
    val surfaceExport = exportTo ?: sampledSurface
    return this.then(if (luminance == null) Modifier else Modifier.onPlaced {
        luminance.sourceRegion(Rect(it.positionInRoot(), androidx.compose.ui.geometry.Size(
            it.size.width.toFloat(), it.size.height.toFloat())))
    }).then(if (sampledSurface == null) Modifier else Modifier.drawWithContent {
        drawContent()
        luminance?.captureSurface(this) { drawLayer(surfaceExport!!.graphicsLayer) }
    }).drawBackdrop(
        backdrop = backdrop,
        shape = shapeProvider ?: { shape },
        effects = {
            val k = condense()
            if (s.vibrancy) vibrancy()
            val blurPx = s.blur.toPx() * blurScale() * k
            if (evidenceId.isNotEmpty() && com.imsx3d.classy.diagnostics.GlassRenderDiagnostics.enabled) {
                com.imsx3d.classy.diagnostics.GlassRenderDiagnostics.effects[evidenceId] =
                    com.imsx3d.classy.diagnostics.GlassRenderDiagnostics.Render(material.key,
                        thickness.name, blurPx, s.whiteFogAlpha * effectAlpha() * k, density, System.nanoTime())
            }
            if (blurPx > 0.5f) blur(blurPx)
            if (material == ClassyMaterial.Frosted && opticalProbe != DropletProbe.PaddedBlur) padding = 0f
            if (material.refracts) {
                val r = refractionScale() * k
                if (refractionEffect != null) refractionEffect()
                else if (r > 0f) lens(s.refractionHeight.toPx() * r, s.refractionAmount.toPx() * r, s.depthEffect)
            }
        },
        highlight = {
            val a = s.highlightAlpha * effectAlpha() * condense() * highlightScale()
            if (a <= 0.001f) null
            else Highlight(width = s.highlightWidth, blurRadius = s.highlightWidth / 2f, alpha = a.coerceIn(0f, 1f))
        },
        shadow = {
            val a = effectAlpha() * condense()
            if (!shadowEnabled || shadowAlpha <= 0f || a <= 0.001f) null
            else {
                val avg = luminance?.average ?: Color.Unspecified
                val base = if (avg.isSpecified) lerp(Color.Black, avg, GlassLuminancePolicy.AMBIENT_SHADOW_MIX) else Color.Black
                com.kyant.backdrop.shadow.Shadow(
                    radius = shadowRadius,
                    offset = shadowOffset,
                    color = base.copy(alpha = shadowAlpha.coerceIn(0f, 1f)),
                    alpha = a.coerceIn(0f, 1f)
                )
            }
        },
        innerShadow = {
            val a = effectAlpha() * condense()
            if (!innerShadowEnabled || s.innerShadowAlpha <= 0f || a <= 0.001f) null
            else InnerShadow(
                radius = s.innerShadowRadius,
                color = Color.Black.copy(alpha = s.innerShadowAlpha.coerceIn(0f, 1f)),
                alpha = a.coerceIn(0f, 1f)
            )
        },
        layerBlock = combinedLayer,
        exportedBackdrop = surfaceExport,
        onDrawBackdrop = if (luminance == null) { draw -> draw() } else { draw ->
            draw()
            luminance.capture(this, draw)
        },
        onDrawSurface = {
            val boost = luminance?.tintScale ?: 1f
            val tint = (s.tintAlpha * tintScale() * boost).coerceIn(0f, 1f)
            if (tint > 0f) drawRect(surface.copy(alpha = tint))
            if (s.dimAlpha > 0f) drawRect(Color.Black.copy(alpha = s.dimAlpha))
            if (s.whiteFogAlpha > 0f) drawRect(Color.White.copy(alpha = s.whiteFogAlpha * effectAlpha() * condense()))
            if (s.outlineAlpha > 0f && s.outlineWidth.value > 0f) {
                drawOutline((shapeProvider?.invoke() ?: shape).createOutline(size, layoutDirection, this),
                    Color.White.copy(alpha = s.outlineAlpha * effectAlpha() * condense()),
                    style = Stroke(s.outlineWidth.toPx() * 2f))
            }
        },
        onDrawFront = front
    )
        .then(if (shapeProvider == null) Modifier.clip(shape) else Modifier.graphicsLayer {
            this.shape = shapeProvider()
            clip = true
        })
}

internal fun Modifier.classyNavigationExteriorLens(
    backdrop: Backdrop,
    shape: () -> Shape,
    effects: BackdropEffectScope.() -> Unit,
): Modifier = drawBackdrop(
    backdrop = backdrop,
    shape = shape,
    effects = effects,
    highlight = null,
    shadow = null,
)

internal fun Modifier.classyGlassSliderLens(
    track: LayerBackdrop,
    press: () -> Float,
    dark: Boolean,
): Modifier {
    val capsule = ClassyShapes.capsule
    val key = Color.Black.copy(alpha = if (dark) .38f else .26f)
    val returnLight = Color.White.copy(alpha = if (dark) .39f else .76f)
    return this.graphicsLayer {
        shape = capsule
        clip = true
        alpha = press()
    }.drawBackdrop(
        backdrop = track,
        shape = { capsule },
        effects = { lens(7.dp.toPx(), 2.dp.toPx() * press(), false) },
        highlight = null,
        shadow = null,
        onDrawFront = {
            val edge = 1.dp.toPx()
            if (size.minDimension > edge) {
                drawRoundRect(
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to key,
                        .40f to key.copy(alpha = 0f),
                        .58f to returnLight.copy(alpha = 0f),
                        1f to returnLight,
                        endY = size.height,
                    ),
                    topLeft = Offset(edge / 2f, edge / 2f),
                    size = androidx.compose.ui.geometry.Size(size.width - edge, size.height - edge),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius((size.minDimension - edge) / 2f),
                    style = Stroke(edge),
                )
            }
        },
    )
}

@Composable
fun Modifier.classyGlassDroplet(
    shape: Shape,
    press: () -> Float,
    glass: ClassyGlassState? = LocalClassyGlass.current,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    navigationOptics: NavigationGlassOptics = NavigationGlassOptics.Original,
    processedSurface: LayerBackdrop? = null,
    carrier: Color = ClassyTheme.colors.card,
    surfaceBounds: (() -> Rect)? = null,
    shapeProvider: (() -> Shape)? = null,
    solidFillOverride: (() -> Color)? = null,
): Modifier {
    val colors = ClassyTheme.colors
    val material = glass?.material ?: ClassyMaterial.Solid
    val motion = glass?.motion ?: GlassMotion()
    val content = processedSurface ?: glass?.backdrop
    val overlay = com.imsx3d.classy.ui.classy.sceneSelectionOverlay(glass)
        ?: if (material.samples) colors.accent.copy(alpha = motion.dropletRestTint) else colors.accentSoft
    val selection = com.imsx3d.classy.ui.theme.selectedSurfaceColors(carrier)
    val fillOverride = solidFillOverride?.takeIf { material == ClassyMaterial.Solid }
    if (material != ClassyMaterial.Liquid || content == null) return this
        .then(if (layerBlock == null) Modifier else Modifier.graphicsLayer(layerBlock))
        .then(if (shapeProvider == null && fillOverride == null) Modifier.background(selection.container, shape) else Modifier.drawWithCache {
            val outline = (shapeProvider?.invoke() ?: shape).createOutline(size, layoutDirection, this)
            onDrawBehind { drawOutline(outline, fillOverride?.invoke() ?: selection.container) }
        })
        .then(if (glass?.highContrast == true) Modifier.border(1.dp, if (glass.dark) Color.White else Color.Black, shape) else Modifier)
    val probe = LocalDropletProbe.current
    return this.drawBackdrop(
        backdrop = content,
        shape = shapeProvider ?: { shape },
        effects = {
            if (material.refracts && probe != DropletProbe.NoLens) {
                val p = press()
                val h = motion.dropletRestRefraction.toPx() +
                    (motion.dropletPressRefraction.toPx() - motion.dropletRestRefraction.toPx()) * p
                if (navigationOptics == NavigationGlassOptics.CompactRefraction) {
                    if(surfaceBounds==null) lens(minOf(h, 6.dp.toPx()), minOf(h * 1.2f, 8.dp.toPx()), true)
                    else navigationCapsuleLens(surfaceBounds(),minOf(h,6.dp.toPx()),minOf(h*1.2f,8.dp.toPx()),true)
                } else if(surfaceBounds==null) lens(h, h * 1.2f, true)
                else navigationCapsuleLens(surfaceBounds(),h,h*1.2f,true)
            }
        },
        highlight = null,
        shadow = if (!material.samples || probe == DropletProbe.NoShadow) null else {
            {
                val p = press()
                if (p <= 0.001f) null
                else com.kyant.backdrop.shadow.Shadow(radius = 16.dp, color = Color.Black.copy(alpha = 0.14f), alpha = p.coerceIn(0f, 1f))
            }
        },
        innerShadow = if (!material.samples || probe == DropletProbe.NoShadow) null else {
            {
                val p = press()
                if (p <= 0.001f) null
                else InnerShadow(radius = 8.dp * p, color = Color.Black.copy(alpha = 0.15f), alpha = p.coerceIn(0f, 1f))
            }
        },
        layerBlock = layerBlock,
        onDrawSurface = {
            val keep = if (material.samples) 1f - 0.8f * press().coerceIn(0f, 1f) else 1f
            drawRect(overlay, alpha = keep)
        },
        onDrawFront = {
            if (probe != DropletProbe.NoHighlight && glass?.dark != true) {
                val spec = checkNotNull(glass).spec(GlassThickness.Medium)
                val width = spec.highlightWidth.toPx()
                val inset = width / 2f
                val bounds=surfaceBounds?.invoke() ?: Rect(Offset.Zero,size)
                if (width > 0f) drawRoundRect(Color.White.copy(alpha = spec.highlightAlpha),
                    topLeft = bounds.topLeft+Offset(inset, inset), size = androidx.compose.ui.geometry.Size(
                        (bounds.width - width).coerceAtLeast(0f), (bounds.height - width).coerceAtLeast(0f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius((minOf(bounds.width,bounds.height) - width) / 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width))
            }
            if (glass?.highContrast == true) drawOutline((shapeProvider?.invoke() ?: shape).createOutline(size, layoutDirection, this),
                if (glass.dark) Color.White else Color.Black, style = Stroke(2.dp.toPx()))
        }
    )
}

fun Modifier.classyGlassLight(
    progress: () -> Float,
    center: (androidx.compose.ui.geometry.Size) -> androidx.compose.ui.geometry.Offset,
    motion: GlassMotion,
    enabled: Boolean = true
): Modifier = if (!enabled) this else this.drawWithContent {
    val p = progress()
    if (p > 0.001f) {
        val radius = size.minDimension * motion.lightRadius
        drawRect(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = (motion.lightAlpha * p).coerceIn(0f, 1f)), Color.Transparent),
                center = center(size),
                radius = radius.coerceAtLeast(1f)
            ),
            blendMode = androidx.compose.ui.graphics.BlendMode.Plus
        )
    }
    drawContent()
}

@Composable
internal fun rememberPowerSaveMode(): Boolean {
    val context = LocalContext.current
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    var powerSave by remember(power) { mutableStateOf(power?.isPowerSaveMode == true) }
    DisposableEffect(context, power) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) { powerSave = power?.isPowerSaveMode == true }
        }
        ContextCompat.registerReceiver(
            context, receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        powerSave = power?.isPowerSaveMode == true
    }
    return powerSave
}

@Composable
internal fun rememberSystemReducedMotion(): Boolean = rememberSystemReducedMotion { resolver ->
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
}

@Composable
internal fun rememberSystemReducedMotion(readScale: (ContentResolver) -> Float): Boolean =
    rememberGlassSetting(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)) {
        readScale(it) == 0f
    }

@Composable
internal fun rememberSystemHighContrast(): Boolean {
    val key = "high_text_contrast_enabled"
    return rememberGlassSetting(Settings.Secure.getUriFor(key)) { Settings.Secure.getInt(it, key, 0) != 0 }
}

@Composable
private fun rememberGlassSetting(uri: Uri, read: (ContentResolver) -> Boolean): Boolean {
    val resolver = LocalContext.current.contentResolver
    var enabled by remember(resolver, uri) { mutableStateOf(read(resolver)) }
    val currentRead by androidx.compose.runtime.rememberUpdatedState(read)
    DisposableEffect(resolver, uri) {
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { enabled = currentRead(resolver) }
        }
        resolver.registerContentObserver(uri, false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    // Either flag disables the live navigation backdrop. Recheck after missed background notifications.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { enabled = currentRead(resolver) }
    return enabled
}
