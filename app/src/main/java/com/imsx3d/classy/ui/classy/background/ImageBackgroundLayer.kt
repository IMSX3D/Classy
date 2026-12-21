package com.imsx3d.classy.ui.classy.background

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size
import com.imsx3d.classy.data.BackgroundSoftening
import java.io.File
import kotlin.math.roundToInt

@Composable
internal fun ImageBackgroundLayer(file: File, settings: ImageBackgroundSettings, surface: Color,
                                  modifier: Modifier = Modifier, onReady: ((Any) -> Unit)? = null) {
    val context = LocalContext.current
    val look = settings.look.bounded()
    val key = "${file.absolutePath}-${file.lastModified()}-${file.length()}"
    val filter = remember(look.saturation,look.brightness,look.contrast,look.tintHue,look.tint) {
        ColorFilter.colorMatrix(ColorMatrix(BackgroundLookMath.colorMatrix(look)))
    }
    Box(modifier.clip(RectangleShape)) {
        if (settings.blurModel == ImageBlurModel.LegacyBlend) {
            val sharp = remember(key) { ImageRequest.Builder(context).data(file).memoryCacheKey(key).build() }
            val soft = remember(key) { ImageRequest.Builder(context).data(file).memoryCacheKey("$key-soft")
                .allowHardware(false).transformations(BackgroundSoftening()).build() }
            val alignment = BiasAlignment(look.horizontal * 2 - 1, look.vertical * 2 - 1)
            BoxWithConstraints(Modifier.matchParentSize()) {
                val imageModifier = Modifier.offset(x = -maxWidth * (look.zoom - 1) * look.horizontal,
                    y = -maxHeight * (look.zoom - 1) * look.vertical)
                    .wrapContentSize(androidx.compose.ui.Alignment.TopStart,unbounded=true)
                    .requiredSize(maxWidth * look.zoom, maxHeight * look.zoom)
                AsyncImage(sharp,contentDescription=null,contentScale=ContentScale.Crop,alignment=alignment,
                    colorFilter=filter,modifier=imageModifier,onSuccess={onReady?.invoke(it.result.drawable)})
                if (look.blur > 0f) AsyncImage(soft,contentDescription=null,contentScale=ContentScale.Crop,
                    alignment=alignment,colorFilter=filter,alpha=look.blur,modifier=imageModifier,
                    onSuccess={onReady?.invoke(it.result.drawable)})
            }
        } else {
            val image by produceState<Bitmap?>(null, key) {
                value = null
                val result = context.imageLoader.execute(ImageRequest.Builder(context).data(file)
                    .memoryCacheKey("$key-radius").allowHardware(false).size(Size.ORIGINAL).build())
                if (result is SuccessResult) value = result.drawable.toBitmap()
            }
            if (Build.VERSION.SDK_INT < 31 && look.blur > 0f) {
                BoxWithConstraints(Modifier.matchParentSize()) {
                    val density = LocalDensity.current
                    val width = with(density) { maxWidth.roundToPx() }
                    val height = with(density) { maxHeight.roundToPx() }
                    val baked by produceState<Bitmap?>(null, image, look, width, height, density.density) {
                        val source = image
                        if (source != null && width > 0 && height > 0) {
                            value = ImageRadiusFallback.render(context, source, look, width, height, density.density)
                        }
                    }
                    val bitmap = remember(baked) { baked?.asImageBitmap() }
                    SideEffect { baked?.let { onReady?.invoke(it) } }
                    Canvas(Modifier.matchParentSize()) {
                        bitmap?.let { drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            filterQuality = FilterQuality.High) }
                    }
                }
            } else {
                val source = remember(image) { image?.asImageBitmap() }
                SideEffect { image?.let { onReady?.invoke(it) } }
                val blur = if (look.blur > 0f) Modifier.blur((look.blur * 28f).dp, BlurredEdgeTreatment.Rectangle) else Modifier
                Canvas(Modifier.matchParentSize().then(blur)) {
                    source?.let {
                        val crop = BackgroundLookMath.cropRect(it.width,it.height,size.width,size.height,look)
                        drawImage(it,srcOffset=IntOffset(crop[0].roundToInt(),crop[1].roundToInt()),
                            srcSize=IntSize(crop[2].roundToInt().coerceAtLeast(1),crop[3].roundToInt().coerceAtLeast(1)),
                            dstSize=IntSize(size.width.roundToInt(),size.height.roundToInt()),
                            colorFilter=filter,filterQuality=FilterQuality.High)
                    }
                }
            }
        }
        Box(Modifier.matchParentSize().background(surface.copy(alpha = 1f - look.visibility)))
        if (look.vignette > 0f) Canvas(Modifier.matchParentSize()) {
            val stops = (0..10).map { i ->
                val d = i / 10f
                val t = ((d - .35f) / .65f).coerceIn(0f,1f)
                d to Color.Black.copy(alpha=look.vignette * .6f * t*t*(3-2*t))
            }.toTypedArray()
            withTransform({ scale(size.width,size.height,pivot=androidx.compose.ui.geometry.Offset.Zero) }) {
                drawRect(Brush.radialGradient(*stops,center=androidx.compose.ui.geometry.Offset(.5f,.5f),radius=.7071f),
                    size=androidx.compose.ui.geometry.Size(1f,1f))
            }
        }
    }
}
