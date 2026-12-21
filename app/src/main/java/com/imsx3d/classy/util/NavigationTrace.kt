package com.imsx3d.classy.util

import android.os.Trace
import com.imsx3d.classy.BuildConfig

internal object NavigationTrace {
    val enabled = BuildConfig.DEBUG || BuildConfig.BUILD_TYPE == "preview" ||
        BuildConfig.BUILD_TYPE == "benchmark"

    @Volatile var observer: ((String) -> Unit)? = null

    fun begin(name: String) {
        if (enabled) observer?.invoke(name)
        if (enabled) Trace.beginSection("Classy/nav/$name")
    }

    fun end() {
        if (enabled) Trace.endSection()
    }

    inline fun <T> section(name: String, block: () -> T): T {
        begin(name)
        return try { block() } finally { end() }
    }
}
