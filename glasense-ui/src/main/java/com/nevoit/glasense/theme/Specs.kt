// Modified by Classy from Nevodev/Cresto (Apache-2.0). See glasense-ui/NOTICE.
package com.nevoit.glasense.theme

import com.kyant.shapes.RoundedCornerStyle

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle

@Immutable
data class GlasenseSpecs(
    val cardCorner: Dp,
    val cardShape: Shape,
    val buttonCorner: Dp,
    val buttonShape: Shape,
    val textFieldCorner: Dp,
    val textFieldShape: Shape,
    val dialogCorner: Dp,
    val dialogShape: Shape
)

val GlasenseSpecsStandard = GlasenseSpecs(
    cardCorner = 12.dp,
    cardShape = RoundedRectangle(12.dp, RoundedCornerStyle.Continuous),
    buttonCorner = 12.dp,
    buttonShape = RoundedRectangle(12.dp, RoundedCornerStyle.Continuous),
    textFieldCorner = 12.dp,
    textFieldShape = RoundedRectangle(12.dp, RoundedCornerStyle.Continuous),
    dialogCorner = 24.dp,
    dialogShape = RoundedRectangle(24.dp, RoundedCornerStyle.Continuous)
)

val GlasenseSpecsVariant = GlasenseSpecs(
    cardCorner = 16.dp,
    cardShape = RoundedRectangle(16.dp, RoundedCornerStyle.Continuous),
    buttonCorner = Dp.Infinity,
    buttonShape = Capsule(RoundedCornerStyle.Continuous),
    textFieldCorner = 16.dp,
    textFieldShape = RoundedRectangle(16.dp, RoundedCornerStyle.Continuous),
    dialogCorner = 36.dp,
    dialogShape = RoundedRectangle(36.dp, RoundedCornerStyle.Continuous)
)