package com.imsx3d.classy.data.undo

import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import org.junit.Test

class UndoManagerTest {

    @Test
    fun `capture stores single slot and poll drains it`() {
        UndoManager.clear()
        val t = TimeTableEntity(id = 1, name = "T", startDate = "2026-09-01")
        UndoManager.capture(listOf(t), emptyList(), 1L)
        check(UndoManager.hasSnapshot)
        val snap = UndoManager.poll()
        check(snap?.defaultTableId == 1L)
        check(!UndoManager.hasSnapshot)
        check(UndoManager.poll() == null)
    }

    @Test
    fun `capture overwrites previous snapshot`() {
        UndoManager.clear()
        UndoManager.capture(emptyList(), emptyList(), null)
        UndoManager.capture(
            listOf(TimeTableEntity(id = 9, name = "N", startDate = "")),
            emptyList(), 9L
        )
        check(UndoManager.poll()?.tables?.single()?.id == 9L)
    }

    @Test
    fun `restoring flag suppresses capture`() {
        UndoManager.clear()
        UndoManager.restoring = true
        try {
            UndoManager.capture(emptyList(), emptyList(), null)
            check(!UndoManager.hasSnapshot)
        } finally {
            UndoManager.restoring = false
        }
    }

    @Test
    fun `beginBatch re-captures only once per batch`() {
        UndoManager.clear()
        UndoManager.beginBatch()
        try {
            UndoManager.capture(listOf(TimeTableEntity(id = 1, name = "A", startDate = "")), emptyList(), 1L)
            UndoManager.capture(listOf(TimeTableEntity(id = 2, name = "B", startDate = "")), emptyList(), 2L)
            check(UndoManager.poll()?.tables?.single()?.id == 1L)
            check(!UndoManager.hasSnapshot)
        } finally {
            UndoManager.endBatch()   // 单例 batchDepth 必须复原, 否则泄漏影响后续测试
        }
    }

    @Test
    fun `stale snapshot from previous action is not reused by new batch`() {
        UndoManager.clear()
        UndoManager.capture(listOf(TimeTableEntity(id = 1, name = "orig", startDate = "")), emptyList(), 1L)
        UndoManager.beginBatch()
        try {
            UndoManager.capture(listOf(TimeTableEntity(id = 1, name = "orig", startDate = ""), TimeTableEntity(id = 2, name = "copy", startDate = "")), emptyList(), 1L)
            val snap = UndoManager.poll()
            check(snap?.tables?.any { it.id == 2L } == true)
        } finally {
            UndoManager.endBatch()
        }
    }

    @Test
    fun `single write after another action re-captures fresh`() {
        UndoManager.clear()
        UndoManager.capture(listOf(TimeTableEntity(id = 1, name = "A", startDate = "")), emptyList(), 1L)
        UndoManager.capture(listOf(TimeTableEntity(id = 1, name = "A", startDate = ""), TimeTableEntity(id = 3, name = "B", startDate = "")), emptyList(), 1L)
        check(UndoManager.poll()?.tables?.any { it.id == 3L } == true)
    }

    @Test
    fun `snapshot carries periodTables for issue40 undo`() {
        UndoManager.clear()
        val p1 = PeriodTableEntity(id = 5, name = "春季作息")
        UndoManager.capture(emptyList(), emptyList(), null, listOf(p1))
        val snap = UndoManager.poll()
        check(snap?.periodTables?.single()?.id == 5L)
        check(snap.periodTables.single().name == "春季作息")
    }

    @Test
    fun `legacy three-arg capture still compiles with empty periodTables`() {
        UndoManager.clear()
        UndoManager.capture(listOf(TimeTableEntity(id = 1, name = "T", startDate = "")), emptyList(), 1L)
        val snap = UndoManager.poll()
        check(snap?.periodTables?.isEmpty() == true)
        check(snap.defaultTableId == 1L)
    }


    @Test
    fun `recordRedo and pollRedo are mutually exclusive with undo`() {
        UndoManager.clear()
        val t = TimeTableEntity(id = 1, name = "T", startDate = "2026-09-01")
        UndoManager.capture(listOf(t), emptyList(), 1L)
        UndoManager.recordRedo(
            UndoSnapshot(tables = listOf(t.copy(name = "modified")), courses = emptyList(), defaultTableId = 1L)
        )
        check(UndoManager.hasSnapshot)
        check(UndoManager.hasRedoSnapshot)
        val undo = UndoManager.poll()
        check(undo?.tables?.single()?.name == "T")
        check(!UndoManager.hasSnapshot)
        check(UndoManager.hasRedoSnapshot)
        val redo = UndoManager.pollRedo()
        check(redo?.tables?.single()?.name == "modified")
        check(!UndoManager.hasRedoSnapshot)
    }

    @Test
    fun `capture clears redo slot (fork prevention)`() {
        UndoManager.clear()
        UndoManager.recordRedo(
            UndoSnapshot(tables = emptyList(), courses = emptyList(), defaultTableId = null)
        )
        check(UndoManager.hasRedoSnapshot)
        UndoManager.capture(emptyList(), emptyList(), null)
        check(!UndoManager.hasRedoSnapshot)
    }

    @Test
    fun `reinsertForRedoSymmetry restores undo slot without recording capture`() {
        UndoManager.clear()
        val before = UndoSnapshot(tables = emptyList(), courses = emptyList(), defaultTableId = null)
        UndoManager.reinsertForRedoSymmetry(before)
        check(UndoManager.hasSnapshot)
        check(UndoManager.poll() === before)
    }

    @Test
    fun `clear empties both undo and redo slots`() {
        UndoManager.clear()
        UndoManager.capture(emptyList(), emptyList(), null)
        UndoManager.recordRedo(UndoSnapshot(tables = emptyList(), courses = emptyList(), defaultTableId = null))
        UndoManager.clear()
        check(!UndoManager.hasSnapshot)
        check(!UndoManager.hasRedoSnapshot)
    }

    @Test
    fun `full undo-then-redo-then-new-write cycle`() {
        UndoManager.clear()
        val a = UndoSnapshot(tables = emptyList(), courses = emptyList(), defaultTableId = null)
        val b = UndoSnapshot(tables = listOf(TimeTableEntity(id = 1, name = "B", startDate = "")), courses = emptyList(), defaultTableId = 1L)
        UndoManager.recordRedo(b)
        UndoManager.reinsertForRedoSymmetry(a)
        check(!UndoManager.hasRedoSnapshot == false || !UndoManager.hasSnapshot == false)
        UndoManager.reinsertForRedoSymmetry(b)
        UndoManager.recordRedo(a)
        UndoManager.capture(emptyList(), emptyList(), 2L)
        check(!UndoManager.hasRedoSnapshot)
    }
}
