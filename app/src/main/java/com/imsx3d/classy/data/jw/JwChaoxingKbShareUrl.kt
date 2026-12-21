package com.imsx3d.classy.data.jw

import java.net.URI
import java.net.URISyntaxException

private val sharePath = Regex("""(?:/[^/]+)*/res/(?:pc|app)/curriculum/schedule\.html""", RegexOption.IGNORE_CASE)

internal fun isChaoxingKbShareUrl(url: String): Boolean {
    val uri = try {
        URI(url)
    } catch (_: URISyntaxException) {
        return false
    }
    if (!uri.scheme.equals("https", ignoreCase = true) ||
        !uri.host.equals("kb.chaoxing.com", ignoreCase = true) ||
        uri.rawUserInfo != null || uri.port !in listOf(-1, 443) ||
        !sharePath.matches(uri.rawPath.orEmpty())
    ) return false

    val shareIds = uri.rawQuery.orEmpty().split('&').filter {
        it.substringBefore('=').equals("curriculumUuid", ignoreCase = true)
    }
    return shareIds.singleOrNull()?.substringAfter('=', "")?.isNotBlank() == true
}
