package com.imsx3d.classy.data.parser

import org.junit.Assert.*
import org.junit.Test

class SleepyNativeDispatchTest {

    private fun parseOrNull(text: String) = ScheduleParser.parse(text, 7L)

    @Test fun caseA_wakeupShareText_notHijacked() {
        val share = "【来自Sleepy】\n课程分享：\n\n{\"name\":\"x\",\"startDate\":\"2026-03-02\",\"courseDetailJson\":\"...\"}"
        val r = parseOrNull(share)
        if (r.isFailure) {
            val failure = r.exceptionOrNull()
            val msg = failure?.message.orEmpty()
            assertFalse(msg.contains("没进去"))
            assertFalse(failure is ScheduleParser.UnsupportedFormatException)
        }
    }

    @Test fun caseB_nativeDocContainingCourseDetailJson_nativeWins() {
        val doc = "#sleepy-v1\nC好课|1|1-2|1-16|张三|A101||\"courseDetailJson\"在备注||"
        val r = parseOrNull(doc)
        assertTrue("必须走原生分支(链顶), 失败=${r.exceptionOrNull()}", r.isSuccess)
        val pr = r.getOrThrow()
        assertEquals(1, pr.courses.size)
        assertTrue(pr.courses[0].note.contains("courseDetailJson"))
    }

    @Test fun caseC_wakeupJson_notHijacked() {
        val json = """{"name":"表","startDate":"2026-03-02","courses":[{"name":"高数","teacher":"张三","position":"A101","day":1,"startNode":1,"step":2,"startWeek":1,"endWeek":16,"type":0}]}"""
        val r = parseOrNull(json)
        assertTrue(r.isSuccess)
        assertEquals("表", r.getOrThrow().tableName)
    }

    @Test fun caseD_ics_notHijacked() {
        val ics = "BEGIN:VCALENDAR\nVERSION:2.0\nEND:VCALENDAR"
        val r = parseOrNull(ics)
        if (r.isFailure) {
            assertFalse(r.exceptionOrNull()!!.message!!.contains("sleepy-v1"))
        }
    }

    @Test fun caseF_freeText_notHijacked() {
        val text = "高数 张三 A101 周一 1-2 1-16 3\n英语 李四 B202 周二 3-4 1-16 0"
        val r = parseOrNull(text)
        assertTrue("failure=${r.exceptionOrNull()}", r.isSuccess)
        assertEquals(2, r.getOrThrow().courses.size)
    }

    @Test fun caseG_csv_notHijacked() {
        val csv = "课程,教师,星期,节次,周次\n高数,张三,1,1-2,1-16\n英语,李四,3,3-4,1-16"
        val r = parseOrNull(csv)
        assertTrue(r.isSuccess)
        assertEquals(2, r.getOrThrow().courses.size)
    }

    @Test fun caseH_markerVariants_stillDetected() {
        val doc = "{{{SLEEPY-BEGIN}}}\n#sleepy-v1\nC高数|1|1-2|1-16\n{{{SLEEPY-END}}}"
        val r = parseOrNull(doc)
        assertTrue(r.isSuccess)
        assertEquals(1, r.getOrThrow().courses.size)
    }

    @Test fun caseL_v2_rejectedWithUpgradeReason() {
        val r = parseOrNull("#sleepy-v2\nC高数|1|1-2")
        val failure = r.exceptionOrNull() as ScheduleParser.UnsupportedFormatException
        assertEquals(ScheduleParser.UnsupportedFormat.NewerClassyVersion, failure.format)
    }

    @Test fun caseM_magicVariants_allHit() {
        val variants = listOf(
            "#SLEEPY-V1", "# sleepy-v1", "##sleepy-v1", "#sleepy v1",
            "＃sleepy-v1", "#sleepy－v1", "#sleepy-v1。"
        )
        for (v in variants) {
            val doc = "$v\nC高数|1|1-2|1-16"
            val r = parseOrNull(doc)
            assertTrue("variant $v failed: ${r.exceptionOrNull()}", r.isSuccess)
            assertEquals("variant $v", 1, r.getOrThrow().courses.size)
        }
    }

    @Test fun caseN_longForwardHeader_hit() {
        val chatter = (1..20).joinToString("\n") { "转发第 $it 行" }
        val doc = "$chatter\n#sleepy-v1\nC高数|1|1-2|1-16"
        val r = parseOrNull(doc)
        assertTrue(r.isSuccess)
        assertEquals(1, r.getOrThrow().courses.size)
    }

    @Test fun caseO_gbkGarbage_neverSilentSuccess() {
        val garbled = String("#sleepy-v1\nC高数|1|1-2|1-16".toByteArray(charset("GBK")), Charsets.UTF_8)
        val r = parseOrNull(garbled)
        if (r.isSuccess) {
            val pr = r.getOrThrow()
            assertTrue(pr.courses.isEmpty() || pr.droppedLines.isNotEmpty())
        }
    }

    @Test fun caseP_twoTables_mergedWithWarning() {
        val doc = "#sleepy-v1\nC甲|1|1-2|1-16\n#sleepy-v1\nT第二张表\nC乙|2|1-2|1-16"
        val r = parseOrNull(doc)
        assertTrue(r.isSuccess)
        val pr = r.getOrThrow()
        assertEquals(2, pr.courses.size)
        assertTrue(pr.warnings.any { it.contains("第 2 张") })
    }

    @Test fun caseQ_chkMismatch_warnNotReject() {
        val doc = "#sleepy-v1\nC高数|1|1-2|1-16\nz|chk=crc32:deadbeef"
        val r = parseOrNull(doc)
        assertTrue(r.isSuccess)
        assertTrue(r.getOrThrow().warnings.any { it.contains("校验") })
    }

    @Test fun caseR_realSamples_reverseMatrix() {
        val samples = listOf(
            """{"courses":[]}""",
            "BEGIN:VCALENDAR\nEND:VCALENDAR",
            "<html><body><table></table></body></html>",
            "课程,教师,星期\n高数,张三,1",
            "高数 张三 周一 1-2"
        )
        for (s in samples) {
            assertEquals("sample: ${s.take(30)}", -1, SleepyNativeFormat.detectVersion(s.trim()))
        }
    }
}
