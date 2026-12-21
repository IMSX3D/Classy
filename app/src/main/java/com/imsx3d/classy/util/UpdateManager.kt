package com.imsx3d.classy.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.imsx3d.classy.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

object UpdateManager {
    private const val TAG = "UpdateManager"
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
        try {
            downloadOnce(info.downloadUrl, target, onProgress)
        } catch (primary: Exception) {
            if (primary is kotlinx.coroutines.CancellationException) throw primary
            val direct = toDirectGithubUrl(info.downloadUrl)
            if (direct == info.downloadUrl) throw primary
            Log.w(TAG, "mirror download failed, falling back to github direct", primary)
            target.delete()
            downloadOnce(direct, target, onProgress)
        }
        coroutineContext.ensureActive()
        if (!runCatching { verifiedArchive(context, target, info.version) }.getOrDefault(false)) {
            target.delete()
            throw InvalidUpdateApk()
        }
        target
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

    private suspend fun downloadOnce(
        url: String, target: File, onProgress: (Int) -> Unit
    ) {
        val conn = request(url,"download")
        val total = conn.contentLengthLong.coerceAtLeast(1L)
        try {
            conn.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buf = ByteArray(8 * 1024)
                    var downloaded = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        downloaded += n
                        onProgress((downloaded * 100 / total).toInt().coerceIn(0, 100))
                    }
                }
            }
        } catch (e: Exception) {
            target.delete()
            throw e
        } finally {
            conn.disconnect()
        }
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

    private fun request(url: String,step: String = "check"): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 60_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "Sleepy/${BuildConfig.VERSION_NAME}")
        conn.setRequestProperty("Accept", "application/json,text/html,*/*")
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
