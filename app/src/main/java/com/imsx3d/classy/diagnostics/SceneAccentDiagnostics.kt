package com.imsx3d.classy.diagnostics

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import java.util.concurrent.ConcurrentHashMap

internal object SceneAccentDiagnostics {
    val paints = ConcurrentHashMap<String, Map<String, Any>>()
    val bounds = ConcurrentHashMap<String, List<Float>>()
    @Volatile var style = "legacy"
    fun snapshot(): Map<String, Any> = mapOf("style" to style, "paints" to paints.toMap(), "bounds" to bounds.toMap())
}

internal fun Modifier.accentBounds(name: String): Modifier = if (!com.imsx3d.classy.BuildConfig.DEBUG) this
else onGloballyPositioned {
    val r = it.boundsInWindow()
    SceneAccentDiagnostics.bounds[name] = listOf(r.left,r.top,r.right,r.bottom)
}
