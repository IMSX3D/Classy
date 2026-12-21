package com.imsx3d.classy

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class ReminderPreviewContractTest {

    private val source: String by lazy {
        sequenceOf(
            File("app/src/main/java/com/imsx3d/classy/ui/screen/mine/ReminderScreen.kt"),
            File("src/main/java/com/imsx3d/classy/ui/screen/mine/ReminderScreen.kt")
        ).first { it.isFile }.readText()
    }

    @Test
    fun `preview loads current schedule and keeps generic fallback`() {
        assertTrue(source.contains("WidgetTableResolver.resolveCurrentTable()"))
        assertTrue(source.contains("SleepyApp.get().repository.getCourses(table.id)"))
        assertTrue(source.contains("schedulePreview = loadReminderSchedulePreview()"))
        assertTrue(source.contains("?: stringResource(R.string.reminder_daily_preview)"))
        assertTrue(source.contains("?: stringResource(R.string.reminder_tomorrow_preview)"))
        assertTrue(source.contains("?: stringResource(R.string.notification_before_class_preview,"))
    }

    @Test
    fun `preview filters courses using the same date and week semantics as notifications`() {
        assertTrue(source.contains("DateUtils.semesterStatus(table.startDate, table.maxWeek, date)"))
        assertTrue(source.contains("DateUtils.currentWeek(table.startDate, date)"))
        assertTrue(source.contains("it.day == DateUtils.todayDayOfWeek(date) && it.inWeek(week)"))
        assertTrue(source.contains("today.plusDays(1)"))
        assertTrue(source.contains("LocalTime.now()"))
    }

    @Test
    fun `preview localizes actual dates and course details`() {
        listOf(
            "reminder_preview_today_date",
            "reminder_preview_tomorrow_date",
            "reminder_preview_date",
            "reminder_preview_count"
        ).forEach { key ->
            assertTrue("ReminderScreen must use $key", source.contains("R.string.$key"))
        }
        assertTrue(source.contains("first.course.courseName"))
        assertTrue(source.contains("first.course.room"))
        assertTrue(source.contains("NotificationCopy.firstClass(courseName, first.startTime, first.course.room)"))
        assertTrue(source.contains("NotificationCopy.beforeClassPreview("))
        assertTrue(source.contains("context, minutes, next.startTime, next.course.room, surface"))
        assertFalse(source.contains("next.course.teacher"))
    }

    @Test
    fun `preview follows live switch system version and promotion permission including return from settings`() {
        assertTrue(source.contains("BeforeClassNotificationPolicy.select(Build.VERSION.SDK_INT, fluidEnabled, promotionAllowed)"))
        assertTrue(source.contains("buildBeforeClassPreviewText(context, it, beforeClassMinutes, previewSurface)"))
        assertTrue(source.contains("context, beforeClassMinutes, \"10:00\", \"A101\", previewSurface"))
        assertTrue(source.contains("event == Lifecycle.Event.ON_RESUME"))
        assertTrue(source.contains("promotionAllowed = BeforeClassNotificationPolicy.promotionAllowed(context)"))
    }
}
