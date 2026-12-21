package com.imsx3d.classy.ui.classy

import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.roundToInt

internal fun sceneAccentSample(pixels: IntArray, width: Int, height: Int, x: Int, y: Int,
    sigmaX: Float, sigmaY: Float): Int {
    if (sigmaX <= 0f || sigmaY <= 0f) return pixels[y.coerceIn(0,height-1)*width+x.coerceIn(0,width-1)]
    fun kernel(sigma: Float): DoubleArray {
        val radius=ceil(sigma*3).toInt().coerceAtLeast(1)
        return DoubleArray(radius*2+1) { exp(-.5*(it-radius)*(it-radius)/(sigma*sigma)) }
    }
    val wx=kernel(sigmaX);val wy=kernel(sigmaY)
    var red=0.0;var green=0.0;var blue=0.0;var total=0.0
    for (iy in wy.indices) for (ix in wx.indices) {
        val py=(y+iy-wy.size/2).coerceIn(0,height-1)
        val px=(x+ix-wx.size/2).coerceIn(0,width-1)
        val color=pixels[py*width+px];val weight=wx[ix]*wy[iy]
        red+=((color shr 16) and 255)*weight;green+=((color shr 8) and 255)*weight
        blue+=(color and 255)*weight;total+=weight
    }
    return 0xff000000.toInt() or ((red/total).roundToInt() shl 16) or
        ((green/total).roundToInt() shl 8) or (blue/total).roundToInt()
}
