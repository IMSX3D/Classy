package com.imsx3d.classy.ui.screen.imports

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SepXrwRequestInterceptorTest {


    @Test
    fun shouldProxy_sepGet_true() {
        assertTrue(SepXrwRequestInterceptor.shouldProxy("sep.ucas.ac.cn", "GET"))
    }

    @Test
    fun shouldProxy_caseInsensitiveHostAndMethod_true() {
        assertTrue(SepXrwRequestInterceptor.shouldProxy("SEP.UCAS.AC.CN", "get"))
    }

    @Test
    fun shouldProxy_postPassthrough_false() {
        assertFalse(SepXrwRequestInterceptor.shouldProxy("sep.ucas.ac.cn", "POST"))
    }

    @Test
    fun shouldProxy_otherHosts_false() {
        assertFalse(SepXrwRequestInterceptor.shouldProxy("xkgo.ucas.ac.cn", "GET"))
        assertFalse(SepXrwRequestInterceptor.shouldProxy("jwxt.example.edu", "GET"))
    }

    @Test
    fun shouldProxy_nullHost_false() {
        assertFalse(SepXrwRequestInterceptor.shouldProxy(null, "GET"))
        assertFalse(SepXrwRequestInterceptor.shouldProxy("sep.ucas.ac.cn", null))
    }


    @Test
    fun contentType_html_withCharset() {
        val (mime, enc) = SepXrwRequestInterceptor.contentTypeParts("text/html;charset=UTF-8")
        assertEquals("text/html", mime)
        assertEquals("utf-8", enc)
    }

    @Test
    fun contentType_json_withCharset() {
        val (mime, enc) = SepXrwRequestInterceptor.contentTypeParts("application/json;charset=UTF-8")
        assertEquals("application/json", mime)
        assertEquals("utf-8", enc)
    }

    @Test
    fun contentType_nullOrBlank_fallsBackToHtml() {
        assertEquals("text/html", SepXrwRequestInterceptor.contentTypeParts(null).first)
        assertEquals("text/html", SepXrwRequestInterceptor.contentTypeParts("").first)
    }

    @Test
    fun contentType_noCharset_encodingNull() {
        val (mime, enc) = SepXrwRequestInterceptor.contentTypeParts("text/html")
        assertEquals("text/html", mime)
        assertEquals(null, enc)
    }

    @Test
    fun contentType_quotedCharset_strippedAndLowercased() {
        val (mime, enc) = SepXrwRequestInterceptor.contentTypeParts("text/html;charset=\"utf-8\"")
        assertEquals("text/html", mime)
        assertEquals("utf-8", enc)
    }

    @Test
    fun contentType_multipleParams_charsetExtracted() {
        val (mime, enc) = SepXrwRequestInterceptor.contentTypeParts("text/html; foo=bar; charset=UTF-8")
        assertEquals("text/html", mime)
        assertEquals("utf-8", enc)
    }


    @Test
    fun resolveRedirect_absoluteLocation() {
        val got = SepXrwRequestInterceptor.resolveRedirect(
            "https://sep.ucas.ac.cn/appStore",
            "https://sep.ucas.ac.cn/?loginFrom=/appStore"
        )
        assertEquals("https://sep.ucas.ac.cn/?loginFrom=/appStore", got)
    }

    @Test
    fun resolveRedirect_protocolRelativeLocation() {
        val got = SepXrwRequestInterceptor.resolveRedirect(
            "https://sep.ucas.ac.cn/appStore",
            "//sep.ucas.ac.cn/?loginFrom=/appStore"
        )
        assertEquals("https://sep.ucas.ac.cn/?loginFrom=/appStore", got)
    }

    @Test
    fun resolveRedirect_absolutePathLocation() {
        val got = SepXrwRequestInterceptor.resolveRedirect(
            "http://sep.ucas.ac.cn/appStore",
            "/include/jump?to=x"
        )
        assertEquals("http://sep.ucas.ac.cn/include/jump?to=x", got)
    }

    @Test
    fun resolveRedirect_relativePathLocation() {
        val got = SepXrwRequestInterceptor.resolveRedirect(
            "http://sep.ucas.ac.cn/a/b",
            "c/d"
        )
        assertEquals("http://sep.ucas.ac.cn/a/c/d", got)
    }

    @Test
    fun resolveRedirect_blankLocation_staysOnCurrentUrl() {
        val got = SepXrwRequestInterceptor.resolveRedirect("https://sep.ucas.ac.cn/appStore", "  ")
        assertEquals("https://sep.ucas.ac.cn/appStore", got)
    }
}
