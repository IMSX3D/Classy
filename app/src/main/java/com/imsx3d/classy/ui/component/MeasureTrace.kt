package com.imsx3d.classy.ui.component

import android.os.Trace
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout

internal fun Modifier.traceMeasure(label: String): Modifier {
    if (!com.imsx3d.classy.util.NavigationTrace.enabled) return this
    return layout { measurable, constraints ->
        com.imsx3d.classy.util.NavigationTrace.observer?.invoke("measure/$label")
        Trace.beginSection("Classy/measure/$label")
        val placeable = try { measurable.measure(constraints) } finally { Trace.endSection() }
        layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }
}
