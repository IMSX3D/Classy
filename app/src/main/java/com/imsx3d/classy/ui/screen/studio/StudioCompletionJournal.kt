package com.imsx3d.classy.ui.screen.studio

import android.content.Context
import android.util.AtomicFile
import com.imsx3d.classy.data.StudioCommitGate
import com.imsx3d.classy.data.repository.ScheduleRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

@Serializable
internal data class StudioPreferenceBackup(
    val strings: Map<String, String> = emptyMap(), val floats: Map<String, Float> = emptyMap(),
    val booleans: Map<String, Boolean> = emptyMap(), val absent: Set<String> = emptySet(),
) {
    fun values(): Map<String, Any?> = buildMap {
        putAll(strings)
        putAll(floats)
        putAll(booleans)
        absent.forEach { put(it, null) }
    }
    companion object {
        fun capture(context: Context): StudioPreferenceBackup {
            val values = StudioPreferences.prefs(context).all
            val keys = StudioPreferences.activeValues(StudioPreferences.capture(context), "backup").keys
            return StudioPreferenceBackup(
                keys.mapNotNull { key -> (values[key] as? String)?.let { key to it } }.toMap(),
                keys.mapNotNull { key -> (values[key] as? Float)?.let { key to it } }.toMap(),
                keys.mapNotNull { key -> (values[key] as? Boolean)?.let { key to it } }.toMap(),
                keys.filterNot(values::containsKey).toSet(),
            ).also { backup -> require(backup.values().keys == keys) }
        }
    }
}
@Serializable
internal data class StudioCommitIntent(val draft: StudioDraft, val preferencesBefore: StudioPreferenceBackup)
@Serializable
private data class StudioIntentEnvelope(val session: String, val digest: String, val payload: String)
@Serializable
private data class StudioIntentReceipt(val session: String, val digest: String)
internal class StudioIntentUnavailable : IllegalStateException("No consistent appearance save record is available")

/** Two independently durable copies precede all course writes. Corrupt bytes stay in a local archive. */
internal class StudioCompletionJournal(private val context: Context) {
    private val primary = File(context.filesDir, "studio-completion-v1.json")
    private val replica = File(context.filesDir, "studio-completion-replica-v1.json")
    private val receipt = File(context.filesDir, "studio-completion-retired-v1.json")
    private val receiptReplica = File(context.filesDir, "studio-completion-retired-replica-v1.json")
    private val cancelRecord = File(context.filesDir, "studio-completion-cancel-v1.json")
    private val cancelReplica = File(context.filesDir, "studio-completion-cancel-replica-v1.json")
    private val candidates get() = listOf(primary, File(primary.path + ".bak"), replica, File(replica.path + ".bak"))
    fun exists() = candidates.any(File::exists)
    private fun payload(intent: StudioCommitIntent) = StudioJson.format.encodeToString(intent)
    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }
    private fun decode(file: File): StudioCommitIntent? = try {
        val raw = file.readText()
        val envelope = runCatching { StudioJson.format.decodeFromString<StudioIntentEnvelope>(raw) }.getOrNull()
        if (envelope != null) {
            check(digest(envelope.payload.toByteArray(Charsets.UTF_8)) == envelope.digest)
            StudioJson.format.decodeFromString<StudioCommitIntent>(envelope.payload).also {
                check(it.draft.sessionId == envelope.session)
            }
        } else {
            StudioJson.format.decodeFromString<StudioCommitIntent>(raw)
        }
    } catch (_: Exception) { null }
    fun read(): StudioCommitIntent {
        val valid = candidates.filter(File::isFile).mapNotNull(::decode)
        if (valid.isEmpty() || valid.any { it != valid.first() }) throw StudioIntentUnavailable()
        return valid.first()
    }
    private fun matches(intent: StudioCommitIntent, files: List<File>): Boolean {
        val recorded = files.filter(File::isFile).mapNotNull { file ->
            runCatching { StudioJson.format.decodeFromString<StudioIntentReceipt>(file.readText()) }.getOrNull()
        }
        val expected = StudioIntentReceipt(intent.draft.sessionId, digest(payload(intent).toByteArray(Charsets.UTF_8)))
        return recorded.any { it == expected }
    }
    private fun isRetired(intent: StudioCommitIntent) = matches(intent,
        listOf(receipt, File(receipt.path + ".bak"), receiptReplica, File(receiptReplica.path + ".bak")))
    fun cancellationRequested(intent: StudioCommitIntent) = matches(intent,
        listOf(cancelRecord, File(cancelRecord.path + ".bak"), cancelReplica, File(cancelReplica.path + ".bak")))
    fun requestCancellation(intent: StudioCommitIntent) {
        val value = StudioIntentReceipt(intent.draft.sessionId, digest(payload(intent).toByteArray(Charsets.UTF_8)))
        val bytes = StudioJson.format.encodeToString(value).toByteArray(Charsets.UTF_8)
        writeAtomic(cancelRecord, bytes)
        writeAtomic(cancelReplica, bytes)
    }
    fun recoverable(): StudioCommitIntent? {
        val intent = read()
        if (isRetired(intent)) {
            deleteCopies()
            return null
        }
        ensureCopies(intent)
        return intent
    }
    fun write(intent: StudioCommitIntent) {
        check(!exists()) { "An appearance save already exists" }
        ensureCopies(intent)
    }
    private fun ensureCopies(intent: StudioCommitIntent) {
        val rawPayload = payload(intent)
        val envelope = StudioIntentEnvelope(intent.draft.sessionId,
            digest(rawPayload.toByteArray(Charsets.UTF_8)), rawPayload)
        val raw = StudioJson.format.encodeToString(envelope).toByteArray(Charsets.UTF_8)
        candidates.filter(File::exists).forEach { file ->
            if (decode(file) == null || !file.readText().contains("\"payload\"")) archive(file)
        }
        writeAtomic(primary, raw)
        writeAtomic(replica, raw)
        check(decode(primary) == intent && decode(replica) == intent) { "Save copies do not match" }
    }
    private fun archive(file: File) {
        check(file.isFile) { "The save record path is unavailable" }
        val bytes = file.readBytes()
        val folder = File(context.filesDir, "studio-recovery-originals").apply { check(exists() || mkdirs()) }
        val destination = File(folder, "${digest(bytes)}-${file.name}")
        if (!destination.exists()) FileOutputStream(destination).use { output -> output.write(bytes); output.fd.sync() }
        check(destination.readBytes().contentEquals(bytes)) { "Could not preserve the original save record" }
    }
    private fun writeAtomic(file: File, bytes: ByteArray) {
        listOf(file, File(file.path + ".bak")).filter(File::exists).forEach { existing ->
            if (existing.isFile && !existing.readBytes().contentEquals(bytes)) archive(existing)
        }
        val atomic = AtomicFile(file)
        val output = atomic.startWrite()
        try { output.write(bytes); atomic.finishWrite(output) }
        catch (failure: Exception) { atomic.failWrite(output); throw failure }
        check(file.readBytes().contentEquals(bytes)) { "Save record verification failed" }
    }
    fun clear(intent: StudioCommitIntent) {
        val value = StudioIntentReceipt(intent.draft.sessionId, digest(payload(intent).toByteArray(Charsets.UTF_8)))
        val bytes = StudioJson.format.encodeToString(value).toByteArray(Charsets.UTF_8)
        writeAtomic(receipt, bytes)
        writeAtomic(receiptReplica, bytes)
        deleteCopies()
    }
    private fun deleteCopies() {
        candidates.filter(File::exists).forEach { check(it.delete()) { "Could not retire the save record" } }
        check(!exists())
    }
}

internal enum class StudioCommitStage { Intent, Database, Preferences, Library, Retired }

internal class StudioCompletionCoordinator(
    private val context: Context, private val repository: ScheduleRepository,
    private val afterStage: (StudioCommitStage) -> Unit = {},
    private val notifyCompleted: suspend () -> Unit = {
        com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(context)
        com.imsx3d.classy.SleepyApp.get().notificationScheduler.requestReschedule()
    },
) {
    private val journal = StudioCompletionJournal(context)
    private val settledSessions = mutableSetOf<String>()
    fun pending() = journal.exists()
    suspend fun complete(draft: StudioDraft) {
        val changed = StudioCommitGate.complete(failureLeavesNoPendingIntent = { !journal.exists() }) {
            if (!journal.exists() && (draft.sessionId in settledSessions ||
                StudioPreferences.prefs(context).getString(StudioPreferences.SESSION, null) == draft.sessionId)) false
            else {
                val intent = if (journal.exists()) journal.recoverable()?.also {
                    require(it.draft.sessionId == draft.sessionId) { "Another appearance save is unfinished" }
                } else StudioCommitIntent(draft, StudioPreferenceBackup.capture(context)).also(journal::write)
                if (intent != null) {
                    afterStage(StudioCommitStage.Intent)
                    resumeIntent(intent)
                }
                settledSessions += draft.sessionId
                true
            }
        }
        if (changed) publishCompleted()
    }
    suspend fun recover(onConsistent: () -> Unit = {}) {
        val changed = StudioCommitGate.complete(failureLeavesNoPendingIntent = { !journal.exists() }) {
            if (!journal.exists()) false else {
                journal.recoverable()?.let { resumeIntent(it) }
                true
            }
        }
        onConsistent()
        if (changed) publishCompleted()
    }
    private suspend fun resumeIntent(intent: StudioCommitIntent) {
        if (journal.cancellationRequested(intent)) cancelIntent(intent) else applyIntent(intent)
    }
    private suspend fun applyIntent(intent: StudioCommitIntent) {
        val draft = intent.draft
        val verifiedLibrary = StudioStore(context).read()
        check(verifiedLibrary.draft == null || verifiedLibrary.draft.sessionId == draft.sessionId)
        repository.commitStudioColors(draft.courseEdits, cancel = false) {
            afterStage(StudioCommitStage.Database)
            val prefs = StudioPreferences.prefs(context)
            val targets = targetValues(draft)
            val before = intent.preferencesBefore.values()
            val current = prefs.all
            check(targets.all { (key, target) -> current[key] == before[key] || current[key] == target }) {
                "Appearance preferences changed after this save started"
            }
            if (targets.any { (key, target) -> current[key] != target })
                StudioPreferences.write(context, draft, notify = false)
            afterStage(StudioCommitStage.Preferences)
            val store = StudioStore(context)
            val library = store.read()
            check(library.draft == null || library.draft.sessionId == draft.sessionId)
            store.writeVerified(library.copy(draft = null))
            afterStage(StudioCommitStage.Library)
            journal.clear(intent)
            afterStage(StudioCommitStage.Retired)
        }
    }
    suspend fun cancelPending(onConsistent: () -> Unit = {}) {
        val changed = StudioCommitGate.complete(failureLeavesNoPendingIntent = { !journal.exists() }) {
            if (!journal.exists()) false else {
                val intent = journal.recoverable()
                if (intent != null) cancelIntent(intent)
                true
            }
        }
        onConsistent()
        if (changed) publishCompleted()
    }
    private suspend fun cancelIntent(intent: StudioCommitIntent) {
        journal.requestCancellation(intent)
        repository.commitStudioColors(intent.draft.courseEdits, cancel = true) {
            val prefs = StudioPreferences.prefs(context)
            val current = prefs.all
            val before = intent.preferencesBefore.values()
            val restore = targetValues(intent.draft).filter { (key, target) -> current[key] == target }
                .mapValues { (key, _) -> before[key] }
            commitStudioValues(prefs, restore)
            val store = StudioStore(context)
            val library = try { store.read() }
                catch (_: kotlinx.serialization.SerializationException) { null }
                catch (_: IllegalArgumentException) { null }
            if (library?.draft?.sessionId == intent.draft.sessionId)
                store.writeVerified(library.copy(draft = null))
            journal.clear(intent)
            settledSessions += intent.draft.sessionId
        }
    }
    private fun targetValues(draft: StudioDraft): Map<String, Any?> {
        val before = StudioPreferences.activeValues(draft.baseline, draft.sessionId)
        return StudioPreferences.activeValues(draft.value, draft.sessionId).filter { (key, value) ->
            key == StudioPreferences.SESSION || before[key] != value
        }
    }
    private suspend fun publishCompleted() {
        StudioPreferences.publish()
        try { notifyCompleted() }
        catch (failure: Exception) {
            android.util.Log.w("Studio", "Appearance is consistent; refresh will retry", failure)
        }
    }
}
