package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.data.parser.ScheduleParser

internal fun scheduleQrText(raw: String?, format: String?): String? {
    if (format != null && format != "QR_CODE") return null
    if (raw == null || raw.length > 4096 || '\u0000' in raw) return null
    val text = raw.trim { it.isWhitespace() || it == '\uFEFF' }
    if (text.isEmpty() || text.startsWith("//") ||
        Regex("^[A-Za-z][A-Za-z0-9+.-]*:").containsMatchIn(text) &&
        !text.startsWith("BEGIN:VCALENDAR") && !text.startsWith("BEGIN:VEVENT")) return null
    return text
}

internal fun parseScheduleQr(text: String, tableId: Long) =
    ScheduleParser.parse(text, tableId).mapCatching { parsed ->
        require(parsed.courses.isNotEmpty())
        parsed
    }
