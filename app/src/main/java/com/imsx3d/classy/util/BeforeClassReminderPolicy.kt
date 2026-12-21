package com.imsx3d.classy.util

internal data class BeforeClassReminderPolicy(val enabled: Boolean, val banner: Boolean, val fluid: Boolean) {
    fun shouldSchedule(masterEnabled: Boolean) = masterEnabled && enabled && (banner || fluid)
    fun canSetBanner(value: Boolean) = value || fluid
    fun canSetFluid(value: Boolean) = value || banner

    companion object {
        fun resolve(enabled: Boolean, banner: Boolean, fluid: Boolean) =
            if (!banner && !fluid) BeforeClassReminderPolicy(false, true, false)
            else BeforeClassReminderPolicy(enabled, banner, fluid)
    }
}
