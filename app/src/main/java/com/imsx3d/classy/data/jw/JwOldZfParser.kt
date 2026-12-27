// Classy adaptation of WakeUp / dIT8Zv/WakeupSchedule_BUPT (Apache-2.0), Copyright YZune(杨增). See PARSERS_NOTICE.json.
package com.imsx3d.classy.data.jw

class JwOldZfParser(source: String, internal val type: Int = 0) : JwParser(source) {

    override fun generateCourseList(): List<JwCourse> {
        val doc = org.jsoup.Jsoup.parse(source)
        val table1 = doc.getElementById("Table1")
            ?: doc.select("table.blacktab").firstOrNull()
            ?: pickTableByMonday(doc)
            ?: return emptyList()
        val trs = table1.getElementsByTag("tr")
        val importBeanList = ArrayList<ImportBean>()
        var node = -1
        for (tr in trs) {
            val tds = tr.getElementsByTag("td")
            var countFlag = false
            var countDay = 0
            for (td in tds) {
                val courseSource = td.text().trim()
                if (courseSource.length <= 1) {
                    if (countFlag) {
                        countDay++
                    }
                    continue
                }
                if (OTHER_HEADER.contains(courseSource)) {
                    continue
                }
                val result = parseHeaderNodeString(courseSource)
                if (result != -1) {
                    node = result
                    countFlag = true
                    continue
                }
                countDay++
                when (type) {
                    0 -> importBeanList.addAll(parseImportBean(countDay, td.html(), node))
                    else -> importBeanList.addAll(parseImportBean1(countDay, courseSource, node))
                }
            }
        }
        return importList2CourseList(importBeanList, source)
    }

    private fun parseImportBean(cDay: Int, html: String, node: Int): List<ImportBean> {
        val courses = ArrayList<ImportBean>()
        var isAbnormal = false
        // jsoup 序列化时可能在连续的换行标签间插入缩进。只合并间隔空白，保留双、三换行的不同含义。
        val inner = html.substringBeforeLast("</td>").replace(BREAK_GAP, "<br>")
        val courseSplits = if (inner.contains("<br><br><br>")) {
            isAbnormal = true
            inner.split("<br><br><br>")
        } else {
            inner.split("<br><br>")
        }
        for (courseStr in courseSplits) {
            val split = courseStr.substringAfter("\">").substringBeforeLast("</a>").split("<br>")
                .map { stripAnchorTag(it.trim()) }
            if (split.isEmpty() || split.size < 3) continue
            val temp: ImportBean = if (split[1] in COURSE_PROPERTY) {
                if (split.size == 4) {
                    ImportBean(startNode = node, name = split[0],
                        timeInfo = split[2],
                        room = split[3], teacher = "", cDay = cDay)
                } else {
                    ImportBean(startNode = node, name = split[0],
                        timeInfo = split[2],
                        room = split[4], teacher = split[3], cDay = cDay)
                }
            } else {
                if (split.size == 3) {
                    if (!isAbnormal) {
                        ImportBean(startNode = node, name = split[0],
                            timeInfo = split[1],
                            room = split[2], teacher = "", cDay = cDay)
                    } else {
                        ImportBean(startNode = node, name = split[0],
                            timeInfo = split[1],
                            room = "", teacher = split[2], cDay = cDay)
                    }
                } else {
                    ImportBean(startNode = node, name = split[0],
                        timeInfo = split[1],
                        room = split[3], teacher = split[2], cDay = cDay)
                }
            }
            courses.add(temp)
        }
        return courses
    }

    private fun parseImportBean1(cDay: Int, source: String, node: Int): List<ImportBean> {
        val courses = ArrayList<ImportBean>()
        val split = source.split(" ".toRegex()).dropLastWhile { it.isEmpty() }
        var preIndex = -1
        var hasTypeFlag = false
        for (i in split.indices) {
            if (split[i].contains('{') && split[i].contains('}')) {
                if (preIndex != -1) {
                    if (preIndex < 1) {
                        preIndex = i
                        continue
                    }
                    if (split[preIndex - 1] in COURSE_PROPERTY) {
                        hasTypeFlag = true
                    }
                    val temp = ImportBean(startNode = node,
                        name = if (hasTypeFlag && preIndex >= 2) split[preIndex - 2] else split[preIndex - 1],
                        timeInfo = split[preIndex],
                        room = "", teacher = "", cDay = cDay)
                    if ((i - preIndex - 2) == 1) {
                        if (preIndex + 1 < split.size) temp.teacher = split[preIndex + 1]
                    } else {
                        if (preIndex + 1 < split.size) temp.teacher = split[preIndex + 1]
                        if (preIndex + 2 < split.size) temp.room = split[preIndex + 2]
                    }
                    courses.add(temp)
                    hasTypeFlag = false
                    preIndex = i
                } else {
                    preIndex = i
                }
            }
            if (i == split.size - 1) {
                if (preIndex < 1) continue
                if (split[preIndex - 1] in COURSE_PROPERTY) {
                    hasTypeFlag = true
                }
                val temp = ImportBean(startNode = node,
                    name = if (hasTypeFlag && preIndex >= 2) split[preIndex - 2] else split[preIndex - 1],
                    timeInfo = split[preIndex],
                    room = "", teacher = "", cDay = cDay)
                if ((i - preIndex) == 1) {
                    if (preIndex + 1 < split.size) temp.teacher = split[preIndex + 1]
                } else {
                    if (preIndex + 1 < split.size) temp.teacher = split[preIndex + 1]
                    if (preIndex + 2 < split.size) temp.room = split[preIndex + 2]
                }
                courses.add(temp)
                hasTypeFlag = false
            }
        }
        return courses
    }

    private fun importList2CourseList(importList: ArrayList<ImportBean>, source: String): List<JwCourse> {
        val result = arrayListOf<JwCourse>()
        for (i in importList) {
            val time = parseTime(i, i.timeInfo, source)
            val day = if (i.timeInfo.length >= 2 && getWeekFromChinese(i.timeInfo.substring(0, 2)) > 0) {
                time[0]
            } else {
                i.cDay
            }
            result.add(
                JwCourse(
                    name = i.name, day = day, room = i.room ?: "",
                    teacher = i.teacher ?: "", startNode = i.startNode,
                    endNode = i.startNode + time[1] - 1,
                    type = time[4],
                    startWeek = time[2],
                    endWeek = time[3]
                )
            )
        }
        return result
    }

    private fun parseTime(bean: ImportBean, time: String, source: String): IntArray {
        val result = IntArray(5)
        if (time.startsWith("周")) {
            val idx = getWeekFromChinese(time.substring(0, 2))
            if (idx > 0) result[0] = idx
        }
        if (result[0] == 0) {
            var startIndex = source.indexOf(">第${bean.startNode}节</td>")
            if (startIndex == -1) {
                startIndex = source.indexOf(">第${getNodeStr(bean.startNode)}节</td>")
            }
            var endIndex = 0
            if (startIndex != -1) {
                endIndex = source.indexOf(bean.name, startIndex)
            }
            if (startIndex != -1 && endIndex != -1) {
                result[0] = countStr(source.substring(startIndex, endIndex), "Center")
            }
        }

        var step = 0
        when {
            time.contains("节/") -> {
                val numLocate = time.indexOf("节/")
                step = time.substring(numLocate - 1, numLocate).toIntOrNull() ?: 0
            }
            time.contains(",") -> {
                var locate = 0
                step = 1
                while (time.indexOf(",", locate) != -1 && locate < time.length) {
                    step += 1
                    locate = time.indexOf(",", locate) + 1
                }
            }
            time.contains("第${bean.startNode}节") -> {
                step = 1
            }
        }
        if (step == 0) {
            val matchResult = NODE_PATTERN.find(time)
            if (matchResult != null) {
                val nodeInfo = matchResult.value
                val nodes = nodeInfo.substring(1, nodeInfo.length - 1).split("-".toRegex()).dropLastWhile { it.isEmpty() }
                if (nodes.isNotEmpty()) {
                    bean.startNode = nodes[0].toIntOrNull() ?: bean.startNode
                }
                if (nodes.size > 1) {
                    val s = nodes[0].toIntOrNull() ?: bean.startNode
                    val e = nodes[1].toIntOrNull() ?: s
                    step = e - s + 1
                }
            }
        }
        if (step == 0) step = 1
        result[1] = step

        var startWeek = 1
        var endWeek = 20
        val weekResult = WEEK_PATTERN.find(time)
        if (weekResult != null) {
            val weekInfo = weekResult.value
            val weeks = weekInfo.substring(2, weekInfo.length - 1).split("-".toRegex()).dropLastWhile { it.isEmpty() }
            if (weeks.isNotEmpty()) {
                weeks[0].toIntOrNull()?.let {
                    startWeek = it
                    result[2] = it
                }
            }
            if (weeks.size > 1) {
                weeks[1].toIntOrNull()?.let {
                    endWeek = it
                    result[3] = it
                }
            }
        } else {
            result[2] = startWeek
            result[3] = endWeek
        }

        if (time.contains("单周")) {
            result[4] = 1
        } else if (time.contains("双周")) {
            result[4] = 2
        }

        return result
    }

    private data class ImportBean(
        var name: String,
        var timeInfo: String,
        var teacher: String?,
        var room: String?,
        var startNode: Int,
        val cDay: Int
    )

    companion object {
        private val BREAK_GAP = Regex("""<br>\s+(?=<br>)""")
        private val NODE_PATTERN = Regex("""\(\d{1,2}[-]*\d*节""")
        private val WEEK_PATTERN = Regex("""\{第\d{1,2}[-]*\d*周""")
        private val HEADER_NODE_PATTERN = Regex("""第.*节""")

        private val OTHER_HEADER = arrayOf(
            "时间", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日",
            "早晨", "上午", "下午", "晚上", "中午"
        )

        private val COURSE_PROPERTY = arrayOf(
            "任选", "限选", "实践选修", "必修课", "选修课", "必修", "选修", "专基", "专选",
            "公必", "公选", "义修", "选", "必", "主干", "专限", "公基", "值班", "通选",
            "思政必", "思政选", "自基必", "自基选", "语技必",
            "语技选", "体育必", "体育选", "专业基础课", "双创必", "双创选",
            "新生必", "新生选", "学科必修", "学科选修",
            "通识必修", "通识选修", "公共基础", "第二课堂",
            "学科实践", "专业实践", "专业必修", "辅修", "专业选修",
            "外语", "方向", "专业必修课", "全选"
        )

        private val CHINESE_WEEK_LIST = arrayOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")

        private val WEEK_ALIAS = mapOf("周天" to 7)

        private fun getWeekFromChinese(chineseWeek: String): Int {
            val idx = CHINESE_WEEK_LIST.indexOf(chineseWeek)
            if (idx > 0) return idx
            return WEEK_ALIAS[chineseWeek] ?: 0
        }

        private val CN_NUM = mapOf(
            "一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5, "六" to 6, "日" to 7,
            "七" to 7, "八" to 8, "九" to 9, "十" to 10, "十一" to 11, "十二" to 12,
            "十三" to 13, "十四" to 14, "十五" to 15, "十六" to 16, "十七" to 17,
            "十八" to 18, "十九" to 19, "二十" to 20
        )

        private fun parseHeaderNodeString(str: String): Int {
            if (!HEADER_NODE_PATTERN.matches(str)) return -1
            val raw = str.substring(1, str.length - 1)
            val firstSeg = raw.split('-', '—', '~', ',')
                .firstOrNull()
                ?.trim()
                ?.removePrefix("第")
                ?.removeSuffix("节")
                .orEmpty()
            if (firstSeg.isEmpty()) return -1
            return firstSeg.toIntOrNull() ?: CN_NUM[firstSeg] ?: -1
        }

        private fun pickTableByMonday(doc: org.jsoup.nodes.Document): org.jsoup.nodes.Element? {
            return doc.select("table").firstOrNull { it.text().contains("星期一") }
        }

        private fun getNodeStr(node: Int): String = when (node) {
            1 -> "一"; 2 -> "二"; 3 -> "三"; 4 -> "四"; 5 -> "五"; 6 -> "六"; 7 -> "七"
            8 -> "八"; 9 -> "九"; 10 -> "十"; 11 -> "十一"; 12 -> "十二"; 13 -> "十三"
            14 -> "十四"; 15 -> "十五"; 16 -> "十六"
            else -> ""
        }

        private fun countStr(str1: String, str2: String): Int {
            var times = 0
            var startIndex = 0
            var findIndex = str1.indexOf(str2, startIndex)
            while (findIndex != -1 && findIndex != str1.length - 1) {
                times += 1
                startIndex = findIndex + 1
                findIndex = str1.indexOf(str2, startIndex)
            }
            if (findIndex == str1.length - 1) {
                times += 1
            }
            return times
        }

        private fun stripAnchorTag(s: String): String {
            var t = s
            if (t.startsWith("<a")) {
                val gt = t.indexOf('>')
                t = if (gt >= 0) t.substring(gt + 1) else t.substring(2)
            }
            return t
        }
    }

    override fun confidence(): Int = try {
        val doc = org.jsoup.Jsoup.parse(source)
        val table1 = doc.getElementById("Table1")
        val blacktab = doc.select("table.blacktab").firstOrNull()
        val hasWeek = WEEK_PATTERN.containsMatchIn(source)
        when {
            (table1 != null || blacktab != null) && hasWeek -> 100
            blacktab != null -> 90
            table1 != null -> 70
            else -> 0
        }
    } catch (e: Exception) { 0 }

    override fun matchedFeatures(): List<String> = try {
        val doc = org.jsoup.Jsoup.parse(source)
        buildList {
            if (doc.getElementById("Table1") != null) add("id=Table1")
            if (doc.select("table.blacktab").firstOrNull() != null) add("class=blacktab")
            if (source.contains("<a")) add("<a>课程链接")
            if (WEEK_PATTERN.containsMatchIn(source)) add("{第N-M周}")
        }
    } catch (e: Exception) { emptyList() }
}
