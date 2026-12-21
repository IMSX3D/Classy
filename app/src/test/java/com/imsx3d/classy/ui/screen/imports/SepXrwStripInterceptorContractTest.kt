package com.imsx3d.classy.ui.screen.imports

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SepXrwStripInterceptorContractTest {

    private val screen: String = loadSource("JwWebViewLoginScreen.kt")

    private val builder: String = loadSource("JwWebViewClientBuilder.kt")

    private val interceptor: String = loadSource("SepXrwRequestInterceptor.kt")

    private fun loadSource(filename: String): String {
        val rel = "app/src/main/java/com/imsx3d/classy/ui/screen/imports/$filename"
        val userDir = System.getProperty("user.dir")
        val fromAppDir = if (userDir.endsWith("/app")) "$userDir/src/main/java/com/imsx3d/classy/ui/screen/imports/$filename" else "$userDir/$rel"
        return sequenceOf(
                System.getProperty("sleepy.test.root")?.let { java.io.File(it, "$rel") },
                java.io.File(rel),
                java.io.File(fromAppDir),
            ).filterNotNull().firstOrNull { it.isFile }
            ?.readText()
            ?: error("Unable to load $filename source. Tried: $rel, $fromAppDir")
    }


    @Test
    fun builder_mustRejectInvalidCertificates() {
        assertTrue(builder.contains("handler.cancel()"))
        assertFalse("A matching hostname cannot authorize an invalid certificate", builder.contains("handler.proceed()"))
    }

    @Test
    fun builder_mustAssembleSepInterceptorForUcasDomain() {
        assertTrue(
            "Builder must check ucas.ac.cn domain to assemble SEP interceptor",
            Regex("""\.contains\(UCAS_DOMAIN""", RegexOption.IGNORE_CASE).containsMatchIn(builder) ||
                Regex("""ucas\.ac\.cn""", RegexOption.IGNORE_CASE).containsMatchIn(builder)
        )
        assertTrue(
            "Builder must instantiate SepXrwRequestInterceptor on UCAS",
            builder.contains("SepXrwRequestInterceptor(")
        )
    }

    @Test
    fun builder_capturesUserAgentOnMainThread() {
        assertTrue(
            "Builder must read userAgentString from webView.settings at factory time",
            builder.contains("webView.settings.userAgentString") ||
                builder.contains("webView.settings.userAgentString".replace("userAgentString", "userAgentString"))
        )
    }


    @Test
    fun interceptor_gateOnlySepHost() {
        assertTrue(
            "Proxy must be scoped to sep.ucas.ac.cn only",
            interceptor.contains("sep.ucas.ac.cn") &&
                Regex("""host\?\.equals\(SEP_HOST""").containsMatchIn(interceptor)
        )
    }

    @Test
    fun interceptor_stripsXrwAndAcceptEncoding() {
        assertTrue(
            "SKIP set must contain the root-cause header",
            Regex("""x-requested-with""").containsMatchIn(interceptor)
        )
        assertTrue(
            "SKIP set must contain accept-encoding (transparent gzip)",
            Regex("""accept-encoding""").containsMatchIn(interceptor)
        )
    }

    @Test
    fun interceptor_manualRedirectsWithCookieSync() {
        assertTrue(
            "Redirects must be followed manually (instanceFollowRedirects = false)",
            interceptor.contains("instanceFollowRedirects = false")
        )
        assertTrue(
            "Every hop must sync Set-Cookie into the WebView cookie jar",
            interceptor.contains("setCookie(")
        )
        assertTrue(
            "Hops must be capped",
            interceptor.contains("MAX_HOPS")
        )
    }

    @Test
    fun interceptor_leaveHostRedirectForTicketJumps() {
        assertTrue(
            "Leaving-host redirect must return a synthetic 302",
            interceptor.contains("leaveHostRedirect")
        )
    }

    @Test
    fun interceptor_postPassthroughLockedByUnitTests() {
        assertTrue(
            "handles() must gate on shouldProxy(host, method)",
            Regex("""fun\s+handles\s*\(\s*request:\s*WebResourceRequest\s*\)\s*:\s*Boolean\s*=\s*shouldProxy\(""")
                .containsMatchIn(interceptor)
        )
    }


    @Test
    fun desktopViewport_jsMustBeDeclaredInScreenFile() {
        assertTrue(
            "DESKTOP_VIEWPORT_JS constant must be declared in JwWebViewLoginScreen.kt",
            screen.contains("DESKTOP_VIEWPORT_JS")
        )
        assertTrue(
            "DESKTOP_VIEWPORT_JS must pin the layout viewport to a desktop-width (>980px)",
            Regex("""width=1024""").containsMatchIn(screen)
        )
    }

    @Test
    fun desktopViewport_builderMustPassDesktopModeToClient() {
        assertTrue(
            "Screen must pass desktopMode = desktopUa to JwWebViewClientBuilder.build",
            Regex("""desktopMode\s*=\s*desktopUa""").containsMatchIn(screen)
        )
        assertTrue(
            "Builder must forward desktopViewport into JwWebViewClientImpl",
            Regex("""JwWebViewClientImpl\([^)]*desktopViewport""", RegexOption.DOT_MATCHES_ALL)
                .containsMatchIn(builder)
        )
    }

    @Test
    fun desktopViewport_injectionGatedOnDesktopModeOnly() {
        assertTrue(
            "Builder onPageFinished must gate viewport injection on desktopViewport flag",
            Regex("""if\s*\(desktopViewport && url != null""").containsMatchIn(builder)
        )
        val onPageSection = builder.substringAfter("onPageFinished(view: WebView?, url: String?)")
        assertFalse(
            "Viewport injection must NOT be re-gated on any host (all-protocol by design)",
            onPageSection.contains("sep.ucas.ac.cn") || onPageSection.contains("ucas.ac.cn"),
        )
        assertTrue(
            "Builder onPageFinished must evaluateJavascript DESKTOP_VIEWPORT_JS",
            Regex("""evaluateJavascript\(DESKTOP_VIEWPORT_JS""").containsMatchIn(builder)
        )
    }
}
