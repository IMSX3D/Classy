package com.imsx3d.classy.diagnostics

object DiagnosticImportBridge {
    private data class Request(val progress: () -> com.imsx3d.classy.ui.screen.imports.DiagDumpProgress?, val capture: suspend () -> ByteArray?)
    private val requests = mutableMapOf<String, Request>()
    @Synchronized fun register(progress: () -> com.imsx3d.classy.ui.screen.imports.DiagDumpProgress? = { null }, capture: suspend () -> ByteArray?): String = java.util.UUID.randomUUID().toString().also {
        requests.clear(); requests[it] = Request(progress,capture)
    }
    @Synchronized fun available(token: String?) = token != null && requests.containsKey(token)
    suspend fun capture(token: String): ByteArray? = synchronized(this) { requests[token] }?.capture?.invoke()
    fun progress(token: String?) = synchronized(this) { requests[token] }?.progress?.invoke()
    @Synchronized fun remove(token: String) { requests.remove(token) }
}
