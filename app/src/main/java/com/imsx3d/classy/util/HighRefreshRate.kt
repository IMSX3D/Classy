package com.imsx3d.classy.util

import android.app.Activity
import android.os.Build
import android.view.Display
import android.util.Log
import androidx.core.view.doOnPreDraw

object HighRefreshRate {

    fun apply(activity: Activity, enabled: Boolean, phase: String = "apply"): Float {
        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }
        val resolvedDisplay = display ?: run {
            if (NavigationTrace.enabled) Log.i("ClassyRefresh", "$phase display-not-ready enabled=$enabled")
            return 0f
        }
        val attrs = activity.window.attributes
        if (!enabled) {
            if (attrs.preferredDisplayModeId != 0) {
                attrs.preferredDisplayModeId = 0
                activity.window.attributes = attrs
            }
            report(activity, "$phase disabled")
            return 0f
        }
        val current = resolvedDisplay.mode
        val best = resolvedDisplay.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return 0f
        attrs.preferredDisplayModeId = best.modeId
        activity.window.attributes = attrs
        report(activity, "$phase requested=${best.modeId}@${best.refreshRate}")
        return best.refreshRate
    }

    fun reapplyAfterFirstFrame(activity: Activity) {
        activity.window.decorView.doOnPreDraw { view ->
            view.post {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    apply(activity, AppPrefs.isHighRefresh(activity), "after-first-frame")
                    view.postDelayed({
                        if (!activity.isFinishing && !activity.isDestroyed) report(activity, "settled")
                    }, 500)
                }
            }
        }
    }

    private fun report(activity: Activity, phase: String) {
        if (!NavigationTrace.enabled) return
        val display = if (Build.VERSION.SDK_INT >= 30) activity.display else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }
        val status = "$phase preferred=${activity.window.attributes.preferredDisplayModeId}" +
            " actualMode=${display?.mode?.modeId} physicalHz=${display?.mode?.refreshRate}" +
            " renderHz=${display?.refreshRate}"
        Log.i("ClassyRefresh", status)
        NavigationTrace.section("Refresh.${status.take(100)}") { }
    }
}
