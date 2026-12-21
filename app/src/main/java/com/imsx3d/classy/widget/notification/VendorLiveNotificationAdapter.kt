package com.imsx3d.classy.widget.notification

import android.content.Context
import android.content.Intent

interface VendorLiveNotificationAdapter {
    fun inspect(context: Context): VendorLiveNotificationCapability

    fun settingsIntents(context: Context): List<Intent>
}
