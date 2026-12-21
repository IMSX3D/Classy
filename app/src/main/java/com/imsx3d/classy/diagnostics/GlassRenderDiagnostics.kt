package com.imsx3d.classy.diagnostics

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import java.util.concurrent.ConcurrentHashMap

internal object GlassRenderDiagnostics {
    @Volatile var enabled = false
    data class Render(val material: String, val thickness: String, val blurPx: Float,
        val fogAlpha: Float, val density: Float, val timeNs: Long)
    data class Text(val text: String, val ink: Color, val bounds: Rect,
        val glyphs: List<Rect>)
    val effects = ConcurrentHashMap<String, Render>()
    val texts = ConcurrentHashMap<String, Text>()
    @Volatile var previewMaterial: String? = null

    fun text(id: String, layout: TextLayoutResult?, bounds: Rect?, ink: Color) {
        if (!enabled || layout == null || bounds == null) return
        val sx = bounds.width / layout.size.width.coerceAtLeast(1)
        val sy = bounds.height / layout.size.height.coerceAtLeast(1)
        texts[id] = Text(layout.layoutInput.text.text, ink, bounds,
            layout.layoutInput.text.indices.map {
                val b = layout.getBoundingBox(it)
                Rect(bounds.left + b.left * sx, bounds.top + b.top * sy,
                    bounds.left + b.right * sx, bounds.top + b.bottom * sy)
            })
    }
}
