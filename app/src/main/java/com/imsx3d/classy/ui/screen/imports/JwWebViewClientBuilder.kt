package com.imsx3d.classy.ui.screen.imports

import android.net.http.SslError
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.net.toUri
import com.imsx3d.classy.data.jw.JwSchoolInfo

object JwWebViewClientBuilder {

    fun build(
        webView: WebView,
        school: JwSchoolInfo,
        desktopMode: Boolean = false,
        onConnectionFailure: (Boolean) -> Unit = {},
        onPageFinished: (String?) -> Unit = {},
    ): WebViewClient {
        val userAgent = webView.settings.userAgentString
        val schoolHost = school.url.toUri().host.orEmpty()
        val ctx = JwInterceptorContext(
            userAgent = userAgent,
            cookieManager = CookieManager.getInstance(),
            schoolHost = schoolHost,
        )
        val interceptors = assembleInterceptors(school)
        val desktopViewport = desktopMode
        return JwWebViewClientImpl(interceptors, ctx, desktopViewport, onConnectionFailure, onPageFinished)
    }

    private fun assembleInterceptors(school: JwSchoolInfo): List<JwRequestInterceptor> {
        val list = mutableListOf<JwRequestInterceptor>()
        if (school.url.contains(UCAS_DOMAIN, ignoreCase = true)) {
            list += SepXrwRequestInterceptor()
        }
        return list.toList()
    }

    private const val UCAS_DOMAIN = "ucas.ac.cn"
}

private class JwWebViewClientImpl(
    private val interceptors: List<JwRequestInterceptor>,
    private val ctx: JwInterceptorContext,
    private val desktopViewport: Boolean,
    private val onConnectionFailure: (Boolean) -> Unit,
    private val onPageFinished: (String?) -> Unit,
) : WebViewClient() {

    override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
        onConnectionFailure(false)
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
        if (request.isForMainFrame && error.errorCode in setOf(ERROR_CONNECT, ERROR_HOST_LOOKUP, ERROR_TIMEOUT)) {
            onConnectionFailure(true)
        }
    }

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
    ): WebResourceResponse? {
        val response = interceptors.firstOrNull { it.handles(request) }?.handle(request, ctx)
        JwDiagnosticSession.recordRequest(request, response)
        return response
    }

    override fun onReceivedSslError(
        view: WebView,
        handler: SslErrorHandler,
        error: SslError,
    ) {
        handler.cancel()
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        onPageFinished(url)
        if (desktopViewport && url != null) {
            view?.evaluateJavascript(DESKTOP_VIEWPORT_JS, null)
            view?.postDelayed({
                view.evaluateJavascript(DESKTOP_VIEWPORT_JS, null)
            }, 300)
        }
    }
}
