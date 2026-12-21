package com.imsx3d.classy.ui

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.platform.app.InstrumentationRegistry
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.widget.notification.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ReminderDeliveryTest {
    @Test fun recoverInterruptedFixture() = runBlocking(Dispatchers.IO) {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("recoverDelivery") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(android.os.Build.MODEL.contains("sdk_gphone") || isolatedTablet(context))
        val app = SleepyApp.get()
        val tables = app.repository.getAllTables()
        check(tables.all { it.name == "Delivery fixture" })
        check(tables.all { table -> app.repository.getCourses(table.id).all { it.groupId == "delivery" } })
        AppPrefs.setReminderEnabled(context, false)
        app.notificationScheduler.cancelAll()
        tables.forEach { app.repository.deleteTable(it.id) }
    }

    @Test fun realDeliveryAndSingleBeforeClassSurface() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(android.os.Build.MODEL.contains("sdk_gphone") || isolatedTablet(context))
        val foreground = isolatedTablet(context)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        if (foreground) {
            instrumentation.uiAutomation.executeShellCommand(
                "am start -W -n ${context.packageName}/com.imsx3d.classy.MainActivity"
            ).use { command ->
                java.io.FileInputStream(command.fileDescriptor).use { it.readBytes() }
            }
        }
        try {
            runDeliveryChecks()
        } finally {
            if (foreground) instrumentation.runOnMainSync {
                ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .filterIsInstance<com.imsx3d.classy.MainActivity>().forEach { it.finish() }
            }
        }
    }

    private fun runDeliveryChecks() = runBlocking(Dispatchers.IO) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = SleepyApp.get()
        org.junit.Assume.assumeTrue(android.os.Build.MODEL.contains("sdk_gphone") || isolatedTablet(context))
        org.junit.Assume.assumeTrue(app.repository.getAllTables().isEmpty())
        val courseOnly = isolatedTablet(context) &&
            InstrumentationRegistry.getArguments().getString("courseOnly") == "true"
        val prefs = context.getSharedPreferences("sleepy_prefs", Context.MODE_PRIVATE)
        val old = prefs.all.toMap()
        val nm = context.getSystemService(NotificationManager::class.java)
        fun stage(value: String) {
            java.io.File(context.filesDir, "delivery-778-stage.txt").appendText("${System.currentTimeMillis()} $value\n")
        }
        var tableId = 0L
        try {
            stage("configure")
            AppPrefs.setReminderEnabled(context, true)
            AppPrefs.setDailyReminderEnabled(context, !courseOnly)
            AppPrefs.setTodayReminderEnabled(context, true)
            AppPrefs.setTomorrowReminderEnabled(context, true)
            BeforeClassNotificationPolicy.setEnabled(context, true)
            AppPrefs.setBeforeClassMinutes(context, 1)
            val today = LocalDate.now()
            tableId = app.repository.insertTable(TimeTableEntity(name = "Delivery fixture", startDate = today.with(java.time.DayOfWeek.MONDAY).toString(), isDefault = true))
            stage("table-created")
            app.notificationScheduler.reschedule()
            stage("initial-reschedule")
            nm.cancelAll()
            stage("notifications-cleared")
            if (!courseOnly) for ((rc, receiver, id) in listOf(Triple(991, DailyNotifyReceiver::class.java, 1001), Triple(992, TomorrowNotifyReceiver::class.java, 1002))) {
                val pi = PendingIntent.getBroadcast(context, rc, Intent(context, receiver), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                stage("summary-$id-pending")
                context.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 1500, pi)
                stage("summary-$id-alarm")
                awaitNotification(nm, id)
                stage("summary-$id")
            }
            for (live in listOf(false, true)) {
                stage("live-$live-start")
                prefs.edit().putBoolean(AppPrefs.KEY_BEFORE_CLASS_BANNER, false).commit()
                BeforeClassNotificationPolicy.setLiveEnabled(context, live)
                val classStart = LocalTime.now().plusMinutes(2).withSecond(0).withNano(0)
                check(classStart.isAfter(LocalTime.now()))
                val epoch = today.atTime(classStart).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val courseId = app.repository.insertCourse(CourseEntity(groupId = "delivery", tableId = tableId,
                    courseName = "Notification fixture", room = "R101", teacher = "Hidden teacher",
                    day = today.dayOfWeek.value, startNode = 1, step = 1, startWeek = 1, endWeek = 20,
                    ownTime = true, startTime = classStart.toString(),
                    endTime = classStart.plusMinutes(40).toString(), color = "#123456"))
                val expectedId = BeforeClassNotificationPolicy.notificationId(courseId, epoch)
                app.notificationScheduler.reschedule()
                val registry = context.getSharedPreferences("course_alarm_registry", 0)
                assertTrue(registry.getStringSet("occurrences", emptySet()).orEmpty().any { it.startsWith("$courseId/") })
                assertTrue("Alarm must still be future", epoch - 60_000 > System.currentTimeMillis())
                awaitNotification(nm, expectedId, 90_000)
                delay(600)
                val courseNotifications = beforeClassNotifications(nm)
                assertEquals("live=$live", 1, courseNotifications.size)
                val notification = courseNotifications.single().notification
                val expectedLive = BeforeClassNotificationPolicy.surface(context) == BeforeClassNotificationPolicy.Surface.LiveCard
                assertEquals(expectedId, courseNotifications.single().id)
                assertEquals(if (expectedLive) CourseNotificationScheduler.CHANNEL_FLUID else CourseNotificationScheduler.CHANNEL_BEFORE_CLASS,
                    notification.channelId)
                assertEquals(!expectedLive, notification.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
                assertFalse(notification.extras.toString().contains("Hidden teacher"))
                assertTrue(BeforeClassNotificationPolicy.enabled(context))
                assertEquals(live, BeforeClassNotificationPolicy.liveEnabled(context))
                app.notificationScheduler.reschedule()
                awaitNotification(nm, expectedId)
                assertEquals(1, beforeClassNotifications(nm).size)
                BeforeClassNotificationPolicy.setEnabled(context, false)
                app.notificationScheduler.reschedule()
                assertTrue(beforeClassNotifications(nm).isEmpty())
                app.repository.deleteTable(tableId)
                tableId = app.repository.insertTable(TimeTableEntity(name = "Delivery fixture",
                    startDate = today.with(java.time.DayOfWeek.MONDAY).toString(), isDefault = true))
                BeforeClassNotificationPolicy.setEnabled(context, true)
                stage("live-$live-passed")
            }
            val contentIntent = PendingIntent.getActivity(context, 0,
                Intent(context, com.imsx3d.classy.MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val state = CourseLiveCardState("Algebra", "R101", "Teacher", "10:00", 1000, 2000, 1500)
            for (primary in listOf("name", "room", "time")) {
                AppPrefs.setBeforeClassFluidPrimary(context, primary)
                for (vendor in LiveCardVendor.entries) {
                    val notification = VendorLiveCardRenderer.build(context, state, contentIntent,
                        CourseNotificationScheduler.CHANNEL_FLUID, vendor)
                    assertEquals("$vendor $primary", "Algebra",
                        notification.extras.getCharSequence(android.app.Notification.EXTRA_TITLE).toString())
                    assertFalse(notification.extras.toString().contains("Teacher"))
                }
            }
            if (!courseOnly) {
                scheduleShortAlarm(context, DailyNotifyReceiver::class.java)
                scheduleShortAlarm(context, TomorrowNotifyReceiver::class.java)
                awaitNotification(nm, 1001)
                awaitNotification(nm, 1002)
                AppPrefs.setTodayReminderEnabled(context, false)
                app.notificationScheduler.reschedule()
                assertFalse(nm.activeNotifications.any { it.id == 1001 })
                assertTrue(nm.activeNotifications.any { it.id == 1002 })
                AppPrefs.setTomorrowReminderEnabled(context, false)
                app.notificationScheduler.reschedule()
                assertFalse(nm.activeNotifications.any { it.id == 1002 })
                AppPrefs.setTodayReminderEnabled(context, true)
                AppPrefs.setTomorrowReminderEnabled(context, true)
                scheduleShortAlarm(context, DailyNotifyReceiver::class.java)
                scheduleShortAlarm(context, TomorrowNotifyReceiver::class.java)
                awaitNotification(nm, 1001)
                awaitNotification(nm, 1002)
                AppPrefs.setDailyReminderEnabled(context, false)
                app.notificationScheduler.reschedule()
                assertFalse(nm.activeNotifications.any { it.id == 1001 || it.id == 1002 })
                AppPrefs.setDailyReminderEnabled(context, true)
                scheduleShortAlarm(context, DailyNotifyReceiver::class.java)
                awaitNotification(nm, 1001)
            }
            AppPrefs.setReminderEnabled(context, false)
            app.notificationScheduler.reschedule()
            assertTrue(nm.activeNotifications.isEmpty())
        } finally {
            stage("restore")
            AppPrefs.setReminderEnabled(context, false)
            app.notificationScheduler.cancelAll()
            if (tableId != 0L) app.repository.deleteTable(tableId)
            prefs.edit().clear().apply {
                for ((key, value) in old) when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is String -> putString(key, value)
                    is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }.commit()
            app.notificationScheduler.reschedule()
            stage("restored")
        }
    }

    private fun scheduleShortAlarm(context: Context, receiver: Class<out android.content.BroadcastReceiver>) {
        context.getSystemService(NotificationManager::class.java).cancel(
            if (receiver == DailyNotifyReceiver::class.java) 1001 else 1002)
        val pending = PendingIntent.getBroadcast(context, 993, Intent(context, receiver),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        context.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 1500, pending)
    }

    private fun beforeClassNotifications(manager: NotificationManager) = manager.activeNotifications.filter {
        it.notification.channelId in setOf(CourseNotificationScheduler.CHANNEL_FLUID, CourseNotificationScheduler.CHANNEL_BEFORE_CLASS) &&
            it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0
    }

    private fun isolatedTablet(context: Context) = context.packageName == "com.imsx3d.classy.notifyrev.debug" &&
        android.os.Build.MODEL.contains("PA2553") &&
        InstrumentationRegistry.getArguments().getString("isolatedDelivery") == "true"

    private suspend fun awaitNotification(manager: NotificationManager, id: Int, timeout: Long = 12_000) {
        val deadline = System.currentTimeMillis() + timeout
        while (System.currentTimeMillis() < deadline) {
            if (manager.activeNotifications.any { it.id == id }) return
            delay(100)
        }
        fail("Notification $id was not delivered")
    }
}
