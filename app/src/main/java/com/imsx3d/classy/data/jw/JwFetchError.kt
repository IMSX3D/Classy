package com.imsx3d.classy.data.jw

import android.content.Context
import com.imsx3d.classy.R
import org.json.JSONObject

sealed class FetchErrorKind {
    object SessionExpired : FetchErrorKind()
    object ParseFailed : FetchErrorKind()
    object Network : FetchErrorKind()
    object Empty : FetchErrorKind()
}

data class FetchError(
    val kind: FetchErrorKind,
    val message: String,
    val schoolType: String? = null,
    val url: String? = null,
) {
    fun userMessage(ctx: Context): String = when (kind) {
        FetchErrorKind.SessionExpired -> ctx.getString(R.string.jw_fetch_session_expired)
        FetchErrorKind.ParseFailed -> ctx.getString(R.string.jw_fetch_parse_failed)
        FetchErrorKind.Network -> ctx.getString(R.string.jw_fetch_network)
        FetchErrorKind.Empty -> ctx.getString(R.string.jw_fetch_empty)
    }
}

object JwFetchError {
    private const val KEY_KIND = "kind"
    private const val KEY_MSG = "msg"
    private const val KEY_TYPE = "type"
    private const val KEY_URL = "url"

    fun toJson(err: FetchError): String {
        val kindStr = when (err.kind) {
            FetchErrorKind.SessionExpired -> "SESSION_EXPIRED"
            FetchErrorKind.ParseFailed -> "PARSE_FAILED"
            FetchErrorKind.Network -> "NETWORK"
            FetchErrorKind.Empty -> "EMPTY"
        }
        return JSONObject()
            .put(KEY_KIND, kindStr)
            .put(KEY_MSG, err.message)
            .put(KEY_TYPE, err.schoolType ?: JSONObject.NULL)
            .put(KEY_URL, err.url ?: JSONObject.NULL)
            .toString()
    }

    fun fromJson(s: String): FetchError? = try {
        val obj = JSONObject(s)
        val kind = when (obj.optString(KEY_KIND)) {
            "SESSION_EXPIRED" -> FetchErrorKind.SessionExpired
            "PARSE_FAILED" -> FetchErrorKind.ParseFailed
            "NETWORK" -> FetchErrorKind.Network
            "EMPTY" -> FetchErrorKind.Empty
            else -> return null
        }
        FetchError(
            kind = kind,
            message = obj.optString(KEY_MSG),
            schoolType = obj.optString(KEY_TYPE).ifBlank { null },
            url = obj.optString(KEY_URL).ifBlank { null },
        )
    } catch (e: Exception) {
        null
    }
}
