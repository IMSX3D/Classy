package com.imsx3d.classy.ui.component

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shadow
import com.imsx3d.classy.ui.classy.background.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class NeutralMarkerPaint(val overlay: Color,val ink: Color,val surfaces: List<Color>)

@Composable
internal fun rememberNeutralMarkerPaint(dark: Boolean, page: Color, region: String): Pair<NeutralMarkerPaint,Modifier> {
    val raster=LocalBackgroundReading.current
    val layout=LocalBackgroundLayout.current
    val root=layout?.bounds
    val key=layout?.rasterKey
    var bounds by remember(layout,region) { mutableStateOf(layout?.textPlacement(region)) }
    val base=if(dark) .20f else .14f
    val fallback=remember(page,base) { neutralMarkerPaint(intArrayOf(page.toArgb()),base) }
    val area=if(root!=null && bounds!=null) {
        val sweep=if(layout?.stationary==true) layout.textArea(region,bounds!!) else bounds
        sweep?.let { sceneTextRegion(region,it,root) }
    } else null
    val paint by produceState(fallback,raster,key,area,page,base) {
        if(raster==null || key==null || area==null) value=fallback else {
            val tracked=ProductionTextDiagnostics.enabled
            if(tracked) ProductionTextDiagnostics.pending.incrementAndGet()
            try { value=withContext(Dispatchers.Default) {
                NeutralMarkerPaintCache.get(raster,area,key.page,base)
            } } finally { if(tracked) ProductionTextDiagnostics.pending.decrementAndGet() }
        }
    }
    if(ProductionTextDiagnostics.enabled && bounds!=null && area!=null) SideEffect {
        ProductionTextDiagnostics.units[region]=ProductionTextRecord(bounds!!,
            SceneTextChoice(paint.ink.toArgb(),paint.surfaces.minOf {
                BackgroundContrast.ratio(paint.ink.toArgb(),it.toArgb()) },0f),Shadow.None,paint.overlay.toArgb())
    }
    val placement=remember(layout,region) { Modifier.onPlaced {
        if(bounds==null) {
            bounds=Rect(it.localToRoot(Offset.Zero),Size(it.size.width.toFloat(),it.size.height.toFloat()))
            layout?.rememberTextPlacement(region,checkNotNull(bounds))
            if(ProductionTextDiagnostics.enabled) ProductionTextDiagnostics.positions.incrementAndGet()
        }
    } }
    val currentPaint by rememberUpdatedState(paint)
    val observed=if(!ProductionTextDiagnostics.enabled) placement else placement.onGloballyPositioned {
        val p=currentPaint
        ProductionTextDiagnostics.units[region]=ProductionTextRecord(it.boundsInRoot(),
            SceneTextChoice(p.ink.toArgb(),p.surfaces.minOf { surface ->
                BackgroundContrast.ratio(p.ink.toArgb(),surface.toArgb()) },0f),Shadow.None,p.overlay.toArgb())
    }
    return paint to if(layout?.stationary==true) observed else
        remember(layout,region) { Modifier.onGloballyPositioned { bounds=it.boundsInRoot() } }
}

private object NeutralMarkerPaintCache {
    private data class Key(val source:IntArray,val area:InkRegion,val page:Int,val veil:Float,val base:Float)
    private val values=object : LinkedHashMap<Key,NeutralMarkerPaint>(16,.75f,true) {}
    @Synchronized fun get(raster:BackgroundRaster,area:InkRegion,page:Int,base:Float):NeutralMarkerPaint {
        val key=Key(raster.measurement,area,page,raster.appliedVeil,base)
        return values[key] ?: run {
            if(ProductionTextDiagnostics.enabled) ProductionTextDiagnostics.scans.incrementAndGet()
            val x0=(area.x0*raster.mw).toInt().coerceIn(0,raster.mw-1)
            val x1=(area.x1*raster.mw).toInt().coerceIn(x0+1,raster.mw)
            val y0=(area.y0*raster.mh).toInt().coerceIn(0,raster.mh-1)
            val y1=(area.y1*raster.mh).toInt().coerceIn(y0+1,raster.mh)
            val samples=IntArray((x1-x0)*(y1-y0)) { i -> BackgroundContrast.over(page,raster.appliedVeil,
                raster.measurement[(y0+i/(x1-x0))*raster.mw+x0+i%(x1-x0)]) }
            neutralMarkerPaint(samples,base).also { result ->
                values[key]=result
                while(values.size>16 || values.keys.sumOf { it.source.size.toLong()*4 }>16*1024*1024L)
                    values.remove(values.keys.first())
            }
        }
    }
}

internal fun neutralMarkerPaint(backgrounds: IntArray, base: Float): NeutralMarkerPaint {
    for(percent in (base*100).toInt()..75) {
        val alpha=percent/100f
        val surfaces=backgrounds.map { BackgroundContrast.over(0xff000000.toInt(),alpha,it) }.distinct()
        val ink=listOf(0xff000000.toInt(),0xffffffff.toInt()).maxBy { c -> surfaces.minOf { BackgroundContrast.ratio(c,it) } }
        if(surfaces.all { BackgroundContrast.ratio(ink,it)>=4.6f })
            return NeutralMarkerPaint(Color.Black.copy(alpha=alpha),Color(ink),surfaces.map(::Color))
    }
    error("75% black marker always supports white text")
}
