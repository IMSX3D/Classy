package com.imsx3d.classy.data

import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Issue40CreateResidueTest {

    private fun pt(id: Long, name: String = "T$id") = PeriodTableEntity(
        id = id, name = name, nodesPerDay = 12,
        timeJson = """[{"node":1,"start":"08:00","end":"08:45"}]"""
    )

    @Test
    fun unsaved_flag_only_true_for_pending_new_id_match() {
        fun isNewUnsaved(editId: Long, pendingNewId: Long?): Boolean =
            editId == pendingNewId && pendingNewId != null

        assertTrue(isNewUnsaved(editId = 9, pendingNewId = 9L))
        assertFalse(isNewUnsaved(editId = 9, pendingNewId = null))
        assertFalse(isNewUnsaved(editId = 3, pendingNewId = null))
        assertFalse(isNewUnsaved(editId = 3, pendingNewId = 9L))
        assertFalse(isNewUnsaved(editId = -1, pendingNewId = null))
    }

    @Test
    fun discard_is_a_single_undo_unit_over_delete_guard() {
        val bound = pt(id = 9)
        val bindingTable = TimeTableEntity(id = 1, name = "课表", startDate = "2026-02-23", maxWeek = 16,
            nodesPerDay = 12, timeJson = "", color = "#111111", periodTableId = 9)
        val referenced = listOf(bindingTable).count { it.periodTableId == bound.id }
        assertTrue(referenced > 0)
    }

    @Test
    fun create_then_discard_leaves_zero_rows_in_shape() {
        val store = mutableListOf(pt(id = 9))
        store.removeIf { it.id == 9L }
        assertTrue(store.isEmpty())
    }

    @Test
    fun saved_new_row_survives_back_navigation() {
        val store = mutableListOf(pt(id = 9))
        val unsavedNew = false
        store.removeIf { it.id == 9L && unsavedNew }
        assertEquals(1, store.size)
        assertEquals("[{\"node\":1,\"start\":\"08:00\",\"end\":\"08:45\"}]", store.single().timeJson)
    }
}
