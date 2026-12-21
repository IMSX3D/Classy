package com.imsx3d.classy.ui.screen.imports

import com.imsx3d.classy.data.entity.DurationOption
import com.imsx3d.classy.util.TimeTableUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportDraftWiringContractTest {
    @Test
    fun `restored custom table name survives school assignment and fresh imports seed explicitly`() {
        val src = loadSource("ui/screen/imports/JwImportActivity.kt")
        assertTrue(src.contains("var configTableName by remember { mutableStateOf(\"\") }"))
        assertFalse(src.contains("var configTableName by remember(parsedSchool)"))
        val restoration = src.substringAfter("LaunchedEffect(incomingDraftId)")
            .substringBefore("LaunchedEffect(importFinished)")
        assertTrue(restoration.contains("configTableName = snapshot.tableName.ifBlank"))
        val fresh = src.substringAfter("parsedSchool = sch")
        assertTrue(fresh.contains("configTableName = getString(R.string.jw_import_title, sch.name)"))
    }

    private fun loadSource(vararg relPaths: String): String =
        sequenceOf(
            java.io.File("app/src/main/java/com/imsx3d/classy/"),
            java.io.File("src/main/java/com/imsx3d/classy/"),
        ).firstOrNull { it.isDirectory }?.let { root ->
            relPaths.map { java.io.File(root, it) }.firstOrNull { it.isFile }?.readText()
        } ?: error("Unable to load sources: ${relPaths.joinToString()}")

    private fun balancedBlock(src: String, marker: String): String {
        val start = src.indexOf(marker)
        var parenDepth = 0
        var braceDepth = 0
        for (i in start until src.length) {
            when (src[i]) {
                '(' -> parenDepth++
                ')' -> {
                    parenDepth--
                    if (parenDepth == 0 && braceDepth == 0) return src.substring(start, i + 1)
                }
                '{' -> braceDepth++
                '}' -> braceDepth--
            }
        }
        return src.substring(start)
    }

    @Test
    fun `main import host forwards stored drafts and restoration into ImportSheet`() {
        val src = loadSource("ui/screen/imports/MainImportHost.kt")
        val callSite = balancedBlock(src, "ImportSheet(")
        assertTrue(
            "ImportSheet( 调用位缺少 drafts = drafts 实名透传",
            Regex("""drafts\s*=\s*drafts""").containsMatchIn(callSite),
        )
        assertTrue(
            "ImportSheet( 调用位缺少 onRestoreDraft 透传",
            Regex("""onRestoreDraft\s*=\s*onRestoreDraft""").containsMatchIn(callSite),
        )
        assertTrue(
            "ImportSheet( 调用位缺少 onDeleteDraft 透传",
            Regex("""onDeleteDraft\s*=\s*onDeleteDraft""").containsMatchIn(callSite),
        )
    }

    @Test
    fun `SelectSchool stage has conditional BackHandler for exit confirmation`() {
        val src = loadSource("ui/screen/imports/JwImportActivity.kt")
        assertTrue(
            "SelectSchool stage 缺 BackHandler — 系统返回键会绕过退出确认直接 finish",
            Regex(
                """BackHandler\s*\(\s*enabled\s*=.*Stage\.SelectSchool"""
            ).containsMatchIn(src),
        )
        val handler = src.substringAfter("BackHandler(enabled").substringBefore("LaunchedEffect(incomingDraftId)")
        assertTrue(
            "SelectSchool BackHandler 必须经 requestExit() 弹确认, 禁直连 finish()",
            handler.contains("requestExit()"),
        )
    }

    @Test
    fun `ImportConfirmDialog seeds smartConfig from imported rows via shared inference`() {
        val src = loadSource("ui/screen/imports/ImportSheet.kt")
        assertTrue(
            "ImportConfirmDialog 应走 resolveAutoPeriodConfig(rows, null) 播种; 旧 fresh 45-min 默认值属回归",
            Regex(
                """resolveAutoPeriodConfig\(\s*rows\.toList\(\)\s*,\s*null\s*\)"""
            ).containsMatchIn(src),
        )
        assertTrue(
            "ImportConfirmDialog 缺失保底默认 (totalPeriods/startTime 兜底) — 推断 null 时必须回退",
            Regex("""totalPeriods\s*=\s*rows\.size\.coerceAtLeast\(1\)""").containsMatchIn(src),
        )
    }

    @Test
    fun `JwImportActivity seeds draft restoration and fresh parse via shared inference`() {
        val src = loadSource("ui/screen/imports/JwImportActivity.kt")
        assertTrue(
            "JwImportActivity 初始 configSmartConfig 应走 TimeTableUtils.inferSmartPeriodConfig",
            Regex(
                """TimeTableUtils\.inferSmartPeriodConfig\(\s*configRows\s*\)"""
            ).containsMatchIn(src),
        )
        assertTrue(
            "JwImportActivity 草稿恢复应走 resolveAutoPeriodConfig(rows, restoredStored)",
            Regex(
                """resolveAutoPeriodConfig\(\s*configRows\s*,\s*restoredStored\s*\)"""
            ).containsMatchIn(src),
        )
        assertTrue(
            "JwImportActivity 新建草稿快照应把推断结果 encode 进 smartConfigJson",
            Regex(
                """TimeTableUtils\.inferSmartPeriodConfig\(\s*newRows\s*\)"""
            ).containsMatchIn(src),
        )
        assertTrue(
            "JwImportActivity 新解析路径必须同步更新 live configSmartConfig",
            Regex(
                """val inferredSmartConfig\s*=.*?configSmartConfig\s*=\s*inferredSmartConfig""",
                RegexOption.DOT_MATCHES_ALL,
            ).containsMatchIn(src),
        )
        assertTrue(
            "JwImportActivity snapshot 必须与 live config 使用同一个 inferredSmartConfig",
            Regex("""smartConfigJson\s*=\s*Json\.encodeToString\(inferredSmartConfig\)""")
                .containsMatchIn(src),
        )
        assertNull(
            "草稿恢复种子点不应再写裸 SmartPeriodConfig() 默认",
            Regex("""restoredStored\s*\n\s*\?:\s*SmartPeriodConfig\(\)""")
                .find(src)?.value,
        )
    }

    @Test
    fun `imported rows with 45-min majority and one 30-min row yield correct smart config`() {
        val rows = listOf(
            TimeTableUtils.TimeSlotRow(1, "08:00", "08:45"),
            TimeTableUtils.TimeSlotRow(2, "08:55", "09:40"),
            TimeTableUtils.TimeSlotRow(3, "09:50", "10:20"),
            TimeTableUtils.TimeSlotRow(4, "10:30", "11:15"),
        )

        val inferred = TimeTableUtils.inferSmartPeriodConfig(rows)

        assertEquals(45, inferred!!.periodMinutes)
        assertEquals(4, inferred.totalPeriods)
        assertEquals(listOf(DurationOption(30, isLong = false)), inferred.durations)
        assertEquals(
            listOf<Int?>(null, null, 0, null),
            inferred.periodAssignments,
        )
        assertEquals(
            listOf("08:00" to "08:45", "08:55" to "09:40", "09:50" to "10:20", "10:30" to "11:15"),
            inferred.derive().map { it.start to it.end },
        )
    }

    @Test
    fun `incomplete imported rows keep manual mode and do not write guessed defaults`() {
        val rows = listOf(
            TimeTableUtils.TimeSlotRow(1, "08:00", "08:45"),
            TimeTableUtils.TimeSlotRow(2, "", "09:30"),
        )

        assertNull(TimeTableUtils.inferSmartPeriodConfig(rows))
    }

    @Test
    fun `edge rows are excluded from imported inference`() {
        val rows = listOf(
            TimeTableUtils.TimeSlotRow(0, "07:00", "07:59", TimeTableUtils.EdgeClass.Before),
            TimeTableUtils.TimeSlotRow(1, "08:00", "08:45"),
            TimeTableUtils.TimeSlotRow(2, "08:55", "09:40"),
            TimeTableUtils.TimeSlotRow(3, "09:50", "10:35"),
            TimeTableUtils.TimeSlotRow(4, "22:00", "23:00", TimeTableUtils.EdgeClass.After),
        )

        val inferred = TimeTableUtils.inferSmartPeriodConfig(rows)

        assertEquals(3, inferred!!.totalPeriods)
        assertEquals(
            listOf("08:00" to "08:45", "08:55" to "09:40", "09:50" to "10:35"),
            inferred.derive().map { it.start to it.end },
        )
    }

    @Test
    fun `import inference round trip preserves every valid standard pair`() {
        val rows = listOf(
            TimeTableUtils.TimeSlotRow(3, "10:00", "10:30"),
            TimeTableUtils.TimeSlotRow(1, "08:00", "08:45"),
            TimeTableUtils.TimeSlotRow(2, "08:55", "09:40"),
            TimeTableUtils.TimeSlotRow(4, "10:40", "11:25"),
        )

        val inferred = TimeTableUtils.inferSmartPeriodConfig(rows)
        val derived = inferred!!.derive()

        assertEquals(listOf(1, 2, 3, 4), derived.map { it.node })
        assertEquals(
            listOf("08:00" to "08:45", "08:55" to "09:40", "10:00" to "10:30", "10:40" to "11:25"),
            derived.map { it.start to it.end },
        )
    }
}
