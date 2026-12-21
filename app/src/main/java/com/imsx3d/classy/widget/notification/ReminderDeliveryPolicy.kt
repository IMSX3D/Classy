package com.imsx3d.classy.widget.notification

import kotlin.math.abs

internal enum class ReminderKind { BeforeClass, Today, Tomorrow }
internal data class ReminderReceipt(
    val id: String, val kind: ReminderKind, val dueMs: Long, val reference: String,
    val scheduledWallMs: Long, val scheduledElapsedMs: Long, val bootCount: Int,
    val zone: String, val clockRevision: Int, val generation: Long,
    val gatesAllowed: Boolean, val arrivedMs: Long? = null,
    val suppressed: Boolean = false, val reported: Boolean = false
)
internal data class ReminderEnvironment(
    val wallMs: Long, val elapsedMs: Long, val bootCount: Int, val zone: String,
    val clockRevision: Int, val enabled: Set<ReminderKind>,
    val notifications: Boolean, val exactAlarms: Boolean,
    val day: String
)

internal object ReminderDeliveryPolicy {
    const val GRACE_MS = 120_000L
    fun isVivo(manufacturer: String, brand: String = ""): Boolean =
        listOf(manufacturer, brand).any { it.trim().lowercase() in setOf("vivo", "iqoo") }

    fun missing(r: ReminderReceipt, e: ReminderEnvironment): Boolean {
        if (r.arrivedMs != null || r.suppressed || r.reported || !r.gatesAllowed) return false
        if (r.kind !in e.enabled || !e.notifications || !e.exactAlarms) return false
        if (e.wallMs - r.dueMs <= GRACE_MS) return false
        if (r.zone != e.zone || r.clockRevision != e.clockRevision) return false
        val rebooted = r.bootCount != e.bootCount
        if (rebooted && e.wallMs - e.elapsedMs > r.dueMs) return false
        if (!rebooted && (e.elapsedMs < r.scheduledElapsedMs ||
            abs((e.wallMs - e.elapsedMs) - (r.scheduledWallMs - r.scheduledElapsedMs)) > 30_000L)) return false
        return true
    }

    fun next(records: List<ReminderReceipt>, e: ReminderEnvironment, lastPromptDay: String?): ReminderReceipt? =
        if (lastPromptDay == e.day) null else records.filter { missing(it, e) }.maxByOrNull { it.dueMs }

    fun reportThrough(records: List<ReminderReceipt>, prompt: ReminderReceipt): List<ReminderReceipt> =
        records.map {
            if (!it.reported && it.arrivedMs == null && it.dueMs <= prompt.dueMs)
                it.copy(reported = true) else it
        }
}
