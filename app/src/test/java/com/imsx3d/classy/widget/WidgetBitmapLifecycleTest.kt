package com.imsx3d.classy.widget

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WidgetBitmapLifecycleTest {

    private fun widgetSource(name: String): File {
        var dir: File? = File(".").absoluteFile
        while (dir != null) {
            val f = File(dir, "app/src/main/java/com/imsx3d/classy/widget/$name")
            if (f.exists()) return f
            dir = dir.parentFile
        }
        error("$name not found above CWD=${File(".").absolutePath}")
    }

    private fun assertNoRecycleAfterUpdateAppWidget(file: File, friendlyName: String) {
        val lines = file.readLines()
        val violations = mutableListOf<String>()
        var i = 0
        while (i < lines.size) {
            if (lines[i].contains("updateAppWidget(")) {
                var braceDepth = 0
                var seenBrace = false
                for (j in (i + 1) until minOf(i + 60, lines.size)) {
                    val line = lines[j]
                    val codePart = line.substringBefore("//").trim()
                    if (codePart.contains(".recycle()")) {
                        violations += "$friendlyName:${j + 1}: ${line.trim()}"
                        break
                    }
                    for (c in line) {
                        if (c == '{') { braceDepth++; seenBrace = true }
                        else if (c == '}') braceDepth--
                    }
                    if (seenBrace && braceDepth == 0) break
                }
            }
            i++
        }
        assertTrue(
            "$friendlyName: recycle() found after updateAppWidget → $violations",
            violations.isEmpty()
        )
    }

    @Test
    fun `RemoteViewsWidgetHelper renderAndPush does not recycle after updateAppWidget`() {
        assertNoRecycleAfterUpdateAppWidget(
            widgetSource("RemoteViewsWidgetHelper.kt"),
            "RemoteViewsWidgetHelper"
        )
    }

    @Test
    fun `WeekGridWidgetProvider renderWidget does not recycle after updateAppWidget`() {
        assertNoRecycleAfterUpdateAppWidget(
            widgetSource("WeekGridWidgetProvider.kt"),
            "WeekGridWidgetProvider"
        )
    }

    @Test
    fun `widget bitmaps are not recycled before the host consumes them`() {
        val wgp = widgetSource("WeekGridWidgetProvider.kt").readText()
        val renderWidget = wgp.substringAfter("fun renderWidget").substringBefore("fun renderBitmap")
        assertTrue(
            "WeekGrid 生产路径 (renderWidget) 不得再下发位图",
            !renderWidget.contains("setImageViewBitmap") && !renderWidget.contains("renderBitmap")
        )
        val widgetDir = widgetSource("WeekGridWidgetProvider.kt").parentFile
            ?: error("widget 源码目录找不到")
        val widgetPkg = widgetDir.walkTopDown().filter { it.extension == "kt" }
            .joinToString("\n") { it.readText() }
        val recycleCalls = widgetPkg.lines().filter { line ->
            val code = line.substringBefore("//")
            Regex("""\.recycle\(\)""").containsMatchIn(code)
        }
        assertTrue(
            "widget 包不得出现真实 bitmap.recycle() 调用（RemoteViews 异步消费，回收即花屏）：$recycleCalls",
            recycleCalls.isEmpty()
        )
    }
}
