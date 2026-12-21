package com.imsx3d.classy.ui.screen.studio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class StudioRecoveryFailure { UntrustedRecord, Other }
internal enum class StudioRecoveryPhase { Ready, Recovering, Failed }

internal class StudioRecoveryState {
    private val mutable = MutableStateFlow(StudioRecoveryPhase.Ready)
    val phase = mutable.asStateFlow()
    private val mutableFailure = MutableStateFlow<StudioRecoveryFailure?>(null)
    val failure = mutableFailure.asStateFlow()
    val blocked get() = mutable.value != StudioRecoveryPhase.Ready
    fun pending() { mutableFailure.value = null; mutable.value = StudioRecoveryPhase.Recovering }
    suspend fun resolve(operation: suspend (() -> Unit) -> Unit) {
        pending()
        try { operation { mutable.value = StudioRecoveryPhase.Ready } }
        catch (failure: Exception) {
            mutableFailure.value = if (failure is StudioIntentUnavailable) StudioRecoveryFailure.UntrustedRecord
                else StudioRecoveryFailure.Other
            mutable.value = StudioRecoveryPhase.Failed
            throw failure
        }
    }
}

internal class StudioRecoveryIntentClaim(initiallyPending: Boolean) {
    private var consumed = !initiallyPending
    fun consume(ready: Boolean, handle: () -> Boolean): Boolean {
        if (!ready || consumed || !handle()) return false
        consumed = true
        return true
    }
}

internal data class PendingStudioRecoveryRequests(
    val courseId: Long? = null,
    val openSchedule: Boolean = false,
    val importText: String? = null,
    val refreshStoredImport: Boolean = false
) {
    fun merge(
        courseId: Long?, openSchedule: Boolean, importText: String?, refreshStoredImport: Boolean = false
    ) = copy(
        courseId = courseId?.takeIf { it > 0 } ?: this.courseId,
        openSchedule = this.openSchedule || openSchedule,
        importText = importText?.takeIf { it.isNotBlank() } ?: this.importText,
        refreshStoredImport = this.refreshStoredImport || refreshStoredImport
    )

    val isEmpty get() = courseId == null && !openSchedule && importText == null && !refreshStoredImport
    fun takeIfReady(ready: Boolean): PendingStudioRecoveryRequests? =
        takeIf { ready && !isEmpty }
}
