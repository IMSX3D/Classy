package com.imsx3d.classy.ui.classy.background

import kotlin.math.ceil
import kotlin.math.sqrt

internal object BackgroundProtection {
    fun mask(w: Int,h: Int,g: BackgroundGeometry,regions: List<InkRegion>): FloatArray {
        val feather=24f*g.density
        val mask=FloatArray(w*h)
        for(r in regions) {
            val left=r.x0*g.width;val right=r.x1*g.width
            val top=r.y0*g.height;val bottom=r.y1*g.height
            val x0=((left-feather)*w/g.width).toInt().coerceIn(0,w)
            val x1=ceil((right+feather)*w/g.width).toInt().coerceIn(x0,w)
            val y0=((top-feather)*h/g.height).toInt().coerceIn(0,h)
            val y1=ceil((bottom+feather)*h/g.height).toInt().coerceIn(y0,h)
            for(y in y0 until y1) for(x in x0 until x1) {
                val px=(x+.5f)*g.width/w;val py=(y+.5f)*g.height/h
                val dx=maxOf(left-px,0f,px-right);val dy=maxOf(top-py,0f,py-bottom)
                val t=(1f-sqrt(dx*dx+dy*dy)/feather).coerceIn(0f,1f)
                val weight=t*t*(3f-2f*t)
                val i=y*w+x
                if(weight>mask[i]) mask[i]=weight
            }
        }
        return mask
    }
}
