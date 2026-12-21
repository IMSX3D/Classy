package com.imsx3d.classy.util

object SupportedLanguages {
    fun normalize(code: String?): String = when (code?.substringBefore('-')?.lowercase()) {
        "zh", null -> "zh-CN"
        else -> "en"
    }
}
