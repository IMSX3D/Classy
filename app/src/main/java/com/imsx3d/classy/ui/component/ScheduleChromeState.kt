package com.imsx3d.classy.ui.component

import androidx.compose.runtime.*

@Stable
class ScheduleChromeState {
    internal data class StaticHeaderSource(val backdrop: com.kyant.backdrop.Backdrop, val epoch: Any)
    internal var staticHeaderSource by mutableStateOf<StaticHeaderSource?>(null)
    internal var accentBackground by mutableStateOf<com.imsx3d.classy.ui.classy.background.BackgroundLayout?>(null)
    var collapsed by mutableStateOf(false)
    var dragging by mutableStateOf(false)
    var backdropRevision by mutableIntStateOf(0)
        private set

    fun backdropSettled() { backdropRevision++ }
}

val LocalScheduleChrome = staticCompositionLocalOf<ScheduleChromeState?> { null }

val LocalDebugWeekProgress = staticCompositionLocalOf<Boolean?> { null }
