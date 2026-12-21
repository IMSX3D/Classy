package com.imsx3d.classy.widget.notification

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.imsx3d.classy.util.AppPrefs
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

internal object ReminderDeliveryLog {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("reminder_delivery_log", Context.MODE_PRIVATE)
    private fun environment(c: Context): ReminderEnvironment {
        val p = prefs(c)
        val enabled = buildSet {
            if (AppPrefs.isReminderEnabled(c)) {
                if (AppPrefs.isDailyReminderEnabled(c)) {
                    if (AppPrefs.isTodayReminderEnabled(c)) add(ReminderKind.Today)
                    if (AppPrefs.isTomorrowReminderEnabled(c)) add(ReminderKind.Tomorrow)
                }
                if (BeforeClassNotificationPolicy.enabled(c)) add(ReminderKind.BeforeClass)
            }
        }
        return ReminderEnvironment(System.currentTimeMillis(), SystemClock.elapsedRealtime(),
            Settings.Global.getInt(c.contentResolver, Settings.Global.BOOT_COUNT, -1),
            ZoneId.systemDefault().id, p.getInt("clock_revision", 0), enabled,
            NotificationManagerCompat.from(c).areNotificationsEnabled(),
            Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
            LocalDate.now().toString())
    }
    private fun channelAllowed(c: Context, k: ReminderKind): Boolean {
        val id = if (k != ReminderKind.BeforeClass) CourseNotificationScheduler.CHANNEL_DAILY
            else if (BeforeClassNotificationPolicy.surface(c) == BeforeClassNotificationPolicy.Surface.LiveCard)
                CourseNotificationScheduler.CHANNEL_FLUID else CourseNotificationScheduler.CHANNEL_BEFORE_CLASS
        return c.getSystemService(NotificationManager::class.java).getNotificationChannel(id)?.importance != NotificationManager.IMPORTANCE_NONE
    }
    private fun load(c: Context): List<ReminderReceipt> {
        val a = JSONArray(prefs(c).getString("receipts", "[]"))
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            ReminderReceipt(o.getString("id"), ReminderKind.valueOf(o.getString("kind")), o.getLong("due"),
                o.getString("reference"), o.getLong("wall"), o.getLong("elapsed"), o.getInt("boot"),
                o.getString("zone"), o.getInt("clock"), o.getLong("generation"), o.getBoolean("allowed"),
                if (o.has("arrived")) o.getLong("arrived") else null, o.optBoolean("suppressed"), o.optBoolean("reported"))
        }
    }
    private fun store(c: Context, rows: List<ReminderReceipt>) {
        val a = JSONArray()
        rows.filter { it.dueMs >= System.currentTimeMillis() - 14L * 86_400_000 }.takeLast(512).forEach { r ->
            a.put(JSONObject().put("id", r.id).put("kind", r.kind.name).put("due", r.dueMs)
                .put("reference", r.reference).put("wall", r.scheduledWallMs).put("elapsed", r.scheduledElapsedMs)
                .put("boot", r.bootCount).put("zone", r.zone).put("clock", r.clockRevision).put("generation", r.generation)
                .put("allowed", r.gatesAllowed).put("arrived", r.arrivedMs).put("suppressed", r.suppressed).put("reported", r.reported))
        }
        prefs(c).edit().putString("receipts", a.toString()).commit()
    }
    private inline fun <T> guarded(fallback: T, block: () -> T): T = try { block() }
        catch (e: Exception) { android.util.Log.e("ReminderReceipts", "Receipt journal unavailable", e); fallback }

    @Synchronized fun beforeReschedule(c: Context) = guarded(Unit) {
        observeGates(c)
        prefs(c).edit().putLong("generation", prefs(c).getLong("generation", 0) + 1).commit()
    }
    @Synchronized fun afterReschedule(c: Context) = guarded(Unit) {
        val generation = prefs(c).getLong("generation", 0)
        val now = System.currentTimeMillis()
        store(c, load(c).map { if (it.dueMs > now && it.generation != generation) it.copy(suppressed = true) else it })
    }
    @Synchronized fun scheduled(c: Context, kind: ReminderKind, epoch: Long, reference: String = "") = guarded(Unit) {
        com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.REMINDER,
            com.imsx3d.classy.diagnostics.DiagnosticField.KIND to when(kind) { ReminderKind.BeforeClass -> "before_class"; ReminderKind.Today -> "today"; ReminderKind.Tomorrow -> "tomorrow" },
            com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to "scheduled",
            com.imsx3d.classy.diagnostics.DiagnosticField.TIME_MS to epoch)
        val e = environment(c)
        val id = "${kind.name}:$reference:$epoch"
        val rows = load(c)
        val prior = rows.firstOrNull { it.id == id }
        val receipt = ReminderReceipt(id, kind, epoch, reference, e.wallMs, e.elapsedMs, e.bootCount,
            e.zone, e.clockRevision, prefs(c).getLong("generation", 0),
            kind in e.enabled && e.notifications && e.exactAlarms && channelAllowed(c, kind),
            arrivedMs = prior?.arrivedMs, reported = prior?.reported ?: false)
        store(c, rows.filterNot { it.id == id } + receipt)
    }
    @Synchronized fun arrived(c: Context, kind: ReminderKind, epoch: Long? = null, reference: String = "") = guarded(Unit) {
        val now = System.currentTimeMillis()
        val rows = load(c)
        val actual = rows.filter { it.kind == kind && it.arrivedMs == null &&
            (epoch?.let { due -> it.dueMs == due && it.reference == reference } ?: (it.dueMs <= now + 1000)) }
            .maxByOrNull { it.dueMs }
        com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.REMINDER,
            com.imsx3d.classy.diagnostics.DiagnosticField.KIND to when(kind) { ReminderKind.BeforeClass -> "before_class"; ReminderKind.Today -> "today"; ReminderKind.Tomorrow -> "tomorrow" },
            com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to "delivered",
            com.imsx3d.classy.diagnostics.DiagnosticField.TIME_MS to (actual?.dueMs ?: epoch ?: now),
            com.imsx3d.classy.diagnostics.DiagnosticField.ACTUAL_TIME_MS to now)
        if (actual != null) store(c, rows.map { if (it.id == actual.id) it.copy(arrivedMs = now) else it })
    }
    @Synchronized fun observeGates(c: Context) = guarded(Unit) {
        com.imsx3d.classy.diagnostics.DiagnosticReminderGates.observe(c)
        val e = environment(c)
        val rows = load(c).map { r ->
            if (r.arrivedMs == null && (r.kind !in e.enabled || !e.notifications || !e.exactAlarms || !channelAllowed(c, r.kind)))
                r.copy(suppressed = true) else r
        }
        store(c, rows)
        val candidate = rows.filter { channelAllowed(c, it.kind) }.firstOrNull { ReminderDeliveryPolicy.missing(it, e) }
        prefs(c).edit().putString("due_before_reschedule", candidate?.id).commit()
    }
    @Synchronized fun clockChanged(c: Context) = guarded(Unit) {
        prefs(c).edit().putInt("clock_revision", prefs(c).getInt("clock_revision", 0) + 1).commit()
    }
    @Synchronized fun claimMissed(c: Context): ReminderReceipt? = guarded(null) {
        val e = environment(c)
        val rows = load(c)
        val r = ReminderDeliveryPolicy.next(rows.filter { channelAllowed(c, it.kind) }, e, prefs(c).getString("last_prompt_day", null))
            ?: return@guarded null
        com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.REMINDER,
            com.imsx3d.classy.diagnostics.DiagnosticField.KIND to when(r.kind) { ReminderKind.BeforeClass -> "before_class"; ReminderKind.Today -> "today"; ReminderKind.Tomorrow -> "tomorrow" },
            com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to "failure",
            com.imsx3d.classy.diagnostics.DiagnosticField.REASON to "unknown",
            com.imsx3d.classy.diagnostics.DiagnosticField.TIME_MS to r.dueMs)
        store(c, ReminderDeliveryPolicy.reportThrough(rows, r))
        prefs(c).edit().putString("last_prompt_day", e.day).putBoolean("vivo_configured", false).commit()
        r
    }
    fun vivoConfigured(c: Context) = prefs(c).getBoolean("vivo_configured", false)
    fun confirmVivoConfigured(c: Context) { prefs(c).edit().putBoolean("vivo_configured", true).apply() }
    @Synchronized fun claimSetup(c: Context, manualEnable: Boolean = false): Boolean = guarded(false) {
        if (!ReminderDeliveryPolicy.isVivo(Build.MANUFACTURER, Build.BRAND) || vivoConfigured(c)) return@guarded false
        if (!manualEnable && prefs(c).getBoolean("setup_seen", false)) return@guarded false
        prefs(c).edit().putBoolean("setup_seen", true).commit()
        true
    }
}
