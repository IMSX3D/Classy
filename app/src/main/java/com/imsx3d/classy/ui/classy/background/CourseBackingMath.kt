package com.imsx3d.classy.ui.classy.background

import com.imsx3d.classy.util.hct.Hct
import com.imsx3d.classy.util.hct.HctSolver

internal fun neutralizeCourseBacking(source: IntArray, factor: Float): IntArray {
    require(factor in 0f..1f)
    if (factor == 1f) return source.copyOf()
    val colors = HashMap<Int,Int>()
    return IntArray(source.size) { i -> colors.getOrPut(source[i]) {
        val hct = Hct.fromInt(source[i])
        HctSolver.solveToInt(hct.hue,hct.chroma*factor,hct.tone)
    } }
}

internal const val COURSE_BACKING_CHROMA = .1f
internal val LocalCourseBackingChromaReview = androidx.compose.runtime.staticCompositionLocalOf<Float?> { null }

internal fun blurCourseBacking(source: IntArray, w: Int, h: Int, radius: Int): IntArray {
    require(source.size == w*h && w > 0 && h > 0 && radius >= 0)
    var input = source.copyOf()
    repeat(2) {
        for (horizontal in listOf(true, false)) {
            val output = IntArray(input.size)
            val major = if (horizontal) h else w
            val length = if (horizontal) w else h
            for (line in 0 until major) {
                fun index(pos: Int) = if (horizontal) line*w+pos.coerceIn(0,w-1) else pos.coerceIn(0,h-1)*w+line
                var red=0L; var green=0L; var blue=0L
                for (i in -radius..radius) {
                    val c=input[index(i)]; red+=(c ushr 16) and 255; green+=(c ushr 8) and 255; blue+=c and 255
                }
                val n=2*radius+1
                for (i in 0 until length) {
                    output[index(i)]=0xff000000.toInt() or ((red/n).toInt() shl 16) or ((green/n).toInt() shl 8) or (blue/n).toInt()
                    val a=input[index(i-radius)]; val b=input[index(i+radius+1)]
                    red+=((b ushr 16) and 255)-((a ushr 16) and 255)
                    green+=((b ushr 8) and 255)-((a ushr 8) and 255); blue+=(b and 255)-(a and 255)
                }
            }
            input=output
        }
    }
    return input
}

internal fun courseBackingEnvelope(pixels: IntArray): IntArray {
    require(pixels.isNotEmpty())
    var r0=255; var g0=255; var b0=255; var r1=0; var g1=0; var b1=0
    for (c in pixels) {
        val r=(c ushr 16) and 255; val g=(c ushr 8) and 255; val b=c and 255
        r0=minOf(r0,r); g0=minOf(g0,g); b0=minOf(b0,b)
        r1=maxOf(r1,r); g1=maxOf(g1,g); b1=maxOf(b1,b)
    }
    return intArrayOf(0xff000000.toInt() or (r0 shl 16) or (g0 shl 8) or b0,
        0xff000000.toInt() or (r1 shl 16) or (g1 shl 8) or b1)
}

internal data class CourseBackingConcentration(val alpha: Float, val initialMinimum: Float, val minimum: Float)

internal fun courseBackingConcentration(fill: Int, progress: Int, ink: Int, envelope: IntArray): CourseBackingConcentration {
    fun minimum(alpha: Float) = envelope.minOf { background ->
        minOf(BackgroundContrast.ratio(ink,BackgroundContrast.over(fill,alpha,background)),
            BackgroundContrast.ratio(ink,BackgroundContrast.over(progress,alpha,background)))
    }
    val initial=minimum(.55f)
    for (percent in 55..99) {
        val alpha=percent/100f; val contrast=minimum(alpha)
        if (contrast >= 4.6f) return CourseBackingConcentration(alpha,initial,contrast)
    }
    return CourseBackingConcentration(.99f,initial,minimum(.99f))
}

internal fun calibrateCourseBacking(fill: Int, progress: Int, ink: Int, pixels: IntArray, envelope: IntArray): CourseBackingConcentration {
    fun minimum(alpha: Float): Float {
        var result=Float.POSITIVE_INFINITY
        for(p in pixels) {
            result=minOf(result,BackgroundContrast.ratio(ink,BackgroundContrast.over(fill,alpha,p)))
            if(progress!=fill) result=minOf(result,BackgroundContrast.ratio(ink,BackgroundContrast.over(progress,alpha,p)))
        }
        return result
    }
    val initial=minimum(.55f)
    if(initial>=4.6f) return CourseBackingConcentration(.55f,initial,initial)
    val conservative=courseBackingConcentration(fill,progress,ink,envelope)
    return CourseBackingConcentration(conservative.alpha,initial,minimum(conservative.alpha))
}
