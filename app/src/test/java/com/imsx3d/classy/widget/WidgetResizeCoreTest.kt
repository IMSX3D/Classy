package com.imsx3d.classy.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

class WidgetResizeCoreTest {


    @Test
    fun `current returns zero for unknown widget id`() {
        assertEquals(0L, WidgetResizeCore.current(990_001))
    }

    @Test
    fun `bump increments monotonically per widget`() {
        val id = 990_002
        val g1 = WidgetResizeCore.bump(id)
        val g2 = WidgetResizeCore.bump(id)
        assertTrue("bump 必须单调递增", g2 > g1)
        assertEquals(g2, WidgetResizeCore.current(id))
    }

    @Test
    fun `different widget ids have independent generations`() {
        val a = 990_003
        val b = 990_004
        val ga = WidgetResizeCore.bump(a)
        WidgetResizeCore.bump(b)
        WidgetResizeCore.bump(b)
        assertEquals("别的 id 连续 bump 不得影响本 id 世代", ga, WidgetResizeCore.current(a))
    }


    @Test
    fun `isStale false right after bump with same snapshot`() {
        val id = 990_005
        val gen = WidgetResizeCore.bump(id)
        assertFalse("刚 bump 的世代未被超越 → 不 stale", WidgetResizeCore.isStale(id, gen))
    }

    @Test
    fun `isStale true after a newer bump supersedes the snapshot`() {
        val id = 990_006
        val gen = WidgetResizeCore.bump(id)
        WidgetResizeCore.bump(id)
        assertTrue("被更新的触发超越 → 旧渲染结果必须作废", WidgetResizeCore.isStale(id, gen))
    }

    @Test
    fun `isStale for unknown id and gen zero is not stale`() {
        assertFalse(WidgetResizeCore.isStale(990_007, 0L))
    }


    @Test
    fun `remove clears generation so reused widget id starts fresh`() {
        val id = 990_008
        WidgetResizeCore.bump(id)
        WidgetResizeCore.bump(id)
        WidgetResizeCore.remove(id)
        assertEquals("remove 后世代归零 (widget id 会被系统复用)", 0L, WidgetResizeCore.current(id))
    }


    @Test
    fun `concurrent bumps never lose increments`() {
        val id = 990_009
        val threads = 8
        val perThread = 50
        val pool = Executors.newFixedThreadPool(threads)
        val ready = CountDownLatch(threads)
        val done = CountDownLatch(threads)
        repeat(threads) {
            pool.execute {
                ready.countDown()
                ready.await()
                repeat(perThread) { WidgetResizeCore.bump(id) }
                done.countDown()
            }
        }
        done.await()
        pool.shutdown()
        assertEquals(threads * perThread.toLong(), WidgetResizeCore.current(id))
        WidgetResizeCore.remove(id)
    }
}
