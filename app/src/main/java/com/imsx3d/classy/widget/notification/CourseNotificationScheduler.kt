package com.imsx3d.classy.widget.notification

import androidx.compose.ui.graphics.toArgb
import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import com.imsx3d.classy.data.StudioCommitGate
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.imsx3d.classy.MainActivity
import com.imsx3d.classy.R
import com.imsx3d.classy.SleepyApp
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import com.imsx3d.classy.util.AppPrefs
import com.imsx3d.classy.util.DateUtils
import com.imsx3d.classy.util.ScheduleMoment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class CourseNotificationScheduler(
    private val context: Context,
    internal val postClassDelayMillis: () -> Long = { AppPrefs.getAfterStartMinutes(context) * 60_000L },
) {

    companion object {
        internal val schedulingMutex = Mutex()
        private val schedulingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        internal fun alarmPrefs(context: Context) = context.getSharedPreferences("course_alarm_registry", Context.MODE_PRIVATE)
        const val CHANNEL_DAILY = "sleepy_daily"
        const val CHANNEL_BEFORE_CLASS = "sleepy_before_class"
        const val CHANNEL_FLUID = "sleepy_fluid_v2"

        private const val RC_DAILY = 1
        private const val RC_BEFORE_CLASS_SCHEDULER = 2
        private const val RC_TOMORROW_DAILY = 3
        private const val RC_BEFORE_CLASS_BASE = 100

        const val NOTIFY_DAILY = 1001
        const val NOTIFY_TOMORROW_DAILY = 1002
        const val NOTIFY_BANNER = 2001
        const val NOTIFY_LIVE_FALLBACK = 2002
        const val NOTIFY_BEFORE_CLASS_BASE = 2000
    }

    private val editDebouncer = ReminderDebouncer(schedulingScope) {
        try {
            reschedule()
            refreshVisibleSummaries()
        }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { android.util.Log.e("CourseScheduler", "Deferred reschedule failed", e) }
    }

    fun requestReschedule() = editDebouncer.request()

    private suspend fun refreshVisibleSummaries() {
        if (!hasNotifPermission(context) || !AppPrefs.isReminderEnabled(context) ||
            !AppPrefs.isDailyReminderEnabled(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val today = LocalDate.now()
        for (item in manager.activeNotifications) {
            if (item.tag != null || item.notification.channelId != CHANNEL_DAILY) continue
            val tomorrow = when (item.id) {
                NOTIFY_DAILY -> false
                NOTIFY_TOMORROW_DAILY -> true
                else -> continue
            }
            val posted = java.time.Instant.ofEpochMilli(item.postTime).atZone(ZoneId.systemDefault()).toLocalDate()
            if (posted != today) {
                manager.cancel(item.id)
                continue
            }
            val enabled = if (tomorrow) AppPrefs.isTomorrowReminderEnabled(context) else AppPrefs.isTodayReminderEnabled(context)
            if (enabled) {
                sendScheduleSummary(context, if (tomorrow) today.plusDays(1) else today, tomorrow, item.postTime)
            }
        }
    }

    fun scheduleAll() = schedulingScope.launch {
        try { reschedule() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { android.util.Log.e("CourseScheduler", "Reschedule failed", e) }
    }

    suspend fun reschedule() = StudioCommitGate.read { rescheduleInsideGate() }
    private suspend fun rescheduleInsideGate() = schedulingMutex.withLock {
        ReminderDeliveryLog.beforeReschedule(context)
        SleepyApp.get().repository.readConsistently {
            createChannels()
            cancelAllLocked()
            val prefs = context.applicationContext
            if (AppPrefs.isReminderEnabled(prefs)) {
                if (AppPrefs.isDailyReminderEnabled(prefs)) {
                    if (AppPrefs.isTodayReminderEnabled(prefs)) scheduleDaily()
                    if (AppPrefs.isTomorrowReminderEnabled(prefs)) scheduleTomorrowReminder()
                }
                if (BeforeClassNotificationPolicy.enabled(prefs)) {
                    scheduleBeforeClassDaily()
                    ensureActiveFluidCloudLocked()
                }
            }
        }
        ReminderDeliveryLog.afterReschedule(context)
    }

    suspend fun cancelAll() = StudioCommitGate.read {
        schedulingMutex.withLock { ReminderDeliveryLog.observeGates(context); cancelAllLocked() }
    }

    private suspend fun cancelAllLocked() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        alarmManager.cancel(buildPendingIntent(RC_DAILY, DailyNotifyReceiver::class.java))
        alarmManager.cancel(buildPendingIntent(RC_TOMORROW_DAILY, TomorrowNotifyReceiver::class.java))

        alarmManager.cancel(buildPendingIntent(RC_BEFORE_CLASS_SCHEDULER, BeforeClassScheduleReceiver::class.java))

        val prefs = alarmPrefs(context)
        prefs.getStringSet("occurrences", emptySet()).orEmpty().forEach { key ->
            alarmManager.cancel(occurrencePendingIntent(key))
        }
        val recorded = prefs.getStringSet("ids", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }
        val current = SleepyApp.get().repository.getAllCourses().map { it.id.toInt() }
        cancelCourseAlarmIds(alarmManager, (recorded + current).distinct())
        check(prefs.edit().putStringSet("occurrences", emptySet()).putStringSet("ids", emptySet())
            .putString("generation", java.util.UUID.randomUUID().toString()).commit())
        NotificationManagerCompat.from(context).apply {
            cancel(NOTIFY_BEFORE_CLASS_BASE)
            cancel(NOTIFY_BANNER)
            cancel(NOTIFY_LIVE_FALLBACK)
            if (!AppPrefs.isReminderEnabled(context) || !AppPrefs.isDailyReminderEnabled(context) ||
                !AppPrefs.isTodayReminderEnabled(context)) cancel(NOTIFY_DAILY)
            if (!AppPrefs.isReminderEnabled(context) || !AppPrefs.isDailyReminderEnabled(context) ||
                !AppPrefs.isTomorrowReminderEnabled(context)) cancel(NOTIFY_TOMORROW_DAILY)
        }
        FluidCloudService.requestStop()
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.notification.channelId in setOf(CHANNEL_BEFORE_CLASS, CHANNEL_FLUID) }
            .forEach { context.getSystemService(NotificationManager::class.java).cancel(it.tag, it.id) }
    }

    fun cancelCourseAlarms(courseIds: List<Long>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelCourseAlarmIds(alarmManager, courseIds.map { it.toInt() })
        val ids = courseIds.toSet()
        alarmPrefs(context).getStringSet("occurrences", emptySet()).orEmpty()
            .filter { ReminderWindow.courseId(it) in ids }
            .forEach { alarmManager.cancel(occurrencePendingIntent(it)) }
    }

    private fun cancelCourseAlarmIds(alarmManager: AlarmManager, courseIds: List<Int>) {
        for (cid in courseIds) {
            try {
                alarmManager.cancel(buildPendingIntent(RC_BEFORE_CLASS_BASE + cid, BeforeClassNotifyReceiver::class.java))
            } catch (_: Exception) {}
        }
    }

    private fun occurrencePendingIntent(key: String, payload: Intent? = null): PendingIntent {
        val intent = payload ?: Intent(context, BeforeClassNotifyReceiver::class.java)
        intent.data = android.net.Uri.parse("classy-alarm://${context.packageName}/$key")
        return PendingIntent.getBroadcast(context, RC_BEFORE_CLASS_BASE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }


    private fun scheduleDaily() {
        scheduleDailyAlarm(
            timeStr = AppPrefs.getDailyReminderTime(context),
            fallbackHour = 7,
            fallbackMinute = 0,
            pending = buildPendingIntent(RC_DAILY, DailyNotifyReceiver::class.java),
            kind = ReminderKind.Today
        )
    }

    private fun scheduleTomorrowReminder() {
        scheduleDailyAlarm(
            timeStr = AppPrefs.getTomorrowReminderTime(context),
            fallbackHour = 22,
            fallbackMinute = 0,
            pending = buildPendingIntent(RC_TOMORROW_DAILY, TomorrowNotifyReceiver::class.java),
            kind = ReminderKind.Tomorrow
        )
    }

    private fun scheduleDailyAlarm(
        timeStr: String,
        fallbackHour: Int,
        fallbackMinute: Int,
        pending: PendingIntent,
        kind: ReminderKind
    ) {
        val parts = timeStr.split(":")
        val hour = (parts.getOrNull(0)?.toIntOrNull() ?: fallbackHour).coerceIn(0, 23)
        val minute = (parts.getOrNull(1)?.toIntOrNull() ?: fallbackMinute).coerceIn(0, 59)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val target = LocalTime.of(hour, minute)
        var next = LocalDate.now().atTime(target)
        if (!LocalTime.now().isBefore(target)) next = next.plusDays(1)
        val epoch = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        setReminderAlarm(alarmManager, epoch, pending)
        ReminderDeliveryLog.scheduled(context, kind, epoch)
    }


    private suspend fun scheduleBeforeClassDaily() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = buildPendingIntent(RC_BEFORE_CLASS_SCHEDULER, BeforeClassScheduleReceiver::class.java)

        val target = LocalTime.of(0, 5)
        var next = LocalDate.now().atTime(target)
        if (LocalTime.now().isAfter(target)) next = next.plusDays(1)
        val epoch = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        setReminderAlarm(alarmManager, epoch, pending)

        scheduleTodayBeforeClassAlarmsLocked()
    }

    suspend fun scheduleTodayBeforeClassAlarms() = reschedule()

    private suspend fun scheduleTodayBeforeClassAlarmsLocked() {
        val app = context.applicationContext
        android.util.Log.d("CourseScheduler", "scheduleToday start enabled=${BeforeClassNotificationPolicy.enabled(app)} minutes=${AppPrefs.getBeforeClassMinutes(app)}")
        if (!BeforeClassNotificationPolicy.enabled(app)) return
        val minutes = AppPrefs.getBeforeClassMinutes(app)
        val firstDate = LocalDate.now()
        val table = resolveCurrentTable() ?: return
        val allCourses = SleepyApp.get().repository.getCourses(table.id)
        for (today in ReminderWindow.dates(firstDate)) {
            val courses = com.imsx3d.classy.widget.HolidayTransferHelper.coursesOn(
                app, table, today, allCourses
            )

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val now = System.currentTimeMillis()
            courses.forEachIndexed { index, course ->
                val lesson = ScheduleMoment.lesson(course, table.timeJson) ?: return@forEachIndexed
                val h = lesson.start.hour
                val m = lesson.start.minute
                val classStart = today.atTime(lesson.start)
                val notifyTime = classStart.minusMinutes(minutes.toLong())
                val epoch = notifyTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

                android.util.Log.d("CourseScheduler", "course=${course.id} start=$classStart notify=$notifyTime epoch=$epoch now=$now")
                if (epoch <= now) {
                    android.util.Log.d("CourseScheduler", "skip past alarm course=${course.id}")
                    return@forEachIndexed
                }

                val registry = alarmPrefs(context)
                val key = ReminderWindow.key(course.id, today)
                val ids = registry.getStringSet("occurrences", emptySet()).orEmpty() + key
                check(registry.edit().putStringSet("occurrences", ids).commit())
                val intent = Intent(context, BeforeClassNotifyReceiver::class.java).apply {
                    putExtra("courseId", course.id)
                    putExtra("generation", registry.getString("generation", ""))
                    putExtra("courseName", course.courseName)
                    putExtra("room", course.room)
                    putExtra("teacher", course.teacher)
                    putExtra("startTime", String.format("%02d:%02d", h, m))
                    putExtra("notifyEpoch", epoch)
                    putExtra("classEpoch", classStart.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                }
                val pending = occurrencePendingIntent(key, intent)

                setReminderAlarm(alarmManager, epoch, pending)
                ReminderDeliveryLog.scheduled(context, ReminderKind.BeforeClass, epoch, course.id.toString())
            }
        }
    }

    suspend fun ensureActiveFluidCloud() = StudioCommitGate.read { ensureActiveFluidCloudInsideGate() }
    private suspend fun ensureActiveFluidCloudInsideGate() = schedulingMutex.withLock {
        SleepyApp.get().repository.readConsistently { ensureActiveFluidCloudLocked() }
    }

    private suspend fun ensureActiveFluidCloudLocked() {
        val app = context.applicationContext
        if (!CourseNotificationDelivery.allowed(app)) return
        val minutes = AppPrefs.getBeforeClassMinutes(app)
        val table = resolveCurrentTable() ?: return
        val now = System.currentTimeMillis()
        val allCourses = SleepyApp.get().repository.getCourses(table.id)
        for (offset in 0L..1L) {
            val date = LocalDate.now().plusDays(offset)
            for (course in com.imsx3d.classy.widget.HolidayTransferHelper.coursesOn(app, table, date, allCourses)) {
                val state = courseNotificationState(app, course, table, allCourses, date, now, minutes,
                    postClassDelayMillis()) ?: continue
                if (now >= state.notifyEpoch && state.isActive) {
                    val active = app.getSystemService(NotificationManager::class.java).activeNotifications
                        .any { it.id == state.notificationId }
                    if (BeforeClassNotificationPolicy.surface(app) == BeforeClassNotificationPolicy.Surface.LiveCard || !active)
                        CourseNotificationDelivery.deliver(app, state)
                }
            }
        }
    }

    internal fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        val localized = notificationLocaleContext(context)
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL_DAILY,
            localized.getString(R.string.notif_channel_daily),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = context.getString(R.string.notif_channel_daily_desc) })
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL_BEFORE_CLASS,
            localized.getString(R.string.notif_channel_before_class),
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = context.getString(R.string.notif_channel_before_class_desc) })
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL_FLUID,
            localized.getString(R.string.notif_channel_fluid),
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = context.getString(R.string.notif_channel_fluid_desc) })
    }


    @Suppress("UNCHECKED_CAST")
    private fun buildPendingIntent(rc: Int, cls: Class<out BroadcastReceiver>): PendingIntent =
        PendingIntent.getBroadcast(
            context, rc, Intent(context, cls),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun setReminderAlarm(am: AlarmManager, epoch: Long, pi: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, epoch, pi)
                return
            }
        } catch (_: SecurityException) { }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, epoch, pi)
    }

    suspend fun rearmSummary(tomorrow: Boolean) = StudioCommitGate.read { rearmSummaryInsideGate(tomorrow) }
    private suspend fun rearmSummaryInsideGate(tomorrow: Boolean) = schedulingMutex.withLock {
        createChannels()
        if (AppPrefs.isReminderEnabled(context) && AppPrefs.isDailyReminderEnabled(context)) {
            if (tomorrow && AppPrefs.isTomorrowReminderEnabled(context)) scheduleTomorrowReminder()
            if (!tomorrow && AppPrefs.isTodayReminderEnabled(context)) scheduleDaily()
        }
    }

    private suspend fun resolveCurrentTable(): TimeTableEntity? {
        return com.imsx3d.classy.widget.WidgetTableResolver.resolveCurrentTable()
    }
}


class DailyNotifyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderDeliveryLog.arrived(context, ReminderKind.Today)
        if (!AppPrefs.isReminderEnabled(context) ||
            !AppPrefs.isDailyReminderEnabled(context) ||
            !AppPrefs.isTodayReminderEnabled(context)
        ) return

        runAsync {
            SleepyApp.get().notificationScheduler.rearmSummary(tomorrow = false)
            if (hasNotifPermission(context)) sendScheduleSummary(
                context = context,
                targetDate = LocalDate.now(),
                isTomorrowPreview = false
            )
        }
    }
}

class TomorrowNotifyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderDeliveryLog.arrived(context, ReminderKind.Tomorrow)
        if (!AppPrefs.isReminderEnabled(context) ||
            !AppPrefs.isDailyReminderEnabled(context) ||
            !AppPrefs.isTomorrowReminderEnabled(context)
        ) return

        runAsync {
            SleepyApp.get().notificationScheduler.rearmSummary(tomorrow = true)
            if (hasNotifPermission(context)) sendScheduleSummary(
                context = context,
                targetDate = LocalDate.now().plusDays(1),
                isTomorrowPreview = true
            )
        }
    }
}

private suspend fun sendScheduleSummary(
    context: Context,
    targetDate: LocalDate,
    isTomorrowPreview: Boolean,
    updatePostTime: Long? = null
) = SleepyApp.get().repository.readConsistently {
    val table = com.imsx3d.classy.widget.WidgetTableResolver.resolveCurrentTable()
    val dayOfMonth = targetDate.dayOfMonth
    val courses = if (table == null) emptyList() else
        com.imsx3d.classy.widget.HolidayTransferHelper.coursesOn(
            context.applicationContext, table, targetDate, SleepyApp.get().repository.getCourses(table.id)
        )

    val title: String
    val text: String
    if (courses.isEmpty()) {
        title = context.getString(
            if (isTomorrowPreview) R.string.notif_tomorrow_title_no_course else R.string.notif_daily_title_no_course,
            dayOfMonth
        )
        text = context.getString(
            if (isTomorrowPreview) R.string.notif_tomorrow_text_no_course
            else R.string.notif_daily_text_no_course
        )
    } else {
        title = context.getString(
            if (isTomorrowPreview) R.string.notif_tomorrow_title else R.string.notif_daily_title,
            dayOfMonth,
            courses.size
        )
        val first = courses.first()
        val firstTime = getCourseStartTime(first, requireNotNull(table))
        text = NotificationCopy.firstClass(first.courseName, firstTime, first.room)
    }

    val id = if (isTomorrowPreview) CourseNotificationScheduler.NOTIFY_TOMORROW_DAILY
        else CourseNotificationScheduler.NOTIFY_DAILY
    if (updatePostTime != null) {
        val current = context.getSystemService(NotificationManager::class.java).activeNotifications
            .firstOrNull { it.id == id && it.tag == null && it.postTime == updatePostTime }
            ?: return@readConsistently
        val extras = current.notification.extras
        if (extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() == title &&
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() == text) return@readConsistently
    }
    val notif = NotificationCompat.Builder(context, CourseNotificationScheduler.CHANNEL_DAILY)
        .apply { if (updatePostTime != null) setSilent(true).setOnlyAlertOnce(true).setWhen(updatePostTime) }
        .setSmallIcon(R.drawable.ic_classy_notification)
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setContentIntent(openAppIntent(context))
        .setAutoCancel(true)
        .build()

    if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
        NotificationManagerCompat.from(context).notify(id, notif)
    }
}

class BeforeClassScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!AppPrefs.isReminderEnabled(context) || !BeforeClassNotificationPolicy.enabled(context)) return
        runAsync { SleepyApp.get().notificationScheduler.reschedule() }
    }
}

class BeforeClassNotifyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderDeliveryLog.arrived(context, ReminderKind.BeforeClass, intent.getLongExtra("notifyEpoch", -1L), intent.getLongExtra("courseId", -1L).toString())
        runAsync {
            StudioCommitGate.read { CourseNotificationScheduler.schedulingMutex.withLock {
                SleepyApp.get().repository.readConsistently {
                    if (!CourseNotificationDelivery.allowed(context)) return@readConsistently
                    val generation = intent.getStringExtra("generation") ?: return@readConsistently
                    if (generation != CourseNotificationScheduler.alarmPrefs(context).getString("generation", null)) return@readConsistently
                    val repo = SleepyApp.get().repository
                    val course = repo.getCourse(intent.getLongExtra("courseId", -1L)) ?: return@readConsistently
                    val table = com.imsx3d.classy.widget.WidgetTableResolver.resolveCurrentTable() ?: return@readConsistently
                    if (course.tableId != table.id) return@readConsistently
                    val expectedEpoch = intent.getLongExtra("classEpoch", -1L)
                    if (expectedEpoch <= 0L) return@readConsistently
                    val date = ReminderWindow.classDate(expectedEpoch, ZoneId.systemDefault())
                    if (com.imsx3d.classy.widget.HolidayTransferHelper.coursesOn(context, table, date, listOf(course)).isEmpty())
                        return@readConsistently
                    val state = courseNotificationState(context, course, table, repo.getCourses(table.id), date,
                        System.currentTimeMillis(), AppPrefs.getBeforeClassMinutes(context),
                        SleepyApp.get().notificationScheduler.postClassDelayMillis()) ?: return@readConsistently
                    if (state.classEpoch != expectedEpoch || state.notifyEpoch != intent.getLongExtra("notifyEpoch", -1L) ||
                        state.nowEpoch < state.notifyEpoch || !state.isActive) return@readConsistently
                    CourseNotificationDelivery.deliver(context, state)
                }
            } }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_TIME_CHANGED || intent.action == Intent.ACTION_TIMEZONE_CHANGED)
            ReminderDeliveryLog.clockChanged(context)
        if (intent.action == Intent.ACTION_BOOT_COMPLETED
            || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
            || intent.action == Intent.ACTION_TIME_CHANGED
            || intent.action == Intent.ACTION_TIMEZONE_CHANGED
            || intent.action == Intent.ACTION_DATE_CHANGED
            || intent.action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED) {
            val appContext = context.applicationContext
            runAsync {
                SleepyApp.get().notificationScheduler.reschedule()
                com.imsx3d.classy.widget.WidgetUpdater.notifyDataChanged(appContext)
            }
        }
    }
}


private fun hasNotifPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

private fun openAppIntent(context: Context): PendingIntent =
    PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SCHEDULE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

private fun getCourseStartTime(course: CourseEntity, table: TimeTableEntity): String =
    ScheduleMoment.lesson(course, table.timeJson)?.start
        ?.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")).orEmpty()

internal fun courseNotificationState(context: Context, course: CourseEntity, table: TimeTableEntity,
    allCourses: List<CourseEntity>, date: LocalDate, now: Long, minutes: Int,
    postClassDelayMillis: Long = 0L): CourseLiveCardState? {
    val lesson = ScheduleMoment.lesson(course, table.timeJson) ?: return null
    val zone = ZoneId.systemDefault()
    val epoch = date.atTime(lesson.start).atZone(zone).toInstant().toEpochMilli()
    val endEpoch = date.atTime(lesson.end).atZone(zone).toInstant().toEpochMilli()
    val isSystemDark = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    val dark = AppPrefs.isDarkMode(context, isSystemDark)
    val colors = com.imsx3d.classy.util.CourseColorUtil
    val slot = colors.slotsFor(allCourses)[colors.colorSeed(course)]
    val group = allCourses.filter { it.groupId == course.groupId }
    val neutral = androidx.compose.ui.graphics.Color(if (dark) 0xFF24252B else 0xFFF0F2F6)
    val source = colors.pickCourseColorComposeWithGroupRows(course, group, dark, neutral, false, slot)
    val accent = colors.pickAccentComposeWithGroupRows(course, group, dark, source, false, slot)
    return CourseLiveCardState(course.courseName, course.room, "", lesson.start.toString(),
        epoch - minutes * 60_000L, epoch, now,
        notificationId = BeforeClassNotificationPolicy.notificationId(course.id, epoch),
        accentArgb = accent.toArgb(), endEpoch = endEpoch, postClassDelayMillis = postClassDelayMillis)
}

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try { withTimeout(9_000) { block() } }
        catch (e: Exception) { android.util.Log.e("CourseReceiver", "Broadcast work failed", e) }
        finally { pending.finish() }
    }
}
