package com.imsx3d.classy.ui.component

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

val SleepyThumbSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessHigh
)


fun <T> sleepyContentSizeSpec(): FiniteAnimationSpec<T> = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMedium
)

@Composable
fun sleepyExpandEnter(): EnterTransition =
    expandVertically(sleepyContentSizeSpec()) +
        fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec())

@Composable
fun sleepyExpandExit(): ExitTransition =
    shrinkVertically(sleepyContentSizeSpec()) +
        fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec())

@Composable
fun sleepyIndicatorSpec(): FiniteAnimationSpec<Float> =
    SleepyThumbSpring

const val SleepySpinMillis = 1100
