package com.imsx3d.classy.ui.screen.imports

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JwErrorDialogContractTest {

    private val source: String = sequenceOf(
        File("app/src/main/java/com/imsx3d/classy/ui/screen/imports/JwImportActivity.kt"),
        File("src/main/java/com/imsx3d/classy/ui/screen/imports/JwImportActivity.kt"),
    ).firstOrNull { it.isFile }?.readText() ?: error("Unable to load JwImportActivity.kt source")

    @Test
    fun export_runs_off_main_thread() {
        val fn = exportFn()
        assertTrue("exportDump 必须在 Dispatchers.IO 执行", fn.contains("Dispatchers.IO"))
    }

    @Test
    fun export_reports_atomic_stage_progress_not_black_box() {
        val fn = exportFn()
        assertTrue(
            "导出函数必须推进 dumpProgress 原子步骤状态",
            fn.contains("dumpProgress = DiagDumpProgress(")
        )
        DumpStage.entries.forEach { stage ->
            assertTrue(
                "采集管线缺 ${stage.name} 段的 advance 调用(用户会在此段黑箱等待)",
                fn.contains("entering(DumpStage.${stage.name})")
            )
        }
        assertTrue(
            "必须有进度条渲染百分比进度（GlasenseProgressBar）",
            source.contains("GlasenseProgressBar(") &&
                source.contains("R.string.jw_diag_progress_percent")
        )
        assertTrue(
            "必须显示 步骤 x/n 文案(jw_diag_progress_step)",
            source.contains("R.string.jw_diag_progress_step")
        )
        assertFalse(
            "禁止回退到无进度的单一 jw_diag_exporting 文案",
            source.contains("R.string.jw_diag_exporting")
        )
        assertTrue("成功必须完成任务页的抓取请求", fn.contains("ready.complete(bytes)"))
        assertTrue("失败必须完成请求并允许重试", fn.contains("ready.completeExceptionally(e)"))
        assertTrue("成功失败都由 finally 清进度", fn.contains("finally { dumpProgress = null }"))
    }

    private fun exportFn(): String {
        val start = source.indexOf("fun exportDiagnosticDump(")
        assertTrue("exportDiagnosticDump 函数缺失", start >= 0)
        val end = source.indexOf("fun handleExitChoice", start).let {
            if (it < 0) source.length else it
        }
        return source.substring(start, end)
    }
}
