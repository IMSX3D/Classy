package com.imsx3d.classy.ui.screen.imports

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import com.imsx3d.classy.util.BoundedImportReader

internal fun externalScheduleUri(intent: Intent?): Uri? {
    val uri = when (intent?.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            ?: intent.clipData?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.uri
        else -> null
    }
    return uri?.takeIf { it.scheme == "content" || it.scheme == "file" }
}

internal fun externalScheduleText(intent: Intent?): CharSequence? =
    intent?.takeIf { it.action == Intent.ACTION_SEND && supportsSharedScheduleText(it.type) }
        ?.getCharSequenceExtra(Intent.EXTRA_TEXT)

// Match the text formats advertised by ShareScheduleAlias for ACTION_SEND.
internal fun supportsSharedScheduleText(type: String?): Boolean =
    when (type?.substringBefore(';')?.trim()?.lowercase()) {
        "text/plain", "application/json",
        "text/csv", "text/comma-separated-values",
        "text/calendar", "text/x-vcalendar",
        "text/html", "application/xhtml+xml",
        "text/xml", "application/xml" -> true
        else -> false
    }

internal fun boundedSharedScheduleText(value: CharSequence): String {
    require(value.length <= BoundedImportReader.MAX_BYTES) { "Shared schedule is too large" }
    val text = value.toString().removePrefix("\uFEFF")
    require(text.toByteArray(Charsets.UTF_8).size <= BoundedImportReader.MAX_BYTES) { "Shared schedule is too large" }
    return text
}
