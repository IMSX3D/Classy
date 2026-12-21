package com.imsx3d.classy.diagnostics

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class DiagnosticProblem { IMPORT, REMINDER, WIDGET, DISPLAY, CRASH, DATA, OTHER }

object DiagnosticPackage {
    fun withNote(entries: Map<String, ByteArray>, note: String): Map<String, ByteArray> = entries.toMutableMap().apply {
        remove("note.txt")
        if (note.isNotBlank()) put("note.txt", DiagnosticRedactor().text(note.take(4000)).toByteArray(Charsets.UTF_8))
    }
    fun entries(logs: Map<String, ByteArray>, environment: String, note: String,
        importCapture: ByteArray?, screenshots: List<ByteArray>, instructions: String): Map<String, ByteArray> =
        entries(DiagnosticLogSnapshot.read(logs), environment, note, importCapture, screenshots, instructions)

    fun entries(logs: DiagnosticLogSnapshot, environment: String, note: String,
        importCapture: ByteArray?, screenshots: List<ByteArray>, instructions: String,
        skippedLineText: (Int) -> String = { "有 $it 行损坏，已跳过" }): Map<String, ByteArray> = buildMap {
        val summary = if (logs.skippedLines == 0) instructions else instructions.lineSequence().joinToString("\n") {
            if (it.startsWith("environment.json")) "$it ${skippedLineText(logs.skippedLines)}" else it
        }
        put("说明.txt", summary.toByteArray(Charsets.UTF_8))
        logs.files.forEach { (name, bytes) ->
            require(name.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}\\.jsonl")))
            put("events/$name", bytes)
        }
        put("environment.json", environment.toByteArray(Charsets.UTF_8))
        if (note.isNotBlank()) put("note.txt", DiagnosticRedactor().text(note.take(4000)).toByteArray(Charsets.UTF_8))
        if (importCapture != null) put("teaching-system.zip", importCapture)
        require(screenshots.size <= 3)
        screenshots.forEachIndexed { i, bytes -> put("screenshots/${i+1}.jpg", bytes) }
    }

    internal fun previewArchive(bytes: ByteArray): Map<String, ByteArray> = buildMap {
        var totalBytes = 0
        java.util.zip.ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                require(size < 1000)
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = zip.read(buffer)
                    if (count < 0) break
                    totalBytes += count
                    require(output.size() + count <= 8 * 1024 * 1024 && totalBytes <= 32 * 1024 * 1024)
                    output.write(buffer, 0, count)
                }
                val content = output.toByteArray()
                require(entry.name !in this)
                put(entry.name, content)
            }
        }
        require(isNotEmpty())
    }

    fun zip(entries: Map<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip -> entries.forEach { (name,bytes) ->
            require(!name.startsWith('/') && ".." !in name)
            zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry()
        } }
    }.toByteArray()
}
