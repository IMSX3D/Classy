package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JwQzParserTest {

    private val mockQzHtml = """
<html><body>
<table id="kbtable">
  <tr>
    <td>第一节</td>
    <td>
      <div>
        <div class="kbcontent">
          高等数学<br>
          <font title="老师">张三</font><br>
          <font title="教室">A101</font><br>
          <font title="周次(节次)">1-16(周)</font>
        </div>
      </div>
    </td>
  </tr>
</table>
</body></html>
    """.trimIndent()

    @Test
    fun `JwQzParser parses teacher attribute fallback case`() {
        val html = """
<html><head><meta charset="UTF-8"><title>个人课表</title></head>
<body>
<table id="kbtable" border="1">
  <tr>
    <td>第一节</td>
    <td>
      <div class="kbcontent">
        普通课老师<br>
        <font title="老师">张老师</font><br>
        <font title="教室">A101</font><br>
        <font title="周次(节次)">1-16(周)</font>
      </div>
    </td>
    <td>
      <div class="kbcontent">
        教师属性课<br>
        <font title="教师">李老师</font><br>
        <font title="教室">B202</font><br>
        <font title="周次(节次)">1-8(单)</font>
      </div>
    </td>
  </tr>
</table>
</body></html>
        """.trimIndent()
        val courses = JwQzParser(html).generateCourseList()
        assertEquals(2, courses.size)
        assertEquals("普通课老师", courses[0].name)
        assertEquals("张老师", courses[0].teacher)
        assertEquals("教师属性课", courses[1].name)
        assertEquals("李老师", courses[1].teacher)
        assertEquals(1, courses[1].type)
    }

    @Test
    fun `JwQzParser basic mock still parses`() {
        val courses = JwQzParser(mockQzHtml).generateCourseList()
        assertTrue("应至少 1 门课", courses.size >= 1)
        assertEquals("张三", courses[0].teacher)
    }

    @Test
    fun `JwQzParser throws when kbtable missing`() {
        try {
            JwQzParser("<html><body>无 kbtable</body></html>").generateCourseList()
            org.junit.Assert.fail("应抛 JwParseException")
        } catch (e: JwParseException) {
            org.junit.Assert.assertTrue("attempts 非空", e.attempts.isNotEmpty())
            org.junit.Assert.assertEquals("NO_TABLE_CONTAINER_MARKER", e.attempts[0].exception)
        }
    }
}
