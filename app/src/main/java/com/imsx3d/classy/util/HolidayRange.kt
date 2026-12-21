package com.imsx3d.classy.util

import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class HolidayRange(
    val id: String,
    val name: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val type: String,
    val sourceKey: String?
)

data class HolidayTransferEntry(
    val sourceDate: LocalDate,
    val targetDate: LocalDate,
    val segmentId: String
)

object HolidayRangeOps {
    const val REMOVED = "removed"

    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val random = SecureRandom()

    fun newId(): String {
        val bytes = ByteArray(4)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun aggregateSegments(entries: List<HolidayEntry>): List<HolidayRange> {
        val sorted = entries.sortedBy { it.date }
        val result = mutableListOf<HolidayRange>()
        for (e in sorted) {
            val last = result.lastOrNull()
            if (last != null && last.name == e.name && last.type == e.type && last.endDate.plusDays(1) == e.date) {
                result[result.lastIndex] = last.copy(endDate = e.date)
            } else {
                result.add(HolidayRange(newId(), e.name, e.date, e.date, e.type, null))
            }
        }
        return result
    }

    data class MergeResult(val active: List<HolidayRange>, val removed: List<HolidayRange>)

    private fun sourceKeyOf(type: String, date: LocalDate) =
        "${if (type == HolidayManager.TYPE_TRANSFER_WORKDAY) "workday" else "holiday"}:$date"

    fun mergeSegments(network: List<HolidayEntry>, overrides: List<HolidayRange>): MergeResult {
        val active = aggregateSegments(network).toMutableList()
        val removed = mutableListOf<HolidayRange>()
        val networkKeys = active.map { sourceKeyOf(it.type, it.startDate) }.toSet()

        for (ov in overrides) {
            val sk = ov.sourceKey
            if (sk != null) {
                active.removeAll {
                    (it.sourceKey == null && sourceKeyOf(it.type, it.startDate) == sk) ||
                        (it.sourceKey == sk && it.id != ov.id)
                }
            }
            if (ov.type == REMOVED) {
                if (sk != null && sk in networkKeys) removed.add(ov)
            } else {
                active.add(ov)
            }
        }
        return MergeResult(active = active.sortedBy { it.startDate }, removed = removed)
    }

    fun toSets(active: List<HolidayRange>): Pair<Set<LocalDate>, Set<LocalDate>> {
        val holidays = mutableSetOf<LocalDate>()
        val workdays = mutableSetOf<LocalDate>()
        for (seg in active) {
            var d = seg.startDate
            while (!d.isAfter(seg.endDate)) {
                if (seg.type == HolidayManager.TYPE_TRANSFER_WORKDAY) workdays.add(d) else holidays.add(d)
                d = d.plusDays(1)
            }
        }
        return holidays to workdays
    }

    fun encodeOverrides(overrides: List<HolidayRange>): String {
        val arr = JSONArray()
        for (ov in overrides) {
            arr.put(
                JSONObject()
                    .put("id", ov.id)
                    .put("name", ov.name)
                    .put("start", dateFormat.format(ov.startDate))
                    .put("end", dateFormat.format(ov.endDate))
                    .put("type", ov.type)
                    .put("sourceKey", ov.sourceKey ?: JSONObject.NULL)
            )
        }
        return arr.toString()
    }


    object HolidayTransferOps {

        fun transferFor(date: LocalDate, transfers: List<HolidayTransferEntry>): HolidayTransferEntry? =
            transfers.lastOrNull { it.sourceDate == date }

        fun sourceDateFor(date: LocalDate, transfers: List<HolidayTransferEntry>): LocalDate? {
            transfers.lastOrNull { it.targetDate == date }?.let { return it.sourceDate }
            if (transfers.any { it.sourceDate == date && it.targetDate != date }) return null
            return date
        }

        fun effectiveDayOfWeek(date: LocalDate, transfers: List<HolidayTransferEntry>): Int =
            sourceDateFor(date, transfers)?.dayOfWeek?.value ?: 0

        fun withTargetExclusivity(
            existing: List<HolidayTransferEntry>,
            newEntry: HolidayTransferEntry
        ): List<HolidayTransferEntry> =
            (existing.filterNot {
                it.targetDate == newEntry.targetDate || it.sourceDate == newEntry.sourceDate
            } + newEntry).sortedBy { it.sourceDate }

        fun isOrphanFor(entry: HolidayTransferEntry, yearHolidayDates: Set<LocalDate>): Boolean =
            entry.sourceDate !in yearHolidayDates

        fun encodeTransfers(transfers: List<HolidayTransferEntry>): String {
            val arr = JSONArray()
            for (t in transfers) {
                arr.put(
                    JSONObject()
                        .put("sourceDate", dateFormat.format(t.sourceDate))
                        .put("targetDate", dateFormat.format(t.targetDate))
                        .put("segmentId", t.segmentId)
                )
            }
            return arr.toString()
        }

        fun decodeTransfers(json: String): List<HolidayTransferEntry> {
            val arr = try { JSONArray(json) } catch (_: Exception) { return emptyList() }
            val bySource = linkedMapOf<LocalDate, HolidayTransferEntry>()
            for (i in 0 until arr.length()) {
                val obj = try { arr.getJSONObject(i) } catch (_: Exception) { continue }
                val src = try { LocalDate.parse(obj.optString("sourceDate", ""), dateFormat) } catch (_: Exception) { continue }
                val dst = try { LocalDate.parse(obj.optString("targetDate", ""), dateFormat) } catch (_: Exception) { continue }
                val seg = obj.optString("segmentId", "")
                bySource[src] = HolidayTransferEntry(src, dst, seg)
            }
            return bySource.values.sortedBy { it.sourceDate }
        }
    }

    fun decodeOverrides(json: String): List<HolidayRange> {
        val result = mutableListOf<HolidayRange>()
        val arr = try { JSONArray(json) } catch (_: Exception) { return emptyList() }
        for (i in 0 until arr.length()) {
            val obj = try { arr.getJSONObject(i) } catch (_: Exception) { continue }
            val id = obj.optString("id", "")
            val name = obj.optString("name", "")
            val start = try { LocalDate.parse(obj.optString("start", ""), dateFormat) } catch (_: Exception) { continue }
            val end = try { LocalDate.parse(obj.optString("end", ""), dateFormat) } catch (_: Exception) { continue }
            val type = obj.optString("type", "")
            if (id.isBlank()) continue
            if (type != HolidayManager.TYPE_PUBLIC_HOLIDAY &&
                type != HolidayManager.TYPE_TRANSFER_WORKDAY && type != REMOVED) continue
            if (end.isBefore(start)) continue
            val sk = if (obj.isNull("sourceKey")) null else obj.optString("sourceKey", "").ifBlank { null }
            result.add(HolidayRange(id, name, start, end, type, sk))
        }
        return result
    }
}
