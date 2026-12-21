package com.imsx3d.classy.ui.classy.background

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.*
import androidx.core.graphics.createBitmap
import com.imsx3d.classy.ui.classy.mesh.MeshPresets
import com.imsx3d.classy.ui.classy.mesh.MeshRender
import com.imsx3d.classy.util.CourseAppearance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlin.coroutines.coroutineContext

internal data class BackgroundRasterKey(val settings: ScheduleBackgroundSettings, val image: ImageBackgroundSettings,
    val geometry: BackgroundGeometry, val dark: Boolean, val page: Int, val ink: Int, val surface: Int,
    val accentHue: Float, val skin: CourseAppearance, val filePath: String?, val fileVersion: String,
    val bleedPreview: Boolean = true, val organicThird: Boolean = true,
    val courseChroma: Float = COURSE_BACKING_CHROMA)

internal data class BackgroundRaster(val image: ImageBitmap?, val veil: ImageBitmap?, val readings: List<BackgroundContrast.Reading>,
    val requiredVeil: Float, val appliedVeil: Float, val measurement: IntArray, val mw: Int, val mh: Int,
    val courseBacking: ImageBitmap? = null, val coursePixels: IntArray = intArrayOf(),
    val courseEnvelope: IntArray = intArrayOf(), val courseBlurNs: Long = 0L,
    val courseCalibrationPixels: IntArray = coursePixels, val courseChroma: Float = COURSE_BACKING_CHROMA,
    val hasPhotoMeasurement: Boolean = false) {
    val bytes get() = (image?.let { it.width*it.height*4 } ?: 0) + (veil?.let { it.width*it.height*4 } ?: 0) + measurement.size*4 + coursePixels.size*12
}

internal object BackgroundRasterCache {
    private data class CourseSource(val width: Int,val height: Int,val radius: Int,val hash: Int,val chroma: Float)
    private data class CourseBacking(val source: IntArray,val pixels: IntArray,val image: ImageBitmap,
        val envelope: IntArray,val blurNs: Long,val calibrationPixels: IntArray)
    private val courseCache=object : LruCache<CourseSource,CourseBacking>(8*1024*1024) {
        override fun sizeOf(key: CourseSource,value: CourseBacking)=value.pixels.size*16
    }
    private val mutex = Mutex()
    private val cache = object : LruCache<BackgroundRasterKey, BackgroundRaster>(64*1024*1024) {
        override fun sizeOf(key: BackgroundRasterKey, value: BackgroundRaster) = value.bytes.coerceAtLeast(1)
    }
    val generations = AtomicInteger()
    val courseBackingGenerations = AtomicInteger()
    @Volatile var generationDetails: List<String> = emptyList()
    suspend fun get(key: BackgroundRasterKey): BackgroundRaster = withContext(Dispatchers.Default) {
        mutex.withLock {
            cache.get(key)?.let { return@withLock it }
            val raster = render(key)
            ensureActive()
            cache.put(key,raster)
            generations.incrementAndGet()
            generationDetails = (generationDetails + "${key.settings.mode.key}:${key.geometry}").takeLast(12)
            raster
        }
    }

    private suspend fun render(k: BackgroundRasterKey): BackgroundRaster {
        val g = k.geometry
        val mw = (g.width/8f).roundToInt().coerceAtLeast(2)
        val mh = (g.height/8f).roundToInt().coerceAtLeast(2)
        val photo = if (k.settings.mode == BackgroundMode.Image) imagePixels(k,mw,mh,k.image.look) else null
        var image: ImageBitmap? = null
        var pixels = when(k.settings.mode) {
            BackgroundMode.None -> IntArray(mw*mh) { k.page }
            BackgroundMode.Image -> photo ?: IntArray(mw*mh) { k.surface }
            BackgroundMode.Style -> {
                image = StyleArt.render(k.settings.style,k.dark,g.width,g.height,g.quiet,k.skin)
                StyleArt.pixels(k.settings.style.forSkin(k.skin),k.dark,mw,mh,g.quiet)
            }
            BackgroundMode.Mesh -> {
                val spec = k.settings.mesh()
                val sw = (g.width/6f).roundToInt().coerceAtLeast(16)
                val sh = (g.height/6f).roundToInt().coerceAtLeast(16)
                val source = Bitmap.createBitmap(MeshRender.pixels(spec,k.accentHue,k.dark,sw,sh),sw,sh,Bitmap.Config.ARGB_8888)
                try {
                    fun mesh(w: Int,h: Int): ImageBitmap {
                        val target = ImageBitmap(w,h)
                        CanvasDrawScope().draw(Density(1f),LayoutDirection.Ltr,Canvas(target),Size(w.toFloat(),h.toFloat())) {
                            drawImage(source.asImageBitmap(),dstSize=IntSize(w,h),filterQuality=FilterQuality.High)
                            drawContext.canvas.save()
                            drawContext.canvas.scale(w.toFloat()/g.width,h.toFloat()/g.height)
                            drawRect(ShaderBrush(ImageShader(grain,TileMode.Repeated,TileMode.Repeated)),
                                size=Size(g.width.toFloat(),g.height.toFloat()),alpha=if(k.dark) .05f else .035f)
                            drawContext.canvas.restore()
                        }
                        return target
                    }
                    image = mesh(g.width,g.height)
                    mesh(mw,mh).asAndroidBitmap().let { bitmap ->
                        IntArray(mw*mh).also { bitmap.getPixels(it,0,mw,0,0,mw,mh) }
                    }
                } finally { source.recycle() }
            }
        }
        if(k.bleedPreview && k.settings.mode in listOf(BackgroundMode.Style,BackgroundMode.Mesh)) {
            pixels=BackgroundBleedPreview.field(pixels,mw,mh,k)
            val original=requireNotNull(image)
            val full=IntArray(g.width*g.height)
            original.readPixels(full,0,0,g.width,g.height)
            image=Bitmap.createBitmap(BackgroundBleedPreview.field(full,g.width,g.height,k),
                g.width,g.height,Bitmap.Config.ARGB_8888).asImageBitmap()
        }
        coroutineContext.ensureActive()
        val required = BackgroundContrast.requiredVeil(pixels,mw,mh,k.dark,.6f,g.regions,k.page,k.ink)
        val veilAlpha = when(k.settings.mode) {
            BackgroundMode.None -> 0f
            BackgroundMode.Image -> k.image.look.veil
            else -> required
        }
        val readings = BackgroundContrast.read(pixels,mw,mh,k.dark,.6f,g.regions,veilAlpha,k.page,k.ink)
        val veil = if(veilAlpha > 0f) {
            val vw = (g.width/4f).roundToInt().coerceAtLeast(2)
            val vh = (g.height/4f).roundToInt().coerceAtLeast(2)
            val rects = g.regions.map { floatArrayOf(it.x0*vw,it.y0*vh,it.x1*vw,it.y1*vh) }
            Bitmap.createBitmap(BackgroundContrast.veilMask(vw,vh,rects,28f*g.density/4f,veilAlpha,k.page),
                vw,vh,Bitmap.Config.ARGB_8888).asImageBitmap()
        } else null
        val backing = if(k.settings.mode==BackgroundMode.None) null else {
            val radius=(16f*g.density/8f).roundToInt().coerceAtLeast(1)
            val source=CourseSource(mw,mh,radius,pixels.contentHashCode(),k.courseChroma)
            courseCache.get(source)?.takeIf { it.source.contentEquals(pixels) } ?: run {
                val started=System.nanoTime()
                val blurred=blurCourseBacking(pixels,mw,mh,radius)
                val neutral=neutralizeCourseBacking(blurred,k.courseChroma)
                val result=CourseBacking(pixels.copyOf(),neutral,
                    Bitmap.createBitmap(neutral,mw,mh,Bitmap.Config.ARGB_8888).asImageBitmap(),
                    courseBackingEnvelope(blurred),System.nanoTime()-started,blurred)
                courseCache.put(source,result);courseBackingGenerations.incrementAndGet();result
            }
        }
        return BackgroundRaster(image,veil,readings,required,veilAlpha,pixels,mw,mh,
            backing?.image,backing?.pixels ?: intArrayOf(),backing?.envelope ?: intArrayOf(),backing?.blurNs ?: 0L,
            backing?.calibrationPixels ?: intArrayOf(),k.courseChroma,hasPhotoMeasurement = photo != null)
    }

    private val grain: ImageBitmap by lazy {
        val random = java.util.Random(11)
        Bitmap.createBitmap(IntArray(128*128) { val n=random.nextInt(256); (255 shl 24) or (n shl 16) or (n shl 8) or n },
            128,128,Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private fun imagePixels(k: BackgroundRasterKey,w: Int,h: Int,look: BackgroundLook): IntArray? {
        val bitmap = k.filePath?.let { BitmapFactory.decodeFile(it) } ?: return null
        return try {
            val pixels=IntArray(bitmap.width*bitmap.height)
            bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
            BackgroundLookMath.composite(pixels,bitmap.width,bitmap.height,look,w,h,k.surface)
        } finally { bitmap.recycle() }
    }

    suspend fun maxPassingVisibility(k: BackgroundRasterKey): Float = withContext(Dispatchers.Default) {
        val mw=(k.geometry.width/8f).roundToInt().coerceAtLeast(2)
        val mh=(k.geometry.height/8f).roundToInt().coerceAtLeast(2)
        val bitmap=k.filePath?.let { BitmapFactory.decodeFile(it) } ?: return@withContext 0f
        try {
            val source=IntArray(bitmap.width*bitmap.height)
            bitmap.getPixels(source,0,bitmap.width,0,0,bitmap.width,bitmap.height)
            var lo=0;var hi=(k.image.look.visibility*100).toInt().coerceIn(0,100)
            while(lo<hi) {
                ensureActive()
                val mid=(lo+hi+1)/2
                val px=BackgroundLookMath.composite(source,bitmap.width,bitmap.height,
                    k.image.look.copy(visibility=mid/100f,veil=0f),mw,mh,k.surface)
                if(BackgroundContrast.passes(px,mw,mh,k.dark,.6f,regions=k.geometry.regions,page=k.page,ink=k.ink)) lo=mid else hi=mid-1
            }
            lo/100f
        } finally { bitmap.recycle() }
    }
}
