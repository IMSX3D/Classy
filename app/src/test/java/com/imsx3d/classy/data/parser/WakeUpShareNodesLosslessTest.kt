package com.imsx3d.classy.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 合成夹具覆盖 WakeUp 分享文本及 CSV、HTML 的节次上界。
 * 分享课表中的两项课程从第 11 节开始，占 3 节。
 * 导入器需要按照课程结束节次报告每天至少 13 节。
 * 缺少时间行的格式仍应保留课程节次。
 */
class WakeUpShareNodesLosslessTest {

    /** 八条合成课程，保留分享格式的 URL 编码。 */
    private fun shareText() = """
【来自Sleepy】
合成课表分享：

{
    "name": "样例课表",
    "startDate": "2026-08-31",
    "courseDetailJson": "%5B%0A++++%7B%0A++++++++%22name%22%3A+%22%E6%BC%94%E7%A4%BA%E5%AE%9E%E9%AA%8C+A-%E6%A0%B7%E6%9D%BF%E6%A5%BC+A%22%2C%0A++++++++%22teacher%22%3A+%22%E7%A4%BA%E4%BE%8B%E6%95%99%E5%B8%88+A%22%2C%0A++++++++%22position%22%3A+%22%E6%A0%B7%E6%9D%BF%E6%A5%BC+A%22%2C%0A++++++++%22day%22%3A+4%2C%0A++++++++%22startNode%22%3A+11%2C%0A++++++++%22step%22%3A+3%2C%0A++++++++%22startWeek%22%3A+6%2C%0A++++++++%22endWeek%22%3A+6%2C%0A++++++++%22type%22%3A+0%2C%0A++++++++%22color%22%3A+%22%23FF6750A4%22%0A++++%7D%2C%0A++++%7B%0A++++++++%22name%22%3A+%22%E6%BC%94%E7%A4%BA%E5%AE%9E%E9%AA%8C+B-%E6%A0%B7%E6%9D%BF%E6%A5%BC+B%22%2C%0A++++++++%22teacher%22%3A+%22%E7%A4%BA%E4%BE%8B%E6%95%99%E5%B8%88+B%22%2C%0A++++++++%22position%22%3A+%22%E6%A0%B7%E6%9D%BF%E6%A5%BC+B%22%2C%0A++++++++%22day%22%3A+4%2C%0A++++++++%22startNode%22%3A+11%2C%0A++++++++%22step%22%3A+3%2C%0A++++++++%22startWeek%22%3A+7%2C%0A++++++++%22endWeek%22%3A+7%2C%0A++++++++%22type%22%3A+0%2C%0A++++++++%22color%22%3A+%22%23FF6750A4%22%0A++++%7D%2C%0A++++%7B%0A++++++++%22name%22%3A+%22%E6%BC%94%E7%A4%BA%E5%AE%9E%E9%AA%8C+C-%E6%A0%B7%E6%9D%BF%E6%A5%BC+C%22%2C%0A++++++++%22teacher%22%3A+%22%E7%A4%BA%E4%BE%8B%E6%95%99%E5%B8%88+C%22%2C%0A++++++++%22position%22%3A+%22%E6%A0%B7%E6%9D%BF%E6%A5%BC+C%22%2C%0A++++++++%22day%22%3A+4%2C%0A++++++++%22startNode%22%3A+11%2C%0A++++++++%22step%22%3A+3%2C%0A++++++++%22startWeek%22%3A+9%2C%0A++++++++%22endWeek%22%3A+9%2C%0A++++++++%22type%22%3A+0%2C%0A++++++++%22color%22%3A+%22%23FF6750A4%22%0A++++%7D%2C%0A++++%7B%0A++++++++%22name%22%3A+%22%E6%BC%94%E7%A4%BA%E5%AE%9E%E9%AA%8C+D-%E6%A0%B7%E6%9D%BF%E6%A5%BC+D%22%2C%0A++++++++%22teacher%22%3A+%22%E7%A4%BA%E4%BE%8B%E6%95%99%E5%B8%88+D%22%2C%0A++++++++%22position%22%3A+%22%E6%A0%B7%E6%9D%BF%E6%A5%BC+D%2F%E6%A0%B7%E6%9D%BF%E6%A5%BC+Z%22%2C%0A++++++++%22day%22%3A+7%2C%0A++++++++%22startNode%22%3A+3%2C%0A++++++++%22step%22%3A+3%2C%0A++++++++%22startWeek%22%3A+6%2C%0A++++++++%22endWeek%22%3A+6%2C%0A++++++++%22type%22%3A+0%2C%0A++++++++%22color%22%3A+%22%23FF6750A4%22%0A++++%7D%2C%0A++++%7B%0A++++++++%22name%22%3A+%22%E6%BC%94%E7%A4%BA%E5%AE%9E%E9%AA%8C+E-%E6%A0%B7%E6%9D%BF%E6%A5%BC+E%22%2C%0A++++++++%22teacher%22%3A+%22%E7%A4%BA%E4%BE%8B%E6%95%99%E5%B8%88+E%22%2C%0A++++++++%22position%22%3A+%22%E6%A0%B7%E6%9D%BF%E6%A5%BC+E%22%2C%0A++++++++%22day%22%3A+7%2C%0A++++++++%22startNode%22%3A+3%2C%0A++++++++%22step%22%3A+3%2C%0A++++++++%22startWeek%22%3A+7%2C%0A++++++++%22endWeek%22%3A+7%2C%0A++++++++%22type%22%3A+0%2C%0A++++++++%22color%22%3A+%22%23FF6750A4%22%0A++++%7D%2C%0A++++%7B%0A++++++++%22name%22%3A+%22%E6%BC%94%E7%A4%BA%E5%AE%9E%E9%AA%8C+F%EF%BC%88%E6%A0%B7%E6%9D%BF%E6%A5%BC+F%EF%BC%89%22%2C%0A++++++++%22teacher%22%3A+%22%E7%A4%BA%E4%BE%8B%E6%95%99%E5%B8%88+F%22%2C%0A++++++++%22position%22%3A+%22%E6%A0%B7%E6%9D%BF%E6%A5%BC+F%22%2C%0A++++++++%22day%22%3A+7%2C%0A++++++++%22startNode%22%3A+6%2C%0A++++++++%22step%22%3A+3%2C%0A++++++++%22startWeek%22%3A+9%2C%0A++++++++%22endWeek%22%3A+9%2C%0A++++++++%22type%22%3A+0%2C%0A++++++++%22color%22%3A+%22%23FF6750A4%22%0A++++%7D%2C%0A++++%7B%0A++++++++%22name%22%3A+%22%E6%BC%94%E7%A4%BA%E5%AE%9E%E9%AA%8C+D-%E6%A0%B7%E6%9D%BF%E6%A5%BC+D%22%2C%0A++++++++%22teacher%22%3A+%22%E7%A4%BA%E4%BE%8B%E6%95%99%E5%B8%88+D%22%2C%0A++++++++%22position%22%3A+%22%E6%A0%B7%E6%9D%BF%E6%A5%BC+D%2F%E6%A0%B7%E6%9D%BF%E6%A5%BC+Z%22%2C%0A++++++++%22day%22%3A+7%2C%0A++++++++%22startNode%22%3A+6%2C%0A++++++++%22step%22%3A+3%2C%0A++++++++%22startWeek%22%3A+6%2C%0A++++++++%22endWeek%22%3A+6%2C%0A++++++++%22type%22%3A+0%2C%0A++++++++%22color%22%3A+%22%23FF6750A4%22%0A++++%7D%2C%0A++++%7B%0A++++++++%22name%22%3A+%22%E6%BC%94%E7%A4%BA%E5%AE%9E%E9%AA%8C+H%EF%BC%88%E6%A0%B7%E6%9D%BF%E6%A5%BC+H%EF%BC%89%22%2C%0A++++++++%22teacher%22%3A+%22%E7%A4%BA%E4%BE%8B%E6%95%99%E5%B8%88+H%22%2C%0A++++++++%22position%22%3A+%22%E6%A0%B7%E6%9D%BF%E6%A5%BC+H%22%2C%0A++++++++%22day%22%3A+7%2C%0A++++++++%22startNode%22%3A+6%2C%0A++++++++%22step%22%3A+3%2C%0A++++++++%22startWeek%22%3A+9%2C%0A++++++++%22endWeek%22%3A+9%2C%0A++++++++%22type%22%3A+0%2C%0A++++++++%22color%22%3A+%22%23FF6750A4%22%0A++++%7D%0A%5D"
}
    """.trimIndent()

    @Test
    fun wakeUpShare_courses_reach_13_nodes_reported() {
        val r = ScheduleParser.parse(shareText(), defaultTableId = 999L).getOrThrow()
        assertEquals("8 门课全收", 8, r.courses.size)
        assertEquals("startNode=11 step=3 → 13 节, nodesPerDay 必须是 13", 13, r.nodesPerDay)
        assertTrue("无作息源时 timeJson 留空(不伪造时间)", r.timeJson.isBlank())
        assertEquals("迈克尔逊", "11", r.courses[0].startNode.toString())
    }

    @Test
    fun csv_courses_reach_beyond_time_table_reported() {
        // CSV: 作息列只声明 1..2 节, 但有课程在 12-13 节
        val csv = """
            课程,教师,教室,星期,节次,周次,开始时间,结束时间
            示例课程 A,样板楼 A,示例教师,1,12-13,1-16,,
            示例课程 B,样板楼 B,示例教师,2,1-2,1-16,08:00,09:40
        """.trimIndent()
        val r = ScheduleParser.parse(csv, defaultTableId = 999L).getOrThrow()
        assertEquals(2, r.courses.size)
        assertEquals("max(作息声明 2, 课程到达 13) = 13", 13, r.nodesPerDay)
    }

    @Test
    fun html_courses_reach_beyond_reported() {
        val html = """
            <html><body><table>
            <tr><th>课程</th><th>教师</th><th>教室</th><th>星期</th><th>节次</th><th>周次</th></tr>
            <tr><td>示例课程 C</td><td>样板楼 C</td><td>示例教师</td><td>1</td><td>11-13</td><td>1-16</td></tr>
            </table></body></html>
        """.trimIndent()
        val r = ScheduleParser.parse(html, defaultTableId = 999L).getOrThrow()
        assertEquals(1, r.courses.size)
        assertEquals("HTML 路径同样无损", 13, r.nodesPerDay)
    }
}
