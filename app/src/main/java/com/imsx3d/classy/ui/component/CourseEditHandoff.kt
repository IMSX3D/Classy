package com.imsx3d.classy.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CompletableDeferred

internal class CourseEditHandoff {
    class Request(val courseId: Long) {
        val contentPlaced = CompletableDeferred<Unit>()
    }

    var pending by mutableStateOf<Request?>(null)
        private set

    fun begin(courseId: Long): Request? {
        if (pending != null) return null
        return Request(courseId).also { pending = it }
    }

    fun finish(request: Request) {
        if (pending === request) pending = null
    }
}

internal val LocalCourseEditHandoff = staticCompositionLocalOf<CourseEditHandoff?> { null }
