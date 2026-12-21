package com.imsx3d.classy.ui.screen.imports

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JwWebViewCallbackThreadAffinenessTest {

    private fun loadPackageSources(): List<Pair<String, String>> {
        val pkgDirRel = "app/src/main/java/com/imsx3d/classy/ui/screen/imports"
        val userDir = System.getProperty("user.dir") ?: ""
        val fromAppDir = if (userDir.endsWith("/app")) "$userDir/src/main/java/com/imsx3d/classy/ui/screen/imports"
                         else "$userDir/$pkgDirRel"
        val roots = sequenceOf(
            System.getProperty("sleepy.test.root")?.let { java.io.File(it, "$pkgDirRel") },
            java.io.File(pkgDirRel),
            java.io.File(fromAppDir),
        )
        val firstExisting = roots.filterNotNull().firstOrNull { it.isDirectory } ?: error(
            "No source root found for $pkgDirRel. Tried: $pkgDirRel, $fromAppDir"
        )
        return firstExisting.listFiles { f -> f.isFile && f.name.endsWith(".kt") }
            ?.map { it.name to it.readText() }
            ?.sortedBy { it.first }
            ?: emptyList()
    }

    private val packageSources: List<Pair<String, String>> by lazy { loadPackageSources() }

    init {
        assertTrue(
            "ui.screen.imports package must contain at least one .kt source file",
            packageSources.isNotEmpty()
        )
    }

    private fun extractCallbackBody(source: String, name: String): String? {
        val header = Regex("""override\s+fun\s+${Regex.escape(name)}\s*\([^)]*\)""")
        val m = header.find(source) ?: return null
        val start = m.range.last + 1
        val nextOverride = Regex("""(?<=\s)override\s+fun\s+\w+\s*\(""").find(source, start)
        val nextClose = run {
            var depth = 0
            var i = start
            while (i < source.length) {
                when (source[i]) {
                    '{' -> depth++
                    '}' -> if (depth == 0) return@run i else depth--
                }
                i++
            }
            -1
        }
        val endOverride = nextOverride?.range?.first ?: source.length
        val endClose = if (nextClose > 0) nextClose + 1 else source.length
        val end = minOf(endOverride, endClose)
        val raw = source.substring(start, end)
        return stripComments(raw)
    }

    private fun stripComments(source: String): String =
        source
            .replace(Regex("""/\*[\s\S]*?\*/"""), " ")
            .replace(Regex("""(?m)^\s*//[^\n]*"""), "")
            .replace(Regex("""//[^\n]*"""), "")

    private fun assertNoOffendingCalls(callbackName: String, pattern: Regex, rule: String) {
        var checked = 0
        for ((filename, source) in packageSources) {
            val body = extractCallbackBody(source, callbackName) ?: continue
            checked++
            assertFalse(
                "$filename: $callbackName callback must NOT call $rule\n" +
                    "→ Plan D invariant: any WebView callback that touches main-thread-only API\n" +
                    "  crashes the app when Chromium dispatches it on the IO thread (HEBZYHJ 2026-09-09).\n" +
                    "  Capture state on main thread at factory time, pass via ctx instead.\n\n" +
                    "Offending body:\n$body",
                pattern.containsMatchIn(body)
            )
        }
        assertTrue(
            "At least one file in ui.screen.imports must declare $callbackName (sanity guard)",
            checked >= 1
        )
    }

    @Test
    fun shouldInterceptRequest_doesNotCallViewSettings() {
        assertNoOffendingCalls(
            "shouldInterceptRequest",
            Regex("""\bview\.settings\b|\bview\.getSettings\b|\bwebView\.(settings|getSettings)\b"""),
            "view.settings / view.getSettings / webView.settings"
        )
    }

    @Test
    fun shouldInterceptRequest_doesNotCallViewUrl() {
        assertNoOffendingCalls(
            "shouldInterceptRequest",
            Regex("""\bview\.url\b|\bwebView\.url\b"""),
            "view.url (main-thread-only; use ctx.schoolHost or request.url instead)"
        )
    }

    @Test
    fun onReceivedSslError_doesNotCallViewUrl() {
        assertNoOffendingCalls(
            "onReceivedSslError",
            Regex("""\bview\.url\b|\bwebView\.url\b"""),
            "view.url (use error.url — SslError instance field — or ctx.schoolHost instead)"
        )
    }

    @Test
    fun onReceivedSslError_doesNotCallViewSettings() {
        assertNoOffendingCalls(
            "onReceivedSslError",
            Regex("""\bview\.settings\b|\bview\.getSettings\b|\bwebView\.(settings|getSettings)\b"""),
            "view.settings"
        )
    }
}