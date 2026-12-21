package com.imsx3d.classy.ui.screen.imports

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JwCaptureDumpContractTest {

    private val source: String = sequenceOf(
        File("app/src/main/java/com/imsx3d/classy/ui/screen/imports/JwCaptureDump.kt"),
        File("src/main/java/com/imsx3d/classy/ui/screen/imports/JwCaptureDump.kt"),
    ).firstOrNull { it.isFile }?.readText() ?: error("Unable to load JwCaptureDump.kt source")

    private val loginScreen: String = sequenceOf(
        File("app/src/main/java/com/imsx3d/classy/ui/screen/imports/JwWebViewLoginScreen.kt"),
        File("src/main/java/com/imsx3d/classy/ui/screen/imports/JwWebViewLoginScreen.kt"),
    ).firstOrNull { it.isFile }?.readText() ?: error("Unable to load JwWebViewLoginScreen.kt source")

    @Test
    fun cqu_fetch_script_is_wrapped_as_executable_iife() {
        val start = loginScreen.indexOf("private const val CQU_FETCH_JS")
        val end = loginScreen.indexOf("\n\"\"\"", start)
        assertTrue("CQU_FETCH_JS 常量缺失", start >= 0 && end > start)
        val script = loginScreen.substring(start, end)
        assertTrue(script.contains("(function(){"))
        assertTrue(script.contains("try {"))
        assertTrue(script.trimEnd().endsWith("})();"))
    }

    @Test
    fun dump_creates_zip_with_five_files() {
        assertTrue("必须有生成 zip 的方法", Regex("""fun\s+(buildZip)\s*\(""").containsMatchIn(source))
        assertTrue("zip 必须含 summary.txt", source.contains("summary.txt"))
        assertTrue("zip 必须含 dom-inventory.txt", source.contains("dom-inventory.txt"))
        assertTrue("zip 必须含 netlog.txt", source.contains("netlog.txt"))
        assertTrue("zip 必须含 console.txt", source.contains("console.txt"))
        assertTrue("zip 必须含 frames/ 目录", source.contains("frames") || source.contains("FrameSnapshot"))
    }

    @Test
    fun obsolete_public_download_export_is_removed() {
        assertFalse(source.contains("MediaStore.Downloads"))
        assertFalse(source.contains("fun exportDump("))
        assertTrue(source.contains("fun buildZip("))
    }

    @Test
    fun dump_includes_frame_html_files() {
        assertTrue("必须写 frames/ 前缀路径", source.contains("frames/"))
        assertTrue("必须落 outerHTML 原文 (r.html)", source.contains("r.html"))
    }

    @Test
    fun dump_includes_dom_inventory() {
        assertTrue(
            "LoginScreen 必须有 DOM_INVENTORY_JS 常量",
            loginScreen.contains("DOM_INVENTORY_JS")
        )
        val jsStart = loginScreen.indexOf("const val DOM_INVENTORY_JS")
        assertTrue("DOM_INVENTORY_JS 常量缺失", jsStart >= 0)
        val js = loginScreen.substring(jsStart, jsStart + 4000)
        for (tag in listOf("a", "button", "input", "select")) {
            assertTrue("inventory 必须遍历 <$tag>", js.contains("'$tag'") || js.contains("\"$tag\""))
        }
    }

    @Test
    fun task_page_owns_explicit_sharing() {
        assertFalse(source.contains("ACTION_SEND"))
        assertTrue(activitySource().contains("DiagnosticsActivity.open"))
    }

    @Test
    fun dump_uses_redaction_boundary() {
        assertTrue(source.contains("DiagnosticRedactor"))
    }

    @Test
    fun dump_summary_includes_capture_result_fields() {
        assertTrue("summary 必须含 status", source.contains("status"))
        assertTrue("summary 必须含 matchedAnchors", source.contains("matchedAnchors"))
        assertTrue("summary 必须含 selectedFramePath", source.contains("selectedFramePath"))
        assertTrue("summary 必须含 diagnosticHint", source.contains("diagnosticHint"))
        assertTrue("summary 必须含 retryCount", source.contains("retryCount"))
    }

    private fun activitySource(): String = sequenceOf(
        File("app/src/main/java/com/imsx3d/classy/ui/screen/imports/JwImportActivity.kt"),
        File("src/main/java/com/imsx3d/classy/ui/screen/imports/JwImportActivity.kt"),
    ).firstOrNull { it.isFile }?.readText() ?: error("Unable to load JwImportActivity.kt source")

    @Test
    fun export_flow_grabs_cookies_storage_links() {
        val activity: String = sequenceOf(
            File("app/src/main/java/com/imsx3d/classy/ui/screen/imports/JwImportActivity.kt"),
            File("src/main/java/com/imsx3d/classy/ui/screen/imports/JwImportActivity.kt"),
        ).firstOrNull { it.isFile }?.readText() ?: error("Unable to load JwImportActivity.kt source")
        assertTrue("导出必须抓 CookieManager.getCookie 全量值", activity.contains("CookieManager"))
        assertTrue("导出必须现抓 STORAGE_JS", activity.contains("STORAGE_JS"))
        assertTrue("导出必须现抓 LINKS_JS", activity.contains("LINKS_JS"))
        assertTrue("导出必须传 cookiesFull/storageJson/linksJson 给 buildZip", Regex("""buildZip\s*\([^)]*cookiesFull""", RegexOption.DOT_MATCHES_ALL).containsMatchIn(activity))
    }

    @Test
    fun install_js_instruments_iframes_repeatedly() {
        assertTrue(
            "DIAGNOSTIC_NETWORK_INSTALL_JS must walk window.frames",
            loginScreen.contains("window.frames") || loginScreen.contains("frames[")
        )
        assertTrue(
            "must re-instrument late frames (setInterval / MutationObserver)",
            loginScreen.contains("setInterval") || loginScreen.contains("MutationObserver")
        )
    }

    @Test
    fun export_js_serializes_week_replay_chained_promises() {
        val start = loginScreen.indexOf("internal const val DIAGNOSTIC_NETWORK_EXPORT_JS")
        assertTrue(start >= 0)
        val js = loginScreen.substring(start, start + 6000)
        val serialized = js.contains(".reduce(") || js.contains("await ") || js.contains("then(function(prev")
        assertTrue("week replay must be serialized (chain/reduce/await), not Promise.all", serialized)
        val block = "weekJobs.push(call(weekUrl,weekMethod,weekBody,r.requestHeaders||{}).then"
        val allBlock = "Promise.all(weekJobs)"
        assertTrue(
            "week replay should NOT be a single Promise.all(weekJobs) — must chain",
            !(block in js && allBlock in js && js.indexOf(block) < js.indexOf(allBlock))
        )
    }

    @Test
    fun invoke_on_cancellation_dispatches_webview_calls_to_main() {
        val activity = activitySource()
        val lines = activity.lines()
        val cancelIdx = lines.indices.filter { lines[it].contains("invokeOnCancellation") }
        assertTrue("must have at least one invokeOnCancellation block", cancelIdx.isNotEmpty())
        val anySafe = cancelIdx.any { i ->
            val window = lines.subList(i, minOf(i + 12, lines.size)).joinToString("\n")
            window.contains("Looper.getMainLooper()") && window.contains("removeJavascriptInterface")
        }
        assertTrue("invokeOnCancellation must post WebView calls to main thread", anySafe)
    }

    @Test
    fun download_listener_persists_file_bytes_to_4_downloads() {
        val sessionSrc = sequenceOf(
            File("app/src/main/java/com/imsx3d/classy/ui/screen/imports/JwDiagnosticSession.kt"),
            File("src/main/java/com/imsx3d/classy/ui/screen/imports/JwDiagnosticSession.kt"),
        ).firstOrNull { it.isFile }?.readText() ?: error("Unable to load JwDiagnosticSession.kt source")
        assertTrue(
            "JwDiagnosticSession must record download bytes (not just metadata)",
            sessionSrc.contains("body: ByteArray?") || sessionSrc.contains("recordDownloadBody")
        )
        assertTrue(
            "buildZip must write 4-downloads/<n>.body for download captures",
            source.contains("4-downloads/") && (source.contains(".body") || source.contains("downloadBytes"))
        )
    }

    /** 审计#3: 下载抓取线程池必须有界且 daemon, 否则每条下载泄漏一个核心线程。 */
    @Test
    fun download_listener_uses_bounded_executor() {
        val usesBoundedPool = loginScreen.contains("Executors.newFixedThreadPool") ||
            loginScreen.contains("Executors.newCachedThreadPool") ||
            loginScreen.contains("Executors.newScheduledThreadPool") ||
            loginScreen.contains("Executors.newWorkStealingPool") ||
            loginScreen.contains(".shutdown()") ||
            loginScreen.contains("shutdownNow()")
        assertTrue(
            "download fetch must use a bounded/daemon executor (Fixed/Cached/Scheduled/WorkStealing) or shutdown",
            usesBoundedPool
        )
        val leaks = Regex("newSingleThreadExecutor\\(\\)").findAll(loginScreen).count()
        assertTrue("download executor must NOT be unbounded single-thread (leaks one per download)", leaks == 0)
        assertTrue("executor threads must be daemon", loginScreen.contains("isDaemon = true"))
    }

    @Test
    fun download_listener_records_one_entry_per_download() {
        val cbStart = loginScreen.indexOf("setDownloadListener")
        assertTrue(cbStart >= 0)
        var depth = 0
        var end = -1
        for (i in loginScreen.indexOf('{', cbStart) until loginScreen.length) {
            when (loginScreen[i]) {
                '{' -> depth++
                '}' -> { depth--; if (depth == 0) { end = i; break } }
            }
        }
        assertTrue("setDownloadListener lambda must close", end > cbStart)
        val cbBlock = loginScreen.substring(cbStart, end)
        val cbRecordCount = Regex("recordDownload\\(").findAll(cbBlock).count()
        assertTrue(
            "setDownloadListener callback should record the download exactly once (not metadata+body twice)",
            cbRecordCount == 1,
        )
    }

    @Test
    fun writeNetworkLive_unwraps_double_quoted_eval_result() {
        assertTrue(source.contains("JSONTokener") || source.contains("optJSONObject") && source.contains("JSONObject"))
    }
}
