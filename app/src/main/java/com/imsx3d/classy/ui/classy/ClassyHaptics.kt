package com.imsx3d.classy.ui.classy

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.imsx3d.classy.util.AppPrefs

enum class ClassyHaptic { Snap, Tick, Threshold, PickUp, PutDown, Success, Failure }

class ClassyHaptics internal constructor(
    private val system: HapticFeedback,
    private val api: () -> Int = { Build.VERSION.SDK_INT },
    private val enabled: () -> Boolean
) {
    fun emit(event: ClassyHaptic) {
        if (!enabled()) return
        system.performHapticFeedback(hapticType(event, api()))
    }
}

internal fun hapticType(event: ClassyHaptic, api: Int): HapticFeedbackType = when (event) {
    ClassyHaptic.PickUp -> HapticFeedbackType.LongPress
    ClassyHaptic.Snap -> if (api >= 34) HapticFeedbackType.SegmentTick else HapticFeedbackType.ContextClick
    ClassyHaptic.Tick -> HapticFeedbackType.SegmentFrequentTick
    ClassyHaptic.Threshold -> if (api >= 34) HapticFeedbackType.GestureThresholdActivate else HapticFeedbackType.ContextClick
    ClassyHaptic.PutDown, ClassyHaptic.Success -> if (api >= 30) HapticFeedbackType.Confirm else HapticFeedbackType.VirtualKey
    ClassyHaptic.Failure -> if (api >= 30) HapticFeedbackType.Reject else HapticFeedbackType.LongPress
}

@Composable
fun rememberClassyHaptics(): ClassyHaptics {
    val system = LocalHapticFeedback.current
    val context = LocalContext.current
    return remember(system, context) {
        ClassyHaptics(system) { AppPrefs.isHapticsEnabled(context) }
    }
}
