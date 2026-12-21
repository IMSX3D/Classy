package com.imsx3d.classy.ui.classy.background

import androidx.compose.ui.graphics.toArgb
import com.imsx3d.classy.util.hct.Hct
import kotlin.math.ceil

internal object OrganicBackgroundField {
    fun apply(source: IntArray, w: Int, h: Int, key: BackgroundRasterKey): IntArray {
        require(source.size == w*h)
        val g = key.geometry
        val feather = 24f*g.density
        var mask = BackgroundProtection.mask(w,h,g,g.occupied)
        val out=if(g.occupied.isEmpty()) source.copyOf() else {
            val soft=box(source,w,h,ceil(feather*w/g.width).toInt(),ceil(feather*h/g.height).toInt())
            for (i in soft.indices) soft[i]=BackgroundContrast.over(soft[i],mask[i],source[i])
            soft
        }
        mask = BackgroundProtection.mask(w,h,g,g.regions)
        val pageTone=Hct.fromInt(StyleArt.page(key.dark).toArgb()).tone
        val mapped=HashMap<Int,Int>()
        for (i in out.indices) if(mask[i]>0f) {
            val original=out[i]
            val quiet=mapped.getOrPut(original) {
                val color=Hct.fromInt(original)
                Hct.from(color.hue,color.chroma*.45,pageTone+(color.tone-pageTone)*.45).toInt()
            }
            out[i]=BackgroundContrast.over(quiet,mask[i],original)
        }
        return out
    }

    private fun box(src: IntArray,w: Int,h: Int,rx: Int,ry: Int): IntArray {
        fun pass(input: IntArray, lines: Int, length: Int, radius: Int, vertical: Boolean): IntArray {
            val output=IntArray(input.size)
            fun index(line: Int,p: Int)=if(vertical) p*w+line else line*w+p
            for (line in 0 until lines) {
                var red=0;var green=0;var blue=0
                fun add(p: Int,sign: Int) {
                    val color=input[index(line,p)]
                    red+=((color shr 16) and 255)*sign
                    green+=((color shr 8) and 255)*sign
                    blue+=(color and 255)*sign
                }
                for(p in 0..minOf(radius,length-1)) add(p,1)
                for(p in 0 until length) {
                    val count=minOf(p+radius,length-1)-maxOf(p-radius,0)+1
                    output[index(line,p)]=(255 shl 24) or
                        (((red+count/2)/count) shl 16) or (((green+count/2)/count) shl 8) or ((blue+count/2)/count)
                    if(p-radius>=0) add(p-radius,-1)
                    if(p+radius+1<length) add(p+radius+1,1)
                }
            }
            return output
        }
        return pass(pass(src,h,w,rx,false),w,h,ry,true)
    }
}
