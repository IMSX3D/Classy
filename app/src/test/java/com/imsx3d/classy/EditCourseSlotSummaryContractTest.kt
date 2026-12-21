package com.imsx3d.classy

import androidx.compose.runtime.mutableStateListOf
import com.imsx3d.classy.ui.screen.edit.*
import org.junit.Assert.*
import org.junit.Test

class EditCourseSlotSummaryContractTest {
    private fun draft()=MeetingBlockDraft(1,mutableStateListOf(1,3),1,2,"08:00","09:40",startWeek=1,endWeek=16)
    @Test fun summaryTracksLiveDaysPeriodsAndWeeks() {
        val draft=draft()
        assertEquals(listOf(1,3),editorMeetingSummary(draft).days)
        assertEquals(1..2,editorMeetingSummary(draft).periods)
        draft.days.add(5);draft.startNode=3;draft.step=3;draft.endWeek=8;draft.weekType=1
        val changed=editorMeetingSummary(draft)
        assertEquals(listOf(1,3,5),changed.days);assertEquals(3..5,changed.periods)
        assertEquals(1..8,changed.weeks);assertEquals(1,changed.weekType)
    }
    @Test fun customClockAndEdgeNodeRemainIndependent() {
        val draft=draft();draft.isIrregularNode=true;draft.selectedEdgeNode=0
        assertEquals(0..0,editorMeetingSummary(draft).periods)
        assertNull(editorMeetingSummary(draft).customTime)
        draft.isIrregularTime=true;draft.startTime="07:13";draft.endTime="07:49"
        assertEquals("07:13" to "07:49",editorMeetingSummary(draft).customTime)
    }
    @Test fun missingTeacherOrRoomDoesNotLeaveASeparator() {
        val draft=draft()
        assertEquals("",editorMeetingSummary(draft).location)
        draft.roomState="A101";assertEquals("A101",editorMeetingSummary(draft).location)
        draft.teacherState="Wang";assertEquals("A101 · Wang",editorMeetingSummary(draft).location)
        draft.roomState=" ";assertEquals("Wang",editorMeetingSummary(draft).location)
    }
}