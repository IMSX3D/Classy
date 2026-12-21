package com.imsx3d.classy.data

import android.content.Context
import com.imsx3d.classy.ui.classy.background.ImageBackgroundPreferences
import com.imsx3d.classy.ui.screen.studio.StudioPreferences
import com.imsx3d.classy.ui.screen.studio.commitStudioValues
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

@Serializable
internal enum class BackgroundImportPreferences {
    @SerialName("sleepy_prefs") Active,
    @SerialName("schedule_image_look") Legacy;

    fun prefs(context: Context) = when (this) {
        Active -> StudioPreferences.prefs(context)
        Legacy -> context.getSharedPreferences(ImageBackgroundPreferences.FILE, Context.MODE_PRIVATE)
    }

    fun keys() = when (this) {
        Active -> setOf(StudioPreferences.BACKGROUND)
        Legacy -> ImageBackgroundPreferences.importKeys
    }
}

internal data class BackgroundImportPlan(
    val target: BackgroundImportPreferences,
    val values: Map<String, Any>,
)

internal class BackgroundImportRecovery(
    private val context: Context,
    private val deletePendingRecord: (File) -> Unit = { Files.delete(it.toPath()) },
) {
    private val target = ScheduleBackgroundStore.file(context)
    val candidate = File(target.parentFile, "schedule-background-import.candidate.jpg")
    private val pending = File(target.parentFile, "schedule-background-import.pending.json")
    private val pendingTemp = File(target.parentFile, "schedule-background-import.pending.tmp")

    fun replace(plan: BackgroundImportPlan) {
        val prefs = plan.target.prefs(context)
        val record = Record(1, target.digest(), checkNotNull(candidate.digest()), plan.target,
            snapshot(prefs.all, plan.target.keys()), snapshot(plan.values, plan.target.keys()))
        pendingTemp.outputStream().use { stream ->
            stream.write(Json.encodeToString(record).toByteArray(Charsets.UTF_8))
            stream.fd.sync()
        }
        move(pendingTemp, pending)
        try {
            commitStudioValues(prefs, plan.values)
            move(candidate, target)
        } catch (failure: Exception) {
            runCatching { recover() }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    fun finish() { deletePendingRecord(pending) }

    fun recover(preferCommitted: Boolean = false): Boolean {
        val raw = try {
            Files.readAllBytes(pending.toPath()).toString(Charsets.UTF_8)
        } catch (_: NoSuchFileException) {
            cleanUnregisteredFiles()
            return false
        }
        val record = Json.decodeFromString<Record>(raw)
        val fileDigest = target.digest()
        val candidateDigest = candidate.digest()
        check(candidateDigest == null || candidateDigest == record.newDigest) { "Unrecognized background candidate" }
        val complete = when {
            preferCommitted && fileDigest == record.newDigest -> {
                check(candidateDigest == null) { "Unexpected candidate after background replacement" }
                true
            }
            fileDigest == record.oldDigest -> false
            fileDigest == record.newDigest -> {
                check(candidateDigest == null) { "Unexpected candidate after background replacement" }
                true
            }
            else -> error("Unrecognized background image")
        }
        if (record.preferences == BackgroundImportPreferences.Legacy) {
            check(!StudioPreferences.prefs(context).contains(StudioPreferences.BACKGROUND)) { "Background preferences changed" }
        }
        val prefs = record.preferences.prefs(context)
        val current = snapshot(prefs.all, record.preferences.keys())
        check(current == record.before || current == record.after) { "Background preferences changed" }
        val restored = if (complete) record.after else record.before
        commitStudioValues(prefs, restored.mapValues { (_, value) -> value?.value() })
        cleanUnregisteredFiles()
        deletePendingRecord(pending)
        return complete
    }

    fun cleanIfUnregistered() {
        if (Files.notExists(pending.toPath())) cleanUnregisteredFiles()
    }

    private fun cleanUnregisteredFiles() {
        Files.deleteIfExists(candidate.toPath())
        Files.deleteIfExists(pendingTemp.toPath())
    }

    @Serializable
    private data class Record(
        val version: Int,
        val oldDigest: String?,
        val newDigest: String,
        val preferences: BackgroundImportPreferences,
        val before: Map<String, PreferenceValue?>,
        val after: Map<String, PreferenceValue?>,
    ) {
        init {
            val digestPattern = Regex("[0-9a-f]{64}")
            require(version == 1 && (oldDigest == null || oldDigest.matches(digestPattern)) && newDigest.matches(digestPattern))
            require(before.keys == preferences.keys() && after.keys == before.keys && after.values.none { it == null })
            before.values.forEach { it?.value() }
            after.values.forEach { it?.value() }
        }
    }

    @Serializable
    private data class PreferenceValue(val type: String, val contents: List<String>) {
        fun value(): Any = when (type) {
            "string" -> contents.single()
            "int" -> contents.single().toInt()
            "long" -> contents.single().toLong()
            "float" -> Float.fromBits(contents.single().toInt())
            "boolean" -> contents.single().toBooleanStrict()
            "strings" -> contents.toSet()
            else -> error("Unknown background preference type")
        }
    }

    private fun snapshot(values: Map<String, *>, keys: Set<String>) = keys.associateWith { key ->
        when (val value = values[key]) {
            null -> null
            is String -> PreferenceValue("string", listOf(value))
            is Int -> PreferenceValue("int", listOf(value.toString()))
            is Long -> PreferenceValue("long", listOf(value.toString()))
            is Float -> PreferenceValue("float", listOf(value.toRawBits().toString()))
            is Boolean -> PreferenceValue("boolean", listOf(value.toString()))
            is Set<*> -> PreferenceValue("strings", value.map { it as String }.sorted())
            else -> error("Unsupported background preference type")
        }
    }

    private fun File.digest(): String? {
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            Files.newInputStream(toPath()).use { stream ->
                val buffer = ByteArray(8192)
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
        } catch (_: NoSuchFileException) {
            return null
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun move(from: File, to: File) {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }
}
