package com.imsx3d.classy.data.jw

enum class FetchKind { WISEDU, ZF_NEW, QZ, QZ_IEAS }

object JwFetchProtocol {

    fun pick(school: JwSchoolInfo, currentUrl: String?): FetchKind? {
        val u = (currentUrl ?: school.url).lowercase()
        when (school.type) {
            JwProtocol.TYPE_WISEDU -> if (u.contains("/jwapp/")) return FetchKind.WISEDU
            JwProtocol.TYPE_ZF_NEW -> if (u.contains("/jwglxt/") || WEBVPN_HTTP_HEX.containsMatchIn(u)) {
                return FetchKind.ZF_NEW
            }
            JwProtocol.TYPE_QZ_IEAS -> return FetchKind.QZ_IEAS
            JwProtocol.TYPE_QZ, JwProtocol.TYPE_QZ_BR, JwProtocol.TYPE_QZ_WITH_NODE,
            JwProtocol.TYPE_QZ_OLD, JwProtocol.TYPE_QZ_CRAZY -> {
                if (school.enableFetch && u.contains("/jsxsd/")) return FetchKind.QZ
                return null
            }
        }
        if (u.contains("/jwapp/")) return FetchKind.WISEDU
        if (u.contains("/ieas2.1/") || u.contains("jwxt.buaa.edu.cn")) return FetchKind.QZ_IEAS
        if (u.contains("/jwglxt/") || WEBVPN_HTTP_HEX.containsMatchIn(u)) return FetchKind.ZF_NEW
        if (school.enableFetch && u.contains("/jsxsd/")) return FetchKind.QZ
        return null
    }

    private val WEBVPN_HTTP_HEX = Regex("""/http/[0-9a-f]{4,8}/""")

    fun pathSegment(kind: FetchKind): String = when (kind) {
        FetchKind.WISEDU -> "jwapp"
        FetchKind.ZF_NEW -> "jwglxt"
        FetchKind.QZ -> "jsxsd"
        FetchKind.QZ_IEAS -> "ieas2.1"
    }

    fun extractGnmkdm(url: String, default: String): String {
        val m = Regex("""gnmkdm=([A-Za-z0-9]+)""").find(url)
        return m?.groupValues?.get(1) ?: default
    }

    fun stripWebvpnPrefix(pathname: String): String {
        val httpHex = Regex("""^/http/[0-9a-f]{4,8}""")
        if (httpHex.containsMatchIn(pathname)) return pathname.substringAfter(httpHex.find(pathname)!!.value)
        val webHost = Regex("""^/webvpn/[^/]+""")
        if (webHost.containsMatchIn(pathname)) return pathname.substringAfter(webHost.find(pathname)!!.value)
        return pathname
    }
}
