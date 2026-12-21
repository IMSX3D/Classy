package com.imsx3d.classy.util

import android.content.SharedPreferences

internal fun readHapticsPreference(current: SharedPreferences, legacy: SharedPreferences): Boolean {
    if (legacy.contains("enabled")) {
        if (!current.contains(AppPrefs.KEY_HAPTICS)) {
            current.edit().putBoolean(AppPrefs.KEY_HAPTICS, legacy.getBoolean("enabled", true)).apply()
        }
        legacy.edit().remove("enabled").apply()
    }
    return current.getBoolean(AppPrefs.KEY_HAPTICS, true)
}
