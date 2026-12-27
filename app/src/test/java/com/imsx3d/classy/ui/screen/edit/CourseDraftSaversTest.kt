package com.imsx3d.classy.ui.screen.edit

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.SaverScope
import com.imsx3d.classy.util.TimeTableUtils
import org.junit.Assert.*
import org.junit.Test

class CourseDraftSaversTest {
    private val scope = SaverScope { true }

    @Test fun editingLastPeriodAfterRestoreKeepsMeetingsIndependent() {
        val morning = MeetingBlockDraft(
            7, mutableStateListOf(1), 1, 2, "08:00", "09:40",
            room = "A101", sourceIds = listOf(41L)
        )
        val lastPeriod = MeetingBlockDraft(
            9, mutableStateListOf(7), 12, 1, "20:30", "21:15",
            room = "B202", sourceIds = listOf(53L)
        )
        fun restoreMeetings(first: MeetingBlockDraft, second: MeetingBlockDraft) =
            with(MeetingBlocksSaver) { restore(scope.save(mutableStateListOf(first, second))!!)!! }

        fun checkMorning(block: MeetingBlockDraft) {
            assertEquals(7, block.id)
            assertEquals(listOf(1), block.days.toList())
            assertEquals(1, block.startNode)
            assertEquals(2, block.step)
            assertEquals("08:00", block.startTime)
            assertEquals("09:40", block.endTime)
            assertEquals("A101", block.roomState)
            assertEquals(listOf(41L), block.sourceIds)
        }

        val restored = restoreMeetings(morning, lastPeriod)
        assertEquals(2, restored.size)
        checkMorning(restored.first())
        val second = restored.last()
        assertEquals(9, second.id)
        assertEquals(listOf(7), second.days.toList())
        assertEquals(12, second.startNode)
        assertEquals(1, second.step)
        assertEquals("20:30", second.startTime)
        assertEquals("21:15", second.endTime)
        assertEquals("B202", second.roomState)
        assertEquals(listOf(53L), second.sourceIds)

        second.days[0] = 5
        second.roomState = "C303"
        checkMorning(restored.first())
        val reopened = restoreMeetings(restored.first(), second)
        checkMorning(reopened.first())
        assertEquals(listOf(5), reopened.last().days.toList())
        assertEquals("C303", reopened.last().roomState)
        assertEquals(12, reopened.last().startNode)
        assertEquals(listOf(53L), reopened.last().sourceIds)
    }

    @Test fun editedMeetingRestoresIdentityPartialTimesAndPerMeetingFields() {
        val block = MeetingBlockDraft(7, mutableStateListOf(1, 5), 0, 1, "07:", "",
            isIrregularNode = true, selectedEdgeNode = 0, isIrregularTime = true,
            startWeek = 3, endWeek = 17, weekType = 2, room = "新教室", teacher = "新教师",
            note = "未完成\n草稿", color = "#FF123456", colorMode = 2, sourceIds = listOf(18L, 29L))
        block.durationText = "9"
        block.irregularOptionsExpanded = false
        block.clamped = true
        val saved = with(MeetingBlocksSaver) { scope.save(mutableStateListOf(block)) }!!
        val restored = MeetingBlocksSaver.restore(saved)!!.single()
        assertEquals(7, restored.id)
        assertEquals(listOf(1, 5), restored.days.toList())
        assertEquals(listOf(18L, 29L), restored.sourceIds)
        assertEquals("07:", restored.startTime)
        assertEquals("", restored.endTime)
        assertEquals("9", restored.durationText)
        assertEquals("新教室", restored.roomState)
        assertEquals("新教师", restored.teacherState)
        assertEquals("未完成\n草稿", restored.noteState)
        assertEquals("#FF123456", restored.colorState)
        assertEquals(2, restored.colorModeState)
        assertEquals(3, restored.startWeek)
        assertEquals(17, restored.endWeek)
        assertEquals(2, restored.weekType)
        assertTrue(restored.isIrregularNode)
        assertTrue(restored.isIrregularTime)
        assertFalse(restored.irregularOptionsExpanded)
        assertTrue(restored.clamped)
    }

    @Test fun pendingEdgeChangesRetainOwnerAndPartialText() {
        val insert = PendingEdgeInsert(TimeTableUtils.EdgeClass.Before, 0, "07:", "", 7)
        val inserts = with(EdgeInsertsSaver) { scope.save(mutableStateListOf(insert)) }!!
        assertEquals(insert, EdgeInsertsSaver.restore(inserts)!!.single())
        val edit = EdgeSlotEdit(13, "21:00", "21:")
        val edits = with(EdgeEditsSaver) { scope.save(mutableStateListOf(edit)) }!!
        assertEquals(edit, EdgeEditsSaver.restore(edits)!!.single())
    }
}
