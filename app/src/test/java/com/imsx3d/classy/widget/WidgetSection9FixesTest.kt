package com.imsx3d.classy.widget

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSection9FixesTest {

    private fun src(name: String): String =
        File("src/main/java/com/imsx3d/classy/widget/$name").readText()

    @Test
    fun `generation gate wired in twoday weeklist weekview`() {
        for (name in listOf("CourseRowWidget.kt", "WeekListWidget.kt", "WeekViewWidget.kt")) {
            val s = src(name)
            val push = if (name == "CourseRowWidget.kt") {
                s.substringAfter("internal object CourseRowPusher").substringBefore("private companion object")
            } else {
                s.substringAfter("private fun push(").substringBefore("override fun onUpdate")
            }
            assertTrue("$name push 必须 bump 世代号 (§9.4)", push.contains("WidgetResizeCore.bump(id)"))
            if (name == "CourseRowWidget.kt") {
                assertTrue("新管线 commit 前必须校验 isStale (§9.4)",
                    push.contains("WidgetResizeCore.isStale"))
            } else {
                assertTrue("$name 静态分支必须带 pushGen (§9.4)", push.contains("pushGen = gen"))
                assertTrue(
                    "$name 两个推送出口都要带 pushGen (§9.4)",
                    Regex("pushGen = gen").findAll(push).count() == 2
                )
            }
        }
    }
}
