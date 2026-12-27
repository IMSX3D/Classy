package com.imsx3d.classy.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.AtomicFile
import com.imsx3d.classy.ui.classy.background.ImageBackgroundPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

object ScheduleBackgroundStore {
    private val mutex = Mutex()
    internal val updateLock = Any()
    private var committedPendingCleanup = false
    internal var recoveryFactory: (Context) -> BackgroundImportRecovery = { BackgroundImportRecovery(it) }
    val revision = MutableStateFlow(0L)
    fun file(context: Context) = File(context.filesDir, "schedule-background.jpg")

    private val studioImageName = Regex("[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}\\.jpg")
    private fun studioImages(context: Context) = File(context.filesDir, "studio-images")
    internal fun hasStudioImages(context: Context) = studioImages(context).isDirectory

    internal fun resolveImage(context: Context, reference: String?): File? = when {
        reference == file(context).name -> file(context)
        reference != null && studioImageName.matches(reference) -> File(studioImages(context), reference)
        else -> null
    }?.takeIf { it.isFile && it.length() > 0L }

    internal fun pruneStudioImages(context: Context, retained: Set<String>) = synchronized(updateLock) {
        val directory = studioImages(context)
        directory.listFiles()?.forEach { file ->
            if (file.name !in retained && (studioImageName.matches(file.name) ||
                    file.name.startsWith(".pending-") && file.name.endsWith(".tmp"))) file.delete()
        }
        directory.delete()
        Unit
    }

    internal suspend fun <T> stageStudioImage(context: Context, uri: Uri, publish: (String) -> T): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            withPreparedImage(context, uri) { bitmap ->
                synchronized(updateLock) {
                    val directory = studioImages(context)
                    check(directory.isDirectory || directory.mkdir())
                    val reference = "${UUID.randomUUID()}.jpg"
                    val target = File(directory, reference)
                    val pending = File.createTempFile(".pending-", ".tmp", directory)
                    try {
                        writeImage(bitmap, pending)
                        check(!target.exists() && pending.renameTo(target)) { "Could not stage image" }
                        publish(reference)
                    } finally {
                        pending.delete()
                    }
                }
            }
        }
    }

    internal fun recover(context: Context) = synchronized(updateLock) {
        val alreadyPublished = committedPendingCleanup
        val complete = recoveryFactory(context).recover(preferCommitted = alreadyPublished)
        val restoredLegacy = !complete && restoreLegacyImage(context)
        if ((complete && !alreadyPublished) || restoredLegacy) revision.value++
        if (alreadyPublished) committedPendingCleanup = false
    }

    private fun restoreLegacyImage(context: Context): Boolean {
        val target = file(context)
        val backup = File("${target.path}.bak")
        if (!backup.isFile || jpegState(backup) != JpegState.Complete) return false
        // Old AtomicFile could leave a partial base beside .bak. A complete base may be a later import.
        if (target.exists() && (!target.isFile || jpegState(target) != JpegState.Interrupted)) return false
        // JPEG markers alone can survive corruption. Check decodability before replacing any bytes.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(backup.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        val sample = (maxOf(bounds.outWidth, bounds.outHeight) / 256).coerceAtLeast(1)
        val probe = BitmapFactory.decodeFile(backup.path, BitmapFactory.Options().apply {
            inSampleSize = sample
        }) ?: return false
        probe.recycle()
        Files.move(backup.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        return true
    }

    private enum class JpegState { Complete, Interrupted, Unknown }

    // Both the original and current stores write Bitmap.compress JPEGs, with SOI and EOI at the ends.
    private fun jpegState(file: File): JpegState = RandomAccessFile(file, "r").use { stream ->
        val length = stream.length()
        if (length == 0L) return@use JpegState.Interrupted
        if (length == 1L) return@use if (stream.read() == 0xff) JpegState.Interrupted else JpegState.Unknown
        if (stream.readUnsignedShort() != 0xffd8) return@use JpegState.Unknown
        if (length < 4L) return@use JpegState.Interrupted
        stream.seek(length - 2)
        if (stream.readUnsignedShort() == 0xffd9) JpegState.Complete else JpegState.Interrupted
    }

    enum class ImportResult { Imported, ImportedPendingCleanup }

    suspend fun import(context: Context, uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        mutex.withLock {
            recover(context)
            withPreparedImage(context, uri) { result ->
                synchronized(updateLock) {
                    recover(context)
                    val recovery = recoveryFactory(context)
                    val plan = ImageBackgroundPreferences.prepareImport(context, file(context).name)
                    try {
                        writeImage(result, recovery.candidate)
                        recovery.replace(plan)
                        committedPendingCleanup = true
                        revision.value++
                        try {
                            recovery.finish()
                            committedPendingCleanup = false
                            ImportResult.Imported
                        } catch (_: Exception) {
                            ImportResult.ImportedPendingCleanup
                        }
                    } catch (failure: Exception) {
                        runCatching { recovery.cleanIfUnregistered() }.exceptionOrNull()?.let(failure::addSuppressed)
                        throw failure
                    }
                }
            }
        }
    }

    private fun writeImage(bitmap: Bitmap, file: File) {
        file.outputStream().use { stream ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream))
            stream.fd.sync()
        }
    }

    private suspend fun <T> withPreparedImage(context: Context, uri: Uri, use: (Bitmap) -> T): T {
        val temporary = File.createTempFile("wallpaper-", ".source", context.cacheDir)
        var decoded: Bitmap? = null
        var oriented: Bitmap? = null
        try {
            return RandomAccessFile(temporary, "rw").use { source ->
                check(temporary.delete())
                requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 20 * 1024 * 1024) { "image too large" }
                        source.write(buffer, 0, count)
                    }
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                source.seek(0L)
                BitmapFactory.decodeFileDescriptor(source.fd, null, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0) { "invalid image" }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
                source.seek(0L)
                val bitmap = requireNotNull(BitmapFactory.decodeFileDescriptor(source.fd, null,
                    BitmapFactory.Options().apply { inSampleSize = sample }))
                decoded = bitmap
                source.seek(0L)
                val exif = runCatching { ExifInterface(source.fd).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }.getOrDefault(1)
                val matrix = Matrix().apply {
                    when (exif) {
                        2 -> setScale(-1f, 1f)
                        3 -> setRotate(180f)
                        4 -> setScale(1f, -1f)
                        5 -> { setRotate(90f); postScale(-1f, 1f) }
                        6 -> setRotate(90f)
                        7 -> { setRotate(270f); postScale(-1f, 1f) }
                        8 -> setRotate(270f)
                    }
                }
                val result = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                oriented = result
                coroutineContext.ensureActive()
                use(result)
            }
        } finally {
            if (oriented !== decoded) oriented?.recycle()
            decoded?.recycle()
            temporary.delete()
        }
    }

    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        mutex.withLock {
            synchronized(updateLock) {
                recover(context)
                AtomicFile(file(context)).delete()
                revision.value++
            }
        }
    }
}
