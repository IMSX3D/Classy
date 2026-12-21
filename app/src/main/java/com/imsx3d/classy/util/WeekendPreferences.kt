package com.imsx3d.classy.util

import android.content.SharedPreferences
import androidx.core.content.edit

internal fun readWeekendVisibility(prefs: SharedPreferences): Map<Int, WeekendVisibility> {
    if (!prefs.getBoolean(AppPrefs.KEY_WEEKEND_MIGRATED, false)) {
        val migrated = WeekendDisplayPolicy.migrate(prefs.getString(AppPrefs.KEY_VISIBLE_DAYS, null))
        prefs.edit {
            putString(AppPrefs.KEY_SATURDAY_VISIBILITY, migrated.getValue(6).key)
            putString(AppPrefs.KEY_SUNDAY_VISIBILITY, migrated.getValue(7).key)
            putBoolean(AppPrefs.KEY_WEEKEND_MIGRATED, true)
        }
    }
    return mapOf(6 to WeekendVisibility.fromKey(prefs.getString(AppPrefs.KEY_SATURDAY_VISIBILITY, null)),
        7 to WeekendVisibility.fromKey(prefs.getString(AppPrefs.KEY_SUNDAY_VISIBILITY, null)))
}
