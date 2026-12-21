package com.imsx3d.classy.widget.notification

enum class VendorCapabilityState {
    ENABLED,
    DISABLED,
    NOTIFICATION_PERMISSION_REQUIRED,
    SETTINGS_REQUIRED,
    NOT_SUPPORTED,
    UNKNOWN
}

data class IntentSpec(
    val action: String,
    val extras: Map<String, String> = emptyMap()
)

data class VendorLiveNotificationCapability(
    val vendor: LiveCardVendor,
    val state: VendorCapabilityState,
    val summaryRes: Int,
    val settingsIntents: List<IntentSpec>,
    val fallbackToAppNotificationSettings: Boolean
)
