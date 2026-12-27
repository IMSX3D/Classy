package com.imsx3d.classy.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import com.imsx3d.classy.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

object UpdateManager {
    private fun event(step: String,result: String,code: Int = 0,source: String? = null) {
        val fields=mutableListOf<Pair<com.imsx3d.classy.diagnostics.DiagnosticField,Any>>(
            com.imsx3d.classy.diagnostics.DiagnosticField.STEP to step,
            com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to result,
            com.imsx3d.classy.diagnostics.DiagnosticField.CODE to code)
        source?.let { fields += com.imsx3d.classy.diagnostics.DiagnosticField.SOURCE to it }
        com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.UPDATE,*fields.toTypedArray())
    }
    private suspend fun <T> updateOperation(step: String,action: suspend () -> T): T {
        event(step,"start")
        return try { action().also { event(step,"success") } }
        catch(cancel: kotlinx.coroutines.CancellationException) { event(step,"cancel");throw cancel }
        catch(error: Exception) { event(step,"failure");throw error }
    }
    private const val GITHUB_API = "https://api.github.com/repos/${AppIdentity.REPO_SLUG}/releases"
    private const val MIRROR_RELEASE = "https://gh.qdp.qzz.io/${AppIdentity.REPO_SLUG}/releases"

    private fun currentAbiAsset(): String = when {
        Build.SUPPORTED_ABIS.any { it == "arm64-v8a" } -> "app-arm64-v8a-release.apk"
        Build.SUPPORTED_ABIS.any { it == "armeabi-v7a" } -> "app-armeabi-v7a-release.apk"
        Build.SUPPORTED_ABIS.any { it == "x86_64" } -> "app-x86_64-release.apk"
        else -> "app-arm64-v8a-release.apk"
    }

    private fun currentAbi(): String = currentAbiAsset()
        .removePrefix("app-").removeSuffix("-release.apk")

    suspend fun fetchUpdateInfo(context: Context): UpdateInfo = withContext(Dispatchers.IO) { updateOperation("check") {
        check(AppIdentity.hasReleaseUpdates) { "当前构建不使用正式版更新，请使用对应的测试安装包" }

        val channel = AppPrefs.updateChannel(context)
        val version = BuildConfig.VERSION_NAME
        val abi = currentAbi()
        val job = coroutineContext
        try {
            val releases = sequence {
                var page = 1
                do {
                    job.ensureActive()
                    val items = org.json.JSONArray(readText("$GITHUB_API?per_page=100&page=${page++}"))
                    for (i in 0 until items.length()) items.optJSONObject(i)?.let { yield(it) }
                } while (items.length() == 100)
            }
            selectRelease(releases, version, abi, channel)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            job.ensureActive()
            mirrorUpdate(readText(MIRROR_RELEASE), version, abi, channel)
        }
    } }

    suspend fun downloadApk(
        context: Context, info: UpdateInfo, onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) { updateOperation("download") {
        require(info.canDownload) { "当前版本尚无适用于此设备的安装包，请稍后重试或查看发布页" }

        val target = File.createTempFile("sleepy-update-", ".apk", context.cacheDir)
        downloadVerifiedApk(info.downloadUrl, target, onProgress, { url, resume -> request(url, "download", resume) }) {
            verifiedArchive(context, it, info.version)
        }
    } }

    class InvalidUpdateApk : Exception()

    @Suppress("DEPRECATION")
    private fun verifiedArchive(context: Context, file: File, expectedVersion: String): Boolean {
        val pm = context.packageManager
        val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        val flags = if (modern) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        fun PackageInfo.identity(): ApkIdentity {
            val signers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) signingInfo?.apkContentsSigners else signatures
            return ApkIdentity(packageName, versionName.orEmpty(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) longVersionCode else versionCode.toLong(),
                signers.orEmpty().map { it.toCharsString() }.toSet())
        }
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return false
        return archive.identity().isUpgradeOf(pm.getPackageInfo(context.packageName, flags).identity(), expectedVersion)
    }

    fun cleanOldApk(context: Context) {
        context.cacheDir.listFiles { it.name.startsWith("sleepy-update-") }
            ?.forEach { it.delete() }
    }

    fun install(context: Context, file: File) {
        com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.UPDATE,
            com.imsx3d.classy.diagnostics.DiagnosticField.STEP to "install",
            com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to "start")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try { context.startActivity(intent);event("install","success") }
        catch(error: Exception) { event("install","failure");throw error }
    }

    private fun readText(url: String): String {
        val conn = request(url)
        return try { conn.inputStream.bufferedReader().use { it.readText() } }
        finally { conn.disconnect() }
    }

    private fun request(url: String, step: String = "check", resume: ApkResume? = null): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 60_000
        conn.instanceFollowRedirects = true
        resume?.applyTo(conn)
        conn.setRequestProperty("User-Agent", "Sleepy/${BuildConfig.VERSION_NAME}")
        conn.setRequestProperty("Accept", "application/json,text/html,*/*")
        if (step == "download") conn.setRequestProperty("Accept-Encoding", "identity")
        try {
            val status = conn.responseCode
            event(step,if(status in 200..299) "success" else "failure",status,
                if(URL(url).host=="github.com" || URL(url).host=="api.github.com") "github" else "mirror")
            check(status in 200..299) { "HTTP $status" }
            return conn
        } catch (failure: Exception) {
            conn.disconnect()
            throw failure
        }
    }
}

// Only reuse a prefix from this attempt, never from a previous download or another origin.
internal data class ApkResume(val offset: Long, val total: Long, val etag: String, val source: String) {
    fun applyTo(connection: HttpURLConnection) {
        connection.setRequestProperty("Range", "bytes=$offset-")
        connection.setRequestProperty("If-Range", etag)
    }

    fun matches(connection: HttpURLConnection): Boolean =
        connection.url.toExternalForm() == source &&
            connection.getHeaderField("ETag") == etag &&
            connection.getHeaderField("Content-Range") == "bytes $offset-${total - 1}/$total" &&
            (connection.contentLengthLong < 0 || connection.contentLengthLong == total - offset)
}

private val strongEtag = Regex("\"[!#-~]*\"")

private suspend fun readApkPart(
    connection: HttpURLConnection, target: File, resume: ApkResume?, onProgress: (Int) -> Unit
): ApkResume? {
    val append = when (val status = connection.responseCode) {
        HttpURLConnection.HTTP_OK -> false // Range ignored or resource changed: replace the prefix.
        HttpURLConnection.HTTP_PARTIAL -> {
            if (resume == null || !resume.matches(connection) || target.length() != resume.offset) {
                throw IOException("Unexpected APK range")
            }
            true
        }
        else -> throw IOException("HTTP $status")
    }
    if (!connection.contentEncoding.isNullOrBlank() && !connection.contentEncoding.equals("identity", true)) {
        throw IOException("Unexpected APK encoding")
    }
    if (!append && resume != null) onProgress(0)
    val total = if (append) requireNotNull(resume).total else connection.contentLengthLong
    var downloaded = if (append) requireNotNull(resume).offset else 0L
    val tag = connection.getHeaderField("ETag")?.takeIf(strongEtag::matches)
    var interrupted: IOException? = null
    connection.inputStream.use { input ->
        java.io.FileOutputStream(target, append).buffered().use { output ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                coroutineContext.ensureActive()
                val count = try { input.read(buffer) } catch (error: IOException) {
                    interrupted = error
                    break
                }
                coroutineContext.ensureActive()
                if (count < 0) break
                downloaded += count
                if (total >= 0 && downloaded > total) throw IOException("APK exceeds Content-Length")
                output.write(buffer, 0, count)
                if (total > 0) onProgress((downloaded * 100.0 / total).toInt().coerceAtMost(99))
            }
        }
    }
    coroutineContext.ensureActive()
    if (resume == null && tag != null && downloaded > 0 && downloaded < total) {
        return ApkResume(downloaded, total, tag, connection.url.toExternalForm())
    }
    interrupted?.let { throw it }
    if (downloaded == 0L || (total >= 0 && downloaded != total)) throw IOException("Incomplete APK download")
    return null
}

internal suspend fun downloadVerifiedApk(
    url: String,
    target: File,
    onProgress: (Int) -> Unit,
    request: (String, ApkResume?) -> HttpURLConnection,
    verify: (File) -> Boolean,
): File {
    suspend fun attempt(attemptUrl: String) {
        var resume: ApkResume? = null
        do {
            coroutineContext.ensureActive()
            val connection = request(attemptUrl, resume)
            resume = try {
                readApkPart(connection, target, resume, onProgress)
            } finally {
                connection.disconnect()
            }
        } while (resume != null)

        coroutineContext.ensureActive()
        val verified = try {
            verify(target)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            false
        }
        coroutineContext.ensureActive()
        if (!verified) throw UpdateManager.InvalidUpdateApk()
    }

    var complete = false
    try {
        try {
            attempt(url)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (primary: Exception) {
            val direct = toDirectGithubUrl(url)
            if (direct == url) throw primary
            coroutineContext.ensureActive()
            onProgress(0)
            attempt(direct)
        }
        onProgress(100)
        coroutineContext.ensureActive()
        complete = true
        return target
    } finally {
        if (!complete) target.delete()
    }
}
