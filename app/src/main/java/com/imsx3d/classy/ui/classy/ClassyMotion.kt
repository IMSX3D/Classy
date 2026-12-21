package com.imsx3d.classy.ui.classy

import androidx.compose.animation.core.spring

object ClassyMotion {
    data class Spring(val dampingRatio: Float, val stiffness: Float) {
        fun spec(visibilityThreshold: Float = .001f, damping: Float = dampingRatio) =
            spring<Float>(damping, stiffness, visibilityThreshold)
    }
    val press = Spring(.593f, 311f)
    val follow = Spring(.9f, 1024f)
    val lift = Spring(1f, 632f)
    internal const val documentHandoffOpacity = .9f
    internal const val documentHandoffProgress = .92f
    val travel = Spring(.85f, 247f)
    val jelly = Spring(.4f, 100f)
    val settle = Spring(.68f, 158f)
    val sheet = Spring(1f, 333.3f)
    val menuOpen = Spring(.754f, 400f)
    val menuCorner = Spring(.75f, 324f)
    val droplet = Spring(.8f, 165f)
    val glowIn = Spring(1f, 3948f)
    val glowOut = Spring(1f, 158f)
    const val fadeMillis = 220
    const val collapseMillis = 240
}
