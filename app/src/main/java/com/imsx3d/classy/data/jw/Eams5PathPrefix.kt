package com.imsx3d.classy.data.jw

object Eams5PathPrefix {

    const val DEFAULT = "/eams5-student"

    const val STUDENT = "/student"

    fun fromSchoolUrl(url: String): String {
        val u = url.lowercase()
        if (u.contains("/eams5-student")) return DEFAULT
        if (u.contains("/for-std/") || u.contains("/student/")) return STUDENT
        return DEFAULT
    }
}

const val EAMS5_PREFIX_PLACEHOLDER = "__EAMS5_PREFIX__"

fun eams5PathPrefixFor(url: String): String = Eams5PathPrefix.fromSchoolUrl(url)

val EAMS5_STUDENT_ID_REGEX: Regex = Regex("""studentId\s*[=:]\s*['"]?([A-Za-z0-9]+)['"]?""")

fun extractEams5StudentId(html: String): String? {
    val m = EAMS5_STUDENT_ID_REGEX.find(html) ?: return null
    return m.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
}

fun isEams5LoginRedirect(finalUrl: String): Boolean {
    if (finalUrl.isBlank()) return false
    return finalUrl.contains("/login") || finalUrl.contains("login?")
}
