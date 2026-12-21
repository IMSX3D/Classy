package com.imsx3d.classy.ui.classy.glass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class GlassSpec(
    val blur: Dp,
    val refractionHeight: Dp,
    val refractionAmount: Dp,
    val depthEffect: Boolean,
    val tintAlpha: Float,
    val dimAlpha: Float,
    val highlightWidth: Dp,
    val highlightAlpha: Float,
    val innerShadowRadius: Dp,
    val innerShadowAlpha: Float,
    val shadowRadius: Dp,
    val shadowAlpha: Float,
    val vibrancy: Boolean,
    val whiteFogAlpha: Float = 0f,
    val outlineWidth: Dp = 0.dp,
    val outlineAlpha: Float = 0f
)

@Immutable
data class GlassMotion(
    val positionDamping: Float = 0.62f,
    val positionStiffness: Float = 380f,
    val pressDamping: Float = 0.6f,
    val pressStiffness: Float = 320f,
    val releaseDamping: Float = 0.42f,
    val releaseStiffness: Float = 260f,
    val dropletPressScale: Float = 1.22f,
    val iconPressScale: Float = 1.15f,
    val stretch: Float = 0.75f,
    val barPressGrow: Dp = 12.dp,
    val dropletRestRefraction: Dp = 8.dp,
    val dropletPressRefraction: Dp = 16.dp,
    val dropletRestTint: Float = 0.12f,
    val lightRadius: Float = 1.5f,
    val lightAlpha: Float = 0.16f,
    val condenseStiffness: Float = 200f,
    val condenseDamping: Float = 0.85f
)

@Immutable
data class GlassTuning(
    val overrides: Map<GlassThickness, GlassSpec> = emptyMap(),
    val motion: GlassMotion = GlassMotion()
) {
    companion object {
        val Default = GlassTuning()
    }
}

object ClassyGlassTokens {

    const val DEFAULT_CLARITY = 0.6f

    fun spec(material: ClassyMaterial, thickness: GlassThickness, dark: Boolean, clarity: Float,
        frostedFinish: FrostedFinish = FrostedFinish.WhiteFog): GlassSpec {
        val dense = spec(material, thickness, dark)
        if (material == ClassyMaterial.Frosted && frostedFinish == FrostedFinish.Clarity) {
            val clarityValue = clarity.coerceIn(0f, 1f)
            val fog = if (clarityValue <= DEFAULT_CLARITY) {
                androidx.compose.ui.util.lerp(if (dark) .46f else .40f, dense.tintAlpha, clarityValue / DEFAULT_CLARITY)
            } else {
                androidx.compose.ui.util.lerp(dense.tintAlpha, dense.tintAlpha * .55f,
                    (clarityValue - DEFAULT_CLARITY) / (1f - DEFAULT_CLARITY))
            }
            val fogFactor = if (clarityValue <= DEFAULT_CLARITY) 1f else {
                androidx.compose.ui.util.lerp(1f, .55f, (clarityValue - DEFAULT_CLARITY) / (1f - DEFAULT_CLARITY))
            }
            return dense.copy(tintAlpha = fog, whiteFogAlpha = dense.whiteFogAlpha * fogFactor)
        }
        if (material == ClassyMaterial.Frosted && frostedFinish == FrostedFinish.Enhanced) {
            return dense.copy(
                blur = when (thickness) {
                    GlassThickness.Small -> 16.dp
                    GlassThickness.Medium -> 26.dp
                    GlassThickness.Large -> 34.dp
                },
                tintAlpha = if (dark) .46f else .40f,
                highlightAlpha = when (thickness) {
                    GlassThickness.Small -> small.highlightAlpha * .6f
                    GlassThickness.Medium -> medium.highlightAlpha * .6f
                    GlassThickness.Large -> large.highlightAlpha * .6f
                },
                innerShadowAlpha = when (thickness) {
                    GlassThickness.Small -> small.innerShadowAlpha
                    GlassThickness.Medium -> medium.innerShadowAlpha
                    GlassThickness.Large -> large.innerShadowAlpha
                },
                whiteFogAlpha = 0f, outlineWidth = 0.dp, outlineAlpha = 0f,
            )
        }
        if (material != ClassyMaterial.Liquid) return dense
        return lerp(dense, clear(thickness, dark), clarity.coerceIn(0f, 1f))
    }

    fun spec(material: ClassyMaterial, thickness: GlassThickness, dark: Boolean): GlassSpec {
        val base = when (thickness) {
            GlassThickness.Small -> small
            GlassThickness.Medium -> medium
            GlassThickness.Large -> large
        }
        val shadowAlpha = if (dark) base.shadowAlpha * 2.4f else base.shadowAlpha
        return when (material) {
            ClassyMaterial.Solid -> base.copy(
                blur = 0.dp, refractionHeight = 0.dp, refractionAmount = 0.dp,
                tintAlpha = 1f, dimAlpha = 0f, highlightAlpha = 0f, innerShadowAlpha = 0f,
                shadowAlpha = shadowAlpha, vibrancy = false
            )
            ClassyMaterial.Frosted -> base.copy(
                blur = when (thickness) {
                    GlassThickness.Small -> 28.dp
                    GlassThickness.Medium -> 40.dp
                    GlassThickness.Large -> 60.dp
                },
                refractionHeight = 0.dp, refractionAmount = 0.dp,
                tintAlpha = if (!dark) .32f else if (thickness == GlassThickness.Small) .10f else 0f,
                dimAlpha = 0f, highlightAlpha = 0f, innerShadowAlpha = 0f,
                shadowAlpha = shadowAlpha, vibrancy = true,
                whiteFogAlpha = if (dark && thickness != GlassThickness.Small) .12f else 0f,
                outlineWidth = 1.dp, outlineAlpha = if (dark) .15f else .25f,
            )
            ClassyMaterial.Liquid -> base.copy(
                tintAlpha = if (dark) base.tintAlpha + 0.04f else base.tintAlpha,
                shadowAlpha = shadowAlpha
            )
        }
    }

    private val small = GlassSpec(
        blur = 4.dp, refractionHeight = 12.dp, refractionAmount = 16.dp, depthEffect = true,
        tintAlpha = 0.34f, dimAlpha = 0f, highlightWidth = 1.dp, highlightAlpha = 0.9f,
        innerShadowRadius = 6.dp, innerShadowAlpha = 0.18f,
        shadowRadius = 16.dp, shadowAlpha = 0.1f, vibrancy = true
    )

    private val medium = GlassSpec(
        blur = 6.dp, refractionHeight = 24.dp, refractionAmount = 28.dp, depthEffect = true,
        tintAlpha = 0.36f, dimAlpha = 0f, highlightWidth = 1.dp, highlightAlpha = 1f,
        innerShadowRadius = 8.dp, innerShadowAlpha = 0.2f,
        shadowRadius = 24.dp, shadowAlpha = 0.12f, vibrancy = true
    )

    private val large = GlassSpec(
        blur = 12.dp, refractionHeight = 32.dp, refractionAmount = 36.dp, depthEffect = true,
        tintAlpha = 0.48f, dimAlpha = 0f, highlightWidth = 1.dp, highlightAlpha = 1f,
        innerShadowRadius = 12.dp, innerShadowAlpha = 0.22f,
        shadowRadius = 40.dp, shadowAlpha = 0.16f, vibrancy = true
    )

    private fun clear(thickness: GlassThickness, dark: Boolean): GlassSpec = when (thickness) {
        GlassThickness.Small -> GlassSpec(
            blur = 2.dp, refractionHeight = 10.dp, refractionAmount = 24.dp, depthEffect = true,
            tintAlpha = if (dark) 0.18f else 0.14f, dimAlpha = 0f, highlightWidth = 1.dp, highlightAlpha = 1f,
            innerShadowRadius = 0.dp, innerShadowAlpha = 0f,
            shadowRadius = 12.dp, shadowAlpha = if (dark) 0.10f else 0.05f, vibrancy = true
        )
        GlassThickness.Medium -> GlassSpec(
            blur = 2.dp, refractionHeight = 14.dp, refractionAmount = 40.dp, depthEffect = true,
            tintAlpha = if (dark) 0.16f else 0.12f, dimAlpha = 0f, highlightWidth = 1.dp, highlightAlpha = 1f,
            innerShadowRadius = 0.dp, innerShadowAlpha = 0f,
            shadowRadius = 16.dp, shadowAlpha = if (dark) 0.12f else 0.05f, vibrancy = true
        )
        GlassThickness.Large -> GlassSpec(
            blur = 8.dp, refractionHeight = 20.dp, refractionAmount = 40.dp, depthEffect = true,
            tintAlpha = if (dark) 0.36f else 0.30f, dimAlpha = 0f, highlightWidth = 1.dp, highlightAlpha = 1f,
            innerShadowRadius = 0.dp, innerShadowAlpha = 0f,
            shadowRadius = 32.dp, shadowAlpha = if (dark) 0.16f else 0.08f, vibrancy = true
        )
    }

    private fun lerp(a: GlassSpec, b: GlassSpec, t: Float): GlassSpec {
        fun f(x: Float, y: Float) = x + (y - x) * t
        fun d(x: Dp, y: Dp) = androidx.compose.ui.unit.lerp(x, y, t)
        return GlassSpec(
            blur = d(a.blur, b.blur),
            refractionHeight = d(a.refractionHeight, b.refractionHeight),
            refractionAmount = d(a.refractionAmount, b.refractionAmount),
            depthEffect = if (t < 0.5f) a.depthEffect else b.depthEffect,
            tintAlpha = f(a.tintAlpha, b.tintAlpha),
            dimAlpha = f(a.dimAlpha, b.dimAlpha),
            highlightWidth = d(a.highlightWidth, b.highlightWidth),
            highlightAlpha = f(a.highlightAlpha, b.highlightAlpha),
            innerShadowRadius = d(a.innerShadowRadius, b.innerShadowRadius),
            innerShadowAlpha = f(a.innerShadowAlpha, b.innerShadowAlpha),
            shadowRadius = d(a.shadowRadius, b.shadowRadius),
            shadowAlpha = f(a.shadowAlpha, b.shadowAlpha),
            vibrancy = if (t < 0.5f) a.vibrancy else b.vibrancy
        )
    }
}
