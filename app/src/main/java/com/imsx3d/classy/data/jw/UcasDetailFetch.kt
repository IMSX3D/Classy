package com.imsx3d.classy.data.jw

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object UcasDetailFetch {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 10_000

    private const val MAX_DETAILS = 50

    suspend fun enrich(gridHtml: String): String = withContext(Dispatchers.IO) {
        val urls = try {
            JwUcasParser.extractDetailUrls(gridHtml)
        } catch (e: Exception) {
            emptyList()
        }
        if (urls.isEmpty()) return@withContext gridHtml

        val details = mutableListOf<Pair<String, String>>()
        for (url in urls.take(MAX_DETAILS)) {
            try {
                details += url to fetchOne(url)
            } catch (e: Exception) {
            }
        }
        if (details.isEmpty()) gridHtml else combine(gridHtml, details)
    }

    fun combine(gridHtml: String, details: List<Pair<String, String>>): String = buildString {
        append(gridHtml)
        for ((url, html) in details) {
            append('\n')
            append(JwUcasParser.DETAIL_MARKER_OPEN)
            append(url)
            append("-->\n")
            append(html)
            append('\n')
            append(JwUcasParser.DETAIL_MARKER_CLOSE)
            append('\n')
        }
    }

    private fun fetchOne(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/152.0.0.0 Safari/537.36"
            )
        }
        try {
            val code = conn.responseCode
            if (code != 200) throw IOException("HTTP $code")
            val charset = conn.contentType
                ?.substringAfter("charset=", "")
                ?.substringBefore(';')?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: "UTF-8"
            return conn.inputStream.bufferedReader(charset(charset)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
