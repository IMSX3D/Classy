package com.imsx3d.classy.ui.screen.imports

import android.os.SystemClock
import android.webkit.ConsoleMessage
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedDeque

object JwDiagnosticSession {

    private const val RING_LIMIT = 500

    private data class RequestLog(
        val ts: Long,
        val method: String,
        val url: String,
        val status: Int,
        val mime: String?,
        val requestHeaders: String? = null,
        val responseHeaders: String? = null,
        val isRedirect: Boolean = false,
        val isMainFrame: Boolean = false,
    )

    private data class ConsoleLog(
        val ts: Long,
        val level: String,
        val message: String,
        val sourceId: String?,
    )

    private val requests = ConcurrentLinkedDeque<RequestLog>()
    private val jsNetwork = ConcurrentLinkedDeque<String>()
    private data class DownloadLog(
        val ts: Long,
        val url: String,
        val userAgent: String,
        val contentDisposition: String,
        val mime: String,
        val length: Long,
        val body: ByteArray? = null,
        val bodyTruncated: Boolean = false,
    )

    private val consoles = ConcurrentLinkedDeque<ConsoleLog>()
    private val downloads = ConcurrentLinkedDeque<DownloadLog>()
    private val startTimeMs = SystemClock.elapsedRealtime()
    private var sessionId: String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

    fun resetSession() {
        requests.clear()
        jsNetwork.clear()
        consoles.clear()
        downloads.clear()
        sessionId = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    }

    fun currentSessionId(): String = sessionId

    fun recordRequest(request: WebResourceRequest, response: WebResourceResponse?) {
        val log = RequestLog(
            ts = SystemClock.elapsedRealtime() - startTimeMs,
            method = request.method ?: "GET",
            url = request.url?.toString() ?: "",
            status = response?.let { inferStatus(it) } ?: -1,
            mime = response?.mimeType,
            requestHeaders = headersText(request.requestHeaders),
            responseHeaders = response?.let { headersText(it.responseHeaders) },
            isRedirect = request.isRedirect,
            isMainFrame = request.isForMainFrame,
        )
        requests.addFirst(log)
        while (requests.size > RING_LIMIT) requests.pollLast()
    }

    private fun headersText(h: Map<String, String>?): String? {
        if (h.isNullOrEmpty()) return null
        return h.entries.joinToString("\n") { "${it.key}: ${it.value}" }
    }

    private fun inferStatus(r: WebResourceResponse): Int = try {
        r.statusCode
    } catch (e: Throwable) {
        0
    }

    fun recordConsole(msg: ConsoleMessage?) {
        if (msg == null) return
        val log = ConsoleLog(
            ts = SystemClock.elapsedRealtime() - startTimeMs,
            level = msg.messageLevel().name,
            message = msg.message() ?: "",
            sourceId = msg.sourceId(),
        )
        consoles.addFirst(log)
        while (consoles.size > RING_LIMIT) consoles.pollLast()
    }

    fun recordDownload(url: String?, userAgent: String?, contentDisposition: String?, mime: String?, length: Long) {
        recordDownload(url, userAgent, contentDisposition, mime, length, null)
    }

    fun recordDownload(
        url: String?,
        userAgent: String?,
        contentDisposition: String?,
        mime: String?,
        length: Long,
        body: ByteArray?,
    ) {
        if (url.isNullOrBlank()) return
        val cap = 2 * 1024 * 1024
        val truncated = body != null && body.size > cap
        downloads.addFirst(DownloadLog(
            SystemClock.elapsedRealtime() - startTimeMs,
            url,
            userAgent.orEmpty(),
            contentDisposition.orEmpty(),
            mime.orEmpty(),
            length,
            body?.let { if (truncated) it.copyOf(cap) else it },
            truncated,
        ))
        while (downloads.size > RING_LIMIT) downloads.pollLast()
    }

    fun exportDownloadBodies(): List<Pair<Int, ByteArray>> =
        downloads.toList().asReversed().mapIndexedNotNull { idx, d ->
            d.body?.let { idx to it }
        }

    fun exportDownloads(): String = buildString {
        appendLine("# Download metadata")
        downloads.toList().asReversed().forEach { d ->
            appendLine("+${d.ts}ms ${d.mime} ${d.length} ${com.imsx3d.classy.diagnostics.DiagnosticRedactor().url(d.url)}")
            appendLine("  User-Agent: ${d.userAgent}")
            appendLine("  Content-Disposition: [redacted]")
        }
    }

    fun recordJsNetwork(json: String) {
        if (json.isBlank()) return
        jsNetwork.addFirst(json.take(512 * 1024))
        while (jsNetwork.size > RING_LIMIT) jsNetwork.pollLast()
    }

    fun exportJsNetwork(): String = com.imsx3d.classy.diagnostics.DiagnosticRedactor().json(jsNetwork.toList().asReversed().joinToString(",", "[", "]"))

    fun exportNetlog(): String = buildString {
        appendLine("# Session: $sessionId")
        appendLine("# Total: ${requests.size} requests")
        appendLine("# Format: +offsetMs METHOD status mime [MAIN|sub] [REDIRECT] url")
        appendLine()
        requests.toList().asReversed().forEach { r ->
            val flags = buildString {
                if (r.isMainFrame) append(" MAIN")
                if (r.isRedirect) append(" REDIRECT")
            }
            appendLine("+${r.ts}ms ${r.method} ${if (r.status < 0) "unknown" else r.status} ${r.mime ?: "-"}$flags ${com.imsx3d.classy.diagnostics.DiagnosticRedactor().url(r.url)}")
            r.requestHeaders?.let { h ->
                appendLine("  > ${com.imsx3d.classy.diagnostics.DiagnosticRedactor().headers(h).replace("\n", "\n  > ")}")
            }
            r.responseHeaders?.let { h ->
                appendLine("  < ${com.imsx3d.classy.diagnostics.DiagnosticRedactor().headers(h).replace("\n", "\n  < ")}")
            }
        }
    }

    fun exportConsole(): String = buildString {
        appendLine("# Session: $sessionId")
        appendLine("# Total: ${consoles.size} console messages")
        appendLine("# Format: +offsetMs LEVEL sourceId:line:col  message")
        appendLine()
        consoles.toList().asReversed().forEach { c ->
            appendLine("+${c.ts}ms ${c.level} ${com.imsx3d.classy.diagnostics.DiagnosticRedactor().url(c.sourceId.orEmpty())}: [message omitted]")
        }
    }
}