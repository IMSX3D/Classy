package com.imsx3d.classy.ui.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import com.imsx3d.classy.util.CompletedGridMode

internal fun Modifier.hideCompletedGrid(mode: CompletedGridMode): Modifier =
    if (mode == CompletedGridMode.Hide) drawWithContent { } else this
