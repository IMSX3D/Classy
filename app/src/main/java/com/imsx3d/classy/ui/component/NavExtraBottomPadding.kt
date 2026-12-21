package com.imsx3d.classy.ui.component

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

val LocalNavExtraBottomPadding = compositionLocalOf { 0.dp }

val LocalNavStartPadding = compositionLocalOf { 0.dp }

val LocalNavEndPadding = compositionLocalOf { 0.dp }

val LocalDebugRailAtEnd = compositionLocalOf<Boolean?> { null }

enum class DebugBottomLayout { Current, WithoutAdd }
val LocalDebugBottomLayout = compositionLocalOf<DebugBottomLayout?> { null }

val LocalCompactWithoutAdd = compositionLocalOf { false }
