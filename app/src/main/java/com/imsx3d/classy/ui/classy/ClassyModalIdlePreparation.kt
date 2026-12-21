package com.imsx3d.classy.ui.classy

import android.os.Looper
import android.os.MessageQueue
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

@Composable
internal fun rememberClassyModalIdlePreparation(enabled: Boolean, key: Any?): Boolean {
    val view = LocalView.current
    var ready by remember(key) { mutableStateOf(false) }
    LaunchedEffect(enabled, key) {
        if (!enabled || key == null || ready) return@LaunchedEffect
        repeat(2) { withFrameNanos { } }
        suspendCancellableCoroutine<Unit> { continuation ->
            val queue = Looper.myQueue()
            val idle = MessageQueue.IdleHandler {
                if (continuation.isActive) continuation.resume(Unit)
                false
            }
            queue.addIdleHandler(idle)
            continuation.invokeOnCancellation { queue.removeIdleHandler(idle) }
        }
        if (view.isAttachedToWindow) ready = true
    }
    return enabled && ready
}
