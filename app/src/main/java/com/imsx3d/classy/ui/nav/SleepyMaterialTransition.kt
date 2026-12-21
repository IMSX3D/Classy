package com.imsx3d.classy.ui.nav

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset


internal const val PredictiveDuration: Int = 200
internal const val SettingsTransitionDuration: Int = 180
internal const val CourseDetailTransitionDuration: Int = 180
internal fun opaqueChildPageTransform(
    entering: Boolean,
    logicalEndSign: Int,
    motionEnabled: Boolean,
    durationMillis: Int = SettingsTransitionDuration,
): ContentTransform {
    val slide = tween<IntOffset>(durationMillis, easing = FastOutSlowInEasing)
    return ContentTransform(
        targetContentEnter = if (entering && motionEnabled) {
            slideInHorizontally(slide) { width -> logicalEndSign * width }
        } else EnterTransition.None,
        initialContentExit = if (!entering && motionEnabled) {
            slideOutHorizontally(slide) { width -> logicalEndSign * width }
        } else ExitTransition.None,
        targetContentZIndex = if (entering) 1f else -1f,
        sizeTransform = null,
    )
}

@Composable
internal fun TransitionPage(canvas: Color, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(canvas)) { content() }
}

internal fun AnimatedContentTransitionScope<*>.layerPageTransform(
    entering: Boolean,
    logicalEndSign: Int,
    motionEnabled: Boolean,
    predictive: Boolean = false,
): ContentTransform {
    val slide = opaqueChildPageTransform(
        entering, logicalEndSign, motionEnabled,
        durationMillis = if (predictive) PredictiveDuration else SettingsTransitionDuration,
    )
    if (!entering || !motionEnabled) return slide
    return ContentTransform(
        targetContentEnter = slide.targetContentEnter,
        initialContentExit = ExitTransition.KeepUntilTransitionsFinished,
        targetContentZIndex = slide.targetContentZIndex,
        sizeTransform = null,
    )
}
