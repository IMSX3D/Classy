package com.imsx3d.classy.ui.classy.background

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

internal data class SceneTextChoice(val ink: Int,val rawMinimum: Float,val haloAlpha: Float)

internal fun chooseProductionSceneText(pixels: IntArray, weekList: Boolean = false, axis: Boolean = false): SceneTextChoice {
    require(pixels.isNotEmpty())
    val ink = listOf(0xff000000.toInt(),0xffffffff.toInt()).maxBy { c -> pixels.minOf { BackgroundContrast.ratio(c,it) } }
    val raw = pixels.minOf { BackgroundContrast.ratio(ink,it) }
    val halo = if(ink == -1) 0xff000000.toInt() else -1
    val smallText = weekList || axis
    val target = when { axis -> 7f; weekList -> 5.5f; else -> 5f }
    val rawThreshold = if (smallText) target else 4.5f
    val coverage = if (smallText) .6f else .7f
    val needed = if(raw >= rawThreshold) 0f else (0..100).first { step -> pixels.all {
        BackgroundContrast.ratio(ink,BackgroundContrast.over(halo,step/100f,it)) >= target
    } }/100f
    return SceneTextChoice(ink,raw,(needed/coverage).coerceAtMost(.98f))
}

internal val LocalSceneTextEvidence = staticCompositionLocalOf<String?> { null }
internal val LocalSceneTextScrolling = staticCompositionLocalOf<() -> Boolean> { { false } }
internal data class ProductionTextRecord(val bounds: Rect,val choice: SceneTextChoice,val shadow: Shadow,
    val carrier: Int = 0)
internal object ProductionTextDiagnostics {
    @Volatile var enabled = false
    val units = java.util.concurrent.ConcurrentHashMap<String,ProductionTextRecord>()
    val samplingAreas = java.util.concurrent.ConcurrentHashMap<String,Rect>()
    val scans = java.util.concurrent.atomic.AtomicInteger()
    val positions = java.util.concurrent.atomic.AtomicInteger()
    val pending = java.util.concurrent.atomic.AtomicInteger()
}

@Composable
internal fun rememberProductionSceneText(region: String, carrier: Color = Color.Transparent): SceneTextPaint? {
    if(!com.imsx3d.classy.ui.component.LocalScheduleBackground.current) return null
    val reporting=LocalBackgroundLayoutReporting.current
    if(!reporting() && LocalBackgroundLayout.current?.stationary != true) return null
    val raster=LocalBackgroundReading.current ?: return null
    val layout=LocalBackgroundLayout.current ?: return null
    val root=layout.bounds ?: return null
    val key=layout.rasterKey ?: return null
    if (layout.stationary) return rememberStationarySceneText(region,carrier,raster,layout,root,key)
    var bounds by remember(region) { mutableStateOf<Rect?>(null) }
    val carrierArgb=carrier.toArgb()
    val scrolling = LocalSceneTextScrolling.current
    val choice by produceState<SceneTextChoice?>(null,raster.measurement,key.page,raster.appliedVeil,carrierArgb,scrolling) {
        snapshotFlow { if (scrolling()) null else bounds?.let { sceneTextRegion(region,it,root) } }
            .distinctUntilChanged().collectLatest { area ->
            if (area != null) {
                delay(80)
                value=withContext(Dispatchers.Default) {
                    ProductionSceneTextCache.get(raster,area,key.page,carrierArgb,
                        region.startsWith("weeklist."),region.startsWith("axis."))
                }
            }
        }
    }
    val c=choice
    val shadow=productionSceneShadow(c,key)
    if(ProductionTextDiagnostics.enabled && c!=null && bounds!=null) SideEffect {
        ProductionTextDiagnostics.units[region]=ProductionTextRecord(bounds!!,c,shadow,carrierArgb)
    }
    val mode=LocalSceneTextEvidence.current
    val ink=productionSceneInk(c,shadow,mode)
    return SceneTextPaint(ink,remember(region,reporting) { Modifier.onGloballyPositioned {
        if(reporting()) bounds=it.boundsInRoot()
    } })
}

@Composable
private fun rememberStationarySceneText(region: String, carrier: Color, raster: BackgroundRaster,
    layout: BackgroundLayout, root: Rect, key: BackgroundRasterKey): SceneTextPaint {
    var measured by remember(layout, region) { mutableStateOf(layout.textPlacement(region)) }
    val title = layout.title
    val days = layout.days
    val axis = layout.axis
    val collapsedHeight = layout.collapsedHeaderHeight
    val area = remember(layout,region,root,measured,title,days,axis,collapsedHeight) {
        measured?.let { bounds -> layout.textArea(region,bounds)?.let { envelope ->
            if (ProductionTextDiagnostics.enabled) ProductionTextDiagnostics.samplingAreas[region] = envelope
            sceneTextRegion(if(region.startsWith("axis.")) "axis" else region,envelope,root)
        } }
    }
    val carrierArgb = carrier.toArgb()
    val choice by produceState<SceneTextChoice?>(null,raster.measurement,key.page,raster.appliedVeil,carrierArgb,area) {
        val sweep = area
        if (sweep != null) {
            val tracked = ProductionTextDiagnostics.enabled
            if (tracked) ProductionTextDiagnostics.pending.incrementAndGet()
            try {
                value = withContext(Dispatchers.Default) {
                    ProductionSceneTextCache.get(raster,sweep,key.page,carrierArgb,
                        region.startsWith("weeklist."),region.startsWith("axis."))
                }
            } finally {
                if (tracked) ProductionTextDiagnostics.pending.decrementAndGet()
            }
        }
    }
    val c = choice
    val shadow=productionSceneShadow(c,key)
    val ink=productionSceneInk(c,shadow,LocalSceneTextEvidence.current)
    if (ProductionTextDiagnostics.enabled && c != null && measured != null) SideEffect {
        val bounds = ProductionTextDiagnostics.units[region]?.bounds ?: measured!!
        ProductionTextDiagnostics.units[region] = ProductionTextRecord(bounds,c,shadow,carrierArgb)
    }
    val currentChoice by rememberUpdatedState(c)
    val currentShadow by rememberUpdatedState(shadow)
    val modifier = remember(layout,region,root) { Modifier.onPlaced { coordinates ->
        if (measured == null) {
            measured = Rect(coordinates.localToRoot(Offset.Zero),
                androidx.compose.ui.geometry.Size(coordinates.size.width.toFloat(),coordinates.size.height.toFloat()))
            layout.rememberTextPlacement(region,checkNotNull(measured))
            if(ProductionTextDiagnostics.enabled) ProductionTextDiagnostics.positions.incrementAndGet()
        }
    } }
    val observed = if (!ProductionTextDiagnostics.enabled) modifier else modifier.onGloballyPositioned {
        val current = currentChoice
        if (current != null) ProductionTextDiagnostics.units[region] =
            ProductionTextRecord(it.boundsInRoot(),current,currentShadow,carrierArgb)
    }
    return SceneTextPaint(ink,observed)
}

internal fun sceneTextCarrierOver(background: Int, carrier: Int): Int =
    BackgroundContrast.over(carrier, ((carrier ushr 24) and 255)/255f, background)

private object ProductionSceneTextCache {
    private data class Key(val source: IntArray,val x0: Int,val y0: Int,val x1: Int,val y1: Int,val page: Int,val veil: Float,val carrier: Int,val weekList: Boolean,val axis: Boolean)
    private val values=object : LinkedHashMap<Key,SceneTextChoice>(256,.75f,true) {}
    @Synchronized fun get(raster: BackgroundRaster,area: InkRegion,page: Int,carrier: Int,weekList: Boolean,axis: Boolean): SceneTextChoice {
        val x0=(area.x0*raster.mw).toInt().coerceIn(0,raster.mw-1)
        val x1=(area.x1*raster.mw).toInt().coerceIn(x0+1,raster.mw)
        val y0=(area.y0*raster.mh).toInt().coerceIn(0,raster.mh-1)
        val y1=(area.y1*raster.mh).toInt().coerceIn(y0+1,raster.mh)
        val k=Key(raster.measurement,x0,y0,x1,y1,page,raster.appliedVeil,carrier,weekList,axis)
        return values[k] ?: run {
            if (ProductionTextDiagnostics.enabled) ProductionTextDiagnostics.scans.incrementAndGet()
            val samples=IntArray((x1-x0)*(y1-y0)) { i -> sceneTextCarrierOver(
                BackgroundContrast.over(page,raster.appliedVeil,
                    raster.measurement[(y0+i/(x1-x0))*raster.mw+x0+i%(x1-x0)]),carrier) }
            val result=chooseProductionSceneText(samples,weekList,axis)
            values[k]=result
            while(values.size>256 || values.keys.sumOf { it.source.size.toLong()*4 }>16*1024*1024L) values.remove(values.keys.first())
            result
        }
    }
}

private fun productionSceneShadow(c: SceneTextChoice?,key: BackgroundRasterKey): Shadow {
    return if(c==null || c.haloAlpha==0f) Shadow.None else Shadow(
        (if(c.ink == -1) Color.Black else Color.White).copy(alpha=c.haloAlpha),Offset.Zero,.2f*key.geometry.density)
}

private fun productionSceneInk(c: SceneTextChoice?,shadow: Shadow,mode: String?): SceneInk? {
    return c?.let {
        when(mode) {
            "bare" -> SceneInk(Color.Transparent,Shadow.None)
            "black" -> SceneInk(Color.Black,Shadow.None)
            "white" -> SceneInk(Color.White,Shadow.None)
            "shadow" -> SceneInk(Color.Transparent,shadow)
            "faint" -> SceneInk(Color(it.ink).copy(alpha=1f/255f),shadow)
            else -> SceneInk(Color(it.ink),shadow)
        }
    }
}
