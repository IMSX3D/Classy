package com.imsx3d.classy.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class UpdateManagerDownloadTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    private val asset = "${AppIdentity.REPO_SLUG}/releases/download/v1.2/app.apk"
    private val mirror = "https://gh.qdp.qzz.io/$asset"
    private val direct = "https://github.com/$asset"

    @Test fun mirrorRequestFailureFallsBackToGithub() {
        val urls = mutableListOf<String>()
        val response = Response("verified")
        val result = runBlocking {
            downloadVerifiedApk(mirror, temporaryFolder.newFile(), {}, { url, _ ->
                urls += url
                if (url == mirror) throw IOException("HTTP 503")
                response
            }) { it.readText() == "verified" }
        }

        assertEquals(listOf(mirror, direct), urls)
        assertEquals("verified", result.readText())
        assertTrue(response.disconnected)
    }

    @Test fun prematureEofRetriesBeforeArchiveVerification() {
        val truncated = Response("truncated", length = 20)
        val complete = Response("ok", length = -1)
        val archives = mutableListOf<String>()
        val progress = mutableListOf<Int>()
        val target = temporaryFolder.newFile()

        runBlocking {
            downloadVerifiedApk(mirror, target, progress::add, { url, _ ->
                if (url == mirror) truncated else complete
            }) {
                archives += it.readText()
                true
            }
        }

        assertEquals(listOf("ok"), archives)
        assertEquals("ok", target.readText())
        assertEquals(listOf(45, 0, 100), progress)
        assertTrue(truncated.disconnected && complete.disconnected)
    }

    @Test fun invalidMirrorArchiveIsReplacedAndGithubArchiveIsVerified() {
        val verified = mutableListOf<String>()
        val target = temporaryFolder.newFile()

        runBlocking {
            downloadVerifiedApk(mirror, target, {}, { url, _ ->
                Response(if (url == mirror) "invalid mirror" else "valid")
            }) {
                val body = it.readText()
                verified += body
                body == "valid"
            }
        }

        assertEquals(listOf("invalid mirror", "valid"), verified)
        assertEquals("valid", target.readText())
    }

    @Test fun invalidGithubArchiveAfterFallbackReportsVerificationFailureAndCleansUp() {
        val target = temporaryFolder.newFile()
        val urls = mutableListOf<String>()
        val progress = mutableListOf<Int>()

        assertThrows(UpdateManager.InvalidUpdateApk::class.java) {
            runBlocking {
                downloadVerifiedApk(mirror, target, progress::add, { url, _ ->
                    urls += url
                    Response("invalid")
                }) { false }
            }
        }

        assertEquals(listOf(mirror, direct), urls)
        assertFalse(target.exists())
        assertFalse(100 in progress)
    }

    @Test fun failureToOpenGithubAfterRejectedMirrorCleansUp() {
        val target = temporaryFolder.newFile()
        val failure = IOException("offline")

        assertEquals(failure, assertThrows(IOException::class.java) {
            runBlocking {
                downloadVerifiedApk(mirror, target, {}, { url, _ ->
                    if (url == direct) throw failure
                    Response("invalid")
                }) { false }
            }
        })
        assertFalse(target.exists())
    }

    @Test fun directPartialHttpResponseIsRejectedWithoutRetry() {
        val target = temporaryFolder.newFile()
        val urls = mutableListOf<String>()
        val response = Response("partial", status = HttpURLConnection.HTTP_PARTIAL)

        assertThrows(IOException::class.java) {
            runBlocking {
                downloadVerifiedApk(direct, target, {}, { url, _ ->
                    urls += url
                    response
                }) { error("A partial response must never reach verification") }
            }
        }

        assertEquals(listOf(direct), urls)
        assertTrue(response.disconnected)
        assertFalse(target.exists())
    }

    @Test fun cancellationDuringVerificationStopsFallbackAndCleansUp() {
        val target = temporaryFolder.newFile()
        val urls = mutableListOf<String>()

        assertThrows(CancellationException::class.java) {
            runBlocking {
                downloadVerifiedApk(mirror, target, {}, { url, _ ->
                    urls += url
                    Response("downloaded")
                }) { throw CancellationException("cancelled") }
            }
        }

        assertEquals(listOf(mirror), urls)
        assertFalse(target.exists())
    }

    @Test fun interruptedBodyResumesOnlyWithMatchingStrongValidator() {
        for (timeout in listOf(false, true)) {
            val prefix = Response("abc", 6, tag = "\"v1\"", timeout = timeout)
            val suffix = Response("def", status = 206, tag = "\"v1\"", range = "bytes 3-5/6")
            val progress = mutableListOf<Int>()
            val result = runBlocking {
                downloadVerifiedApk(direct, temporaryFolder.newFile(), progress::add, { _, resume ->
                    if (resume == null) prefix else {
                        resume.applyTo(suffix)
                        assertEquals("bytes=3-", suffix.getRequestProperty("Range"))
                        assertEquals("\"v1\"", suffix.getRequestProperty("If-Range"))
                        suffix
                    }
                }) {
                    assertFalse(100 in progress)
                    it.readText() == "abcdef"
                }
            }
            assertEquals("abcdef", result.readText())
            assertEquals(listOf(50, 99, 100), progress)
            assertTrue(prefix.disconnected && suffix.disconnected)
        }
    }

    @Test fun ignoredRangeReplacesOldPrefix() {
        val progress = mutableListOf<Int>()
        val result = runBlocking {
            downloadVerifiedApk(direct, temporaryFolder.newFile(), progress::add, { _, resume ->
                if (resume == null) Response("old", 9, tag = "\"v1\"") else Response("new", tag = "\"v2\"")
            }) { it.readText() == "new" }
        }
        assertEquals("new", result.readText())
        assertEquals(listOf(33, 0, 99, 100), progress)
    }

    @Test fun badRangesNeverReachVerificationOrCompletion() {
        for (part in listOf(
            Response("def", status = 206, tag = "\"v2\"", range = "bytes 3-5/6"),
            Response("def", status = 206, tag = "\"v1\"", range = "bytes 2-4/6"),
            Response("de", 3, 206, "\"v1\"", "bytes 3-5/6")
        )) {
            val target = temporaryFolder.newFile()
            var requests = 0
            assertThrows(IOException::class.java) {
                runBlocking {
                    downloadVerifiedApk(direct, target, { assertTrue(it < 100) }, { _, resume ->
                        requests++
                        if (resume == null) Response("abc", 6, tag = "\"v1\"") else part
                    }) { error("Incomplete or mismatched range") }
                }
            }
            assertEquals(2, requests)
            assertTrue(part.disconnected)
            assertFalse(target.exists())
        }
    }

    @Test fun cancellationAfterPrefixNeverResumesOrFallsBack() {
        val target = temporaryFolder.newFile()
        val prefix = Response("abc", 6, tag = "\"v1\"")
        var requests = 0
        assertThrows(CancellationException::class.java) {
            runBlocking {
                downloadVerifiedApk(mirror, target, { throw CancellationException() }, { _, _ ->
                    requests++
                    prefix
                }) { error("Cancelled") }
            }
        }
        assertEquals(1, requests)
        assertTrue(prefix.disconnected)
        assertFalse(target.exists())
    }

    @Test fun weakTagAndTimeoutRestartOnDirectSourceAndAllowManualRetry() {
        val target = temporaryFolder.newFile()
        val requests = mutableListOf<String>()
        assertThrows(java.net.SocketTimeoutException::class.java) {
            runBlocking {
                downloadVerifiedApk(mirror, target, { assertTrue(it < 100) }, { url, resume ->
                    assertEquals(null, resume)
                    requests += url
                    if (url == direct) throw java.net.SocketTimeoutException()
                    Response("abc", 6, tag = "W/\"v1\"", timeout = true)
                }) { error("Incomplete") }
            }
        }
        assertEquals(listOf(mirror, direct), requests)
        assertFalse(target.exists())
        runBlocking {
            downloadVerifiedApk(mirror, target, {}, { _, _ -> Response("ok") }) { it.readText() == "ok" }
        }
        assertEquals("ok", target.readText())
    }

    private class Response(
        private val body: String,
        private val length: Long = body.length.toLong(),
        private val status: Int = HTTP_OK,
        private val tag: String? = null,
        private val range: String? = null,
        private val timeout: Boolean = false,
    ) : HttpURLConnection(URL("https://example.invalid/")) {
        var disconnected = false
            private set

        override fun getResponseCode() = status
        override fun getContentLengthLong() = length
        override fun getHeaderField(name: String) = when (name) {
            "ETag" -> tag
            "Content-Range" -> range
            else -> null
        }
        override fun getInputStream() = object : java.io.ByteArrayInputStream(body.toByteArray()) {
            override fun read(buffer: ByteArray, off: Int, len: Int): Int {
                if (timeout && available() == 0) throw java.net.SocketTimeoutException()
                return super.read(buffer, off, len)
            }
        }
        override fun disconnect() { disconnected = true }
        override fun connect() = error("Synthetic response must never connect")
        override fun usingProxy() = false
    }
}
