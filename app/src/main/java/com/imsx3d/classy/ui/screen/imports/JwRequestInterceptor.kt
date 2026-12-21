package com.imsx3d.classy.ui.screen.imports

import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse

interface JwRequestInterceptor {

    fun handles(request: WebResourceRequest): Boolean

    fun handle(
        request: WebResourceRequest,
        ctx: JwInterceptorContext
    ): WebResourceResponse?
}

data class JwInterceptorContext(
    val userAgent: String,
    val cookieManager: CookieManager,
    val schoolHost: String,
)