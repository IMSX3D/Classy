package com.imsx3d.classy.ui.theme

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object AppearanceSchemeCodec {
    private val json = Json {
        classDiscriminator = "kind"
        encodeDefaults = true
        ignoreUnknownKeys = false
        isLenient = false
    }

    fun encode(scheme: AppearanceScheme): String = json.encodeToString(scheme)

    fun decode(document: String): Result<AppearanceScheme> = runCatching {
        json.decodeFromString<AppearanceScheme>(document)
    }
}
