package com.imsx3d.classy.ui.classy

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.UnevenRoundedRectangle
import com.nevoit.glasense.theme.GlasenseSpecs
import com.nevoit.glasense.theme.GlasenseSpecsStandard

object ClassyShapes {
    val xs = rounded(4.dp)
    val sm = rounded(8.dp)
    val md = rounded(16.dp)
    val lg = rounded(20.dp)
    val xl = rounded(24.dp)
    val xxl = rounded(28.dp)
    val capsule: Shape = Capsule(RoundedCornerStyle.Continuous)
    val radiusCard = 16.dp
    val radiusSheet = 28.dp
    val radiusInner = 8.dp
    val card: Shape = md

    fun rounded(radius: Dp): Shape = RoundedRectangle(radius, RoundedCornerStyle.Continuous)
    fun fitRadius(shortestSide: Dp): Dp = listOf(28,24,20,16,8,4).firstOrNull {
        it <= shortestSide.value / 3f
    }?.dp ?: 0.dp
    fun fit(shortestSide: Dp): Shape = rounded(fitRadius(shortestSide))

    fun material(radius: Dp): CornerBasedShape = ContinuousCorners(CornerSize(radius))
    val glasenseSpecs: GlasenseSpecs = GlasenseSpecsStandard.copy(
        cardCorner = radiusCard, cardShape = card)
}

private class ContinuousCorners(
    topStart: CornerSize, topEnd: CornerSize = topStart,
    bottomEnd: CornerSize = topStart, bottomStart: CornerSize = topStart
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {
    override fun createOutline(size: Size, topStart: Float, topEnd: Float, bottomEnd: Float,
        bottomStart: Float, layoutDirection: LayoutDirection): Outline =
        UnevenRoundedRectangle(topStart.dp, topEnd.dp, bottomEnd.dp, bottomStart.dp,
            RoundedCornerStyle.Continuous).createOutline(size, layoutDirection, Density(1f))

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize,
        bottomStart: CornerSize): CornerBasedShape = ContinuousCorners(topStart, topEnd, bottomEnd, bottomStart)
}
