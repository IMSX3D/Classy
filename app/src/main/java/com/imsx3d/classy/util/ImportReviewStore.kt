package com.imsx3d.classy.util

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.util.UUID

object ImportReviewStore {
    private fun file(context: Context, token: String): File {
        require(UUID.fromString(token).toString() == token)
        return File(File(context.filesDir, "import-reviews").apply { mkdirs() }, "$token.txt")
    }
    fun save(context: Context, text: String): String {
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size <= BoundedImportReader.MAX_BYTES)
        val token = UUID.randomUUID().toString()
        val target = AtomicFile(file(context, token))
        val stream = target.startWrite()
        try { stream.write(bytes); target.finishWrite(stream) }
        catch (e: Exception) { target.failWrite(stream); throw e }
        return token
    }
    fun read(context: Context, token: String): String = file(context, token).inputStream().use { BoundedImportReader.read(it) }
    fun discard(context: Context, token: String) { file(context, token).delete() }
}
