package com.imsx3d.classy.ui.classy.background

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.util.hct.Hct
import kotlin.math.sqrt

internal val LocalDebugBackgroundBleed = staticCompositionLocalOf<Boolean?> { null }
internal val LocalDebugOrganicThird = staticCompositionLocalOf<Boolean?> { null }

internal object BackgroundBleedPreview {
    fun supported(s: ScheduleBackgroundSettings) = s.mode == BackgroundMode.Image ||
        (s.mode == BackgroundMode.Mesh && s.meshKey == "aurora") || s.mode == BackgroundMode.Style

    fun field(source: IntArray, w: Int, h: Int, k: BackgroundRasterKey): IntArray {
        if(k.organicThird && k.settings.mode==BackgroundMode.Style && k.settings.style.style==BackgroundStyle.Blobs)
            return OrganicBackgroundField.apply(source,w,h,k)
        val mesh = k.settings.mode == BackgroundMode.Mesh
        val hue = if(mesh) 280.0 else when(k.settings.style.style) {
            BackgroundStyle.Memphis -> 350.0
            BackgroundStyle.Paper -> 220.0
            BackgroundStyle.Blobs -> 275.0
            BackgroundStyle.Contour -> 180.0
            BackgroundStyle.Retro -> if(k.dark) 350.0 else 25.0
            BackgroundStyle.Halftone, BackgroundStyle.Bokeh ->
                java.util.Random(k.settings.style.seed*7919L+k.settings.style.style.artSeedId*31L).nextDouble()*360.0
        }
        val chromaScale = if (mesh) 1.0 else 9.0 / 17.0
        val top = Hct.from(hue,(if(k.dark) 13.0 else 17.0)*chromaScale,if(k.dark) 20.0 else 88.0).toInt()
        val bottom = Hct.from(hue+12,(if(k.dark) 12.0 else 15.0)*chromaScale,if(k.dark) 21.0 else 89.0).toInt()
        val page = StyleArt.page(k.dark).toArgb()
        val protected = k.geometry.regions.map {
            if (it.name == "header") it.copy(x0=0f,y0=0f,x1=1f) else it
        } + k.geometry.occupied
        val mask = BackgroundProtection.mask(w,h,k.geometry,protected)
        return IntArray(w*h) { i ->
            val x=(i%w+.5f)/w;val y=(i/w+.5f)/h
            val base=BackgroundContrast.over(bottom,y,top)
            if(mesh) BackgroundContrast.over(source[i],.10f,base)
            else {
                fun channel(c: Int,s: Int)=(c shr s) and 255
                val dr=channel(source[i],16)-channel(page,16)
                val dg=channel(source[i],8)-channel(page,8)
                val db=channel(source[i],0)-channel(page,0)
                val colourDistance=sqrt((dr*dr+dg*dg+db*db).toFloat())
                val mark=(colourDistance/18f).coerceIn(0f,1f)
                BackgroundContrast.over(source[i],(1f-mask[i])*mark,base)
            }
        }
    }
}
