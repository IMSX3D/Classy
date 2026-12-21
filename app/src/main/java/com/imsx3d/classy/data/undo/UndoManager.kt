package com.imsx3d.classy.data.undo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.data.entity.TimeTableEntity

data class UndoSnapshot(
    val periodTables: List<PeriodTableEntity> = emptyList(),
    val tables: List<TimeTableEntity>,
    val courses: List<CourseEntity>,
    val defaultTableId: Long?,
    val holidayTransfers: Map<Long, List<com.imsx3d.classy.util.HolidayTransferEntry>> = emptyMap()
)

object UndoManager {
    private var slot by androidx.compose.runtime.mutableStateOf<UndoSnapshot?>(null)
    private var redoSlot by androidx.compose.runtime.mutableStateOf<UndoSnapshot?>(null)
    @Volatile private var batchDepth: Int = 0
    @Volatile private var batchCaptured: Boolean = false
    @Volatile var restoring: Boolean = false

    val hasSnapshot: Boolean get() = slot != null
    val hasRedoSnapshot: Boolean get() = redoSlot != null

    fun beginBatch() {
        batchDepth++
        if (batchDepth == 1) batchCaptured = false
    }

    fun endBatch() { batchDepth = (batchDepth - 1).coerceAtLeast(0) }

    fun capture(
        tables: List<TimeTableEntity>,
        courses: List<CourseEntity>,
        defaultTableId: Long?,
        periodTables: List<PeriodTableEntity> = emptyList(),
        holidayTransfers: Map<Long, List<com.imsx3d.classy.util.HolidayTransferEntry>> = emptyMap()
    ) {
        if (restoring) return
        redoSlot = null
        if (batchDepth > 0) {
            if (batchCaptured) return
            batchCaptured = true
        }
        slot = UndoSnapshot(periodTables, tables, courses, defaultTableId, holidayTransfers)
    }

    fun peek(): UndoSnapshot? = slot
    fun peekRedo(): UndoSnapshot? = redoSlot

    fun poll(): UndoSnapshot? {
        val s = slot
        slot = null
        return s
    }

    fun recordRedo(snap: UndoSnapshot) { redoSlot = snap }

    fun pollRedo(): UndoSnapshot? {
        val s = redoSlot
        redoSlot = null
        return s
    }

    fun reinsertForRedoSymmetry(snap: UndoSnapshot) { slot = snap }

    fun clear() {
        slot = null
        redoSlot = null
    }
}
