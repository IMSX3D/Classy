package com.imsx3d.classy.util

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class UpdateInfoParseTest {

    private fun parseReleaseJson(json: String, current: String, abi: String) =
        selectRelease(sequenceOf(JSONObject(json)), current, abi, UpdateChannel.Stable)

    private val sampleBody = """{"tag_name":"v1.0.32","body":"## v1.0.32\n\n修复 bug","assets":[
        {"name":"app-arm64-v8a-release.apk","browser_download_url":"https://example.com/a.apk"},
        {"name":"app-armeabi-v7a-release.apk","browser_download_url":"https://example.com/b.apk"}]}"""

    @Test
    fun parses_version_changelog_url_from_github_json() {
        val info = parseReleaseJson(sampleBody, "1.0.31", "arm64-v8a")
        assertEquals("1.0.32", info.version)
        assertEquals("## v1.0.32\n\n修复 bug", info.changelog)
        assertEquals("https://example.com/a.apk", info.downloadUrl)
        assertTrue(info.isUpdateAvailable)
    }

    @Test
    fun older_remote_version_is_not_an_update() {
        val info = parseReleaseJson(sampleBody, "1.0.33", "arm64-v8a")
        assertFalse(info.isUpdateAvailable)
    }

    @Test fun onlyExpectedSignedUpgradeCanReachInstaller() {
        val installed = ApkIdentity("sample.app", "0.2.0-preview.3", 14, setOf("a"))
        val next = installed.copy(version = "0.2.0", code = 15)
        assertTrue(next.isUpgradeOf(installed, next.version))
        listOf(next.copy(packageName = "sample"), next.copy(signers = emptySet()), next.copy(signers = setOf("b")),
            next.copy(code = 14), next.copy(code = 13), next.copy(version = "0.3.0")).forEach {
            assertFalse(it.isUpgradeOf(installed, next.version))
        }
        assertFalse(next.copy(version = "0.1.1").isUpgradeOf(installed, "0.1.1"))
    }

    @Test fun forceCannotReinstallOrDowngrade() {
        val body = sampleBody.replace("修复 bug", "SLEEPY_FORCE_UPDATE=true")
        for (current in listOf("1.0.32", "1.0.33-preview.1")) {
            assertFalse(parseReleaseJson(body, current, "arm64-v8a").isUpdateAvailable)
        }
    }

    @Test fun channelsFilterBeforeComparingUnorderedReleases() {
        fun release(tag: String) = JSONObject().put("tag_name", tag)
        val releases = sequenceOf(release("v0.2.0-preview.10").put("prerelease", true),
            release("v0.2.0-preview.2"), release("v0.1.1"), release("v9.0.0").put("draft", true),
            release("v8.0.0").put("prerelease", true), release("v3.0.0-rc.1"), release("v3.0.0-preview.01"),
            release("v3.0"), release("v03.0.0"), release("3.0.0"), release("v3.0.0+local"))
        val current = "0.2.0-preview.3"
        assertEquals(UpdateChannel.Preview, UpdateChannel.defaultFor(current))
        assertEquals(UpdateChannel.Stable, UpdateChannel.defaultFor("0.2.0"))
        assertFalse(selectRelease(releases, current, "arm64-v8a", UpdateChannel.Stable).isUpdateAvailable)
        assertEquals("0.2.0-preview.10", selectRelease(releases, current, "arm64-v8a", UpdateChannel.Preview).version)
        for (channel in UpdateChannel.entries) {
            val result = selectRelease(releases + release("v0.2.0"), current, "arm64-v8a", channel)
            assertEquals("0.2.0", result.version)
            assertTrue(result.isUpdateAvailable)
        }
    }

    @Test fun mirrorKeepsAssetsAndNotesWithTheSelectedRelease() {
        fun section(tag: String) = """<section><a href="/IMSX3D/Classy/releases/tag/$tag">$tag</a>
            <div class="markdown-body">Notes $tag</div>
            <a href="/IMSX3D/Classy/releases/download/$tag/app-x86_64-release.apk">APK</a></section>"""
        val html = section("v0.3.0-preview.1") + section("v0.2.0")
        val result = mirrorUpdate(html, "0.1.1", "x86_64", UpdateChannel.Stable)
        assertEquals("Notes v0.2.0", result.changelog)
        assertTrue(result.downloadUrl.endsWith("/v0.2.0/app-x86_64-release.apk"))
        assertEquals("0.3.0-preview.1", mirrorUpdate(html, "0.1.1", "x86_64", UpdateChannel.Preview).version)
    }

    @Test
    fun picks_correct_abi_asset() {
        val info = parseReleaseJson(sampleBody, "1.0.31", "armeabi-v7a")
        assertEquals("https://example.com/b.apk", info.downloadUrl)
    }

    @Test
    fun missing_asset_for_abi_returns_blank_url() {
        val noX86 = """{"tag_name":"v2.0.0","body":"x","assets":[
            {"name":"app-arm64-v8a-release.apk","browser_download_url":"https://example.com/a.apk"}]}"""
        val info = parseReleaseJson(noX86, "1.0.0", "x86_64")
        assertEquals("", info.downloadUrl)
    }


    private val githubAssetBody = """{"tag_name":"v1.0.47","body":"x","assets":[
        {"name":"app-arm64-v8a-release.apk","browser_download_url":"https://github.com/IMSX3D/Classy/releases/download/v1.0.47/app-arm64-v8a-release.apk"}]}"""

    @Test
    fun github_asset_url_is_rewritten_to_mirror() {
        val info = parseReleaseJson(githubAssetBody, "1.0.46", "arm64-v8a")
        assertEquals(
            "https://gh.qdp.qzz.io/IMSX3D/Classy/releases/download/v1.0.47/app-arm64-v8a-release.apk",
            info.downloadUrl
        )
    }

    @Test
    fun non_github_asset_url_passes_through_untouched() {
        val foreign = """{"tag_name":"v1.0.47","body":"x","assets":[
            {"name":"app-arm64-v8a-release.apk","browser_download_url":"https://example.com/a.apk"}]}"""
        val info = parseReleaseJson(foreign, "1.0.46", "arm64-v8a")
        assertEquals("https://example.com/a.apk", info.downloadUrl)
    }

    @Test
    fun github_direct_url_is_derived_from_mirror_url_for_fallback() {
        val mirror = "https://gh.qdp.qzz.io/IMSX3D/Classy/releases/download/v1.0.47/app-arm64-v8a-release.apk"
        val direct = "https://github.com/IMSX3D/Classy/releases/download/v1.0.47/app-arm64-v8a-release.apk"
        assertEquals(direct, toDirectGithubUrl(mirror))
        assertEquals(direct, toDirectGithubUrl(direct))
        assertEquals("https://gh.qdp.qzz.io/other/page", toDirectGithubUrl("https://gh.qdp.qzz.io/other/page"))
    }


    private val mirrorPage = """
        <html><head><title>Release v1.0.39</title></head><body>
        <div data-pjax="true" data-test-selector="body-content" data-view-component="true" class="markdown-body tmp-my-3"><h2>v1.0.39</h2>
        <p>Two changes: bug reported in <a class="issue-link" href="https://github.com/IMSX3D/Classy/issues/5">#5</a> is fixed.</p>
        <h3>New</h3>
        <p><strong>Each time slot keeps its own week range</strong></p>
        <ul>
        <li>Every time slot carries its own start week.</li>
        <li>Slots that share a day stay separate.</li>
        </ul>
        <h3>Fixes</h3>
        <ul>
        <li><strong>Weekday header wrong date</strong> is fixed.</li>
        </ul>
        </div>
        </body></html>
    """.trimIndent()

    @Test
    fun mirrorPage_extracts_markdown_body_block() {
        val md = parseMirrorPage(mirrorPage)
        assertTrue(md.contains("Each time slot keeps its own week range"))
        assertTrue(md.contains("start week"))
    }

    @Test
    fun mirrorPage_converts_headings_lists_bold_links() {
        val md = parseMirrorPage(mirrorPage)
        assertTrue(md.contains("## v1.0.39"))
        assertTrue(md.contains("### New"))
        assertTrue(md.contains("### Fixes"))
        assertTrue(md.contains("- Every time slot carries its own start week."))
        assertTrue(md.contains("**Each time slot keeps its own week range**"))
        assertTrue(md.contains("[#5](https://github.com/IMSX3D/Classy/issues/5)"))
    }

    @Test
    fun mirrorPage_strips_unsafe_tags_and_keeps_text() {
        val md = parseMirrorPage(mirrorPage)
        assertFalse(md.contains("<div"))
        assertFalse(md.contains("class="))
        assertFalse(md.contains("data-pjax"))
    }

    @Test
    fun mirrorPage_no_markdown_body_returns_empty() {
        assertEquals("", parseMirrorPage("<html><body>404</body></html>"))
    }

    @Test
    fun mirrorPage_multiple_markdown_bodies_uses_first() {
        val two = mirrorPage.replace(
            "</body>", """
            <div class="markdown-body"><h2>comment</h2></div></body>
        """.trimIndent()
        )
        val md = parseMirrorPage(two)
        assertTrue(md.contains("Each time slot keeps its own week range"))
        assertFalse(md.contains("comment"))
    }

    @Test
    fun mirrorPage_handles_multiline_div_without_regex_greed() {
        val md = parseMirrorPage(mirrorPage)
        assertFalse(md.contains("</body>"))
        assertFalse(md.contains("</html>"))
    }
}
