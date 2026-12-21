package com.imsx3d.classy.ui.component

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextMeasurer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class GridPageTextCache(private val measurer: TextMeasurer) {
    private val mutex = Mutex()
    private val completed = object : LinkedHashMap<Any, Any>(64, .75f, true) {}
    var measurements = 0
        private set

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> peek(key: Any): T? = synchronized(completed) { completed[key] as T? }

    private fun <T : Any> retain(key: Any, result: T): T = synchronized(completed) {
        peek<T>(key) ?: result.also {
            measurements++
            completed[key] = it
            while (completed.size > 512) completed.remove(completed.keys.first())
        }
    }

    fun <T : Any> visible(key: Any, uiMeasurer: TextMeasurer, layout: (TextMeasurer) -> T): T =
        peek<T>(key) ?: retain(key, layout(uiMeasurer))

    suspend fun <T : Any> get(key: Any, layout: (TextMeasurer) -> T): T {
        peek<T>(key)?.let { return it }
        GridPageTextWork.pending.incrementAndGet()
        try { return withContext(Dispatchers.Default) {
            mutex.withLock {
                peek<T>(key) ?: run {
                    android.os.Trace.beginSection("GridPageText.layout")
                    val result = try { layout(measurer) } finally { android.os.Trace.endSection() }
                    retain(key,result)
                }
            }
        } } finally {
            if(GridPageTextWork.pending.decrementAndGet()==0) GridPageTextWork.onIdle?.invoke()
        }
    }
}

internal object GridPageTextWork {
    val pending = java.util.concurrent.atomic.AtomicInteger()
    @Volatile var onIdle: (() -> Unit)? = null
}

internal val LocalGridPageTextCache = staticCompositionLocalOf<GridPageTextCache?> { null }

@Composable
internal fun rememberGridPageTextCache(density: androidx.compose.ui.unit.Density = LocalDensity.current): GridPageTextCache {
    val resolver = LocalFontFamilyResolver.current
    val direction = LocalLayoutDirection.current
    return remember(resolver, density, direction) {
        GridPageTextCache(TextMeasurer(resolver, density, direction, cacheSize = 256))
    }
}

@Composable
internal fun <T : Any> rememberGridPageText(key: Any, layout: (TextMeasurer) -> T): State<T?> {
    val cache = checkNotNull(LocalGridPageTextCache.current)
    val ui = LocalCourseTextMeasurer.current ?: androidx.compose.ui.text.rememberTextMeasurer(cacheSize=256)
    val result = remember(cache,key,ui) { cache.visible(key,ui,layout) }
    return rememberUpdatedState(result)
}
