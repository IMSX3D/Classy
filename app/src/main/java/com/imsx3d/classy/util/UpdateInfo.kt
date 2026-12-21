package com.imsx3d.classy.util

internal data class ApkIdentity(val packageName: String, val version: String, val code: Long, val signers: Set<String>) {
    fun isUpgradeOf(installed: ApkIdentity, expectedVersion: String): Boolean =
        packageName == installed.packageName && signers.isNotEmpty() && signers == installed.signers &&
            code > installed.code && version == expectedVersion && VersionUtils.compare(version, installed.version) > 0
}

data class UpdateInfo(
    val version: String,
    val changelog: String,
    val downloadUrl: String,
    val isUpdateAvailable: Boolean
) {
    val canDownload: Boolean get() = isUpdateAvailable && isValidDownloadUrl(downloadUrl)
}

fun isValidDownloadUrl(url: String): Boolean = runCatching {
    val uri = java.net.URI(url)
    uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null
}.getOrDefault(false)

enum class UpdateChannel {
    Stable, Preview;

    companion object {
        fun defaultFor(version: String) = if ("-preview." in version) Preview else Stable
    }
}

private val releaseTag = Regex("""v(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)(?:-preview\.[1-9][0-9]*)?""")

private fun UpdateChannel.accepts(tag: String, prerelease: Boolean): Boolean {
    if (!releaseTag.matches(tag)) return false
    val preview = "-preview." in tag
    return if (preview) this == UpdateChannel.Preview else !prerelease
}

private const val MIRROR_HOST = "https://gh.qdp.qzz.io"
private const val GITHUB_DOWNLOAD_HOST = "https://github.com"
private const val DOWNLOAD_PATH = "releases/download/"

internal fun selectRelease(
    releases: Sequence<org.json.JSONObject>, currentVersion: String, abi: String, channel: UpdateChannel
): UpdateInfo {
    val release = releases.filter {
        !it.optBoolean("draft") && channel.accepts(it.optString("tag_name"), it.optBoolean("prerelease"))
    }.maxWithOrNull { a, b -> VersionUtils.compare(a.getString("tag_name"), b.getString("tag_name")) }
        ?: return UpdateInfo(currentVersion, "", "", false)
    val version = release.getString("tag_name").removePrefix("v")
    val assets = release.optJSONArray("assets")
    val url = assets?.let {
        (0 until it.length()).asSequence().mapNotNull(it::optJSONObject)
            .firstOrNull { asset -> asset.optString("name") == "app-$abi-release.apk" }
            ?.optString("browser_download_url")?.takeIf(::isValidDownloadUrl)?.toMirrorDownloadUrl()
    }
    return UpdateInfo(version, if (release.isNull("body")) "" else release.getString("body"), url.orEmpty(),
        VersionUtils.compare(version, currentVersion) > 0)
}

internal fun mirrorUpdate(html: String, current: String, abi: String, channel: UpdateChannel): UpdateInfo {
    val doc = org.jsoup.Jsoup.parse(html, GITHUB_DOWNLOAD_HOST)
    val prefix = "/${AppIdentity.REPO_SLUG}/releases/tag/"
    val entries = doc.select("section").ifEmpty { listOf(doc) }
    val candidates = entries.mapNotNull { section ->
        val link = section.selectFirst("a[href^=$prefix]") ?: return@mapNotNull null
        val tag = link.attr("href").removePrefix(prefix)
        val labels = section.select(".Label").eachText()
        if (labels.any { it.equals("Draft", true) } ||
            !channel.accepts(tag, labels.any { it.equals("Pre-release", true) })) return@mapNotNull null
        tag to section
    }
    require(doc.selectFirst("a[href^=$prefix]") != null)
    val (tag, section) = candidates.maxWithOrNull { a, b -> VersionUtils.compare(a.first, b.first) }
        ?: return UpdateInfo(current, "", "", false)
    val path = "/${AppIdentity.REPO_SLUG}/${DOWNLOAD_PATH}$tag/app-$abi-release.apk"
    val url = section.select("a[href]").firstOrNull { it.attr("href") in listOf(path,
        GITHUB_DOWNLOAD_HOST + path, MIRROR_HOST + path) }?.absUrl("href").orEmpty().toMirrorDownloadUrl()
    val version = tag.removePrefix("v")
    return UpdateInfo(version, parseMirrorPage(section.html()), url, VersionUtils.compare(version, current) > 0)
}

private fun String.toMirrorDownloadUrl(): String =
    if (startsWith("$GITHUB_DOWNLOAD_HOST/${AppIdentity.REPO_SLUG}/$DOWNLOAD_PATH"))
        replacePrefix(GITHUB_DOWNLOAD_HOST, MIRROR_HOST)
    else this

fun toDirectGithubUrl(url: String): String = when {
    url.startsWith("$MIRROR_HOST/${AppIdentity.REPO_SLUG}/$DOWNLOAD_PATH") ->
        url.replacePrefix(MIRROR_HOST, GITHUB_DOWNLOAD_HOST)
    else -> url
}

private fun String.replacePrefix(prefix: String, replacement: String): String =
    replacement + substring(prefix.length)

fun parseMirrorPage(pageHtml: String): String {
    val open = Regex("""<div\b[^>]*class="[^"]*markdown-body[^"]*"[^>]*>""")
        .find(pageHtml) ?: return ""
    val rest = pageHtml.substring(open.range.last + 1)
    val close = rest.indexOf("</div>")
    if (close < 0) return ""
    return htmlToMarkdown(rest.substring(0, close)).trim()
}

private fun htmlToMarkdown(html: String): String {
    var s = html
    s = Regex("""<h([1-6])[^>]*>(.*?)</h\1>""", RegexOption.DOT_MATCHES_ALL).replace(s) { m ->
        val hashes = "#".repeat(m.groupValues[1].toInt())
        "\n\n$hashes ${m.groupValues[2].trim()}\n\n"
    }
    s = Regex("""<li[^>]*>(.*?)</li>""", RegexOption.DOT_MATCHES_ALL).replace(s) { m ->
        "\n- ${m.groupValues[1].trim()}"
    }
    s = Regex("""</?[uo]l[^>]*>""").replace(s, "\n")
    s = Regex("""<p[^>]*>(.*?)</p>""", RegexOption.DOT_MATCHES_ALL).replace(s) { m ->
        "\n\n${m.groupValues[1].trim()}\n\n"
    }
    s = Regex("""<(strong|b)[^>]*>(.*?)</\1>""", RegexOption.DOT_MATCHES_ALL).replace(s) { m ->
        "**${m.groupValues[2].trim()}**"
    }
    s = Regex("""<(em|i)[^>]*>(.*?)</\1>""", RegexOption.DOT_MATCHES_ALL).replace(s) { m ->
        "*${m.groupValues[2].trim()}*"
    }
    s = Regex("""<code[^>]*>(.*?)</code>""", RegexOption.DOT_MATCHES_ALL).replace(s) { m ->
        "`${m.groupValues[1].trim()}`"
    }
    s = Regex("""<a\b[^>]*href="([^"]*)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL).replace(s) { m ->
        "[${m.groupValues[2].trim()}](${m.groupValues[1]})"
    }
    s = Regex("""<[^>]+>""").replace(s, "")
    s = decodeEntities(s)
    return s.replace(Regex("""\n{3,}"""), "\n\n")
}

private fun decodeEntities(s: String): String = s
    .replace("&amp;", "&")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&nbsp;", " ")
