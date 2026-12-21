package com.imsx3d.classy.diagnostics

import android.content.Context

internal object DiagnosticWidgetEvents {
    @Synchronized fun updated(context: Context, ids: IntArray) = runCatching {
        if (!Diagnostics.enabled || ids.isEmpty()) return@runCatching
        val prefs = context.getSharedPreferences("diagnostic_widget_bindings", Context.MODE_PRIVATE)
        val known = prefs.getStringSet("ids", emptySet()).orEmpty()
        val current = ids.map { it.toString() }.toSet()
        val added = (current - known).size
        if (added > 0) {
            prefs.edit().putStringSet("ids", known + current).apply()
            record("added", "success", added)
        }
        record("refresh", "start", ids.size)
    }

    @Synchronized fun deleted(context: Context, ids: IntArray) = runCatching {
        if (!Diagnostics.enabled || ids.isEmpty()) return@runCatching
        val prefs = context.getSharedPreferences("diagnostic_widget_bindings", Context.MODE_PRIVATE)
        prefs.edit().putStringSet("ids", prefs.getStringSet("ids", emptySet()).orEmpty() - ids.map { it.toString() }.toSet()).apply()
        record("deleted", "success", ids.size)
    }

    private fun record(kind: String, result: String, count: Int) = Diagnostics.record(DiagnosticEvent.WIDGET,
        DiagnosticField.KIND to kind, DiagnosticField.RESULT to result, DiagnosticField.COUNT to count,
        DiagnosticField.TIME_MS to System.currentTimeMillis())
}
