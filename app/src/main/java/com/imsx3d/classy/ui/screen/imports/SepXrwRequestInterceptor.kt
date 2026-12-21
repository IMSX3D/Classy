package com.imsx3d.classy.ui.screen.imports

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

class SepXrwRequestInterceptor : JwRequestInterceptor {

    override fun handles(request: WebResourceRequest): Boolean =
        shouldProxy(request.url.host, request.method)

    override fun handle(
        request: WebResourceRequest,
        ctx: JwInterceptorContext
    ): WebResourceResponse? = try {
        execute(request.url.toString(), request.requestHeaders, ctx.userAgent, ctx.cookieManager)
    } catch (e: Exception) {
        null
    }

    private fun execute(
        url0: String,
        headers: Map<String, String>,
        userAgent: String?,
        cookieManager: android.webkit.CookieManager,
    ): WebResourceResponse {
        var url = url0
        repeat(MAX_HOPS) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                requestMethod = "GET"
                headers.forEach { (k, v) ->
                    if (k.lowercase() !in SKIP_REQUEST_HEADERS) {
                        runCatching { setRequestProperty(k, v) }
                    }
                }
                if (headers.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                    userAgent?.takeIf { it.isNotBlank() }?.let { setRequestProperty("User-Agent", it) }
                }
                cookieManager.getCookie(url)?.takeIf { it.isNotEmpty() }?.let {
                    setRequestProperty("Cookie", it)
                }
            }
            val code = try {
                conn.responseCode
            } catch (e: IOException) {
                runCatching { conn.disconnect() }
                throw e
            }
            syncSetCookies(cookieManager, url, conn)
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                if (location != null) {
                    val target = resolveRedirect(url, location)
                    conn.disconnect()
                    if (URL(target).host.equals(SEP_HOST, ignoreCase = true)) {
                        url = target
                        return@repeat
                    }
                    return leaveHostRedirect(target)
                }
                conn.disconnect()
                return serve(conn, code)
            }
            return serve(conn, code)
        }
        throw IOException("SEP redirect hops exceeded $MAX_HOPS")
    }

    private fun syncSetCookies(cm: android.webkit.CookieManager, url: String, conn: HttpURLConnection) {
        for ((name, values) in conn.headerFields) {
            if (name != null && name.equals("Set-Cookie", ignoreCase = true)) {
                for (v in values) {
                    runCatching { cm.setCookie(url, v) }
                }
            }
        }
    }

    private fun serve(conn: HttpURLConnection, code: Int): WebResourceResponse {
        val (mime, encoding) = contentTypeParts(conn.contentType)
        val stream: InputStream = if (code >= 400) {
            conn.errorStream ?: ByteArrayInputStream(ByteArray(0))
        } else {
            conn.inputStream
        }
        return WebResourceResponse(mime, encoding, code, reasonPhrase(code), null, stream)
    }

    private fun leaveHostRedirect(target: String): WebResourceResponse =
        WebResourceResponse(
            "text/plain", "utf-8", 302, "Found",
            mapOf("Location" to target),
            ByteArrayInputStream(ByteArray(0))
        )

    private fun reasonPhrase(code: Int): String = when (code) {
        200 -> "OK"
        301 -> "Moved Permanently"
        302 -> "Found"
        303 -> "See Other"
        307 -> "Temporary Redirect"
        308 -> "Permalink Redirect"
        else -> "Status"
    }

    companion object {
        const val SEP_HOST = "sep.ucas.ac.cn"

        const val MAX_HOPS = 5

        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 10_000

        internal val SKIP_REQUEST_HEADERS = setOf(
            "x-requested-with",
            "accept-encoding",
            "cookie",
            "host",
            "content-length",
            "connection",
        )

        fun shouldProxy(host: String?, method: String?): Boolean =
            host?.equals(SEP_HOST, ignoreCase = true) == true && method.equals("GET", ignoreCase = true)

        internal fun contentTypeParts(ct: String?): Pair<String, String?> {
            if (ct.isNullOrBlank()) return "text/html" to null
            val mime = ct.substringBefore(';').trim().ifBlank { "text/html" }
            val charset = ct.substringAfter(';', "")
                .substringAfter("charset=", "")
                .substringBefore(';').trim().trim('"').trim()
            return mime to charset.takeIf { it.isNotEmpty() }?.lowercase()
        }

        internal fun resolveRedirect(currentUrl: String, location: String): String {
            val loc = location.trim()
            if (loc.isEmpty()) return currentUrl
            return try {
                URL(URL(currentUrl), loc).toString()
            } catch (e: Exception) {
                currentUrl
            }
        }
    }
}