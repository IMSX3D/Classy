package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class JwOldZfParserTest {

    @Test
    fun `同格多课保留换行数量并忽略标签间的缩进`() {
        for (count in listOf(2, 3)) {
            val gap = List(count) { "<br>" }.joinToString("\n  ")
            val html = """
                <table id="Table1"><tr><td>第1节</td><td>
                <a>大学 英语<br>{第1-8周}<br>甲</a>${gap}<a>高数<br>{第9-16周}<br>乙</a>
                </td></tr></table>
            """.trimIndent()
            val courses = JwOldZfParser(html).generateCourseList()
            assertEquals(listOf("大学 英语", "高数"), courses.map { it.name })
            assertEquals(listOf(1, 9), courses.map { it.startWeek })
            assertEquals(if (count == 2) listOf("甲", "乙") else listOf("", ""), courses.map { it.room })
            assertEquals(if (count == 3) listOf("甲", "乙") else listOf("", ""), courses.map { it.teacher })
        }
    }


    @Test
    fun `G2 通识必修 属性行 5 字段走 5 行分支`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td>第1节</td><td>
                <a>大学英语<br>通识必修<br>周一第1,2节{第1-16周}<br>张三<br>A101</a>
              </td></tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(1, courses.size)
        val c = courses[0]
        assertEquals("大学英语", c.name)
        assertEquals("张三", c.teacher)
        assertEquals("A101", c.room)
        assertEquals(1, c.startNode)
        assertEquals(2, c.endNode)
        assertEquals(1, c.startWeek)
        assertEquals(16, c.endWeek)
    }

    @Test
    fun `G2 体育必 属性行 4 字段无老师`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td>第1节</td><td>
                <a>体育<br>体育必<br>周一第1节{第1-16周}<br>操场</a>
              </td></tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals("体育", courses[0].name)
        assertEquals("", courses[0].teacher)
        assertEquals("操场", courses[0].room)
    }

    @Test
    fun `G2 四个缺失属性词联合场景 通识必修 专业必修 学科必修 体育必`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td>时间</td><td>星期一</td><td>星期二</td><td>星期三</td><td>星期四</td><td>星期五</td></tr>
              <tr><td>第1节</td>
                <td>&nbsp;</td>
                <td><a>大学英语<br>通识必修<br>周二第1,2节{第1-16周}<br>张老师<br>B203</a></td>
                <td><a>程序设计<br>专业必修<br>周三第1,2节{第2-18周}<br>赵老师<br>D202</a></td>
                <td><a>高等数学<br>学科必修<br>周四第1,2节{第3-15周|单周}<br>王老师<br>A101</a></td>
                <td><a>体育<br>体育必<br>周五第1节{第1-16周}<br>陈老师<br>体育馆</a></td>
              </tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(4, courses.size)
        val byName = courses.associateBy { it.name }
        assertEquals("张老师", byName["大学英语"]!!.teacher)
        assertEquals("赵老师", byName["程序设计"]!!.teacher)
        assertEquals("王老师", byName["高等数学"]!!.teacher)
        assertEquals(1, byName["高等数学"]!!.type)
        assertEquals("陈老师", byName["体育"]!!.teacher)
        assertEquals("体育馆", byName["体育"]!!.room)
    }


    @Test
    fun `G1 行头第3节时 0102节 覆盖 startNode 为 1`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td>第3节</td><td>
                <a>高等数学<br>通识必修<br>周一第5节(01-02节){第1-16周}<br>张老师<br>A101</a>
              </td></tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals(1, courses[0].startNode)
        assertEquals(2, courses[0].endNode)
    }


    @Test
    fun `G3 type1 hasTypeFlag 每门课后复位 同格第二门课名不误取`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td>第1节</td>
                <td>高等数学 通识必修 {第1-16周} 张老师 A101 大学英语 {第2-16周|单周} 李老师 B202</td>
              </tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html, 1).generateCourseList()
        assertEquals(2, courses.size)
        assertEquals("高等数学", courses[0].name)
        assertEquals("张老师", courses[0].teacher)
        assertEquals("A101", courses[0].room)
        assertEquals("大学英语", courses[1].name)
        assertEquals("李老师", courses[1].teacher)
        assertEquals("B202", courses[1].room)
    }


    @Test
    fun `G4 type1 时间 token 是最后 token 不抛 IOOBE teacher room 留空`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td>第1节</td><td>高等数学 {第1-16周}</td></tr>
            </table></body></html>
        """.trimIndent()
        try {
            val courses = JwOldZfParser(html, 1).generateCourseList()
            assertEquals(1, courses.size)
            assertEquals("高等数学", courses[0].name)
            assertEquals("", courses[0].teacher)
            assertEquals("", courses[0].room)
            assertEquals(1, courses[0].startWeek)
            assertEquals(16, courses[0].endWeek)
        } catch (e: IndexOutOfBoundsException) {
            fail("末尾时间 token 不应越界: ${e.message}")
        }
    }

    @Test
    fun `G4 type1 逗号合并行头加末尾时间 token 对抗组合不崩`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td>第1,2节</td><td>高等数学 {第1-16周}</td><td>&nbsp;</td><td>&nbsp;</td></tr>
              <tr><td>第三节</td><td>&nbsp;</td><td>大学英语 {第2-16周} 张老师 B-205</td><td>&nbsp;</td></tr>
            </table></body></html>
        """.trimIndent()
        try {
            val courses = JwOldZfParser(html, 1).generateCourseList()
            assertEquals(2, courses.size)
            val math = courses.first { it.name == "高等数学" }
            assertEquals(1, math.startNode)
            assertEquals("", math.teacher)
            assertEquals("", math.room)
            val eng = courses.first { it.name == "大学英语" }
            assertEquals(3, eng.startNode)
            assertEquals("张老师", eng.teacher)
            assertEquals("B-205", eng.room)
        } catch (e: IndexOutOfBoundsException) {
            fail("对抗组合不应越界: ${e.message}")
        }
    }


    @Test
    fun `G5 class blacktab 表格可被解析`() {
        val html = """
            <html><body><table class="blacktab">
              <tr><td>第1节</td><td>
                <a>高等数学<br>通识必修<br>周一第1,2节{第1-16周}<br>张老师<br>A101</a>
              </td></tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertTrue("blacktab 兜底应解析出课程, 实得 ${courses.size}", courses.isNotEmpty())
        assertEquals("高等数学", courses[0].name)
    }

    @Test
    fun `G5 无标识表格按含星期一文本兜底`() {
        val html = """
            <html><body>
              <table><tr><td>导航: 首页 选课 成绩</td></tr></table>
              <table><tr>
                <td>第1节</td><td><a>高数<br>周一第1,2节{第1-16周}<br>张老师<br>A101</a></td>
                <td>星期一</td><td>星期二</td>
              </tr></table>
            </body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals("高数", courses[0].name)
    }


    @Test
    fun `G6 数字合并行头 第3-4节 按首段3解析 不递增 countDay`() {
        val html = """
            <html><body><table id="Table1">
              <tr>
                <td colspan="2">时间</td>
                <td>星期一</td><td>星期二</td><td>星期三</td><td>星期四</td><td>星期五</td>
              </tr>
              <tr>
                <td colspan="2">第一节</td>
                <td><a>高等数学<br>周一第1,2节{第1-16周}<br>张老师<br>A101</a></td>
                <td>&nbsp;</td><td>&nbsp;</td><td>&nbsp;</td><td>&nbsp;</td>
              </tr>
              <tr>
                <td colspan="2">第3-4节</td>
                <td>&nbsp;</td><td>&nbsp;</td>
                <td><a>大学英语<br>周三第3,4节{第2-16周|双周}<br>王老师<br>B202</a></td>
                <td>&nbsp;</td><td>&nbsp;</td>
              </tr>
              <tr>
                <td colspan="2">第五节</td>
                <td>&nbsp;</td><td>&nbsp;</td><td>&nbsp;</td>
                <td><a>大学物理<br>第1-16周<br>李老师<br>C303</a></td>
                <td>&nbsp;</td>
              </tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(3, courses.size)
        val eng = courses.first { it.name == "大学英语" }
        assertEquals(3, eng.startNode)
        assertEquals(4, eng.endNode)
        assertEquals(2, eng.type)
        val phys = courses.first { it.name == "大学物理" }
        assertEquals(5, phys.startNode)
        assertEquals(1, phys.startWeek)
        assertEquals(20, phys.endWeek)
    }

    @Test
    fun `G6 中文区间行头 第一节-第二节 按首段一解析`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td colspan="2">时间</td><td>星期一</td><td>星期二</td></tr>
              <tr><td colspan="2">上午</td><td>&nbsp;</td><td>&nbsp;</td></tr>
              <tr>
                <td colspan="2">第一节-第二节</td>
                <td><a>高等数学<br>周一第1,2节{第1-16周}<br>张老师<br>A101</a></td>
                <td>&nbsp;</td>
              </tr>
              <tr><td colspan="2">下午</td><td>&nbsp;</td><td>&nbsp;</td></tr>
              <tr>
                <td colspan="2">第三节-第四节</td>
                <td>&nbsp;</td>
                <td><a>大学物理<br>周二第3,4节{第1-16周|单周}<br>李老师<br>C303</a></td>
              </tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(2, courses.size)
        val math = courses.first { it.name == "高等数学" }
        assertEquals(1, math.startNode)
        assertEquals(2, math.endNode)
        val phys = courses.first { it.name == "大学物理" }
        assertEquals(3, phys.startNode)
        assertEquals(4, phys.endNode)
        assertEquals(1, phys.type)
    }


    @Test
    fun `G7 周天 被识别为 day7`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td>第10节</td><td>
                <a>文化地理<br>周天第10节{第17-17周}<br>李老师<br>E110</a>
              </td></tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals(7, courses[0].day)
        assertEquals(10, courses[0].startNode)
        assertEquals(10, courses[0].endNode)
        assertEquals(17, courses[0].startWeek)
        assertEquals(17, courses[0].endWeek)
    }


    @Test
    fun `G12 逗号连堂 endNode 等于 startNode 加 step 减一`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td>第1节</td><td>
                <a>数据结构<br>周一第1,2节{第1-16周}<br>孙老师<br>D401</a>
              </td></tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals(1, courses[0].startNode)
        assertEquals("逗号连堂 step=2 必须写回(endNode=2), 修复前 endNode=0", 2, courses[0].endNode)
    }

    @Test
    fun `G12 无节次信息的默认 step 为 1`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td>第5节</td><td>
                <a>形势与政策<br>{第1-16周}<br>周老师<br>F208</a>
              </td></tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(1, courses.size)
        assertEquals(5, courses[0].startNode)
        assertEquals("默认 step=1 → endNode==startNode", 5, courses[0].endNode)
    }


    @Test
    fun `composite 属性词加节点覆盖加双课同格`() {
        val html = """
            <html><body><table id="Table1">
              <tr><td colspan="2">时间</td><td>星期一</td><td>星期二</td></tr>
              <tr>
                <td colspan="2">第一节</td>
                <td><a>高等数学<br>通识必修<br>周一第2节(01-02节){第1-16周}<br>张老师<br>A101</a><br><br><a>体育<br>体育必<br>周一第2节{第1-16周}<br>操场</a></td>
                <td>&nbsp;</td>
              </tr>
              <tr><td colspan="2">第二节</td><td>&nbsp;</td><td>&nbsp;</td></tr>
              <tr>
                <td colspan="2">第三节</td>
                <td>&nbsp;</td>
                <td><a>大学英语<br>周一第5,6节{第2-16周|单周}<br>李老师<br>B202</a></td>
              </tr>
            </table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(html).generateCourseList()
        assertEquals(3, courses.size)
        val math = courses.first { it.name == "高等数学" }
        assertEquals("张老师", math.teacher)
        assertEquals("A101", math.room)
        assertEquals(2, math.endNode)
        val pe = courses.first { it.name == "体育" }
        assertEquals("", pe.teacher)
        assertEquals("操场", pe.room)
        val eng = courses.first { it.name == "大学英语" }
        assertEquals(3, eng.startNode)
        assertEquals(4, eng.endNode)
        assertEquals(1, eng.type)
    }


    private val mockOldZfHtml = """
<html><head><title>学生个人课表</title></head><body>
<form name="Form1">
<table id="Table1" border="1">
  <tr><td class="tdtitle">时间</td><td>星期一</td><td>星期二</td><td>星期三</td><td>星期四</td><td>星期五</td></tr>
  <tr>
    <td>第1节</td>
    <td>
      <a href="xxdm.aspx">高等数学<br>{第1-16周}<br>张三<br>A-101</a>
    </td>
    <td></td>
    <td>
      <a href="xxdm.aspx">大学英语<br>{第2-16周}<br>李四<br>B-205</a>
    </td>
    <td></td>
    <td></td>
  </tr>
  <tr>
    <td>第3节</td>
    <td></td>
    <td>
      <a href="xxdm.aspx">数据结构<br>{第1-16周}<br>王五<br>C-102</a>
    </td>
    <td></td>
    <td>
      <a href="xxdm.aspx">大学物理<br>{第1-8周}<br>赵六<br>D-201</a><br><br>
      <a href="xxdm.aspx">选修课<br>{第9-16周}<br>钱七<br>E-305</a>
    </td>
    <td></td>
  </tr>
</table>
</form>
</body></html>
    """.trimIndent()

    @Test
    fun `parses old zf Table1 html`() {
        val courses = JwOldZfParser(mockOldZfHtml).generateCourseList()
        println("老版正方解析出 ${courses.size} 门课:")
        courses.forEach { println("  ${it.name} 周${it.day} 第${it.startNode}-${it.endNode}节 ${it.startWeek}-${it.endWeek}周 type=${it.type}") }
        assertTrue("老版正方课表应解析出课程（issue #5 主断言）", courses.isNotEmpty())
    }

    @Test
    fun `course name and room are extracted`() {
        val courses = JwOldZfParser(mockOldZfHtml).generateCourseList()
        val math = courses.firstOrNull { it.name == "高等数学" }
        assertTrue("应解析出 高等数学", math != null)
        assertEquals("教室应从最后一行提取", "A-101", math!!.room)
        assertEquals("老师应从倒数第二行提取", "张三", math.teacher)
    }

    @Test
    fun `week range parsed from brace format`() {
        val courses = JwOldZfParser(mockOldZfHtml).generateCourseList()
        val math = courses.first { it.name == "高等数学" }
        assertEquals("1-16周", 1, math.startWeek)
        assertEquals("1-16周", 16, math.endWeek)
        val phys = courses.first { it.name == "大学物理" }
        assertEquals("1-8周", 1, phys.startWeek)
        assertEquals("1-8周", 8, phys.endWeek)
    }

    @Test
    fun `single-odd-week marker sets type`() {
        val src = """
<html><body><table id="Table1">
  <tr><td>第1节</td><td><a>毛概<br>{第1-15周|单周}<br>甲<br>Z-1</a></td></tr>
</table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(src).generateCourseList()
        assertTrue(courses.isNotEmpty())
        assertEquals("单周标记 → type=1", 1, courses[0].type)
        assertEquals(1, courses[0].startWeek)
        assertEquals(15, courses[0].endWeek)
    }

    @Test
    fun `day falls back to grid column when week string lacks weekday`() {
        val courses = JwOldZfParser(mockOldZfHtml).generateCourseList()
        val math = courses.first { it.name == "高等数学" }
        assertEquals("第1行第1列 → 周一", 1, math.day)
        val eng = courses.first { it.name == "大学英语" }
        assertEquals("第1行第3列 → 周三", 3, eng.day)
    }

    @Test
    fun `chinese numeral node header advances node pointer`() {
        val src = """
<html><body><table id="Table1">
  <tr><td>第一节</td><td><a>课程甲<br>{第1-16周}<br>老师甲<br>J-1</a></td><td></td></tr>
  <tr><td>第三节</td><td></td><td><a>课程乙<br>{第1-16周}<br>老师乙<br>J-2</a></td></tr>
</table></body></html>
        """.trimIndent()
        val courses = JwOldZfParser(src).generateCourseList()
        assertTrue(courses.isNotEmpty())
        val a = courses.first { it.name == "课程甲" }
        assertEquals("第一节 → startNode=1", 1, a.startNode)
        val b = courses.first { it.name == "课程乙" }
        assertEquals("第三节 → startNode=3", 3, b.startNode)
    }

    @Test
    fun `handles empty html gracefully`() {
        val result = JwOldZfParser("<html><body>空</body></html>").generateCourseList()
        assertEquals(0, result.size)
    }

    @Test
    fun `tryAllParsers now covers old zf`() {
        val courses = JwImportViewModel.tryAllParsersForTest(mockOldZfHtml)
        assertTrue("tryAllParsers 应能解析老版正方页面（issue #5 兜底断言）", courses.isNotEmpty())
    }

    @Test
    fun `old zf urls are detected by fingerprint`() {
        assertEquals("zf", JwImportViewModel.inferProtocolFromUrl("http://202.199.155.33/default2.aspx"))
        assertEquals("zf", JwImportViewModel.inferProtocolFromUrl("https://jwgl.example.edu.cn/xskbcx.aspx"))
        assertEquals("qz", JwImportViewModel.inferProtocolFromUrl("http://jwxt.lyu.edu.cn/jxd/"))
        assertEquals("qz", JwImportViewModel.inferProtocolFromUrl("http://jwxt.ahut.edu.cn/jsxsd/"))
        assertEquals("zf_new", JwImportViewModel.inferProtocolFromUrl("http://jwglxt.buct.edu.cn/"))
        assertEquals("wisedu", JwImportViewModel.inferProtocolFromUrl("https://jwgl.hrbeu.edu.cn/jwapp/sys/wdkb/*default/index.do"))
    }
}
