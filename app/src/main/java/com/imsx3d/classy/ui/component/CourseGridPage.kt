package com.imsx3d.classy.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt

internal val LocalCourseGridPage = staticCompositionLocalOf<CourseGridPage?> { null }
internal val LocalCourseGridPageObserver = staticCompositionLocalOf<((CourseGridPage) -> Unit)?> { null }

internal class CourseGridPage {
    internal class Paint {
        var origin = Offset.Zero
        var size = Size.Zero
        var scale = Offset(1f, 1f)
        var localScale = 1f
        var pass = 0
        val drawOrigin get() = origin+Offset(size.width*scale.x*(1-localScale)/2,size.height*scale.y*(1-localScale)/2)
        val drawScale get() = Offset(scale.x*localScale,scale.y*localScale)
        var inputs: Any? = null
        var ready = false
        var draw: DrawScope.() -> Unit = {}
        var frost: CourseFrost? = null
        var shape: Shape? = null
        var topHighlight = false
    }
    internal val paints = LinkedHashMap<Any, Paint>()
    internal var revision by mutableIntStateOf(0)
    internal var coordinates: LayoutCoordinates? = null
    internal var recordings = 0
        private set

    internal fun changed() { revision++ }
    internal fun recorded() { recordings++ }
}

@Composable
internal fun Modifier.gridPagePaint(
    inputs: Any,
    shape: Shape? = null,
    frost: CourseFrost? = null,
    skin: CourseCardSkin? = null,
    progress: Float? = null,
    scale: Float = 1f,
    pass: Int = 0,
    draw: DrawScope.() -> Unit,
): Modifier {
    val page = checkNotNull(LocalCourseGridPage.current)
    val token = remember { Any() }
    val paint = remember { CourseGridPage.Paint() }
    SideEffect {
        val changed = paint.inputs != inputs || paint.shape != shape || paint.frost != frost ||
            paint.localScale != scale || paint.pass != pass || page.paints[token] !== paint
        paint.inputs = inputs
        paint.draw = draw
        paint.shape = shape
        paint.topHighlight = skin?.topHighlight != null
        paint.frost = frost
        paint.localScale = scale
        paint.pass = pass
        if (page.paints[token] !== paint) page.paints[token] = paint
        if (changed) page.changed()
    }
    DisposableEffect(page, token) { onDispose { page.paints.remove(token); page.changed() } }
    return onPlaced { child ->
        val parent = page.coordinates?.takeIf { it.isAttached } ?: return@onPlaced
        val origin = parent.localPositionOf(child, Offset.Zero)
        val width = child.size.width.toFloat()
        val height = child.size.height.toFloat()
        val end = parent.localPositionOf(child, Offset(width, height))
        val scale = Offset(if (width == 0f) 1f else (end.x-origin.x)/width,
            if (height == 0f) 1f else (end.y-origin.y)/height)
        val size = Size(width, height)
        if(CourseFrostDiagnostics.enabled && skin?.frost!=null) {
            CourseFrostDiagnostics.cards[skin.frost.courseId]=CourseFrostRecord(skin,child.boundsInRoot(),progress)
        }
        if (!paint.ready || paint.origin != origin || paint.size != size || paint.scale != scale) {
            paint.origin = origin; paint.size = size; paint.scale = scale; paint.ready = true
            page.changed()
        }
    }
}

private class GridPageRecording {
    var revision=-1
    val frostMask=Path()
    var frost:CourseFrost?=null
}

@Composable
internal fun GridPageCanvas(modifier: Modifier, inputs: Any, pass: Int = 0, onDraw: DrawScope.() -> Unit) {
    if (LocalCourseGridPage.current == null) Canvas(modifier, onDraw)
    else Spacer(modifier.gridPagePaint(inputs = inputs, pass = pass, draw = onDraw))
}

@Composable
internal fun Modifier.courseGridPage(page: CourseGridPage, fadeTop: Boolean = true, scrollOffset: () -> Int): Modifier {
    val horizontalOffset = LocalWeekPageOffsetFraction.current
    val omitBacking = com.imsx3d.classy.ui.classy.glass.RenderIsolation.CourseBacking in
        com.imsx3d.classy.ui.classy.glass.LocalRenderIsolation.current
    val omitFade = com.imsx3d.classy.ui.classy.glass.RenderIsolation.HeaderFade in
        com.imsx3d.classy.ui.classy.glass.LocalRenderIsolation.current
    val foreground = rememberGraphicsLayer()
    val backingImage = rememberGraphicsLayer()
    val backingContour = rememberGraphicsLayer()
    val edgeBands = List(16) { rememberGraphicsLayer() }
    val scope = remember { CanvasDrawScope() }
    val recording=remember(page) {GridPageRecording()}
    return graphicsLayer {
            page.revision
            compositingStrategy = if (page.paints.values.any { it.frost != null }) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .onPlaced { page.coordinates = it }
        .drawWithContent {
            horizontalOffset?.invoke()
            val scroll = scrollOffset().coerceAtLeast(0).toFloat()
            val edge = 16f * density
            val edgeStrength = if (omitFade || !fadeTop) 0f else (scroll / edge).coerceIn(0f,1f)
            val revision = page.revision
            if (recording.revision != revision) {
                val recordedDensity=Density(density,fontScale)
                val recordedDirection=layoutDirection
                val paints = page.paints.values.filter { it.ready }.sortedBy { it.pass }
                foreground.compositingStrategy = if (paints.any { it.localScale != 1f ||
                        (it.topHighlight && it.frost == null) })
                    androidx.compose.ui.graphics.layer.CompositingStrategy.Auto
                    else androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
                android.os.Trace.beginSection("CourseGridPage.record")
                try {
                recording.frost=paints.firstNotNullOfOrNull {it.frost}
                recording.frostMask.reset()
                paints.filter { it.frost != null && it.localScale == 1f }.forEach { paint ->
                    val outline = paint.shape?.createOutline(paint.size,layoutDirection,this)
                        ?: Outline.Rectangle(Rect(Offset.Zero,paint.size))
                    val path=Path().apply {addOutline(outline)}
                    val origin=paint.drawOrigin;val scale=paint.drawScale
                    path.transform(Matrix().apply {translate(origin.x,origin.y);scale(scale.x,scale.y)})
                    recording.frostMask.addPath(path)
                }
                recording.frost?.let { frost ->
                    backingImage.compositingStrategy=androidx.compose.ui.graphics.layer.CompositingStrategy.Auto
                    backingContour.compositingStrategy=androidx.compose.ui.graphics.layer.CompositingStrategy.Auto
                    backingImage.record(recordedDensity,recordedDirection,
                        IntSize(frost.root.width.roundToInt(),frost.root.height.roundToInt())) {
                        drawImage(frost.image,dstSize=IntSize(frost.root.width.roundToInt(),frost.root.height.roundToInt()),
                            filterQuality=FilterQuality.Low,blendMode=BlendMode.DstOver)
                    }
                    backingContour.record(recordedDensity,recordedDirection,
                        IntSize(size.width.roundToInt(),size.height.roundToInt())) {
                        clipPath(recording.frostMask) { drawLayer(backingImage) }
                    }
                }
                foreground.record(recordedDensity,recordedDirection,
                    IntSize(size.width.roundToInt(), size.height.roundToInt())) {
                    for (paint in paints) {
                        val origin=paint.drawOrigin;val scale=paint.drawScale
                        withTransform({ translate(origin.x, origin.y)
                            scale(scale.x, scale.y, Offset.Zero) }) {
                            scope.draw(recordedDensity, recordedDirection, drawContext.canvas, paint.size) {
                                val shape = paint.shape
                                if (shape == null) paint.draw(this)
                                else clipPath(Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@draw)) }) {
                                    if(paint.localScale!=1f) paint.frost?.let {frost ->
                                        val root=page.coordinates?.localToRoot(Offset.Zero) ?: Offset.Zero
                                        translate(frost.root.left-root.x-origin.x,frost.root.top-root.y-origin.y) {
                                            drawImage(frost.image,dstSize=IntSize(frost.root.width.roundToInt(),frost.root.height.roundToInt()),
                                                filterQuality=FilterQuality.Low)
                                        }
                                    }
                                    paint.draw(this)
                                }
                            }
                        }
                    }
                }
                if (recording.frost == null) edgeBands.forEach { band ->
                    band.compositingStrategy=androidx.compose.ui.graphics.layer.CompositingStrategy.ModulateAlpha
                    band.record(recordedDensity,recordedDirection,
                        IntSize(size.width.roundToInt(),size.height.roundToInt())) { drawLayer(foreground) }
                }
                recording.revision = revision
                page.recorded()
                } finally {android.os.Trace.endSection()}
            }
            if (recording.frost != null || edgeStrength == 0f) drawLayer(foreground)
            else {
                edgeBands.forEachIndexed { index, band ->
                    band.alpha=1f-edgeStrength*(1f-(index+.5f)/edgeBands.size)
                    clipRect(top=scroll+edge*index/edgeBands.size,
                        bottom=scroll+edge*(index+1)/edgeBands.size) { drawLayer(band) }
                }
                clipRect(top=scroll+edge) { drawLayer(foreground) }
            }
            val frost = recording.frost
            val root = page.coordinates
            if (frost != null && root?.isAttached == true) {
                val bounds = root.localToRoot(Offset.Zero)
                backingImage.translationX=frost.root.left-bounds.x
                backingImage.translationY=frost.root.top-bounds.y
                if (!omitBacking) drawLayer(backingContour)
                if (CourseFrostDiagnostics.profileDraw) CourseFrostDiagnostics.pageDrawCalls.incrementAndGet()
            }
            if (frost != null && edgeStrength > 0f) {
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha=1f-edgeStrength),Color.White),
                    startY=scroll,endY=scroll+edge),blendMode=BlendMode.DstIn)
            }
            drawContent()
        }
}

internal fun DrawScope.drawGridCourseSurface(skin: CourseCardSkin, shape: Shape,
    borderCache: GridCourseBorder, drawBorder: Boolean = true, sharedBacking: Boolean = true) {
    drawRect(skin.fill.copy(alpha = skin.frost?.concentration?.alpha ?: skin.fill.alpha),
        blendMode = if (skin.frost == null || !sharedBacking) BlendMode.SrcOver else BlendMode.Src)
    skin.gradient?.let {
        val diagonal = androidx.compose.ui.unit.Dp(48f).toPx() / kotlin.math.sqrt(2f)
        drawRect(Brush.linearGradient(it, Offset.Zero, Offset(diagonal, diagonal)))
    }
    skin.topHighlight?.let {
        drawLine(Brush.horizontalGradient(listOf(it.copy(alpha = 0f), it, it.copy(alpha = 0f))),
            Offset(0f, density*.5f), Offset(size.width, density*.5f), strokeWidth = density)
    }
    skin.stripe?.let {
        val inset = com.imsx3d.classy.util.GridTextPolicy.stripeInset(size.width/density)*density
        drawRoundRect(it, Offset(inset, 7*density), Size(3*density, (size.height-14*density).coerceAtLeast(0f)),
            androidx.compose.ui.geometry.CornerRadius(2*density))
    }
    if(drawBorder) skin.outline?.let {
        borderCache.draw(this, shape, it, .5f)
    }
}

internal class GridCourseBorder {
    private var key: List<Any>? = null
    private var mask: ImageBitmap? = null
    private var origin = Offset.Zero
    fun draw(scope: DrawScope, shape: Shape, color: Color, widthDp: Float) = with(scope) {
        val outline = shape.createOutline(size, layoutDirection, this)
        val width = minOf(kotlin.math.ceil(widthDp*density),kotlin.math.ceil(size.minDimension/2))
        if(outline !is Outline.Generic || width*2>size.minDimension) {
            if(width*2>size.minDimension) drawOutline(outline,color)
            else drawRect(color,Offset(width/2,width/2),Size(size.width-width,size.height-width),style=Stroke(width))
            return@with
        }
        val next=listOf(size,density,layoutDirection,shape,color,width)
        if(key!=next) {
            val bounds=outline.path.getBounds()
            val image=ImageBitmap(kotlin.math.ceil(bounds.width).toInt(),kotlin.math.ceil(bounds.height).toInt(),ImageBitmapConfig.Alpha8)
            val outside=Path().apply {addRect(bounds);op(this,outline.path,PathOperation.Difference)}
            CanvasDrawScope().draw(Density(density,fontScale),layoutDirection,Canvas(image),Size(image.width.toFloat(),image.height.toFloat())) {
                translate(-bounds.left,-bounds.top) {
                    drawPath(outline.path,color,style=Stroke(width*2))
                    scale((size.width+1)/size.width,(size.height+1)/size.height) {
                        drawPath(outside,color,blendMode=BlendMode.Clear)
                    }
                }
            }
            image.prepareToDraw();mask=image;origin=bounds.topLeft;key=next
        }
        drawImage(checkNotNull(mask),topLeft=origin,colorFilter=ColorFilter.tint(color.copy(alpha=1f)))
    }
}
