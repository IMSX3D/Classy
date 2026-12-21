package com.imsx3d.classy.ui.screen.imports

import android.content.Context
import android.os.Build
import com.imsx3d.classy.data.jw.JwSchoolInfo
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 教务诊断导出边界。任务页调用 buildZip，按用户选择通过系统分享。
 * 隐私：导出边界统一脱敏，Cookie/存储只列名字，表单值和认证正文不进入包。
 *
 * 内容:
 *   summary.txt     — 状态/锚点/帧路径/重试/hint/学校/版本
 *   frames/xxx.html — 每个可达 frame 的已脱敏outerHTML（保留课表证据）
 *   dom-inventory.txt — DOM_INVENTORY_JS 现场抓的可点元素清单
 *   netlog.txt      — JwDiagnosticSession 全程网络请求日志
 *   console.txt     — JwDiagnosticSession console 日志
 */
object JwCaptureDump {

    private val redactor = ThreadLocal<com.imsx3d.classy.diagnostics.DiagnosticRedactor>()


    fun buildZip(
        ctx: Context?,
        school: JwSchoolInfo,
        result: FrameCaptureResult,
        domInventoryJson: String?,
    ): ByteArray = buildZip(ctx, school, result, domInventoryJson, null, null, null)

    fun buildZip(
        ctx: Context?,
        school: JwSchoolInfo,
        result: FrameCaptureResult,
        domInventoryJson: String?,
        cookiesFull: String?,
        storageJson: String?,
        linksJson: String?,
    ): ByteArray = buildZip(
        ctx, school, result, domInventoryJson, cookiesFull, storageJson, linksJson, null
    )

    fun buildZip(
        ctx: Context?,
        school: JwSchoolInfo,
        result: FrameCaptureResult,
        domInventoryJson: String?,
        cookiesFull: String?,
        storageJson: String?,
        linksJson: String?,
        resourceReplayJson: String?,
        networkLiveJson: String? = null,
    ): ByteArray {
        redactor.set(com.imsx3d.classy.diagnostics.DiagnosticRedactor.forCapture(
            cookiesFull, storageJson, domInventoryJson, linksJson, resourceReplayJson, networkLiveJson,
            result.html, *result.allFrames.map { it.second }.toTypedArray()))
        try {
        val manifest = mutableListOf<Pair<String, String>>()
        val out = java.io.ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            writeSummary(zos, manifest, school, result)
            writeFrames(zos, manifest, result)
            writeInventory(zos, manifest, domInventoryJson)
            writeText(zos, manifest, "netlog.txt", JwDiagnosticSession.exportNetlog(), "全程网络请求(方法/状态/MIME/请求头/响应头/重定向)")
            writeText(zos, manifest, "console.txt", JwDiagnosticSession.exportConsole(), "WebView console 输出")
            writeText(zos, manifest, "cookies-names.txt", cookiesFull ?: "(no cookies captured)", "Cookie 名字（值不导出）")
            writeText(zos, manifest, "5-storage/storage.json", storageJson ?: "{\"sessionStorage\":{},\"localStorage\":{}}", "Web Storage 键名（值已遮）")
            writeText(zos, manifest, "2-inline/links.json", linksJson ?: "{\"links\":[],\"selects\":[]}", "页面链接全集 + select 下拉枚举(学期码)")
            writeResourceReplay(zos, manifest, resourceReplayJson)
            writeNetworkLive(zos, manifest, networkLiveJson ?: JwDiagnosticSession.exportJsNetwork())
            writeEnvironment(zos, manifest, ctx)
            writeText(
                zos, manifest, "6-logs/collect-log.txt",
                buildCollectLog(manifest),
                "采集过程逐文件日志(时间序, 对标桌面 collector)"
            )
            writeIndex(zos, manifest)
        }
        return out.toByteArray()
        } finally { redactor.remove() }
    }

    private fun writeSummary(
        zos: ZipOutputStream,
        manifest: MutableList<Pair<String, String>>,
        school: JwSchoolInfo,
        r: FrameCaptureResult
    ) {
        val sb = StringBuilder()
        sb.appendLine("# Sleepy JW Diagnostic Summary")
        sb.appendLine("session=${JwDiagnosticSession.currentSessionId()}")
        sb.appendLine("appVersion=${com.imsx3d.classy.BuildConfig.VERSION_NAME} (${com.imsx3d.classy.BuildConfig.VERSION_CODE})")
        sb.appendLine("debug=${com.imsx3d.classy.BuildConfig.DEBUG}")
        sb.appendLine("school=${school.name} type=${school.type} url=${school.url}")
        sb.appendLine("status=${r.status}")
        sb.appendLine("courseCount=${r.courseCount}")
        sb.appendLine("selectedFramePath=${r.selectedFramePath?.joinToString("/") ?: "<none>"}")
        sb.appendLine("matchedAnchors=${r.matchedAnchors.joinToString(",")}")
        sb.appendLine("retryCount=${r.retryCount} maxDepthReached=${r.maxDepthReached}")
        sb.appendLine("blockedFrames=${r.blockedFrames.joinToString(";")}")
        sb.appendLine("skippedFrames=${r.skippedFrames.joinToString(",")}")
        sb.appendLine("diagnosticHint=${r.diagnosticHint}")
        writeText(zos, manifest, "summary.txt", sb.toString(), "状态/锚点/帧路径/重试/hint/学校/版本")
    }

    private fun writeFrames(
        zos: ZipOutputStream,
        manifest: MutableList<Pair<String, String>>,
        r: FrameCaptureResult
    ) {
        val seen = HashSet<String>()
        var idx = 1
        for ((framePath, html) in r.allFrames) {
            if (html.isBlank()) continue
            val safe = framePath.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
            if (!seen.add(safe)) continue
            val isSel = r.selectedFramePath != null &&
                framePath.endsWith(r.selectedFramePath.joinToString("_").replace(Regex("[^A-Za-z0-9_-]"), "_"))
            val path = if (isSel) "frames/0-$safe.html" else "frames/$idx-$safe.html"
            writeText(zos, manifest, path, html, if (isSel) "选中 frame 的 outerHTML 原文" else "可达 frame outerHTML 原文")
            idx++
        }
        if (manifest.none { it.first.startsWith("frames/") } && r.html.isNotBlank()) {
            val path = "frames/0-${(r.selectedFramePath?.lastOrNull() ?: "selected").replace(Regex("[^A-Za-z0-9_-]"), "_")}.html"
            writeText(zos, manifest, path, r.html, "选中 frame 的 outerHTML 原文(无全帧快照兜底)")
        }
    }

    private fun writeInventory(
        zos: ZipOutputStream,
        manifest: MutableList<Pair<String, String>>,
        json: String?
    ) {
        val body = json?.takeIf { it.isNotBlank() } ?: "{\"url\":\"(no document)\",\"total\":0,\"items\":[]}"
        writeText(zos, manifest, "dom-inventory.txt", body, "DOM 可点元素清单(a/button/input/select/textarea/label)")
    }

    private fun writeResourceReplay(
        zos: ZipOutputStream,
        manifest: MutableList<Pair<String, String>>,
        json: String?,
    ) {
        val raw = json?.takeIf { it.isNotBlank() } ?: return
        val rows = runCatching { org.json.JSONArray((redactor.get() ?: com.imsx3d.classy.diagnostics.DiagnosticRedactor()).json(raw)) }.getOrNull() ?: return
        val manifestJson = rows.toString()
        writeText(zos, manifest, "4-net-replay/manifest.json", manifestJson, "资源重取结果与失败原因")
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val body = row.optString("body", "")
            if (body.isBlank() || row.has("error")) continue
            val path = "4-net-replay/${i + 1}.body"
            writeText(zos, manifest, path, body, "同源资源真实响应体")
        }
    }

    private fun parseNetworkLiveRoot(json: String?): org.json.JSONObject {
        var raw = json?.takeIf { it.isNotBlank() } ?: return org.json.JSONObject()
        if (raw.startsWith("\"")) {
            raw = runCatching { org.json.JSONTokener(raw).nextValue() as? String ?: raw }.getOrNull() ?: raw
        }
        if (raw.startsWith("[")) {
            val arr = runCatching { org.json.JSONArray(raw) }.getOrNull()
                ?: return org.json.JSONObject()
            return org.json.JSONObject().put("live", arr)
        }
        return runCatching { org.json.JSONObject(raw) }.getOrNull() ?: org.json.JSONObject()
    }

    private fun writeNetworkLive(
        zos: ZipOutputStream,
        manifest: MutableList<Pair<String, String>>,
        json: String?,
    ) {
        val root = parseNetworkLiveRoot(json?.let { (redactor.get() ?: com.imsx3d.classy.diagnostics.DiagnosticRedactor()).json(it) })
        val rows = root.optJSONArray("live") ?: org.json.JSONArray()
        val replay = root.optJSONArray("replay") ?: org.json.JSONArray()
        val weeks = root.optJSONArray("weeks") ?: org.json.JSONArray()
        writeText(zos, manifest, "4-net-live/manifest.json", rows.toString(), "页面运行时真实 fetch/XHR 请求与响应")
        val headers = StringBuilder()
        val urls = LinkedHashSet<String>()
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val url = row.optString("url", "")
            if (url.isNotBlank()) urls += url
            val responseHeaders = row.opt("responseHeaders")
            if (responseHeaders != null && responseHeaders.toString().isNotBlank()) {
                headers.append("== ").append(row.optString("method", "GET"))
                    .append(" ").append(url).append(" ==\n")
                    .append(responseHeaders).append("\n\n")
            }
            val body = row.optString("responseBody", "")
            if (body.isNotBlank()) writeText(zos, manifest, "4-net-live/${i + 1}.body", body, "真实响应正文")
        }
        if (replay.length() > 0) {
            writeText(zos, manifest, "4-net-replay-withparam/manifest.json", replay.toString(), "基于已观察 POST 请求的重放结果")
        }
        if (weeks.length() > 0) {
            writeText(zos, manifest, "4-net-replay-weeks/manifest.json", weeks.toString(), "基于已观察周参数的 1..25 周重放计划")
        }
        writeText(zos, manifest, "6-logs/network-live.json", rows.toString(), "机器可读运行时网络记录")
        writeText(zos, manifest, "6-logs/all-urls.txt", urls.joinToString("\n"), "运行时发现的 URL")
        if (headers.isNotEmpty()) writeText(zos, manifest, "6-logs/response-headers.txt", headers.toString(), "运行时响应头汇总")
        val downloadText = JwDiagnosticSession.exportDownloads()
        if (downloadText.lines().size > 2) writeText(zos, manifest, "4-downloads/manifest.txt", downloadText, "WebView 下载元数据")
        // inventoried instead of sharing uninspectable credentials or corrupt UTF-8.
        JwDiagnosticSession.exportDownloadBodies().forEach { (idx, body) ->
            val safe = (redactor.get() ?: com.imsx3d.classy.diagnostics.DiagnosticRedactor()).download(body)
            if (safe != null) writeText(zos, manifest, "4-downloads/${idx + 1}.body", safe, "已脱敏的文本下载实体")
            else writeText(zos, manifest, "4-downloads/${idx + 1}.omitted.txt",
                "Binary download omitted: unsupported redaction format; capturedBytes=${body.size}\n",
                "二进制下载未导出：当前无法保证脱敏；保留元数据和省略原因")
        }
        val har = buildHar(rows)
        if (har != null) writeText(zos, manifest, "6-logs/capture.har", har, "HAR 1.2 网络回放文件")
        val collectionSummary = org.json.JSONObject()
            .put("networkRecords", rows.length())
            .put("replayRecords", replay.length())
            .put("weekPlans", weeks.length())
            .put("responseBodies", rows.countBodies())
        writeText(
            zos,
            manifest,
            "6-logs/collection-summary.json",
            collectionSummary.toString(2) + "\n",
            "机器可读采集汇总"
        )
    }

    private fun buildHar(rows: org.json.JSONArray): String? {
        if (rows.length() == 0) return null
        val builder = org.json.JSONObject()
        builder.put("log", org.json.JSONObject().apply {
            put("version", "1.2")
            put("creator", org.json.JSONObject().put("name", "sleepy-android").put("version", "android"))
            val entries = org.json.JSONArray()
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val method = row.optString("method", "GET")
                val url = row.optString("url", "")
                val requestHeaders = toHarHeaders(row.optJSONObject("requestHeaders"))
                val request = org.json.JSONObject()
                    .put("method", method)
                    .put("url", url)
                    .put("httpVersion", "HTTP/1.1")
                    .put("cookies", org.json.JSONArray())
                    .put("headers", requestHeaders)
                    .put("queryString", harQueryString(url))
                    .put("headersSize", -1)
                    .put("bodySize", row.optString("requestBody", "").toByteArray(Charsets.UTF_8).size)
                val requestBody = row.optString("requestBody", "")
                if (requestBody.isNotEmpty()) {
                    request.put(
                        "postData",
                        org.json.JSONObject()
                            .put("mimeType", row.optJSONObject("requestHeaders")?.optString("Content-Type", "") ?: "")
                            .put("text", requestBody)
                    )
                }
                val status = row.optInt("status", -1)
                val responseHeaders = toHarHeaders(row.optJSONObject("responseHeaders"))
                val raw = row.optString("responseBody", "")
                val truncated = if (raw.length > 65536) raw.substring(0, 65536) else raw
                val response = org.json.JSONObject()
                    .put("status", if (status < 0) 0 else status)
                    .put("statusText", if (status < 0) "unknown" else "")
                    .put("httpVersion", "HTTP/1.1")
                    .put("cookies", org.json.JSONArray())
                    .put("headers", responseHeaders)
                    .put("content", org.json.JSONObject()
                        .put("size", raw.toByteArray(Charsets.UTF_8).size.toLong())
                        .put("text", truncated)
                        .put("mimeType", row.optJSONObject("responseHeaders")?.optString("Content-Type", "application/octet-stream") ?: "application/octet-stream"))
                    .put("redirectURL", if (status in 300..399) row.optString("finalUrl", "") else "")
                    .put("headersSize", -1)
                    .put("bodySize", raw.toByteArray(Charsets.UTF_8).size)
                val entry = org.json.JSONObject()
                    .put("startedDateTime", "1970-01-01T00:00:00.000Z")
                    .put("time", 0)
                    .put("request", request)
                    .put("response", response)
                    .put("cache", org.json.JSONObject())
                    .put("timings", org.json.JSONObject()
                        .put("send", 0)
                        .put("wait", 0)
                        .put("receive", 0))
                entries.put(entry)
            }
            put("entries", entries)
        })
        return builder.toString()
    }

    private fun harQueryString(url: String): org.json.JSONArray {
        val query = runCatching { android.net.Uri.parse(url).query }.getOrNull().orEmpty()
        val out = org.json.JSONArray()
        if (query.isBlank()) return out
        query.split('&').forEach { item ->
            val parts = item.split('=', limit = 2)
            out.put(org.json.JSONObject()
                .put("name", parts.firstOrNull().orEmpty())
                .put("value", parts.getOrNull(1).orEmpty()))
        }
        return out
    }

    private fun buildCollectLog(manifest: List<Pair<String, String>>): String = buildString {
        appendLine("# Session: ${JwDiagnosticSession.currentSessionId()}")
        appendLine("# Collected ${manifest.size} entries")
        appendLine()
        for ((path, _) in manifest) {
            appendLine("+ collected $path")
        }
    }

    private fun toHarHeaders(map: org.json.JSONObject?): org.json.JSONArray {
        val out = org.json.JSONArray()
        if (map == null) return out
        val keys = map.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out.put(org.json.JSONObject().put("name", k).put("value", map.optString(k, "")))
        }
        return out
    }

    private fun org.json.JSONArray.countBodies(): Int {
        var count = 0
        for (i in 0 until length()) if (optJSONObject(i)?.optString("responseBody", "").orEmpty().isNotBlank()) count++
        return count
    }

    private fun writeEnvironment(
        zos: ZipOutputStream,
        manifest: MutableList<Pair<String, String>>,
        ctx: Context?
    ) {
        val sb = StringBuilder()
        sb.appendLine("# Device / WebView Environment")
        sb.appendLine("sdk=${Build.VERSION.SDK_INT} release=${Build.VERSION.RELEASE} device=${Build.DEVICE} model=${Build.MODEL} manufacturer=${Build.MANUFACTURER}")
        sb.appendLine("appPackage=${ctx?.packageName ?: "(no ctx)"}")
        runCatching {
            val pi = android.webkit.WebView.getCurrentWebViewPackage()
            sb.appendLine("webviewPackage=${pi?.packageName ?: "(none)"} webviewVersion=${pi?.versionName ?: "(none)"}")
        }.onFailure { sb.appendLine("webviewPackage=<get failed: ${it.message}>") }
        writeText(zos, manifest, "env/device.txt", sb.toString(), "设备/Android SDK/WebView 实现版本")
    }

    private fun writeIndex(
        zos: ZipOutputStream,
        manifest: List<Pair<String, String>>
    ) {
        val sb = StringBuilder()
        sb.appendLine("Sleepy JW Diagnostic Package (sleepy-android)")
        sb.appendLine("session=${JwDiagnosticSession.currentSessionId()}")
        sb.appendLine()
        sb.appendLine("== 目录说明 ==")
        sb.appendLine("summary.txt  状态/锚点/帧路径/重试/hint/学校/版本")
        sb.appendLine("frames/      所有可达 frame 的 outerHTML 原文")
        sb.appendLine("dom-inventory.txt  DOM 可点元素清单(失败时反循救命)")
        sb.appendLine("netlog.txt   全程网络请求 + 请求头/响应头/重定向标记")
        sb.appendLine("console.txt  WebView console 输出")
        sb.appendLine("cookies-names.txt  Cookie 名字（不含值）")
        sb.appendLine("5-storage/  Web Storage(sessionStorage + localStorage)键名")
        sb.appendLine("2-inline/links.json  页面链接全集 + select 下拉枚举(学期码)")
        sb.appendLine("env/device.txt  SDK/包名/WebView 实现版本")
        sb.appendLine()
        sb.appendLine("== 文件清单 (path | 说明) ==")
        for ((path, desc) in manifest) {
            sb.appendLine("$path  |  $desc")
        }
        sb.appendLine()
        sb.appendLine("== 自查提示 ==")
        sb.appendLine("教务页面含课表，可能有姓名；长数字、登录信息与表单值已遮。介意就在群里私聊开发者。")
        zos.putNextEntry(ZipEntry("INDEX.txt"))
        zos.write(sb.toString().toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun writeText(
        zos: ZipOutputStream,
        manifest: MutableList<Pair<String, String>>,
        name: String,
        content: String,
        description: String
    ) {
        zos.putNextEntry(ZipEntry(name))
        zos.write((redactor.get() ?: com.imsx3d.classy.diagnostics.DiagnosticRedactor()).entry(name, content).toByteArray(Charsets.UTF_8))
        zos.closeEntry()
        manifest += name to description
    }

}
