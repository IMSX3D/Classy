package com.imsx3d.classy.ui.screen.studio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal enum class StudioImageError { Picker, Read, Save }

internal data class StudioState(val draft: StudioDraft? = null, val schemes: List<StudioScheme> = emptyList(),
    val busy: Boolean = false, val error: Boolean = false, val restored: Boolean = false,
    val imageError: StudioImageError? = null, val pickerClaim: StudioPickerClaim? = null,
    val previewTarget: StudioPreviewTarget? = null, val canUndo: Boolean = false,
    val canRedo: Boolean = false, val comparing: Boolean = false, val completionPending: Boolean = false)

internal class StudioPickerClaim(val sessionId: String) {
    fun owns(state: StudioState, storedDraft: StudioDraft?) =
        state.pickerClaim === this && state.draft?.sessionId == sessionId && storedDraft?.sessionId == sessionId

    fun complete(state: StudioState, draft: StudioDraft? = null, error: StudioImageError? = null): StudioState {
        if (state.pickerClaim !== this) return state
        if (state.draft?.sessionId != sessionId || draft != null && !owns(state, draft)) {
            return state.copy(busy = false, pickerClaim = null)
        }
        return state.copy(draft = draft ?: state.draft, busy = false, imageError = error, pickerClaim = null)
    }
}

internal fun MutableStateFlow<StudioState>.claimPicker(sessionId: String): StudioPickerClaim? {
    val claim = StudioPickerClaim(sessionId)
    while (true) {
        val candidate = value
        if (candidate.busy || candidate.pickerClaim != null || candidate.error && candidate.draft == null ||
            candidate.draft?.let { it.sessionId != sessionId } == true) return null
        if (compareAndSet(candidate, candidate.copy(busy = true, imageError = null, pickerClaim = claim))) return claim
    }
}

internal fun MutableStateFlow<StudioState>.publishStudioLoad(loaded: StudioState) = update { current ->
    loaded.copy(busy = current.pickerClaim != null, pickerClaim = current.pickerClaim)
}

internal fun StudioDraft?.photoReferences(): Set<String> = setOfNotNull(
    this?.baseline?.background?.params?.localRef,
    this?.value?.background?.params?.localRef,
)

internal class StudioPreviewTarget(val sessionId: String, val reference: String?)

internal class StudioPreviewOwnership {
    private var target: StudioPreviewTarget? = null
    private val hosts = mutableMapOf<Any, MutableSet<String>>()
    private val beforeAttachment = mutableSetOf<String>()

    @Synchronized fun present(draft: StudioDraft?): StudioPreviewTarget? {
        val reference = draft?.value?.background?.takeIf { it.mode == "image" }?.params?.localRef
        if (draft?.sessionId == target?.sessionId && reference == target?.reference) return target
        target = draft?.let { StudioPreviewTarget(it.sessionId, reference) }
        if (reference != null) {
            if (hosts.isEmpty()) beforeAttachment.add(reference)
            else hosts.values.forEach { it.add(reference) }
        }
        return target
    }

    @Synchronized fun attach(host: Any, presented: StudioPreviewTarget?) {
        val references = hosts.getOrPut(host) { mutableSetOf() }
        references.addAll(setOfNotNull(presented?.reference, target?.reference))
        references.addAll(beforeAttachment)
        beforeAttachment.clear()
    }

    @Synchronized fun settled(host: Any, presented: StudioPreviewTarget) {
        if (presented !== target || host !in hosts) return
        hosts[host] = setOfNotNull(presented.reference).toMutableSet()
    }

    @Synchronized fun detach(host: Any) {
        hosts.remove(host)
    }

    @Synchronized fun retainedReferences(): Set<String> = beforeAttachment + hosts.values.flatten()
}
