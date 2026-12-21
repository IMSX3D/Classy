package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

class TodayDataLifecycleContractTest {

    private fun mainSource(rel: String): File {
        var dir: File? = File(".").absoluteFile
        while (dir != null) {
            val f = File(dir, "app/src/main/java/com/imsx3d/classy/$rel")
            if (f.exists()) return f
            dir = dir.parentFile
        }
        error("$rel not found")
    }

    private fun widgetSource(name: String): File = mainSource("widget/$name")


    @Test
    fun `nav store shift is synchronized read-modify-write`() {
        val src = widgetSource("TodayDateNavStore.kt").readText()
        val shiftBody = src.substringAfter("fun shift(").substringBefore("fun remove(")
        assertTrue(
            "shift 的 read→compute→clear+rewrite 全程必须在锁内 (双 tap 派发两广播并发" +
                "执行, 无锁丢一次推进)",
            shiftBody.contains("synchronized(")
        )
    }

    @Test
    fun `nav store remove shares the same write lock`() {
        val src = widgetSource("TodayDateNavStore.kt").readText()
        val removeBody = src.substringAfter("fun remove(").substringBefore("private fun read(")
        assertTrue(
            "remove 的写全量路径必须与 shift 同锁",
            removeBody.contains("synchronized(")
        )
    }


    @Test
    fun `nextMidnightDelayMillis computes wall-clock distance to next local midnight`() {
        assertEquals(
            30_000L,
            WidgetUpdater.nextMidnightDelayMillis(LocalDateTime.of(2026, 9, 10, 23, 59, 30))
        )
        assertEquals(
            86_400_000L,
            WidgetUpdater.nextMidnightDelayMillis(LocalDateTime.of(2026, 9, 10, 0, 0, 0))
        )
        assertEquals(
            36_900_000L,
            WidgetUpdater.nextMidnightDelayMillis(LocalDateTime.of(2026, 3, 8, 13, 45, 0))
        )
    }

    @Test
    fun `nextMidnightDelayMillis is always positive`() {
        for (hour in 0..23) {
            val delay = WidgetUpdater.nextMidnightDelayMillis(
                LocalDateTime.of(2026, 9, 10, hour, 0, 0)
            )
            assertTrue("hour=$hour delay=$delay 必须 >0", delay > 0)
            assertTrue("hour=$hour delay=$delay 必须 ≤24h", delay <= 86_400_000L)
        }
    }

    @Test
    fun `midnight shares the boundary alarm and periodic recovery chain`() {
        val updater = widgetSource("WidgetUpdater.kt").readText()
        assertTrue("Refresh re-arms the single boundary alarm",
            updater.substringAfter("suspend fun notifyDataChanged").contains("WidgetBoundaryScheduler.armNext"))
        assertTrue("Retire the former competing midnight work",
            updater.contains("cancelUniqueWork(MIDNIGHT_WORK_NAME)"))
        val worker = widgetSource("WidgetUpdateWorker.kt").readText()
        assertTrue("Periodic recovery uses the same production refresh entry",
            worker.contains("WidgetUpdater.notifyDataChanged"))
        assertEquals(LocalDateTime.of(2026, 9, 11, 0, 0), WidgetRefreshPlan.next(
            emptyList(), LocalDateTime.of(2026, 9, 10, 23, 59, 59)))
    }
}
