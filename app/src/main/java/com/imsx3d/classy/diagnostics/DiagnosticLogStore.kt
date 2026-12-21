package com.imsx3d.classy.diagnostics

import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.ScheduledFuture
import kotlinx.serialization.json.*

class DiagnosticLogStore(private val directory: File, private val now: () -> Long = System::currentTimeMillis,
    private val maxBytes: Long = 5L * 1024 * 1024, startWorker: Boolean = true) : AutoCloseable {
    private val lock = Any()
    private val queue = ArrayBlockingQueue<Pair<Long, String>>(512)
    private val worker = if (startWorker) Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "Classy-diagnostics").apply { isDaemon = true }
    } else null
    private var scheduled: ScheduledFuture<*>? = null
    private var closed = false

    fun record(event: DiagnosticEvent, fields: Map<DiagnosticField, Any> = emptyMap(), synchronous: Boolean = false) {
        val checked = DiagnosticRegistry.accept(event, fields)
        val time = now()
        val line = buildJsonObject {
            put("time", Instant.ofEpochMilli(time).toString()); put("level", event.level)
            put("module", event.module); put("event", event.name.lowercase())
            put("fields", buildJsonObject { checked.forEach { (k, v) -> put(k, when (v) {
                is Number -> JsonPrimitive(v); is Boolean -> JsonPrimitive(v); else -> JsonPrimitive(v.toString())
            }) } })
        }.toString() + "\n"
        if (synchronous) synchronized(lock) { flush(); append(time, line, sync = true); prune(sync = true) }
        else synchronized(lock) {
            if (closed) return
            queue.offer(time to line)
            if (scheduled == null && worker != null) scheduled = worker.schedule({
                synchronized(lock) {
                    scheduled = null
                    runCatching { flush() }
                }
            }, 1, TimeUnit.SECONDS)
        }
    }

    fun flush() = synchronized(lock) {
        scheduled?.cancel(false)
        scheduled = null
        val batch=mutableListOf<Pair<Long,String>>()
        queue.drainTo(batch)
        batch.groupBy { Instant.ofEpochMilli(it.first).atZone(ZoneOffset.UTC).toLocalDate() }
            .values.forEach { rows -> append(rows.first().first,rows.joinToString("") { it.second }) }
        prune()
    }

    private fun append(time: Long, line: String, sync: Boolean = false) {
        directory.mkdirs()
        val day = Instant.ofEpochMilli(time).atZone(ZoneOffset.UTC).toLocalDate()
        java.io.FileOutputStream(File(directory, "$day.jsonl"),true).use {
            it.write(line.toByteArray(Charsets.UTF_8))
            if(sync) it.fd.sync()
        }
    }

    private fun prune(sync: Boolean = false) {
        val oldest = Instant.ofEpochMilli(now()).atZone(ZoneOffset.UTC).toLocalDate().minusDays(6).toString()
        directory.listFiles().orEmpty().filter { it.extension == "jsonl" && it.name.substringBefore('.') < oldest }.forEach { it.delete() }
        val files = directory.listFiles().orEmpty().filter { it.extension == "jsonl" }.sortedBy { it.name }.toMutableList()
        var size = files.sumOf { it.length() }
        while (size > maxBytes && files.isNotEmpty()) {
            val first = files.removeAt(0)
            if (files.isNotEmpty()) { size -= first.length(); first.delete() }
            else {
                val bytes=first.readBytes()
                val start=(bytes.size-maxBytes).coerceAtLeast(0).toInt()
                val newline=(start until bytes.size).firstOrNull { bytes[it]==10.toByte() }
                val tail=if(newline!=null) bytes.copyOfRange(newline+1,bytes.size) else byteArrayOf()
                java.io.FileOutputStream(first).use {
                    it.write(tail)
                    if(sync) it.fd.sync()
                }
                size=tail.size.toLong()
            }
        }
    }

    fun readSnapshot(): DiagnosticLogSnapshot = synchronized(lock) {
        flush(); directory.listFiles().orEmpty().filter { it.extension == "jsonl" }.sortedBy { it.name }
            .associate { it.name to it.readBytes() }.let(DiagnosticLogSnapshot::read)
    }
    fun snapshot(): Map<String, ByteArray> = readSnapshot().files
    override fun close() = synchronized(lock) { closed = true; flush(); worker?.shutdown(); Unit }
}
