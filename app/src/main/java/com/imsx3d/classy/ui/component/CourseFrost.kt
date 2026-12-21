package com.imsx3d.classy.ui.component

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import com.imsx3d.classy.ui.classy.background.*
import com.imsx3d.classy.ui.classy.glass.rememberPowerSaveMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class CourseFrost(val image: ImageBitmap, val root: Rect, val concentration: CourseBackingConcentration,
    val courseId: Long, val raster: BackgroundRaster)

@Composable
internal fun frostCourseSkin(skin: CourseCardSkin, courseId: Long): CourseCardSkin {
    val reduceTransparency = com.imsx3d.classy.ui.classy.glass.rememberReduceTransparency()
    if (reduceTransparency) {
        val surface = com.imsx3d.classy.ui.theme.glasenseM3Scheme().surface
        val opaque = remember(skin, surface) { opaqueCourseSkin(skin, surface) }
        if (CourseFrostDiagnostics.enabled) SideEffect {
            CourseFrostDiagnostics.opacity[courseId] = CourseOpacityRecord(skin, opaque, surface)
        }
        return opaque
    }
    if (!LocalScheduleBackground.current) return skin
    if (LocalScheduleScenePreview.current != null) return skin
    val powerSave = rememberPowerSaveMode()
    val hardware = LocalView.current.isHardwareAccelerated
    if (powerSave || !hardware) return skin
    val raster = LocalBackgroundReading.current ?: return skin
    val image = raster.courseBacking ?: return skin
    val root = LocalBackgroundLayout.current?.bounds ?: return skin
    val photoSkin = remember(skin) { preparePhotoCourseSkin(skin) }
    val calibrated by key(raster.courseCalibrationPixels,photoSkin.fill,photoSkin.progressFill,photoSkin.ink) {
        produceState<CourseBackingConcentration?>(null) {
            value=CourseBackingPaletteCache.get(raster,photoSkin)
        }
    }
    return remember(photoSkin,raster,root,courseId,calibrated) {
        photoSkin.copy(frost=CourseFrost(image,root,calibrated ?: courseBackingConcentration(
            photoSkin.fill.toArgb(),photoSkin.progressFill.toArgb(),photoSkin.ink.toArgb(),raster.courseEnvelope),courseId,raster))
    }
}

internal fun opaqueCourseSkin(skin: CourseCardSkin, surface: androidx.compose.ui.graphics.Color): CourseCardSkin {
    val fill = skin.fill.compositeOver(surface.copy(alpha = 1f))
    val progress = with(skin.progressFill) { compositeOver(surface.copy(alpha = 1f)) }
    val candidates = listOf(skin.ink, androidx.compose.ui.graphics.Color.Black, androidx.compose.ui.graphics.Color.White)
    val surfaces = listOf(fill, progress) + skin.gradient.orEmpty().flatMap { light ->
        listOf(with(light) { compositeOver(fill) }, with(light) { compositeOver(progress) })
    }
    val ink = candidates.maxBy { candidate -> surfaces.minOf { com.imsx3d.classy.util.CourseColorUtil.contrastRatio(candidate, it) } }
    return skin.copy(fill = fill, progressFill = progress, ink = ink, frost = null)
}

internal class CourseFrostPosition { var bounds by mutableStateOf<Rect?>(null) }

@Composable
internal fun rememberCourseFrostPosition(skin: CourseCardSkin, progress: Float?): Pair<CourseFrostPosition, Modifier> {
    val position=remember { CourseFrostPosition() }
    return position to remember(position,skin,progress) { Modifier.onGloballyPositioned {
        position.bounds=Rect(it.positionInRoot(),androidx.compose.ui.geometry.Size(it.size.width.toFloat(),it.size.height.toFloat()))
        if (CourseFrostDiagnostics.enabled) skin.frost?.let { frost ->
            CourseFrostDiagnostics.cards[frost.courseId]=CourseFrostRecord(skin,checkNotNull(position.bounds),progress)
        }
    } }
}

internal object CourseFrostDiagnostics {
    @Volatile var enabled=false
    @Volatile var profileDraw=false
    val drawCalls=java.util.concurrent.atomic.AtomicLong()
    val pageDrawCalls=java.util.concurrent.atomic.AtomicLong()
    val drawSubmissionNs=java.util.concurrent.atomic.AtomicLong()
    val paletteRequests=java.util.concurrent.atomic.AtomicInteger()
    val cards=java.util.concurrent.ConcurrentHashMap<Long,CourseFrostRecord>()
    val opacity=java.util.concurrent.ConcurrentHashMap<Long,CourseOpacityRecord>()
    val paletteAnalyses=java.util.concurrent.atomic.AtomicInteger()
    val paletteAnalysisNs=java.util.concurrent.atomic.AtomicLong()
}
internal data class CourseFrostRecord(val skin: CourseCardSkin, val bounds: Rect, val progress: Float?)
internal data class CourseOpacityRecord(val before: CourseCardSkin, val after: CourseCardSkin,
    val surface: androidx.compose.ui.graphics.Color)

private object CourseBackingPaletteCache {
    private data class Key(val pixels: IntArray,val fill: Int,val progress: Int,val ink: Int)
    private val lock=Mutex()
    private val results=object : LinkedHashMap<Key,CourseBackingConcentration>(16,.75f,true) {}
    suspend fun get(raster: BackgroundRaster,skin: CourseCardSkin): CourseBackingConcentration = withContext(Dispatchers.Default) {
        if(CourseFrostDiagnostics.enabled) CourseFrostDiagnostics.paletteRequests.incrementAndGet()
        lock.withLock {
            val key=Key(raster.courseCalibrationPixels,skin.fill.toArgb(),skin.progressFill.toArgb(),skin.ink.toArgb())
            results[key] ?: run {
                val started=System.nanoTime()
                val result=calibrateCourseBacking(key.fill,key.progress,key.ink,key.pixels,raster.courseEnvelope)
                if(CourseFrostDiagnostics.enabled) {
                    CourseFrostDiagnostics.paletteAnalyses.incrementAndGet()
                    CourseFrostDiagnostics.paletteAnalysisNs.addAndGet(System.nanoTime()-started)
                }
                results[key]=result
                while(results.keys.sumOf { it.pixels.size.toLong()*4 }>8*1024*1024L) results.remove(results.keys.first())
                result
            }
        }
    }
}
