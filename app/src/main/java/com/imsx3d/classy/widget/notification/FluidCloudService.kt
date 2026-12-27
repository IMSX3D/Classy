package com.imsx3d.classy.widget.notification

import com.imsx3d.classy.data.StudioCommitGate

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.imsx3d.classy.R

class FluidCloudService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val cards = linkedMapOf<Int, CourseLiveCardState>()
    private var foregroundId: Int? = null
    private val manager get() = getSystemService(NotificationManager::class.java)

    override fun onCreate() { super.onCreate(); current = this }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appearanceToken = intent?.getLongExtra("studioAppearanceToken", StudioCommitGate.token())
            ?: StudioCommitGate.token()
        com.imsx3d.classy.SleepyApp.get().notificationScheduler.createChannels()
        val state = CourseLiveCardState(
            courseName = intent?.getStringExtra("courseName").orEmpty(),
            room = intent?.getStringExtra("room").orEmpty(), teacher = "",
            startTime = intent?.getStringExtra("startTime").orEmpty(),
            notifyEpoch = intent?.getLongExtra("notifyEpoch", 0L) ?: 0L,
            classEpoch = intent?.getLongExtra("classEpoch", 0L) ?: 0L,
            endEpoch = intent?.getLongExtra("endEpoch", 0L) ?: 0L,
            postClassDelayMillis = intent?.getLongExtra("postClassDelayMillis", 0L) ?: 0L,
            nowEpoch = System.currentTimeMillis(), updateSequence = 1,
            notificationId = intent?.getIntExtra("notificationId", CourseNotificationScheduler.NOTIFY_BEFORE_CLASS_BASE)
                ?: CourseNotificationScheduler.NOTIFY_BEFORE_CLASS_BASE,
            accentArgb = if (intent?.hasExtra("accentArgb") == true) intent.getIntExtra("accentArgb", 0) else null,
            appearanceGeneration = appearanceToken
        )
        if (!StudioCommitGate.publishIfCurrent(appearanceToken) {}) {
            if (foregroundId == null) { fulfilPendingStart(state); stopCleanly() }
            else scheduleNext()
            return START_NOT_STICKY
        }
        if (stopRequested || !CourseNotificationDelivery.allowed(this)) {
            fulfilPendingStart(state)
            stopCleanly()
            return START_NOT_STICKY
        }
        if (!state.isActive || state.notifyEpoch <= 0L || state.classEpoch <= state.notifyEpoch) {
            if (foregroundId == null) { fulfilPendingStart(state); stopCleanly() }
            else scheduleNext()
            return START_NOT_STICKY
        }
        cards[state.notificationId] = state.copy(updateSequence = cards[state.notificationId]?.updateSequence ?: 0)
        if (BeforeClassNotificationPolicy.surface(this) != BeforeClassNotificationPolicy.Surface.LiveCard) {
            fulfilPendingStart(state)
            fallBack()
            return START_NOT_STICKY
        }
        try {
            publish(state.notificationId)
            if (foregroundId == null) { fulfilPendingStart(state); stopCleanly() }
            else scheduleNext()
        } catch (e: RuntimeException) {
            android.util.Log.w(TAG, "Live card unavailable", e)
            fulfilPendingStart(state)
            fallBack()
        }
        return START_NOT_STICKY
    }

    private fun fulfilPendingStart(state: CourseLiveCardState) {
        if (foregroundId != null) return
        val placeholder = NotificationCompat.Builder(this, CourseNotificationScheduler.CHANNEL_FLUID)
            .setSmallIcon(R.drawable.ic_classy_notification).setContentTitle(state.courseName)
            .setSilent(true).setOnlyAlertOnce(true).build()
        runCatching { startForeground(state.notificationId, placeholder); foregroundId = state.notificationId }
            .onFailure { android.util.Log.w(TAG, "Foreground start rejected", it) }
    }

    private fun publish(id: Int) {
        val previous = cards[id] ?: return
        val state = previous.copy(nowEpoch = System.currentTimeMillis(),
            updateSequence = if (previous.updateSequence == Int.MAX_VALUE) 1 else previous.updateSequence + 1)
        val appearanceToken = previous.appearanceGeneration
        val notification = VendorLiveCardRenderer.build(this, state,
            CourseNotificationDelivery.contentIntent(this), CourseNotificationScheduler.CHANNEL_FLUID)
        StudioCommitGate.publishIfCurrent(appearanceToken) {
            if (foregroundId == null || foregroundId == id) {
                startForeground(id, notification)
                foregroundId = id
            } else manager.notify(id, notification)
            cards[id] = state
            CourseNotificationDelivery.markAlerted(this, state)
        }
    }

    private val updater = Runnable { update() }
    private fun update() {
        if (stopRequested || !CourseNotificationDelivery.allowed(this)) { stopCleanly(); return }
        if (BeforeClassNotificationPolicy.surface(this) != BeforeClassNotificationPolicy.Surface.LiveCard) {
            fallBack(); return
        }
        val now = System.currentTimeMillis()
        val expired = cards.filterValues { it.visibleUntil <= now }.keys.toList()
        expired.forEach { cards.remove(it) }
        if (cards.isEmpty()) { stopCleanly(); expired.forEach(manager::cancel); return }
        try {
            if (foregroundId in expired) {
                val state = cards.values.first().copy(nowEpoch = now)
                val notification = VendorLiveCardRenderer.build(this, state,
                    CourseNotificationDelivery.contentIntent(this), CourseNotificationScheduler.CHANNEL_FLUID)
                if (!StudioCommitGate.publishIfCurrent(state.appearanceGeneration) {
                    startForeground(state.notificationId, notification)
                    foregroundId = state.notificationId
                    CourseNotificationDelivery.markAlerted(this, state)
                }) {
                    stopCleanly()
                    return
                }
            }
            expired.forEach(manager::cancel)
            cards.keys.toList().forEach(::publish)
        } catch (e: RuntimeException) {
            android.util.Log.w(TAG, "Live update unavailable", e)
            fallBack(); return
        }
        scheduleNext()
    }

    private fun scheduleNext() {
        handler.removeCallbacks(updater)
        cards.values.minOfOrNull { it.nextTransition }?.let { transition ->
            handler.postDelayed(updater, BeforeClassNotificationPolicy.nextUpdateDelay(System.currentTimeMillis(), transition))
        }
    }

    private fun fallBack() {
        val pending = cards.values.toList()
        stopCleanly()
        pending.forEach { state ->
            runCatching { CourseNotificationDelivery.postBanner(this, state.copy(nowEpoch = System.currentTimeMillis())) }
                .onFailure { android.util.Log.w(TAG, "Reminder unavailable", it) }
        }
    }

    private fun stopCleanly() {
        handler.removeCallbacks(updater)
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
            cards.keys.forEach(manager::cancel)
        } finally {
            cards.clear(); foregroundId = null
            stopSelf()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(updater)
        if (current === this) current = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "FluidCloudService"
        private var current: FluidCloudService? = null
        private var stopRequested = false
        suspend fun start(context: android.content.Context, intent: Intent) =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                stopRequested = false
                ContextCompat.startForegroundService(context, intent)
            }
        suspend fun requestStop() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
            stopRequested = true
            current?.let { if (it.foregroundId != null) it.stopCleanly() }
        }
    }
}
