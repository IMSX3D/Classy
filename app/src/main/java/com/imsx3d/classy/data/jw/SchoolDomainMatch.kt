package com.imsx3d.classy.data.jw

object SchoolDomainMatch {

    // 仅用于学校目录候选匹配，不得用于证书或安全边界判断。
    fun registrableDomain(host: String): String {
        val h = host.lowercase().trim().trimEnd('.')
        if (h.isEmpty()) return ""
        val parts = h.split('.')
        if (parts.size <= 2) return h
        val secondLevel = parts[parts.size - 2]
        val tld = parts.last()
        if ((tld == "cn" || tld == "hk" || tld == "uk" || tld == "tw" || tld == "jp") &&
            secondLevel in setOf("edu", "ac", "gov", "org")
        ) {
            return parts.takeLast(3).joinToString(".")
        }
        return parts.takeLast(2).joinToString(".")
    }

    fun hostOf(url: String): String {
        var u = url.trim()
        if (u.isEmpty()) return ""
        val schemeEnd = u.indexOf("://").let { if (it < 0) 0 else it + 3 }
        val rest = u.substring(schemeEnd)
        val slash = rest.indexOf('/')
        val hostAndPort = if (slash < 0) rest else rest.substring(0, slash)
        val colon = hostAndPort.indexOf(':')
        return if (colon < 0) hostAndPort else hostAndPort.substring(0, colon)
    }

    fun isVpnRewrite(host: String): Boolean {
        if (host.isBlank()) return false
        return host.contains("/webvpn/")
            || host.contains(".webvpn.")
            || host.startsWith("webvpn.")
    }

    fun matchSchool(url: String, catalog: List<JwSchoolInfo>): JwSchoolInfo? {
        val host = hostOf(url)
        if (host.isBlank()) return null
        if (isVpnRewrite(host)) return null
        val targetReg = registrableDomain(host)
        if (targetReg.isBlank()) return null
        return catalog.firstOrNull { s ->
            s.isSupported && s.hasUrl &&
                registrableDomain(hostOf(s.url)) == targetReg
        }
    }

    fun matchSchoolForUrlEntry(
        url: String,
        detectedType: String?,
        catalog: List<JwSchoolInfo>,
    ): JwSchoolInfo? {
        val host = hostOf(url).lowercase().trimEnd('.')
        if (registrableDomain(host) == "chaoxing.com") {
            return catalog.singleOrNull { school ->
                school.isSupported && school.hasUrl &&
                    hostOf(school.url).lowercase().trimEnd('.') == host &&
                    (detectedType.isNullOrBlank() || school.type == detectedType)
            }
        }
        val matched = matchSchool(url, catalog) ?: return null
        if (!detectedType.isNullOrBlank() && matched.type != detectedType) return null
        return matched
    }
}
