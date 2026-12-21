package com.imsx3d.classy.ui

import java.io.File
import org.junit.Assert.*
import org.junit.Test
import com.imsx3d.classy.ui.nav.SleepyRoute
import com.imsx3d.classy.ui.nav.holdsUnsavedInput

class InteractionClosureContractTest {
    private fun source(path: String) =
        File("src/main/java/com/imsx3d/classy/ui/$path").readText()

    @Test fun externalWidgetNavigationCannotDiscardThemeDraft() {
        assertTrue(SleepyRoute.Appearance.holdsUnsavedInput())
        assertTrue(SleepyRoute.ScheduleBackground().holdsUnsavedInput())
        assertTrue(SleepyRoute.Reminder.holdsUnsavedInput())
        assertTrue(SleepyRoute.Holiday.holdsUnsavedInput())
        assertTrue(SleepyRoute.PeriodTables.holdsUnsavedInput())
        assertTrue(SleepyRoute.AddCourse().holdsUnsavedInput())
        assertFalse(SleepyRoute.General.holdsUnsavedInput())
    }

    @Test fun reminderMinutesPersistOnlyFromExplicitConfirmation() {
        val s = source("screen/mine/ReminderScreen.kt")
        assertFalse(s.contains("LaunchedEffect(minutesInput.text)"))
        val dialog = s.substring(s.indexOf("if (minutesDialog)"))
        val confirm = dialog.indexOf("onConfirm =")
        val write = dialog.indexOf("AppPrefs.setBeforeClassMinutes")
        val closed = dialog.indexOf("onClosed = { minutesDialog = false }")
        assertTrue(confirm >= 0 && write > confirm && closed >= 0)
        assertTrue(dialog.contains("ClassyDialog(dialog"))
        assertFalse(dialog.substringAfter("TextField(value = dialog.draft").contains("AppPrefs.setBeforeClassMinutes"))
        assertEquals(1, Regex("AppPrefs.setBeforeClassMinutes").findAll(s).count())
    }

    @Test fun exportWaitsForSelectedSourcesOwnData() {
        val s = source("screen/mine/ExportScreen.kt")
        assertFalse(s.contains("loadedCourses ?: state.courses"))
        assertFalse(s.contains("?: state.currentTable"))
        assertTrue(s.contains("repository.observeCourses(id)"))
        assertTrue(s.contains("table != null && loadedCourses == null"))
        assertTrue(s.contains("throw cancelled"))
    }

    @Test fun automaticProposalDoesNotUnbindBeforeConsent() {
        val s = source("component/TimeSlotEditor.kt")
        val next = s.substringAfter("PeriodMethodChoice(", "").substringBefore("hasPeriodTableOption =")
        assertTrue(next.contains("next == Mode.Manual"))
        assertFalse(next.contains("next != Mode.PeriodTable"))
        assertTrue(next.contains("if (next == Mode.Auto) switchToAuto() else mode = next"))
        assertEquals(1, Regex("onSelectPeriodTable").findAll(next).count())
        val proposal = s.substringAfter("if (seed != null) {", "").substringBefore("} else {")
        assertTrue(proposal.contains("pendingSeedJson = Json.encodeToString(seed)"))
        assertFalse(proposal.contains("onSelectPeriodTable"))
        assertFalse(proposal.contains("onSmartConfigChange"))
        val seedDialog = s.substringAfter("pendingSeed?.let { seed ->", "").substringBefore("enum class Mode")
        val beforeConsent = seedDialog.substringBefore("onConfirm = {")
        val afterConsent = seedDialog.substringAfter("onConfirm = {", "")
        assertTrue(beforeConsent.contains("onClosed = { pendingSeedJson = null }"))
        assertFalse(beforeConsent.contains("onSelectPeriodTable"))
        assertTrue(afterConsent.contains("onSelectPeriodTable(null)"))
        assertTrue(afterConsent.contains("onSmartConfigChange(seed)"))
        assertTrue(s.contains("pendingSeedJson by rememberSaveable"))
    }

    @Test fun failedDestructiveActionsKeepTheirConfirmationMounted() {
        for (name in listOf("EditTableScreen.kt", "PeriodTableEditScreen.kt")) {
            val s = source("screen/mine/$name")
            val dialog = s.substring(s.indexOf("if (showDeleteConfirm)"))
            val confirm = dialog.substringAfter("onConfirm = {").substringBefore("onClosed =")
            assertFalse(confirm.contains("showDeleteConfirm = false"))
            assertTrue(dialog.contains("ClassyDialog(dialog"))
            assertTrue(dialog.substringAfter("onClosed =").contains("showDeleteConfirm = false"))
            assertTrue(confirm.contains("throw failure"))
        }
    }

}
