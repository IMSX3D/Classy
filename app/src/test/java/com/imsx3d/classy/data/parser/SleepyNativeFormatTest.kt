package com.imsx3d.classy.data.parser

import org.junit.Assert.*
import org.junit.Test
import com.imsx3d.classy.data.parser.SleepyNativeFormat.WeekSpec

class SleepyNativeFormatTest {


    @Test fun magic_plain() {
        assertEquals(1, SleepyNativeFormat.detectVersion("#sleepy-v1\nC高数|1|1-2"))
    }

    @Test fun magic_caseInsensitive_fullPattern() {
        // 规范 §6.1: 整模式大小写不敏感 — sleepy 与 v 均不限大小写
        assertEquals(1, SleepyNativeFormat.detectVersion("#SLEEPY-V1"))
        assertEquals(1, SleepyNativeFormat.detectVersion("#Sleepy-V1"))
    }

    @Test fun magic_variants_hit() {
        assertEquals(1, SleepyNativeFormat.detectVersion("##sleepy-v1"))
        assertEquals(1, SleepyNativeFormat.detectVersion("# sleepy-v1"))
        assertEquals(1, SleepyNativeFormat.detectVersion("#sleepy v1"))
        assertEquals(1, SleepyNativeFormat.detectVersion("#sleepy_v1"))
        assertEquals(1, SleepyNativeFormat.detectVersion("＃sleepy-v1"))
        assertEquals(1, SleepyNativeFormat.detectVersion("#sleepy-v1。"))
        assertEquals(1, SleepyNativeFormat.detectVersion("#sleepy－v1"))
    }

    @Test fun magic_quotePrefix_and_latePosition() {
        assertEquals(1, SleepyNativeFormat.detectVersion("> > #sleepy-v1"))
        val chatter = (1..20).joinToString("\n") { "转发语第 $it 行" }
        assertEquals(1, SleepyNativeFormat.detectVersion("$chatter\n#sleepy-v1\nC高数|1|1-2"))
    }

    @Test fun magic_outsideWindow_miss() {
        val chatter = (1..40).joinToString("\n") { "第 $it 行" }
        assertEquals(-1, SleepyNativeFormat.detectVersion("$chatter\n#sleepy-v1"))
    }

    @Test fun magic_futureVersion_detected() {
        assertEquals(2, SleepyNativeFormat.detectVersion("#sleepy-v2"))
    }

    @Test fun magic_miss_onOtherFormats() {
        assertEquals(-1, SleepyNativeFormat.detectVersion("""{"name":"x","courses":[]}"""))
        assertEquals(-1, SleepyNativeFormat.detectVersion("BEGIN:VCALENDAR"))
        assertEquals(-1, SleepyNativeFormat.detectVersion("<html><body></body></html>"))
        assertEquals(-1, SleepyNativeFormat.detectVersion("课程,教师,星期\n高数,张三,1"))
        assertEquals(-1, SleepyNativeFormat.detectVersion("高数 张三 周一 1-2 1-16 3"))
        assertEquals(-1, SleepyNativeFormat.detectVersion(""))
    }


    @Test fun escape_unescape_roundTrip_allReserved() {
        val cases = listOf(
            "A|B候选", "C:\\fs\\A101", "带\"引号", "多行\n备注", "制表\t符",
            "<frameset", "{花括号", "(圆括号", "全角｜不必转", "纯中文", "English Name", "データベース", "Física"
        )
        for (s in cases) {
            assertEquals("roundtrip: $s", s, SleepyNativeFormat.unescape(SleepyNativeFormat.escape(s)))
        }
    }

    @Test fun escape_exportNeverEmitsDangerousLiteral() {
        val nasty = "\"courseDetailJson\" <<<SLEEPY-END>>> <frameset | { ( \\"
        val escaped = SleepyNativeFormat.escape(nasty)
        assertFalse(Regex("(?<!\\\\)\"").containsMatchIn(escaped))
        assertFalse(Regex("(?<!\\\\)<").containsMatchIn(escaped))
        assertFalse(Regex("(?<!\\\\)\\{").containsMatchIn(escaped))
        assertFalse(Regex("(?<!\\\\)\\(").containsMatchIn(escaped))
        assertFalse(Regex("(?<!\\\\)\\|").containsMatchIn(escaped))
        assertTrue(SleepyNativeFormat.escape("a\nb").contains("\\n"))
    }

    @Test fun unescape_nAndT_pairs() {
        assertEquals("a\nb", SleepyNativeFormat.unescape("a\\nb"))
        assertEquals("a\tb", SleepyNativeFormat.unescape("a\\tb"))
        assertEquals("aXb", SleepyNativeFormat.unescape("a\\Xb"))
        assertEquals("a\\b", SleepyNativeFormat.unescape("a\\\\b"))
        assertEquals("a\\", SleepyNativeFormat.unescape("a\\"))
    }


    @Test fun palette_exact8BitForms() {
        assertEquals("#FFEADDFF", SleepyNativeFormat.PALETTE[1])
        assertEquals("#FFF2C4DE", SleepyNativeFormat.PALETTE[9])
        assertEquals(9, SleepyNativeFormat.PALETTE.size)
    }

    @Test fun colorToToken_paletteIndex() {
        assertEquals("1", SleepyNativeFormat.colorToToken("#FFEADDFF"))
        assertEquals("1", SleepyNativeFormat.colorToToken("#EADDFF"))
        assertEquals("9", SleepyNativeFormat.colorToToken("#f2c4de"))
    }

    @Test fun colorToToken_sentinel_empty_autoColor() {
        assertEquals("", SleepyNativeFormat.colorToToken(SleepyNativeFormat.AUTO_COLOR))
        assertEquals("", SleepyNativeFormat.colorToToken("#FF6750A4".lowercase()))
    }

    @Test fun colorToToken_literalFallback() {
        assertEquals("#80388E3C", SleepyNativeFormat.colorToToken("#80388E3C"))
        assertEquals("#388E3C", SleepyNativeFormat.colorToToken("#FF388E3C"))
        assertEquals("", SleepyNativeFormat.colorToToken("not-a-color"))
    }

    @Test fun colorFromToken_allForms() {
        assertEquals("#FFEADDFF", SleepyNativeFormat.colorFromToken("1"))
        assertEquals("#FFEADDFF", SleepyNativeFormat.colorFromToken("#EADDFF"))
        assertEquals("#FFEADDFF", SleepyNativeFormat.colorFromToken("#FFEADDFF"))
        assertEquals("#80388E3C", SleepyNativeFormat.colorFromToken("#80388E3C"))
        assertEquals(SleepyNativeFormat.AUTO_COLOR, SleepyNativeFormat.colorFromToken(""))
        assertEquals(SleepyNativeFormat.AUTO_COLOR, SleepyNativeFormat.colorFromToken("99"))
        assertEquals(SleepyNativeFormat.AUTO_COLOR, SleepyNativeFormat.colorFromToken("xyz"))
    }


    @Test fun parseClock_lenient() {
        assertEquals(java.time.LocalTime.of(8, 0), SleepyNativeFormat.parseClock("8:00"))
        assertEquals(java.time.LocalTime.of(8, 0), SleepyNativeFormat.parseClock("08:00"))
        assertEquals(java.time.LocalTime.of(8, 0), SleepyNativeFormat.parseClock("08：00"))
        assertEquals(null, SleepyNativeFormat.parseClock("25:00"))
        assertEquals(null, SleepyNativeFormat.parseClock("abc"))
        assertEquals(null, SleepyNativeFormat.parseClock("8:5"))
    }

    @Test fun parseDate_lenient_normToMonday() {
        assertEquals("2026-03-02", SleepyNativeFormat.parseDate("2026-03-02"))
        assertEquals("2026-03-02", SleepyNativeFormat.parseDate("2026/03/02"))
        assertEquals("2026-03-02", SleepyNativeFormat.parseDate("2026.3.2"))
        assertEquals("2026-03-02", SleepyNativeFormat.parseDate("20260302"))
        assertEquals("2026-03-02", SleepyNativeFormat.parseDate("2026-03-04"))
        assertEquals(null, SleepyNativeFormat.parseDate("abc"))
        assertEquals(null, SleepyNativeFormat.parseDate("2026-13-40"))
    }

    @Test fun parseNodeSpan() {
        assertEquals(1 to 1, SleepyNativeFormat.parseNodeSpan("1"))
        assertEquals(3 to 4, SleepyNativeFormat.parseNodeSpan("3-4"))
        assertEquals(null, SleepyNativeFormat.parseNodeSpan("abc"))
        assertEquals(null, SleepyNativeFormat.parseNodeSpan("1-2-3"))
    }

    @Test fun parseWeekSpec_fiveShapes() {
        assertEquals(WeekSpec(1, 16, 0), SleepyNativeFormat.parseWeekSpec("1-16"))
        assertEquals(WeekSpec(1, 15, 1), SleepyNativeFormat.parseWeekSpec("1-15单"))
        assertEquals(WeekSpec(2, 16, 2), SleepyNativeFormat.parseWeekSpec("2-16双"))
        assertEquals(WeekSpec(3, 4, 3), SleepyNativeFormat.parseWeekSpec("3-4定"))
        assertEquals(WeekSpec(8, 8, 3), SleepyNativeFormat.parseWeekSpec("8定"))
        assertEquals(WeekSpec(1, 15, 1), SleepyNativeFormat.parseWeekSpec("1-15奇"))
        assertEquals(WeekSpec(1, 15, 1), SleepyNativeFormat.parseWeekSpec("1-15odd"))
        assertEquals(WeekSpec(2, 16, 2), SleepyNativeFormat.parseWeekSpec("2-16even"))
        assertEquals(WeekSpec(2, 16, 2), SleepyNativeFormat.parseWeekSpec("2-16e"))
        assertEquals(WeekSpec(3, 4, 3), SleepyNativeFormat.parseWeekSpec("3-4散"))
        assertEquals(WeekSpec(8, 8, 3), SleepyNativeFormat.parseWeekSpec("8"))
        assertEquals(null, SleepyNativeFormat.parseWeekSpec("1-16x"))
        assertEquals(null, SleepyNativeFormat.parseWeekSpec("张三"))
        assertEquals(WeekSpec(16, 1, 0), SleepyNativeFormat.parseWeekSpec("16-1"))
    }

    @Test fun parseDay_lenient() {
        assertEquals(1, SleepyNativeFormat.parseDay("1"))
        assertEquals(3, SleepyNativeFormat.parseDay("周三"))
        assertEquals(7, SleepyNativeFormat.parseDay("日"))
        assertEquals(7, SleepyNativeFormat.parseDay("天"))
        assertEquals(5, SleepyNativeFormat.parseDay("星期5"))
        assertEquals(2, SleepyNativeFormat.parseDay("礼拜二"))
        assertEquals(null, SleepyNativeFormat.parseDay("张三"))
        assertEquals(null, SleepyNativeFormat.parseDay("13"))
    }


    @Test fun ndPreset_matchesDefaultTimeJson() {
        val defaults = com.imsx3d.classy.util.TimeTableUtils.parseNodes(
            com.imsx3d.classy.util.TimeTableUtils.DEFAULT_TIME_JSON
        )
        assertEquals(12, SleepyNativeFormat.ND_PRESET.size)
        assertEquals(defaults.size, SleepyNativeFormat.ND_PRESET.size)
        defaults.forEachIndexed { i, n ->
            assertEquals("node ${n.node} start", n.start, SleepyNativeFormat.ND_PRESET[i].first)
            assertEquals("node ${n.node} end", n.end, SleepyNativeFormat.ND_PRESET[i].second)
            assertEquals(i + 1, n.node)
        }
    }


    @Test fun crc32_knownVector() {
        assertEquals("cbf43926", SleepyNativeFormat.crc32("123456789".toByteArray(Charsets.UTF_8)))
    }
}
