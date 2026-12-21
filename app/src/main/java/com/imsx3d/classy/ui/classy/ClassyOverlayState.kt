package com.imsx3d.classy.ui.classy

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable

enum class ClassyCloseSource { Scrim, Back, Cancel, Drag }
enum class ClassyCloseResult { Blocked, AskDiscard, Closed }
enum class ClassyOperation { Idle, Busy, Failed }

@Stable
class ClassyFieldState(initiallyTouched: Boolean = false) {
    var touched by mutableStateOf(initiallyTouched); private set
    fun edited() { touched = true }
    fun reset() { touched = false }
    companion object {
        val Saver = Saver<ClassyFieldState, Boolean>(save = { it.touched }, restore = { ClassyFieldState(it) })
    }
}

@Composable
fun rememberClassyFieldState(): ClassyFieldState =
    rememberSaveable(saver = ClassyFieldState.Saver) { ClassyFieldState() }

@Stable
class ClassyOverlayState<T : Any>(initialDraft: T, initiallyOpen: Boolean = false) {
    var isOpen by mutableStateOf(initiallyOpen); private set
    var draft by mutableStateOf(initialDraft); private set
    var baseline by mutableStateOf(initialDraft); private set
    var operation by mutableStateOf(ClassyOperation.Idle); private set
    var error by mutableStateOf<String?>(null); private set
    var interrupted by mutableStateOf(false); private set
    var asksDiscard by mutableStateOf(false); private set
    val busy get() = operation == ClassyOperation.Busy
    val dirty get() = draft != baseline

    fun open(value: T = baseline) {
        if (isOpen) return
        baseline = value; draft = value; error = null; interrupted = false
        operation = ClassyOperation.Idle; asksDiscard = false; isOpen = true
    }
    fun edit(value: T) { if (isOpen && !busy) draft = value }
    fun requestClose(source: ClassyCloseSource, protectDraft: Boolean = false): ClassyCloseResult {
        if (!isOpen || busy) return ClassyCloseResult.Blocked
        if (protectDraft && dirty) { asksDiscard = true; return ClassyCloseResult.AskDiscard }
        isOpen = false
        return ClassyCloseResult.Closed
    }
    fun keepEditing() { asksDiscard = false }
    fun discard() { if (!busy) { asksDiscard = false; isOpen = false } }
    fun beginConfirm(enabled: Boolean = true): T? {
        if (!enabled || !isOpen || busy || asksDiscard) return null
        operation = ClassyOperation.Busy; error = null; interrupted = false
        return draft
    }
    fun succeeded() { if (busy) { baseline = draft; operation = ClassyOperation.Idle; isOpen = false } }
    fun failed(reason: String) { if (busy) { error = reason; operation = ClassyOperation.Failed } }

    fun snapshot(): List<String> {
        require(draft is String && baseline is String) { "Typed drafts require their caller's Saver" }
        return listOf(isOpen.toString(), draft as String, baseline as String, operation.name,
            error.orEmpty(), asksDiscard.toString(), interrupted.toString())
    }

    companion object {
        fun restore(values: List<String>): ClassyOverlayState<String> = ClassyOverlayState("").apply {
            isOpen = values[0].toBoolean(); draft = values[1]; baseline = values[2]
            operation = ClassyOperation.valueOf(values[3]); error = values[4].ifBlank { null }
            asksDiscard = values[5].toBoolean(); interrupted = values[6].toBoolean()
            if (busy) { operation = ClassyOperation.Failed; interrupted = true }
        }
        val Saver = Saver<ClassyOverlayState<String>, List<String>>(
            save = { it.snapshot() }, restore = { restore(it) })

        fun <T : Any, S : Any> saver(draftSaver: Saver<T, S>): Saver<ClassyOverlayState<T>, List<Any>> =
            Saver(save = { state ->
                val draft = with(draftSaver) { save(state.draft) } ?: return@Saver null
                val baseline = with(draftSaver) { save(state.baseline) } ?: return@Saver null
                listOf(state.isOpen, draft, baseline, state.operation.name, state.error.orEmpty(),
                    state.asksDiscard, state.interrupted)
            }, restore = { values ->
                @Suppress("UNCHECKED_CAST")
                val draft = draftSaver.restore(values[1] as S) ?: return@Saver null
                @Suppress("UNCHECKED_CAST")
                val baseline = draftSaver.restore(values[2] as S) ?: return@Saver null
                ClassyOverlayState(baseline, values[0] as Boolean).apply {
                    this.draft = draft
                    operation = ClassyOperation.valueOf(values[3] as String)
                    error = (values[4] as String).ifBlank { null }
                    asksDiscard = values[5] as Boolean; interrupted = values[6] as Boolean
                    if (busy) { operation = ClassyOperation.Failed; interrupted = true }
                }
            })
    }
}

fun ClassyOverlayState(initialDraft: String = "", initiallyOpen: Boolean = false): ClassyOverlayState<String> =
    ClassyOverlayState<String>(initialDraft, initiallyOpen)

@Composable
fun rememberClassyOverlayState(initialDraft: String = "", initiallyOpen: Boolean = false) =
    rememberSaveable(saver = ClassyOverlayState.Saver) { ClassyOverlayState(initialDraft, initiallyOpen) }

@Composable
fun <T : Any, S : Any> rememberClassyOverlayState(initialDraft: T, draftSaver: Saver<T, S>,
    initiallyOpen: Boolean = false): ClassyOverlayState<T> =
    rememberSaveable(saver = ClassyOverlayState.saver(draftSaver)) { ClassyOverlayState(initialDraft, initiallyOpen) }
