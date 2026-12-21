package com.imsx3d.classy.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExcelFramesetHtmlTest {

    private val framesetHtml = """
        <html xmlns:x="urn:schemas-microsoft-com:office:excel"
              xmlns="http://www.w3.org/TR/REC-html40">
        <head>
        <meta name="Excel Workbook Frameset">
        <meta http-equiv=Content-Type content="text/html; charset=gb2312">
        <meta name=ProgId content="Excel.Sheet">
        <meta name=Generator content="Microsoft Excel 15">
        <link id="shLink" href="大二课表学期1.files/sheet001.html">
        </head>
        <frameset rows="*,18">
        <frame src="大二课表学期1.files/sheet001.html" name="frSheet">
        </frameset>
        </html>
    """.trimIndent()

    @Test
    fun detectsExcelFrameset() {
        assertTrue(ScheduleParser.isExcelFrameset(framesetHtml))
    }

    @Test
    fun extractsSheetFileReference() {
        val ref = ScheduleParser.excelSheetRef(framesetHtml)
        assertEquals("大二课表学期1.files/sheet001.html", ref)
    }

    @Test
    fun normalHtmlIsNotFrameset() {
        val normal = """<html><body><table><tr><td>高数 1 1-2 1-16</td></tr></table></body></html>"""
        assertTrue(!ScheduleParser.isExcelFrameset(normal))
    }

    @Test
    fun framesetParseFailsWithTypedReasonWithoutSheetReference() {
        val result = ScheduleParser.parse(framesetHtml, 0L)
        val failure = result.exceptionOrNull() as ScheduleParser.UnsupportedFormatException
        assertEquals(ScheduleParser.UnsupportedFormat.ExcelFrameset, failure.format)
        assertTrue(!failure.message.orEmpty().contains("sheet001.html"))
    }

    @Test
    fun plainHtmlWithoutTableStillErrorsAsBefore() {
        val result = ScheduleParser.parse("""<html><body><p>hello</p></body></html>""", 0L)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() !is ScheduleParser.UnsupportedFormatException)
    }
}
