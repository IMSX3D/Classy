package com.imsx3d.classy.ui.nav

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.navigation3.runtime.NavKey

internal class ScheduleOpenRequest(private val savedState: SavedStateHandle) : ViewModel() {
    val pending = savedState.getStateFlow(PENDING, false)

    fun receive() { savedState[PENDING] = true }

    fun consume(): Boolean {
        val requested = pending.value
        if (requested) savedState[PENDING] = false
        return requested
    }

    private companion object { const val PENDING = "pendingScheduleOpen" }
}

internal enum class ScheduleOpenDisposition { Open, WaitForPeriodExit, Drop }

internal fun scheduleOpenDisposition(routes: List<NavKey>, importPending: Boolean): ScheduleOpenDisposition = when {
    importPending -> ScheduleOpenDisposition.Drop
    canOpenScheduleAfterPeriodEdit(routes) -> ScheduleOpenDisposition.WaitForPeriodExit
    routes.any { it.holdsUnsavedInput() } -> ScheduleOpenDisposition.Drop
    else -> ScheduleOpenDisposition.Open
}

internal fun canOpenScheduleAfterPeriodEdit(routes: List<NavKey>) =
    routes.size == 3 && routes[0] == SleepyRoute.Main && routes[1] == SleepyRoute.PeriodTables &&
        routes[2] is SleepyRoute.PeriodEdit
