package com.imsx3d.classy.widget

internal object TodayDateNavCore {

    const val PREFS_NAME: String = "widget_today_nav"

    const val KEY_SEL_PREFIX: String = "today_nav_sel_"

    const val KEY_ANCHOR_PREFIX: String = "today_nav_anchor_"

    const val MAX_ABS_OFFSET_DAYS: Long = 92L

    data class Entry(val selectedEpochDay: Long, val anchorEpochDay: Long)

    fun keySel(widgetId: Int): String = "$KEY_SEL_PREFIX$widgetId"
    fun keyAnchor(widgetId: Int): String = "$KEY_ANCHOR_PREFIX$widgetId"

    fun parseAll(raw: Map<String, Any?>): Map<Int, Entry> {
        val tmp = HashMap<Int, Long>(8)
        val anchorTmp = HashMap<Int, Long>(8)
        for ((k, v) in raw) {
            if (v !is Long) continue
            when {
                k.startsWith(KEY_SEL_PREFIX) -> {
                    val id = k.removePrefix(KEY_SEL_PREFIX).toIntOrNull() ?: continue
                    tmp[id] = v
                }
                k.startsWith(KEY_ANCHOR_PREFIX) -> {
                    val id = k.removePrefix(KEY_ANCHOR_PREFIX).toIntOrNull() ?: continue
                    anchorTmp[id] = v
                }
            }
        }
        val out = HashMap<Int, Entry>(minOf(tmp.size, anchorTmp.size))
        for ((id, sel) in tmp) {
            val anchor = anchorTmp[id] ?: continue
            out[id] = Entry(sel, anchor)
        }
        return out
    }

    fun resolveTargetEpochDay(entry: Entry?, todayEpochDay: Long): Long =
        if (entry != null && entry.anchorEpochDay == todayEpochDay) entry.selectedEpochDay else todayEpochDay

    fun shift(entry: Entry?, todayEpochDay: Long, deltaDays: Long): Entry {
        val base = resolveTargetEpochDay(entry, todayEpochDay)
        val target = (base - todayEpochDay + deltaDays).coerceIn(-MAX_ABS_OFFSET_DAYS, MAX_ABS_OFFSET_DAYS)
        return Entry(selectedEpochDay = todayEpochDay + target, anchorEpochDay = todayEpochDay)
    }

    fun write(raw: MutableMap<String, Long>, widgetId: Int, entry: Entry) {
        raw[keySel(widgetId)] = entry.selectedEpochDay
        raw[keyAnchor(widgetId)] = entry.anchorEpochDay
    }

    fun read(raw: Map<String, Long>, widgetId: Int): Entry? {
        val sel = raw[keySel(widgetId)] ?: return null
        val anchor = raw[keyAnchor(widgetId)] ?: return null
        return Entry(sel, anchor)
    }

    fun delete(raw: MutableMap<String, Long>, widgetId: Int) {
        raw.remove(keySel(widgetId))
        raw.remove(keyAnchor(widgetId))
    }
}
