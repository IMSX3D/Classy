package com.imsx3d.classy.util

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter


data class HolidayEntry(val date: LocalDate, val name: String, val type: String)

object HolidayManager {
    const val TYPE_PUBLIC_HOLIDAY = "public_holiday"
    const val TYPE_TRANSFER_WORKDAY = "transfer_workday"

    private const val BASE_URL = "https://unpkg.com/holiday-calendar/data/CN/"
    private const val PREFS_NAME = "sleepy_prefs"
    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 5000
    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private val entriesCache = java.util.concurrent.ConcurrentHashMap<Int, List<HolidayEntry>>()
    private val yearFetchFailed = java.util.concurrent.ConcurrentHashMap<Int, Boolean>()
    private val _revision = MutableStateFlow(0L)
    val revision = _revision.asStateFlow()

    fun cachedYearEntries(ctx: Context, year: Int): List<HolidayEntry> =
        entriesCache[year] ?: diskCache(ctx, year)?.also { entriesCache[year] = it }.orEmpty()

    private const val CACHE_KEY_PREFIX = "holiday_entries_"
    private const val CACHE_LOADED_SUFFIX = "_loaded"
    private fun cacheKey(year: Int) = CACHE_KEY_PREFIX + year
    private fun loadedKey(year: Int) = cacheKey(year) + CACHE_LOADED_SUFFIX

    private fun diskCache(ctx: Context, year: Int): List<HolidayEntry>? {
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(loadedKey(year), false)) return null
        val json = prefs.getString(cacheKey(year), null) ?: return null
        return try {
            val dates = org.json.JSONArray(json)
            val wrapped = org.json.JSONObject().put("dates", dates)
            parseEntries(wrapped.toString())
        } catch (_: Exception) {
            null
        }
    }
    private fun writeDiskCache(ctx: Context, year: Int, entries: List<HolidayEntry>) {
        val arr = org.json.JSONArray()
        entries.forEach { e ->
            arr.put(org.json.JSONObject().put("date", e.date.toString()).put("name", e.name).put("type", e.type))
        }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(cacheKey(year), arr.toString())
            .putBoolean(loadedKey(year), true)
            .apply()
    }

    fun isWeekend(date: LocalDate): Boolean {
        return date.dayOfWeek.value == 6 || date.dayOfWeek.value == 7
    }

    suspend fun shouldGrey(ctx: Context, date: LocalDate, tableId: Long? = null): Boolean {
        val ranges = AppPrefs.getHolidayRanges(ctx)
        val networkEntries = getYearEntries(ctx, date.year)
        val merged = HolidayRangeOps.mergeSegments(networkEntries, ranges)
        val (holidays, workdays) = HolidayRangeOps.toSets(merged.active)
        val hasTransfer = tableId != null &&
            AppPrefs.getHolidayTransfers(ctx, tableId).any { it.targetDate == date }
        return decideGrey(
            date = date,
            holidays = holidays,
            workdays = workdays,
            greyHoliday = AppPrefs.isHolidayGreyHoliday(ctx),
            greyWeekend = AppPrefs.isHolidayGreyWeekend(ctx),
            ignoreWorkday = AppPrefs.isHolidayIgnoreWorkday(ctx),
            dateHasTransfer = hasTransfer
        )
    }

    suspend fun dayMarker(ctx: Context, date: LocalDate): String? {
        val ranges = AppPrefs.getHolidayRanges(ctx)
        val merged = HolidayRangeOps.mergeSegments(getYearEntries(ctx, date.year), ranges)
        val (holidays, workdays) = HolidayRangeOps.toSets(merged.active)
        return when {
            date in workdays -> "补"
            date in holidays -> "休"
            else -> null
        }
    }

    suspend fun dayHolidayName(ctx: Context, date: LocalDate): String? {
        val entries = runCatching { getYearEntries(ctx, date.year) }.getOrNull() ?: return null
        return entries.firstOrNull { it.date == date && it.type == TYPE_PUBLIC_HOLIDAY }
            ?.name?.trim()?.takeIf { it.isNotEmpty() }
    }

    suspend fun getYearEntries(ctx: Context, year: Int): List<HolidayEntry> {
        entriesCache[year]?.let { return it }
        diskCache(ctx, year)?.let {
            entriesCache[year] = it
            return it
        }
        val entries = fetchEntries(year)
        if (entries.isNotEmpty() || !isYearFetchFailed(year)) {
            entriesCache[year] = entries
            writeDiskCache(ctx, year, entries)
            _revision.update { it + 1 }
        }
        return entries
    }

    fun isYearFetchFailed(year: Int): Boolean = yearFetchFailed[year] == true

    suspend fun refreshYearEntries(ctx: Context, year: Int): List<HolidayEntry> {
        entriesCache.remove(year)
        yearFetchFailed.remove(year)
        return getYearEntries(ctx, year)
    }

    private suspend fun fetchEntries(year: Int): List<HolidayEntry> = withContext(Dispatchers.IO) {
        val url = "$BASE_URL$year.json"
        val conn = try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = CONNECT_TIMEOUT_MS
            c.readTimeout = READ_TIMEOUT_MS
            c.setRequestProperty("User-Agent", "Sleepy/holiday")
            c
        } catch (_: Exception) {
            yearFetchFailed[year] = true
            return@withContext emptyList()
        }
        try {
            if (conn.responseCode !in 200..299) {
                yearFetchFailed[year] = true
                return@withContext emptyList()
            }
            val json = conn.inputStream.bufferedReader().use { it.readText() }
            val entries = parseEntries(json)
            if (entries.isEmpty() && !json.contains("\"dates\"")) {
                yearFetchFailed[year] = true
            }
            entries
        } catch (_: Exception) {
            yearFetchFailed[year] = true
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    fun parseEntries(json: String): List<HolidayEntry> {
        return try {
            val root = JSONObject(json)
            val dates = root.optJSONArray("dates") ?: return emptyList()
            val entries = mutableListOf<HolidayEntry>()
            for (i in 0 until dates.length()) {
                val entry = dates.getJSONObject(i)
                val date = parseDate(entry.optString("date", "")) ?: continue
                entries.add(
                    HolidayEntry(
                        date = date,
                        name = entry.optString("name", ""),
                        type = entry.optString("type", "")
                    )
                )
            }
            entries.sortedBy { it.date }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseDate(dateStr: String): LocalDate? = try {
        LocalDate.parse(dateStr, dateFormat)
    } catch (_: Exception) {
        null
    }

    suspend fun preload(ctx: Context) {
        val year = LocalDate.now().year
        getYearEntries(ctx, year); getYearEntries(ctx, year + 1)
    }

    fun decideGrey(
        date: LocalDate,
        holidays: Set<LocalDate>,
        workdays: Set<LocalDate>,
        greyHoliday: Boolean,
        greyWeekend: Boolean,
        ignoreWorkday: Boolean,
        dateHasTransfer: Boolean = false
    ): Boolean {
        if (dateHasTransfer || date in workdays) return false
        return greyHoliday && date in holidays
    }
}
