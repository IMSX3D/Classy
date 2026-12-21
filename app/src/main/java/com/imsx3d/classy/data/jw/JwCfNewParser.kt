package com.imsx3d.classy.data.jw

import org.json.JSONArray
import org.json.JSONObject

class JwCfNewParser(source: String) : JwParser(source) {

    private data class Period(val node: Int, val start: String, val end: String)

    private data class Acc(
        val name: String,
        val room: String,
        val teacher: String,
        val day: Int,
        val startNode: Int,
        val endNode: Int,
        val weeks: MutableList<Int>,
    )

    override fun generateCourseList(): List<JwCourse> {
        val root = try { JSONObject(source) } catch (e: Exception) { return emptyList() }
        val weeksArr = root.optJSONArray("weeks") ?: return emptyList()
        val periods = parsePeriods(root.optJSONArray("periods"))

        val flatRows = arrayListOf<Pair<JSONObject, Int>>()
        val startByTime = HashMap<String, Int>()
        val endByTime = HashMap<String, Int>()
        for (w in 0 until weeksArr.length()) {
            val week = weeksArr.optJSONObject(w) ?: continue
            val weekNo = week.optInt("week", 0)
            val rows = week.optJSONArray("rows") ?: continue
            for (i in 0 until rows.length()) {
                val o = rows.optJSONObject(i) ?: continue
                flatRows += o to weekNo
                val ps = o.optString("ps", "").trim().toIntOrNull()
                val qssj = normTime(o.optString("qssj", ""))
                if (ps != null && qssj.isNotBlank()) startByTime.putIfAbsent(qssj, ps)
                val pe = o.optString("pe", "").trim().toIntOrNull()
                val jssj = normTime(o.optString("jssj", ""))
                if (pe != null && jssj.isNotBlank()) endByTime.putIfAbsent(jssj, pe)
            }
        }

        val acc = LinkedHashMap<String, Acc>()
        for ((o, weekNo) in flatRows) {
            val name = o.optString("kcmc", "").trim()
            if (name.isBlank()) continue
            val teacher = o.optString("teaxms", "").trim()
            val room = o.optString("jxcdmc", "").trim()
                .ifBlank { if (o.optString("bapjxcd", "") == "1") "不用场地" else "" }
            val day = o.optString("xq", "").trim().toIntOrNull() ?: continue
            val qssjN = normTime(o.optString("qssj", ""))
            val jssjN = normTime(o.optString("jssj", ""))
            val startNode = o.optString("ps", "").trim().toIntOrNull()
                ?: periods.firstOrNull { it.start == qssjN }?.node
                ?: startByTime[qssjN]
                ?: continue
            val endNode = (o.optString("pe", "").trim().toIntOrNull()
                ?: periods.firstOrNull { it.end == jssjN }?.node
                ?: endByTime[jssjN]
                ?: startNode).coerceAtLeast(startNode)
            val zcList = parseWeekList(o.optString("zc", ""))
            val addWeeks = when {
                zcList.size > 1 -> zcList
                zcList.size == 1 -> listOf(zcList[0])
                weekNo >= 1 -> listOf(weekNo)
                else -> emptyList()
            }
            if (addWeeks.isEmpty()) continue
            val key = listOf(
                o.optString("kcbh", ""), name, teacher, room,
                day.toString(), startNode.toString(), endNode.toString(),
                o.optString("jxbmc", ""),
            ).joinToString("|")
            val a = acc.getOrPut(key) {
                Acc(name, room, teacher, day, startNode, endNode, mutableListOf())
            }
            a.weeks.addAll(addWeeks)
        }

        val result = arrayListOf<JwCourse>()
        for (a in acc.values) {
            for (wb in JwChengFangParser.weekIntList2WeekBeanList(a.weeks.distinct().sorted())) {
                result += JwCourse(
                    name = a.name,
                    room = a.room,
                    teacher = a.teacher,
                    day = a.day.coerceIn(1, 7),
                    startNode = a.startNode.coerceAtLeast(1),
                    endNode = a.endNode.coerceAtLeast(a.startNode),
                    startWeek = wb.first.coerceAtLeast(1),
                    endWeek = wb.second.coerceAtLeast(wb.first),
                    type = wb.third,
                )
            }
        }
        return result
    }

    private fun parsePeriods(arr: JSONArray?): List<Period> {
        if (arr == null) return emptyList()
        val list = arrayListOf<Period>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val node = o.optInt("node", 0)
            if (node < 1) continue
            list += Period(node, normTime(o.optString("start", "")), normTime(o.optString("end", "")))
        }
        return list
    }

    private fun normTime(t: String): String {
        val parts = t.trim().split(':')
        if (parts.size < 2) return t.trim()
        val h = parts[0].trim().toIntOrNull() ?: return t.trim()
        val m = parts[1].trim()
        return "%02d:%s".format(h, if (m.length == 1) "0$m" else m.substring(0, 2))
    }

    companion object {
        internal fun parseWeekList(zcs: String): List<Int> {
            val rangeRe = Regex("""^(\d+)\s*[-~—]\s*(\d+)$""")
            return zcs.split(',').flatMap { tok ->
                val t = tok.trim()
                val r = rangeRe.find(t)
                if (r != null) {
                    val a = r.groupValues[1].toIntOrNull() ?: return@flatMap emptyList<Int>()
                    val b = r.groupValues[2].toIntOrNull() ?: return@flatMap emptyList<Int>()
                    if (a <= b) (a..b).toList() else emptyList()
                } else {
                    listOfNotNull(t.toIntOrNull())
                }
            }.filter { it >= 1 }
        }
    }

    override fun confidence(): Int {
        if (!source.contains("sleepyCfNtss")) return 0
        val hasFields = source.contains("kcmc") && source.contains("\"zc\"")
        return if (hasFields) 100 else 70
    }

    override fun matchedFeatures(): List<String> {
        if (!source.contains("sleepyCfNtss")) return emptyList()
        return buildList {
            add("sleepyCfNtss")
            if (source.contains("weeks")) add("weeks")
            if (source.contains("kcmc")) add("字段=kcmc")
            if (source.contains("teaxms")) add("字段=teaxms")
            if (source.contains("jxcdmc")) add("字段=jxcdmc")
            if (source.contains("\"ps\"") && source.contains("\"pe\"")) add("字段=ps/pe")
        }
    }
}
