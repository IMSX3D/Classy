package com.imsx3d.classy.ui.screen.studio

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.imsx3d.classy.data.ScheduleBackgroundStore
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.UUID

internal class StudioStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "color-studio-v1.json"))
    private companion object { val lock = Any() }
    fun hasDocument(): Boolean = synchronized(lock) { file.baseFile.exists() || File(file.baseFile.path + ".bak").exists() }
    fun read(): StudioLibrary = synchronized(lock) { if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) StudioLibrary()
        else file.openRead().bufferedReader().use { StudioJson.decodeLibrary(it.readText()).getOrThrow() } }
    fun write(value: StudioLibrary) = synchronized(lock) {
        val bytes = StudioJson.encodeLibrary(value).toByteArray(Charsets.UTF_8)
        val out = file.startWrite()
        try { out.write(bytes); file.finishWrite(out) }
        catch (error: Exception) { file.failWrite(out); throw error }
    }
    fun writeVerified(value: StudioLibrary) = synchronized(lock) {
        write(value)
        check(read() == value) { "Studio changes were not stored" }
    }
}

private var studioPreviewStarted = false
internal fun recoverStudioPhotos(context: Context) = synchronized(ScheduleBackgroundStore.updateLock) {
    if (!studioPreviewStarted) pruneStudioPhotoReferences(context)
}

internal fun pruneStudioPhotoReferences(context: Context, store: StudioStore = StudioStore(context),
    previewReferences: Set<String> = emptySet()) = synchronized(ScheduleBackgroundStore.updateLock) {
    if (ScheduleBackgroundStore.hasStudioImages(context)) runCatching {
        val journal = StudioCompletionJournal(context)
        val intentReferences = if (journal.exists()) journal.read().draft.photoReferences() else emptySet()
        val retained = store.read().imageReferences() + previewReferences + intentReferences +
            listOfNotNull(StudioPreferences.readBackground(context)?.params?.localRef)
        ScheduleBackgroundStore.pruneStudioImages(context, retained)
    }
    Unit
}
internal inline fun leaveCleanWithoutUnloadedLibrary(libraryLoaded: Boolean, clearLibrary: () -> Unit): Boolean {
    if (libraryLoaded) clearLibrary()
    return true
}

internal class StudioViewModel(context: Context, page: StudioPage,
    private val completionFactory: (Context) -> StudioCompletionCoordinator = {
        StudioCompletionCoordinator(it, com.imsx3d.classy.SleepyApp.get().repository)
    },
) : ViewModel() {
    private val initialPage = page
    @android.annotation.SuppressLint("StaticFieldLeak")
    private val context = context.applicationContext
    private val store = StudioStore(this.context)
    private val completion by lazy { completionFactory(this.context) }
    private var library = StudioLibrary()
    private val previewOwnership = StudioPreviewOwnership()
    private val history = StudioHistory()
    @Volatile private var libraryLoaded = false
    @Volatile private var completed = false
    private val commands = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private var pendingDraftWrite: StudioDraft? = null
    private var draftWriteQueued = false
    private val mutable = MutableStateFlow(StudioState())
    val state = mutable.asStateFlow()
    init {
        viewModelScope.launch(Dispatchers.IO) {
            synchronized(ScheduleBackgroundStore.updateLock) { studioPreviewStarted = true }
            load(page)
            for (command in commands) command()
        }
    }
    private fun load(page: StudioPage) {
        libraryLoaded = false
        try {
            library = store.read()
            val saved = library.draft?.takeUnless { StudioPreferences.prefs(this@StudioViewModel.context)
                .getString(StudioPreferences.SESSION,null) == it.sessionId }
            val draft = saved?.copy(
                baseline = saved.baseline.copy(background = saved.baseline.background.withoutDecorativeMode()),
                value = saved.value.copy(background = saved.value.background.withoutDecorativeMode()),
            ) ?: StudioPreferences.capture(this@StudioViewModel.context).let {
                StudioDraft(UUID.randomUUID().toString(), it, it, page,
                    if (context.resources.configuration.fontScale >= 2f) 2 else 1)
            }
            StudioPreferences.courseParams(draft.value.courseColors)
            library = library.copy(draft = draft)
            store.writeVerified(library)
            libraryLoaded = true
            pruneImages()
            synchronized(this) {
                mutable.publishStudioLoad(StudioState(draft, library.schemes, restored = saved != null,
                    previewTarget = previewOwnership.present(draft)))
            }
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { synchronized(this) {
            previewOwnership.present(null)
            mutable.publishStudioLoad(StudioState(error = true))
        } }
    }
    @Synchronized fun enter(page: StudioPage) {
        if (!completed && !(mutable.value.error && mutable.value.draft == null)) return
        if (!completed && mutable.value.busy) return
        completed = false
        history.clear()
        previewOwnership.present(null)
        mutable.value = StudioState()
        commands.trySend { load(page) }
    }
    @Synchronized fun retryLoad() {
        val loading = mutable.value
        if (!loading.error || loading.draft != null || loading.busy || !mutable.compareAndSet(loading, StudioState())) return
        commands.trySend { load(initialPage) }
    }
    @Synchronized fun edit(continuous: Boolean = false, transform: (StudioDraft) -> StudioDraft) {
        val current = mutable.value
        if (current.busy || current.comparing || current.completionPending || completed) return
        val before = current.draft ?: return
        val next = transform(before)
        if (before == next) return
        history.update(before, next, continuous)
        publishEdit(before, next)
    }

    @Synchronized fun finishGesture() {
        val draft = mutable.value.draft ?: return
        history.finish(draft)
        mutable.update { it.withHistory() }
    }

    @Synchronized fun undo() = moveHistory(history::undo)

    @Synchronized fun redo() = moveHistory(history::redo)

    @Synchronized fun resetPage() = edit { draft -> draft.copy(value = draft.pageDefaults(mutable.value.schemes)) }

    @Synchronized fun selectCourse(course: com.imsx3d.classy.data.entity.CourseEntity) = edit {
        it.copy(page = StudioPage.Courses, selectedCourseId = course.id.takeIf { id -> id > 0 }, courseScope = StudioCourseScope.Course)
    }
    @Synchronized fun selectPage(page: StudioPage) = edit {
        it.copy(page = page, selectedCourseId = if (page == StudioPage.Courses) null else it.selectedCourseId)
    }
    @Synchronized fun changeCourseColor(courses: List<com.imsx3d.classy.data.entity.CourseEntity>, hex: String) =
        edit { it.withCourseColor(courses, hex) }
    @Synchronized fun resetCourse(courses: List<com.imsx3d.classy.data.entity.CourseEntity>) =
        edit { it.resetSelectedCourse(courses) }

    @Synchronized fun compare(held: Boolean) {
        val current = mutable.value
        val draft = current.draft ?: return
        if (held == current.comparing || held && (current.busy || completed || !draft.dirty)) return
        val display = if (held) draft.copy(value = draft.baseline) else draft
        val target = previewOwnership.present(display)
        mutable.update { it.copy(comparing = held, previewTarget = target) }
    }

    private fun moveHistory(move: (StudioDraft) -> StudioDraft?) {
        val current = mutable.value
        if (current.busy || current.comparing || current.completionPending || completed) return
        val before = current.draft ?: return
        val value = move(before)
        if (value == null) mutable.update { it.withHistory() }
        else publishEdit(before, value)
    }

    private fun StudioState.withHistory() = copy(canUndo = history.canUndo, canRedo = history.canRedo)

    private fun publishEdit(before: StudioDraft, next: StudioDraft) {
        val current = mutable.value
        val target = previewOwnership.present(next)
        val imageChanged = before.value.background.mode != next.value.background.mode || target !== current.previewTarget
        mutable.update { it.copy(draft = next, error = false, previewTarget = target,
                imageError = it.imageError.takeUnless { imageChanged }).withHistory() }
        pendingDraftWrite = next
        if (draftWriteQueued) return
        draftWriteQueued = true
        val queued = commands.trySend {
            val pending = synchronized(this) {
                pendingDraftWrite.also { pendingDraftWrite = null; draftWriteQueued = false }
            }
            if (pending != null) try {
                library = library.copy(draft = pending)
                store.write(library)
            }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { mutable.update { it.copy(error = true) } }
        }
        if (queued.isFailure) {
            draftWriteQueued = false
            mutable.update { it.copy(error = true) }
        }
    }

    @Synchronized fun imagePickerFailed(session: String) {
        mutable.update {
            if (!completed && !it.busy && it.draft?.sessionId == session) it.copy(imageError = StudioImageError.Picker)
            else it
        }
    }

    @Synchronized fun acceptImage(session: String, uri: Uri) {
        if (completed || mutable.value.comparing) return
        val claim = mutable.claimPicker(session) ?: return
        val queued = commands.trySend {
            val draft = library.draft?.takeIf { libraryLoaded && !completed && claim.owns(mutable.value, it) }
            if (draft == null) {
                mutable.update { claim.complete(it) }
                return@trySend
            }
            var staged = false
            try {
                val next = ScheduleBackgroundStore.stageStudioImage(context, uri) { reference ->
                    staged = true
                    check(!completed && claim.owns(mutable.value, library.draft))
                    val background = StudioPreferences.backgroundDraft(draft.value.background)
                    val adjusted = background.image.forNewImage().let { it.copy(look = it.look.copy(horizontal = .5f, vertical = .5f, zoom = 1f)) }
                    val value = draft.value.copy(background = StudioPreferences.background(background.copy(image = adjusted), reference).copy(mode = "image"))
                    draft.copy(value = value).also { next ->
                        val updated = library.copy(draft = next)
                        store.writeVerified(updated)
                        library = updated
                    }
                }
                synchronized(this) {
                    val current = mutable.value
                    check(claim.owns(current, library.draft))
                    history.update(draft, next, continuous = false)
                    val target = previewOwnership.present(next)
                    mutable.update { claim.complete(it, draft = next).copy(previewTarget = target).withHistory() }
                }
                pruneImages()
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) {
                pruneImages()
                mutable.update { claim.complete(it, error = if (staged) StudioImageError.Save else StudioImageError.Read) }
            }
        }
        if (queued.isFailure) mutable.update { claim.complete(it, error = StudioImageError.Save) }
    }

    @Synchronized fun removeImage() {
        val current = mutable.value
        if (current.busy || current.comparing || completed || current.draft?.value?.background?.params?.localRef == null) return
        if (!mutable.compareAndSet(current, current.copy(busy = true, imageError = null))) return
        val queued = commands.trySend {
            try {
                val draft = requireNotNull(current.draft)
                val photo = draft.value.background
                val next = draft.copy(value = draft.value.copy(background = photo.copy(
                    mode = if (photo.mode == "image") "none" else photo.mode, params = photo.params.copy(localRef = null))))
                val updated = library.copy(draft = next)
                store.writeVerified(updated)
                library = updated
                synchronized(this) {
                    history.update(draft, next, continuous = false)
                    val target = previewOwnership.present(next)
                    mutable.update { it.copy(draft = next, busy = false, imageError = null, previewTarget = target).withHistory() }
                }
                pruneImages()
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { mutable.update { it.copy(busy = false, imageError = StudioImageError.Save) } }
        }
        if (queued.isFailure) mutable.update { it.copy(busy = false, imageError = StudioImageError.Save) }
    }

    fun previewAttached(host: Any, presented: StudioPreviewTarget?) = previewOwnership.attach(host, presented)

    fun imagePreviewSettled(host: Any, presented: StudioPreviewTarget) {
        commands.trySend {
            previewOwnership.settled(host, presented)
            pruneImages()
        }
    }

    fun previewDisposed(host: Any) {
        commands.trySend {
            previewOwnership.detach(host)
            pruneImages()
        }
    }

    private fun pruneImages() {
        if (!libraryLoaded) return
        val retained = synchronized(this) {
            val live = if (completed) emptySet() else mutable.value.draft.photoReferences() + library.draft.photoReferences()
            previewOwnership.retainedReferences() + live + if (completed) emptySet() else history.photoReferences()
        }
        pruneStudioPhotoReferences(context, store, retained)
    }
    @Synchronized fun leaveClean(): Boolean {
        val current = mutable.value
        if (current.busy || current.comparing || current.completionPending || current.draft?.dirty == true || completed) return false
        if (!mutable.compareAndSet(current, current.copy(busy = true))) return false
        completed = true
        commands.trySend {
            leaveCleanWithoutUnloadedLibrary(libraryLoaded) {
                if (library.draft?.dirty == false) {
                    val next = library.copy(draft = null)
                    try {
                        store.writeVerified(next)
                        library = next
                        pruneImages()
                    }
                    catch (failure: Exception) { android.util.Log.w("Studio", "Could not clear clean draft", failure) }
                }
            }
        }
        return true
    }
    suspend fun confirmSchemeAction(action: StudioSchemeActionDraft): Boolean = when (action.kind) {
        StudioSchemeAction.Save -> mutateLibrary { documents, draft ->
            val background = draft.value.background
            require(background.mode != "image" || ScheduleBackgroundStore.resolveImage(context, background.params.localRef) != null)
            documents.saveScheme(draft.value, action.name)
        }
        StudioSchemeAction.Rename -> mutateLibrary { documents, _ -> documents.renameScheme(action.schemeId, action.name) }
        StudioSchemeAction.Copy -> mutateLibrary { documents, _ -> documents.duplicateScheme(action.schemeId, action.name) }
        StudioSchemeAction.Delete -> mutateLibrary { documents, _ -> documents.deleteScheme(action.schemeId) }
        StudioSchemeAction.Reset -> writeLibrary { draft ->
            val next = draft.copy(value = StudioScheme(theme = StudioTheme.implicit()).appearance(), courseEdits = emptyList())
            val updated = store.read().copy(draft = next)
            store.writeVerified(updated)
            updated to next
        }
    }

    private suspend fun mutateLibrary(operation: (StudioDocuments, StudioDraft) -> StudioLibrary): Boolean = writeLibrary { draft ->
        val documents = StudioDocuments(
            { if (store.hasDocument()) StudioJson.encodeLibrary(store.read()) else null },
            { raw -> store.writeVerified(StudioJson.decodeLibrary(raw).getOrThrow()) },
        )
        operation(documents, draft) to draft
    }

    private suspend fun writeLibrary(write: (StudioDraft) -> Pair<StudioLibrary, StudioDraft>): Boolean {
        val result = CompletableDeferred<Boolean>()
        synchronized(this) {
            val snapshot = mutable.value
            val draft = snapshot.draft ?: return false
            if (snapshot.busy || snapshot.comparing || snapshot.completionPending || completed) return false
            if (!mutable.compareAndSet(snapshot, snapshot.copy(busy = true, error = false))) return false
            val queued = commands.trySend {
                try {
                    val (updated, next) = write(draft)
                    library = updated
                    synchronized(this) {
                        if (StudioEditSnapshot(draft) != StudioEditSnapshot(next)) history.update(draft, next, continuous = false)
                        val target = previewOwnership.present(next)
                        mutable.update { it.copy(draft = next, schemes = updated.schemes, busy = false, previewTarget = target).withHistory() }
                    }
                    pruneImages()
                    result.complete(true)
                } catch (cancel: CancellationException) { result.cancel(cancel); throw cancel }
                catch (_: Exception) {
                    mutable.update { it.copy(busy = false) }
                    result.complete(false)
                }
            }
            if (queued.isFailure) {
                mutable.update { it.copy(busy = false) }
                return false
            }
        }
        return result.await()
    }
    suspend fun finish() = close(save = true)
    suspend fun discard() = close(save = false)
    suspend fun cancelPendingCompletion(): Boolean {
        val result = CompletableDeferred<Boolean>()
        synchronized(this) {
            val current = mutable.value
            if (current.busy || current.comparing || completed || !current.completionPending) return false
            if (!mutable.compareAndSet(current, current.copy(busy = true, error = false))) return false
            val queued = commands.trySend {
                try {
                    completion.cancelPending()
                    synchronized(this) {
                        completed = true
                        mutable.update { it.copy(completionPending = false) }
                    }
                    result.complete(true)
                } catch (cancel: CancellationException) { result.cancel(cancel); throw cancel }
                catch (failure: Exception) {
                    mutable.update { it.copy(busy = false, error = true, completionPending = completion.pending()) }
                    result.completeExceptionally(failure)
                }
            }
            if (queued.isFailure) {
                mutable.update { it.copy(busy = false, error = true) }
                return false
            }
        }
        return result.await()
    }
    private suspend fun close(save: Boolean) {
        val result = CompletableDeferred<Unit>()
        synchronized(this) {
            val snapshot = mutable.value
            check(!snapshot.busy && !snapshot.comparing && !completed)
            val draft = requireNotNull(snapshot.draft)
            check(mutable.compareAndSet(snapshot, snapshot.copy(busy = true, error = false)))
            val queued = commands.trySend {
                try {
                    if (save && draft.dirty) completion.complete(draft)
                    else {
                        check(!completion.pending()) { "A save is awaiting recovery" }
                        store.writeVerified(library.copy(draft = null))
                    }
                    library = library.copy(draft = null)
                    if (save && draft.dirty) com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(context)
                    synchronized(this) { completed = true }
                    pruneImages()
                    result.complete(Unit)
                } catch (cancel: CancellationException) { result.cancel(cancel); throw cancel }
                catch (error: Exception) {
                    synchronized(this) {
                        mutable.update { it.copy(busy = false, error = true, completionPending = completion.pending()) }
                    }
                    result.completeExceptionally(error)
                }
            }
            if (queued.isFailure) {
                mutable.update { it.copy(busy = false, error = true) }
                error("Studio writer closed")
            }
        }
        result.await()
    }
}
