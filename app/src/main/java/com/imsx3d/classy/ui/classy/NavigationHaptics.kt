package com.imsx3d.classy.ui.classy

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import com.imsx3d.classy.util.AppPrefs

internal val LocalNavigationHaptics = staticCompositionLocalOf<NavigationHaptics?> { null }

@Composable
internal fun rememberNavigationHaptics(): NavigationHaptics {
    val view = LocalView.current
    val fallback = rememberClassyHaptics()
    return remember(view, fallback) { NavigationHaptics(view, fallback) }
}

@Suppress("DEPRECATION")
internal class NavigationHaptics(private val view: android.view.View, private val fallback: ClassyHaptics) {
    private val context = view.context.applicationContext
    private val motor = if (Build.VERSION.SDK_INT >= 31)
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    else context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    private val touch = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    fun emit(event: ClassyHaptic) {
        if (!view.isHapticFeedbackEnabled || !AppPrefs.isHapticsEnabled(context)) return
        if (Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return
        if (motor == null || !motor.hasVibrator()) return fallback.emit(event)
        val effect = when (event) {
            ClassyHaptic.PickUp -> VibrationEffect.createOneShot(24, 220)
            ClassyHaptic.PutDown -> VibrationEffect.createOneShot(18, 195)
            ClassyHaptic.Tick -> VibrationEffect.createOneShot(12, 150)
            else -> VibrationEffect.createOneShot(16, 185)
        }
        try {
            motor.vibrate(effect, touch)
        } catch (_: SecurityException) {
            fallback.emit(event)
        }
    }
}
