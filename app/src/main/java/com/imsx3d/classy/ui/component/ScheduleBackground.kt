package com.imsx3d.classy.ui.component

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import com.imsx3d.classy.data.BackgroundAdjustments
import com.imsx3d.classy.data.BackgroundSoftening
import java.io.File
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.imsx3d.classy.R
import com.imsx3d.classy.data.ScheduleBackgroundStore
import kotlinx.coroutines.launch
import com.imsx3d.classy.ui.classy.glass.*
import com.imsx3d.classy.ui.classy.background.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.imsx3d.classy.ui.screen.studio.StudioPreferences
import com.imsx3d.classy.ui.classy.ClassyMotion

val LocalScheduleBackground = staticCompositionLocalOf { false }
private class ScheduleImageSource(val layer: com.kyant.backdrop.backdrops.LayerBackdrop) {
    var ready by mutableStateOf<Any?>(null)
    var shown = false
}
private val LocalScheduleImageSource = staticCompositionLocalOf<ScheduleImageSource?> { null }
private val LocalSchedulePilotLayer = compositionLocalOf<com.kyant.backdrop.backdrops.LayerBackdrop?> { null }

@Composable
fun ScheduleBackground(
    captureForHeader: Boolean = false,
    paintBackground: Boolean = true,
    layoutIdentity: Any? = null,
    draftImageGeneration: Any? = null,
    onDraftImageSettled: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    com.imsx3d.classy.util.NavigationTrace.begin("ScheduleBackground.compose")
    val context = LocalContext.current
    val revision by ScheduleBackgroundStore.revision.collectAsState()
    val draft = LocalBackgroundDraft.current
    val settings = draft?.settings ?: remember(revision) { ScheduleBackgroundPreferences.read(context) }
    val imageSettings = draft?.image ?: remember(revision) { ImageBackgroundPreferences.read(context) }
    val draftImage = draft?.imageSource
    val file = remember(context, revision, draftImage) {
        if (draftImage == null) StudioPreferences.activeImage(context)
        else ScheduleBackgroundStore.resolveImage(context, draftImage.reference)
    }
    val hasBackground = settings.mode != BackgroundMode.None && (settings.mode != BackgroundMode.Image || file != null)
    if (onDraftImageSettled != null && (settings.mode != BackgroundMode.Image || file == null)) {
        LaunchedEffect(settings.mode, draftImage, draftImageGeneration) { onDraftImageSettled() }
    }
    val inheritedLayout = LocalBackgroundLayout.current
    val scene = LocalScheduleScenePreview.current
    val density = LocalDensity.current
    val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val ownLayout = remember(layoutIdentity, window, density.density, density.fontScale, scene) {
        BackgroundLayout(stationary = scene == null)
    }
    val layout = inheritedLayout ?: ownLayout
    val staticPixels = scene == null && (settings.mode == BackgroundMode.None ||
        settings.mode == BackgroundMode.Image && imageSettings.look.veil == 0f)
    // The editor needs real ink bands even before the user applies a veil.
    val measureImageContrast = draft != null && inheritedLayout != null && settings.mode == BackgroundMode.Image
    val geometry = if (staticPixels && !measureImageContrast) layout.staticGeometry(density.density) else layout.geometry(density.density)
    val colors = com.imsx3d.classy.ui.classy.ClassyTheme.colors
    val dark = com.nevoit.glasense.theme.GlasenseTheme.darkTheme
    val surface = MaterialTheme.colorScheme.surface
    val skin = com.imsx3d.classy.util.AppPrefs.getCourseAppearance(context)
    val rasterKey = geometry?.let { BackgroundRasterKey(settings,imageSettings,it,dark,colors.page.toArgb(),
        colors.contentPrimary.toArgb(),surface.toArgb(),com.imsx3d.classy.ui.classy.mesh.MeshRender.oklchHue(
            colors.accent.red,colors.accent.green,colors.accent.blue),skin,file?.absolutePath,
        file?.let { "${it.lastModified()}-${it.length()}" }.orEmpty(),
        (if(com.imsx3d.classy.BuildConfig.DEBUG) LocalDebugBackgroundBleed.current ?: true else true) && BackgroundBleedPreview.supported(settings),
        if(com.imsx3d.classy.BuildConfig.DEBUG) LocalDebugOrganicThird.current ?: true else true,
        LocalCourseBackingChromaReview.current ?: COURSE_BACKING_CHROMA) }
    val visible = LocalMainTabVisible.current
    val prepareRaster = visible || staticPixels
    val prepared by produceState<Pair<BackgroundRasterKey,BackgroundRaster>?>(null,rasterKey,prepareRaster,scene) {
        if (prepareRaster && rasterKey != null)
            value = rasterKey to (scene?.prepare(rasterKey) ?: BackgroundRasterCache.get(rasterKey))
    }
    val raster = prepared?.takeIf { it.first == rasterKey }?.second
    val chrome = LocalScheduleChrome.current
    val usesSceneAccent = com.imsx3d.classy.ui.classy.LocalSceneAccent.current != null
    if (captureForHeader && chrome != null) SideEffect {
        if (visible && usesSceneAccent) chrome.accentBackground = layout
        else if (chrome.accentBackground === layout) chrome.accentBackground = null
    }
    if (captureForHeader || inheritedLayout == null) SideEffect {
        layout.rasterKey = rasterKey
        layout.raster = raster
        if (rasterKey != null && raster != null) BackgroundDiagnostics.current = rasterKey to raster
    }
    val glass = LocalClassyGlass.current
    val ownedImageLayer = if (captureForHeader && hasBackground) {
        key(file?.absolutePath, file?.lastModified(), file?.length()) { rememberGlassLayer() }
    } else null
    val imageSource = if (ownedImageLayer != null) remember(ownedImageLayer, file, file?.lastModified(), file?.length()) {
        ScheduleImageSource(ownedImageLayer)
    } else if (!captureForHeader) LocalScheduleImageSource.current else null
    val imageLayer = imageSource?.layer
    val headerBackdrop = imageLayer ?: if (captureForHeader) rememberGlassPageBackdrop() else null
    val samplesPublicly = glass?.material?.samples == true
    val requestedPilot = LocalCompactLiquidPhotoCapture.current
    var settledDraftPhoto by remember(imageSource) { mutableStateOf<String?>(null) }
    val studioDraft = draft != null && onDraftImageSettled != null
    val pilot = requestedPilot?.takeIf {
        it.viewport == window && staticPixels && settings.mode == BackgroundMode.Image && file != null &&
            imageSettings.look.blur == 0f && (studioDraft || (draft == null && onDraftImageSettled == null))
    }
    val pilotLayer = if (captureForHeader) {
        if (pilot == null) null else if (samplesPublicly) imageLayer else rememberGlassLayer()
    } else if (pilot != null) LocalSchedulePilotLayer.current else null
    val readyImage = imageSource?.ready
    val tabDrawn = LocalMainTabDrawn.current
    val draftSettled = studioDraft && settledDraftPhoto != null && settledDraftPhoto == file?.name
    var photoBounds by remember(pilot, pilotLayer, layout, paintBackground) { mutableStateOf<Rect?>(null) }
    var retainedDraftPhoto by remember(pilot, pilotLayer, paintBackground) { mutableStateOf(false) }
    if (paintBackground && pilot != null && draftSettled && readyImage != null) {
        SideEffect { retainedDraftPhoto = true }
    }
    val photoSource = if (paintBackground && pilot != null && pilotLayer != null &&
        (readyImage != null || (studioDraft && retainedDraftPhoto))) {
        val look = imageSettings.look.bounded()
        val previewMixing = studioDraft && retainedDraftPhoto && !draftSettled
        val sourceSurfaces = remember(surface, look.visibility, look.vignette, previewMixing) {
            if (previewMixing) CompactLiquidNavigationPolicy.endpointColors
            else CompactLiquidNavigationPolicy.sourceSurfaces(surface, look.visibility, look.vignette)
        }
        val bounds = photoBounds
        val reference = remember(raster, bounds, readyImage, studioDraft, draftSettled) {
            if (raster?.hasPhotoMeasurement == true && bounds != null && readyImage != null &&
                (!studioDraft || draftSettled) && bounds.width.toInt() == geometry?.width &&
                bounds.height.toInt() == geometry.height) {
                CompactPhotoReference(raster.measurement, raster.mw, raster.mh, bounds)
            } else null
        }
        val token = if (studioDraft) {
            remember(pilot, pilotLayer, rasterKey, readyImage, sourceSurfaces, reference, tabDrawn, draftSettled) { Any() }
        } else {
            remember(pilot, pilotLayer, readyImage) { Any() }
        }
        DisposableEffect(pilot, token) {
            onDispose { pilot.clear(token) }
        }
        SideEffect {
            if (studioDraft || reference != null) pilot.prepare(token, sourceSurfaces, reference)
        }
        token
    } else null
    val recordBounds = photoBounds
    val recording = photoSource?.takeIf {
        readyImage != null && recordBounds != null &&
            if (studioDraft) tabDrawn && raster != null && draftSettled
            else raster?.hasPhotoMeasurement == true || pilot?.isPublished(it) == true
    }
    val photoPlacement = if (pilot != null) Modifier.onGloballyPositioned {
        val bounds = it.boundsInRoot()
        if (photoBounds != bounds && recording != null) pilot.clearFrame(recording)
        photoBounds = bounds
    } else Modifier
    val pilotModifier = if (recording != null && pilot != null && recordBounds != null) {
        DisposableEffect(pilot, recording) { onDispose { pilot.clearFrame(recording) } }
        Modifier.graphicsLayer { }
            .drawWithContent {
                drawContent()
                if (photoBounds == recordBounds) pilot.publish(recording, requireNotNull(pilotLayer), recordBounds)
            }
    } else Modifier
    val luminanceSource = remember(settings, imageSettings, rasterKey, raster, dark, window, layout, imageSource?.ready) {
        Any()
    }
    val preparation = LocalMainTabDrawPreparation.current
    DisposableEffect(preparation, luminanceSource, recording.takeUnless { studioDraft }) {
        preparation?.request()
        onDispose { }
    }
    if (captureForHeader && chrome != null) {
        val staticSource = if (staticPixels && hasBackground && raster != null &&
            (settings.mode != BackgroundMode.Image || imageSource?.ready != null) && headerBackdrop != null)
            remember(headerBackdrop, luminanceSource) { ScheduleChromeState.StaticHeaderSource(headerBackdrop, luminanceSource) }
            else null
        SideEffect { chrome.staticHeaderSource = staticSource }
        DisposableEffect(chrome, headerBackdrop) { onDispose {
            if (chrome.staticHeaderSource?.backdrop === headerBackdrop) chrome.staticHeaderSource = null
        } }
    }
    Box(Modifier.fillMaxSize().onPlaced { if(captureForHeader || inheritedLayout == null) layout.bounds = it.boundsInRoot() }) {
        if (paintBackground && hasBackground) {
            val activeLayer = if (samplesPublicly) imageLayer else pilotLayer?.takeIf { recording != null }
            val showPhoto = when {
                pilot == null || imageSource == null -> true
                studioDraft -> imageSource.shown || retainedDraftPhoto ||
                    (photoSource != null && raster != null && pilot.isPrepared(photoSource))
                raster?.hasPhotoMeasurement == false -> true
                else -> recording != null && pilot.isPublished(recording)
            }
            if (showPhoto && readyImage != null && imageSource != null) SideEffect { imageSource.shown = true }
            val visiblePhoto = when {
                showPhoto -> Modifier
                recording != null && !studioDraft -> Modifier.graphicsLayer { alpha = 0f }
                else -> Modifier.drawWithContent { }
            }
            val imageModifier = if (activeLayer != null) Modifier.matchParentSize().then(photoPlacement)
                .then(visiblePhoto).then(pilotModifier).glassLayer(activeLayer)
                .then(if (samplesPublicly) Modifier.background(com.imsx3d.classy.ui.classy.ClassyTheme.colors.page) else Modifier)
                else Modifier.matchParentSize().then(photoPlacement).then(visiblePhoto)
            Box(imageModifier) {
                if(scene == null && settings.mode == BackgroundMode.Image && file != null) {
                    val onReady: (Any) -> Unit = { if (imageSource?.ready !== it) imageSource?.ready = it }
                    if (onDraftImageSettled == null) {
                        ImageBackgroundLayer(file, imageSettings, surface, Modifier.matchParentSize(), onReady = onReady)
                    } else StudioImageLayer(file, imageSource, imageSettings, surface, glass?.reducedMotion == true,
                        Modifier.matchParentSize(), onReady, draftImageGeneration) {
                        settledDraftPhoto = file.name
                        onDraftImageSettled()
                    }
                } else prepared?.second?.image?.let { image ->
                    Canvas(Modifier.matchParentSize()) {
                        drawImage(image,dstSize=IntSize(size.width.roundToInt(),size.height.roundToInt()),filterQuality=FilterQuality.High)
                    }
                }
                prepared?.second?.veil?.let { veil -> Canvas(Modifier.matchParentSize()) {
                    drawImage(veil,dstSize=IntSize(size.width.roundToInt(),size.height.roundToInt()),filterQuality=FilterQuality.High)
                } }
            }
        }
        CompositionLocalProvider(LocalScheduleBackground provides hasBackground, LocalBackgroundLayout provides layout,
            LocalBackgroundReading provides raster) {
            if (captureForHeader) CompositionLocalProvider(
                LocalClassyHeaderBackdrop provides headerBackdrop,
                LocalGlassLuminanceSource provides luminanceSource,
                LocalScheduleImageSource provides imageSource,
                LocalSchedulePilotLayer provides pilotLayer,
                content = content)
            else content()
        }
    }
    com.imsx3d.classy.util.NavigationTrace.end()
}

@Composable
private fun StudioImageLayer(file: File, imageEpoch: Any?, settings: ImageBackgroundSettings, surface: androidx.compose.ui.graphics.Color,
    reducedMotion: Boolean, modifier: Modifier, onReady: (Any) -> Unit, generation: Any?, onSettled: () -> Unit) {
    var lastShown by remember { mutableStateOf<Pair<File, ImageBackgroundSettings>?>(null) }
    val currentSettings by rememberUpdatedState(settings)
    val opacity = remember(file, imageEpoch) { Animatable(0f) }
    var ready by remember(file, imageEpoch) { mutableStateOf<Any?>(null) }
    val previous = lastShown?.takeUnless { it.first == file }
    SideEffect {
        if (lastShown?.first == file && lastShown?.second != settings) lastShown = file to settings
        ready?.let(onReady)
    }
    LaunchedEffect(file, imageEpoch, ready != null, reducedMotion, generation) {
        if (ready != null) {
            if (previous == null || reducedMotion) opacity.snapTo(1f)
            else opacity.animateTo(1f, ClassyMotion.lift.spec())
            lastShown = file to currentSettings
        }
    }
    val settled = ready != null && lastShown?.first == file && previous == null
    LaunchedEffect(file, imageEpoch, generation, settled) {
        if (settled) onSettled()
    }
    Box(modifier) {
        listOfNotNull(previous?.first, file).forEach { layer ->
            key(layer) {
                val active = layer == file
                val layerModifier = Modifier.matchParentSize()
                ImageBackgroundLayer(layer, if (active) settings else requireNotNull(previous).second, surface,
                    if (active) layerModifier.graphicsLayer { alpha = opacity.value } else layerModifier,
                    onReady = if (active) ({ ready = it }) else null)
            }
        }
    }
}

@Composable
fun ScheduleBackgroundSettings(onOpen: () -> Unit = {}) {
    SettingsGroupCard {
        SettingsGroupRow(title = stringResource(R.string.background_title), onClick = onOpen,
            trailing = { Text(stringResource(R.string.bg_open),color=MaterialTheme.colorScheme.primary) })
    }
}
@Composable
internal fun BackgroundAdjustmentControls(
    value: BackgroundAdjustments,
    onChange: (BackgroundAdjustments) -> Unit,
    onFinished: () -> Unit,
    onReset: () -> Unit,
    onExplicitBlurChange: ((Float) -> Unit)? = null,
    enabled: Boolean = true,
) {
    SettingsSliderRow(stringResource(R.string.background_visibility), "${(value.visibility * 100).roundToInt()}%",
        value.visibility, { onChange(value.copy(visibility = it)) }, 0f..1f, onValueChangeFinished = onFinished,enabled=enabled)
    SettingsSliderRow(stringResource(R.string.background_softness), "${(value.softness * 100).roundToInt()}%",
        value.softness, { onChange(value.copy(softness = it)); onExplicitBlurChange?.invoke(it) }, 0f..1f, onValueChangeFinished = onFinished,enabled=enabled)
    SettingsSliderRow(stringResource(R.string.background_saturation), "${(value.saturation * 100).roundToInt()}%",
        value.saturation, { onChange(value.copy(saturation = it)) }, 0f..1.5f, onValueChangeFinished = onFinished,enabled=enabled)
    SupportingText(stringResource(R.string.background_position_hint), Modifier.padding(horizontal = 16.dp))
    SettingsSliderRow(stringResource(R.string.background_horizontal), "${(value.horizontal * 100).roundToInt()}%",
        value.horizontal, { onChange(value.copy(horizontal = it)) }, 0f..1f, onValueChangeFinished = onFinished,enabled=enabled)
    SettingsSliderRow(stringResource(R.string.background_vertical), "${(value.vertical * 100).roundToInt()}%",
        value.vertical, { onChange(value.copy(vertical = it)) }, 0f..1f, onValueChangeFinished = onFinished,enabled=enabled)
    TextButton(onClick = onReset,enabled=enabled) { Text(stringResource(R.string.background_reset)) }
}
